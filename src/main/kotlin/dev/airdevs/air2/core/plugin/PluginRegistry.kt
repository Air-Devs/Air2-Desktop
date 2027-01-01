package dev.airdevs.air2.core.plugin

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.charset.StandardCharsets
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.time.Instant
import java.util.Comparator
import java.util.UUID
import java.util.stream.Collectors

/**
 * 一条已安装插件记录（注册表条目 + 上一版本快照）。
 *
 * 低/中权限沿用键为 (pluginId, permissionId)；高危权限的授权记录绑定 packageHash，
 * 包内容一旦变化（升级 / 重装 / 改内容）即失效并需重新三步确认。
 */
data class PluginInstallation(
    val id: String,
    val manifest: PluginManifest,
    val packageHash: String,
    val installedAt: String,
    val enabled: Boolean = true,
    val lowMediumGrants: List<String> = emptyList(),
    val criticalGrants: List<PluginPermissionGrant> = emptyList(),
    val grantRevision: Int = 0,
    val previousVersion: String? = null,
    val previousManifest: PluginManifest? = null,
    val previousPackageHash: String? = null,
    val previousLowMediumGrants: List<String> = emptyList(),
    val previousCriticalGrants: List<PluginPermissionGrant> = emptyList(),
    val sourceName: String = "从文件导入",
    val lastEnabledChangeAt: String = installedAt,
    val suspectCount: Int = 0,
    val autoDisabled: Boolean = false,
    val tampered: Boolean = false,
    val invalidReason: String? = null,
) {
    val version: String get() = manifest.version

    val hasPrevious: Boolean
        get() = previousManifest != null && previousPackageHash != null && previousVersion != null

    val layer: PluginLayer get() = manifest.layer

    val warnings: List<String> get() = manifest.warnings

    fun isGranted(permissionId: String): Boolean {
        val permission = PluginPermissions.find(permissionId) ?: return false
        return when (permission.risk) {
            PluginRisk.Critical -> criticalGrants.any { it.permissionId == permissionId && it.packageHash == packageHash }
            else -> permissionId in lowMediumGrants
        }
    }

    fun grantedPermissions(): List<String> = manifest.permissions.filter { isGranted(it) }

    fun grantedLowMediumIds(): Set<String> =
        manifest.lowMediumPermissions.map { it.id }.filter { it in lowMediumGrants }.toSet()

    fun grantedCriticalIds(): Set<String> =
        manifest.criticalPermissions.map { it.id }.filter { isGranted(it) }.toSet()

    fun criticalGrantFor(permissionId: String): PluginPermissionGrant? =
        criticalGrants.firstOrNull { it.permissionId == permissionId && it.packageHash == packageHash }

    val hasGrantedCritical: Boolean
        get() = criticalGrants.any { it.packageHash == packageHash && PluginPermissions.isCritical(it.permissionId) }
}

data class PluginRegistryData(
    val formatVersion: Int = PluginRegistryStore.FORMAT_VERSION,
    val seq: Long = 0,
    val userSeq: Long = 0,
    val safeMode: Boolean = false,
    val bootStage: String = "stable",
    val plugins: List<PluginInstallation> = emptyList(),
) {
    fun find(id: String): PluginInstallation? = plugins.firstOrNull { it.id == id }
}

/** 注册表读写：原子替换写；解析失败改名 `.corrupt-<ts>` 并用空表重建，不猜不修。 */
class PluginRegistryStore(val root: Path) {
    private val registryFile: Path = root.resolve("registry.json")
    private val tempFile: Path = root.resolve("registry.json.tmp")
    private val json = Json { ignoreUnknownKeys = false; isLenient = false }

    fun load(): PluginRegistryData {
        if (!Files.exists(registryFile)) return PluginRegistryData()
        return try {
            val text = Files.readString(registryFile, StandardCharsets.UTF_8)
            parseRegistry(text)
        } catch (e: Exception) {
            pluginDiagnostic("注册表解析失败，已改名隔离并按空表重建：${registryFile.fileName}", e)
            quarantineCorrupt()
            PluginRegistryData()
        }
    }

    fun save(data: PluginRegistryData): PluginRegistryData {
        val clean = sanitize(data)
        val next = clean.copy(formatVersion = FORMAT_VERSION, seq = clean.seq + 1)
        val bytes = registryToJson(next).toString().toByteArray(Charsets.UTF_8)
        try {
            Files.createDirectories(root)
            FileChannel.open(
                tempFile,
                StandardOpenOption.CREATE,
                StandardOpenOption.WRITE,
                StandardOpenOption.TRUNCATE_EXISTING,
            ).use { channel ->
                val buffer = ByteBuffer.wrap(bytes)
                while (buffer.hasRemaining()) channel.write(buffer)
                channel.force(true)
            }
            try {
                Files.move(tempFile, registryFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (e: AtomicMoveNotSupportedException) {
                Files.move(tempFile, registryFile, StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (e: IOException) {
            pluginDiagnostic("写入注册表失败", e)
            throw PluginException(PluginErrors.INSTALL_FAILED, "写入注册表失败：${e.message ?: e.javaClass.simpleName}")
        }
        return next
    }

    private fun quarantineCorrupt() {
        runCatching {
            val stamp = System.currentTimeMillis()
            var target = root.resolve("registry.json.corrupt-$stamp")
            var suffix = 1
            while (Files.exists(target)) {
                target = root.resolve("registry.json.corrupt-$stamp-$suffix")
                suffix += 1
            }
            Files.move(registryFile, target)
        }.onFailure { pluginDiagnostic("隔离损坏注册表失败", it) }
    }

    private fun parseRegistry(text: String): PluginRegistryData {
        val obj = json.parseToJsonElement(text) as? JsonObject
            ?: throw IllegalArgumentException("registry 顶层不是 JSON 对象")
        val formatVersion = obj.long("formatVersion")?.toInt()
            ?: throw IllegalArgumentException("registry 缺少 formatVersion")
        if (formatVersion != FORMAT_VERSION) {
            throw IllegalArgumentException("不支持的 registry formatVersion：$formatVersion")
        }
        val pluginsArr = obj.arr("plugins") ?: throw IllegalArgumentException("registry 缺少 plugins")
        val plugins = pluginsArr.map { el ->
            val o = el as? JsonObject ?: throw IllegalArgumentException("plugins 项不是对象")
            parseInstallation(o)
        }
        val parsed = PluginRegistryData(
            formatVersion = FORMAT_VERSION,
            seq = obj.long("seq") ?: 0L,
            userSeq = obj.long("userSeq") ?: 0L,
            safeMode = obj.bool("safeMode") ?: false,
            bootStage = obj.str("bootStage") ?: "stable",
            plugins = plugins,
        )
        return sanitize(parsed)
    }

    private fun parseInstallation(o: JsonObject): PluginInstallation {
        val id = o.str("id") ?: throw IllegalArgumentException("plugin 缺少 id")
        val manifestObj = o.obj("manifest") ?: throw IllegalArgumentException("plugin 缺少 manifest")
        val manifest = PluginManifestParser.parse(manifestObj.toString(), strictHost = false)
        if (manifest.id != id) throw IllegalArgumentException("registry 中 id 与 manifest.id 不一致：$id")
        val packageHash = o.str("packageHash") ?: throw IllegalArgumentException("plugin 缺少 packageHash")
        val installedAt = o.str("installedAt") ?: throw IllegalArgumentException("plugin 缺少 installedAt")
        val previousManifest = o.obj("previousManifest")?.let {
            PluginManifestParser.parse(it.toString(), strictHost = false)
        }
        return PluginInstallation(
            id = id,
            manifest = manifest,
            packageHash = packageHash,
            installedAt = installedAt,
            enabled = o.bool("enabled") ?: true,
            lowMediumGrants = o.strList("lowMediumGrants") ?: emptyList(),
            criticalGrants = o.grantList("criticalGrants"),
            grantRevision = o.long("grantRevision")?.toInt() ?: 0,
            previousVersion = o.str("previousVersion"),
            previousManifest = previousManifest,
            previousPackageHash = o.str("previousPackageHash"),
            previousLowMediumGrants = o.strList("previousLowMediumGrants") ?: emptyList(),
            previousCriticalGrants = o.grantList("previousCriticalGrants"),
            sourceName = o.str("sourceName") ?: "从文件导入",
            lastEnabledChangeAt = o.str("lastEnabledChangeAt") ?: installedAt,
            suspectCount = o.long("suspectCount")?.toInt() ?: 0,
            autoDisabled = o.bool("autoDisabled") ?: false,
            tampered = o.bool("tampered") ?: false,
            invalidReason = o.str("invalidReason"),
        )
    }

    companion object {
        const val FORMAT_VERSION = 1
    }
}

private fun sanitize(data: PluginRegistryData): PluginRegistryData =
    data.copy(formatVersion = PluginRegistryStore.FORMAT_VERSION, plugins = data.plugins.map { sanitizeInstallation(it) })

private fun sanitizeInstallation(installation: PluginInstallation): PluginInstallation {
    val requested = installation.manifest.permissions.toSet()
    val lowMedium = installation.lowMediumGrants
        .filter { id -> id in requested && PluginPermissions.find(id)?.let { it.risk != PluginRisk.Critical } == true }
        .distinct()
    val critical = installation.criticalGrants
        .filter { g -> g.permissionId in requested && PluginPermissions.isCritical(g.permissionId) && g.packageHash == installation.packageHash }
        .distinctBy { it.permissionId }

    val prevManifest = installation.previousManifest
    val prevHash = installation.previousPackageHash
    val prevLow: List<String>
    val prevCritical: List<PluginPermissionGrant>
    if (prevManifest != null && prevHash != null) {
        val prevRequested = prevManifest.permissions.toSet()
        prevLow = installation.previousLowMediumGrants
            .filter { id -> id in prevRequested && PluginPermissions.find(id)?.let { it.risk != PluginRisk.Critical } == true }
            .distinct()
        prevCritical = installation.previousCriticalGrants
            .filter { g -> g.permissionId in prevRequested && PluginPermissions.isCritical(g.permissionId) && g.packageHash == prevHash }
            .distinctBy { it.permissionId }
    } else {
        prevLow = emptyList()
        prevCritical = emptyList()
    }
    return installation.copy(
        lowMediumGrants = lowMedium,
        criticalGrants = critical,
        previousLowMediumGrants = prevLow,
        previousCriticalGrants = prevCritical,
    )
}

private fun registryToJson(data: PluginRegistryData): JsonObject {
    val map = LinkedHashMap<String, JsonElement>()
    map["formatVersion"] = JsonPrimitive(data.formatVersion)
    map["seq"] = JsonPrimitive(data.seq)
    map["userSeq"] = JsonPrimitive(data.userSeq)
    map["safeMode"] = JsonPrimitive(data.safeMode)
    map["bootStage"] = JsonPrimitive(data.bootStage)
    map["plugins"] = JsonArray(data.plugins.map { installationToJson(it) })
    return JsonObject(map)
}

private fun installationToJson(i: PluginInstallation): JsonObject {
    val map = LinkedHashMap<String, JsonElement>()
    map["id"] = JsonPrimitive(i.id)
    map["version"] = JsonPrimitive(i.manifest.version)
    map["manifest"] = i.manifest.raw
    map["packageHash"] = JsonPrimitive(i.packageHash)
    map["installedAt"] = JsonPrimitive(i.installedAt)
    map["enabled"] = JsonPrimitive(i.enabled)
    map["lowMediumGrants"] = JsonArray(i.lowMediumGrants.map { JsonPrimitive(it) })
    map["criticalGrants"] = JsonArray(i.criticalGrants.map { grantToJson(it) })
    map["grantRevision"] = JsonPrimitive(i.grantRevision)
    map["previousVersion"] = i.previousVersion?.let { JsonPrimitive(it) } ?: JsonNull
    map["previousManifest"] = i.previousManifest?.raw ?: JsonNull
    map["previousPackageHash"] = i.previousPackageHash?.let { JsonPrimitive(it) } ?: JsonNull
    map["previousLowMediumGrants"] = JsonArray(i.previousLowMediumGrants.map { JsonPrimitive(it) })
    map["previousCriticalGrants"] = JsonArray(i.previousCriticalGrants.map { grantToJson(it) })
    map["sourceName"] = JsonPrimitive(i.sourceName)
    map["lastEnabledChangeAt"] = JsonPrimitive(i.lastEnabledChangeAt)
    map["suspectCount"] = JsonPrimitive(i.suspectCount)
    map["autoDisabled"] = JsonPrimitive(i.autoDisabled)
    map["tampered"] = JsonPrimitive(i.tampered)
    map["invalidReason"] = i.invalidReason?.let { JsonPrimitive(it) } ?: JsonNull
    return JsonObject(map)
}

private fun grantToJson(grant: PluginPermissionGrant): JsonObject = JsonObject(
    mapOf(
        "permissionId" to JsonPrimitive(grant.permissionId),
        "packageHash" to JsonPrimitive(grant.packageHash),
        "grantedAt" to JsonPrimitive(grant.grantedAt),
        "method" to JsonPrimitive(grant.method),
        "hostVersion" to JsonPrimitive(grant.hostVersion),
    ),
)

private fun JsonElement?.asStrOrNull(): String? =
    (this as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun JsonObject.str(key: String): String? = this[key].asStrOrNull()

private fun JsonObject.bool(key: String): Boolean? {
    val p = this[key] as? JsonPrimitive ?: return null
    if (p.isString) return null
    return when (p.content) {
        "true" -> true
        "false" -> false
        else -> null
    }
}

private fun JsonObject.long(key: String): Long? {
    val p = this[key] as? JsonPrimitive ?: return null
    if (p.isString) return null
    return p.content.toLongOrNull()
}

private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

private fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray

private fun JsonObject.strList(key: String): List<String>? {
    val arr = arr(key) ?: return null
    return arr.mapNotNull { it.asStrOrNull() }
}

private fun JsonObject.grantList(key: String): List<PluginPermissionGrant> {
    val arr = arr(key) ?: return emptyList()
    return arr.mapNotNull { el ->
        val o = el as? JsonObject ?: return@mapNotNull null
        val permissionId = o.str("permissionId") ?: return@mapNotNull null
        val packageHash = o.str("packageHash") ?: return@mapNotNull null
        val grantedAt = o.str("grantedAt") ?: return@mapNotNull null
        PluginPermissionGrant(
            permissionId = permissionId,
            packageHash = packageHash,
            grantedAt = grantedAt,
            method = o.str("method") ?: PluginPermissionGrant.METHOD_THREE_STEP,
            hostVersion = o.str("hostVersion") ?: PluginHost.HOST_VERSION,
        )
    }
}

enum class InstallRelation(val label: String) {
    New("全新安装"),
    Reinstall("同版本同内容（幂等）"),
    Upgrade("升级安装"),
}

/** 导入前检查结果：安装页据此展示详情、权限清单与默认授权建议。 */
data class PluginInspection(
    val manifest: PluginManifest,
    val packageHash: String,
    val archiveSize: Long,
    val existing: PluginInstallation?,
    val relation: InstallRelation,
    val defaultLowMediumGrants: List<String>,
    val warnings: List<String>,
    val criticalPermissions: List<PluginPermission>,
) {
    val isUpgrade: Boolean get() = relation == InstallRelation.Upgrade
}

/**
 * 插件生命周期管理：检查、安装、升级、启停、授权调整、回退与卸载。
 * 注册表是唯一事实来源，目录只是载荷；所有写操作都先落盘再更新内存。
 */
class PluginManager(
    val root: Path = defaultRoot(),
    private val clock: () -> String = { Instant.now().toString() },
) {
    private val store = PluginRegistryStore(root)
    private var data: PluginRegistryData = store.load()

    init {
        cleanStaging()
    }

    val pluginsDir: Path get() = root.resolve("plugins")

    private val stagingRoot: Path get() = root.resolve(".staging")

    fun snapshot(): PluginRegistryData = data

    fun installations(): List<PluginInstallation> = data.plugins

    fun find(id: String): PluginInstallation? = data.find(id)

    /** 从磁盘重新加载注册表（损坏时按隔离并重建空表的规则处理）。 */
    fun reload(): PluginRegistryData {
        data = store.load()
        return data
    }

    /** 确保插件数据根目录存在；供「打开插件目录」等入口调用，UI 不直接操作文件系统。 */
    fun ensureRoot(): Path {
        try {
            Files.createDirectories(root)
        } catch (e: IOException) {
            pluginDiagnostic("创建插件数据目录失败：$root", e)
            throw PluginException(PluginErrors.INSTALL_FAILED, "无法创建插件数据目录：${e.message ?: e.javaClass.simpleName}")
        }
        return root
    }

    fun pluginDir(id: String): Path = pluginsDir.resolve(id)

    /** 非破坏性检查：在独立暂存目录里完成全部校验后清理，不触碰注册表与已装插件。 */
    fun inspect(packageFile: Path): PluginInspection {
        val staging = createStagingDir()
        try {
            val info = PluginPackage.inspect(packageFile, staging.resolve("root"))
            val manifest = info.manifest
            val existing = find(manifest.id)
            val relation = relationFor(manifest, info.packageHash, existing)
            validateDependencies(manifest, data.plugins)
            return PluginInspection(
                manifest = manifest,
                packageHash = info.packageHash,
                archiveSize = info.archiveSize,
                existing = existing,
                relation = relation,
                defaultLowMediumGrants = defaultLowMediumGrants(manifest, existing),
                warnings = manifest.warnings,
                criticalPermissions = manifest.criticalPermissions,
            )
        } finally {
            deleteRecursively(staging)
        }
    }

    /**
     * 安装 / 升级插件包。
     *
     * - [lowMediumGrants] 为 null 时按默认策略：全新安装授予全部低/中权限；升级沿用已授予项并默认开启新增项；
     * - [criticalGrants] 只包含用户在本次安装流程中完成三步确认的高危权限，授权记录绑定新的 packageHash；
     * - 同 id 同版本同 packageHash 幂等返回已有记录（不重新授权、不改注册表）；
     * - [expectedPackageHash] 用于确认安装的包与用户刚刚审查授权的包一致，防止审查后被替换。
     */
    fun install(
        packageFile: Path,
        lowMediumGrants: Set<String>? = null,
        criticalGrants: Set<String> = emptySet(),
        sourceName: String = "从文件导入",
        expectedPackageHash: String? = null,
    ): PluginInstallation {
        val staging = createStagingDir()
        try {
            val info = PluginPackage.inspect(packageFile, staging.resolve("root"))
            if (expectedPackageHash != null && info.packageHash != expectedPackageHash) {
                throw PluginException(PluginErrors.PACKAGE_CHANGED, "插件包在授权后发生变化，请重新校验并授权")
            }
            val manifest = info.manifest
            val existing = find(manifest.id)
            val relation = relationFor(manifest, info.packageHash, existing)
            validateDependencies(manifest, data.plugins)
            if (relation == InstallRelation.Reinstall) {
                return existing!!
            }

            val now = clock()
            val requestedLowMedium = manifest.lowMediumPermissions.map { it.id }.toSet()
            val grantedLowMedium = if (lowMediumGrants == null) {
                defaultLowMediumGrants(manifest, existing)
            } else {
                requestedLowMedium.filter { it in lowMediumGrants }
            }
            val requestedCritical = manifest.criticalPermissions.map { it.id }.toSet()
            val grantedCritical = criticalGrants.filter { it in requestedCritical }
            val criticalRecords = grantedCritical.map { permissionId ->
                PluginPermissionGrant(
                    permissionId = permissionId,
                    packageHash = info.packageHash,
                    grantedAt = now,
                    method = PluginPermissionGrant.METHOD_THREE_STEP,
                    hostVersion = PluginHost.HOST_VERSION,
                )
            }
            val newInstallation = PluginInstallation(
                id = manifest.id,
                manifest = manifest,
                packageHash = info.packageHash,
                installedAt = now,
                enabled = existing?.enabled ?: true,
                lowMediumGrants = grantedLowMedium,
                criticalGrants = criticalRecords,
                grantRevision = (existing?.grantRevision ?: 0) + 1,
                previousVersion = existing?.version,
                previousManifest = existing?.manifest,
                previousPackageHash = existing?.packageHash,
                previousLowMediumGrants = existing?.lowMediumGrants ?: emptyList(),
                previousCriticalGrants = existing?.criticalGrants ?: emptyList(),
                sourceName = sourceName,
                lastEnabledChangeAt = existing?.lastEnabledChangeAt ?: now,
            )

            val pluginRoot = pluginDir(manifest.id)
            val targetDir = pluginRoot.resolve(manifest.version)
            val backupDir = staging.resolve("displaced")
            try {
                Files.createDirectories(pluginRoot)
                if (Files.exists(targetDir)) {
                    Files.move(targetDir, backupDir, StandardCopyOption.REPLACE_EXISTING)
                }
                moveDirectory(staging.resolve("root"), targetDir)
            } catch (e: IOException) {
                pluginDiagnostic("安装文件失败：${manifest.id} ${manifest.version}", e)
                if (Files.exists(backupDir) && !Files.exists(targetDir)) {
                    runCatching { Files.move(backupDir, targetDir) }
                        .onFailure { rollbackError -> pluginDiagnostic("安装失败后恢复旧版本目录失败：${manifest.id}", rollbackError) }
                }
                throw PluginException(PluginErrors.INSTALL_FAILED, "安装文件失败：${e.message ?: e.javaClass.simpleName}")
            }

            val nextData = data.copy(
                plugins = data.plugins.filter { it.id != manifest.id } + newInstallation,
                userSeq = data.userSeq + 1,
            )
            try {
                data = store.save(nextData)
            } catch (e: PluginException) {
                pluginDiagnostic("安装提交注册表失败，正在回滚插件目录：${manifest.id} ${manifest.version}", e)
                deleteRecursively(targetDir)
                if (Files.exists(backupDir)) {
                    runCatching { Files.move(backupDir, targetDir) }
                        .onFailure { rollbackError -> pluginDiagnostic("安装回滚失败，旧版本目录可能丢失：${manifest.id}", rollbackError) }
                }
                throw e
            }

            cleanupOldVersions(manifest.id, listOfNotNull(newInstallation.version, newInstallation.previousVersion))
            return find(manifest.id) ?: newInstallation
        } finally {
            deleteRecursively(staging)
        }
    }

    fun setEnabled(id: String, enabled: Boolean): PluginInstallation? {
        val current = find(id) ?: return null
        if (current.enabled == enabled) return current
        val updated = current.copy(enabled = enabled, lastEnabledChangeAt = clock())
        data = store.save(
            data.copy(
                plugins = data.plugins.map { if (it.id == id) updated else it },
                userSeq = data.userSeq + 1,
            ),
        )
        return find(id)
    }

    /** 全量更新某插件的授权集合（低/中 + 高危）。已有的高危授权记录保留原 grantedAt。 */
    fun updateGrants(
        id: String,
        lowMediumGrants: Set<String>,
        criticalGrants: Set<String>,
        method: String = PluginPermissionGrant.METHOD_THREE_STEP,
    ): PluginInstallation? {
        val current = find(id) ?: return null
        val requestedLowMedium = current.manifest.lowMediumPermissions.map { it.id }.toSet()
        val requestedCritical = current.manifest.criticalPermissions.map { it.id }.toSet()
        val now = clock()
        val newLowMedium = requestedLowMedium.filter { it in lowMediumGrants }
        val newCritical = requestedCritical.filter { it in criticalGrants }.map { permissionId ->
            current.criticalGrants.firstOrNull { it.permissionId == permissionId && it.packageHash == current.packageHash }
                ?: PluginPermissionGrant(
                    permissionId = permissionId,
                    packageHash = current.packageHash,
                    grantedAt = now,
                    method = method,
                    hostVersion = PluginHost.HOST_VERSION,
                )
        }
        val updated = current.copy(
            lowMediumGrants = newLowMedium,
            criticalGrants = newCritical,
            grantRevision = current.grantRevision + 1,
        )
        data = store.save(
            data.copy(
                plugins = data.plugins.map { if (it.id == id) updated else it },
                userSeq = data.userSeq + 1,
            ),
        )
        return find(id)
    }

    /** 回退到上一版本：交换 active / previous 快照，目录已在磁盘上，瞬时完成。 */
    fun rollback(id: String): PluginInstallation? {
        val current = find(id) ?: return null
        val prevManifest = current.previousManifest ?: return null
        val prevHash = current.previousPackageHash ?: return null
        val prevVersion = current.previousVersion ?: prevManifest.version
        if (!Files.isDirectory(pluginDir(id).resolve(prevVersion))) {
            throw PluginException(PluginErrors.ROLLBACK_UNAVAILABLE, "上一版本目录已丢失，无法回退：${current.id} $prevVersion")
        }
        val rolledBack = current.copy(
            manifest = prevManifest,
            packageHash = prevHash,
            lowMediumGrants = current.previousLowMediumGrants,
            criticalGrants = current.previousCriticalGrants.filter { it.packageHash == prevHash },
            grantRevision = current.grantRevision + 1,
            previousVersion = current.version,
            previousManifest = current.manifest,
            previousPackageHash = current.packageHash,
            previousLowMediumGrants = current.lowMediumGrants,
            previousCriticalGrants = current.criticalGrants,
        )
        data = store.save(
            data.copy(
                plugins = data.plugins.map { if (it.id == id) rolledBack else it },
                userSeq = data.userSeq + 1,
            ),
        )
        return find(id)
    }

    /** 卸载：先提交注册表删除条目，再删插件目录；目录删除失败不改变注册表结果，残留目录不会进入注册表。 */
    fun uninstall(id: String): Boolean {
        if (find(id) == null) return false
        data = store.save(
            data.copy(
                plugins = data.plugins.filter { it.id != id },
                userSeq = data.userSeq + 1,
            ),
        )
        deleteRecursively(pluginDir(id))
        return true
    }

    fun defaultLowMediumGrants(manifest: PluginManifest, existing: PluginInstallation?): List<String> {
        val requestedLowMedium = manifest.lowMediumPermissions.map { it.id }
        if (existing == null) return requestedLowMedium
        val carried = existing.lowMediumGrants.toSet()
        val newlyRequested = manifest.permissions.filter { it !in existing.manifest.permissions }.toSet()
        return requestedLowMedium.filter { it in carried || it in newlyRequested }
    }

    private fun relationFor(manifest: PluginManifest, packageHash: String, existing: PluginInstallation?): InstallRelation {
        if (existing == null) return InstallRelation.New
        val cmp = compareVersions(manifest.version, existing.version)
        return when {
            cmp > 0 -> InstallRelation.Upgrade
            cmp == 0 && existing.packageHash == packageHash -> InstallRelation.Reinstall
            cmp == 0 -> throw PluginException(
                PluginErrors.SAME_VERSION_DIFFERENT_CONTENT,
                "同版本内容不同，可能是被替换的包：${manifest.id} ${manifest.version}",
            )
            else -> throw PluginException(
                PluginErrors.DOWNGRADE,
                "默认不允许降级安装：已安装 ${existing.version}，插件包为 ${manifest.version}",
            )
        }
    }

    private fun validateDependencies(manifest: PluginManifest, installed: List<PluginInstallation>) {
        val manifests = LinkedHashMap<String, PluginManifest>()
        for (installation in installed) manifests[installation.id] = installation.manifest
        manifests[manifest.id] = manifest

        for (dep in manifest.depends) {
            if (dep.id == manifest.id) {
                throw PluginException(PluginErrors.DEPENDENCY, "插件不能依赖自身：${dep.id}")
            }
            val target = manifests[dep.id]
                ?: throw PluginException(PluginErrors.DEPENDENCY, "缺少依赖插件：${dep.id}（需要 ${dep.version}）")
            if (!PluginSemverParser.satisfies(target.version, dep.version)) {
                throw PluginException(
                    PluginErrors.DEPENDENCY,
                    "依赖插件 ${dep.id} 版本不满足 ${dep.version}（已安装 ${target.version}）",
                )
            }
        }

        // 循环依赖检测（DFS 三色标记）
        val state = HashMap<String, Int>()
        val stack = ArrayList<String>()
        fun visit(id: String) {
            when (state[id] ?: 0) {
                2 -> return
                1 -> {
                    val cycle = stack.dropWhile { it != id } + id
                    throw PluginException(PluginErrors.DEPENDENCY, "检测到循环依赖：${cycle.joinToString(" → ")}")
                }
            }
            state[id] = 1
            stack.add(id)
            val current = manifests[id]
            if (current != null) {
                for (dep in current.depends) {
                    if (manifests.containsKey(dep.id)) visit(dep.id)
                }
            }
            stack.removeAt(stack.size - 1)
            state[id] = 2
        }
        for (id in manifests.keys.toList()) visit(id)
    }

    private fun createStagingDir(): Path {
        val dir = stagingRoot.resolve(UUID.randomUUID().toString())
        try {
            Files.createDirectories(dir)
        } catch (e: IOException) {
            throw PluginException(PluginErrors.INSTALL_FAILED, "无法创建暂存目录：${e.message ?: e.javaClass.simpleName}")
        }
        return dir
    }

    private fun cleanStaging() {
        if (!Files.isDirectory(stagingRoot)) return
        runCatching {
            Files.list(stagingRoot).use { stream ->
                val iterator = stream.iterator()
                while (iterator.hasNext()) deleteRecursively(iterator.next())
            }
        }.onFailure { pluginDiagnostic("清理暂存目录失败：$stagingRoot", it) }
    }

    private fun cleanupOldVersions(id: String, keep: List<String>) {
        val dir = pluginDir(id)
        if (!Files.isDirectory(dir)) return
        val keepSet = keep.toSet()
        runCatching {
            Files.list(dir).use { stream ->
                val iterator = stream.iterator()
                while (iterator.hasNext()) {
                    val child = iterator.next()
                    if (child.fileName.toString() !in keepSet) deleteRecursively(child)
                }
            }
        }.onFailure { pluginDiagnostic("清理旧版本目录失败：$id（保留 ${keep.joinToString()}）", it) }
    }

    private fun moveDirectory(from: Path, to: Path) {
        try {
            Files.move(from, to, StandardCopyOption.ATOMIC_MOVE)
        } catch (e: AtomicMoveNotSupportedException) {
            Files.move(from, to)
        }
    }

    private fun deleteRecursively(path: Path) {
        if (!Files.exists(path)) return
        runCatching {
            Files.walk(path).use { stream ->
                val items = stream.sorted(Comparator.reverseOrder()).collect(Collectors.toList())
                for (item in items) Files.deleteIfExists(item)
            }
        }.onFailure { pluginDiagnostic("删除目录失败：$path", it) }
    }

    companion object {
        /** 插件数据目录：Windows `%APPDATA%/Air2/Plugins`、macOS `~/Library/Application Support/Air2/Plugins`、Linux `${XDG_DATA_HOME:-~/.local/share}/air2/plugins`。 */
        fun defaultRoot(): Path {
            val os = System.getProperty("os.name").orEmpty().lowercase()
            val home = Path.of(System.getProperty("user.home") ?: ".")
            return when {
                os.contains("win") -> {
                    val appData = System.getenv("APPDATA")?.takeIf { it.isNotBlank() }?.let { Path.of(it) }
                        ?: home.resolve("AppData").resolve("Roaming")
                    appData.resolve("Air2").resolve("Plugins")
                }
                os.contains("mac") || os.contains("darwin") -> home.resolve("Library")
                    .resolve("Application Support")
                    .resolve("Air2")
                    .resolve("Plugins")
                else -> {
                    val xdg = System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }?.let { Path.of(it) }
                        ?: home.resolve(".local").resolve("share")
                    xdg.resolve("air2").resolve("plugins")
                }
            }
        }
    }
}

private fun compareVersions(a: String, b: String): Int {
    val va = PluginSemverParser.parse(a) ?: return a.compareTo(b)
    val vb = PluginSemverParser.parse(b) ?: return a.compareTo(b)
    return va.compareTo(vb)
}

/** 插件子系统诊断日志：桌面端暂无统一日志设施，先统一写 stderr 并带固定前缀便于排查。 */
internal fun pluginDiagnostic(message: String, error: Throwable? = null) {
    val suffix = error?.let { "（${it.javaClass.simpleName}: ${it.message ?: "无详情"}）" }.orEmpty()
    System.err.println("[Air2.Plugins] $message$suffix")
}
