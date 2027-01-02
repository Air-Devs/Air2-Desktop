package dev.airdevs.air2.presentation.components

import androidx.compose.foundation.Image
import androidx.compose.material3.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.res.loadImageBitmap
import java.io.File
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.airdevs.air2.presentation.theme.A2Colors

/** 使用 Air2-icons 里的 PNG（放在 src/main/resources/icons/<name>/<name>@3x.png）。 */
@Composable
fun A2Icon(
    name: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    tint: Color? = null,
) {
    if (name.startsWith("file:")) {
        val file = File(name.removePrefix("file:"))
        val bitmap: ImageBitmap? = runCatching { org.jetbrains.skia.Image.makeFromEncoded(file.readBytes()).toComposeImageBitmap() }.getOrNull()
        if (bitmap != null) {
            Image(bitmap = bitmap, contentDescription = contentDescription, modifier = modifier)
            return
        }
    }
    val resolvedTint = tint ?: A2Colors.current.onSurface
    Image(
        painter = painterResource("icons/$name/$name@3x.png"),
        contentDescription = contentDescription,
        modifier = modifier,
        colorFilter = ColorFilter.tint(resolvedTint),
    )
}

/** 图标放在带语义色的圆角容器内（MD3 规范要求，禁止裸放图标）。 */
@Composable
fun A2IconTile(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    containerColor: Color? = null,
    contentDescription: String? = null,
) {
    val bg = containerColor ?: A2Colors.current.surfaceContainerHigh
    Box(
        modifier = modifier
            .size(size)
            .background(bg, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        A2Icon(name, Modifier.size(size * 0.62f), contentDescription)
    }
}

/** 当 Air2-icons 没有对应图标时，使用 Material Design 3 图标放进同样的语义容器。 */
@Composable
fun A2IconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    containerColor: Color? = null,
    contentDescription: String? = null,
    tint: Color? = null,
) {
    val colors = A2Colors.current
    val bg = containerColor ?: colors.surfaceContainerHigh
    Box(
        modifier = modifier
            .size(size)
            .background(bg, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint ?: colors.onSurface,
            modifier = Modifier.size(size * 0.58f),
        )
    }
}
