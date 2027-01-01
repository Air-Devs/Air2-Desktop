package dev.airdevs.air2.core.plugin

import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal fun sha256Hex(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    return digest.joinToString("") { "%02x".format(it) }
}

/** 生成 manifest.files 数组；每个文件内容按 UTF-8 计算 sha256 与大小。 */
internal fun filesJson(vararg entries: Pair<String, String>): String =
    entries.joinToString(prefix = "[", postfix = "]") { (path, content) ->
        val bytes = content.toByteArray(StandardCharsets.UTF_8)
        """{"path":"$path","sha256":"${sha256Hex(bytes)}","size":${bytes.size}}"""
    }

internal fun manifestJson(
    id: String = "com.airdevs.example",
    name: String = "示例插件",
    version: String = "1.0.0",
    formatVersion: Int = 3,
    type: String = "json",
    platforms: String = """["desktop"]""",
    permissions: String = "[]",
    files: String = "[]",
    entry: String? = null,
    ui: String? = null,
    contributes: String? = null,
    depends: String? = null,
    author: String = """{"name":"Tester"}""",
    air2: String = """{"host":{"apiVersion":1}}""",
    description: String? = "测试用插件",
    extraTop: String = "",
): String {
    val parts = ArrayList<String>()
    parts += "\"formatVersion\":$formatVersion"
    parts += "\"id\":\"$id\""
    parts += "\"name\":\"$name\""
    parts += "\"version\":\"$version\""
    parts += "\"type\":\"$type\""
    if (description != null) parts += "\"description\":\"$description\""
    parts += "\"author\":$author"
    parts += "\"air2\":$air2"
    parts += "\"platforms\":$platforms"
    parts += "\"permissions\":$permissions"
    if (depends != null) parts += "\"depends\":$depends"
    if (entry != null) parts += "\"entry\":\"$entry\""
    if (ui != null) parts += "\"ui\":$ui"
    if (contributes != null) parts += "\"contributes\":$contributes"
    parts += "\"files\":$files"
    val extra = if (extraTop.isBlank()) "" else ",$extraTop"
    return parts.joinToString(",", prefix = "{", postfix = "$extra}") { it }
}

internal fun writePackage(
    dir: Path,
    fileName: String = "plugin.air2plugin",
    manifest: String = "",
    files: List<Pair<String, String>> = emptyList(),
    rawManifest: ByteArray? = null,
    extraEntries: Map<String, ByteArray> = emptyMap(),
): Path {
    Files.createDirectories(dir)
    val out = dir.resolve(fileName)
    ZipOutputStream(Files.newOutputStream(out)).use { zip ->
        zip.putNextEntry(ZipEntry("manifest.json"))
        zip.write(rawManifest ?: manifest.toByteArray(StandardCharsets.UTF_8))
        zip.closeEntry()
        for ((path, content) in files) {
            zip.putNextEntry(ZipEntry(path))
            zip.write(content.toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()
        }
        for ((path, bytes) in extraEntries) {
            zip.putNextEntry(ZipEntry(path))
            zip.write(bytes)
            zip.closeEntry()
        }
    }
    return out
}

internal fun writeRawZip(out: Path, entries: List<Pair<String, ByteArray>>): Path {
    Files.createDirectories(out.parent)
    ZipOutputStream(Files.newOutputStream(out)).use { zip ->
        for ((name, bytes) in entries) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(bytes)
            zip.closeEntry()
        }
    }
    return out
}

internal fun expectPluginError(code: String, block: () -> Unit): PluginException {
    val error = assertFailsWith<PluginException> { block() }
    assertEquals(code, error.code, "期望 $code，实际 ${error.display()}")
    return error
}
