package dev.airdevs.air2.core.modpack

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Path
import java.util.zip.ZipFile

enum class ModpackFormat(val displayName: String) {
    MODRINTH_MRPACK("Modrinth"),
    CURSEFORGE_ZIP("CurseForge"),
    MULTIMC_ZIP("MultiMC"),
    HMCL_ZIP("HMCL"),
    UNKNOWN("未知"),
}

data class ModpackInfo(
    val format: ModpackFormat,
    val name: String,
    val version: String = "",
    val files: List<ModpackFile> = emptyList(),
)

data class ModpackFile(val path: String, val urls: List<String> = emptyList(), val sha1: String? = null, val required: Boolean = true)

/** 整合包 provider：按包内清单识别格式并提取文件清单。 */
interface ModpackProvider {
    val format: ModpackFormat
    fun canHandle(archive: Path): Boolean
    fun parse(archive: Path): ModpackInfo
}

class ModrinthModpackProvider : ModpackProvider {
    override val format = ModpackFormat.MODRINTH_MRPACK
    override fun canHandle(archive: Path) = hasEntry(archive, "modrinth.index.json")
    override fun parse(archive: Path): ModpackInfo {
        ZipFile(archive.toFile()).use { zip ->
            val text = zip.getInputStream(zip.getEntry("modrinth.index.json")).readBytes().decodeToString()
            val root = Json.parseToJsonElement(text).jsonObject
            val name = root["name"]?.jsonPrimitive?.content ?: archive.fileName.toString()
            val version = root["versionId"]?.jsonPrimitive?.content ?: ""
            val files = (root["files"] as? kotlinx.serialization.json.JsonArray)?.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val path = obj["path"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val urls = (obj["downloads"] as? kotlinx.serialization.json.JsonArray)?.map { it.jsonPrimitive.content } ?: emptyList()
                val hashes = obj["hashes"] as? JsonObject
                val required = (obj["env"] as? JsonObject)?.let { true } ?: true
                ModpackFile(path, urls, hashes?.get("sha1")?.jsonPrimitive?.content, required)
            } ?: emptyList()
            return ModpackInfo(format, name, version, files)
        }
    }
}

class CurseForgeModpackProvider : ModpackProvider {
    override val format = ModpackFormat.CURSEFORGE_ZIP
    override fun canHandle(archive: Path) = hasEntry(archive, "manifest.json")
    override fun parse(archive: Path): ModpackInfo {
        ZipFile(archive.toFile()).use { zip ->
            val text = zip.getInputStream(zip.getEntry("manifest.json")).readBytes().decodeToString()
            val root = Json.parseToJsonElement(text).jsonObject
            val name = root["name"]?.jsonPrimitive?.content ?: archive.fileName.toString()
            val version = root["version"]?.jsonPrimitive?.content ?: ""
            return ModpackInfo(format, name, version)
        }
    }
}

class MultiMcModpackProvider : ModpackProvider {
    override val format = ModpackFormat.MULTIMC_ZIP
    override fun canHandle(archive: Path) = hasEntry(archive, "mmc-pack.json") || hasEntry(archive, "instance.cfg")
    override fun parse(archive: Path): ModpackInfo = ModpackInfo(format, archive.fileName.toString().removeSuffix(".zip"))
}

class HmclModpackProvider : ModpackProvider {
    override val format = ModpackFormat.HMCL_ZIP
    override fun canHandle(archive: Path) = hasEntry(archive, "modpack.json")
    override fun parse(archive: Path): ModpackInfo {
        ZipFile(archive.toFile()).use { zip ->
            val text = zip.getInputStream(zip.getEntry("modpack.json")).readBytes().decodeToString()
            val root = Json.parseToJsonElement(text).jsonObject
            val name = root["name"]?.jsonPrimitive?.content ?: archive.fileName.toString()
            return ModpackInfo(format, name, root["version"]?.jsonPrimitive?.content ?: "")
        }
    }
}

object ModpackDetector {
    private val providers: List<ModpackProvider> = listOf(
        ModrinthModpackProvider(), CurseForgeModpackProvider(), HmclModpackProvider(), MultiMcModpackProvider(),
    )

    fun providers(): List<ModpackProvider> = providers

    fun detect(archive: Path): ModpackProvider? = providers.firstOrNull { it.canHandle(archive) }

    fun parse(archive: Path): ModpackInfo = detect(archive)?.parse(archive) ?: ModpackInfo(ModpackFormat.UNKNOWN, archive.fileName.toString())
}

internal fun hasEntry(archive: Path, entry: String): Boolean = runCatching {
    ZipFile(archive.toFile()).use { zip -> zip.getEntry(entry) != null }
}.getOrDefault(false)
