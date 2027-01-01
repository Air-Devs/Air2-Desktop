package dev.airdevs.air2.presentation.screens.plugins

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.airdevs.air2.core.plugin.PluginException
import dev.airdevs.air2.core.plugin.PluginHash
import dev.airdevs.air2.core.plugin.PluginHost
import dev.airdevs.air2.core.plugin.PluginInstallation
import dev.airdevs.air2.core.plugin.PluginManager
import dev.airdevs.air2.core.plugin.PluginManifest
import dev.airdevs.air2.core.plugin.PluginPermission
import dev.airdevs.air2.core.plugin.PluginPermissions
import dev.airdevs.air2.core.plugin.PluginRisk
import dev.airdevs.air2.core.plugin.PluginType
import dev.airdevs.air2.presentation.components.A2Card
import dev.airdevs.air2.presentation.components.A2Chip
import dev.airdevs.air2.presentation.components.A2Dialog
import dev.airdevs.air2.presentation.components.A2IconTile
import dev.airdevs.air2.presentation.components.A2OutlinedButton
import dev.airdevs.air2.presentation.components.A2PrimaryButton
import dev.airdevs.air2.presentation.components.A2SectionTitle
import dev.airdevs.air2.presentation.components.A2SettingsRow
import dev.airdevs.air2.presentation.components.A2Switch
import dev.airdevs.air2.presentation.components.A2TabButton
import dev.airdevs.air2.presentation.components.A2TextButton
import dev.airdevs.air2.presentation.components.A2TonalButton
import dev.airdevs.air2.presentation.components.LocalToast
import dev.airdevs.air2.presentation.theme.A2Colors
import dev.airdevs.air2.presentation.theme.A2Radius
import java.awt.Desktop

private data class RoadmapStage(val code: String, val title: String, val detail: String)

private val ROADMAP_STAGES = listOf(
    RoadmapStage(
        "D0",
        "安装与授权（当前）",
        "导入校验、逐项授权、高危三步确认、注册表、升级保留快照、回退与卸载；不加载任何插件代码。",
    ),
    RoadmapStage(
        "D1",
        "声明式插件",
        "v3 静态页面模型、主题 token、slot 组件、版本装饰与过滤、界面 hide / replace；启用 version.decorate、version.filter、ui.contribute、ui.override。",
    ),
    RoadmapStage(
        "D2",
        "JS 运行时",
        "启动参数与启动属性钩子、实例守卫、动态页面渲染与动作；启用启动类 9 项权限与 instance.guard。",
    ),
    RoadmapStage(
        "D3",
        "深度集成",
        "游戏文件读写、出站网络、插件下载与版本补丁；启用文件类权限、network.http、download.source、download.fetch、version.patch。",
    ),
    RoadmapStage(
        "D4",
        "原生模块",
        "原生库（native.module）与内嵌网页（ui.web）；原生模块必须单独审批并在隔离进程中装载。",
    ),
)

@Composable
fun PluginsScreen(modifier: Modifier = Modifier) {
    val toast = LocalToast.current
    val manager = remember { PluginManager() }
    var refreshKey by remember { mutableStateOf(0) }
    val plugins = remember(refreshKey) { manager.installations() }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableStateOf("installed") }
    var showImport by remember { mutableStateOf(false) }
    var uninstallTarget by remember { mutableStateOf<PluginInstallation?>(null) }
    var rollbackTarget by remember { mutableStateOf<PluginInstallation?>(null) }
    var consentTarget by remember { mutableStateOf<Pair<PluginInstallation, PluginPermission>?>(null) }
    val refresh = { refreshKey += 1 }
    val selected = plugins.firstOrNull { it.id == selectedId }

    Column(modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PluginHeader(
            count = plugins.size,
            onImport = { showImport = true },
            onRefresh = {
                runCatching { manager.reload() }
                    .onSuccess {
                        refresh()
                        toast("插件列表已刷新")
                    }
                    .onFailure { e ->
                        refresh()
                        toast(actionError(e, "刷新失败"))
                    }
            },
            onOpenDir = {
                runCatching {
                    val root = manager.ensureRoot()
                    if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                        Desktop.getDesktop().open(root.toFile())
                    } else {
                        throw IllegalStateException("当前系统不支持打开文件管理器")
                    }
                }.onFailure { e ->
                    val detail = (e as? PluginException)?.display() ?: e.message ?: e.javaClass.simpleName
                    toast("无法打开插件目录：$detail")
                }
            },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            A2TabButton("已安装（${plugins.size}）", selected = tab == "installed", onClick = { tab = "installed" })
            A2TabButton("扩展能力", selected = tab == "extensions", onClick = { tab = "extensions" })
            A2TabButton("安全模型", selected = tab == "security", onClick = { tab = "security" })
        }
        when (tab) {
            "extensions" -> PluginExtensionsTab()
            "security" -> PluginSecurityTab()
            else -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(
                    modifier = Modifier.weight(0.42f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (plugins.isEmpty()) {
                        PluginEmptyState(onImport = { showImport = true })
                    } else {
                        plugins.forEach { plugin ->
                            PluginListItem(
                                plugin = plugin,
                                selected = plugin.id == selectedId,
                                onSelect = { selectedId = plugin.id },
                                onEnabledChange = { enabled ->
                                    runCatching {
                                        checkNotNull(manager.setEnabled(plugin.id, enabled)) { "插件不存在：${plugin.id}" }
                                    }.onSuccess {
                                        toast(if (enabled) "已启用：${plugin.manifest.name}" else "已停用：${plugin.manifest.name}")
                                        refresh()
                                    }.onFailure { e ->
                                        toast(actionError(e, "切换启用状态失败"))
                                        refresh()
                                    }
                                },
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier.weight(0.58f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (selected == null) {
                        PluginRoadmapCard(hasPlugins = plugins.isNotEmpty())
                    } else {
                        PluginDetail(
                            plugin = selected,
                            onToggleLowMedium = { permission, checked ->
                                val nextLow = if (checked) {
                                    selected.grantedLowMediumIds() + permission.id
                                } else {
                                    selected.grantedLowMediumIds() - permission.id
                                }
                                runCatching {
                                    checkNotNull(
                                        manager.updateGrants(selected.id, nextLow, selected.grantedCriticalIds()),
                                    ) { "插件不存在：${selected.id}" }
                                }.onSuccess {
                                    toast(if (checked) "已授予：${permission.title}" else "已撤销：${permission.title}")
                                    refresh()
                                }.onFailure { e ->
                                    toast(actionError(e, "更新授权失败"))
                                    refresh()
                                }
                            },
                            onRequestCritical = { permission -> consentTarget = selected to permission },
                            onRevokeCritical = { permission ->
                                runCatching {
                                    checkNotNull(
                                        manager.updateGrants(
                                            selected.id,
                                            selected.grantedLowMediumIds(),
                                            selected.grantedCriticalIds() - permission.id,
                                        ),
                                    ) { "插件不存在：${selected.id}" }
                                }.onSuccess {
                                    toast("已撤销高危权限：${permission.title}")
                                    refresh()
                                }.onFailure { e ->
                                    toast(actionError(e, "撤销授权失败"))
                                    refresh()
                                }
                            },
                            onRollback = { rollbackTarget = selected },
                            onUninstall = { uninstallTarget = selected },
                        )
                    }
                }
            }
        }
    }

    if (showImport) {
        ImportPluginDialog(
            manager = manager,
            onDismiss = { showImport = false },
            onInstalled = { installed ->
                showImport = false
                selectedId = installed.id
                tab = "installed"
                toast("已安装插件：${installed.manifest.name} ${installed.version}")
                refresh()
            },
        )
    }

    consentTarget?.let { (plugin, permission) ->
        CriticalConsentDialog(
            pluginName = plugin.manifest.name,
            packageHash = plugin.packageHash,
            permission = permission,
            alreadyGrantedCritical = plugin.manifest.criticalPermissions
                .filter { it.id != permission.id && plugin.isGranted(it.id) }
                .map { it.title },
            onCancel = { consentTarget = null },
            onGranted = {
                runCatching {
                    checkNotNull(
                        manager.updateGrants(
                            plugin.id,
                            plugin.grantedLowMediumIds(),
                            plugin.grantedCriticalIds() + permission.id,
                        ),
                    ) { "插件不存在：${plugin.id}" }
                }.onSuccess {
                    toast("已授权高危权限：${permission.title}")
                    consentTarget = null
                    refresh()
                }.onFailure { e ->
                    toast(actionError(e, "授权失败"))
                    consentTarget = null
                    refresh()
                }
            },
        )
    }

    uninstallTarget?.let { plugin ->
        A2Dialog(
            title = "卸载 ${plugin.manifest.name}？",
            onDismiss = { uninstallTarget = null },
            confirmText = "卸载",
            onConfirm = {
                uninstallTarget = null
                runCatching { manager.uninstall(plugin.id) }
                    .onSuccess { removed ->
                        if (removed) {
                            if (selectedId == plugin.id) selectedId = null
                            toast("已卸载：${plugin.manifest.name}")
                        } else {
                            toast("插件已不存在：${plugin.manifest.name}")
                        }
                        refresh()
                    }
                    .onFailure { e ->
                        toast(actionError(e, "卸载失败"))
                        refresh()
                    }
            },
        ) {
            Text(
                "将删除插件 ${plugin.id}（${plugin.version}）的插件目录、全部授权记录与上一版本快照。此操作不可撤销。",
                style = MaterialTheme.typography.bodyMedium,
                color = A2Colors.current.onSurfaceVariant,
            )
        }
    }

    rollbackTarget?.let { plugin ->
        val previous = plugin.previousVersion ?: "上一版本"
        A2Dialog(
            title = "回退到 $previous？",
            onDismiss = { rollbackTarget = null },
            confirmText = "回退",
            onConfirm = {
                rollbackTarget = null
                val result = runCatching { manager.rollback(plugin.id) }
                result.onSuccess { rolled ->
                    toast(if (rolled != null) "已回退到 ${rolled.version}" else "没有可回退的上一版本")
                    refresh()
                }.onFailure { e ->
                    toast(actionError(e, "回退失败"))
                    refresh()
                }
            },
        ) {
            Text(
                "将把 ${plugin.id} 从 ${plugin.version} 回退到 $previous，并恢复上一版本的授权快照。当前版本会保留为新的「上一版本」，可以再次切回。",
                style = MaterialTheme.typography.bodyMedium,
                color = A2Colors.current.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PluginHeader(
    count: Int,
    onImport: () -> Unit,
    onRefresh: () -> Unit,
    onOpenDir: () -> Unit,
) {
    val colors = A2Colors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        A2IconTile(
            icon = Icons.Outlined.Extension,
            size = 48.dp,
            containerColor = colors.primaryContainer,
            tint = colors.onPrimaryContainer,
            contentDescription = "插件",
        )
        Column(Modifier.weight(1f)) {
            Text("插件", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            Text(
                "已安装 $count 个 · 当前里程碑 ${PluginHost.MILESTONE}：安装、权限审查与注册表已接入，插件代码尚未加载",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        A2OutlinedButton("打开插件目录", onClick = onOpenDir)
        A2OutlinedButton("刷新", onClick = onRefresh)
        A2PrimaryButton("导入插件", onClick = onImport)
    }
}

@Composable
private fun PluginEmptyState(onImport: () -> Unit) {
    val colors = A2Colors.current
    A2Card(Modifier.fillMaxWidth(), padding = PaddingValues(20.dp)) {
        A2IconTile(
            icon = Icons.Outlined.Extension,
            size = 44.dp,
            containerColor = colors.primaryContainer,
            tint = colors.onPrimaryContainer,
            contentDescription = null,
        )
        Text(
            "还没有安装任何插件",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            modifier = Modifier.padding(top = 12.dp),
        )
        Text(
            "插件可以添加页面、修改设置、替换或隐藏界面，也会在后续里程碑里参与启动参数、下载源与版本显示。导入 .air2plugin 包后，Air2 会先校验完整性并逐项列出它申请的权限，再由你决定是否安装。",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            "当前为 ${PluginHost.MILESTONE}：只做安装、授权记录与注册表，不会执行插件代码。",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        A2PrimaryButton("导入第一个插件", onClick = onImport, modifier = Modifier.padding(top = 14.dp))
    }
}

@Composable
private fun PluginListItem(
    plugin: PluginInstallation,
    selected: Boolean,
    onSelect: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
) {
    val colors = A2Colors.current
    val manifest = plugin.manifest
    val requested = manifest.permissions.size
    val granted = plugin.grantedPermissions().size
    val criticalTotal = manifest.criticalPermissions.size
    val criticalGranted = manifest.criticalPermissions.count { plugin.isGranted(it.id) }

    A2Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onSelect),
        color = if (selected) colors.surfaceContainerHighest else colors.surfaceContainer,
        padding = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            A2IconTile(
                icon = Icons.Outlined.Extension,
                size = 40.dp,
                containerColor = if (plugin.enabled) colors.primaryContainer else colors.surfaceContainerHigh,
                tint = if (plugin.enabled) colors.onPrimaryContainer else colors.outline,
                contentDescription = null,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        manifest.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    A2Chip("v${manifest.version}")
                }
                Text(
                    manifest.description ?: "作者没有填写描述。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${manifest.author.name}（作者自述）· ${manifest.id}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    A2Chip(
                        text = plugin.layer.label,
                        containerColor = colors.secondaryContainer,
                        contentColor = colors.onSecondaryContainer,
                    )
                    if (!plugin.enabled) {
                        A2Chip("已停用", containerColor = colors.surfaceContainerHigh, contentColor = colors.onSurfaceVariant)
                    }
                    if (plugin.hasGrantedCritical) {
                        A2Chip(
                            text = "已授权高危 $criticalGranted",
                            containerColor = colors.errorContainer,
                            contentColor = colors.onErrorContainer,
                        )
                    } else if (criticalTotal > 0) {
                        A2Chip("含 $criticalTotal 项高危", containerColor = colors.surfaceContainerHigh, contentColor = colors.onSurfaceVariant)
                    }
                }
                if (requested > 0) {
                    Text(
                        "已授权 $granted / 申请 $requested 项权限",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            A2Switch(checked = plugin.enabled, onCheckedChange = onEnabledChange)
        }
    }
}

@Composable
private fun PluginDetail(
    plugin: PluginInstallation,
    onToggleLowMedium: (PluginPermission, Boolean) -> Unit,
    onRequestCritical: (PluginPermission) -> Unit,
    onRevokeCritical: (PluginPermission) -> Unit,
    onRollback: () -> Unit,
    onUninstall: () -> Unit,
) {
    val colors = A2Colors.current
    val manifest = plugin.manifest

    A2Card(Modifier.fillMaxWidth(), color = colors.surfaceContainerHigh, padding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            A2IconTile(
                icon = Icons.Outlined.Extension,
                size = 44.dp,
                containerColor = if (plugin.enabled) colors.primaryContainer else colors.surfaceContainerHighest,
                tint = if (plugin.enabled) colors.onPrimaryContainer else colors.outline,
                contentDescription = null,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    manifest.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${manifest.id} · v${manifest.version} · ${manifest.type.id} 插件",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            A2Chip(plugin.layer.label, containerColor = colors.secondaryContainer, contentColor = colors.onSecondaryContainer)
        }
        Text(
            manifest.description ?: "作者没有填写描述。",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 10.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
            A2Chip(
                text = if (plugin.enabled) "已启用" else "已停用",
                containerColor = if (plugin.enabled) colors.tertiaryContainer else colors.surfaceContainerHighest,
                contentColor = if (plugin.enabled) colors.onTertiaryContainer else colors.onSurfaceVariant,
            )
            A2Chip(if (manifest.type == PluginType.Json) "纯 JSON 声明" else "JS 插件（D2 起加载）")
            if (manifest.formatVersion == 3) A2Chip("v3 页面模型")
        }
        if (plugin.tampered) {
            A2Card(Modifier.fillMaxWidth().padding(top = 10.dp), color = colors.errorContainer, padding = PaddingValues(12.dp)) {
                Text("插件文件完整性校验失败，已被标记为篡改并停止加载。", style = MaterialTheme.typography.bodySmall, color = colors.onErrorContainer)
            }
        }
        plugin.invalidReason?.let { reason ->
            A2Card(Modifier.fillMaxWidth().padding(top = 10.dp), color = colors.errorContainer, padding = PaddingValues(12.dp)) {
                Text("插件当前不可生效：$reason", style = MaterialTheme.typography.bodySmall, color = colors.onErrorContainer)
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).background(colors.surfaceContainer, RoundedCornerShape(A2Radius.M)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("完整性", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
            Text(
                PluginHash.shortHash(plugin.packageHash),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
            )
            Text(plugin.packageHash, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            Text(
                "授权绑定此包哈希；插件升级或包内容变化后，高危权限需要重新完成三步确认。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            Text(
                "作者：${manifest.author.name}（作者自述）· 来源：${plugin.sourceName} · 安装于 ${formatTimestamp(plugin.installedAt)} · 授权修订 r${plugin.grantRevision}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }

    plugin.warnings.forEach { warning ->
        A2Card(Modifier.fillMaxWidth(), color = colors.errorContainer, padding = PaddingValues(12.dp)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Outlined.Warning, contentDescription = null, tint = colors.onErrorContainer, modifier = Modifier.size(20.dp))
                Text(warning, style = MaterialTheme.typography.bodySmall, color = colors.onErrorContainer)
            }
        }
    }

    A2SectionTitle("权限与授权（${manifest.permissions.size}）")
    A2Card(Modifier.fillMaxWidth(), padding = PaddingValues(vertical = 4.dp)) {
        val permissions = manifest.permissions.mapNotNull { PluginPermissions.find(it) }
        if (permissions.isEmpty()) {
            Text(
                "此插件不申请任何权限。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
        permissions.forEachIndexed { index, permission ->
            val granted = plugin.isGranted(permission.id)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            permission.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = colors.onSurface,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        PluginRiskChip(permission.risk)
                    }
                    Text("${permission.id} · ${permission.milestone.code} 生效", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                    Text(permission.summary, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    if (permission.risk == PluginRisk.Critical) {
                        Text(
                            text = if (granted) "已授权：${permission.boundary}" else "高危权限默认关闭；授权需三步确认并绑定当前包哈希。",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (granted) colors.onSurfaceVariant else colors.error,
                        )
                    }
                }
                when (permission.risk) {
                    PluginRisk.Critical -> if (granted) {
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            A2Chip("已授权", containerColor = colors.tertiaryContainer, contentColor = colors.onTertiaryContainer)
                            A2TextButton("撤销", onClick = { onRevokeCritical(permission) }, color = colors.error)
                        }
                    } else {
                        A2TonalButton("授权（三步确认）", onClick = { onRequestCritical(permission) })
                    }
                    else -> A2Switch(checked = granted, onCheckedChange = { onToggleLowMedium(permission, it) })
                }
            }
            if (index != permissions.lastIndex) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(colors.outlineVariant))
            }
        }
    }

    A2SectionTitle("扩展贡献")
    A2Card(Modifier.fillMaxWidth(), padding = PaddingValues(vertical = 4.dp)) {
        contributionRows(manifest).forEach { (title, detail) ->
            A2SettingsRow(title = title, description = detail)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (plugin.hasPrevious) {
            A2OutlinedButton("回退到 ${plugin.previousVersion}", onClick = onRollback)
        }
        A2TextButton("卸载插件", onClick = onUninstall, color = colors.error)
    }
}

private fun contributionRows(manifest: PluginManifest): List<Pair<String, String>> {
    val rows = ArrayList<Pair<String, String>>()
    if (manifest.type == PluginType.Js && manifest.entry != null) {
        rows += "脚本入口" to "${manifest.entry}（D2 JS 运行时接入后才会加载执行）"
    }
    if (manifest.ui.slots.isNotEmpty()) {
        rows += "UI 插槽" to manifest.ui.slots.joinToString("、") { it.slot }
    }
    manifest.ui.theme?.let { theme ->
        rows += "主题 token" to "${theme.tokens.size} 项：${theme.tokens.keys.take(6).joinToString("、")}" +
            if (theme.tokens.size > 6) " 等" else ""
    }
    if (manifest.ui.pages.isNotEmpty()) {
        rows += "插件页面" to manifest.ui.pages.joinToString("；") { "${it.title.display()} → ${it.slot}（${it.mode}）" }
    }
    if (manifest.ui.overrides.isNotEmpty()) {
        rows += "界面覆盖" to manifest.ui.overrides.joinToString("；") { override ->
            "${override.target}（${override.mode}${override.page?.let { " → $it" } ?: ""}）"
        }
    }
    manifest.contributes.versionDecorate?.let { decorate ->
        val parts = listOfNotNull(
            decorate.titleTemplate?.let { "标题 $it" },
            decorate.subtitleTemplate?.let { "副标题 $it" },
            decorate.badge?.display()?.let { "徽标 $it" },
            decorate.icon?.let { "图标 $it" },
        )
        rows += "版本装饰" to parts.joinToString(" · ").ifEmpty { "已声明（未指定模板）" }
    }
    if (manifest.contributes.downloadSources.isNotEmpty()) {
        rows += "下载源候选" to manifest.contributes.downloadSources.joinToString("；") { "${it.name}（优先级 ${it.priority}）" }
    }
    manifest.contributes.versionFilter?.let { filter ->
        rows += "版本过滤" to "隐藏规则 ${filter.hidePatterns.size} 条 · 固定置顶规则 ${filter.pinPatterns.size} 条"
    }
    if (manifest.locales.isNotEmpty()) {
        rows += "本地化文件" to manifest.locales.entries.joinToString("；") { "${it.key} → ${it.value}" }
    }
    if (rows.isEmpty()) {
        rows += "运行时行为" to if (manifest.type == PluginType.Js) {
            "未声明声明式贡献；JS 脚本需要 D2 运行时接入后才会加载。"
        } else {
            "未声明界面或数据贡献。"
        }
    }
    return rows
}

@Composable
private fun PluginRoadmapCard(hasPlugins: Boolean) {
    val colors = A2Colors.current
    A2Card(Modifier.fillMaxWidth(), color = colors.surfaceContainerHigh, padding = PaddingValues(20.dp)) {
        Text(
            if (hasPlugins) "选择一个插件查看详情" else "插件系统路线图",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
        )
        Text(
            "D0 已接入：安装 / 校验 / 逐项授权 / 高危三步确认 / 注册表 / 回退 / 卸载。下列里程碑按依赖顺序推进，权限也只在对应里程碑的运行时接入后才真正生效。",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
        ROADMAP_STAGES.forEach { stage ->
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                A2Chip(
                    text = stage.code,
                    containerColor = if (stage.code == PluginHost.MILESTONE) colors.primaryContainer else colors.surfaceContainerHighest,
                    contentColor = if (stage.code == PluginHost.MILESTONE) colors.onPrimaryContainer else colors.onSurfaceVariant,
                )
                Column(Modifier.weight(1f)) {
                    Text(stage.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = colors.onSurface)
                    Text(stage.detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
    }
}

private fun formatTimestamp(raw: String): String = raw.replace('T', ' ').take(16)

private fun actionError(error: Throwable, fallback: String): String =
    (error as? PluginException)?.display() ?: "$fallback：${error.message ?: error.javaClass.simpleName}"
