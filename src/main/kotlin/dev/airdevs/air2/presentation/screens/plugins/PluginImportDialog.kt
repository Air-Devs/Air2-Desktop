package dev.airdevs.air2.presentation.screens.plugins

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.airdevs.air2.core.plugin.InstallRelation
import dev.airdevs.air2.core.plugin.PluginErrors
import dev.airdevs.air2.core.plugin.PluginHost
import dev.airdevs.air2.core.plugin.PluginException
import dev.airdevs.air2.core.plugin.PluginHash
import dev.airdevs.air2.core.plugin.PluginInspection
import dev.airdevs.air2.core.plugin.PluginInstallation
import dev.airdevs.air2.core.plugin.PluginManager
import dev.airdevs.air2.core.plugin.PluginPermission
import dev.airdevs.air2.core.plugin.PluginPermissions
import dev.airdevs.air2.core.plugin.PluginRisk
import dev.airdevs.air2.presentation.components.A2Card
import dev.airdevs.air2.presentation.components.A2Chip
import dev.airdevs.air2.presentation.components.A2OutlinedButton
import dev.airdevs.air2.presentation.components.A2PrimaryButton
import dev.airdevs.air2.presentation.components.A2Switch
import dev.airdevs.air2.presentation.components.A2TextButton
import dev.airdevs.air2.presentation.components.A2TextField
import dev.airdevs.air2.presentation.components.A2TonalButton
import dev.airdevs.air2.presentation.theme.A2Colors
import java.nio.file.Path
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 导入插件对话框：选择 / 输入 .air2plugin 路径 → 非破坏性校验 → 审查权限与风险 →
 * 高危权限逐项三步确认 → 校验 expectedPackageHash 后提交安装。
 */
@Composable
fun ImportPluginDialog(
    manager: PluginManager,
    onDismiss: () -> Unit,
    onInstalled: (PluginInstallation) -> Unit,
) {
    val colors = A2Colors.current
    var pathText by remember { mutableStateOf("") }
    var inspection by remember { mutableStateOf<PluginInspection?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var lowMediumSelected by remember { mutableStateOf(emptySet<String>()) }
    var criticalSelected by remember { mutableStateOf(emptySet<String>()) }
    var consentPermission by remember { mutableStateOf<PluginPermission?>(null) }
    val scope = rememberCoroutineScope()

    fun inspectPath(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || busy) return
        busy = true
        error = null
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { manager.inspect(Path.of(trimmed)) }
                inspection = result
                lowMediumSelected = result.defaultLowMediumGrants.toSet()
                criticalSelected = emptySet()
            } catch (e: PluginException) {
                inspection = null
                error = e.display()
            } catch (e: Exception) {
                inspection = null
                error = "无法读取插件包：${e.message ?: e.javaClass.simpleName}"
            } finally {
                busy = false
            }
        }
    }

    fun confirmInstall(current: PluginInspection) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                val installed = withContext(Dispatchers.IO) {
                    manager.install(
                        packageFile = Path.of(pathText.trim()),
                        lowMediumGrants = lowMediumSelected,
                        criticalGrants = criticalSelected,
                        sourceName = "从文件导入",
                        expectedPackageHash = current.packageHash,
                    )
                }
                onInstalled(installed)
            } catch (e: PluginException) {
                error = e.display()
                if (e.code == PluginErrors.PACKAGE_CHANGED) {
                    inspection = null
                    lowMediumSelected = emptySet()
                    criticalSelected = emptySet()
                }
            } catch (e: Exception) {
                error = "安装失败：${e.message ?: e.javaClass.simpleName}"
            } finally {
                busy = false
            }
        }
    }

    val current = inspection
    val consent = consentPermission
    val title = when {
        consent != null -> "高危权限确认 · ${consent.title}"
        current != null -> "审查插件 · ${current.manifest.name}"
        else -> "导入插件"
    }
    val actions: (@Composable RowScope.() -> Unit)? = when {
        consent != null -> null
        current == null -> {
            {
                A2TextButton("取消", onClick = onDismiss)
            }
        }
        current.relation == InstallRelation.Reinstall -> {
            {
                A2PrimaryButton("关闭", onClick = onDismiss)
            }
        }
        else -> {
            {
                A2TextButton("取消", onClick = onDismiss)
                A2OutlinedButton(
                    text = "重新选择",
                    onClick = {
                        inspection = null
                        error = null
                        criticalSelected = emptySet()
                        lowMediumSelected = emptySet()
                    },
                    enabled = !busy,
                )
                A2PrimaryButton(
                    text = confirmLabel(current, criticalSelected.size),
                    onClick = { confirmInstall(current) },
                    enabled = !busy,
                    loading = busy,
                )
            }
        }
    }

    PluginDialogFrame(
        title = title,
        onDismiss = { if (!busy && consent == null) onDismiss() },
        width = 680.dp,
        actions = actions,
    ) {
        val message = error
        if (message != null) {
            A2Card(Modifier.fillMaxWidth(), color = colors.errorContainer) {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.Warning, contentDescription = null, tint = colors.onErrorContainer, modifier = Modifier.size(20.dp))
                    Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.onErrorContainer)
                }
            }
        }
        when {
            consent != null && current != null -> CriticalConsentBody(
                permission = consent,
                pluginName = current.manifest.name,
                packageHash = current.packageHash,
                alreadyGrantedCritical = current.manifest.criticalPermissions
                    .filter { it.id != consent.id && it.id in criticalSelected }
                    .map { it.title },
                onCancel = { consentPermission = null },
                onGranted = {
                    criticalSelected = criticalSelected + consent.id
                    consentPermission = null
                },
            )
            current == null -> ImportForm(
                pathText = pathText,
                onPathChange = { pathText = it },
                busy = busy,
                onBrowse = {
                    val picked = runCatching { choosePluginFile() }.getOrNull()
                    if (picked != null) {
                        pathText = picked
                        inspectPath(picked)
                    }
                },
                onInspect = { inspectPath(pathText) },
            )
            else -> ImportReview(
                inspection = current,
                lowMediumSelected = lowMediumSelected,
                criticalSelected = criticalSelected,
                onToggleLowMedium = { id, checked ->
                    lowMediumSelected = if (checked) lowMediumSelected + id else lowMediumSelected - id
                },
                onRequestCritical = { consentPermission = it },
                onRevokeCritical = { criticalSelected = criticalSelected - it.id },
            )
        }
    }
}

private fun confirmLabel(inspection: PluginInspection, criticalGrantedCount: Int): String {
    val total = inspection.criticalPermissions.size
    return when {
        total == 0 -> "安装插件"
        criticalGrantedCount == 0 -> "安装（$total 项高危未授权）"
        criticalGrantedCount < total -> "安装（已授权 $criticalGrantedCount 项，${total - criticalGrantedCount} 项未授权）"
        else -> "安装（已授权 $criticalGrantedCount 项高危）"
    }
}

private fun choosePluginFile(): String? {
    val chooser = JFileChooser()
    chooser.dialogTitle = "选择 Air2 插件包"
    chooser.fileFilter = FileNameExtensionFilter("Air2 插件包 (*.air2plugin, *.zip)", "air2plugin", "zip")
    return if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
        chooser.selectedFile?.absolutePath
    } else {
        null
    }
}

@Composable
private fun ImportForm(
    pathText: String,
    onPathChange: (String) -> Unit,
    busy: Boolean,
    onBrowse: () -> Unit,
    onInspect: () -> Unit,
) {
    val colors = A2Colors.current
    Text(
        "选择 .air2plugin 文件后，Air2 会先在独立暂存目录里完成全部校验（包格式、路径安全、文件清单与哈希、权限与组合风险），再把权限清单交给你审查。确认安装前不会改动注册表与已装插件。",
        style = MaterialTheme.typography.bodyMedium,
        color = colors.onSurfaceVariant,
    )
    Text("插件包路径", style = MaterialTheme.typography.labelLarge, color = colors.onSurface)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        A2TextField(
            value = pathText,
            onValueChange = onPathChange,
            modifier = Modifier.weight(1f),
            placeholder = "例如 D:\\plugins\\example.air2plugin",
        )
        A2OutlinedButton("浏览…", onClick = onBrowse, enabled = !busy)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        A2PrimaryButton("校验插件包", onClick = onInspect, enabled = pathText.isNotBlank() && !busy, loading = busy)
        Text(
            "当前为 ${PluginHost.MILESTONE}：安装后只登记与授权，不加载插件代码。",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
    Text(
        "作者名称由插件包自行声明，Air2 不会核验作者身份；请只安装来源可信的插件包。",
        style = MaterialTheme.typography.bodySmall,
        color = colors.onSurfaceVariant,
    )
}

@Composable
private fun ImportReview(
    inspection: PluginInspection,
    lowMediumSelected: Set<String>,
    criticalSelected: Set<String>,
    onToggleLowMedium: (String, Boolean) -> Unit,
    onRequestCritical: (PluginPermission) -> Unit,
    onRevokeCritical: (PluginPermission) -> Unit,
) {
    val colors = A2Colors.current
    val manifest = inspection.manifest

    A2Card(Modifier.fillMaxWidth(), color = colors.surfaceContainer) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                manifest.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                modifier = Modifier.weight(1f, fill = false),
            )
            A2Chip("v${manifest.version}")
            A2Chip(
                text = inspection.relation.label,
                containerColor = if (inspection.isUpgrade) colors.tertiaryContainer else colors.secondaryContainer,
                contentColor = if (inspection.isUpgrade) colors.onTertiaryContainer else colors.onSecondaryContainer,
            )
        }
        Text(
            manifest.description ?: "作者没有填写描述。",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            "${manifest.id} · 类型 ${manifest.type.id} · 包格式 v${manifest.formatVersion} · 层级 ${manifest.layer.label} · 压缩包 ${inspection.archiveSize / 1024} KB",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            "作者：${manifest.author.name}（作者自述）",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp),
        )
        Text(
            "包哈希：${PluginHash.shortHash(inspection.packageHash)}",
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurface,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(inspection.packageHash, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
    }

    A2Card(Modifier.fillMaxWidth(), color = colors.tertiaryContainer) {
        Text(
            "作者名称由插件包自行声明，Air2 不会核验作者身份。安装前请确认插件来源可信。",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onTertiaryContainer,
        )
    }

    if (inspection.relation == InstallRelation.Reinstall) {
        A2Card(Modifier.fillMaxWidth(), color = colors.secondaryContainer) {
            Text(
                "此插件同版本已安装且包内容一致，无需重复安装，现有授权与记录不会改变。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSecondaryContainer,
            )
        }
    }

    if (inspection.isUpgrade) {
        A2Card(Modifier.fillMaxWidth(), color = colors.secondaryContainer) {
            Text(
                "升级覆盖 ${inspection.existing?.version ?: "已安装版本"} → ${manifest.version}",
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSecondaryContainer,
            )
            Text(
                "旧版本会保留为上一版本快照，可在插件详情页回退。低 / 中危权限沿用已授权项并默认开启新增项；已授权的高危权限因包哈希变化全部失效，需要重新完成三步确认。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSecondaryContainer,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }

    inspection.warnings.forEach { warning ->
        A2Card(Modifier.fillMaxWidth(), color = colors.errorContainer) {
            Text(warning, style = MaterialTheme.typography.bodySmall, color = colors.onErrorContainer)
        }
    }

    Text(
        "权限清单（申请 ${manifest.permissions.size} 项 · 已选低 / 中危 ${lowMediumSelected.size} 项 · 已授权高危 ${criticalSelected.size} 项）",
        style = MaterialTheme.typography.labelLarge,
        color = colors.onSurfaceVariant,
        modifier = Modifier.padding(top = 2.dp),
    )

    val permissions = manifest.permissions.mapNotNull { PluginPermissions.find(it) }
    if (permissions.isEmpty()) {
        A2Card(Modifier.fillMaxWidth(), color = colors.surfaceContainer) {
            Text("此插件不申请任何权限。", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
    } else {
        A2Card(Modifier.fillMaxWidth(), color = colors.surfaceContainer, padding = PaddingValues(vertical = 4.dp)) {
            permissions.forEachIndexed { index, permission ->
                val granted = when (permission.risk) {
                    PluginRisk.Critical -> permission.id in criticalSelected
                    else -> permission.id in lowMediumSelected
                }
                ImportPermissionRow(
                    permission = permission,
                    granted = granted,
                    onToggleLowMedium = onToggleLowMedium,
                    onRequestCritical = onRequestCritical,
                    onRevokeCritical = onRevokeCritical,
                )
                if (index != permissions.lastIndex) {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(colors.outlineVariant))
                }
            }
        }
    }
}

@Composable
private fun ImportPermissionRow(
    permission: PluginPermission,
    granted: Boolean,
    onToggleLowMedium: (String, Boolean) -> Unit,
    onRequestCritical: (PluginPermission) -> Unit,
    onRevokeCritical: (PluginPermission) -> Unit,
) {
    val colors = A2Colors.current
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
                    text = if (granted) "已授权：绑定当前包哈希" else "高危权限默认不授权，需三步确认并绑定当前包哈希。",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (granted) colors.tertiary else colors.error,
                )
            }
        }
        if (permission.risk == PluginRisk.Critical) {
            if (granted) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    A2Chip("已授权", containerColor = colors.tertiaryContainer, contentColor = colors.onTertiaryContainer)
                    A2TextButton("撤销", onClick = { onRevokeCritical(permission) }, color = colors.error)
                }
            } else {
                A2TonalButton("授权（三步确认）", onClick = { onRequestCritical(permission) })
            }
        } else {
            A2Switch(checked = granted, onCheckedChange = { onToggleLowMedium(permission.id, it) })
        }
    }
}
