package dev.airdevs.air2.presentation.screens.plugins

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.airdevs.air2.core.plugin.PluginHooks
import dev.airdevs.air2.core.plugin.PluginOverrides
import dev.airdevs.air2.core.plugin.PluginPages
import dev.airdevs.air2.core.plugin.PluginPermission
import dev.airdevs.air2.core.plugin.PluginPermissions
import dev.airdevs.air2.core.plugin.PluginRisk
import dev.airdevs.air2.core.plugin.PluginRiskRule
import dev.airdevs.air2.core.plugin.PluginSlots
import dev.airdevs.air2.presentation.components.A2Card
import dev.airdevs.air2.presentation.components.A2Chip
import dev.airdevs.air2.presentation.theme.A2Colors

/** 扩展能力目录：插槽、页面槽位与类型化拦截点。D0 只展示契约。 */
@Composable
internal fun PluginExtensionsTab() {
    val colors = A2Colors.current
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        A2Card(Modifier.fillMaxWidth(), color = colors.surfaceContainerHigh, padding = PaddingValues(20.dp)) {
            Text("扩展点目录", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            CatalogIntroLine("插件通过以下 UI 插槽、页面槽位与类型化拦截点扩展宿主。formatVersion 2 与 iOS 共享基线；formatVersion 3 追加桌面专属位置。")
            CatalogIntroLine("排序键固定为 (priority ↑, layer ↑, pluginId ↑)；同一插件的回调进入独立串行队列，单个回调有超时预算，超时按「不改变宿主状态」处理。")
            CatalogIntroLine("D0 只展示契约目录：安装与授权记录已生效，声明式贡献从 D1 起渲染，JS 运行时钩子从 D2 起执行。")
        }
        CatalogSection("UI 插槽（${PluginSlots.all.size}）") {
            PluginSlots.all.forEachIndexed { index, slot ->
                CatalogEntryRow(
                    title = slot.title,
                    description = slot.description,
                    code = slot.slot,
                    chips = listOf(if (slot.ios) "iOS 兼容" else "桌面扩展", slot.layer.label),
                )
                if (index != PluginSlots.all.lastIndex) CatalogDivider()
            }
        }
        CatalogSection("页面槽位（${PluginPages.all.size}）") {
            PluginPages.all.forEachIndexed { index, page ->
                CatalogEntryRow(
                    title = page.title,
                    description = page.description,
                    code = page.slot,
                    chips = listOf(if (page.ios) "iOS 兼容" else "桌面扩展", page.layer.label),
                )
                if (index != PluginPages.all.lastIndex) CatalogDivider()
            }
        }
        CatalogSection("界面覆盖目标（${PluginOverrides.allTargets.size}）") {
            val iosCount = PluginOverrides.iosTargets.size
            PluginOverrides.allTargets.forEachIndexed { index, target ->
                CatalogEntryRow(
                    title = if (index < iosCount) "iOS 基线目标" else "桌面扩展目标",
                    description = "可 hide 或 replace；replace 需引用 ui.pages 中声明的页面，launch.overlay 仅允许 replace。",
                    code = target,
                    chips = listOf(if (index < iosCount) "iOS 兼容" else "桌面扩展", "需 ui.override"),
                )
                if (index != PluginOverrides.allTargets.lastIndex) CatalogDivider()
            }
        }
        CatalogSection("宿主拦截点（${PluginHooks.all.size}）") {
            PluginHooks.all.forEachIndexed { index, hook ->
                CatalogEntryRow(
                    title = hook.title,
                    description = hook.description,
                    code = hook.id,
                    chips = listOf(
                        hook.kind.label,
                        hook.permission ?: "无需权限",
                        hook.milestone.code,
                        if (hook.ios) "iOS 兼容" else "桌面扩展",
                    ),
                )
                if (index != PluginHooks.all.lastIndex) CatalogDivider()
            }
        }
    }
}

/** 安全模型：权限模型说明、组合风险规则与 24 项权限目录。 */
@Composable
internal fun PluginSecurityTab() {
    val colors = A2Colors.current
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        A2Card(Modifier.fillMaxWidth(), color = colors.surfaceContainerHigh, padding = PaddingValues(20.dp)) {
            Text("权限模型", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            SecurityLine("逐项授权", "安装页逐项列出 manifest 申请的权限：低危 / 中危默认开启、可逐项关闭；高危默认关闭。")
            SecurityLine("高危三步确认", "每项高危权限独立授权：三步说明 + 每步阅读满 $CONSENT_SECONDS 秒；授权记录绑定 packageHash，插件升级或包内容变化后自动失效。")
            SecurityLine("组合风险硬拒", "以下 ${PluginPermissions.hardRejectRules.size} 种权限组合在安装期直接拒装，不能通过授权绕过；另有 ${PluginPermissions.warningRules.size} 条组合提示会在安装页额外展示。")
            SecurityLine("完整性", "包 ≤ 64 MB、解压 ≤ 256 MB、单文件 ≤ 32 MB、压缩比 ≤ 100:1；manifest.files 与包内文件集合双向相等并逐文件校验 SHA-256；拒绝路径穿越、反斜杠、Windows 保留名、嵌套 manifest 与旧版 AIR2SIG.json。")
            SecurityLine("注册表", "注册表原子替换写入；损坏时改名 registry.json.corrupt-<时间戳> 后按空表重建，不猜测、不修补。")
            SecurityLine("授权记录", "低 / 中危授权按插件 id 保存并在升级时沿用；高危授权记录包含 permissionId、packageHash、grantedAt、method 与 hostVersion，可审计。")
        }

        A2Card(Modifier.fillMaxWidth(), color = colors.errorContainer, padding = PaddingValues(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = colors.onErrorContainer, modifier = Modifier.size(22.dp))
                Text("一律不可授予", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onErrorContainer)
            }
            Text(
                "以下能力无论授权多少权限都不会交给插件：",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onErrorContainer,
                modifier = Modifier.padding(top = 6.dp),
            )
            listOf(
                "读取或导出微软 / 第三方账号令牌、密码与完整凭据",
                "访问插件目录与宿主明确开放范围之外的任意本机路径",
                "执行系统命令或启动任意宿主进程",
                "隐藏插件管理入口、插件页面横幅、安全模式横幅、取消启动按钮与启动失败页",
                "修改官方文件下载的完整性校验值",
                "读取宿主日志里的未脱敏令牌（宿主日志统一脱敏）",
            ).forEach { line ->
                Text(
                    "• $line",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onErrorContainer,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        Text(
            "组合风险 · 安装期硬拒装（${PluginPermissions.hardRejectRules.size}）",
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
        )
        A2Card(Modifier.fillMaxWidth(), padding = PaddingValues(vertical = 4.dp)) {
            PluginPermissions.hardRejectRules.forEachIndexed { index, rule ->
                RiskRuleRow(rule, colors.errorContainer, colors.onErrorContainer)
                if (index != PluginPermissions.hardRejectRules.lastIndex) CatalogDivider()
            }
        }

        Text(
            "组合风险 · 安装页额外提示（${PluginPermissions.warningRules.size}）",
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
        )
        A2Card(Modifier.fillMaxWidth(), padding = PaddingValues(vertical = 4.dp)) {
            PluginPermissions.warningRules.forEachIndexed { index, rule ->
                RiskRuleRow(rule, colors.tertiaryContainer, colors.onTertiaryContainer)
                if (index != PluginPermissions.warningRules.lastIndex) CatalogDivider()
            }
        }

        Text(
            "权限目录（${PluginPermissions.all.size} 项）",
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
        )
        PluginPermissions.grouped().forEach { (group, permissions) ->
            CatalogSection("$group（${permissions.size}）") {
                permissions.forEachIndexed { index, permission ->
                    PermissionCatalogRow(permission)
                    if (index != permissions.lastIndex) CatalogDivider()
                }
            }
        }
    }
}

@Composable
private fun CatalogIntroLine(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = A2Colors.current.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
private fun SecurityLine(title: String, description: String) {
    val colors = A2Colors.current
    Column(Modifier.padding(top = 8.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = colors.onSurface)
        Text(description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun CatalogSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = A2Colors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
        )
        A2Card(Modifier.fillMaxWidth(), padding = PaddingValues(vertical = 4.dp), content = content)
    }
}

@Composable
private fun CatalogDivider() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(A2Colors.current.outlineVariant))
}

@Composable
private fun CatalogEntryRow(title: String, description: String, code: String, chips: List<String>) {
    val colors = A2Colors.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(code, style = MaterialTheme.typography.labelMedium, color = colors.primary)
        }
        Text(description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            chips.forEach { chip -> A2Chip(chip) }
        }
    }
}

@Composable
private fun RiskRuleRow(rule: PluginRiskRule, chipContainer: Color, chipContent: Color) {
    val colors = A2Colors.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        rule.allOf.chunked(3).forEach { chunk ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                chunk.forEach { id -> A2Chip(id, containerColor = chipContainer, contentColor = chipContent) }
            }
        }
        if (rule.anyOf.isNotEmpty()) {
            Text("并且至少包含以下一项：", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            rule.anyOf.chunked(3).forEach { chunk ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    chunk.forEach { id -> A2Chip(id, containerColor = chipContainer, contentColor = chipContent) }
                }
            }
        }
        Text(rule.reason, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun PermissionCatalogRow(permission: PluginPermission) {
    val colors = A2Colors.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                permission.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
                modifier = Modifier.weight(1f, fill = false),
            )
            PluginRiskChip(permission.risk)
            PluginMilestoneChip(permission.milestone)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(permission.id, style = MaterialTheme.typography.labelMedium, color = colors.primary)
            A2Chip(if (permission.id in PluginPermissions.jsonPluginIds) "纯 JSON 可用" else "仅 JS 插件可申请")
            if (permission.risk == PluginRisk.Critical) A2Chip("三步确认 + 绑定哈希")
        }
        Text(permission.summary, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        Text("边界：${permission.boundary}", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
    }
}
