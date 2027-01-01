package dev.airdevs.air2.core.download

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import kotlin.io.path.exists
import kotlin.io.path.readText

@Serializable
data class CacheEntry(
    val url: String,
    val path: String,
    val sha1: String? = null,
    val etag: String? = null,
    val size: Long = 0,
    val lastUsedEpochMs: Long = 0,
)

@Serializable
data class CacheIndex(val entries: Map<String, CacheEntry> = emptyMap())

/**
 * 本地下载缓存与 ETag 复用：
 * - 以 URL 为键记录缓存文件、SHA1、ETag；
 * - 同一文件在镜像源切换后可按 SHA1 复用，不重复下载；
 * - 索引原子写入磁盘（先写临时文件再替换）。
 */
class DownloadCache(
    private val root: Path,
    private val json: Json = Json { ignoreUnknownKeys = true; prettyPrint = true },
) {
    private val indexPath: Path = root.resolve("cache-index.json")
    private var index: CacheIndex = load()

    private fun load(): CacheIndex = runCatching {
        if (indexPath.exists()) json.decodeFromString<CacheIndex>(indexPath.readText()) else CacheIndex()
    }.getOrDefault(CacheIndex())

    fun fileFor(url: String): Path {
        val name = sha256Hex(url).take(32) + ".bin"
        return root.resolve("files").resolve(name)
    }

    fun lookup(url: String, sha1: String? = null): CacheEntry? {
        val entry = index.entries[url] ?: return null
        if (sha1 != null && entry.sha1 != null && !entry.sha1.equals(sha1, ignoreCase = true)) return null
        if (!root.resolve(entry.path).exists()) return null
        return entry
    }

    fun findBySha1(sha1: String): CacheEntry? =
        index.entries.values.firstOrNull { it.sha1.equals(sha1, ignoreCase = true) && root.resolve(it.path).exists() }

    fun put(entry: CacheEntry) {
        index = index.copy(entries = index.entries + (entry.url to entry))
        persist()
    }

    fun putFile(url: String, file: Path, sha1: String? = null, etag: String? = null, nowMs: Long = 0): CacheEntry {
        val target = fileFor(url)
        Files.createDirectories(target.parent)
        Files.copy(file, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        val rel = root.relativize(target).toString()
        val entry = CacheEntry(url, rel, sha1, etag, Files.size(target), nowMs)
        put(entry)
        return entry
    }

    /** 清理最久未使用的缓存，直到总大小不超过 maxBytes。 */
    fun evictTo(maxBytes: Long): List<String> {
        var total = index.entries.values.sumOf { it.size }
        if (total <= maxBytes) return emptyList()
        val removed = mutableListOf<String>()
        for (e in index.entries.values.sortedBy { it.lastUsedEpochMs }) {
            if (total <= maxBytes) break
            runCatching { Files.deleteIfExists(root.resolve(e.path)) }
            index = index.copy(entries = index.entries - e.url)
            total -= e.size
            removed += e.url
        }
        persist()
        return removed
    }

    fun entries(): List<CacheEntry> = index.entries.values.toList()

    private fun persist() {
        Files.createDirectories(root)
        val tmp = root.resolve("cache-index.json.tmp")
        Files.writeString(tmp, json.encodeToString(index))
        runCatching {
            try {
                Files.move(tmp, indexPath, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE)
            } catch (_: Exception) {
                Files.move(tmp, indexPath, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            }
        }
    }

    companion object {
        fun sha256Hex(text: String): String =
            MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
