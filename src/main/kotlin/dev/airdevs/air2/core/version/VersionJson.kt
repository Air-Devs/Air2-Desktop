package dev.airdevs.air2.core.version

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject

data class LibraryArtifact(
    val path: String,
    val url: String? = null,
    val sha1: String? = null,
    val size: Long? = null,
)

data class Library(
    val name: String,
    val artifact: LibraryArtifact? = null,
    val classifiers: Map<String, LibraryArtifact> = emptyMap(),
    val rules: List<Rule> = emptyList(),
    val natives: Map<String, String> = emptyMap(),
    val extractExclude: List<String> = emptyList(),
)

fun Library.mavenPath(): String {
    // group:artifact:version[:classifier]
    val parts = name.split(':')
    if (parts.size < 3) return name
    val group = parts[0].replace('.', '/')
    val artifact = parts[1]
    val version = parts[2]
    val classifier = parts.getOrNull(3)?.let { "-$it" } ?: ""
    return "$group/$artifact/$version/$artifact-$version$classifier.jar"
}

data class Rule(
    val action: String,
    val osName: String? = null,
    val osArch: String? = null,
    val osVersion: String? = null,
    val features: Map<String, Boolean> = emptyMap(),
) {
    fun matches(
        osName: String,
        osArch: String,
        enabledFeatures: Map<String, Boolean>,
        osVersionString: String = System.getProperty("os.version").orEmpty(),
    ): Boolean {
        if (this.osName != null && !this.osName.equals(osName, ignoreCase = true)) return false
        if (this.osArch != null && !archMatches(this.osArch, osArch)) return false
        val versionPattern = this.osVersion
        if (!versionPattern.isNullOrBlank() && osVersionString.isNotBlank()) {
            val matched = runCatching { versionPattern!!.toRegex().containsMatchIn(osVersionString) }.getOrDefault(true)
            if (!matched) return false
        }
        return features.all { (k, v) -> (enabledFeatures[k] ?: false) == v }
    }

    private fun archMatches(ruleArch: String, actualArch: String): Boolean {
        val r = ruleArch.lowercase().replace("-", "").replace("_", "")
        val a = actualArch.lowercase().replace("-", "").replace("_", "")
        fun group(v: String) = when {
            v.contains("arm64") || v.contains("aarch64") -> "arm64"
            v == "x86" || v == "i386" || v == "i686" || v == "x8632" -> "x86"
            v.contains("x8664") || v.contains("amd64") || v.contains("x64") -> "x8664"
            else -> v
        }
        return group(r) == group(a)
    }
}

data class JavaVersion(val majorVersion: Int, val component: String? = null)

data class AssetIndex(val id: String, val url: String? = null, val sha1: String? = null, val size: Long? = null)

data class VersionDownloads(val client: LibraryArtifact? = null)

data class VersionArguments(
    val game: List<JsonElement> = emptyList(),
    val jvm: List<JsonElement> = emptyList(),
    val minecraftArguments: String? = null,
)

data class VersionJson(
    val id: String,
    val type: String? = null,
    val inheritsFrom: String? = null,
    val mainClass: String? = null,
    val assets: String? = null,
    val assetIndex: AssetIndex? = null,
    val downloads: VersionDownloads = VersionDownloads(),
    val javaVersion: JavaVersion? = null,
    val libraries: List<Library> = emptyList(),
    val arguments: VersionArguments = VersionArguments(),
    val raw: JsonObject? = null,
)

object VersionJsonParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(text: String): VersionJson {
        val root = json.parseToJsonElement(text).jsonObject
        return parseObject(root)
    }

    fun parseObject(root: JsonObject): VersionJson {
        val id = root.str("id") ?: error("version json 缺少 id")
        val assetIndex = root.obj("assetIndex")?.let {
            AssetIndex(
                id = it.str("id") ?: "",
                url = it.str("url"),
                sha1 = it.str("sha1"),
                size = it.long("size"),
            )
        }
        val downloads = root.obj("downloads")?.let { d ->
            VersionDownloads(client = d.obj("client")?.toArtifact())
        } ?: VersionDownloads()
        val javaVersion = root.obj("javaVersion")?.let {
            JavaVersion(
                majorVersion = it.int("majorVersion") ?: 8,
                component = it.str("component"),
            )
        }
        val argsObj = root.obj("arguments")
        val arguments = VersionArguments(
            game = argsObj?.arr("game") ?: emptyList(),
            jvm = argsObj?.arr("jvm") ?: emptyList(),
            minecraftArguments = root.str("minecraftArguments"),
        )
        val libraries = root.arr("libraries")?.mapNotNull { el ->
            (el as? JsonObject)?.toLibrary()
        } ?: emptyList()

        return VersionJson(
            id = id,
            type = root.str("type"),
            inheritsFrom = root.str("inheritsFrom"),
            mainClass = root.str("mainClass"),
            assets = root.str("assets"),
            assetIndex = assetIndex,
            downloads = downloads,
            javaVersion = javaVersion,
            libraries = libraries,
            arguments = arguments,
            raw = root,
        )
    }

    private fun JsonObject.toLibrary(): Library? {
        val name = str("name") ?: return null
        val downloadsObj = obj("downloads")
        val artifact = downloadsObj?.obj("artifact")?.toArtifact()
        val classifiers = downloadsObj?.obj("classifiers")?.mapNotNull { (k, v) ->
            val obj = v as? JsonObject ?: return@mapNotNull null
            val path = obj.str("path") ?: return@mapNotNull null
            k to LibraryArtifact(path, obj.str("url"), obj.str("sha1"), obj.long("size"))
        }?.toMap() ?: emptyMap()
        val rules = arr("rules")?.mapNotNull { el -> (el as? JsonObject)?.toRule() } ?: emptyList()
        val natives = obj("natives")?.mapNotNull { (k, v) ->
            val s = v.asStringOrNull() ?: return@mapNotNull null
            k to s
        }?.toMap() ?: emptyMap()
        val excludes = obj("extract")?.arr("exclude")?.mapNotNull { (it as? JsonPrimitive)?.content } ?: emptyList()
        return Library(name = name, artifact = artifact, classifiers = classifiers, rules = rules, natives = natives, extractExclude = excludes)
    }

    private fun JsonObject.toRule(): Rule? {
        val action = str("action") ?: return null
        val os = obj("os")
        val features = obj("features")?.mapNotNull { (k, v) ->
            v.asBooleanOrNull()?.let { k to it }
        }?.toMap() ?: emptyMap()
        return Rule(
            action = action,
            osName = os?.str("name"),
            osArch = os?.str("arch"),
            osVersion = os?.str("version"),
            features = features,
        )
    }

    private fun JsonObject.toArtifact(): LibraryArtifact? {
        val url = str("url")
        // 新版版本 JSON 的 downloads.client 只有 sha1/size/url，不再带 path 字段
        val path = str("path") ?: url?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: return null
        return LibraryArtifact(
            path = path,
            url = url,
            sha1 = str("sha1"),
            size = long("size"),
        )
    }
}

object VersionMerger {
    /** 合并 inheritsFrom：父版本在前、子版本覆盖；libraries 去重，参数拼接。 */
    fun merge(child: VersionJson, parent: VersionJson): VersionJson {
        val libs = LinkedHashMap<String, Library>()
        (parent.libraries + child.libraries).forEach { lib -> libs[lib.name] = lib }
        return child.copy(
            inheritsFrom = null,
            mainClass = child.mainClass ?: parent.mainClass,
            assets = child.assets ?: parent.assets,
            assetIndex = child.assetIndex ?: parent.assetIndex,
            downloads = VersionDownloads(client = child.downloads.client ?: parent.downloads.client),
            javaVersion = child.javaVersion ?: parent.javaVersion,
            libraries = libs.values.toList(),
            arguments = VersionArguments(
                game = parent.arguments.game + child.arguments.game,
                jvm = parent.arguments.jvm + child.arguments.jvm,
                minecraftArguments = child.arguments.minecraftArguments ?: parent.arguments.minecraftArguments,
            ),
        )
    }
}

object VersionClasspath {
    /** 按当前 OS/架构/feature 过滤 libraries，返回 classpath 顺序（libraries + client jar）。 */
    fun build(
        version: VersionJson,
        librariesDir: java.nio.file.Path,
        clientJar: java.nio.file.Path,
        osName: String,
        osArch: String,
        features: Map<String, Boolean> = emptyMap(),
    ): List<String> {
        val paths = mutableListOf<String>()
        for (lib in version.libraries) {
            if (!isAllowed(lib.rules, osName, osArch, features)) continue
            val artifact = lib.artifact ?: continue
            paths += librariesDir.resolve(artifact.path).toString()
        }
        paths += clientJar.toString()
        return paths
    }

    fun isAllowed(rules: List<Rule>, osName: String, osArch: String, features: Map<String, Boolean>): Boolean {
        if (rules.isEmpty()) return true
        var allowed = false
        for (rule in rules) {
            if (rule.matches(osName, osArch, features)) {
                allowed = rule.action == "allow"
            }
        }
        return allowed
    }
}

private fun JsonElement?.asStringOrNull(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content
private fun JsonElement?.asBooleanOrNull(): Boolean? = (this as? JsonPrimitive)?.booleanOrNull
private fun JsonObject.str(key: String): String? = this[key].asStringOrNull()
private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.content?.toLongOrNull()
private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.content?.toIntOrNull()
private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
private fun JsonObject.arr(key: String): List<JsonElement>? = (this[key] as? JsonArray)?.toList()
