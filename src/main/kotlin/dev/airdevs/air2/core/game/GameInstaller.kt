package dev.airdevs.air2.core.game

import dev.airdevs.air2.core.version.Library
import dev.airdevs.air2.core.version.Rule
import dev.airdevs.air2.core.version.VersionClasspath
import dev.airdevs.air2.core.version.VersionJson
import dev.airdevs.air2.core.version.VersionJsonParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists

data class InstallProgress(val stage: String, val current: Int, val total: Int, val detail: String = "")

data class ManifestVersion(val id: String, val type: String, val url: String, val releaseTime: String = "")

/** 版本清单客户端：获取 version_manifest_v2.json 与指定/最新版本信息。 */
class VersionManifestClient(private val dl: DownloadSupport) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val manifestUrl = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"

    fun fetchManifest(): List<ManifestVersion> {
        val root = json.parseToJsonElement(dl.fetchText(manifestUrl)).jsonObject
        return root["versions"]?.jsonArray?.mapNotNull { el ->
            val o = el.jsonObject
            val id = o["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val type = o["type"]?.jsonPrimitive?.content ?: "release"
            val url = o["url"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val time = o["releaseTime"]?.jsonPrimitive?.content ?: ""
            ManifestVersion(id, type, url, time)
        } ?: emptyList()
    }

    fun latestRelease(): ManifestVersion? = fetchManifest().firstOrNull { it.type == "release" }

    fun findVersion(id: String): ManifestVersion? = fetchManifest().firstOrNull { it.id == id }
}

/** 原版游戏下载安装：版本 JSON、client jar、libraries（含 natives）、assets 索引与对象。 */
class GameInstaller(
    private val dl: DownloadSupport = DownloadSupport(),
    private val osName: String = System.getProperty("os.name").orEmpty(),
    private val osArch: String = System.getProperty("os.arch").orEmpty(),
    private val concurrency: Int = 8,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun platformOs(): String = when {
        osName.startsWith("Windows", true) -> "windows"
        osName.startsWith("Mac", true) || osName.startsWith("Darwin", true) -> "osx"
        else -> "linux"
    }

    private fun platformArch(): String = when {
        osArch.contains("aarch64", true) || osArch.contains("arm64", true) -> "arm64"
        osArch.contains("x86", true) || osArch.contains("amd64", true) -> "x86_64"
        else -> osArch.lowercase()
    }

    fun installVersion(
        gameRoot: Path,
        versionId: String,
        onProgress: (InstallProgress) -> Unit = {},
    ): Result<Path> = runCatching {
        val client = VersionManifestClient(dl)
        val manifestVersion = client.findVersion(versionId) ?: error("未找到版本：$versionId")
        installFromManifestUrl(gameRoot, manifestVersion, onProgress)
    }

    fun installLatestRelease(gameRoot: Path, onProgress: (InstallProgress) -> Unit = {}): Result<Pair<String, Path>> = runCatching {
        val client = VersionManifestClient(dl)
        val latest = client.latestRelease() ?: error("无法获取版本清单")
        val dir = installFromManifestUrl(gameRoot, latest, onProgress)
        latest.id to dir
    }

    private fun installFromManifestUrl(gameRoot: Path, entry: ManifestVersion, onProgress: (InstallProgress) -> Unit): Path {
        onProgress(InstallProgress("获取版本信息", 0, 1, entry.id))
        val versionsRoot = gameRoot.resolve("versions")
        val finalDir = versionsRoot.resolve(entry.id)
        val versionDir = versionsRoot.resolve(".staging-${entry.id}")
        if (versionDir.exists()) versionDir.toFile().deleteRecursively()
        Files.createDirectories(versionDir)
        val jsonFile = versionDir.resolve("${entry.id}.json")
        val dlProgress = { stage: String, cur: Int, total: Int, detail: String -> onProgress(InstallProgress(stage, cur, total, detail)) }

        // 下载版本 JSON（走 DownloadSupport 以支持镜像与重试）
        val jsonBytes = dl.fetchBytes(entry.url)
        Files.write(jsonFile, jsonBytes)
        val version = VersionJsonParser.parse(jsonBytes.decodeToString())
        val clientInfo = version.downloads.client ?: error("版本 JSON 缺少 client 下载信息")
        val clientJar = versionDir.resolve("${entry.id}.jar")
        dl.download(clientInfo.url ?: error("client url missing"), clientJar, clientInfo.sha1) {}

        // libraries
        val librariesDir = gameRoot.resolve("libraries").normalize()
        val libs = expandLibraries(version.libraries)
        onProgress(InstallProgress("下载 libraries", 0, libs.size, ""))
        downloadParallel(libs, librariesDir, "下载 libraries", onProgress)

        // asset index + objects
        val assetIndex = version.assetIndex
        if (assetIndex?.url != null) {
            val indexDir = gameRoot.resolve("assets").resolve("indexes")
            val safeIndexId = assetIndex.id.replace(Regex("[^A-Za-z0-9_.-]"), "_")
            val indexFile = indexDir.resolve("$safeIndexId.json")
            dl.download(assetIndex.url, indexFile, assetIndex.sha1) {}
            val indexRoot = json.parseToJsonElement(Files.readString(indexFile)).jsonObject
            val objects = indexRoot["objects"]?.jsonObject ?: JsonObject(emptyMap())
            onProgress(InstallProgress("下载 assets", 0, objects.size, ""))
            val assetTasks = objects.mapNotNull { (name, el) ->
                val hash = el.jsonObject["hash"]?.jsonPrimitive?.content ?: return@mapNotNull null
                Triple("https://resources.download.minecraft.net/${hash.take(2)}/$hash", "objects/${hash.take(2)}/$hash", hash)
            }
            downloadParallel(assetTasks, gameRoot.resolve("assets"), "下载 assets", onProgress)
        }
        // 原子发布：先备份旧目录，成功移动后再删除旧备份，失败恢复旧目录
        val backupDir = versionsRoot.resolve(".old-${entry.id}")
        if (backupDir.exists()) backupDir.toFile().deleteRecursively()
        if (finalDir.exists()) Files.move(finalDir, backupDir, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        try {
            runCatching { Files.move(versionDir, finalDir, java.nio.file.StandardCopyOption.ATOMIC_MOVE) }
                .onFailure { Files.move(versionDir, finalDir, java.nio.file.StandardCopyOption.REPLACE_EXISTING) }
            if (backupDir.exists()) backupDir.toFile().deleteRecursively()
        } catch (e: Exception) {
            if (!finalDir.exists() && backupDir.exists()) runCatching { Files.move(backupDir, finalDir) }
            throw e
        }
        onProgress(InstallProgress("完成", 1, 1, entry.id))
        return finalDir
    }

    private fun downloadParallel(
        tasks: List<Triple<String, String, String?>>,
        destRoot: Path,
        stage: String,
        onProgress: (InstallProgress) -> Unit,
    ) {
        if (tasks.isEmpty()) return
        val pool = java.util.concurrent.Executors.newFixedThreadPool(concurrency.coerceIn(1, 32))
        val done = java.util.concurrent.atomic.AtomicInteger(0)
        val errors = java.util.Collections.synchronizedList(mutableListOf<Throwable>())
        val futures = tasks.map { (url, path, sha1) ->
            pool.submit {
                try {
                    val dest = destRoot.resolve(path).normalize()
                    if (!dest.startsWith(destRoot.normalize())) error("非法路径：$path")
                    dl.download(url, dest, sha1) {}
                    val c = done.incrementAndGet()
                    onProgress(InstallProgress(stage, c, tasks.size, path.substringAfterLast('/')))
                } catch (e: Throwable) { errors += e }
            }
        }
        futures.forEach { runCatching { it.get() } }
        pool.shutdown()
        if (errors.isNotEmpty()) throw errors.first()
    }

    /** 收集需要下载的 libraries（artifact 与 natives classifiers）。 */
    private fun expandLibraries(libraries: List<Library>): List<Triple<String, String, String?>> {
        val os = platformOs()
        val result = mutableListOf<Triple<String, String, String?>>()
        for (lib in libraries) {
            if (!VersionClasspath.isAllowed(lib.rules, os, platformArch(), emptyMap())) continue
            lib.artifact?.let { art ->
                val url = art.url ?: mavenUrl(lib.name)
                result += Triple(url, art.path, art.sha1)
            }
            // natives classifiers：新格式 downloads.classifiers[natives-<os>]；旧格式 natives.<os> 指定 classifier 名
            val classifierKeys = mutableListOf<String>()
            val clsOs = if (os == "osx") "macos" else os
            val armSuffix = if (platformArch() == "arm64") "-arm64" else ""
            if (armSuffix.isNotEmpty()) classifierKeys += "natives-$clsOs$armSuffix"
            classifierKeys += "natives-$clsOs"
            val nativeKey = lib.natives[os]
            if (nativeKey != null) classifierKeys += nativeKey.replace("\${arch}", if (platformArch().contains("64")) "64" else "32")
            for (key in classifierKeys.distinct()) {
                val cls = lib.classifiers[key] ?: continue
                val url = cls.url ?: mavenUrl(lib.name, key)
                result += Triple(url, cls.path, cls.sha1)
            }
        }
        return result.distinctBy { it.second }
    }

    private fun mavenUrl(name: String, classifier: String? = null): String {
        val parts = name.split(':')
        val group = parts[0].replace('.', '/')
        val artifact = parts[1]
        val version = parts[2]
        val cls = classifier ?: parts.getOrNull(3)
        val file = "$artifact-$version${if (cls != null) "-$cls" else ""}.jar"
        return "https://libraries.minecraft.net/$group/$artifact/$version/$file"
    }
}
