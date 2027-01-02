package dev.airdevs.air2.core.java

import dev.airdevs.air2.core.game.DownloadSupport
import dev.airdevs.air2.core.paths.AppPaths
import dev.airdevs.air2.core.runtime.JavaRuntimeDetector
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import kotlin.io.path.exists

/** 托管 Java 运行时下载：从 Adoptium 拉取指定主版本 JDK 到数据目录 runtimes/ 并校验 SHA-256。 */
class JavaRuntimeDownloader(
    private val dl: DownloadSupport = DownloadSupport(),
    private val dataDir: Path = AppPaths.dataDir(),
    private val osName: String = System.getProperty("os.name").orEmpty(),
    private val osArch: String = System.getProperty("os.arch").orEmpty(),
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun os(): String = when {
        osName.startsWith("Windows", true) -> "windows"
        osName.startsWith("Mac", true) || osName.startsWith("Darwin", true) -> "mac"
        else -> "linux"
    }
    private fun arch(): String = when {
        osArch.contains("aarch64", true) || osArch.contains("arm64", true) -> "aarch64"
        else -> "x64"
    }

    data class Asset(val link: String, val checksum: String, val name: String)

    fun resolveAsset(major: Int): Asset {
        val url = "https://api.adoptium.net/v3/assets/latest/$major/hotspot?os=${os()}&architecture=${arch()}&image_type=jdk"
        val arr = json.parseToJsonElement(dl.fetchText(url)).jsonArray
        val pkg = arr.firstOrNull()?.jsonObject?.get("binary")?.jsonObject?.get("package")?.jsonObject
            ?: error("Adoptium 未找到 Java $major 的 ${os()}/${arch()} 安装包")
        return Asset(
            link = pkg["link"]?.jsonPrimitive?.content ?: error("缺少下载链接"),
            checksum = pkg["checksum"]?.jsonPrimitive?.content ?: "",
            name = pkg["name"]?.jsonPrimitive?.content ?: "jdk-$major",
        )
    }

    data class Result(val runtime: dev.airdevs.air2.core.runtime.JavaRuntime, val home: Path)

    fun install(major: Int, onProgress: (String) -> Unit = {}): Result {
        onProgress("查询 Adoptium Java $major…")
        val asset = resolveAsset(major)
        val downloadDir = dataDir.resolve("downloads")
        Files.createDirectories(downloadDir)
        val archive = downloadDir.resolve(asset.name)
        onProgress("下载 ${asset.name}…")
        if (!archive.exists()) {
            val bytes = dl.fetchBytes(asset.link)
            if (asset.checksum.isNotBlank()) {
                val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
                if (!sha.equals(asset.checksum, ignoreCase = true)) error("Java 安装包 SHA-256 校验失败")
            }
            Files.write(archive, bytes)
        } else if (asset.checksum.isNotBlank()) {
            val sha = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(archive)).joinToString("") { "%02x".format(it) }
            if (!sha.equals(asset.checksum, ignoreCase = true)) Files.delete(archive)
        }
        val runtimesRoot = dataDir.resolve("runtimes")
        Files.createDirectories(runtimesRoot)
        val target = runtimesRoot.resolve("jdk-$major")
        val extractTmp = runtimesRoot.resolve(".extract-jdk-$major")
        if (extractTmp.exists()) extractTmp.toFile().deleteRecursively()
        Files.createDirectories(extractTmp)
        onProgress("解压 ${asset.name}…")
        val lower = asset.name.lowercase()
        if (lower.endsWith(".zip")) extractZip(archive, extractTmp)
        else extractTarGz(archive, extractTmp)
        // 找到包含 bin/java(w) 的根目录
        val home = extractTmp.walkTopDown().filter { it.isDirectory }
            .firstOrNull { JavaRuntimeDetector.inspect(it.toString()) != null }
            ?: error("解压后未找到 Java 运行时目录")
        onProgress("安装到 runtimes/jdk-$major…")
        if (target.exists()) target.toFile().deleteRecursively()
        runCatching { Files.move(home, target, StandardCopyOption.ATOMIC_MOVE) }
            .onFailure { Files.move(home, target, StandardCopyOption.REPLACE_EXISTING) }
        extractTmp.toFile().deleteRecursively()
        runCatching { Files.deleteIfExists(archive) }
        val rt = JavaRuntimeDetector.inspect(target.toString()) ?: error("安装后无法识别 Java 运行时")
        return Result(rt, target)
    }

    private fun extractZip(zipFile: Path, dest: Path) {
        ZipInputStream(Files.newInputStream(zipFile)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                val out = dest.resolve(entry.name).normalize()
                if (!out.startsWith(dest.normalize())) continue
                if (entry.isDirectory) Files.createDirectories(out)
                else {
                    Files.createDirectories(out.parent)
                    Files.copy(zis, out, StandardCopyOption.REPLACE_EXISTING)
                    if (out.toFile().canExecute()) out.toFile().setExecutable(true)
                }
            }
        }
    }

    private fun extractTarGz(archive: Path, dest: Path) {
        val pb = ProcessBuilder("tar", "-xzf", archive.toString(), "-C", dest.toString())
        pb.redirectErrorStream(true)
        val p = pb.start()
        val output = p.inputStream.bufferedReader().readText()
        if (p.waitFor() != 0) error("解压失败：${output.takeLast(300)}")
    }
}
