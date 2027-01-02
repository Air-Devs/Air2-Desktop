package dev.airdevs.air2.presentation.screens.download

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.airdevs.air2.core.model.DownloadItem
import dev.airdevs.air2.core.repository.DownloadRepository
import dev.airdevs.air2.core.repository.DownloadOptions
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

private val categories = listOf(
    "game" to "游戏版本",
    "loader" to "加载器",
    "mod" to "Mod",
    "modpack" to "整合包",
    "resource" to "资源包",
    "shader" to "光影",
    "datapack" to "数据包",
)

@Composable
fun DownloadScreen(
    repository: DownloadRepository,
    modifier: Modifier = Modifier,
    tasks: List<DownloadTask> = emptyList(),
    instanceNames: List<String> = emptyList(),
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
    var installLoaderVersion by remember { mutableStateOf("") }
    var installApi by remember { mutableStateOf(true) }
    var installTarget by remember { mutableStateOf(instanceNames.firstOrNull().orEmpty()) }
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
    var versionFilter by remember { mutableStateOf("全部") }
    var page by remember { mutableStateOf(0) }
    var listRefresh by remember { mutableStateOf(0) }
    val loaderOptions = listOf("原版", "Fabric", "Forge", "NeoForge", "Quilt")

    fun startInstall(item: DownloadItem) {
        installItem = item
        installName = item.name
        installLoader = if (category == "loader") item.name.substringBefore(" ") else "原版"
        installLoaderVersion = ""
        installApi = true
        installTarget = instanceNames.firstOrNull().orEmpty()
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
                        onValueChange = { query = it; page = 0 },
                        singleLine = true,
                        textStyle = TextStyle(color = colors.onSurface, fontSize = MaterialTheme.typography.bodyMedium.fontSize),
                        cursorBrush = SolidColor(colors.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                A2OutlinedButton("刷新列表", onClick = { repository.reload(); listRefresh++; toast("正在刷新版本列表…") })
                A2OutlinedButton("按 ID 搜索", onClick = { showIdSearch = true })
                A2TonalButton("导入本地整合包", onClick = { showImport = true })
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                categories.forEach { (key, label) ->
                    A2TabButton(label, selected = category == key, onClick = { category = key; versionFilter = "全部"; page = 0 })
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
            if (category == "game") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("版本类型：", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    listOf("全部", "正式版", "快照", "远古版").forEach { tag ->
                        A2TabButton(tag, selected = versionFilter == tag, onClick = { versionFilter = tag; page = 0 })
                    }
                }
            }
            @Suppress("UNUSED_EXPRESSION") listRefresh
            val allItems = repository.list(category)
            val filtered = allItems
                .filter { category != "game" || versionFilter == "全部" || it.tags.contains(versionFilter) }
                .filter { category == "game" || category == "loader" || sourceFilter == "全部" || it.source == sourceFilter }
                .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) || it.description.contains(query, ignoreCase = true) }
            val pageSize = 12
            val pageCount = maxOf(1, (filtered.size + pageSize - 1) / pageSize)
            val safePage = page.coerceIn(0, pageCount - 1)
            val pageItems = filtered.drop(safePage * pageSize).take(pageSize)
            if (allItems.isEmpty()) {
                Box(Modifier.weight(1f)) {
                    StateBox("暂无内容", "下载源正在加载版本列表，请稍候或点击「按 ID 搜索」。", "按 ID 搜索") { showIdSearch = true }
                }
            } else if (filtered.isEmpty()) {
                Box(Modifier.weight(1f)) {
                    StateBox("没有找到匹配内容", "当前搜索词、版本类型或来源筛选下没有结果。", "清空筛选") {
                        query = ""
                        sourceFilter = "全部"
                        versionFilter = "全部"
                        page = 0
                    }
                }
            } else {
                Column(Modifier.weight(1f).fillMaxWidth()) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(pageItems) { item ->
                            DownloadCard(
                                item = item,
                                onClickDetail = { detailItem = item },
                                onClickAction = { startInstall(item) },
                            )
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        A2OutlinedButton("上一页", enabled = safePage > 0, onClick = { page = safePage - 1 })
                        Text("  ${safePage + 1} / $pageCount  （共 ${filtered.size} 个）  ", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                        A2OutlinedButton("下一页", enabled = safePage < pageCount - 1, onClick = { page = safePage + 1 })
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
            Text(currentDetail.description, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            Text(
                listOfNotNull(currentDetail.source.takeIf { it.isNotBlank() }?.let { "来源：$it" }, "版本、依赖与兼容性信息将在接入资源 API 后展示").joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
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
                repository.submit(currentInstall, DownloadOptions(instanceName = if (isGame) installName else "", loader = installLoader, isolated = isolate, loaderVersion = installLoaderVersion, withApi = installApi)).onFailure { toast("下载器尚未接入：${it.message ?: ""}") }
                onAddTask(
                    when {
                        isGame || isModpack -> installName.ifBlank { currentInstall.name }
                        else -> "${currentInstall.name}${if (installTarget.isNotBlank()) " → $installTarget" else ""}"
                    },
                )
                installItem = null
            },
        ) {
            if (isGame) {
                Text("实例名称", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                A2TextField(installName, { installName = it }, placeholder = "例如 1.21.4 原版")
                Text("加载器", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    loaderOptions.forEach { loader ->
                        A2TabButton(loader, selected = installLoader == loader, onClick = { installLoader = loader })
                    }
                }
                if (installLoader != "原版") {
                    Text("加载器版本（留空=最新稳定版）", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                    A2TextField(installLoaderVersion, { installLoaderVersion = it.trim() }, placeholder = "例如 0.16.5 / 52.0.2 / 21.1.72")
                    if (installLoader == "Fabric" || installLoader == "Quilt") {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            A2Switch(checked = installApi, onCheckedChange = { installApi = it })
                            Text("同时安装 API Mod（Modrinth fabric-api）", style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                        }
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
                Text("安装位置：.minecraft/versions/${installName.ifBlank { currentInstall.name }}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            } else {
                Text(if (isLoader) "目标实例 / 游戏版本" else "目标实例", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                if (instanceNames.isEmpty()) {
                    Text("还没有可用实例，请先创建实例。", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                } else {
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
                    if (isLoader) {
                        Text("将安装 ${currentInstall.name} 到：$installTarget（会自动校验与游戏版本的兼容性）", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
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
                    toast("按 ID 搜索（待接入资源 API）：${idSource}:${idText.trim()}")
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
                    Text(item.description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item.tags.forEach { A2Chip(it) }
                Spacer(Modifier.weight(1f))
                if (item.source.isNotBlank()) Text(item.source, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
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
