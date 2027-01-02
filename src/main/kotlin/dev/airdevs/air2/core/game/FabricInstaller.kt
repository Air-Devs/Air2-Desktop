package dev.airdevs.air2.core.game

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists

/** Fabric Loader 安装：拉取官方 meta profile JSON，安装其 libraries 并写入版本目录。 */
class FabricInstaller(private val dl: DownloadSupport = DownloadSupport()) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    data class Result(val versionId: String, val versionDir: Path)

    fun install(gameRoot: Path, minecraftVersion: String, loaderVersion: String? = null, onProgress: (InstallProgress) -> Unit = {}): Result {
        // 1) 确保原版已安装（Fabric profile 依赖原版 JSON 与 client jar）
        val vanilla = gameRoot.resolve("versions").resolve(minecraftVersion).resolve("$minecraftVersion.json")
        if (!vanilla.exists()) {
            GameInstaller(dl).installVersion(gameRoot, minecraftVersion, onProgress).getOrThrow()
        }
        // 2) 选择 loader 版本（默认最新稳定版）
        val loader = loaderVersion ?: run {
            val versions = json.parseToJsonElement(dl.fetchText("https://meta.fabricmc.net/v2/versions/loader/$minecraftVersion"))
                .jsonArray
            versions.firstOrNull { it.jsonObject["loader"]?.jsonObject?.get("stable")?.jsonPrimitive?.content == "true" }
                ?.jsonObject?.get("loader")?.jsonObject?.get("version")?.jsonPrimitive?.content
                ?: versions.first().jsonObject["loader"]!!.jsonObject["version"]!!.jsonPrimitive.content
        }
        onProgress(InstallProgress("获取 Fabric 配置", 0, 1, "$minecraftVersion / $loader"))
        // 3) 获取 profile JSON
        val profileText = dl.fetchText("https://meta.fabricmc.net/v2/versions/loader/$minecraftVersion/$loader/profile/json")
        val profile = json.parseToJsonElement(profileText).jsonObject
        val versionId = profile["id"]?.jsonPrimitive?.content ?: "$minecraftVersion-fabric-$loader"
        val versionDir = gameRoot.resolve("versions").resolve(versionId)
        // 4) 下载 profile 中的 libraries（name + url 基地址），全部成功后再写入版本 JSON

        val libs = profile["libraries"]?.jsonArray ?: run {
            Files.createDirectories(versionDir)
            Files.writeString(versionDir.resolve("$versionId.json"), profileText)
            return Result(versionId, versionDir)
        }
        val librariesDir = gameRoot.resolve("libraries")
        libs.forEachIndexed { idx, el ->
            val obj = el.jsonObject
            val name = obj["name"]?.jsonPrimitive?.content ?: return@forEachIndexed
            val base = obj["url"]?.jsonPrimitive?.content ?: "https://maven.fabricmc.net/"
            val parts = name.split(':')
            if (parts.size < 3) return@forEachIndexed
            val group = parts[0].replace('.', '/')
            val artifact = parts[1]
            val ver = parts[2]
            val classifier = parts.getOrNull(3)?.let { "-$it" } ?: ""
            val rel = "$group/$artifact/$ver/$artifact-$ver$classifier.jar"
            val url = base.trimEnd('/') + "/" + rel
            val dest = librariesDir.resolve(rel).normalize()
            if (!dest.startsWith(librariesDir.normalize())) return@forEachIndexed
            dl.download(url, dest) {}
            onProgress(InstallProgress("下载 Fabric libraries", idx + 1, libs.size, artifact))
        }
        Files.createDirectories(versionDir)
        Files.writeString(versionDir.resolve("$versionId.json"), profileText)
        onProgress(InstallProgress("完成", 1, 1, versionId))
        return Result(versionId, versionDir)
    }
}
