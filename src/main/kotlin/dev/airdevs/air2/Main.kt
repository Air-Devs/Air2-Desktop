package dev.airdevs.air2

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.airdevs.air2.presentation.Air2DesktopApp
import dev.airdevs.air2.presentation.window.A2WindowController
import dev.airdevs.air2.presentation.window.A2WindowFrame
import java.awt.Dimension

/**
 * Air2 Desktop 入口
 *
 * 三平台共用一套代码：Windows / Linux / macOS
 */
fun main() {
    // Windows 上默认 Direct3D 在部分显卡/DPI 下会出现画面抖动与模糊，改用 OpenGL 渲染后端。
    if (System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true) &&
        System.getProperty("skiko.renderApi").isNullOrBlank()
    ) {
        System.setProperty("skiko.renderApi", "OPENGL")
    }
    runApp()
}

private fun runApp() = application {
    val windowState = rememberWindowState(
        size = DpSize(1280.dp, 720.dp),
        position = WindowPosition.Aligned(Alignment.Center),
    )
    val controllerRef = remember { mutableStateOf<A2WindowController?>(null) }

    Window(
        onCloseRequest = { controllerRef.value?.requestClose() ?: exitApplication() },
        title = "Air2",
        state = windowState,
        undecorated = true,
        resizable = true,
    ) {
        val controller = remember(window) {
            A2WindowController(window, onExit = ::exitApplication)
        }
        controllerRef.value = controller
        DisposableEffect(window) {
            window.minimumSize = Dimension(960, 600)
            onDispose { controller.dispose() }
        }
        A2WindowFrame(controller) {
            Air2DesktopApp(controller = controller)
        }
    }
}
