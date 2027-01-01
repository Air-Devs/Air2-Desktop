package dev.airdevs.air2.core.download

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readText

@Serializable
enum class TaskState { QUEUED, RUNNING, PAUSED, DONE, FAILED }

@Serializable
data class DownloadTaskEntry(
    val id: String,
    val name: String,
    val url: String = "",
    val targetPath: String = "",
    val sha1: String? = null,
    val progress: Float = 0f,
    val state: TaskState = TaskState.QUEUED,
    val error: String? = null,
    val attempts: Int = 0,
)

@Serializable
data class DownloadSettings(
    val concurrency: Int = 8,
    val rateLimitKBps: Int = 0,
    val proxy: ProxyConfig = ProxyConfig(),
    val verifySha1: Boolean = true,
    val mirrorFirst: Boolean = true,
)

@Serializable
data class ProxyConfig(
    val enabled: Boolean = false,
    val type: String = "HTTP",
    val host: String = "",
    val port: Int = 0,
    val username: String = "",
    @Transient val password: String = "",
) {
    val configured: Boolean get() = enabled && host.isNotBlank() && port in 1..65535
}

/**
 * 可持久化的下载任务队列：支持暂停/继续/取消/重试、并发度与限速配置，状态原子落盘。
 */
class DownloadQueue(
    private val storeFile: Path,
    private val json: Json = Json { ignoreUnknownKeys = true; prettyPrint = true },
) {
    private val tasks = linkedMapOf<String, DownloadTaskEntry>()
    var settings: DownloadSettings = DownloadSettings()
        private set
    private var nextId = 1

    init { load() }

    fun all(): List<DownloadTaskEntry> = tasks.values.toList()
    fun active(): List<DownloadTaskEntry> = tasks.values.filter { it.state == TaskState.QUEUED || it.state == TaskState.RUNNING }
    fun find(id: String): DownloadTaskEntry? = tasks[id]

    fun enqueue(name: String, url: String = "", targetPath: String = "", sha1: String? = null): DownloadTaskEntry {
        // 去重：相同 url + target 且未完成/失败的任务直接复用
        tasks.values.firstOrNull {
            it.url == url && it.targetPath == targetPath && url.isNotBlank() &&
                (it.state == TaskState.QUEUED || it.state == TaskState.RUNNING || it.state == TaskState.PAUSED)
        }?.let { return it }
        val entry = DownloadTaskEntry(
            id = "task-${nextId++}",
            name = name,
            url = url,
            targetPath = targetPath,
            sha1 = sha1,
        )
        tasks[entry.id] = entry
        persist()
        return entry
    }

    fun update(id: String, transform: (DownloadTaskEntry) -> DownloadTaskEntry) {
        tasks[id]?.let { tasks[id] = transform(it); persist() }
    }

    fun pause(id: String) = update(id) { if (it.state == TaskState.RUNNING || it.state == TaskState.QUEUED) it.copy(state = TaskState.PAUSED) else it }
    fun resume(id: String) = update(id) { if (it.state == TaskState.PAUSED || it.state == TaskState.FAILED) it.copy(state = TaskState.QUEUED, error = null) else it }
    fun retry(id: String) = update(id) { it.copy(state = TaskState.QUEUED, error = null, attempts = it.attempts + 1) }
    fun fail(id: String, error: String) = update(id) { it.copy(state = TaskState.FAILED, error = error) }
    fun complete(id: String) = update(id) { it.copy(state = TaskState.DONE, progress = 1f, error = null) }
    fun cancel(id: String) {
        tasks.remove(id)
        persist()
    }

    fun pauseAll() { tasks.keys.toList().forEach { pause(it) } }
    fun clearDone() {
        tasks.entries.removeIf { it.value.state == TaskState.DONE }
        persist()
    }

    /** 按并发上限取出下一批可运行任务，并标记为 RUNNING。 */
    fun takeRunnable(): List<DownloadTaskEntry> {
        val running = tasks.values.count { it.state == TaskState.RUNNING }
        val slots = (settings.concurrency.coerceAtLeast(1) - running).coerceAtLeast(0)
        if (slots == 0) return emptyList()
        val picked = tasks.values.filter { it.state == TaskState.QUEUED }.take(slots)
        picked.forEach { tasks[it.id] = it.copy(state = TaskState.RUNNING) }
        if (picked.isNotEmpty()) persist()
        return picked
    }

    fun updateSettings(newSettings: DownloadSettings) {
        settings = newSettings.copy(concurrency = newSettings.concurrency.coerceIn(1, 64), rateLimitKBps = newSettings.rateLimitKBps.coerceAtLeast(0))
        persist()
    }

    private fun persist() {
        runCatching {
            Files.createDirectories(storeFile.parent)
            val tmp = storeFile.resolveSibling(storeFile.fileName.toString() + ".tmp")
            Files.writeString(tmp, json.encodeToString(QueueSnapshot(settings, tasks.values.toList(), nextId)))
            try {
                Files.move(tmp, storeFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE)
            } catch (_: Exception) {
                Files.move(tmp, storeFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            }
        }
    }

    private fun load() {
        runCatching {
            if (!storeFile.exists()) return
            val snap = json.decodeFromString<QueueSnapshot>(storeFile.readText())
            settings = snap.settings
            tasks.clear()
            snap.tasks.forEach { task ->
                // 上次退出时处于 RUNNING 的任务复位为 QUEUED，保证重启后可继续
                tasks[task.id] = if (task.state == TaskState.RUNNING) task.copy(state = TaskState.QUEUED) else task
            }
            nextId = snap.nextId
        }
    }

    @Serializable
    private data class QueueSnapshot(
        val settings: DownloadSettings = DownloadSettings(),
        val tasks: List<DownloadTaskEntry> = emptyList(),
        val nextId: Int = 1,
    )
}
