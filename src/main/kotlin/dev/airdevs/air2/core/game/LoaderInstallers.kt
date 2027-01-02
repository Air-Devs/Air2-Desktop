package dev.airdevs.air2.core.game

import dev.airdevs.air2.core.runtime.JavaRuntimeDetector
import dev.airdevs.air2.core.paths.AppPaths
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists

/** Quilt Loader 安装（与 Fabric 类似的 profile JSON 流程）。 */
class QuiltInstaller(private val dl: DownloadSupport = DownloadSupport()) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    fun install(gameRoot: Path, minecraftVersion: String, loaderVersion: String? = null, onProgress: (InstallProgress) -> Unit = {}): String {
        val vanilla = gameRoot.resolve("versions").resolve(minecraftVersion).resolve("$minecraftVersion.json")
        if (!vanilla.exists()) GameInstaller(dl).installVersion(gameRoot, minecraftVersion, onProgress).getOrThrow()
        val list = json.parseToJsonElement(dl.fetchText("https://meta.quiltmc.org/v3/versions/loader/$minecraftVersion")).jsonArray
        val available = list.mapNotNull { it.jsonObject["loader"]?.jsonObject?.get("version")?.jsonPrimitive?.content }
        val loaderVersion = loaderVersion?.takeIf { it.isNotBlank() }?.also { v -> if (available.isNotEmpty() && v !in available) error("Quilt 版本 $v 不适用于 Minecraft $minecraftVersion") }
            ?: available.firstOrNull() ?: error("未找到 Minecraft $minecraftVersion 对应的 Quilt 版本")
        onProgress(InstallProgress("获取 Quilt 配置", 0, 1, "$minecraftVersion / $loaderVersion"))
        val profileText = dl.fetchText("https://meta.quiltmc.org/v3/versions/loader/$minecraftVersion/$loaderVersion/profile/json")
        val profile = json.parseToJsonElement(profileText).jsonObject
        val versionId = profile["id"]?.jsonPrimitive?.content ?: "$minecraftVersion-quilt-$loaderVersion"
        val versionDir = gameRoot.resolve("versions").resolve(versionId)
        Files.createDirectories(versionDir)
        Files.writeString(versionDir.resolve("$versionId.json"), profileText)
        val libs = profile["libraries"]?.jsonArray ?: return versionId
        val librariesDir = gameRoot.resolve("libraries")
        libs.forEachIndexed { idx, el ->
            val obj = el.jsonObject
            val name = obj["name"]?.jsonPrimitive?.content ?: return@forEachIndexed
            val base = obj["url"]?.jsonPrimitive?.content ?: "https://maven.quiltmc.org/repository/release/"
            val parts = name.split(':')
            if (parts.size < 3) return@forEachIndexed
            val rel = "${parts[0].replace('.', '/')}/${parts[1]}/${parts[2]}/${parts[1]}-${parts[2]}${parts.getOrNull(3)?.let { "-$it" } ?: ""}.jar"
            val dest = librariesDir.resolve(rel).normalize()
            if (!dest.startsWith(librariesDir.normalize())) return@forEachIndexed
            runCatching { dl.download(base.trimEnd('/') + "/" + rel, dest) {} }
            onProgress(InstallProgress("下载 Quilt libraries", idx + 1, libs.size, parts[1]))
        }
        onProgress(InstallProgress("完成", 1, 1, versionId))
        return versionId
    }
}

/** Forge / NeoForge：下载官方 installer jar 并用 Java 执行 --installClient（与 HMCL/PCL 做法一致）。 */
class ForgeLikeInstaller(private val dl: DownloadSupport = DownloadSupport()) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun install(gameRoot: Path, minecraftVersion: String, kind: String, versionOverride: String? = null, onProgress: (InstallProgress) -> Unit = {}): String {
        val vanilla = gameRoot.resolve("versions").resolve(minecraftVersion).resolve("$minecraftVersion.json")
        if (!vanilla.exists()) GameInstaller(dl).installVersion(gameRoot, minecraftVersion, onProgress).getOrThrow()
        val override = versionOverride?.trim().orEmpty()
        val (installerUrl, label) = if (kind.equals("NeoForge", true)) neoForgeInstallerUrl(minecraftVersion, override) else forgeInstallerUrl(minecraftVersion, override)
        onProgress(InstallProgress("下载 $kind 安装器", 0, 1, label))
        val installer = AppPaths.dataDir().resolve("installers").resolve("$label-installer.jar")
        dl.download(installerUrl, installer) {}
        // 安装器要求游戏目录存在 launcher_profiles.json
        val profiles = gameRoot.resolve("launcher_profiles.json")
        if (!profiles.exists()) {
            Files.createDirectories(gameRoot)
            Files.writeString(profiles, """{"profiles":{},"selectedProfile":"","clientToken":"","authenticationDatabase":{}}""")
        }
        val java = (JavaRuntimeDetector.detectBuiltin(AppPaths.installDir()) + JavaRuntimeDetector.detectSystem())
            .maxByOrNull { it.major ?: -1 }?.executable ?: error("未找到可用于运行安装器的 Java")
        onProgress(InstallProgress("运行 $kind 安装器", 0, 1, label))
        val pb = ProcessBuilder(java.toString(), "-jar", installer.toString(), "--installClient", gameRoot.toAbsolutePath().toString())
        pb.directory(gameRoot.toFile())
        pb.redirectErrorStream(true)
        val process = pb.start()
        val output = process.inputStream.bufferedReader().readText()
        val code = process.waitFor()
        if (code != 0) error("$kind 安装器失败（退出码 $code）：${output.takeLast(500)}")
        return if (kind.equals("NeoForge", true)) "neoforge-$minecraftVersion-$label" else "forge-$minecraftVersion-$label"
    }

    private fun forgeInstallerUrl(mc: String, override: String = ""): Pair<String, String> {
        if (override.isNotBlank()) {
            val full = if (override.startsWith(mc)) override else "$mc-$override"
            return "https://maven.minecraftforge.net/net/minecraftforge/forge/$full/forge-$full-installer.jar" to override
        }
        val promos = runCatching {
            json.parseToJsonElement(dl.fetchText("https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json")).jsonObject
        }.getOrNull()
        val map = promos?.get("promos")?.jsonObject
        val version = map?.get("$mc-recommended")?.jsonPrimitive?.content
            ?: map?.get("$mc-latest")?.jsonPrimitive?.content
            ?: map?.entries?.firstOrNull { it.key.startsWith("$mc-") }?.value?.jsonPrimitive?.content
            ?: error("未找到 Minecraft $mc 对应的 Forge 版本")
        val full = if (version.startsWith(mc)) version else "$mc-$version"
        val url = "https://maven.minecraftforge.net/net/minecraftforge/forge/$full/forge-$full-installer.jar"
        return url to version
    }

    private fun neoForgeInstallerUrl(mc: String, override: String = ""): Pair<String, String> {
        if (override.isNotBlank()) {
            return "https://maven.neoforged.net/releases/net/neoforged/neoforge/$override/neoforge-$override-installer.jar" to override
        }
        val prefix = mc.removePrefix("1.") + "."
        val xml = dl.fetchText("https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml")
        val versions = Regex("<version>([^<]+)</version>").findAll(xml).map { it.groupValues[1] }.filter { it.startsWith(prefix) }.toList()
        val version = versions.lastOrNull() ?: error("未找到 Minecraft $mc 对应的 NeoForge 版本")
        return "https://maven.neoforged.net/releases/net/neoforged/neoforge/$version/neoforge-$version-installer.jar" to version
    }
}
