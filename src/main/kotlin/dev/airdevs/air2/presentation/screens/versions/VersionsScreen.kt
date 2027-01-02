package dev.airdevs.air2.presentation.screens.versions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.airdevs.air2.core.model.ContentEntry
import dev.airdevs.air2.core.model.CrashReport
import dev.airdevs.air2.core.model.Instance
import dev.airdevs.air2.core.model.LogEntry
import dev.airdevs.air2.core.model.ModEntry
import dev.airdevs.air2.core.model.WorldEntry
import dev.airdevs.air2.core.repository.InstanceRepository
import dev.airdevs.air2.presentation.components.A2Card
import dev.airdevs.air2.presentation.components.A2Chip
import dev.airdevs.air2.presentation.components.A2Dialog
import dev.airdevs.air2.presentation.components.A2IconTile
import dev.airdevs.air2.presentation.components.A2OutlinedButton
import dev.airdevs.air2.presentation.components.A2PrimaryButton
import dev.airdevs.air2.presentation.components.A2SectionTitle
import dev.airdevs.air2.presentation.components.A2Switch
import dev.airdevs.air2.presentation.components.A2TabButton
import dev.airdevs.air2.presentation.components.A2TextButton
import dev.airdevs.air2.presentation.components.A2TextField
import dev.airdevs.air2.presentation.components.A2TonalButton
import dev.airdevs.air2.presentation.components.LocalToast
import dev.airdevs.air2.presentation.theme.A2Colors
import dev.airdevs.air2.presentation.theme.A2Radius
import dev.airdevs.air2.presentation.settings.A2SettingsStore
import dev.airdevs.air2.presentation.settings.rememberPersistedString
import dev.airdevs.air2.core.java.JvmPresets
import dev.airdevs.air2.core.paths.AppPaths
import dev.airdevs.air2.core.paths.GameDirectoryManager
import dev.airdevs.air2.core.runtime.JavaRuntimeDetector
import dev.airdevs.air2.core.crash.CrashAnalyzer
import dev.airdevs.air2.core.diagnostics.Redactor

private val versionTabs = listOf("概览", "Mod", "资源包 / 光影", "世界与存档", "实例设置", "日志与崩溃")
private val loaderOptions = listOf("原版", "Fabric", "Forge", "NeoForge", "Quilt")

@Composable
fun VersionsScreen(
    repository: InstanceRepository,
    modifier: Modifier = Modifier,
    onOpenDownload: () -> Unit = {},
) {
    val colors = A2Colors.current
    val toast = LocalToast.current
    var refresh by remember { mutableStateOf(0) }
    // 每次重组/切换到本页都重新读取，保证安装完成后的新实例立即可见
    val instances = run {
        @Suppress("UNUSED_EXPRESSION") refresh
        repository.list()
    }
    var selectedId by remember {
        mutableStateOf<String?>(
            A2SettingsStore.getString("home.currentInstanceId", "").takeIf { id -> instances.any { it.id == id } }
                ?: instances.firstOrNull()?.id,
        )
    }
    var selectedTab by remember { mutableStateOf(0) }
    var showNew by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newVersion by remember { mutableStateOf("") }
    var newLoader by remember { mutableStateOf("原版") }
    var newIsolated by remember { mutableStateOf(true) }
    var search by remember { mutableStateOf("") }
    var favoritesOnly by remember { mutableStateOf(false) }
    val favorites = remember {
        mutableStateListOf<String>().apply {
            addAll(A2SettingsStore.getString("instances.favorites", "").split('|').filter { it.isNotBlank() })
        }
    }
    fun persistFavorites() = A2SettingsStore.putString("instances.favorites", favorites.joinToString("|"))
    val gameDirManager = remember {
        GameDirectoryManager(
            defaultDir = AppPaths.defaultMinecraftDir().toString(),
            officialDir = AppPaths.detectOfficialMinecraftDir()?.toString(),
        ).also { it.load(A2SettingsStore.getString("gameDirectories.state", "")) }
    }
    var gameDirVersion by remember { mutableStateOf(0) }
    var selectedGameDir by remember { mutableStateOf(gameDirManager.selected()) }
    var showGameDirDialog by remember { mutableStateOf(false) }
    var newGameDirName by remember { mutableStateOf("") }
    var newGameDirPath by remember { mutableStateOf("") }
    fun persistGameDirs() {
        A2SettingsStore.putString("gameDirectories.state", gameDirManager.export())
        gameDirVersion++
    }
    val visibleInstances = instances.filter { inst ->
        (search.isBlank() || inst.name.contains(search, ignoreCase = true) ||
            inst.gameVersion.contains(search, ignoreCase = true) || inst.loader.contains(search, ignoreCase = true)) &&
            (!favoritesOnly || favorites.contains(inst.id))
    }
    val selected = instances.firstOrNull { it.id == selectedId } ?: visibleInstances.firstOrNull() ?: instances.firstOrNull()

    Row(modifier.fillMaxSize().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.width(290.dp).fillMaxHeight()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("实例", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                Spacer(Modifier.weight(1f))
                A2TonalButton("新建实例", onClick = onOpenDownload, modifier = Modifier.height(40.dp))
            }
            Spacer(Modifier.height(10.dp))
            Surface(
                modifier = Modifier.fillMaxWidth().clickable { showGameDirDialog = true },
                color = colors.surfaceContainer,
                shape = RoundedCornerShape(A2Radius.M),
            ) {
                Column(Modifier.padding(12.dp)) {
                    val label = gameDirManager.directories().firstOrNull { it.path == selectedGameDir.path }?.name ?: selectedGameDir.name
                    Text("游戏目录：$label", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    Text(selectedGameDir.path, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(8.dp))
            A2TextField(search, { search = it }, modifier = Modifier.fillMaxWidth(), placeholder = "搜索实例 / 版本 / 加载器")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                A2TabButton("全部", selected = !favoritesOnly, onClick = { favoritesOnly = false })
                A2TabButton("收藏", selected = favoritesOnly, onClick = { favoritesOnly = true })
            }
            Spacer(Modifier.height(8.dp))
            if (visibleInstances.isEmpty()) {
                EmptyState("没有匹配的实例", if (instances.isEmpty()) "点击「新建实例」创建一个游戏实例。" else "换个搜索词或取消收藏筛选。")
            } else {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    visibleInstances.forEach { item ->
                        val active = item.id == selected?.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (active) colors.secondaryContainer else colors.surfaceContainer,
                                    RoundedCornerShape(A2Radius.M),
                                )
                                .clickable { selectedId = item.id; A2SettingsStore.putString("home.currentInstanceId", item.id) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            A2IconTile(item.icon, size = 40.dp)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    item.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (active) colors.onSecondaryContainer else colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    listOf(item.gameVersion, item.loader).filter { it.isNotBlank() }.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (active) colors.onSecondaryContainer else colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            val isFav = favorites.contains(item.id)
                            Text(
                                if (isFav) "★" else "☆",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isFav) colors.primary else colors.onSurfaceVariant,
                                modifier = Modifier.clickable {
                                    if (isFav) favorites.remove(item.id) else favorites.add(item.id)
                                    persistFavorites()
                                }.padding(4.dp),
                            )
                        }
                    }
                }
            }
        }

        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (selected == null) {
                EmptyState("未选择实例", "选择左侧实例查看详情，或新建一个实例。")
            } else {
                A2Card(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        A2IconTile(selected.icon, size = 68.dp, containerColor = colors.primaryContainer)
                        Column(Modifier.weight(1f)) {
                            Text(selected.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                            Text(
                                listOf("Minecraft ${selected.gameVersion}", selected.loader, selected.javaLabel).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(top = 3.dp),
                            )
                            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                A2PrimaryButton("启动", onClick = {
                                    repository.launch(selected.id)
                                        .onSuccess { toast("正在启动 ${selected.name}") }
                                        .onFailure { toast("启动失败：${it.message ?: "未知错误"}") }
                                })
                                A2TonalButton("实例设置", onClick = { selectedTab = 4 })
                                A2OutlinedButton("打开文件夹", onClick = { toast("打开实例文件夹（待接入）") })
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    versionTabs.forEachIndexed { index, tab ->
                        A2TabButton(tab, selected = index == selectedTab, onClick = { selectedTab = index })
                    }
                }

                when (selectedTab) {
                    0 -> OverviewPanel(selected, toast)
                    1 -> ModPanel(repository.mods(selected.id), toast)
                    2 -> ResourcePanel(repository.resourcePacks(selected.id), repository.shaders(selected.id), toast)
                    3 -> WorldPanel(repository.worlds(selected.id), toast)
                    4 -> InstanceSettingsPanel(selected, repository, toast) { refresh++ }
                    else -> LogPanel(repository.logs(selected.id), repository.crashReports(selected.id), toast)
                }
            }
        }
    }

    if (showGameDirDialog) {
        val entries = gameDirManager.directories()
        A2Dialog(
            title = "游戏目录",
            onDismiss = { showGameDirDialog = false },
            confirmText = "完成",
            onConfirm = { showGameDirDialog = false },
            dismissText = "关闭",
        ) {
            entries.forEach { entry ->
                val selected = entry.path == selectedGameDir.path
                Row(
                    Modifier.fillMaxWidth()
                        .background(if (selected) colors.secondaryContainer else colors.surfaceContainer, RoundedCornerShape(A2Radius.M))
                        .clickable {
                            if (gameDirManager.select(entry.path)) {
                                selectedGameDir = entry
                                persistGameDirs()
                                toast("已切换游戏目录：${entry.name}")
                            }
                        }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(entry.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = if (selected) colors.onSecondaryContainer else colors.onSurface)
                        Text(entry.path, style = MaterialTheme.typography.labelSmall, color = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (selected) A2Chip("当前", containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer)
                    if (entry.kind == "custom") {
                        A2TextButton("移除", onClick = {
                            if (gameDirManager.removeCustom(entry.path)) {
                                selectedGameDir = gameDirManager.selected()
                                persistGameDirs()
                                toast("已移除自定义目录")
                            }
                        }, color = colors.error)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Text("添加自定义目录", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            A2TextField(newGameDirName, { newGameDirName = it }, placeholder = "名称（可选）")
            Spacer(Modifier.height(6.dp))
            A2TextField(newGameDirPath, { newGameDirPath = it }, placeholder = "例如 D:\\Games\\.minecraft")
            Spacer(Modifier.height(6.dp))
            A2TonalButton("添加", onClick = {
                val added = gameDirManager.addCustom(newGameDirName, newGameDirPath)
                added.onSuccess { entry ->
                    if (gameDirManager.select(entry.path)) selectedGameDir = entry
                    persistGameDirs()
                    newGameDirName = ""; newGameDirPath = ""
                    toast("已添加并切换到：${entry.name}")
                }.onFailure { toast(it.message ?: "添加失败") }
            })
        }
    }

    if (showNew) {
        A2Dialog(
            title = "新建实例",
            onDismiss = { showNew = false },
            confirmText = "创建",
            onConfirm = {
                if (newName.isBlank() || newVersion.isBlank()) {
                    toast("请填写实例名称和游戏版本")
                } else {
                    repository.create(
                        Instance(
                            id = java.util.UUID.randomUUID().toString(),
                            name = newName.trim(),
                            icon = if (newLoader == "原版") "minecraft" else newLoader.lowercase(),
                            gameVersion = newVersion.trim(),
                            loader = newLoader,
                            javaLabel = "",
                            isolated = newIsolated,
                        ),
                    )
                    showNew = false
                    newName = ""; newVersion = ""; newLoader = "原版"; newIsolated = true
                    refresh++
                    toast("已创建实例（待接入安装流程）")
                }
            },
        ) {
            Text("实例名称", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            A2TextField(newName, { newName = it }, placeholder = "例如 1.21.1 原版")
            Text("游戏版本", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            A2TextField(newVersion, { newVersion = it }, placeholder = "例如 1.21.1")
            Text("加载器", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                loaderOptions.forEach { loader ->
                    A2TabButton(loader, selected = newLoader == loader, onClick = { newLoader = loader })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("版本隔离", style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
                    Text("独立 mods / saves / config", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                A2Switch(checked = newIsolated, onCheckedChange = { newIsolated = it })
            }
        }
    }
}

@Composable
private fun OverviewPanel(instance: Instance, toast: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoCard("游戏版本", instance.gameVersion, Modifier.weight(1f))
            InfoCard("加载器", instance.loader, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoCard("Java 运行时", instance.javaLabel.ifBlank { "未指定" }, Modifier.weight(1f))
            val instMem = A2SettingsStore.getString("instance.${instance.id}.memoryMb", "").toIntOrNull()
            val globalMem = A2SettingsStore.getString("game.memoryMb", "").toIntOrNull()
            val autoMem = runCatching {
                val os = java.lang.management.ManagementFactory.getOperatingSystemMXBean() as? com.sun.management.OperatingSystemMXBean
                val totalMb = ((os?.totalMemorySize ?: 8L * 1024 * 1024 * 1024) / (1024 * 1024)).toInt()
                (totalMb / 4).coerceIn(1024, 8192)
            }.getOrDefault(4096)
            InfoCard("内存分配", (instMem ?: globalMem)?.let { "$it MB" } ?: "自动（约 $autoMem MB）", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoCard("游戏目录", instance.gameDir.ifBlank { "未设置" }, Modifier.weight(1f))
            InfoCard("版本隔离", if (instance.isolated) "开启" else "关闭", Modifier.weight(1f))
        }
        A2Card(Modifier.fillMaxWidth()) {
            A2SectionTitle("快速操作")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                A2TonalButton("Mod 管理", onClick = { toast("请切换到 Mod 标签") })
                A2TonalButton("世界与存档", onClick = { toast("请切换到世界与存档标签") })
                A2TonalButton("日志与崩溃", onClick = { toast("请切换到日志与崩溃标签") })
                A2OutlinedButton("导出整合包", onClick = { toast("导出整合包（待接入）") })
            }
        }
    }
}

@Composable
private fun InfoCard(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = A2Colors.current
    A2Card(modifier, color = colors.surfaceContainerHigh) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun ModPanel(mods: List<ModEntry>, toast: (String) -> Unit) {
    val colors = A2Colors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("已安装 ${mods.size} 个 Mod", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            A2OutlinedButton("检查更新", onClick = { toast("检查更新（待接入）") })
            Spacer(Modifier.width(8.dp))
            A2TonalButton("从文件安装", onClick = { toast("从文件安装（待接入）") })
        }
        if (mods.isEmpty()) {
            EmptyState("还没有 Mod", "从下载中心安装 Mod，或从文件导入。")
        } else {
            mods.forEach { mod ->
                var enabled by remember(mod) { mutableStateOf(mod.enabled) }
                Row(
                    Modifier.fillMaxWidth().background(colors.surfaceContainer, RoundedCornerShape(A2Radius.M)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    A2IconTile(mod.icon, size = 38.dp)
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(mod.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                            if (mod.badge != null) A2Chip(mod.badge)
                        }
                        Text(mod.description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    A2Switch(checked = enabled, onCheckedChange = { enabled = it })
                    A2TextButton("删除", onClick = { toast("删除 Mod（待接入）") }, color = colors.error)
                }
            }
        }
    }
}

@Composable
private fun ResourcePanel(packs: List<ContentEntry>, shaders: List<ContentEntry>, toast: (String) -> Unit) {
    val colors = A2Colors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        A2SectionTitle("资源包")
        if (packs.isEmpty()) {
            EmptyState("还没有资源包", "从下载中心安装资源包，或打开文件夹放入。")
        } else {
            packs.forEach { pack -> ContentRow(pack, toast) }
        }
        A2SectionTitle("光影包", modifier = Modifier.padding(top = 6.dp))
        if (shaders.isEmpty()) {
            EmptyState("还没有光影包", "从下载中心安装光影包，需要 Iris 等光影加载器。")
        } else {
            shaders.forEach { shader -> ContentRow(shader, toast) }
        }
    }
}

@Composable
private fun ContentRow(item: ContentEntry, toast: (String) -> Unit) {
    val colors = A2Colors.current
    var enabled by remember(item) { mutableStateOf(item.enabled) }
    Row(
        Modifier.fillMaxWidth().background(colors.surfaceContainer, RoundedCornerShape(A2Radius.M)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        A2IconTile(item.icon, size = 38.dp)
        Column(Modifier.weight(1f)) {
            Text(item.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            Text(item.description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        A2Switch(checked = enabled, onCheckedChange = { enabled = it })
        A2TextButton("删除", onClick = { toast("删除（待接入）") }, color = colors.error)
    }
}

@Composable
private fun WorldPanel(worlds: List<WorldEntry>, toast: (String) -> Unit) {
    val colors = A2Colors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${worlds.size} 个世界", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            A2OutlinedButton("导入世界", onClick = { toast("导入世界（待接入）") })
        }
        if (worlds.isEmpty()) {
            EmptyState("还没有世界存档", "启动游戏创建世界，或从文件夹导入存档。")
        } else {
            worlds.forEach { world ->
                Row(
                    Modifier.fillMaxWidth().background(colors.surfaceContainer, RoundedCornerShape(A2Radius.M)).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    A2IconTile(world.icon, size = 40.dp, containerColor = colors.tertiaryContainer)
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(world.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                            if (world.badge != null) A2Chip(world.badge)
                        }
                        Text(world.description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    A2OutlinedButton("备份", onClick = { toast("备份世界（待接入）") })
                    A2OutlinedButton("导出", onClick = { toast("导出世界（待接入）") })
                    A2TextButton("删除", onClick = { toast("删除世界（待接入）") }, color = colors.error)
                }
            }
        }
        A2SectionTitle("自动备份", modifier = Modifier.padding(top = 6.dp))
        var autoBackup by remember { mutableStateOf(false) }
        Row(
            Modifier.fillMaxWidth().background(colors.surfaceContainer, RoundedCornerShape(A2Radius.M)).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            A2IconTile("datapack", size = 38.dp)
            Column(Modifier.weight(1f)) {
                Text("启动前自动备份", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                Text("暂未配置", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            A2Switch(checked = autoBackup, onCheckedChange = { autoBackup = it; toast("自动备份设置（待接入）") })
            A2OutlinedButton("备份列表", onClick = { toast("备份列表（待接入）") })
        }
    }
}

@Composable
private fun InstanceSettingsPanel(instance: Instance, repository: InstanceRepository, toast: (String) -> Unit, onChanged: () -> Unit) {
    val colors = A2Colors.current
    var isolated by remember(instance.id) { mutableStateOf(instance.isolated) }
    val (presetIdRaw, setPresetIdRaw) = rememberPersistedString("instance.${instance.id}.jvmPreset", "")
    val presetId = presetIdRaw.ifBlank { "default" }
    val (memoryText, setMemoryText) = rememberPersistedString("instance.${instance.id}.memoryMb", "")
    val globalPreset = A2SettingsStore.getString("game.jvmPreset", "default")
    val autoMemory = 2048
    val globalMem = A2SettingsStore.getString("game.memoryMb", "").toIntOrNull()
    val instanceMem = memoryText.toIntOrNull()
    val memoryMb = instanceMem ?: globalMem ?: autoMemory
    val (jvmArgsText, setJvmArgsText) = rememberPersistedString("instance.${instance.id}.jvmArgs", "")
    val (javaPathRaw, setJavaPath) = rememberPersistedString("instance.${instance.id}.javaPath", "")
    val javaRuntimes = remember {
        (JavaRuntimeDetector.detectBuiltin(AppPaths.installDir()) + JavaRuntimeDetector.detectBuiltin(AppPaths.dataDir(), dev.airdevs.air2.core.runtime.JavaRuntime.Source.MANAGED) + JavaRuntimeDetector.detectSystem()).distinctBy { it.home }
    }
    val customJavaEntries = A2SettingsStore.getString("java.customList", "").split('|').filter { it.isNotBlank() }
        .mapNotNull { raw -> JavaRuntimeDetector.inspect(raw)?.let { rt -> raw to rt } }
    val args = JvmPresets.buildArgs(if (presetIdRaw.isBlank()) globalPreset else presetIdRaw, memoryMb, jvmArgsText.trim().split(Regex("\\s+")).filter { it.isNotBlank() })
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        A2Card(Modifier.fillMaxWidth()) {
            Text("实例设置", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            Spacer(Modifier.height(6.dp))
            SettingLine("实例名称", instance.name)
            Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val globalDefault = A2SettingsStore.getString("java.manualPath", "")
                val selectedLabel = when {
                    javaPathRaw.isBlank() -> "跟随全局"
                    else -> {
                        val rt = JavaRuntimeDetector.inspect(javaPathRaw)
                        if (rt != null) "${rt.versionLabel}${if (customJavaEntries.any { it.first == javaPathRaw }) "（自定义）" else ""}" else javaPathRaw
                    }
                }
                Text("Java 运行时：$selectedLabel", style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    A2TabButton("跟随全局", selected = javaPathRaw.isBlank(), onClick = {
                        setJavaPath(""); toast("Java 运行时：跟随全局")
                    })
                    javaRuntimes.forEach { rt ->
                        A2TabButton("${rt.versionLabel}${if (rt.isBuiltin) "（内置）" else ""}", selected = javaPathRaw == rt.executable.toString(), onClick = {
                            setJavaPath(rt.executable.toString()); toast("实例 Java 已设为 ${rt.versionLabel}")
                        })
                    }
                    customJavaEntries.forEach { (raw, rt) ->
                        A2TabButton("${rt.versionLabel}（自定义）", selected = javaPathRaw == raw || javaPathRaw == rt.executable.toString(), onClick = {
                            setJavaPath(raw); toast("实例 Java 已设为 ${rt.versionLabel}（自定义）")
                        })
                    }
                }
                Text("全局默认：${globalDefault.ifBlank { "自动探测" }}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            SettingLine("内存分配（MB）", if (memoryText.isBlank()) "自动（$memoryMb MB）" else "$memoryMb MB", trailing = {
                A2TextField(memoryText, { input -> setMemoryText(input.filter { it.isDigit() }.take(6)) }, modifier = Modifier.width(100.dp), placeholder = "自动")
            })
            SettingLine("版本隔离", if (isolated) "开启（独立 mods / saves）" else "关闭", trailing = {
                A2Switch(checked = isolated, onCheckedChange = { isolated = it; toast("版本隔离设置（待接入）") })
            })
            Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("JVM 参数预设", style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    A2TabButton("跟随全局", selected = presetIdRaw.isBlank(), onClick = {
                        setPresetIdRaw("")
                        toast("已改为跟随全局 JVM 预设")
                    })
                    JvmPresets.all.forEach { preset ->
                        A2TabButton(preset.name, selected = presetIdRaw == preset.id, onClick = {
                            setPresetIdRaw(preset.id)
                            toast("已切换 JVM 预设：${preset.name}")
                        })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("附加 JVM 参数（留空跟随全局）", style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                    A2TextField(jvmArgsText, { setJvmArgsText(it) }, modifier = Modifier.weight(1f), placeholder = "例如 -Dfoo=bar")
                }
                Text("生效参数：${args.joinToString(" ")}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            SettingLine("游戏窗口", "未设置")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            A2OutlinedButton("导出整合包", onClick = { toast("导出整合包（待接入）") })
            A2OutlinedButton("复制实例", onClick = { toast("复制实例（待接入）") })
            Spacer(Modifier.weight(1f))
            A2OutlinedButton("删除实例", onClick = {
                repository.delete(instance.id)
                onChanged()
                toast("已删除实例：${instance.name}")
            })
        }
    }
}

@Composable
private fun SettingLine(label: String, value: String, trailing: (@Composable () -> Unit)? = null) {
    val colors = A2Colors.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
            Text(value, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        trailing?.invoke()
    }
}

@Composable
private fun LogPanel(logs: List<LogEntry>, crashes: List<CrashReport>, toast: (String) -> Unit) {
    val colors = A2Colors.current
    val logText = logs.joinToString("\n") { it.line }
    var showAnalysis by remember { mutableStateOf(false) }
    val findings = remember(logs) { CrashAnalyzer.analyze(logText) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            A2OutlinedButton("导出日志", onClick = { toast("导出日志（待接入）") })
            A2OutlinedButton("复制（已脱敏）", onClick = {
                val redacted = Redactor.redact(logText)
                toast(if (redacted.isBlank()) "暂无日志可复制" else "已复制脱敏日志（示例）")
            })
            A2TonalButton("分析崩溃", onClick = {
                showAnalysis = true
                toast(if (findings.isEmpty()) "未发现常见崩溃特征" else "发现 ${findings.size} 条可能原因")
            })
        }
        if (showAnalysis || findings.isNotEmpty()) {
            if (findings.isEmpty()) {
                Text("未发现常见崩溃特征", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            } else {
                findings.forEach { finding ->
                    A2Card(Modifier.fillMaxWidth(), color = if (finding.severity == "error") colors.errorContainer else colors.tertiaryContainer) {
                        Text(finding.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = if (finding.severity == "error") colors.onErrorContainer else colors.onTertiaryContainer)
                        Text(finding.suggestion, style = MaterialTheme.typography.bodySmall, color = if (finding.severity == "error") colors.onErrorContainer else colors.onTertiaryContainer)
                    }
                }
                val suspicious = CrashAnalyzer.suspiciousMods(logText)
                if (suspicious.isNotEmpty()) {
                    Text("可疑文件：${suspicious.joinToString("、")}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
        if (logs.isEmpty()) {
            EmptyState("暂无日志", "启动一次游戏后，这里会显示运行日志。")
        } else {
            A2Card(Modifier.fillMaxWidth(), color = colors.surfaceContainerLowest) {
                Text(
                    logs.joinToString("\n") { it.line },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        A2SectionTitle("崩溃报告")
        if (crashes.isEmpty()) {
            EmptyState("没有崩溃报告", "游戏异常退出时，这里会显示崩溃报告。")
        } else {
            crashes.forEach { report ->
                A2Card(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        A2IconTile(Icons.Outlined.Warning, size = 38.dp)
                        Column(Modifier.weight(1f)) {
                            Text(report.fileName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                            Text(report.summary, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        }
                        A2OutlinedButton("查看", onClick = { toast("查看崩溃报告（待接入）") })
                        A2OutlinedButton("上传", onClick = { toast("上传崩溃报告（待接入）") })
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyState(title: String, desc: String) {
    val colors = A2Colors.current
    A2Card(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        }
    }
}
