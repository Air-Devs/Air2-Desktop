package dev.airdevs.air2

import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.airdevs.air2.presentation.Air2DesktopApp
import dev.airdevs.air2.presentation.theme.A2Theme
import dev.airdevs.air2.presentation.theme.A2ThemeVariant
import java.awt.Dimension

/**
 * Air2 Desktop 入口
 *
 * 三平台共用一套代码：Windows / Linux / macOS
 */
fun main() = application {
    val windowState = rememberWindowState(
        size = DpSize(1280.dp, 720.dp),
        position = WindowPosition.Aligned(Alignment.Center),
    )

    Window(
        onCloseRequest = ::exitApplication,
        title = "Air2",
        state = windowState,
    ) {
        DisposableEffect(Unit) {
            window.minimumSize = Dimension(960, 600)
            onDispose {}
        }
        A2Theme(
            variant = A2ThemeVariant.Embermire,
            darkTheme = true,
        ) {
            Air2DesktopApp()
        }
    }
}
