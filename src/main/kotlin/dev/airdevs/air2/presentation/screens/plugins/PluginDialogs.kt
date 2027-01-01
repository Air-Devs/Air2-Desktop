package dev.airdevs.air2.presentation.screens.plugins

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.airdevs.air2.core.plugin.PluginHash
import dev.airdevs.air2.core.plugin.PluginPermission
import dev.airdevs.air2.presentation.components.A2Card
import dev.airdevs.air2.presentation.components.A2OutlinedButton
import dev.airdevs.air2.presentation.components.A2PrimaryButton
import dev.airdevs.air2.presentation.components.A2TextButton
import dev.airdevs.air2.presentation.theme.A2Colors
import dev.airdevs.air2.presentation.theme.A2Radius
import kotlinx.coroutines.delay

/** 高危权限三步确认中每一步的强制阅读秒数（与 iOS 契约一致）。 */
internal const val CONSENT_SECONDS = 5

/** 模态外框：固定宽度、标题 + 可滚动正文 + 可选固定底部动作区。 */
@Composable
internal fun PluginDialogFrame(
    title: String,
    onDismiss: () -> Unit,
    width: Dp = 640.dp,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = A2Colors.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.width(width),
            color = colors.surfaceContainerHigh,
            shape = RoundedCornerShape(A2Radius.XL),
            tonalElevation = 0.dp,
            shadowElevation = 12.dp,
        ) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content,
                )
                if (actions != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        content = actions,
                    )
                }
            }
        }
    }
}

/** 独立弹窗形态的高危权限三步确认（在已安装插件详情页撤销后重新授权时使用）。 */
@Composable
internal fun CriticalConsentDialog(
    pluginName: String,
    packageHash: String,
    permission: PluginPermission,
    alreadyGrantedCritical: List<String>,
    onCancel: () -> Unit,
    onGranted: () -> Unit,
) {
    PluginDialogFrame(title = "高危权限确认 · ${permission.title}", onDismiss = onCancel, width = 620.dp) {
        CriticalConsentBody(
            permission = permission,
            pluginName = pluginName,
            packageHash = packageHash,
            alreadyGrantedCritical = alreadyGrantedCritical,
            onCancel = onCancel,
            onGranted = onGranted,
        )
    }
}

/**
 * 三步高危授权确认正文，可内嵌在导入对话框里，也可由 [CriticalConsentDialog] 承载。
 * 每一步都重置 5 秒倒计时，倒计时归零前「继续 / 授权」按钮保持禁用。
 */
@Composable
internal fun CriticalConsentBody(
    permission: PluginPermission,
    pluginName: String,
    packageHash: String,
    alreadyGrantedCritical: List<String>,
    onCancel: () -> Unit,
    onGranted: () -> Unit,
) {
    val colors = A2Colors.current
    var step by remember(permission.id) { mutableStateOf(0) }
    var secondsLeft by remember(permission.id, step) { mutableStateOf(CONSENT_SECONDS) }
    LaunchedEffect(permission.id, step) {
        secondsLeft = CONSENT_SECONDS
        while (secondsLeft > 0) {
            delay(1000)
            secondsLeft -= 1
        }
    }
    val ready = secondsLeft == 0

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = when (step) {
                0 -> "第 1 / 3 步 · 这项权限能做什么"
                1 -> "第 2 / 3 步 · 可能造成什么"
                else -> "第 3 / 3 步 · 最后确认"
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.primary,
        )
        when (step) {
            0 -> ConsentStepOperation(permission)
            1 -> ConsentStepHarm(permission, pluginName)
            else -> ConsentStepFinal(pluginName, packageHash, permission, alreadyGrantedCritical)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = if (ready) "已可继续" else "请阅读以上说明，${secondsLeft} 秒后可继续",
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            when (step) {
                0 -> {
                    A2TextButton("取消", onClick = onCancel)
                    A2PrimaryButton("继续", onClick = { step = 1 }, enabled = ready)
                }
                1 -> {
                    A2TextButton("取消", onClick = onCancel)
                    A2PrimaryButton("继续", onClick = { step = 2 }, enabled = ready)
                }
                else -> {
                    A2OutlinedButton("不授权", onClick = onCancel)
                    A2PrimaryButton("我已知晓，授权", onClick = onGranted, enabled = ready)
                }
            }
        }
    }
}

@Composable
private fun ConsentStepOperation(permission: PluginPermission) {
    val colors = A2Colors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            permission.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            modifier = Modifier.weight(1f, fill = false),
        )
        PluginRiskChip(permission.risk)
        PluginMilestoneChip(permission.milestone)
    }
    Text("${permission.id} · 来自「${permission.group}」类", style = MaterialTheme.typography.labelMedium, color = colors.primary)
    Text(permission.summary, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
    A2Card(Modifier.fillMaxWidth(), color = colors.surfaceContainer) {
        Text("允许的操作", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
        permission.allowedOperations.forEach { operation ->
            BulletLine("•", operation, colors.onSurface, colors.primary)
        }
        Text("硬边界", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
        Text(permission.boundary, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun ConsentStepHarm(permission: PluginPermission, pluginName: String) {
    val colors = A2Colors.current
    Text(
        "如果被滥用，「$pluginName」可以借助「${permission.title}」做到：",
        style = MaterialTheme.typography.bodyMedium,
        color = colors.onSurface,
    )
    A2Card(Modifier.fillMaxWidth(), color = colors.surfaceContainer) {
        permission.harmScenarios.forEach { scenario ->
            BulletLine("!", scenario, colors.onSurface, colors.error)
        }
        Text(
            "硬边界：${permission.boundary}",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
    A2Card(Modifier.fillMaxWidth(), color = colors.errorContainer) {
        Text(
            "如果你不确定这个插件为什么需要「${permission.title}」，请取消。",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onErrorContainer,
        )
    }
}

@Composable
private fun ConsentStepFinal(
    pluginName: String,
    packageHash: String,
    permission: PluginPermission,
    alreadyGrantedCritical: List<String>,
) {
    val colors = A2Colors.current
    Text("你即将授予「$pluginName」以下高危权限：", style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
    A2Card(Modifier.fillMaxWidth(), color = colors.surfaceContainer) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                permission.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                modifier = Modifier.weight(1f, fill = false),
            )
            PluginRiskChip(permission.risk)
        }
        Text(permission.id, style = MaterialTheme.typography.labelMedium, color = colors.primary)
        Text(
            "绑定包哈希：${PluginHash.shortHash(packageHash)}",
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            "已授权的高危权限：${alreadyGrantedCritical.joinToString("、").ifEmpty { "无" }}",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
    BulletLine("•", "授权只对当前包内容有效；插件升级或文件变化后需要重新完成三步确认。", colors.onSurfaceVariant, colors.primary)
    BulletLine("•", "你可以随时在插件详情页撤销这项授权，或直接卸载插件。", colors.onSurfaceVariant, colors.primary)
}

@Composable
private fun BulletLine(marker: String, text: String, textColor: Color, markerColor: Color) {
    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(marker, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = markerColor)
        Text(text, style = MaterialTheme.typography.bodySmall, color = textColor, modifier = Modifier.weight(1f))
    }
}
