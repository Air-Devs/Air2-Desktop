package dev.airdevs.air2.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Air2 MD3 主题
 *
 * 把 [A2ColorScheme] 桥接到 Compose 的 [MaterialTheme]，
 * 同时通过 [LocalA2Colors] 暴露我们自己的语义字段
 * （surfaceContainer 五档在 Material3 里没有直接暴露）。
 */

val LocalA2Colors = staticCompositionLocalOf<A2ColorScheme> {
    error("A2ColorScheme 未提供：请在 A2Theme 内使用")
}

/** 主题枚举 —— 对应 iOS 的五套 + 动态取色 */
enum class A2ThemeVariant(val displayName: String) {
    Embermire("烈焰红棕"),
    Glacier("冰川蓝"),
    VerdantDawn("青野绿"),
    VelvetRose("绛紫玫瑰"),
    UrbanAsh("都市灰"),
    BaselineViolet("紫罗兰"),
    VibrantGreen("翠绿"),
    ExpressiveOrange("落日橙"),
    ContentSakura("樱花粉"),
    TonalTeal("海洋青"),
    Monochrome("极简灰"),
    Dynamic("动态"),
}

/** 按变体 + 亮暗取色板；Dynamic 暂回落 Embermire，后续接系统/壁纸取色。 */
private fun colorSchemeFor(variant: A2ThemeVariant, dark: Boolean): A2ColorScheme {
    return when (variant) {
        A2ThemeVariant.Embermire -> if (dark) A2Palettes.EmbermireDark else A2Palettes.EmbermireLight
        A2ThemeVariant.Glacier -> if (dark) A2Palettes.GlacierDark else A2Palettes.GlacierLight
        A2ThemeVariant.VerdantDawn -> if (dark) A2Palettes.VerdantDawnDark else A2Palettes.VerdantDawnLight
        A2ThemeVariant.VelvetRose -> if (dark) A2Palettes.VelvetRoseDark else A2Palettes.VelvetRoseLight
        A2ThemeVariant.UrbanAsh -> if (dark) A2Palettes.UrbanAshDark else A2Palettes.UrbanAshLight
        A2ThemeVariant.BaselineViolet -> if (dark) A2Palettes.BaselineVioletDark else A2Palettes.BaselineVioletLight
        A2ThemeVariant.VibrantGreen -> if (dark) A2Palettes.VibrantGreenDark else A2Palettes.VibrantGreenLight
        A2ThemeVariant.ExpressiveOrange -> if (dark) A2Palettes.ExpressiveOrangeDark else A2Palettes.ExpressiveOrangeLight
        A2ThemeVariant.ContentSakura -> if (dark) A2Palettes.ContentSakuraDark else A2Palettes.ContentSakuraLight
        A2ThemeVariant.TonalTeal -> if (dark) A2Palettes.TonalTealDark else A2Palettes.TonalTealLight
        A2ThemeVariant.Monochrome -> if (dark) A2Palettes.MonochromeDark else A2Palettes.MonochromeLight
        A2ThemeVariant.Dynamic -> if (dark) A2Palettes.EmbermireDark else A2Palettes.EmbermireLight
    }
}

/** A2ColorScheme → Material3 ColorScheme */
private fun A2ColorScheme.toMaterial3() = if (isDark) {
    darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        error = error,
        onError = onError,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
        background = surface,
        onBackground = onSurface,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceTint = surfaceTint,
        inverseSurface = inverseSurface,
        inverseOnSurface = inverseOnSurface,
        inversePrimary = inversePrimary,
        outline = outline,
        outlineVariant = outlineVariant,
        scrim = scrim,
    )
} else {
    lightColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        error = error,
        onError = onError,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
        background = surface,
        onBackground = onSurface,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceTint = surfaceTint,
        inverseSurface = inverseSurface,
        inverseOnSurface = inverseOnSurface,
        inversePrimary = inversePrimary,
        outline = outline,
        outlineVariant = outlineVariant,
        scrim = scrim,
    )
}

@Composable
fun A2Theme(
    variant: A2ThemeVariant = A2ThemeVariant.Embermire,
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colors = colorSchemeFor(variant, darkTheme)
    CompositionLocalProvider(LocalA2Colors provides colors) {
        MaterialTheme(
            colorScheme = colors.toMaterial3(),
            typography = A2Typography,
            content = content,
        )
    }
}

/** 便捷访问器 */
object A2Colors {
    val current: A2ColorScheme
        @Composable get() = LocalA2Colors.current
}
