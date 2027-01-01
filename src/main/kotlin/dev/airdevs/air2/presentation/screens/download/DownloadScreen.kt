package dev.airdevs.air2.presentation.screens.download

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.airdevs.air2.presentation.components.A2Card
import dev.airdevs.air2.presentation.components.A2Dialog
import dev.airdevs.air2.presentation.components.A2Switch
import dev.airdevs.air2.presentation.components.LocalToast
import dev.airdevs.air2.presentation.components.A2Chip
import dev.airdevs.air2.presentation.components.A2IconTile
import dev.airdevs.air2.presentation.components.A2OutlinedButton
import dev.airdevs.air2.presentation.components.A2PrimaryButton
import dev.airdevs.air2.presentation.components.A2SectionTitle
import dev.airdevs.air2.presentation.components.A2TabButton
import dev.airdevs.air2.presentation.components.A2TonalButton
import dev.airdevs.air2.presentation.theme.A2Colors
import dev.airdevs.air2.presentation.theme.A2Radius

private data class DownloadItem(
    val icon: String,
    val name: String,
    val desc: String,
    val tags: List<String>,
    val action: String,
)

private val categories = listOf(
    "game" to "游戏版本",
    "mod" to "Mod",
    "modpack" to "整合包",
    "resource" to "资源包",
    "shader" to "光影",
)

private val demoData = mapOf(
    "game" to listOf(
        DownloadItem("minecraft", "Minecraft 1.21.4", "最新正式版 · 2024 年 12 月发布 · Java 21", listOf("正式版", "原版"), "安装"),
        DownloadItem("minecraft", "Minecraft 1.21.1", "1.21 系列稳定版，适合 Fabric / NeoForge", listOf("正式版", "原版"), "安装"),
        DownloadItem("minecraft", "Minecraft 1.20.4", "经典稳定版本，生态成熟", listOf("正式版", "原版"), "安装"),
        DownloadItem("minecraft", "Minecraft 1.16.5", "老版本 · 需要 Java 8", listOf("正式版", "原版"), "安装"),
        DownloadItem("minecraft", "Minecraft 25w02a", "快照版本 · 尝鲜新特性", listOf("快照"), "安装"),
        DownloadItem("fabric", "Fabric Loader", "轻量 Mod 加载器 · 0.16.5", listOf("加载器"), "安装"),
        DownloadItem("forge", "Forge", "经典 Mod 加载器 · 按版本选择", listOf("加载器"), "安装"),
        DownloadItem("neoforge", "NeoForge", "新一代 Forge 分支 · 1.21.1", listOf("加载器"), "安装"),
    ),
    "mod" to listOf(
        DownloadItem("mod", "Sodium", "高性能渲染引擎，大幅提升帧率并修复图形问题。", listOf("Fabric", "1.21.1"), "下载"),
        DownloadItem("shader", "Iris Shaders", "兼容 OptiFine 光影包的高性能光影加载器。", listOf("Fabric", "1.21.1"), "下载"),
        DownloadItem("mod", "Xaero's Minimap", "功能丰富的小地图与路径点模组。", listOf("Fabric", "Forge"), "下载"),
        DownloadItem("mod", "JEI", "物品与合成配方查询，Mod 开发者的好帮手。", listOf("Forge", "NeoForge"), "下载"),
    ),
    "modpack" to listOf(
        DownloadItem("fabric", "Fabulously Optimized", "轻量优化整合包，保留原版体验的同时大幅提升性能。", listOf("Fabric", "1.21.1"), "安装"),
        DownloadItem("modpack", "Create: Above & Beyond", "以机械动力为核心的专家级科技整合包。", listOf("Forge", "1.18.2"), "安装"),
        DownloadItem("modpack", "All the Mods 10", "大型综合整合包，包含数百个 Mod。", listOf("NeoForge", "1.21.1"), "安装"),
        DownloadItem("modpack", "Better MC", "面向冒险与探索的整合包，增强世界与生物。", listOf("Fabric", "1.21.1"), "安装"),
    ),
    "resource" to listOf(
        DownloadItem("resourcepack", "Fresh Animations", "为原版生物添加流畅动画，提升沉浸感。", listOf("1.21.1", "资源包"), "下载"),
        DownloadItem("resourcepack", "Faithful 32x", "经典 32x 像素风材质包，保留原版美术风格。", listOf("通用"), "下载"),
        DownloadItem("resourcepack", "Stay True", "温和改善原版纹理，更自然柔和。", listOf("通用"), "下载"),
    ),
    "shader" to listOf(
        DownloadItem("shader", "Complementary Reimagined", "自然柔和的光影风格，性能友好，适合日常游玩。", listOf("Iris", "1.21.1"), "下载"),
        DownloadItem("shader", "BSL Shaders", "色彩饱满、氛围感强的经典光影。", listOf("Iris", "1.21.1"), "下载"),
        DownloadItem("shader", "Photon Shader", "高保真光照与体积云，画面表现力强。", listOf("Iris", "1.21.1"), "下载"),
    ),
)

@Composable
fun DownloadScreen(modifier: Modifier = Modifier, onAddTask: (String) -> Unit = {}) {
    val colors = A2Colors.current
    val toast = LocalToast.current
    var detailItem by remember { mutableStateOf<DownloadItem?>(null) }
    var mirror by remember { mutableStateOf(true) }
    var category by remember { mutableStateOf("game") }
    var query by remember { mutableStateOf("") }
    var state by remember { mutableStateOf("normal") }

    Row(modifier.fillMaxSize().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).background(colors.surfaceContainerHigh, RoundedCornerShape(999.dp)).padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    if (query.isEmpty()) {
                        Text("搜索 Mod、整合包、资源包、光影…", style = MaterialTheme.typography.bodyMedium, color = colors.outline)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = colors.onSurface, fontSize = MaterialTheme.typography.bodyMedium.fontSize),
                        cursorBrush = SolidColor(colors.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                A2OutlinedButton("按 ID 搜索", onClick = {})
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                categories.forEach { (key, label) ->
                    A2TabButton(label, selected = category == key, onClick = { category = key; state = "normal" })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("列表状态演示：", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                listOf("normal" to "正常", "loading" to "加载", "empty" to "空", "error" to "错误").forEach { (key, label) ->
                    A2TabButton(label, selected = state == key, onClick = { state = key })
                }
            }
            when (state) {
                "loading" -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        repeat(4) {
                            Box(Modifier.fillMaxWidth().height(84.dp).background(colors.surfaceContainer, RoundedCornerShape(A2Radius.L)))
                        }
                    }
                }
                "empty" -> StateBox("这里还没有内容", "换个分类或搜索关键词，也可以前往 Modrinth / CurseForge 按 ID 查找。", "浏览游戏版本") { category = "game"; state = "normal" }
                "error" -> StateBox("加载失败", "无法连接到资源源，请检查网络或切换下载源后重试。", "重试") { state = "normal" }
                else -> {
                    val items = demoData[category].orEmpty().filter {
                        query.isBlank() || it.name.contains(query, ignoreCase = true) || it.desc.contains(query, ignoreCase = true)
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(items) { item ->
                            DownloadCard(
                                item = item,
                                onClickDetail = { detailItem = item },
                                onClickAction = { onAddTask(item.name) },
                            )
                        }
                    }
                }
            }
        }

        Column(
            Modifier.width(300.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            A2Card(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("下载队列", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    Spacer(Modifier.weight(1f))
                    A2Chip("2 个任务", containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer)
                }
                Spacer(Modifier.height(10.dp))
                QueueTask("Fabric 0.16.5", "下载 libraries · 12.4 / 15.8 MB", 0.78f, done = false)
                Spacer(Modifier.height(8.dp))
                QueueTask("Sodium 0.6.5", "已保存到 mods/ · 校验通过", 1f, done = true)
                Spacer(Modifier.height(8.dp))
                QueueTask("1.21.1 assets", "资源索引 · 等待继续", 0.34f, done = false)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    A2TonalButton("全部暂停", onClick = {}, modifier = Modifier.weight(1f))
                    A2OutlinedButton("清除完成", onClick = {}, modifier = Modifier.weight(1f))
                }
            }
            A2Card(Modifier.fillMaxWidth()) {
                A2SectionTitle("下载源")
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("优先使用镜像源", style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
                        Text("官方源不可用时自动切换 BMCLAPI", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    A2Switch(checked = mirror, onCheckedChange = { mirror = it; toast(if (it) "已优先使用镜像源（示例）" else "已切换为官方源优先（示例）") })
                }
            }
        }
    }

    val currentDetail = detailItem
    if (currentDetail != null) {
        A2Dialog(
            title = currentDetail.name,
            onDismiss = { detailItem = null },
            confirmText = currentDetail.action,
            onConfirm = {
                onAddTask(currentDetail.name)
                detailItem = null
            },
        ) {
            Text(currentDetail.desc, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                currentDetail.tags.forEach { A2Chip(it) }
            }
            Text("版本、依赖与兼容性信息将在接入下载核心后从资源源获取。", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun DownloadCard(item: DownloadItem, onClickDetail: () -> Unit, onClickAction: () -> Unit) {
    val colors = A2Colors.current
    A2Card(Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            A2IconTile(item.icon, size = 48.dp)
            Column(Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                Text(item.desc, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item.tags.forEach { A2Chip(it) }
                    Spacer(Modifier.weight(1f))
                    A2TonalButton("详情", onClick = onClickDetail)
                    A2PrimaryButton(item.action, onClick = onClickAction)
                }
            }
        }
    }
}

@Composable
private fun QueueTask(name: String, desc: String, progress: Float, done: Boolean) {
    val colors = A2Colors.current
    Column(Modifier.fillMaxWidth().background(colors.surfaceContainerLow, RoundedCornerShape(A2Radius.M)).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface, modifier = Modifier.weight(1f))
            Text(if (done) "完成" else "${(progress * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
        Text(desc, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(5.dp),
            color = if (done) colors.tertiary else colors.primary,
            trackColor = colors.surfaceContainerHighest,
        )
    }
}

@Composable
private fun StateBox(title: String, desc: String, action: String, onClick: () -> Unit) {
    val colors = A2Colors.current
    A2Card(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            Text(desc, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            A2TonalButton(action, onClick = onClick)
        }
    }
}
