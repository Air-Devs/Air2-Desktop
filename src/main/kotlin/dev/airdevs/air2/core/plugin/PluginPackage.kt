package dev.airdevs.air2.core.plugin

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
import java.util.Collections
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipFile

data class PluginPackageInfo(
    val manifest: PluginManifest,
    val packageHash: String,
    val rootDir: Path,
    val archiveSize: Long,
)

/** SHA-256 与 packageHash 计算工具。 */
object PluginHash {
    private val HEX_CHARS = "0123456789abcdef".toCharArray()

    fun toHex(bytes: ByteArray): String {
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = HEX_CHARS[v ushr 4]
            out[i * 2 + 1] = HEX_CHARS[v and 0x0F]
        }
        return String(out)
    }

    fun sha256(bytes: ByteArray): String = toHex(MessageDigest.getInstance("SHA-256").digest(bytes))

    fun sha256(text: String): String = sha256(text.toByteArray(Charsets.UTF_8))

    fun hexOf(packageHash: String): String = packageHash.removePrefix("sha256:")

    /** 展示用短串：前 8 位 + 后 4 位。 */
    fun shortHash(packageHash: String): String {
        val hex = hexOf(packageHash)
        return if (hex.length <= 12) hex else hex.take(8) + "…" + hex.takeLast(4)
    }

    /**
     * packageHash = SHA-256("AIR2-PKG-V1\n" + manifestDigest + "\n" + filesDigest)。
     * manifestDigest = 规范化 manifest（按 key 字典序、无空白）的 SHA-256；
     * filesDigest = 按 path 排序后的 "path\0sha256\0size\n" 清单的 SHA-256。
     * 因此同一份内容用不同压缩工具重打包，packageHash 不变。
     */
    fun computePackageHash(manifestRaw: JsonObject, files: List<PluginFileEntry>): String {
        val manifestDigest = sha256(PluginJsonCanonical.canonical(manifestRaw))
        val filesInput = files.sortedBy { it.path }
            .joinToString(separator = "") { "${it.path}\u0000${it.sha256}\u0000${it.size}\n" }
        val filesDigest = sha256(filesInput)
        return "sha256:" + sha256("AIR2-PKG-V1\n$manifestDigest\n$filesDigest")
    }
}

/** 简化版 RFC 8785（JCS）规范化：对象 key 按 UTF-16 字典序、无空白；当前 manifest 只含整数，无需浮点规范化。 */
object PluginJsonCanonical {
    fun canonical(element: JsonElement): String = when (element) {
        is JsonNull -> "null"
        is JsonObject -> element.keys.sorted().joinToString(separator = ",", prefix = "{", postfix = "}") { key ->
            quote(key) + ":" + canonical(element.getValue(key))
        }
        is JsonArray -> element.joinToString(separator = ",", prefix = "[", postfix = "]") { canonical(it) }
        is JsonPrimitive -> when {
            element.isString -> quote(element.content)
            element.content == "true" || element.content == "false" || element.content == "null" -> element.content
            else -> element.content.toLongOrNull()?.toString() ?: element.content
        }
        else -> element.toString()
    }

    private fun quote(s: String): String {
        val sb = StringBuilder(s.length + 2)
        sb.append('"')
        for (ch in s) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch < ' ') {
                    sb.append("\\u")
                    sb.append(String.format("%04x", ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }
}

/**
 * `.air2plugin`（zip）包检查与安全解压。
 *
 * 严格按 iOS P0 契约：包 ≤ 64 MB、解压 ≤ 256 MB、文件 ≤ 4096、单文件 ≤ 32 MB、
 * 路径 ≤ 255 字节且深度 ≤ 8、单文件压缩比 ≤ 100:1、拒绝穿越 / 保留名 / 重名 / 嵌套 manifest /
 * 根 AIR2SIG.json；manifest.files 与实际文件集合双向相等且逐文件校验 SHA-256。
 */
object PluginPackage {
    const val MAX_PACKAGE_BYTES = 64L * 1024 * 1024
    const val MAX_EXTRACTED_BYTES = 256L * 1024 * 1024
    const val MAX_FILES = 4096
    const val MAX_SINGLE_FILE_BYTES = 32L * 1024 * 1024
    const val MAX_PATH_BYTES = 255
    const val MAX_PATH_DEPTH = 8
    const val MAX_COMPRESSION_RATIO = 100L
    const val MAX_MANIFEST_BYTES = 1024L * 1024
    const val MANIFEST_NAME = "manifest.json"
    const val LEGACY_SIGNATURE_NAME = "AIR2SIG.json"

    /**
     * 检查插件包并解压到 [extractTo]（调用方负责清理该目录）。
     * 任一步失败都抛 [PluginException]，不留下可提交到注册表的状态。
     */
    fun inspect(
        packageFile: Path,
        extractTo: Path,
        platform: String = PluginHost.PLATFORM,
        hostVersion: String = PluginHost.HOST_VERSION,
    ): PluginPackageInfo {
        if (!Files.isRegularFile(packageFile)) {
            throw PluginException(PluginErrors.INVALID_PACKAGE, "找不到插件包文件：$packageFile")
        }
        val archiveSize = try {
            Files.size(packageFile)
        } catch (e: IOException) {
            throw PluginException(PluginErrors.INVALID_PACKAGE, "无法读取插件包：${e.message ?: e.javaClass.simpleName}")
        }
        if (archiveSize == 0L) throw PluginException(PluginErrors.INVALID_PACKAGE, "插件包为空")
        if (archiveSize > MAX_PACKAGE_BYTES) throw PluginException(PluginErrors.TOO_LARGE, "插件包超过 64 MB 上限")

        val rootDir = extractTo.toAbsolutePath().normalize()
        try {
            Files.createDirectories(rootDir)
        } catch (e: IOException) {
            throw PluginException(PluginErrors.INVALID_PACKAGE, "无法创建暂存目录：${e.message ?: e.javaClass.simpleName}")
        }

        val zip = try {
            ZipFile(packageFile.toFile(), StandardCharsets.UTF_8)
        } catch (e: ZipException) {
            throw PluginException(PluginErrors.INVALID_PACKAGE, "无法读取插件包：请用普通 zip 重新打包（不支持加密 / 分卷 / zip64）")
        } catch (e: IOException) {
            throw PluginException(PluginErrors.INVALID_PACKAGE, "无法读取插件包：${e.message ?: e.javaClass.simpleName}")
        }

        try {
            zip.use { zf ->
                // ---- 中央目录预检：路径 / 重名 / 数量 / 大小 / 压缩比 / 特殊条目 ----
                val entries = Collections.list(zf.entries())
                val filesByPath = LinkedHashMap<String, ZipEntry>()
                val seenNames = HashSet<String>()
                var manifestEntry: ZipEntry? = null
                var manifestCount = 0
                var totalUncompressed = 0L

                for (entry in entries) {
                    val rawName = entry.name
                    if (rawName.isEmpty()) throw PluginException(PluginErrors.UNSAFE_PATH, "压缩包包含空文件名条目")
                    val isDirectory = rawName.endsWith("/")
                    val normalized = if (isDirectory) rawName.dropLast(1) else rawName
                    if (normalized.isEmpty()) throw PluginException(PluginErrors.UNSAFE_PATH, "压缩包包含非法路径：$rawName")
                    PluginPaths.invalidReason(normalized)?.let { reason ->
                        throw PluginException(PluginErrors.UNSAFE_PATH, "压缩包路径非法（$rawName）：$reason")
                    }
                    val seenKey = if (isDirectory) "$normalized/" else normalized
                    if (!seenNames.add(seenKey)) {
                        throw PluginException(PluginErrors.INVALID_PACKAGE, "压缩包包含重复条目：$rawName")
                    }
                    if (isDirectory) continue

                    if (normalized == MANIFEST_NAME) {
                        manifestCount += 1
                        manifestEntry = entry
                        continue
                    }
                    if (normalized == LEGACY_SIGNATURE_NAME) {
                        throw PluginException(PluginErrors.LEGACY_SIGNATURE, "此包使用了已移除的签名格式，请重新导出")
                    }
                    if (normalized.endsWith("/$MANIFEST_NAME")) {
                        throw PluginException(PluginErrors.EXTRA_MANIFEST, "包内只允许根目录存在 manifest.json：$rawName")
                    }
                    if (entry.method != ZipEntry.STORED && entry.method != ZipEntry.DEFLATED) {
                        throw PluginException(PluginErrors.INVALID_PACKAGE, "不支持的压缩方式（仅 deflate / stored）：$rawName")
                    }
                    if (hasZip64Extra(entry.extra)) {
                        throw PluginException(PluginErrors.INVALID_PACKAGE, "不支持 zip64，请用普通 zip 重新打包")
                    }
                    val uncompressed = entry.size
                    val compressed = entry.compressedSize
                    if (uncompressed < 0 || compressed < 0) {
                        throw PluginException(PluginErrors.INVALID_PACKAGE, "无法确定条目大小：$rawName")
                    }
                    if (uncompressed > MAX_SINGLE_FILE_BYTES) {
                        throw PluginException(PluginErrors.TOO_LARGE, "单文件超过 32 MB 上限：$rawName")
                    }
                    if (uncompressed > 0 && (compressed == 0L || uncompressed > compressed * MAX_COMPRESSION_RATIO)) {
                        throw PluginException(PluginErrors.TOO_LARGE, "压缩比超过 100:1，疑似 zip 炸弹：$rawName")
                    }
                    totalUncompressed += uncompressed
                    if (totalUncompressed > MAX_EXTRACTED_BYTES) {
                        throw PluginException(PluginErrors.TOO_LARGE, "解压后总大小超过 256 MB 上限")
                    }
                    if (filesByPath.size + 1 > MAX_FILES) {
                        throw PluginException(PluginErrors.TOO_LARGE, "文件数量超过 4096 上限")
                    }
                    filesByPath[normalized] = entry
                }

                if (manifestCount == 0 || manifestEntry == null) {
                    throw PluginException(PluginErrors.MISSING_MANIFEST, "包根缺少 manifest.json")
                }
                if (manifestCount > 1) {
                    throw PluginException(PluginErrors.EXTRA_MANIFEST, "包内只允许根目录存在 manifest.json")
                }

                // ---- manifest.json：UTF-8 无 BOM，严格解析 ----
                val manifestBytes = readLimited(zf, manifestEntry, MAX_MANIFEST_BYTES, MANIFEST_NAME)
                val manifestText = decodeManifestUtf8(manifestBytes)
                val manifest = PluginManifestParser.parse(manifestText, platform, hostVersion, strictHost = true)

                // ---- 文件集合双向相等 + 声明大小一致 ----
                val declared = manifest.files.associateBy { it.path }
                val extra = filesByPath.keys.firstOrNull { it !in declared }
                if (extra != null) {
                    throw PluginException(PluginErrors.FILE_SET_MISMATCH, "包内包含未在 manifest.files 中声明的文件：$extra")
                }
                val missing = manifest.files.firstOrNull { it.path !in filesByPath }
                if (missing != null) {
                    throw PluginException(PluginErrors.FILE_SET_MISMATCH, "manifest.files 声明的文件不存在：${missing.path}")
                }
                for (file in manifest.files) {
                    val entry = filesByPath.getValue(file.path)
                    if (entry.size != file.size) {
                        throw PluginException(PluginErrors.HASH_MISMATCH, "文件大小与清单不一致：${file.path}")
                    }
                }

                // ---- 解压 + 逐文件 SHA-256 ----
                for (file in manifest.files) {
                    val entry = filesByPath.getValue(file.path)
                    val target = rootDir.resolve(file.path).normalize()
                    if (target == rootDir || !target.startsWith(rootDir)) {
                        throw PluginException(PluginErrors.UNSAFE_PATH, "压缩包路径越界：${file.path}")
                    }
                    target.parent?.let { Files.createDirectories(it) }
                    val digest = MessageDigest.getInstance("SHA-256")
                    var written = 0L
                    zf.getInputStream(entry).use { input ->
                        Files.newOutputStream(target, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use { output ->
                            val buffer = ByteArray(8192)
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                written += read
                                if (written > MAX_SINGLE_FILE_BYTES) {
                                    throw PluginException(PluginErrors.TOO_LARGE, "文件解压后超过 32 MB 上限：${file.path}")
                                }
                                digest.update(buffer, 0, read)
                                output.write(buffer, 0, read)
                            }
                        }
                    }
                    val actualSha = PluginHash.toHex(digest.digest())
                    if (written != file.size || actualSha != file.sha256) {
                        throw PluginException(PluginErrors.HASH_MISMATCH, "文件内容与清单不一致：${file.path}")
                    }
                }
                Files.write(rootDir.resolve(MANIFEST_NAME), manifestBytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)

                val packageHash = PluginHash.computePackageHash(manifest.raw, manifest.files)
                return PluginPackageInfo(manifest, packageHash, rootDir, archiveSize)
            }
        } catch (e: PluginException) {
            throw e
        } catch (e: ZipException) {
            throw PluginException(PluginErrors.INVALID_PACKAGE, "无法读取插件包：请用普通 zip 重新打包（不支持加密 / 分卷 / zip64）")
        } catch (e: IOException) {
            throw PluginException(PluginErrors.INVALID_PACKAGE, "读取插件包失败：${e.message ?: e.javaClass.simpleName}")
        } catch (e: IllegalArgumentException) {
            throw PluginException(PluginErrors.INVALID_PACKAGE, "插件包格式损坏：${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun readLimited(zf: ZipFile, entry: ZipEntry, limit: Long, label: String): ByteArray {
        zf.getInputStream(entry).use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > limit) throw PluginException(PluginErrors.TOO_LARGE, "$label 超过 $limit 字节上限")
                out.write(buffer, 0, read)
            }
            return out.toByteArray()
        }
    }

    private fun decodeManifestUtf8(bytes: ByteArray): String {
        if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte()
        ) {
            throw PluginException(PluginErrors.MANIFEST_ENCODING, "manifest.json 必须为 UTF-8 无 BOM 编码")
        }
        val decoder = StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (e: CharacterCodingException) {
            throw PluginException(PluginErrors.MANIFEST_ENCODING, "manifest.json 不是合法的 UTF-8 文本")
        }
    }

    private fun hasZip64Extra(extra: ByteArray?): Boolean {
        if (extra == null) return false
        var i = 0
        while (i + 4 <= extra.size) {
            val id = (extra[i].toInt() and 0xFF) or ((extra[i + 1].toInt() and 0xFF) shl 8)
            val size = (extra[i + 2].toInt() and 0xFF) or ((extra[i + 3].toInt() and 0xFF) shl 8)
            if (id == 0x0001) return true
            i += 4 + size
        }
        return false
    }
}
