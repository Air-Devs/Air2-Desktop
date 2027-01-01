package dev.airdevs.air2.presentation.screens.plugins

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.airdevs.air2.core.plugin.PluginMilestone
import dev.airdevs.air2.core.plugin.PluginRisk
import dev.airdevs.air2.presentation.components.A2Chip
import dev.airdevs.air2.presentation.theme.A2Colors

/** 风险级语义徽标：低 / 中危用次要色与强调色容器，高危用错误色容器。 */
@Composable
internal fun PluginRiskChip(risk: PluginRisk, modifier: Modifier = Modifier) {
    val colors = A2Colors.current
    val (label, container, content) = when (risk) {
        PluginRisk.Low -> Triple("低危", colors.secondaryContainer, colors.onSecondaryContainer)
        PluginRisk.Medium -> Triple("中危", colors.tertiaryContainer, colors.onTertiaryContainer)
        PluginRisk.Critical -> Triple("高危", colors.errorContainer, colors.onErrorContainer)
    }
    A2Chip(text = label, modifier = modifier, containerColor = container, contentColor = content)
}

/** 桌面端生效里程碑徽标（D0–D4）。 */
@Composable
internal fun PluginMilestoneChip(milestone: PluginMilestone, modifier: Modifier = Modifier) {
    val colors = A2Colors.current
    A2Chip(
        text = milestone.label,
        modifier = modifier,
        containerColor = colors.surfaceContainerHighest,
        contentColor = colors.onSurfaceVariant,
    )
}
