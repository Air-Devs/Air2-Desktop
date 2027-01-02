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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.airdevs.air2.core.model.HomeSummary
import dev.airdevs.air2.core.model.Instance
import dev.airdevs.air2.presentation.components.A2Card
import dev.airdevs.air2.presentation.components.A2Chip
import dev.airdevs.air2.presentation.components.A2IconTile
import dev.airdevs.air2.presentation.components.A2Dialog
import dev.airdevs.air2.presentation.components.A2PrimaryButton
import dev.airdevs.air2.presentation.components.A2SectionTitle
import dev.airdevs.air2.presentation.components.LocalToast
import dev.airdevs.air2.presentation.settings.isWindowsPlatform
import dev.airdevs.air2.presentation.theme.A2Colors
import dev.airdevs.air2.presentation.theme.A2Motion
import dev.airdevs.air2.presentation.theme.A2Radius

@Composable
fun Air2HomeScreen(
    summary: HomeSummary = HomeSummary(),
    onLaunch: () -> Unit = {},
    onOpenAccount: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenVersions: () -> Unit = {},
    onSelectInstance: (String) -> Unit = { onOpenVersions() },
    allInstances: List<dev.airdevs.air2.core.model.Instance> = emptyList(),
) {
    val colors = A2Colors.current
    val toast = LocalToast.current
    var entered by remember { mutableStateOf(false) }
    var showInstancePicker by remember { mutableStateOf(false) }
    var launching by remember { mutableStateOf(false) }
    val account = summary.account
    val current = summary.currentInstance
    val recent = summary.recentInstances
    LaunchedEffect(Unit) { entered = true }

    Row(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(
            Modifier.weight(1f).fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Column {
                Text("欢迎回到 Air2", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                Text("选择一个实例开始游戏", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
            }

            Column {
                A2SectionTitle(
                    "最近游玩",
                    action = {
                        Text(
                            "全部实例 →",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.primary,
                            modifier = Modifier.clickable { onOpenVersions() },
                        )
                    },
                )
                Spacer(Modifier.height(10.dp))
                if (recent.isEmpty()) {
                    EmptyHint("还没有游玩记录", "创建或导入一个实例后，这里会显示最近游玩的实例。")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        recent.chunked(2).forEachIndexed { rowIndex, rowItems ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                rowItems.forEachIndexed { colIndex, item ->
                                    val order = rowIndex * 2 + colIndex
                                    RecentCard(item, Modifier.weight(1f), entered = entered, order = order) {
                                        onSelectInstance(item.id)
                                    }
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
                        if (account != null) {
                            Box(
                                Modifier.size(52.dp).background(colors.primaryContainer, RoundedCornerShape(16.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    account.username.take(1).uppercase(),
                                    color = colors.onPrimaryContainer,
                                    fontWeight = FontWeight.ExtraBold,
                                    style = MaterialTheme.typography.titleLarge,
                                )
                            }
                            Column(Modifier.weight(1f)) {
                                Text(account.username, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                                Text(account.typeLabel, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                        } else {
                            A2IconTile("minecraft", size = 52.dp, containerColor = colors.primaryContainer)
                            Column(Modifier.weight(1f)) {
                                Text("添加账号", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                                Text("登录微软 / 第三方 / 离线账号", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                        }
                        Text("›", style = MaterialTheme.typography.titleLarge, color = colors.onSurfaceVariant)
                    }

                    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.outlineVariant.copy(alpha = 0.35f)))

                    Column(
                        Modifier.fillMaxWidth()
                            .background(colors.surfaceContainerHigh, RoundedCornerShape(A2Radius.L))
                            .clickable { showInstancePicker = true }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            A2IconTile(current?.icon ?: "minecraft", size = 42.dp, containerColor = colors.primaryContainer)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    current?.name ?: "未选择版本",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    current?.let { "${it.gameVersion} · ${it.loader}" } ?: "点击进入版本管理",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                        if (current != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                A2Chip("Minecraft ${current.gameVersion}", containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer)
                                A2Chip(current.javaLabel)
                                if (current.isolated) A2Chip("版本隔离")
                            }
                        }
                    }

                    A2PrimaryButton(
                        text = if (launching) "正在启动…" else "启动游戏",
                        onClick = {
                            if (current == null) {
                                toast("请先选择一个实例")
                            } else {
                                launching = true
                                onLaunch()
                                launching = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        enabled = current != null,
                        loading = launching,
                    )

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("版本管理", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, modifier = Modifier.clickable { onOpenVersions() })
                        Text("打开文件夹", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, modifier = Modifier.clickable {
                            val dir = summary.currentInstance?.gameDir?.takeIf { it.isNotBlank() } ?: dev.airdevs.air2.core.paths.AppPaths.defaultMinecraftDir().toString()
                            runCatching { java.awt.Desktop.getDesktop().open(java.io.File(dir)) }
                                .onFailure { toast("无法打开文件夹：${it.message}") }
                        })
                        Text("启动设置", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, modifier = Modifier.clickable { onOpenSettings() })
                    }
                }
            }

            A2Card(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    A2IconTile("java", size = 38.dp)
                    Column {
                        Text(
                            if (summary.javaReady) "运行环境就绪" else "未检测到 Java 运行时",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                        )
                        Text(
                            summary.javaSummary.ifBlank { if (summary.javaReady) "已就绪" else "请在 设置 → 运行时 中配置 Java" },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
            A2Card(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    A2IconTile(Icons.Outlined.Schedule, size = 38.dp)
                    Column {
                        Text("今日游玩", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                        Text("暂无记录", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
    if (showInstancePicker) {
        dev.airdevs.air2.presentation.components.A2Dialog(
            title = "选择主页实例",
            onDismiss = { showInstancePicker = false },
            confirmText = "进入版本管理",
            onConfirm = { showInstancePicker = false; onOpenVersions() },
            dismissText = "关闭",
        ) {
            if (allInstances.isEmpty()) {
                Text("还没有实例", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            } else {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    allInstances.forEach { inst ->
                        val selected = inst.id == summary.currentInstance?.id
                        Row(
                            Modifier.fillMaxWidth()
                                .background(if (selected) colors.secondaryContainer else colors.surfaceContainer, RoundedCornerShape(A2Radius.M))
                                .clickable { onSelectInstance(inst.id); showInstancePicker = false }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            A2IconTile(inst.icon, size = 32.dp)
                            Column(Modifier.weight(1f)) {
                                Text(inst.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = if (selected) colors.onSecondaryContainer else colors.onSurface)
                                Text(listOf(inst.gameVersion, inst.loader).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                            if (selected) A2Chip("当前", containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyHint(title: String, desc: String) {
    val colors = A2Colors.current
    A2Card(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        }
    }
}


@Composable
private fun RecentCard(item: Instance, modifier: Modifier = Modifier, entered: Boolean = true, order: Int = 0, onClick: () -> Unit) {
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
                Text(
                    listOfNotNull(item.loader.takeIf { it.isNotBlank() }, item.lastPlayed.takeIf { it.isNotBlank() }).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            A2Chip(item.gameVersion, containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer)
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
