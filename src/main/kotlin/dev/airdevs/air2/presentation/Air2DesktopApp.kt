package dev.airdevs.air2.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.airdevs.air2.presentation.components.A2Chip
import dev.airdevs.air2.presentation.components.A2Switch
import dev.airdevs.air2.presentation.components.A2Dialog
import dev.airdevs.air2.presentation.components.A2OutlinedButton
import dev.airdevs.air2.presentation.components.A2PrimaryButton
import dev.airdevs.air2.presentation.components.A2TextButton
import dev.airdevs.air2.presentation.components.A2TonalButton
import dev.airdevs.air2.presentation.components.LocalToast
import dev.airdevs.air2.core.repository.A2Repositories
import dev.airdevs.air2.core.repository.LocalA2Repositories
import dev.airdevs.air2.core.repository.LaunchPrefs
import dev.airdevs.air2.core.repository.LocalInstallEvent
import dev.airdevs.air2.core.paths.AppPaths
import dev.airdevs.air2.core.paths.GameDirectoryManager
import java.nio.file.Path
import dev.airdevs.air2.presentation.model.DownloadTask
import dev.airdevs.air2.presentation.settings.A2SettingsStore
import dev.airdevs.air2.presentation.navigation.AppDestination
import dev.airdevs.air2.presentation.screens.account.AccountScreen
import dev.airdevs.air2.presentation.screens.download.DownloadScreen
import dev.airdevs.air2.presentation.screens.home.Air2HomeScreen
import dev.airdevs.air2.presentation.screens.multiplayer.MultiplayerScreen
import dev.airdevs.air2.presentation.screens.plugins.PluginsScreen
import dev.airdevs.air2.presentation.screens.settings.SettingsScreen
import dev.airdevs.air2.presentation.screens.versions.VersionsScreen
import dev.airdevs.air2.presentation.theme.A2Colors
import dev.airdevs.air2.presentation.theme.A2Motion
import dev.airdevs.air2.presentation.theme.A2Radius
import dev.airdevs.air2.presentation.theme.A2Theme
import dev.airdevs.air2.presentation.theme.A2ThemeVariant
import dev.airdevs.air2.presentation.window.A2WindowController
import kotlinx.coroutines.delay
import java.awt.MouseInfo

@Composable
fun Air2DesktopApp(controller: A2WindowController, repositories: A2Repositories? = null) {
    var variant by remember { mutableStateOf(A2SettingsStore.themeVariant()) }
    var darkTheme by remember { mutableStateOf(A2SettingsStore.darkTheme()) }

    A2Theme(variant = variant, darkTheme = darkTheme) {
        AppContent(
            variant = variant,
            darkTheme = darkTheme,
            onVariantChange = { variant = it; A2SettingsStore.setThemeVariant(it) },
            onDarkThemeChange = { darkTheme = it; A2SettingsStore.setDarkTheme(it) },
            controller = controller,
            repositories = repositories,
        )
    }
}

@Composable
private fun AppContent(
    variant: A2ThemeVariant,
    darkTheme: Boolean,
    onVariantChange: (A2ThemeVariant) -> Unit,
    onDarkThemeChange: (Boolean) -> Unit,
    controller: A2WindowController,
    repositories: A2Repositories?,
) {
    var destination by remember { mutableStateOf(AppDestination.Home) }
    var showCloseDialog by remember { mutableStateOf(false) }
    var rememberCloseChoice by remember { mutableStateOf(false) }
    var taskDrawerOpen by remember { mutableStateOf(false) }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    var shownToast by remember { mutableStateOf("") }
    var nextTaskId by remember { mutableStateOf(1) }
    val tasks = remember { mutableStateListOf<DownloadTask>() }
    var dataRefresh by remember { mutableStateOf(0) }
    val colors = A2Colors.current
    val toast: (String) -> Unit = { toastMessage = it }

    fun currentGameRoot(): Path = runCatching {
        val mgr = GameDirectoryManager(
            defaultDir = AppPaths.defaultMinecraftDir().toString(),
            officialDir = AppPaths.detectOfficialMinecraftDir()?.toString(),
        )
        mgr.load(A2SettingsStore.getString("gameDirectories.state", ""))
        Path.of(mgr.selected().path)
    }.getOrDefault(AppPaths.defaultMinecraftDir())

    val pendingInstallEvents = remember { java.util.concurrent.ConcurrentLinkedQueue<LocalInstallEvent>() }
    val localRepos = remember {
        val proxyType = A2SettingsStore.getString("download.proxyType", "NONE")
        val proxyHost = A2SettingsStore.getString("download.proxyHost", "")
        val proxyPort = A2SettingsStore.getString("download.proxyPort", "").toIntOrNull() ?: 0
        val okClient = okhttp3.OkHttpClient.Builder()
            .connectTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
            .apply {
                if (proxyType != "NONE" && proxyHost.isNotBlank() && proxyPort in 1..65535) {
                    proxy(java.net.Proxy(java.net.Proxy.Type.valueOf(if (proxyType == "SOCKS5") "SOCKS" else "HTTP"), java.net.InetSocketAddress(proxyHost, proxyPort)))
                }
            }
            .build()
        val local = LocalA2Repositories(
            gameRootProvider = { currentGameRoot() },
            selectedInstanceProvider = { A2SettingsStore.getString("home.currentInstanceId", "").takeIf { it.isNotBlank() } },
            downloadSupport = dev.airdevs.air2.core.game.DownloadSupport(okClient),
            downloadConcurrencyProvider = { A2SettingsStore.getString("download.concurrency", "8").toIntOrNull() ?: 8 },
            launchPrefsProvider = { instanceId ->
                val autoMemory = runCatching {
                    val os = java.lang.management.ManagementFactory.getOperatingSystemMXBean() as? com.sun.management.OperatingSystemMXBean
                    val totalMb = ((os?.totalMemorySize ?: 8L * 1024 * 1024 * 1024) / (1024 * 1024)).toInt()
                    (totalMb / 4).coerceIn(1024, 8192)
                }.getOrDefault(4096)
                val globalMem = A2SettingsStore.getString("game.memoryMb", "").toIntOrNull()
                val instMem = A2SettingsStore.getString("instance.$instanceId.memoryMb", "").toIntOrNull()
                val globalPreset = A2SettingsStore.getString("game.jvmPreset", "default")
                val instPreset = A2SettingsStore.getString("instance.$instanceId.jvmPreset", "")
                val globalArgs = A2SettingsStore.getString("game.jvmArgs", "").trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                val instArgs = A2SettingsStore.getString("instance.$instanceId.jvmArgs", "").trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                LaunchPrefs(
                    username = A2SettingsStore.getString("account.offlineUsername", "Steve"),
                    memoryMb = instMem ?: globalMem ?: autoMemory,
                    presetId = instPreset?.takeIf { it.isNotBlank() } ?: globalPreset,
                    javaOverride = run {
                        val rawPath = A2SettingsStore.getString("instance.$instanceId.javaPath", "").takeIf { it.isNotBlank() }
                            ?: A2SettingsStore.getString("java.manualPath", "").takeIf { it.isNotBlank() }
                        rawPath?.let { raw ->
                            runCatching {
                                val p = Path.of(raw.trim())
                                when {
                                    p.resolve("bin").resolve("javaw.exe").toFile().exists() -> p.resolve("bin/javaw.exe")
                                    p.resolve("bin").resolve("java.exe").toFile().exists() -> p.resolve("bin/java.exe")
                                    p.resolve("bin").resolve("javaw").toFile().exists() -> p.resolve("bin/javaw")
                                    p.resolve("bin").resolve("java").toFile().exists() -> p.resolve("bin/java")
                                    else -> p
                                }
                            }.getOrNull()
                        }
                    },
                    extraJvmArgs = if (instArgs.isNotEmpty()) instArgs else globalArgs,
                )
            },
            onInstallEvent = { ev: LocalInstallEvent -> pendingInstallEvents.add(ev) },
        )
        repositories ?: A2Repositories(
            home = local,
            instances = local,
            downloads = local,
            multiplayer = local,
            accounts = local,
            runtimes = local,
        )
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(150)
            while (true) {
                val ev = pendingInstallEvents.poll() ?: break
                var idx = tasks.indexOfFirst { it.name == ev.name }
                if (idx < 0) idx = tasks.indexOfFirst { it.status == "running" && it.desc == "准备安装…" }
                if (idx < 0) idx = tasks.indexOfFirst { it.status == "running" }
                if (idx >= 0) {
                    val old = tasks[idx]
                    tasks[idx] = old.copy(progress = ev.progress, status = ev.status, desc = ev.desc, name = old.name)
                }
                if (ev.status == "done") { toast(ev.desc); dataRefresh++ }
                if (ev.status == "error") toast(ev.desc)
            }
        }
    }
    val homeSummary = remember(dataRefresh) { localRepos.home.summary() }
    val instances = remember(dataRefresh) { localRepos.instances.list() }

    DisposableEffect(controller) {
        controller.onCloseRequest = { showCloseDialog = true }
        onDispose { controller.onCloseRequest = null }
    }

    LaunchedEffect(toastMessage) {
        val message = toastMessage
        if (message != null) {
            shownToast = message
            delay(2200)
            toastMessage = null
        }
    }

    CompositionLocalProvider(LocalToast provides toast) {
        Box(Modifier.fillMaxSize().background(colors.surface)) {
            Row(Modifier.fillMaxSize()) {
                AppNavRail(
                    current = destination,
                    onSelect = { destination = it },
                )
                Column(Modifier.fillMaxSize()) {
                    PageTopBar(
                        destination = destination,
                        accountName = remember(dataRefresh) { A2SettingsStore.getString("account.offlineUsername", "Steve") },
                        taskCount = tasks.count { it.status != "done" },
                        onOpenSearch = { destination = AppDestination.Download },
                        onOpenTasks = { taskDrawerOpen = true },
                        onNotify = { toast("暂无通知") },
                        onOpenAccount = { destination = AppDestination.Account },
                        onMinimize = { controller.minimize() },
                        onMaximize = { controller.toggleMaximize() },
                        onClose = { showCloseDialog = true },
                        onDragBy = { dx, dy -> controller.dragBy(dx, dy) },
                        onDoubleTapTitle = { controller.toggleMaximize() },
                    )
                    AnimatedContent(
                        targetState = destination,
                        transitionSpec = {
                            (fadeIn(tween(200, easing = A2Motion.EaseOut)) +
                                slideInHorizontally(animationSpec = tween(260, easing = A2Motion.EaseOut), initialOffsetX = { it / 16 }))
                                .togetherWith(
                                    fadeOut(tween(120, easing = A2Motion.EaseInOut)) +
                                        slideOutHorizontally(animationSpec = tween(180, easing = A2Motion.EaseInOut), targetOffsetX = { -it / 24 }),
                                )
                        },
                        label = "pageTransition",
                        modifier = Modifier.fillMaxSize(),
                    ) { dest ->
                        when (dest) {
                            AppDestination.Home -> Air2HomeScreen(
                                summary = homeSummary,
                                onLaunch = {
                                    val inst = homeSummary.currentInstance
                                    if (inst == null) {
                                        toast("还没有可启动的实例，请先在下载中心安装版本")
                                    } else {
                                        localRepos.instances.launch(inst.id)
                                            .onSuccess { toast("正在启动 ${inst.name}") }
                                            .onFailure { toast("启动失败：${it.message ?: "未知错误"}") }
                                    }
                                },
                                onOpenAccount = { destination = AppDestination.Account },
                                onOpenDownloads = { destination = AppDestination.Download },
                                onOpenSettings = { destination = AppDestination.Settings },
                                onOpenVersions = { destination = AppDestination.Versions },
                                onSelectInstance = { id ->
                                    A2SettingsStore.putString("home.currentInstanceId", id)
                                    dataRefresh++
                                    toast("已切换主页实例：$id")
                                },
                                allInstances = instances,
                            )
                            AppDestination.Versions -> VersionsScreen(localRepos.instances, onOpenDownload = { destination = AppDestination.Download })
                            AppDestination.Download -> DownloadScreen(
                                repository = localRepos.downloads,
                                tasks = tasks,
                                instanceNames = instances.map { it.name },
                                onAddTask = { name ->
                                    tasks.add(0, DownloadTask(nextTaskId++, name, "准备安装…", 0f, "running"))
                                    toast("已开始处理：$name")
                                },
                                onPauseAll = {
                                    for (i in tasks.indices) {
                                        val t = tasks[i]
                                        if (t.status == "running") tasks[i] = t.copy(status = "paused", desc = "已暂停 · 点击继续")
                                    }
                                    toast("已暂停全部任务")
                                },
                                onClearDone = {
                                    tasks.removeAll { it.status == "done" }
                                    toast("已清除已完成任务")
                                },
                                onOpenTasks = { taskDrawerOpen = true },
                            )
                            AppDestination.Multiplayer -> MultiplayerScreen(localRepos.multiplayer)
                            AppDestination.Account -> AccountScreen(localRepos.accounts, onAccountChanged = { dataRefresh++ })
                            AppDestination.Plugins -> PluginsScreen()
                            AppDestination.Settings -> SettingsScreen(
                                variant = variant,
                                darkTheme = darkTheme,
                                onVariantChange = onVariantChange,
                                onDarkThemeChange = onDarkThemeChange,
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = taskDrawerOpen,
                enter = fadeIn(tween(180, easing = A2Motion.EaseOut)),
                exit = fadeOut(tween(140, easing = A2Motion.EaseInOut)),
            ) {
                Box(
                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable { taskDrawerOpen = false },
                )
            }
            AnimatedVisibility(
                visible = taskDrawerOpen,
                modifier = Modifier.align(Alignment.CenterEnd),
                enter = slideInHorizontally(animationSpec = A2Motion.drawerTween(), initialOffsetX = { it }),
                exit = slideOutHorizontally(animationSpec = A2Motion.moveTween(220), targetOffsetX = { it }),
            ) {
                Surface(
                    modifier = Modifier.fillMaxHeight().width(380.dp),
                    color = colors.surfaceContainerHigh,
                    shape = RoundedCornerShape(topStart = A2Radius.XL, bottomStart = A2Radius.XL),
                    tonalElevation = 0.dp,
                    shadowElevation = 12.dp,
                ) {
                    Column(Modifier.fillMaxSize().padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("任务队列", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface, modifier = Modifier.weight(1f))
                            IconButton(onClick = { taskDrawerOpen = false }) {
                                Icon(Icons.Outlined.Close, contentDescription = "关闭任务队列", tint = colors.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (tasks.isEmpty()) {
                                Text("没有任务", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                            }
                            tasks.forEachIndexed { index, task ->
                                TaskCard(task) { action ->
                                    when (action) {
                                        "pause" -> { tasks[index] = task.copy(status = "paused", desc = "已暂停 · 点击继续"); toast("已暂停：${task.name}") }
                                        "resume" -> { tasks[index] = task.copy(status = "running", desc = "继续下载 · 自动换源已开启"); toast("已继续：${task.name}") }
                                        "retry" -> { tasks[index] = task.copy(status = "running", progress = maxOf(task.progress, 0.1f), desc = "重试中 · 已切换下载源"); toast("已重试：${task.name}") }
                                        "source" -> { tasks[index] = task.copy(status = "running", desc = "已切换到 BMCLAPI 镜像"); toast("已切换下载源：${task.name}") }
                                        "cancel" -> { tasks.remove(task); toast("已取消：${task.name}") }
                                    }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            A2TonalButton("全部暂停", onClick = {
                                for (i in tasks.indices) {
                                    val t = tasks[i]
                                    if (t.status == "running") tasks[i] = t.copy(status = "paused", desc = "已暂停 · 点击继续")
                                }
                                toast("已暂停全部任务")
                            }, modifier = Modifier.weight(1f))
                            A2OutlinedButton("清除已完成", onClick = {
                                tasks.removeAll { it.status == "done" }
                                toast("已清除已完成任务")
                            }, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = toastMessage != null,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
                enter = fadeIn(tween(180, easing = A2Motion.EaseOut)) +
                    slideInVertically(animationSpec = tween(220, easing = A2Motion.EaseOut), initialOffsetY = { it / 2 }),
                exit = fadeOut(tween(150, easing = A2Motion.EaseInOut)) +
                    slideOutVertically(animationSpec = tween(160, easing = A2Motion.EaseInOut), targetOffsetY = { it / 2 }),
            ) {
                Surface(
                    color = colors.surfaceContainerHighest,
                    shape = RoundedCornerShape(A2Radius.M),
                    tonalElevation = 0.dp,
                    shadowElevation = 8.dp,
                ) {
                    Text(
                        shownToast,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurface,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }

    if (showCloseDialog) {
        A2Dialog(
            title = "关闭 Air2",
            onDismiss = { showCloseDialog = false },
            showDefaultActions = false,
            customActions = {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    A2TextButton("取消", onClick = { showCloseDialog = false })
                    A2OutlinedButton("直接退出", onClick = {
                        if (rememberCloseChoice) A2SettingsStore.putString("window.closeAction", "exit")
                        showCloseDialog = false
                        controller.exit()
                    })
                    A2PrimaryButton("最小化到托盘", onClick = {
                        if (rememberCloseChoice) A2SettingsStore.putString("window.closeAction", "tray")
                        showCloseDialog = false
                        controller.hideToTray()
                    })
                }
            },
        ) {
            Text(
                "关闭窗口时，你希望将 Air2 隐藏到系统托盘继续运行，还是直接退出启动器？",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                A2Switch(checked = rememberCloseChoice, onCheckedChange = { rememberCloseChoice = it })
                Text("记住我的选择（以后不再询问）", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun TaskCard(task: DownloadTask, onAction: (String) -> Unit) {
    val colors = A2Colors.current
    val animatedProgress by animateFloatAsState(task.progress.coerceIn(0f, 1f), A2Motion.enterTween(300), label = "taskProgress")
    Column(
        Modifier.fillMaxWidth().background(colors.surfaceContainer, RoundedCornerShape(A2Radius.M)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(task.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            val label = when (task.status) { "running" -> "进行中"; "paused" -> "已暂停"; "done" -> "已完成"; else -> "失败" }
            A2Chip(
                label,
                containerColor = if (task.status == "done") colors.tertiaryContainer else if (task.status == "running") colors.primaryContainer else colors.surfaceContainerHigh,
                contentColor = if (task.status == "done") colors.onTertiaryContainer else if (task.status == "running") colors.onPrimaryContainer else colors.onSurfaceVariant,
            )
        }
        Text(task.desc, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        Box(Modifier.fillMaxWidth().height(5.dp).background(colors.surfaceContainerHighest, RoundedCornerShape(999.dp))) {
            Box(Modifier.fillMaxWidth(animatedProgress).height(5.dp).background(if (task.status == "done") colors.tertiary else colors.primary, RoundedCornerShape(999.dp)))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (task.status == "running") A2TextButton("暂停", onClick = { onAction("pause") })
            if (task.status == "paused") A2TonalButton("继续", onClick = { onAction("resume") }, modifier = Modifier.height(34.dp))
            if (task.status == "error") {
                A2TonalButton("重试", onClick = { onAction("retry") }, modifier = Modifier.height(34.dp))
                A2OutlinedButton("换源", onClick = { onAction("source") }, modifier = Modifier.height(34.dp))
            }
            if (task.status != "done") A2TextButton("取消", onClick = { onAction("cancel") }, color = colors.error)
        }
    }
}

@Composable
private fun AppNavRail(
    current: AppDestination,
    onSelect: (AppDestination) -> Unit,
) {
    val colors = A2Colors.current
    Column(
        modifier = Modifier
            .width(96.dp)
            .fillMaxHeight()
            .background(colors.surfaceContainerLow)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(colors.primary, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text("A2", color = colors.onPrimary, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(14.dp))
        AppDestination.entries.forEach { item ->
            val selected = item == current
            val bg by animateColorAsState(
                targetValue = if (selected) colors.primaryContainer.copy(alpha = 0.35f) else Color.Transparent,
                animationSpec = tween(A2Motion.NORMAL_MS, easing = A2Motion.EaseOut),
                label = "navBg",
            )
            val contentColor by animateColorAsState(
                targetValue = if (selected) colors.primary else colors.onSurfaceVariant,
                animationSpec = tween(A2Motion.NORMAL_MS, easing = A2Motion.EaseOut),
                label = "navFg",
            )
            Column(
                modifier = Modifier
                    .width(76.dp)
                    .padding(vertical = 3.dp)
                    .background(color = bg, shape = RoundedCornerShape(16.dp))
                    .clickable { onSelect(item) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(item.icon, contentDescription = item.title, tint = contentColor, modifier = Modifier.size(24.dp))
                Text(
                    text = item.title.take(2),
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun PageTopBar(
    destination: AppDestination,
    accountName: String,
    taskCount: Int,
    onOpenSearch: () -> Unit,
    onOpenTasks: () -> Unit,
    onNotify: () -> Unit,
    onOpenAccount: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
    onClose: () -> Unit,
    onDragBy: (Float, Float) -> Unit,
    onDoubleTapTitle: () -> Unit,
) {
    val colors = A2Colors.current
    val title = if (destination == AppDestination.Home) "Air2" else destination.title
    val subtitle = if (destination == AppDestination.Home) "桌面启动器" else destination.subtitle
    Row(
        modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .pointerInput(Unit) {
                    var lastScreenPoint = MouseInfo.getPointerInfo()?.location
                    detectDragGestures(
                        onDragStart = { lastScreenPoint = MouseInfo.getPointerInfo()?.location },
                        onDragEnd = { lastScreenPoint = null },
                        onDragCancel = { lastScreenPoint = null },
                    ) { change, _ ->
                        change.consume()
                        // 用屏幕绝对坐标计算增量，避免窗口移动后相对坐标反馈导致窗口“飞出屏幕”
                        val current = MouseInfo.getPointerInfo()?.location ?: return@detectDragGestures
                        val last = lastScreenPoint
                        if (last != null) {
                            onDragBy((current.x - last.x).toFloat(), (current.y - last.y).toFloat())
                        }
                        lastScreenPoint = current
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = { onDoubleTapTitle() })
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            Spacer(Modifier.width(10.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        IconButton(onClick = onOpenSearch) { Icon(Icons.Outlined.Search, contentDescription = "搜索", tint = colors.onSurfaceVariant) }
        Box {
            IconButton(onClick = onOpenTasks) { Icon(Icons.Outlined.List, contentDescription = "任务队列", tint = colors.onSurfaceVariant) }
            if (taskCount > 0) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp).size(16.dp).background(colors.primary, RoundedCornerShape(999.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(taskCount.toString(), style = MaterialTheme.typography.labelSmall, color = colors.onPrimary)
                }
            }
        }
        IconButton(onClick = onNotify) { Icon(Icons.Outlined.Notifications, contentDescription = "通知", tint = colors.onSurfaceVariant) }
        Row(
            Modifier.background(colors.surfaceContainer, RoundedCornerShape(999.dp)).clickable { onOpenAccount() }.padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(30.dp).background(colors.primaryContainer, RoundedCornerShape(999.dp)), contentAlignment = Alignment.Center) {
                Text(accountName.take(1).uppercase(), style = MaterialTheme.typography.labelMedium, color = colors.onPrimaryContainer, fontWeight = FontWeight.Bold)
            }
            Column {
                Text(accountName, style = MaterialTheme.typography.labelMedium, color = colors.onSurface)
                Text("离线账号", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(8.dp))
        IconButton(onClick = onMinimize) { Icon(Icons.Outlined.Remove, contentDescription = "最小化", tint = colors.onSurfaceVariant) }
        IconButton(onClick = onMaximize) { Icon(Icons.Outlined.CropSquare, contentDescription = "最大化", tint = colors.onSurfaceVariant) }
        IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, contentDescription = "关闭", tint = colors.onSurfaceVariant) }
    }
}
