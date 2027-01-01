package dev.airdevs.air2.presentation.window

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/** 无边框窗口的边缘/四角拖拽缩放热区。 */
@Composable
fun A2WindowFrame(
    controller: A2WindowController,
    content: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        content()
        ResizeHandle(controller, A2ResizeEdge.Top, Modifier.align(Alignment.TopCenter).fillMaxWidth().height(5.dp))
        ResizeHandle(controller, A2ResizeEdge.Bottom, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(5.dp))
        ResizeHandle(controller, A2ResizeEdge.Left, Modifier.align(Alignment.CenterStart).fillMaxHeight().width(5.dp))
        ResizeHandle(controller, A2ResizeEdge.Right, Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(5.dp))
        ResizeHandle(controller, A2ResizeEdge.TopLeft, Modifier.align(Alignment.TopStart).width(12.dp).height(12.dp))
        ResizeHandle(controller, A2ResizeEdge.TopRight, Modifier.align(Alignment.TopEnd).width(12.dp).height(12.dp))
        ResizeHandle(controller, A2ResizeEdge.BottomLeft, Modifier.align(Alignment.BottomStart).width(12.dp).height(12.dp))
        ResizeHandle(controller, A2ResizeEdge.BottomRight, Modifier.align(Alignment.BottomEnd).width(12.dp).height(12.dp))
    }
}

@Composable
private fun ResizeHandle(controller: A2WindowController, edge: A2ResizeEdge, modifier: Modifier) {
    Box(
        modifier.pointerInput(edge) {
            detectDragGestures { change, dragAmount ->
                change.consume()
                controller.resizeBy(edge, dragAmount.x, dragAmount.y)
            }
        },
    )
}
