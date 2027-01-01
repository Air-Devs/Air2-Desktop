package dev.airdevs.air2.presentation.screens.download

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.airdevs.air2.presentation.components.A2Card
import dev.airdevs.air2.presentation.components.A2Chip
import dev.airdevs.air2.presentation.components.A2Dialog
import dev.airdevs.air2.presentation.components.A2IconTile
import dev.airdevs.air2.presentation.components.A2OutlinedButton
import dev.airdevs.air2.presentation.components.A2PrimaryButton
import dev.airdevs.air2.presentation.components.A2SectionTitle
import dev.airdevs.air2.presentation.components.A2Switch
import dev.airdevs.air2.presentation.components.A2TabButton
import dev.airdevs.air2.presentation.components.A2TextField
import dev.airdevs.air2.presentation.components.A2TonalButton
import dev.airdevs.air2.presentation.components.LocalToast
import dev.airdevs.air2.presentation.model.DownloadTask
import dev.airdevs.air2.presentation.settings.rememberPersistedBoolean
import dev.airdevs.air2.presentation.theme.A2Colors
import dev.airdevs.air2.presentation.theme.A2Motion
import dev.airdevs.air2.presentation.theme.A2Radius

private data class DownloadItem(
    val icon: String,
    val name: String,
    val desc: String,
    val tags: List<String>,
    val action: String,
    val source: String = "官方",
    val installed: Boolean = false,
)

private val categories = listOf(
    "game" to "游戏版本",
    "loader" to "加载器",
    "mod" to "Mod",
    "modpack" to "整合包",
    "resource" to "资源包",
    "shader" to "光影",
    "datapack" to "数据包",
)

private val instanceNames = listOf("1.21.1 原版", "Fabulously Optimized", "Create: Above & Beyond", "1.20.4 原版")
private val loaderOptions = listOf("原版", "Fabric", "Forge", "NeoForge", "Quilt")

private val demoData = mapOf(
    "game" to listOf(
        DownloadItem("minecraft", "Minecraft 1.21.4", "最新正式版 · 2024 年 12 月发布 · Java 21", listOf("正式版", "原版"), "安装"),
        DownloadItem("minecraft", "Minecraft 1.21.1", "1.21 系列稳定版，适合 Fabric / NeoForge", listOf("正式版", "原版"), "安装", installed = true),
        DownloadItem("minecraft", "Minecraft 1.20.4", "经典稳定版本，生态成熟", listOf("正式版", "原版"), "安装"),
        DownloadItem("minecraft", "Minecraft 1.16.5", "老版本 · 需要 Java 8", listOf("正式版", "原版"), "安装"),
        DownloadItem("minecraft", "Minecraft 25w02a", "快照版本 · 尝鲜新特性", listOf("快照"), "安装"),
    ),
    "loader" to listOf(
        DownloadItem("fabric", "Fabric Loader", "轻量 Mod 加载器 · 0.16.5", listOf("加载器", "Fabric"), "安装", "官方"),
        DownloadItem("forge", "Forge", "经典 Mod 加载器 · 按游戏版本选择", listOf("加载器", "Forge"), "安装", "官方"),
        DownloadItem("neoforge", "NeoForge", "新一代 Forge 分支 · 1.21.1", listOf("加载器", "NeoForge"), "安装", "官方"),
        DownloadItem("quilt", "Quilt Loader", "Fabric 分支 · 新一代轻量加载器", listOf("加载器", "Quilt"), "安装", "官方"),
        DownloadItem("optifine", "OptiFine", "经典优化与光影支持 · 按游戏版本选择", listOf("加载器", "OptiFine"), "安装", "官方"),
        DownloadItem("cleanroom", "Cleanroom", "适用于老版本的 Mod 加载器", listOf("加载器", "Cleanroom"), "安装", "官方"),
    ),
    "mod" to listOf(
        DownloadItem("mod", "Sodium", "高性能渲染引擎，大幅提升帧率并修复图形问题。", listOf("Fabric", "1.21.1"), "下载", "Modrinth"),
        DownloadItem("shader", "Iris Shaders", "兼容 OptiFine 光影包的高性能光影加载器。", listOf("Fabric", "1.21.1"), "下载", "Modrinth"),
        DownloadItem("mod", "Xaero's Minimap", "功能丰富的小地图与路径点模组。", listOf("Fabric", "Forge"), "下载", "CurseForge"),
        DownloadItem("mod", "JEI", "物品与合成配方查询，Mod 开发者的好帮手。", listOf("Forge", "NeoForge"), "下载", "CurseForge"),
        DownloadItem("mod", "Lithium", "服务端与客户端通用性能优化模组。", listOf("Fabric", "1.21.1"), "下载", "Modrinth", installed = true),
    ),
    "modpack" to listOf(
        DownloadItem("fabric", "Fabulously Optimized", "轻量优化整合包，保留原版体验的同时大幅提升性能。", listOf("Fabric", "1.21.1"), "安装", "Modrinth"),
        DownloadItem("modpack", "Create: Above & Beyond", "以机械动力为核心的专家级科技整合包。", listOf("Forge", "1.18.2"), "安装", "CurseForge"),
        DownloadItem("modpack", "All the Mods 10", "大型综合整合包，包含数百个 Mod。", listOf("NeoForge", "1.21.1"), "安装", "CurseForge"),
        DownloadItem("modpack", "Better MC", "面向冒险与探索的整合包，增强世界与生物。", listOf("Fabric", "1.21.1"), "安装", "CurseForge"),
    ),
    "resource" to listOf(
        DownloadItem("resourcepack", "Fresh Animations", "为原版生物添加流畅动画，提升沉浸感。", listOf("1.21.1", "资源包"), "下载", "Modrinth"),
        DownloadItem("resourcepack", "Faithful 32x", "经典 32x 像素风材质包，保留原版美术风格。", listOf("通用"), "下载", "CurseForge"),
        DownloadItem("resourcepack", "Stay True", "温和改善原版纹理，更自然柔和。", listOf("通用"), "下载", "Modrinth"),
    ),
    "shader" to listOf(
        DownloadItem("shader", "Complementary Reimagined", "自然柔和的光影风格，性能友好，适合日常游玩。", listOf("Iris", "1.21.1"), "下载", "Modrinth"),
        DownloadItem("shader", "BSL Shaders", "色彩饱满、氛围感强的经典光影。", listOf("Iris", "1.21.1"), "下载", "CurseForge"),
        DownloadItem("shader", "Photon Shader", "高保真光照与体积云，画面表现力强。", listOf("Iris", "1.21.1"), "下载", "Modrinth"),
    ),
    "datapack" to listOf(
        DownloadItem("datapack", "Terralith", "大规模地形生成数据包，无需 Mod 即可使用。", listOf("1.21.1", "数据包"), "下载", "Modrinth"),
        DownloadItem("datapack", "Incendium", "改造下界结构的数据包，与 Terralith 兼容。", listOf("1.21.1", "数据包"), "下载", "Modrinth"),
    ),
)

@Composable
fun DownloadScreen(
    modifier: Modifier = Modifier,
    tasks: List<DownloadTask> = emptyList(),
    onAddTask: (String) -> Unit = {},
    onPauseAll: () -> Unit = {},
    onClearDone: () -> Unit = {},
    onOpenTasks: () -> Unit = {},
) {
    val colors = A2Colors.current
    val toast = LocalToast.current
    var detailItem by remember { mutableStateOf<DownloadItem?>(null) }
    var installItem by remember { mutableStateOf<DownloadItem?>(null) }
    var installName by remember { mutableStateOf("") }
    var installLoader by remember { mutableStateOf("原版") }
    var installTarget by remember { mutableStateOf(instanceNames.first()) }
    var isolate by remember { mutableStateOf(true) }
    var showIdSearch by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }
    var idSource by remember { mutableStateOf("Modrinth") }
    var idText by remember { mutableStateOf("") }
    var importPath by remember { mutableStateOf("") }
    val (mirror, setMirror) = rememberPersistedBoolean("download.mirror", true)
    val (verifySha1, setVerifySha1) = rememberPersistedBoolean("download.verifySha1", true)
    var category by remember { mutableStateOf("game") }
    var sourceFilter by remember { mutableStateOf("全部") }
    var query by remember { mutableStateOf("") }
    var state by remember { mutableStateOf("normal") }

    fun startInstall(item: DownloadItem) {
        installItem = item
        installName = item.name
        installLoader = if (category == "loader") item.name.substringBefore(" ") else "原版"
        installTarget = instanceNames.first()
    }

    Row(modifier.fillMaxSize().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier.weight(1f).background(colors.surfaceContainerHigh, RoundedCornerShape(999.dp)).padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    if (query.isEmpty()) {
                        Text("搜索 Mod、整合包、资源包、光影…", style = MaterialTheme.typography.bodyMedium, color = colors.outline)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it; state = "normal" },
                        singleLine = true,
                        textStyle = TextStyle(color = colors.onSurface, fontSize = MaterialTheme.typography.bodyMedium.fontSize),
                        cursorBrush = SolidColor(colors.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                A2OutlinedButton("按 ID 搜索", onClick = { showIdSearch = true })
                A2TonalButton("导入本地整合包", onClick = { showImport = true })
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                categories.forEach { (key, label) ->
                    A2TabButton(label, selected = category == key, onClick = { category = key; state = "normal" })
                }
            }
            if (category != "game" && category != "loader") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("来源：", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    listOf("全部", "Modrinth", "CurseForge").forEach { src ->
                        A2TabButton(src, selected = sourceFilter == src, onClick = { sourceFilter = src })
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("列表状态：", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                listOf("normal" to "正常", "loading" to "加载", "empty" to "空", "error" to "错误").forEach { (key, label) ->
                    A2TabButton(label, selected = state == key, onClick = { state = key })
                }
                Spacer(Modifier.weight(1f))
                Text("点击安装/下载会进入任务队列 → 右上角任务按钮", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
            when (state) {
                "loading" -> {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        repeat(4) {
                            Box(Modifier.fillMaxWidth().height(96.dp).background(colors.surfaceContainer, RoundedCornerShape(A2Radius.L)))
                        }
                    }
                }
                "empty" -> Box(Modifier.weight(1f)) {
                    StateBox("这里还没有内容", "换个分类或搜索关键词，也可以前往 Modrinth / CurseForge 按 ID 查找。", "浏览游戏版本") { category = "game"; state = "normal" }
                }
                "error" -> Box(Modifier.weight(1f)) {
                    StateBox("加载失败", "无法连接到资源源，请检查网络或切换下载源后重试。", "重试") { state = "normal" }
                }
                else -> {
                    val items = demoData[category].orEmpty()
                        .filter { category == "game" || category == "loader" || sourceFilter == "全部" || it.source == sourceFilter }
                        .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) || it.desc.contains(query, ignoreCase = true) }
                    if (items.isEmpty()) {
                        Box(Modifier.weight(1f)) {
                            StateBox("没有找到匹配内容", "当前搜索词或来源筛选下没有结果。", "清空筛选") {
                                query = ""
                                sourceFilter = "全部"
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(items) { item ->
                                DownloadCard(
                                    item = item,
                                    onClickDetail = { detailItem = item },
                                    onClickAction = { startInstall(item) },
                                )
                            }
                        }
                    }
                }
            }
        }

        Column(
            Modifier.width(320.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            A2Card(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("下载队列", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    Spacer(Modifier.weight(1f))
                    A2Chip("${tasks.count { it.status != "done" }} 个任务", containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer)
                }
                Spacer(Modifier.height(10.dp))
                if (tasks.isEmpty()) {
                    Text("暂无任务", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                } else {
                    tasks.take(4).forEachIndexed { index, task ->
                        QueueTask(task)
                        if (index != tasks.take(4).lastIndex) Spacer(Modifier.height(8.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    A2TonalButton("全部暂停", onClick = onPauseAll, modifier = Modifier.weight(1f))
                    A2OutlinedButton("清除完成", onClick = onClearDone, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                A2OutlinedButton("打开全局任务抽屉", onClick = onOpenTasks, modifier = Modifier.fillMaxWidth())
            }
            A2Card(Modifier.fillMaxWidth()) {
                A2SectionTitle("下载源")
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("优先使用镜像源", style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
                        Text("官方源不可用时自动切换 BMCLAPI", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    A2Switch(checked = mirror, onCheckedChange = { setMirror(it); toast(if (it) "已优先使用镜像源" else "已切换为官方源优先") })
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("下载前校验 SHA1", style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
                        Text("文件损坏时自动重新下载", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    A2Switch(checked = verifySha1, onCheckedChange = { setVerifySha1(it); toast(if (it) "已开启下载前 SHA1 校验" else "已关闭下载前 SHA1 校验") })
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
                detailItem = null
                startInstall(currentDetail)
            },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { currentDetail.tags.forEach { A2Chip(it) } }
            Text(currentDetail.desc, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            Text("来源：${currentDetail.source} · 版本、依赖与兼容性信息将在接入资源 API 后展示。", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }

    val currentInstall = installItem
    if (currentInstall != null) {
        val isGame = category == "game"
        val isModpack = category == "modpack"
        val isLoader = category == "loader"
        A2Dialog(
            title = if (isGame) "安装新游戏" else if (isModpack) "安装整合包" else if (isLoader) "安装加载器" else "安装 ${currentInstall.name}",
            onDismiss = { installItem = null },
            confirmText = "开始安装",
            onConfirm = {
                onAddTask(
                    when {
                        isGame || isModpack -> installName.ifBlank { currentInstall.name }
                        isLoader -> "${currentInstall.name} → $installTarget"
                        else -> "${currentInstall.name} → $installTarget"
                    },
                )
                installItem = null
            },
        ) {
            if (isGame) {
                Text("实例名称", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                A2TextField(installName, { installName = it }, placeholder = "1.21.4 原版")
                Text("加载器", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    loaderOptions.forEach { loader ->
                        A2TabButton(loader, selected = installLoader == loader, onClick = { installLoader = loader })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("版本隔离", style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
                        Text("独立 mods / saves / config", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    A2Switch(checked = isolate, onCheckedChange = { isolate = it })
                }
            } else if (isModpack) {
                Text("实例名称", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                A2TextField(installName, { installName = it }, placeholder = currentInstall.name)
                Text("安装位置：.minecraft/instances/${installName.ifBlank { currentInstall.name }}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            } else if (isLoader) {
                Text("目标实例 / 游戏版本", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    instanceNames.forEach { name ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            A2TabButton(name, selected = installTarget == name, onClick = { installTarget = name })
                        }
                    }
                }
                Text("将安装 ${currentInstall.name} 到：${installTarget}（会自动校验与游戏版本的兼容性）", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            } else {
                Text("目标实例", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    instanceNames.forEach { name ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            A2TabButton(name, selected = installTarget == name, onClick = { installTarget = name })
                        }
                    }
                }
                Text("将安装到：${installTarget} · 自动匹配版本与加载器", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }

    if (showIdSearch) {
        A2Dialog(
            title = "按 ID 搜索",
            onDismiss = { showIdSearch = false },
            confirmText = "搜索",
            onConfirm = {
                if (idText.isBlank()) {
                    toast("请输入项目 ID")
                } else {
                    showIdSearch = false
                    onAddTask("${idSource}:${idText.trim()}")
                    idText = ""
                }
            },
        ) {
            Text("选择来源", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("Modrinth", "CurseForge").forEach { src ->
                    A2TabButton(src, selected = idSource == src, onClick = { idSource = src })
                }
            }
            Text("项目 ID 或链接", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            A2TextField(idText, { idText = it }, placeholder = "例如 sodium 或 modrinth.com/mod/sodium")
        }
    }

    if (showImport) {
        A2Dialog(
            title = "导入本地整合包",
            onDismiss = { showImport = false },
            confirmText = "导入",
            onConfirm = {
                if (importPath.isBlank()) {
                    toast("请输入整合包文件路径")
                } else {
                    showImport = false
                    onAddTask("导入整合包：${importPath.substringAfterLast('/').substringAfterLast('\\')}")
                    importPath = ""
                }
            },
        ) {
            Text("支持 CurseForge zip、Modrinth .mrpack、MultiMC 整合包；也可直接把文件拖入窗口。", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            Text("整合包文件路径", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            A2TextField(importPath, { importPath = it }, placeholder = "D:\\Downloads\\pack.mrpack")
        }
    }
}

@Composable
private fun DownloadCard(item: DownloadItem, onClickDetail: () -> Unit, onClickAction: () -> Unit) {
    val colors = A2Colors.current
    A2Card(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                A2IconTile(item.icon, size = 48.dp)
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            item.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (item.installed) {
                            A2Chip("已安装", containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer)
                        }
                    }
                    Text(item.desc, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item.tags.forEach { A2Chip(it) }
                Spacer(Modifier.weight(1f))
                Text(item.source, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                A2TonalButton("详情", onClick = onClickDetail, modifier = Modifier.height(40.dp))
                A2PrimaryButton(if (item.installed) "重新安装" else item.action, onClick = onClickAction, modifier = Modifier.height(40.dp))
            }
        }
    }
}

@Composable
private fun QueueTask(task: DownloadTask) {
    val colors = A2Colors.current
    val progress by animateFloatAsState(task.progress.coerceIn(0f, 1f), A2Motion.enterTween(300), label = "queueProgress")
    val statusLabel = when (task.status) {
        "running" -> "进行中"
        "paused" -> "已暂停"
        "done" -> "已完成"
        else -> "失败"
    }
    Column(Modifier.fillMaxWidth().background(colors.surfaceContainerLow, RoundedCornerShape(A2Radius.M)).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(task.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            A2Chip(
                statusLabel,
                containerColor = if (task.status == "done") colors.tertiaryContainer else if (task.status == "running") colors.primaryContainer else colors.surfaceContainerHigh,
                contentColor = if (task.status == "done") colors.onTertiaryContainer else if (task.status == "running") colors.onPrimaryContainer else colors.onSurfaceVariant,
            )
        }
        Text(task.desc, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(5.dp),
            color = if (task.status == "done") colors.tertiary else colors.primary,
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
