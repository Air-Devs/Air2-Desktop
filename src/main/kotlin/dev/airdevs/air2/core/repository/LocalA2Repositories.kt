package dev.airdevs.air2.core.repository

import dev.airdevs.air2.core.account.AccountProfile
import dev.airdevs.air2.core.addon.AddonManager
import dev.airdevs.air2.core.addon.AddonMetadata
import dev.airdevs.air2.core.crash.CrashAnalyzer
import dev.airdevs.air2.core.game.DownloadSupport
import dev.airdevs.air2.core.game.GameInstaller
import dev.airdevs.air2.core.game.InstallProgress
import dev.airdevs.air2.core.game.VersionManifestClient
import dev.airdevs.air2.core.model.Account
import dev.airdevs.air2.core.model.AuthServer
import dev.airdevs.air2.core.model.ContentEntry
import dev.airdevs.air2.core.model.CrashReport
import dev.airdevs.air2.core.model.DownloadItem
import dev.airdevs.air2.core.model.HomeSummary
import dev.airdevs.air2.core.model.Instance
import dev.airdevs.air2.core.model.LogEntry
import dev.airdevs.air2.core.model.ModEntry
import dev.airdevs.air2.core.model.ServerEntry
import dev.airdevs.air2.core.model.WorldEntry
import dev.airdevs.air2.core.launch.GameLauncher
import dev.airdevs.air2.core.launch.LaunchAccount
import dev.airdevs.air2.core.launch.LaunchRequest
import dev.airdevs.air2.core.launch.ProcessLogPump
import dev.airdevs.air2.core.runtime.JavaRuntimeDetector
import dev.airdevs.air2.core.version.VersionJsonParser
import dev.airdevs.air2.core.world.WorldManager
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import java.nio.file.Path
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.io.path.exists
import kotlin.io.path.name

data class LocalInstallEvent(val name: String, val status: String, val progress: Float, val desc: String)

data class LaunchPrefs(
    val username: String = "Steve",
    val memoryMb: Int = 4096,
    val presetId: String = "default",
    val javaOverride: Path? = null,
    val versionType: String = "Air2",
    val extraJvmArgs: List<String> = emptyList(),
)

private fun fmtTime(ms: Long): String = SimpleDateFormat("yyyy-MM-dd HH:mm").format(Date(ms))

/** 读取当前游戏目录下真实的 versions/、mods/、saves/、logs/、crash-reports/ 等。 */
class LocalA2Repositories(
    private val gameRootProvider: () -> Path,
    private val launchPrefsProvider: (String) -> LaunchPrefs = { LaunchPrefs() },
    private val selectedInstanceProvider: () -> String? = { null },
    private val onInstallEvent: (LocalInstallEvent) -> Unit = {},
    private val downloadSupport: DownloadSupport = DownloadSupport(),
    private val downloadConcurrencyProvider: () -> Int = { 8 },
) : HomeRepository, InstanceRepository, DownloadRepository, MultiplayerRepository, AccountRepository, RuntimeRepository {



    override fun summary(): HomeSummary {
        val instances = list()
        val selectedId = selectedInstanceProvider()
        val current = instances.firstOrNull { it.id == selectedId } ?: instances.firstOrNull()
        val account = Account(username = launchPrefsProvider("").username, typeLabel = "离线账号", isCurrent = true, isOffline = true)
        val java = JavaRuntimeDetector.detectBuiltin(dev.airdevs.air2.core.paths.AppPaths.installDir()) +
            JavaRuntimeDetector.detectBuiltin(dev.airdevs.air2.core.paths.AppPaths.dataDir(), dev.airdevs.air2.core.runtime.JavaRuntime.Source.MANAGED) +
            JavaRuntimeDetector.detectSystem()
        val best = java.maxByOrNull { it.major ?: -1 }
        return HomeSummary(
            account = account,
            currentInstance = current,
            recentInstances = instances.take(4),
            javaReady = best != null,
            javaSummary = if (best != null) "已检测到 ${best.versionLabel}${if (best.isBuiltin) "（内置）" else ""}" else "未检测到 Java，请在设置中指定",
        )
    }

    override fun list(): List<Instance> {
        val gameRoot = gameRootProvider()
        val versionsDir = gameRoot.resolve("versions")
        if (!versionsDir.exists()) return emptyList()
        return runCatching {
            versionsDir.toFile().listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") }?.mapNotNull { dir ->
                val id = dir.name
                val jsonFile = dir.toPath().resolve("$id.json")
                val meta = if (jsonFile.exists()) runCatching {
                    val root = Json.parseToJsonElement(Files.readString(jsonFile)).jsonObject
                    val type = root["type"]?.jsonPrimitive?.content ?: "release"
                    val javaMajor = (root["javaVersion"] as? kotlinx.serialization.json.JsonObject)?.get("majorVersion")?.jsonPrimitive?.content?.toIntOrNull()
                    type to javaMajor
                }.getOrNull() else null
                val lower = id.lowercase()
                val jsonText = if (jsonFile.exists()) runCatching { Files.readString(jsonFile) }.getOrDefault("") else ""
                val inherit = if (jsonFile.exists()) runCatching {
                    val root = Json.parseToJsonElement(Files.readString(jsonFile)).jsonObject
                    root["inheritsFrom"]?.jsonPrimitive?.content.orEmpty()
                }.getOrDefault("") else ""
                val signal = lower + " " + inherit.lowercase() + " " + jsonText.lowercase().substringBefore("\"description\"")
                val loader = when {
                    signal.contains("neoforge") -> "NeoForge"
                    signal.contains("fabric") || signal.contains("fabricloader") -> "Fabric"
                    signal.contains("forge") -> "Forge"
                    signal.contains("quilt") -> "Quilt"
                    else -> "原版"
                }
                val hasMods = dir.toPath().resolve("mods").toFile().listFiles()?.isNotEmpty() == true
                val baseIcon = when (loader) {
                    "Fabric" -> "fabric"; "Forge" -> "forge"; "NeoForge" -> "neoforge"; "Quilt" -> "quilt"; else -> "minecraft"
                }
                val customIcon = listOf("icon.png","icon.jpg","icon.jpeg","icon.bmp","icon.gif","icon.webp")
                    .map { dir.toPath().resolve(it) }.firstOrNull { it.exists() }
                Instance(
                    id = id,
                    name = id,
                    icon = customIcon?.let { "file:${it.toAbsolutePath()}" } ?: if (loader == "原版" && hasMods) "modpack" else baseIcon,
                    gameVersion = id.substringBefore("-").substringBefore("_"),
                    loader = loader,
                    javaLabel = meta?.second?.let { "Java $it" } ?: "",
                    lastPlayed = fmtTime(dir.lastModified()),
                    isolated = true,
                    gameDir = dir.path,
                )
            }?.sortedByDescending { it.lastPlayed } ?: emptyList()
        }.getOrDefault(emptyList())
    }

    private fun versionDir(instanceId: String): Path = gameRootProvider().resolve("versions").resolve(instanceId)

    /** 从 jar / zip 中提取 icon.png 或 pack.png 到缓存目录，返回 file: 路径；失败返回 null。 */
    private fun extractIcon(archive: Path, entryName: String): String? = runCatching {
        val iconDir = gameRootProvider().resolve(".air2-icons")
        Files.createDirectories(iconDir)
        val target = iconDir.resolve(archive.fileName.toString().replace(Regex("[^A-Za-z0-9_.-]"), "_") + "-" + entryName)
        if (!target.exists()) {
            java.util.zip.ZipFile(archive.toFile()).use { zip ->
                val entry = zip.getEntry(entryName) ?: zip.entries().asSequence().firstOrNull { it.name.endsWith("/$entryName") } ?: return@use false
                zip.getInputStream(entry).use { input -> Files.copy(input, target) }
                true
            }.let { if (!it) return null }
        }
        target.takeIf { it.exists() }?.let { "file:$it" }
    }.getOrNull()

    override fun mods(instanceId: String): List<ModEntry> {
        val dirs = listOf(versionDir(instanceId).resolve("mods"), gameRootProvider().resolve("mods")).distinct()
        val entries = dirs.flatMap { dir -> AddonManager(dir).scan() }.distinctBy { it.fileName }
        return entries.map { entry ->
            val meta = entry.metadata
            ModEntry(
                name = meta?.let { dev.airdevs.air2.core.addon.ModTranslations.translate(it.id, it.name) } ?: entry.fileName.removeSuffix(".disabled"),
                description = listOfNotNull(meta?.version?.takeIf { it.isNotBlank() }?.let { "v$it" }, meta?.loader, meta?.description?.takeIf { it.isNotBlank() }).joinToString(" · ").ifBlank { entry.fileName },
                icon = extractIcon(entry.path, "icon.png") ?: "mod",
                enabled = entry.enabled,
            )
        }
    }

    override fun resourcePacks(instanceId: String): List<ContentEntry> {
        val dir = versionDir(instanceId).resolve("resourcepacks")
        return AddonManager(dir).scanDir(dir, dev.airdevs.air2.core.addon.AddonKind.RESOURCE_PACK).map {
            ContentEntry(it.fileName.removeSuffix(".disabled"), if (it.enabled) "已启用" else "已禁用", extractIcon(it.path, "pack.png") ?: "resourcepack", it.enabled)
        }
    }

    override fun shaders(instanceId: String): List<ContentEntry> {
        val dir = versionDir(instanceId).resolve("shaderpacks")
        return AddonManager(dir).scanDir(dir, dev.airdevs.air2.core.addon.AddonKind.SHADER).map {
            ContentEntry(it.fileName.removeSuffix(".disabled"), if (it.enabled) "已启用" else "已禁用", "shader", it.enabled)
        }
    }

    override fun worlds(instanceId: String): List<WorldEntry> {
        val saves = if (instanceId.isBlank()) gameRootProvider().resolve("saves") else versionDir(instanceId).resolve("saves").takeIf { it.exists() } ?: gameRootProvider().resolve("saves")
        return WorldManager(saves, saves.resolveSibling("backups")).list().map { w ->
            val icon = w.directory.resolve("icon.png").takeIf { it.exists() }?.let { "file:$it" } ?: "world"
            WorldEntry(name = w.name, description = "${w.displaySize} · ${w.displayTime}" + if (w.locked) " · 使用中" else "", badge = if (w.locked) "已锁定" else null, icon = icon)
        }
    }

    override fun logs(instanceId: String): List<LogEntry> {
        val file = gameRootProvider().resolve("logs").resolve("latest.log")
        if (!file.exists()) return emptyList()
        return runCatching { Files.readAllLines(file).takeLast(500).map { line -> LogEntry(line) } }.getOrDefault(emptyList())
    }

    override fun crashReports(instanceId: String): List<CrashReport> {
        val dir = gameRootProvider().resolve("crash-reports")
        if (!dir.exists()) return emptyList()
        return runCatching {
            dir.toFile().listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() }?.take(10)?.map { f ->
                val text = runCatching { Files.readString(f.toPath()).take(2000) }.getOrDefault("")
                val findings = CrashAnalyzer.analyze(text)
                CrashReport(fileName = f.name, summary = findings.firstOrNull()?.title ?: "崩溃报告")
            } ?: emptyList()
        }.getOrDefault(emptyList())
    }

    override fun create(instance: Instance) {
        val dir = versionDir(instance.id)
        Files.createDirectories(dir)
    }

    override fun delete(instanceId: String) {
        val dir = versionDir(instanceId)
        if (dir.exists()) dir.toFile().deleteRecursively()
    }

    override fun launch(instanceId: String): Result<Unit> = runCatching {
        val gameRoot = gameRootProvider()
        val prefs = launchPrefsProvider(instanceId)
        val lockStore = dev.airdevs.air2.core.launch.InstanceLockStore(gameRoot.resolve(".air2-locks"))
        if (!lockStore.lock(instanceId, nowMs = System.currentTimeMillis())) {
            error("实例 $instanceId 已在运行中，请先关闭该游戏实例")
        }
        try {
            val launcher = GameLauncher()
            val versionDir = versionDir(instanceId)
            val request = LaunchRequest(
                gameRoot = gameRoot,
                gameDir = versionDir.takeIf { it.exists() } ?: gameRoot,
                versionId = instanceId,
                account = LaunchAccount(prefs.username),
                memoryMb = prefs.memoryMb,
                presetId = prefs.presetId,
                javaOverride = prefs.javaOverride,
                versionType = prefs.versionType,
                extraJvmArgs = prefs.extraJvmArgs,
            )
            val process = launcher.launch(request)
            val watcher = dev.airdevs.air2.core.launch.GameLogWatcher()
            ProcessLogPump(gameRoot, instanceId).start(process) { line -> watcher.feed(line) }
            Thread {
                runCatching { process.waitFor() }
                lockStore.unlock(instanceId)
            }.apply { isDaemon = true; name = "air2-wait-$instanceId" }.start()
        } catch (e: Throwable) {
            lockStore.unlock(instanceId)
            throw e
        }
    }

    override fun list(category: String): List<DownloadItem> {
        if (category != "game") return emptyList()
        val versions = cachedManifest ?: fallbackVersions()
        val gameRoot = gameRootProvider()
        return versions.map { v ->
            val installed = gameRoot.resolve("versions").resolve(v.id).resolve("${v.id}.json").exists()
            val typeTag = when (v.type) {
                "release" -> "正式版"
                "snapshot" -> "快照"
                "old_beta", "old_alpha" -> "远古版"
                else -> v.type
            }
            DownloadItem(
                icon = "minecraft",
                name = "Minecraft ${v.id}",
                description = "$typeTag · ${v.releaseTime.take(10)}",
                tags = listOf(typeTag),
                action = "安装",
                source = "官方",
                installed = installed,
            )
        }
    }

    @Volatile
    private var cachedManifest: List<dev.airdevs.air2.core.game.ManifestVersion>? = null

    init { prefetchManifest() }

    private fun prefetchManifest() {
        Thread {
            runCatching { cachedManifest = VersionManifestClient(downloadSupport).fetchManifest() }
        }.apply { isDaemon = true; name = "air2-manifest-prefetch" }.start()
    }

    override fun reload() {
        cachedManifest = null
        prefetchManifest()
    }
    private fun fallbackVersions() = listOf(
        dev.airdevs.air2.core.game.ManifestVersion("1.21.1", "release", ""),
        dev.airdevs.air2.core.game.ManifestVersion("1.20.4", "release", ""),
        dev.airdevs.air2.core.game.ManifestVersion("1.16.5", "release", ""),
    )

    override fun submit(item: DownloadItem, options: dev.airdevs.air2.core.repository.DownloadOptions): Result<Unit> = runCatching {
        if (!item.name.startsWith("Minecraft ")) error("当前仅接入原版游戏下载安装")
        val versionId = item.name.removePrefix("Minecraft ").trim()
        if (options.loader.isNotBlank() && options.loader !in setOf("原版", "Fabric", "Quilt", "Forge", "NeoForge")) error("${options.loader} 加载器安装器尚未接入，当前支持 原版 / Fabric / Quilt / Forge / NeoForge")
        val gameRoot = gameRootProvider()
        val installer = GameInstaller(downloadSupport, concurrency = downloadConcurrencyProvider())
        Thread {
            runCatching {
                val progressHandler: (InstallProgress) -> Unit = { p ->
                    val progress = if (p.total > 0) (p.current.toFloat() / p.total).coerceIn(0f, 1f) else 0f
                    onInstallEvent(LocalInstallEvent(item.name, "running", progress, "${p.stage}${if (p.detail.isNotBlank()) " · ${p.detail}" else ""}"))
                }
                val installedVersionId = when (options.loader) {
                    "Fabric" -> dev.airdevs.air2.core.game.FabricInstaller(downloadSupport).install(gameRoot, versionId, options.loaderVersion.takeIf { it.isNotBlank() }, onProgress = progressHandler).versionId
                    "Quilt" -> dev.airdevs.air2.core.game.QuiltInstaller(downloadSupport).install(gameRoot, versionId, options.loaderVersion.takeIf { it.isNotBlank() }, onProgress = progressHandler)
                    "Forge", "NeoForge" -> dev.airdevs.air2.core.game.ForgeLikeInstaller(downloadSupport).install(gameRoot, versionId, options.loader, options.loaderVersion.takeIf { it.isNotBlank() }, onProgress = progressHandler)
                    else -> { installer.installVersion(gameRoot, versionId, progressHandler).getOrThrow(); versionId }
                }
                // 自定义实例名：安装完成后重命名版本目录与 json，并更新内部 id
                val wanted = options.instanceName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
                if (wanted.isNotBlank() && wanted != installedVersionId && !wanted.startsWith("Minecraft ")) {
                    val vroot = gameRoot.resolve("versions")
                    val srcDir = vroot.resolve(installedVersionId); val dstDir = vroot.resolve(wanted)
                    runCatching {
                        if (dstDir.exists()) dstDir.toFile().deleteRecursively()
                        java.nio.file.Files.move(srcDir, dstDir)
                        val oldJson = dstDir.resolve("$installedVersionId.json"); val newJson = dstDir.resolve("$wanted.json")
                        val text = java.nio.file.Files.readString(oldJson).let { raw -> Regex("\"id\"\\s*:\\s*\"${Regex.escape(installedVersionId)}\"").replaceFirst(raw, "\"id\": \"${Regex.escapeReplacement(wanted)}\"") }
                        java.nio.file.Files.writeString(newJson, text); java.nio.file.Files.deleteIfExists(oldJson)
                        val oldJar = dstDir.resolve("$installedVersionId.jar"); if (oldJar.exists()) java.nio.file.Files.move(oldJar, dstDir.resolve("$wanted.jar"))
                    }
                }
                if (options.withApi && options.loader in setOf("Fabric", "Quilt")) {
                    runCatching {
                        onInstallEvent(LocalInstallEvent(item.name, "running", 0.98f, "下载 ${options.loader} API Mod"))
                        val loaderKey = options.loader.lowercase()
                        val q = "loaders=%5B%22$loaderKey%22%5D&game_versions=%5B%22$versionId%22%5D"
                        val body = downloadSupport.fetchText("https://api.modrinth.com/v2/project/fabric-api/version?$q")
                        val fileUrl = Regex("\"url\":\"([^\"]+\\.jar)\"").find(body)?.groupValues?.get(1)
                        val fileName = Regex("\"filename\":\"([^\"]+\\.jar)\"").find(body)?.groupValues?.get(1) ?: "fabric-api.jar"
                        if (fileUrl == null) error("未找到适配 $versionId 的 ${options.loader} API 版本")
                        val modsDir = if (options.isolated) gameRoot.resolve("versions").resolve(installedVersionId).resolve("mods") else gameRoot.resolve("mods")
                        downloadSupport.download(fileUrl, modsDir.resolve(fileName)) {}
                        onInstallEvent(LocalInstallEvent(item.name, "running", 0.99f, "已写入 API Mod：$fileName"))
                    }.onFailure { e ->
                        onInstallEvent(LocalInstallEvent(item.name, "error", 0f, "API Mod 下载失败：${e.message}"))
                    }
                }
                onInstallEvent(LocalInstallEvent(item.name, "done", 1f, "安装完成，可在版本与实例页启动"))
            }.onFailure { e ->
                runCatching { gameRoot.resolve("versions").resolve(".staging-$versionId").toFile().deleteRecursively() }
                runCatching { Files.writeString(gameRoot.resolve(".air2-install-error.log"), "${java.util.Date()} ${item.name}: ${e.stackTraceToString()}\n") }
                onInstallEvent(LocalInstallEvent(item.name, "error", 0f, "安装失败：${e.message ?: e.javaClass.simpleName}"))
            }
        }.apply { isDaemon = true; name = "air2-install-$versionId" }.start()
    }

    override fun servers(): List<ServerEntry> = emptyList()
    override fun add(server: ServerEntry) {}
    override fun remove(server: ServerEntry) {}

    override fun accounts(): List<Account> = listOf(
        Account(username = launchPrefsProvider("").username, typeLabel = "离线账号", detail = "本地离线登录 · 仅限单机与离线服务器", isCurrent = true, isOffline = true)
    )
    override fun authServers(): List<AuthServer> = emptyList()
    override fun installed(): List<String> {
        val java = JavaRuntimeDetector.detectBuiltin(dev.airdevs.air2.core.paths.AppPaths.installDir()) + JavaRuntimeDetector.detectSystem()
        return java.map { "${it.versionLabel} · ${it.source.name.lowercase()} · ${it.home}" }
    }
}
