package dev.airdevs.air2.core.launch

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readText

@Serializable
enum class ProcessPriorityLevel { LOW, BELOW_NORMAL, NORMAL, ABOVE_NORMAL, HIGH }

data class GameExit(val exitCode: Int, val crashReportFound: Boolean = false) {
    val crashed: Boolean get() = exitCode != 0 || crashReportFound
    val explanation: String
        get() = when (exitCode) {
            0 -> "游戏正常退出"
            -1 -> "游戏异常退出（可能被强制结束或发生崩溃）"
            1 -> "游戏启动失败，请检查日志与 Java 版本"
            134 -> "JVM 崩溃（SIGABRT），常见于图形驱动或本地库问题"
            137 -> "进程被系统终止（可能内存不足）"
            139 -> "段错误（SIGSEGV），常见于图形驱动或不兼容的 Mod"
            else -> "游戏退出，退出码 $exitCode"
        }
}

/** 实例锁：同一实例默认禁止重复启动，防止 latest.log / 存档冲突。 */
class InstanceLockStore(private val dir: Path) {
    private fun lockFile(instanceId: String): Path = dir.resolve("$instanceId.lock")

    fun isLocked(instanceId: String): Boolean = lockFile(instanceId).exists()

    fun lock(instanceId: String, pid: Long = -1, nowMs: Long = 0): Boolean {
        if (isLocked(instanceId)) return false
        Files.createDirectories(dir)
        Files.writeString(lockFile(instanceId), "$pid,$nowMs")
        return true
    }

    fun unlock(instanceId: String) {
        runCatching { Files.deleteIfExists(lockFile(instanceId)) }
    }

    /** 读取锁记录；若记录中的 PID 已不存在（需由调用方提供存活判定）则视为过期锁。 */
    fun stale(instanceId: String, isAlive: (Long) -> Boolean): Boolean {
        val f = lockFile(instanceId)
        if (!f.exists()) return false
        val pid = f.readText().substringBefore(',').toLongOrNull() ?: return true
        return pid > 0 && !isAlive(pid)
    }
}

/**
 * 常驻游戏日志观察器：逐行解析日志级别，统计错误/警告/崩溃信号，驱动 UI 状态。
 * 参考 PCL-CE 的 GameLogParser / GameLogCounters。
 */
class GameLogWatcher {
    var lines: Int = 0; private set
    var errors: Int = 0; private set
    var warnings: Int = 0; private set
    var crashSignals: Int = 0; private set
    var lastError: String? = null; private set
    private val listeners = mutableListOf<(String, String) -> Unit>()

    fun addListener(listener: (line: String, level: String) -> Unit) { listeners += listener }

    fun feed(line: String): String {
        lines++
        val level = when {
            line.contains("/ERROR]") || line.contains("ERROR") || line.startsWith("Exception") || line.startsWith("Caused by") -> "ERROR"
            line.contains("/WARN]") || line.contains("WARN") -> "WARN"
            line.contains("/FATAL]") || line.contains("FATAL") -> "FATAL"
            else -> "INFO"
        }
        if (level == "ERROR" || level == "FATAL") {
            errors++
            lastError = line
            if (isCrashSignal(line)) crashSignals++
        } else if (level == "WARN") {
            warnings++
        }
        listeners.forEach { it(line, level) }
        return level
    }

    fun feedAll(text: String): List<String> = text.lineSequence().map { feed(it) }.toList()

    fun looksCrashed(): Boolean = crashSignals > 0 || errors >= 3

    private fun isCrashSignal(line: String): Boolean {
        val lower = line.lowercase()
        return listOf(
            "outofmemoryerror", "fatal error", "crashed", "exception in thread", "hs_err_pid",
            "mixin apply failed", "could not find or load main class", "unsupportedclassversionerror",
        ).any { lower.contains(it) }
    }
}

/** 脱敏工具：从日志文本中移除 AccessToken、RefreshToken、UUID 等敏感字段。 */
object LogRedactor {
    private val patterns = listOf(
        Regex("""(?i)(access[_-]?token["'\s:=]+)([A-Za-z0-9._\-]{8,})"""),
        Regex("""(?i)(refresh[_-]?token["'\s:=]+)([A-Za-z0-9._\-]{8,})"""),
        Regex("""(?i)(--accessToken\s+)(\S+)"""),
        Regex("""(?i)(authorization:\s*bearer\s+)(\S+)"""),
        Regex("""(?i)(session[_-]?token["'\s:=]+)([A-Za-z0-9._\-]{8,})"""),
    )

    fun redact(text: String): String {
        var out = text
        for (p in patterns) {
            out = p.replace(out) { m -> m.groupValues[1] + "***" }
        }
        return out
    }
}
