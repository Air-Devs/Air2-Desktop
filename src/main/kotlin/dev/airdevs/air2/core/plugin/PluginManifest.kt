package dev.airdevs.air2.core.plugin

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

enum class PluginType(val id: String) {
    Json("json"),
    Js("js");

    companion object {
        fun fromId(id: String): PluginType? = entries.firstOrNull { it.id == id }
    }
}

data class LocalizedText(
    val text: String? = null,
    val i18n: String? = null,
) {
    fun display(): String = text ?: i18n ?: ""
}

data class PluginAuthor(
    val name: String,
    val url: String? = null,
)

data class PluginHostRequirement(
    val apiVersion: Int = PluginHost.API_VERSION,
    val minHostVersion: String? = null,
    val maxHostVersion: String? = null,
)

data class PluginDependency(
    val id: String,
    val version: String,
)

data class PluginFileEntry(
    val path: String,
    val sha256: String,
    val size: Long,
)

data class PluginAction(
    val id: String,
    val payload: Map<String, JsonElement> = emptyMap(),
)

data class PluginUiSlot(
    val slot: String,
    val component: String,
    val id: String? = null,
    val icon: String? = null,
    val label: LocalizedText? = null,
    val action: PluginAction? = null,
    val binding: String? = null,
    val priority: Int = 0,
)

data class PluginTheme(
    val tokens: Map<String, String>,
)

data class PluginPage(
    val id: String,
    val slot: String,
    val title: LocalizedText,
    val icon: String? = null,
    val mode: String,
    val root: JsonObject? = null,
    val source: String? = null,
    val state: JsonObject? = null,
    val priority: Int = 0,
)

data class PluginOverride(
    val target: String,
    val mode: String,
    val page: String? = null,
    val priority: Int = 0,
)

data class PluginUi(
    val priority: Int = 0,
    val slots: List<PluginUiSlot> = emptyList(),
    val theme: PluginTheme? = null,
    val pages: List<PluginPage> = emptyList(),
    val overrides: List<PluginOverride> = emptyList(),
)

data class PluginVersionDecorate(
    val titleTemplate: String? = null,
    val subtitleTemplate: String? = null,
    val badge: LocalizedText? = null,
    val icon: String? = null,
)

data class PluginDownloadSource(
    val name: String,
    val urlTemplate: String,
    val priority: Int = 50,
)

data class PluginVersionFilter(
    val hidePatterns: List<String> = emptyList(),
    val pinPatterns: List<String> = emptyList(),
) {
    val isEmpty: Boolean get() = hidePatterns.isEmpty() && pinPatterns.isEmpty()
}

data class PluginContributes(
    val versionDecorate: PluginVersionDecorate? = null,
    val downloadSources: List<PluginDownloadSource> = emptyList(),
    val versionFilter: PluginVersionFilter? = null,
)

data class PluginManifest(
    val formatVersion: Int,
    val id: String,
    val name: String,
    val version: String,
    val type: PluginType,
    val description: String? = null,
    val author: PluginAuthor,
    val homepage: String? = null,
    val license: String? = null,
    val host: PluginHostRequirement = PluginHostRequirement(),
    val platforms: List<String>,
    val permissions: List<String> = emptyList(),
    val depends: List<PluginDependency> = emptyList(),
    val entry: String? = null,
    val ui: PluginUi = PluginUi(),
    val contributes: PluginContributes = PluginContributes(),
    val locales: Map<String, String> = emptyMap(),
    val files: List<PluginFileEntry> = emptyList(),
    val raw: JsonObject,
) {
    val layer: PluginLayer get() = PluginPermissions.layerFor(permissions)

    val warnings: List<String> get() = PluginPermissions.warningNotes(permissions)

    val criticalPermissions: List<PluginPermission> get() = PluginPermissions.criticalPermissions(permissions)

    val lowMediumPermissions: List<PluginPermission>
        get() = permissions.mapNotNull { PluginPermissions.find(it) }.filter { it.risk != PluginRisk.Critical }

    fun requires(permissionId: String): Boolean = permissionId in permissions

    fun filePaths(): Set<String> = files.mapTo(LinkedHashSet()) { it.path }

    fun hasUiContribution(): Boolean =
        ui.slots.isNotEmpty() || ui.theme != null || ui.pages.isNotEmpty() || ui.overrides.isNotEmpty()

    fun hasDataContribution(): Boolean =
        contributes.versionDecorate != null || contributes.downloadSources.isNotEmpty() || contributes.versionFilter != null
}

/**
 * manifest.json 解析与严格校验（对应 iOS plugin.schema.json formatVersion 2 / 3）。
 * 任何字段错误都抛 [PluginException]，不静默忽略。
 */
object PluginManifestParser {
    private val json = Json { isLenient = false; ignoreUnknownKeys = false }

    private val ID_RE = Regex("^[a-z0-9]+(\\.[a-z0-9][a-z0-9_-]*)+$")
    private val VERSION_RE = Regex("^(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)(-[0-9A-Za-z.-]+)?$")
    private val HOST_VERSION_RE = Regex("^(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)$")
    private val ICON_RE = Regex("^[a-z]+(\\.[a-z][a-z0-9_]*)+$")
    private val TOKEN_RE = Regex("^[a-z][a-z0-9_.-]*$")
    private val BINDING_RE = Regex("^(state|item)(\\.[A-Za-z0-9_-]+)+$")
    private val ITEM_KEY_RE = Regex("^item(\\.[A-Za-z0-9_-]+)+$")
    private val SHA256_RE = Regex("^[a-f0-9]{64}$")
    private val BCP47_RE = Regex("^[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8})*$")
    private val THEME_KEY_RE = Regex("^[a-z]+(\\.[a-z][a-z0-9]*)+$")
    private val SOURCE_JSON_RE = Regex("^(?!\\.)(?!.*\\.\\.)(?!/)[A-Za-z0-9._/-]+\\.json$")
    private val ASSET_RE = Regex("^(?!\\.)(?!.*\\.\\.)(?!/)(?!.*://)[A-Za-z0-9._/-]+$")
    private val NATIVE_IOS_RE = Regex("^native/ios/[A-Za-z0-9._-]+\\.dylib$")
    private val NATIVE_DESKTOP_RE = Regex("^native/desktop/[A-Za-z0-9._-]+\\.(dll|dylib|so)$")
    private val URL_RE = Regex("^https?://")

    private val TOP_KEYS = setOf(
        "formatVersion", "id", "name", "version", "type", "description", "author", "homepage", "license",
        "air2", "platforms", "permissions", "depends", "entry", "ui", "contributes", "locales", "files", "native",
    )
    private val AUTHOR_KEYS = setOf("name", "url")
    private val HOST_KEYS = setOf("apiVersion", "minHostVersion", "maxHostVersion")
    private val FILE_KEYS = setOf("path", "sha256", "size")
    private val DEPEND_KEYS = setOf("id", "version")
    private val UI_KEYS = setOf("priority", "slots", "theme", "pages", "overrides")
    private val SLOT_KEYS = setOf("slot", "component", "id", "icon", "label", "action", "binding", "visibleWhen", "enabledWhen", "priority")
    private val THEME_KEYS = setOf("tokens")
    private val PAGE_KEYS = setOf("id", "slot", "title", "icon", "mode", "root", "source", "state", "priority")
    private val OVERRIDE_KEYS = setOf("target", "mode", "page", "priority")
    private val CONTRIBUTES_KEYS = setOf("versionDecorate", "downloadSources", "versionFilter")
    private val DECORATE_KEYS = setOf("titleTemplate", "subtitleTemplate", "badge", "icon")
    private val SOURCE_KEYS = setOf("name", "urlTemplate", "priority")
    private val FILTER_KEYS = setOf("hidePatterns", "pinPatterns")
    private val NODE_KEYS = setOf(
        "component", "id", "children", "label", "icon", "value", "binding", "itemKey", "action",
        "visibleWhen", "enabledWhen", "placeholder", "items", "itemTemplate", "columns", "style", "maxLines", "asset", "options",
    )
    private val OPTION_KEYS = setOf("value", "label")
    private val ACTION_KEYS = setOf("id", "payload")
    private val CONDITION_KEYS = setOf("binding", "equals", "notEquals", "in", "exists")
    private val NATIVE_KEYS = setOf("ios", "desktop")

    private val V2_COMPONENTS = setOf(
        "text.label", "text.caption", "button.primary", "button.secondary", "switch.toggle",
        "list.row", "badge.status", "icon.glyph", "divider", "spacer",
    )
    private val V3_COMPONENTS = V2_COMPONENTS + setOf(
        "column", "row", "card", "section", "scroll", "list", "grid", "text.heading",
        "button.text", "progress.linear", "image.asset", "text.field", "select.menu",
    )
    private val PLATFORMS = setOf("ios", "android", "desktop")
    private val STYLES = setOf("plain", "card", "tonal", "danger")
    private val COMPARATORS = setOf("equals", "notEquals", "in", "exists")

    fun parse(
        text: String,
        platform: String = PluginHost.PLATFORM,
        hostVersion: String = PluginHost.HOST_VERSION,
        strictHost: Boolean = true,
    ): PluginManifest {
        val element = try {
            json.parseToJsonElement(text)
        } catch (e: Exception) {
            throw PluginException(PluginErrors.INVALID_MANIFEST, "manifest.json 不是合法 JSON：${e.message ?: "解析失败"}")
        }
        val root = element as? JsonObject
            ?: throw PluginException(PluginErrors.INVALID_MANIFEST, "manifest.json 顶层必须是 JSON 对象")
        return parseObject(root, platform, hostVersion, strictHost)
    }

    fun parseObject(
        root: JsonObject,
        platform: String = PluginHost.PLATFORM,
        hostVersion: String = PluginHost.HOST_VERSION,
        strictHost: Boolean = true,
    ): PluginManifest {
        root.checkKeys(TOP_KEYS)

        val formatVersion = root.reqInt("formatVersion")
        if (formatVersion < PluginHost.MIN_FORMAT_VERSION || formatVersion > PluginHost.MAX_FORMAT_VERSION) {
            val message = if (formatVersion > PluginHost.MAX_FORMAT_VERSION) {
                "需要更新版本的 Air2（包格式 $formatVersion，当前最高支持 ${PluginHost.MAX_FORMAT_VERSION}）"
            } else {
                "不支持的包格式版本 $formatVersion，请重新导出"
            }
            throw PluginException(PluginErrors.FORMAT_VERSION, message)
        }

        val id = root.reqString("id")
        if (id.length < 3 || id.length > 128 || !ID_RE.matches(id) || PluginPaths.isReservedName(id)) invalid("id 非法：$id")

        val name = root.reqString("name")
        if (name.isEmpty() || name.length > 64) invalid("name 长度必须在 1..64 之间")

        val version = root.reqString("version")
        if (version.length > 32 || !VERSION_RE.matches(version) || PluginSemverParser.parse(version) == null) {
            invalid("version 必须是语义化版本：$version")
        }

        val typeRaw = root.reqString("type")
        val type = PluginType.fromId(typeRaw)
            ?: throw PluginException(PluginErrors.TYPE_UNSUPPORTED, "不支持的插件类型：$typeRaw")

        val description = root.optString("description")?.also {
            if (it.length > 512) invalid("description 不能超过 512 字符")
        }

        val authorObj = root.reqObject("author")
        authorObj.checkKeys(AUTHOR_KEYS)
        val authorName = authorObj.reqString("name")
        if (authorName.isEmpty() || authorName.length > 64) invalid("author.name 长度必须在 1..64 之间")
        val authorUrl = authorObj.optString("url")?.also {
            if (it.length > 256 || !URL_RE.containsMatchIn(it)) invalid("author.url 必须是 http(s) 链接")
        }
        val author = PluginAuthor(authorName, authorUrl)

        val homepage = root.optString("homepage")?.also {
            if (it.length > 256 || !URL_RE.containsMatchIn(it)) invalid("homepage 必须是 http(s) 链接")
        }
        val license = root.optString("license")?.also {
            if (it.isEmpty() || it.length > 64) invalid("license 长度必须在 1..64 之间")
        }

        val air2Obj = root.reqObject("air2")
        air2Obj.checkKeys(setOf("host"))
        val hostObj = air2Obj.reqObject("host")
        hostObj.checkKeys(HOST_KEYS)
        val apiVersion = hostObj.reqInt("apiVersion")
        if (apiVersion != PluginHost.API_VERSION) {
            throw PluginException(PluginErrors.API_VERSION, "插件要求的宿主 API 版本 $apiVersion 不受支持（当前支持 ${PluginHost.API_VERSION}）")
        }
        val minHost = hostObj.optString("minHostVersion")?.also {
            if (!HOST_VERSION_RE.matches(it)) invalid("air2.host.minHostVersion 必须是 x.y.z 形式")
        }
        val maxHost = hostObj.optString("maxHostVersion")?.also {
            if (!HOST_VERSION_RE.matches(it)) invalid("air2.host.maxHostVersion 必须是 x.y.z 形式")
        }
        if (minHost != null && maxHost != null) {
            val minV = PluginSemverParser.parse(minHost)
            val maxV = PluginSemverParser.parse(maxHost)
            if (minV != null && maxV != null && minV > maxV) invalid("air2.host.minHostVersion 不能高于 maxHostVersion")
        }
        if (strictHost) {
            val current = PluginSemverParser.parse(hostVersion)
            if (current != null) {
                if (minHost != null) {
                    val minV = PluginSemverParser.parse(minHost)
                    if (minV != null && current < minV) {
                        throw PluginException(PluginErrors.HOST_VERSION, "插件要求 Air2 版本不低于 $minHost（当前 $hostVersion）")
                    }
                }
                if (maxHost != null) {
                    val maxV = PluginSemverParser.parse(maxHost)
                    if (maxV != null && current > maxV) {
                        throw PluginException(PluginErrors.HOST_VERSION, "插件声明兼容的最高 Air2 版本为 $maxHost（当前 $hostVersion）")
                    }
                }
            }
        }
        val host = PluginHostRequirement(apiVersion, minHost, maxHost)

        val platformsArr = root.reqArray("platforms")
        if (platformsArr.isEmpty() || platformsArr.size > 3) invalid("platforms 数量必须在 1..3 之间")
        val platforms = platformsArr.map { el ->
            val p = (el as? JsonPrimitive)?.takeIf { it.isString }?.content ?: invalid("platforms 项必须是字符串")
            if (p !in PLATFORMS) throw PluginException(PluginErrors.PLATFORM, "不支持的平台：$p")
            p
        }
        if (platforms.distinct().size != platforms.size) invalid("platforms 不允许重复")
        if (strictHost && platform !in platforms) {
            throw PluginException(PluginErrors.PLATFORM, "插件不支持当前平台（$platform）")
        }

        val permissionsArr = root.optArray("permissions") ?: JsonArray(emptyList())
        if (permissionsArr.size > 24) invalid("permissions 最多 24 项")
        val permissions = permissionsArr.map { el ->
            val p = (el as? JsonPrimitive)?.takeIf { it.isString }?.content ?: invalid("permissions 项必须是字符串")
            if (!PluginPermissions.isKnown(p)) throw PluginException(PluginErrors.UNKNOWN_PERMISSION, "未知权限：$p")
            p
        }
        if (permissions.distinct().size != permissions.size) invalid("permissions 不允许重复")
        PluginPermissions.hardRejectReason(permissions)?.let { reason ->
            throw PluginException(PluginErrors.PERMISSION_COMBO, reason)
        }
        if (type == PluginType.Json) {
            val forbidden = permissions.firstOrNull { it !in PluginPermissions.jsonPluginIds }
            if (forbidden != null) {
                throw PluginException(PluginErrors.PERMISSION_NOT_ALLOWED, "纯 JSON 插件不支持申请权限：$forbidden")
            }
        }
        val permissionSet = permissions.toSet()

        val dependsArr = root.optArray("depends") ?: JsonArray(emptyList())
        if (dependsArr.size > 32) invalid("depends 最多 32 项")
        val depends = dependsArr.map { el ->
            val o = el as? JsonObject ?: invalid("depends 项必须是对象")
            o.checkKeys(DEPEND_KEYS)
            val depId = o.reqString("id")
            if (depId.length < 3 || depId.length > 128 || !ID_RE.matches(depId) || PluginPaths.isReservedName(depId)) invalid("depends.id 非法：$depId")
            val constraint = o.reqString("version")
            if (constraint.length > 32 || !PluginSemverParser.isValidConstraint(constraint)) {
                invalid("depends.version 约束非法：$constraint")
            }
            PluginDependency(depId, constraint)
        }
        if (depends.map { it.id }.distinct().size != depends.size) invalid("depends 不允许重复依赖同一个插件")

        // files 必须先解析：后面的 entry / ui / locales 都要校验文件是否在清单内
        val filesArr = root.reqArray("files")
        if (filesArr.size > 4096) throw PluginException(PluginErrors.TOO_LARGE, "manifest.files 超过 4096 项")
        val files = filesArr.map { el ->
            val o = el as? JsonObject ?: invalid("files 项必须是对象")
            o.checkKeys(FILE_KEYS)
            val path = o.reqString("path")
            PluginPaths.invalidManifestPathReason(path)?.let { invalid("files.path 非法（$path）：$it") }
            if (path == "manifest.json" || path.endsWith("/manifest.json")) invalid("files 不能包含 manifest.json：$path")
            if (path.startsWith("native/") && formatVersion < 3) invalid("formatVersion 2 不允许 native/ 目录：$path")
            if (path == "AIR2SIG.json") throw PluginException(PluginErrors.LEGACY_SIGNATURE, "此包使用了已移除的签名格式，请重新导出")
            val sha256 = o.reqString("sha256")
            if (!SHA256_RE.matches(sha256)) invalid("files.sha256 必须是 64 位小写十六进制：$path")
            val size = o.reqLong("size")
            if (size < 0 || size > PluginPackage.MAX_SINGLE_FILE_BYTES) invalid("files.size 超出范围：$path")
            PluginFileEntry(path, sha256, size)
        }
        if (files.map { it.path }.distinct().size != files.size) invalid("files 存在重复路径")
        val fileSet = files.mapTo(LinkedHashSet()) { it.path }

        val entry = root.optString("entry")
        when (type) {
            PluginType.Js -> {
                if (entry == null) invalid("type=js 必须提供 entry")
                if (entry.length > 255 || !PluginPaths.isSafeManifestPath(entry)) invalid("entry 路径非法：$entry")
                if (entry !in fileSet) invalid("entry 不在 manifest.files 中：$entry")
            }
            PluginType.Json -> {
                if (entry != null) invalid("type=json 不能提供 entry")
            }
        }

        val ui = root.optObject("ui")?.let { parseUi(it, formatVersion, type, permissionSet, fileSet) } ?: PluginUi()
        val contributes = root.optObject("contributes")?.let { parseContributes(it, permissionSet) } ?: PluginContributes()
        val locales = root.optObject("locales")?.let { parseLocales(it, fileSet) } ?: emptyMap()

        val nativeDeclared = root.containsKey("native")
        if (nativeDeclared) {
            if (formatVersion < 3) invalid("formatVersion 2 不允许 native 声明")
            parseNative(root.reqObject("native"), permissionSet, fileSet)
            throw PluginException(PluginErrors.NATIVE_UNSUPPORTED, "当前桌面宿主尚不支持原生模块（计划于 D4 提供）")
        }
        val strayNative = files.firstOrNull { it.path.startsWith("native/") }
        if (strayNative != null) invalid("native/ 目录必须由 manifest.native 声明：${strayNative.path}")

        return PluginManifest(
            formatVersion = formatVersion,
            id = id,
            name = name,
            version = version,
            type = type,
            description = description,
            author = author,
            homepage = homepage,
            license = license,
            host = host,
            platforms = platforms,
            permissions = permissions,
            depends = depends,
            entry = entry,
            ui = ui,
            contributes = contributes,
            locales = locales,
            files = files,
            raw = root,
        )
    }

    private fun parseUi(
        obj: JsonObject,
        formatVersion: Int,
        type: PluginType,
        permissions: Set<String>,
        fileSet: Set<String>,
    ): PluginUi {
        obj.checkKeys(UI_KEYS)
        val priority = obj.optInt("priority", 0).also { requireRange(it, -1000, 1000, "ui.priority") }

        val slots = obj.optArray("slots")?.map { parseSlot(it, formatVersion) } ?: emptyList()
        if (slots.size > 64) invalid("ui.slots 超过 64 项")

        val theme = obj.optObject("theme")?.let { parseTheme(it) }

        val pages = obj.optArray("pages")?.let { arr ->
            if (formatVersion < 3) invalid("formatVersion 2 不允许 ui.pages")
            if (arr.size > 16) invalid("ui.pages 超过 16 项")
            arr.map { parsePage(it, type, fileSet) }
        } ?: emptyList()
        val pageIds = pages.map { it.id }
        if (pageIds.distinct().size != pageIds.size) invalid("ui.pages 存在重复 id")

        val overrides = obj.optArray("overrides")?.let { arr ->
            if (formatVersion < 3) invalid("formatVersion 2 不允许 ui.overrides")
            if (arr.size > 32) invalid("ui.overrides 超过 32 项")
            arr.map { parseOverride(it, formatVersion) }
        } ?: emptyList()
        for (ov in overrides) {
            if (ov.mode == "replace" && ov.page != null && ov.page !in pageIds) {
                invalid("ui.overrides 引用了不存在的页面：${ov.page}")
            }
        }

        if (slots.isNotEmpty() || theme != null || pages.isNotEmpty()) requirePermission(permissions, "ui.contribute")
        if (overrides.isNotEmpty()) requirePermission(permissions, "ui.override")
        for (page in pages) {
            if (page.slot == "versions.list.page") requirePermission(permissions, "ui.override")
        }
        return PluginUi(priority, slots, theme, pages, overrides)
    }

    private fun parseSlot(el: JsonElement, formatVersion: Int): PluginUiSlot {
        val o = el as? JsonObject ?: invalid("ui.slots 项必须是对象")
        o.checkKeys(SLOT_KEYS)
        val slot = o.reqString("slot")
        if (!PluginSlots.isAllowedInSlotDeclaration(slot, formatVersion)) {
            invalid("槽位不允许：$slot（formatVersion $formatVersion）")
        }
        val component = o.reqString("component")
        val allowedComponents = if (formatVersion == 2) V2_COMPONENTS else V3_COMPONENTS
        if (component !in allowedComponents) invalid("组件不允许：$component（formatVersion $formatVersion）")
        val slotId = o.optString("id")?.also { validateToken(it, "ui.slots[].id") }
        val icon = o.optString("icon")?.also { validateIcon(it, "ui.slots[].icon") }
        val label = o.optObject("label")?.let { parseLocalized(it, "ui.slots[].label") }
        val action = if (o.containsKey("action")) parseAction(o["action"]!!, "ui.slots[].action") else null
        val binding = o.optString("binding")?.also {
            if (!BINDING_RE.matches(it)) invalid("ui.slots[].binding 非法：$it")
        }
        o.optObject("visibleWhen")?.let { parseCondition(it, "ui.slots[].visibleWhen") }
        o.optObject("enabledWhen")?.let { parseCondition(it, "ui.slots[].enabledWhen") }
        val priority = o.optInt("priority", 0).also { requireRange(it, -1000, 1000, "ui.slots[].priority") }
        return PluginUiSlot(slot, component, slotId, icon, label, action, binding, priority)
    }

    private fun parseTheme(obj: JsonObject): PluginTheme {
        obj.checkKeys(THEME_KEYS)
        val tokensObj = obj.reqObject("tokens")
        if (tokensObj.isEmpty() || tokensObj.size > 64) invalid("ui.theme.tokens 数量必须在 1..64 之间")
        val tokens = LinkedHashMap<String, String>()
        for ((key, value) in tokensObj) {
            if (!THEME_KEY_RE.matches(key)) invalid("主题 token 名非法：$key")
            val p = value as? JsonPrimitive
            if (p == null || !p.isString) invalid("主题 token 值必须是字符串：$key")
            if (p.content.length > 32) invalid("主题 token 值不能超过 32 字符：$key")
            tokens[key] = p.content
        }
        return PluginTheme(tokens)
    }

    private fun parsePage(el: JsonElement, type: PluginType, fileSet: Set<String>): PluginPage {
        val o = el as? JsonObject ?: invalid("ui.pages 项必须是对象")
        o.checkKeys(PAGE_KEYS)
        val id = o.reqString("id")
        validateToken(id, "ui.pages[].id")
        val slot = o.reqString("slot")
        if (!PluginPages.isAllowed(slot)) invalid("页面槽位不允许：$slot")
        val title = parseLocalized(o.reqObject("title"), "ui.pages[].title")
        val icon = o.optString("icon")?.also { validateIcon(it, "ui.pages[].icon") }
        val mode = o.reqString("mode")
        if (mode != "static" && mode != "dynamic") invalid("ui.pages[].mode 必须是 static 或 dynamic")
        val priority = o.optInt("priority", 0).also { requireRange(it, -1000, 1000, "ui.pages[].priority") }
        val rootEl = if (o.containsKey("root")) o["root"] else null
        val source = o.optString("source")
        val state = o.optObject("state")

        when (mode) {
            "static" -> {
                if ((rootEl != null) == (source != null)) invalid("静态页面必须且只能提供 root 或 source 之一")
                if (state != null) invalid("静态页面不允许 state")
                if (source != null) {
                    if (source.length > 255 || !SOURCE_JSON_RE.matches(source)) invalid("page.source 路径非法：$source")
                    if (source !in fileSet) invalid("page.source 不在 manifest.files 中：$source")
                }
            }
            "dynamic" -> {
                if (type != PluginType.Js) invalid("type=json 的页面必须是 static")
                if (rootEl != null || source != null) invalid("动态页面不能提供 root 或 source")
                if (state != null && state.size > 64) invalid("page.state 最多 64 项")
            }
        }
        if (rootEl != null) parseNode(rootEl, 0, fileSet)
        return PluginPage(
            id = id,
            slot = slot,
            title = title,
            icon = icon,
            mode = mode,
            root = rootEl as? JsonObject,
            source = source,
            state = state,
            priority = priority,
        )
    }

    private fun parseNode(el: JsonElement, depth: Int, fileSet: Set<String>) {
        if (depth > 32) invalid("页面节点嵌套过深")
        val o = el as? JsonObject ?: invalid("页面节点必须是对象")
        o.checkKeys(NODE_KEYS)
        val component = o.reqString("component")
        if (component !in V3_COMPONENTS) invalid("页面节点组件名非法：$component")
        o.optString("id")?.also { validateToken(it, "node.id") }
        o.optArray("children")?.let { children ->
            if (children.size > 64) invalid("节点 children 最多 64 项")
            children.forEach { parseNode(it, depth + 1, fileSet) }
        }
        o.optObject("label")?.let { parseLocalized(it, "node.label") }
        o.optObject("placeholder")?.let { parseLocalized(it, "node.placeholder") }
        o.optString("icon")?.also { validateIcon(it, "node.icon") }
        if (o.containsKey("value")) scalarOrInvalid(o["value"], "node.value")
        o.optString("binding")?.also { if (!BINDING_RE.matches(it)) invalid("node.binding 非法：$it") }
        o.optString("itemKey")?.also { if (!ITEM_KEY_RE.matches(it)) invalid("node.itemKey 必须是 item.* 绑定：$it") }
        if (o.containsKey("action")) parseAction(o["action"]!!, "node.action")
        o.optObject("visibleWhen")?.let { parseCondition(it, "node.visibleWhen") }
        o.optObject("enabledWhen")?.let { parseCondition(it, "node.enabledWhen") }
        o.optString("items")?.also { if (!BINDING_RE.matches(it)) invalid("node.items 非法：$it") }
        o.optObject("itemTemplate")?.let { parseNode(it, depth + 1, fileSet) }
        if (o.containsKey("columns")) {
            val columns = o.optInt("columns", 0)
            requireRange(columns, 1, 4, "node.columns")
        }
        o.optString("style")?.also { if (it !in STYLES) invalid("node.style 非法：$it") }
        if (o.containsKey("maxLines")) {
            val maxLines = o.optInt("maxLines", 1)
            requireRange(maxLines, 1, 8, "node.maxLines")
        }
        o.optString("asset")?.also { asset ->
            if (asset.length > 255 || !ASSET_RE.matches(asset)) invalid("node.asset 路径非法：$asset")
            if (!asset.startsWith("assets/")) invalid("node.asset 必须位于 assets/ 下：$asset")
            if (asset !in fileSet) invalid("node.asset 不在 manifest.files 中：$asset")
        }
        o.optArray("options")?.let { options ->
            if (options.size > 32) invalid("node.options 最多 32 项")
            options.forEach { optEl ->
                val opt = optEl as? JsonObject ?: invalid("select.menu 选项必须是对象")
                opt.checkKeys(OPTION_KEYS)
                val value = opt.reqString("value")
                if (value.length > 128) invalid("select.menu 选项 value 不能超过 128 字符")
                parseLocalized(opt.reqObject("label"), "select.menu option.label")
            }
        }
    }

    private fun parseOverride(el: JsonElement, formatVersion: Int): PluginOverride {
        val o = el as? JsonObject ?: invalid("ui.overrides 项必须是对象")
        o.checkKeys(OVERRIDE_KEYS)
        val target = o.reqString("target")
        if (!PluginOverrides.isAllowed(target, formatVersion)) invalid("override target 不允许：$target")
        val mode = o.reqString("mode")
        if (mode != "hide" && mode != "replace") invalid("override mode 必须是 hide 或 replace")
        val page = o.optString("page")?.also {
            validateToken(it, "ui.overrides[].page")
        }
        if (mode == "replace" && page == null) invalid("mode=replace 必须提供 page")
        if (target == "launch.overlay" && mode != "replace") invalid("launch.overlay 只允许 replace")
        val priority = o.optInt("priority", 0).also { requireRange(it, -1000, 1000, "ui.overrides[].priority") }
        return PluginOverride(target, mode, page, priority)
    }

    private fun parseContributes(obj: JsonObject, permissions: Set<String>): PluginContributes {
        obj.checkKeys(CONTRIBUTES_KEYS)
        val decorate = obj.optObject("versionDecorate")?.let { d ->
            d.checkKeys(DECORATE_KEYS)
            PluginVersionDecorate(
                titleTemplate = d.optString("titleTemplate")?.also { if (it.length > 64) invalid("titleTemplate 不能超过 64 字符") },
                subtitleTemplate = d.optString("subtitleTemplate")?.also { if (it.length > 64) invalid("subtitleTemplate 不能超过 64 字符") },
                badge = d.optObject("badge")?.let { parseLocalized(it, "contributes.versionDecorate.badge") },
                icon = d.optString("icon")?.also { validateIcon(it, "contributes.versionDecorate.icon") },
            )
        }
        val sources = obj.optArray("downloadSources")?.let { arr ->
            if (arr.size > 8) invalid("contributes.downloadSources 最多 8 项")
            arr.map { el ->
                val s = el as? JsonObject ?: invalid("downloadSources 项必须是对象")
                s.checkKeys(SOURCE_KEYS)
                val sourceName = s.reqString("name")
                if (sourceName.isEmpty() || sourceName.length > 64) invalid("downloadSources.name 长度必须在 1..64 之间")
                val url = s.reqString("urlTemplate")
                if (url.length < 8 || url.length > 512 || !url.startsWith("https://")) {
                    invalid("downloadSources.urlTemplate 必须是 https:// 链接（8..512 字符）")
                }
                val priority = s.optInt("priority", 50).also { requireRange(it, 0, 100, "downloadSources.priority") }
                PluginDownloadSource(sourceName, url, priority)
            }
        } ?: emptyList()
        val filter = obj.optObject("versionFilter")?.let { f ->
            f.checkKeys(FILTER_KEYS)
            PluginVersionFilter(
                hidePatterns = parsePatterns(f, "hidePatterns"),
                pinPatterns = parsePatterns(f, "pinPatterns"),
            )
        }
        if (decorate != null) requirePermission(permissions, "version.decorate")
        if (sources.isNotEmpty()) requirePermission(permissions, "download.source")
        if (filter != null) requirePermission(permissions, "version.filter")
        return PluginContributes(decorate, sources, filter)
    }

    private fun parsePatterns(obj: JsonObject, key: String): List<String> {
        val arr = obj.optArray(key) ?: return emptyList()
        if (arr.size > 32) invalid("versionFilter.$key 最多 32 项")
        return arr.map { el ->
            val p = (el as? JsonPrimitive)?.takeIf { it.isString }?.content ?: invalid("versionFilter.$key 项必须是字符串")
            if (p.isEmpty() || p.length > 64) invalid("versionFilter.$key 项长度必须在 1..64 之间")
            p
        }
    }

    private fun parseLocales(obj: JsonObject, fileSet: Set<String>): Map<String, String> {
        if (obj.size > 32) invalid("locales 最多 32 项")
        val result = LinkedHashMap<String, String>()
        for ((lang, value) in obj) {
            if (!BCP47_RE.matches(lang)) invalid("locales 语言标记非法：$lang")
            val p = value as? JsonPrimitive
            if (p == null || !p.isString) invalid("locales 值必须是路径字符串：$lang")
            val path = p.content
            if (path.length > 255 || !PluginPaths.isSafeManifestPath(path)) invalid("locales 路径非法：$path")
            if (path !in fileSet) invalid("locales 文件不在 manifest.files 中：$path")
            result[lang] = path
        }
        return result
    }

    private fun parseNative(obj: JsonObject, permissions: Set<String>, fileSet: Set<String>) {
        obj.checkKeys(NATIVE_KEYS)
        val ios = obj.optString("ios")?.also {
            if (it.length > 255 || !NATIVE_IOS_RE.matches(it)) invalid("native.ios 路径非法：$it")
            if (it !in fileSet) invalid("native.ios 不在 manifest.files 中：$it")
        }
        val desktop = obj.optString("desktop")?.also {
            if (it.length > 255 || !NATIVE_DESKTOP_RE.matches(it)) invalid("native.desktop 路径非法：$it")
            if (it !in fileSet) invalid("native.desktop 不在 manifest.files 中：$it")
        }
        if (ios == null && desktop == null) invalid("native 至少需要声明 ios 或 desktop")
        requirePermission(permissions, "native.module")
    }

    private fun parseLocalized(el: JsonElement, field: String): LocalizedText {
        val o = el as? JsonObject ?: invalid("$field 必须是对象")
        o.checkKeys(setOf("text", "i18n"))
        val hasText = o.containsKey("text")
        val hasI18n = o.containsKey("i18n")
        if (hasText == hasI18n) invalid("$field 必须且只能包含 text 或 i18n 之一")
        return if (hasText) {
            val text = o.reqString("text")
            if (text.isEmpty() || text.length > 256) invalid("$field.text 长度必须在 1..256 之间")
            LocalizedText(text = text)
        } else {
            val key = o.reqString("i18n")
            if (key.isEmpty() || key.length > 128) invalid("$field.i18n 长度必须在 1..128 之间")
            LocalizedText(i18n = key)
        }
    }

    private fun parseAction(el: JsonElement, field: String): PluginAction {
        if (el is JsonPrimitive && el.isString) {
            validateActionId(el.content, field)
            return PluginAction(el.content)
        }
        val o = el as? JsonObject ?: invalid("$field 必须是字符串或对象")
        o.checkKeys(ACTION_KEYS)
        val id = o.reqString("id")
        validateActionId(id, field)
        val payload = o.optObject("payload")?.let { p ->
            if (p.size > 16) invalid("$field.payload 最多 16 项")
            val map = LinkedHashMap<String, JsonElement>()
            for ((k, v) in p) {
                scalarOrInvalid(v, "$field.payload.$k")
                map[k] = v
            }
            map
        } ?: emptyMap()
        return PluginAction(id, payload)
    }

    private fun validateActionId(id: String, field: String) {
        if (id.isEmpty() || id.length > 64 || !TOKEN_RE.matches(id)) invalid("$field.id 非法：$id")
    }

    private fun parseCondition(el: JsonElement, field: String) {
        val o = el as? JsonObject ?: invalid("$field 必须是对象")
        o.checkKeys(CONDITION_KEYS)
        val binding = o.reqString("binding")
        if (!BINDING_RE.matches(binding)) invalid("$field.binding 非法：$binding")
        val present = COMPARATORS.count { o.containsKey(it) }
        if (present != 1) invalid("$field 必须且只能包含一个比较运算符（equals / notEquals / in / exists）")
        if (o.containsKey("equals")) scalarOrInvalid(o["equals"], "$field.equals")
        if (o.containsKey("notEquals")) scalarOrInvalid(o["notEquals"], "$field.notEquals")
        if (o.containsKey("exists")) {
            val b = o["exists"]
            if (b !is JsonPrimitive || b.isString || (b.content != "true" && b.content != "false")) {
                invalid("$field.exists 必须是布尔值")
            }
        }
        if (o.containsKey("in")) {
            val arr = o["in"] as? JsonArray ?: invalid("$field.in 必须是数组")
            if (arr.size > 32) invalid("$field.in 最多 32 项")
            arr.forEach { scalarOrInvalid(it, "$field.in") }
        }
    }

    private fun scalarOrInvalid(el: JsonElement?, field: String) {
        if (el == null || el is JsonNull) return
        if (el is JsonPrimitive) return
        invalid("$field 必须是字符串、数字、布尔值或 null")
    }

    private fun validateToken(value: String, field: String) {
        if (value.isEmpty() || value.length > 64 || !TOKEN_RE.matches(value)) invalid("$field 非法：$value")
    }

    private fun validateIcon(value: String, field: String) {
        if (value.length > 64 || !ICON_RE.matches(value)) invalid("$field 非法：$value")
    }

    private fun requirePermission(permissions: Set<String>, permissionId: String) {
        if (permissionId !in permissions) {
            throw PluginException(PluginErrors.PERMISSION_REQUIRED, "声明该贡献需要先申请权限：$permissionId")
        }
    }

    private fun requireRange(value: Int, min: Int, max: Int, field: String) {
        if (value < min || value > max) invalid("$field 必须在 $min..$max 之间")
    }

    private fun invalid(message: String): Nothing =
        throw PluginException(PluginErrors.INVALID_MANIFEST, message)

    private fun JsonObject.checkKeys(allowed: Set<String>) {
        val unknown = keys.firstOrNull { it !in allowed }
        if (unknown != null) invalid("manifest 含未知字段：$unknown")
    }

    private fun JsonObject.reqString(key: String): String {
        if (!containsKey(key)) invalid("缺少必填字段：$key")
        return optString(key) ?: invalid("字段 $key 必须是字符串")
    }

    private fun JsonObject.optString(key: String): String? {
        val el = this[key] ?: return null
        val p = el as? JsonPrimitive
        if (p == null || !p.isString) invalid("字段 $key 必须是字符串")
        return p.content
    }

    private fun JsonObject.reqObject(key: String): JsonObject {
        if (!containsKey(key)) invalid("缺少必填字段：$key")
        return optObject(key) ?: invalid("字段 $key 必须是对象")
    }

    private fun JsonObject.optObject(key: String): JsonObject? {
        val el = this[key] ?: return null
        return el as? JsonObject ?: invalid("字段 $key 必须是对象")
    }

    private fun JsonObject.reqArray(key: String): JsonArray {
        if (!containsKey(key)) invalid("缺少必填字段：$key")
        return this[key] as? JsonArray ?: invalid("字段 $key 必须是数组")
    }

    private fun JsonObject.optArray(key: String): JsonArray? {
        val el = this[key] ?: return null
        return el as? JsonArray ?: invalid("字段 $key 必须是数组")
    }

    private fun JsonObject.reqInt(key: String): Int {
        if (!containsKey(key)) invalid("缺少必填字段：$key")
        return optInt(key, 0)
    }

    private fun JsonObject.optInt(key: String, default: Int): Int {
        val el = this[key] ?: return default
        val p = el as? JsonPrimitive
        if (p == null || p.isString) invalid("字段 $key 必须是整数")
        return p.content.toIntOrNull() ?: invalid("字段 $key 必须是整数")
    }

    private fun JsonObject.reqLong(key: String): Long {
        if (!containsKey(key)) invalid("缺少必填字段：$key")
        val p = this[key] as? JsonPrimitive
        if (p == null || p.isString) invalid("字段 $key 必须是整数")
        return p.content.toLongOrNull() ?: invalid("字段 $key 必须是整数")
    }
}
