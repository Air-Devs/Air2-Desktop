package dev.airdevs.air2.presentation.screens.home

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.airdevs.air2.presentation.components.A2Card
import dev.airdevs.air2.presentation.components.A2Chip
import dev.airdevs.air2.presentation.components.A2IconTile
import dev.airdevs.air2.presentation.components.A2PrimaryButton
import dev.airdevs.air2.presentation.components.A2SectionTitle
import dev.airdevs.air2.presentation.components.LocalToast
import dev.airdevs.air2.presentation.settings.isWindowsPlatform
import dev.airdevs.air2.presentation.theme.A2Colors
import dev.airdevs.air2.presentation.theme.A2Motion
import dev.airdevs.air2.presentation.theme.A2Radius
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class RecentItem(val name: String, val meta: String, val icon: String, val tag: String)

private val recentItems = listOf(
    RecentItem("1.21.1 原版", "原版 · 隔离 · 2 小时前", "minecraft", "1.21.1"),
    RecentItem("Fabulously Optimized", "Fabric 1.21.1 · 42 个 Mod · 昨天", "fabric", "Fabric"),
    RecentItem("Create: Above & Beyond", "Forge 1.18.2 · 整合包 · 3 天前", "modpack", "Forge"),
    RecentItem("1.20.4 原版", "原版 · 1 周前", "minecraft", "1.20.4"),
)

@Composable
fun Air2HomeScreen(
    versionName: String = "1.21.1",
    versionType: String = "原版 · 隔离 · 关闭",
    accountName: String = "yitenchen1234",
    accountType: String = "第三方 (littleskin.cn)",
    onLaunch: () -> Unit = {},
    onOpenAccount: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenVersions: () -> Unit = {},
) {
    val colors = A2Colors.current
    val toast = LocalToast.current
    val scope = rememberCoroutineScope()
    var launchText by remember { mutableStateOf("启动游戏") }
    var launching by remember { mutableStateOf(false) }
    var runtimeTitle by remember { mutableStateOf("运行环境就绪") }
    var runtimeSub by remember { mutableStateOf("已检测到 Java 21 · 内存可用 12.4 GB") }
    var currentVersion by remember { mutableStateOf("$versionName 原版") }
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    fun startLaunch() {
        if (launching) return
        launching = true
        scope.launch {
            val steps = listOf(
                "准备中…" to "正在准备「$currentVersion」",
                "校验中…" to "校验 libraries / assets（SHA1）…",
                "下载缺失…" to "下载 2 个缺失资源（示例）",
                "启动中…" to "正在启动 Java 进程…",
                "游戏运行中" to "「$currentVersion」正在运行 · PID 4821",
            )
            for ((idx, step) in steps.withIndex()) {
                launchText = step.first
                runtimeTitle = if (idx == steps.lastIndex) "游戏运行中" else step.first
                runtimeSub = step.second
                if (idx == steps.lastIndex) toast("启动完成（示例）：$currentVersion")
                delay(700)
            }
            launchText = "启动游戏"
            launching = false
            onLaunch()
        }
    }

    Row(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(
            Modifier.weight(1f).fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Column {
                Text("下午好，$accountName", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                Text("欢迎回到 Air2，今天想玩点什么？", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
            }

            Column {
                A2SectionTitle("最近游玩", action = { Text("全部实例 →", style = MaterialTheme.typography.labelMedium, color = colors.primary, modifier = Modifier.clickable { onOpenVersions() }) })
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    recentItems.chunked(2).forEachIndexed { rowIndex, rowItems ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            rowItems.forEachIndexed { colIndex, item ->
                                val order = rowIndex * 2 + colIndex
                                RecentCard(item, Modifier.weight(1f), entered = entered, order = order) {
                                    currentVersion = item.name
                                    toast("已切换实例：${item.name}")
                                    onOpenVersions()
                                }
                            }
                        }
                    }
                }
            }

            Column {
                A2SectionTitle("快捷入口")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickEntry("下载游戏", "原版 / 加载器", "minecraft", Modifier.weight(1f), entered, 0) { onOpenDownloads() }
                    QuickEntry("整合包", "浏览与导入", "modpack", Modifier.weight(1f), entered, 1) { onOpenDownloads() }
                    QuickEntry("Mod 管理", "启用 / 禁用", "mod", Modifier.weight(1f), entered, 2) { onOpenVersions() }
                    QuickEntry("启动设置", "内存 / Java / 主题", Icons.Outlined.Tune, Modifier.weight(1f), entered, 3) { onOpenSettings() }
                }
            }
        }

        val sideAlpha by animateFloatAsState(if (entered) 1f else 0f, A2Motion.enterTween(320, delayMillis = 120), label = "sideAlpha")
        val sideOffset by animateDpAsState(if (entered) 0.dp else 18.dp, A2Motion.enterTween(320, delayMillis = 120), label = "sideOffset")
        Column(
            Modifier.width(360.dp).graphicsLayer {
                alpha = sideAlpha
                translationY = sideOffset.toPx()
            },
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val useGlass = !isWindowsPlatform
            Surface(
                color = if (useGlass) colors.surfaceContainer.copy(alpha = 0.78f) else colors.surfaceContainer,
                shape = RoundedCornerShape(A2Radius.XL),
                tonalElevation = 0.dp,
                shadowElevation = if (useGlass) 8.dp else 0.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpenAccount() },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            Modifier.size(52.dp).background(colors.primaryContainer, RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Y", color = colors.onPrimaryContainer, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(accountName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                            Text(accountType, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        }
                        Text("›", style = MaterialTheme.typography.titleLarge, color = colors.onSurfaceVariant)
                    }

                    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.outlineVariant.copy(alpha = 0.35f)))

                    Column(
                        Modifier.fillMaxWidth()
                            .background(colors.surfaceContainerHigh, RoundedCornerShape(A2Radius.L))
                            .clickable { onOpenVersions() }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            A2IconTile("minecraft", size = 42.dp, containerColor = colors.primaryContainer)
                            Column(Modifier.weight(1f)) {
                                Text(currentVersion, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(versionType, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            A2Chip("Minecraft $versionName", containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer)
                            A2Chip("Java 21")
                            A2Chip("4 GB")
                        }
                    }

                    A2PrimaryButton(launchText, onClick = { startLaunch() }, modifier = Modifier.fillMaxWidth().height(52.dp), loading = launching)

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("版本管理", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, modifier = Modifier.clickable { onOpenVersions() })
                        Text("打开文件夹", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, modifier = Modifier.clickable { toast("打开实例文件夹（示例）") })
                        Text("启动设置", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, modifier = Modifier.clickable { onOpenSettings() })
                    }
                }
            }

            A2Card(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    A2IconTile("java", size = 38.dp)
                    Column {
                        Text(runtimeTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                        Text(runtimeSub, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
            }
            A2Card(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    A2IconTile(Icons.Outlined.Schedule, size = 38.dp)
                    Column {
                        Text("今日游玩", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                        Text("0 分钟 · 上次启动 2 小时前", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentCard(item: RecentItem, modifier: Modifier = Modifier, entered: Boolean = true, order: Int = 0, onClick: () -> Unit) {
    val colors = A2Colors.current
    val alpha by animateFloatAsState(if (entered) 1f else 0f, A2Motion.enterTween(260, delayMillis = order * 45), label = "recentAlpha")
    val offset by animateDpAsState(if (entered) 0.dp else 14.dp, A2Motion.enterTween(260, delayMillis = order * 45), label = "recentOffset")
    Column(
        modifier
            .graphicsLayer {
                this.alpha = alpha
                translationY = offset.toPx()
            }
            .background(colors.surfaceContainer, RoundedCornerShape(A2Radius.L))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().height(74.dp).background(colors.surfaceContainerHigh, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            A2IconTile(item.icon, size = 44.dp, containerColor = colors.primaryContainer)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(item.meta, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            A2Chip(item.tag, containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer)
        }
    }
}

@Composable
private fun QuickEntry(title: String, subtitle: String, icon: Any, modifier: Modifier = Modifier, entered: Boolean = true, order: Int = 0, onClick: () -> Unit) {
    val colors = A2Colors.current
    val alpha by animateFloatAsState(if (entered) 1f else 0f, A2Motion.enterTween(260, delayMillis = 160 + order * 40), label = "quickAlpha")
    val offset by animateDpAsState(if (entered) 0.dp else 12.dp, A2Motion.enterTween(260, delayMillis = 160 + order * 40), label = "quickOffset")
    Column(
        modifier
            .graphicsLayer {
                this.alpha = alpha
                translationY = offset.toPx()
            }
            .background(colors.surfaceContainer, RoundedCornerShape(A2Radius.M))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when (icon) {
            is String -> A2IconTile(icon, size = 36.dp, containerColor = colors.primaryContainer)
            is ImageVector -> A2IconTile(icon, size = 36.dp, containerColor = colors.primaryContainer)
        }
        Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
    }
}
