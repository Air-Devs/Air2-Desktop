package dev.airdevs.air2.core.addon

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.JsonElement
import java.nio.file.Path
import java.util.zip.ZipFile
import kotlin.io.path.exists
import kotlin.io.path.extension
import kotlin.io.path.name

enum class AddonKind { MOD, RESOURCE_PACK, SHADER, DATAPACK, MODPACK }

data class AddonDependency(
    val id: String,
    val versionRange: String? = null,
    val required: Boolean = true,
    val side: String = "both",
)

data class AddonMetadata(
    val id: String,
    val name: String,
    val version: String = "",
    val loader: String = "unknown",
    val description: String = "",
    val dependencies: List<AddonDependency> = emptyList(),
    val jarInJar: List<String> = emptyList(),
)

data class AddonIssue(val severity: String, val message: String)

data class AddonEntry(
    val fileName: String,
    val path: Path,
    val kind: AddonKind,
    val enabled: Boolean,
    val metadata: AddonMetadata? = null,
)

/** 统一 Addon 抽象：按扩展名/目录区分 Mod、资源包、光影、数据包，支持启停（.disabled 重命名）。 */
class AddonManager(private val modsDir: Path) {
    private val disabledSuffix = ".disabled"

    fun scan(): List<AddonEntry> = scanDir(modsDir, AddonKind.MOD)

    /** 扫描指定目录（mods / resourcepacks / shaderpacks / datapacks）。 */
    fun scanDir(dir: Path, kind: AddonKind): List<AddonEntry> {
        if (!dir.exists()) return emptyList()
        return runCatching {
            dir.toFile().listFiles()?.filter { it.isFile }?.sortedBy { it.name }?.map { file ->
                val path = file.toPath()
                val enabled = !file.name.endsWith(disabledSuffix)
                AddonEntry(
                    fileName = file.name,
                    path = path,
                    kind = kind,
                    enabled = enabled,
                    metadata = if (kind == AddonKind.MOD) runCatching { parseJar(path) }.getOrNull() else null,
                )
            } ?: emptyList()
        }.getOrDefault(emptyList())
    }

    fun setEnabled(entry: AddonEntry, enabled: Boolean): AddonEntry {
        val name = entry.fileName.removeSuffix(disabledSuffix)
        val dir = entry.path.parent ?: modsDir
        val target = dir.resolve(if (enabled) name else name + disabledSuffix)
        val source = entry.path
        if (source == target) return entry.copy(enabled = enabled)
        if (target.exists()) return entry
        val moved = runCatching { source.toFile().renameTo(target.toFile()) }.getOrDefault(false)
        if (!moved) return entry
        return entry.copy(path = target, fileName = target.name, enabled = enabled)
    }

    fun delete(entry: AddonEntry): Boolean = runCatching { entry.path.toFile().delete() }.getOrDefault(false)

    companion object {
        private val json = Json { ignoreUnknownKeys = true; isLenient = true }

        fun kindOf(path: Path, parentName: String = ""): AddonKind = when {
            parentName.equals("resourcepacks", true) || path.extension in setOf("zip") && parentName.equals("resourcepacks", true) -> AddonKind.RESOURCE_PACK
            parentName.equals("shaderpacks", true) -> AddonKind.SHADER
            parentName.equals("datapacks", true) -> AddonKind.DATAPACK
            path.extension.equals("mrpack", true) -> AddonKind.MODPACK
            else -> AddonKind.MOD
        }

        /** 读取 Mod jar 内 Fabric / Quilt / Forge / NeoForge 元数据。 */
        fun parseJar(path: Path): AddonMetadata? {
            ZipFile(path.toFile()).use { zip ->
                val entries = zip.entries().asSequence().map { it.name }.toList()
                val nested = entries.filter { it.startsWith("META-INF/jars/") && it.endsWith(".jar") }

                val fabric = entries.firstOrNull { it == "fabric.mod.json" || it == "quilt.mod.json" }
                if (fabric != null) {
                    val root = json.parseToJsonElement(zip.getInputStream(zip.getEntry(fabric)).readBytes().decodeToString()).jsonObject
                    val quilt = fabric == "quilt.mod.json"
                    val meta = if (quilt) root.obj("quilt_loader") ?: root else root
                    val id = meta.str("id") ?: root.str("id") ?: path.name.removeSuffix(".jar")
                    val name = meta.str("name") ?: meta.str("id") ?: id
                    val version = meta.str("version") ?: ""
                    val desc = meta.str("description") ?: ""
                    val deps = parseFabricDeps(meta.obj("depends") ?: root.obj("depends"))
                    return AddonMetadata(id, name, version, if (quilt) "Quilt" else "Fabric", desc, deps, nested)
                }

                val toml = entries.firstOrNull { it == "META-INF/mods.toml" || it == "META-INF/neoforge.mods.toml" }
                if (toml != null) {
                    val text = zip.getInputStream(zip.getEntry(toml)).readBytes().decodeToString()
                    val modId = Regex("""modId\s*=\s*"([^"]+)"""").find(text)?.groupValues?.get(1) ?: path.name.removeSuffix(".jar")
                    val displayName = Regex("""displayName\s*=\s*"([^"]+)"""").find(text)?.groupValues?.get(1) ?: modId
                    val version = Regex("""version\s*=\s*"([^"]+)"""").find(text)?.groupValues?.get(1) ?: ""
                    val loader = if (toml.contains("neoforge")) "NeoForge" else "Forge"
                    return AddonMetadata(modId, displayName, version, loader, "", emptyList(), nested)
                }

                val mcmod = entries.firstOrNull { it == "mcmod.info" }
                if (mcmod != null) {
                    val text = zip.getInputStream(zip.getEntry(mcmod)).readBytes().decodeToString()
                    val id = Regex(""""modid"\s*:\s*"([^"]+)"""").find(text)?.groupValues?.get(1) ?: path.name.removeSuffix(".jar")
                    val name = Regex(""""name"\s*:\s*"([^"]+)"""").find(text)?.groupValues?.get(1) ?: id
                    val version = Regex(""""version"\s*:\s*"([^"]+)"""").find(text)?.groupValues?.get(1) ?: ""
                    return AddonMetadata(id, name, version, "Forge", "", emptyList(), nested)
                }
            }
            return null
        }

        private fun parseFabricDeps(depends: JsonObject?): List<AddonDependency> {
            if (depends == null) return emptyList()
            return depends.mapNotNull { (k, v) ->
                when (v) {
                    is JsonPrimitive -> AddonDependency(k, v.content.takeIf { it.isNotBlank() })
                    is JsonArray -> AddonDependency(k, v.firstOrNull()?.let { (it as? JsonPrimitive)?.content })
                    else -> AddonDependency(k)
                }
            }
        }

        /** 简化的版本约束检查：支持精确、*、x、^、>=、~ 前缀；无法判断时返回 true。 */
        fun versionSatisfies(actual: String, range: String?): Boolean {
            if (range.isNullOrBlank() || range == "*") return true
            val r = range.trim()
            if (r.startsWith(">=")) return compareVersions(actual, r.removePrefix(">=")) >= 0
            if (r.startsWith("^")) {
                val base = r.removePrefix("^")
                return compareVersions(actual, base) >= 0 && majorOf(actual) == majorOf(base)
            }
            if (r.startsWith("~")) {
                val base = r.removePrefix("~")
                return compareVersions(actual, base) >= 0 && minorOf(actual) == minorOf(base) && majorOf(actual) == majorOf(base)
            }
            if (r.contains("x") || r.contains("X") || r.contains("*")) {
                val prefix = r.split('.', '-').takeWhile { it != "x" && it != "X" && it != "*" }
                val actualParts = actual.split('.', '-')
                return prefix.indices.all { i -> actualParts.getOrNull(i) == prefix[i] }
            }
            if (r.contains("[") || r.contains(",") || r.contains("(")) return true // Maven 复杂区间暂不判定
            if (actual.isBlank()) return false
            return compareVersions(actual, r) == 0 || actual.startsWith(r)
        }

        private fun majorOf(v: String): Int = v.trim().removePrefix("v").split('.', '-').firstOrNull()?.toIntOrNull() ?: 0
        private fun minorOf(v: String): Int = v.trim().removePrefix("v").split('.', '-').getOrNull(1)?.toIntOrNull() ?: 0

        fun compareVersions(a: String, b: String): Int {
            fun parts(v: String) = v.trim().removePrefix("v").substringBefore("-").split('.').map { it.toIntOrNull() ?: 0 }
            val pa = parts(a); val pb = parts(b)
            for (i in 0 until maxOf(pa.size, pb.size)) {
                val x = pa.getOrElse(i) { 0 }; val y = pb.getOrElse(i) { 0 }
                if (x != y) return x.compareTo(y)
            }
            return 0
        }

        /** 依赖检查：返回缺失的必需依赖与冲突（重复 id）。 */
        fun resolve(metadataList: List<AddonMetadata>): List<AddonIssue> {
            val issues = mutableListOf<AddonIssue>()
            val byId = metadataList.associateBy { it.id }
            val duplicates = metadataList.groupBy { it.id }.filter { it.value.size > 1 }.keys
            duplicates.forEach { issues += AddonIssue("error", "存在重复 Mod：$it") }
            for (m in metadataList) {
                for (dep in m.dependencies) {
                    if (!dep.required) continue
                    if (dep.id.equals("minecraft", true) || dep.id.equals("fabricloader", true) ||
                        dep.id.equals("forge", true) || dep.id.equals("neoforge", true) || dep.id.equals("java", true)
                    ) continue
                    // 服务端专用依赖不要求客户端安装
                    if (dep.side.equals("server", true)) continue
                    val target = byId[dep.id]
                    if (target == null) {
                        issues += AddonIssue("error", "${m.name} 缺少必需依赖：${dep.id}")
                    } else if (!versionSatisfies(target.version, dep.versionRange)) {
                        issues += AddonIssue("warning", "${m.name} 依赖 ${dep.id} 版本不匹配：需要 ${dep.versionRange}，当前 ${target.version}")
                    }
                }
            }
            return issues
        }
    }
}

private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.content
private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

/** 模组中文名映射（本地静态映射，后续可接远程表）。 */
object ModTranslations {
    private val map = mapOf(
        "sodium" to "钠 · 渲染优化",
        "iris" to "Iris · 光影加载",
        "lithium" to "锂 · 性能优化",
        "jei" to "JEI · 物品管理器",
        "xaeros_minimap" to "Xaero 的小地图",
        "cloth-config" to "Cloth Config · 配置库",
        "fabric-api" to "Fabric API",
        "create" to "机械动力",
        "modmenu" to "Mod 菜单",
    )

    fun translate(id: String, fallback: String): String = map[id.lowercase()] ?: fallback
}
