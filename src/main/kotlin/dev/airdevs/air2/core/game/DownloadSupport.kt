package dev.airdevs.air2.core.game

import okhttp3.OkHttpClient
import okhttp3.Request
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.io.path.exists

/** 单个文件下载：支持 SHA1 校验、已存在跳过、官方源失败时回退镜像。 */
class DownloadSupport(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build(),
    private val mirrorEnabled: Boolean = true,
) {
    fun sha1(bytes: ByteArray): String = MessageDigest.getInstance("SHA-1").digest(bytes).joinToString("") { "%02x".format(it) }
    fun sha1File(path: Path): String = runCatching { sha1(Files.readAllBytes(path)) }.getOrDefault("")
    fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    fun verify(path: Path, expectedSha1: String?): Boolean =
        path.exists() && (expectedSha1.isNullOrBlank() || sha1File(path).equals(expectedSha1, ignoreCase = true))

    fun fetchText(url: String): String {
        val bytes = fetchBytes(url)
        return bytes.decodeToString()
    }

    fun fetchBytes(url: String): ByteArray {
        var lastError: Exception? = null
        for (candidate in candidates(url)) {
            try {
                val req = Request.Builder().url(candidate).header("User-Agent", "Air2-Desktop/0.1").build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code} for $candidate")
                    val bytes = resp.body?.bytes() ?: error("empty body: $candidate")
                    return bytes
                }
            } catch (e: Exception) { lastError = e }
        }
        throw lastError ?: IllegalStateException("无法下载：$url")
    }

    /** 下载到文件；已存在且哈希匹配则跳过；返回是否实际写入。 */
    fun download(url: String, dest: Path, expectedSha1: String? = null, onBytes: ((Long) -> Unit)? = null): Boolean {
        if (verify(dest, expectedSha1)) return false
        var lastError: Exception? = null
        for (candidate in candidates(url)) {
            try {
                val req = Request.Builder().url(candidate).header("User-Agent", "Air2-Desktop/0.1").build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code} for $candidate")
                    val bytes = resp.body?.bytes() ?: error("empty body: $candidate")
                    if (!expectedSha1.isNullOrBlank() && !sha1(bytes).equals(expectedSha1, ignoreCase = true)) {
                        error("SHA1 校验失败：$candidate")
                    }
                    Files.createDirectories(dest.parent)
                    val tmp = dest.resolveSibling(dest.fileName.toString() + ".tmp")
                    Files.write(tmp, bytes)
                    runCatching { Files.move(tmp, dest, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE) }
                        .onFailure { Files.move(tmp, dest, StandardCopyOption.REPLACE_EXISTING) }
                    onBytes?.invoke(bytes.size.toLong())
                    return true
                }
            } catch (e: Exception) { lastError = e }
        }
        throw lastError ?: IllegalStateException("下载失败：$url")
    }

    /** 流式下载到文件（带进度），返回 SHA-256；先写 .part 再原子替换。 */
    fun downloadStreaming(url: String, dest: Path, onBytes: ((Long) -> Unit)? = null): String {
        var lastError: Exception? = null
        for (candidate in candidates(url)) {
            try {
                val req = Request.Builder().url(candidate).header("User-Agent", "Air2-Desktop/0.1").build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code} for $candidate")
                    Files.createDirectories(dest.parent)
                    val part = dest.resolveSibling(dest.fileName.toString() + ".part")
                    val md = MessageDigest.getInstance("SHA-256")
                    var total = 0L
                    resp.body?.byteStream()?.use { input ->
                        Files.newOutputStream(part).use { output ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val n = input.read(buf)
                                if (n <= 0) break
                                output.write(buf, 0, n)
                                md.update(buf, 0, n)
                                total += n
                                onBytes?.invoke(total)
                            }
                        }
                    } ?: error("empty body: $candidate")
                    runCatching { Files.move(part, dest, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE) }
                        .onFailure { Files.move(part, dest, StandardCopyOption.REPLACE_EXISTING) }
                    return md.digest().joinToString("") { "%02x".format(it) }
                }
            } catch (e: Exception) { lastError = e }
        }
        throw lastError ?: IllegalStateException("下载失败：$url")
    }

    fun candidates(url: String): List<String> {
        if (!mirrorEnabled) return listOf(url)
        val mirrors = buildList {
            when {
                url.startsWith("https://piston-meta.mojang.com") -> add(url.replace("https://piston-meta.mojang.com", "https://bmclapi2.bangbang93.com"))
                url.startsWith("https://launchermeta.mojang.com") -> add(url.replace("https://launchermeta.mojang.com", "https://bmclapi2.bangbang93.com"))
                url.startsWith("https://libraries.minecraft.net") -> add(url.replace("https://libraries.minecraft.net", "https://bmclapi2.bangbang93.com/libraries"))
                url.startsWith("https://resources.download.minecraft.net") -> add(url.replace("https://resources.download.minecraft.net", "https://bmclapi2.bangbang93.com/assets"))
                url.startsWith("https://piston-data.mojang.com") -> add(url.replace("https://piston-data.mojang.com", "https://bmclapi2.bangbang93.com"))
            }
        }
        return listOf(url) + mirrors
    }
}
