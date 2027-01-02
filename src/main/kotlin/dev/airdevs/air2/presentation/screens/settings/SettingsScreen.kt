package dev.airdevs.air2.presentation.screens.settings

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.airdevs.air2.presentation.components.A2Card
import dev.airdevs.air2.presentation.components.A2OutlinedButton
import dev.airdevs.air2.presentation.components.A2SectionTitle
import dev.airdevs.air2.presentation.components.A2SettingsRow
import dev.airdevs.air2.presentation.components.A2Switch
import dev.airdevs.air2.presentation.components.A2TonalButton
import dev.airdevs.air2.presentation.components.A2TabButton
import dev.airdevs.air2.presentation.components.A2TextButton
import dev.airdevs.air2.presentation.components.LocalToast
import dev.airdevs.air2.presentation.settings.isWindowsPlatform
import dev.airdevs.air2.presentation.settings.rememberPersistedBoolean
import dev.airdevs.air2.presentation.settings.rememberPersistedString
import dev.airdevs.air2.core.java.JvmPresets
import dev.airdevs.air2.core.runtime.JavaRuntimeDetector
import dev.airdevs.air2.core.paths.AppPaths
import dev.airdevs.air2.presentation.settings.A2SettingsStore
import dev.airdevs.air2.presentation.components.A2TextField
import dev.airdevs.air2.presentation.theme.A2Colors
import dev.airdevs.air2.presentation.theme.A2Radius
import dev.airdevs.air2.presentation.theme.A2ThemeVariant
import dev.airdevs.air2.presentation.theme.colorSchemeFor

private val sections = listOf(
    "general" to "通用",
    "appearance" to "外观",
    "game" to "游戏",
    "download" to "下载",
    "runtime" to "运行时",
    "diagnostics" to "日志与诊断",
    "about" to "关于",
)

@Composable
fun SettingsScreen(
    variant: A2ThemeVariant,
    darkTheme: Boolean,
    onVariantChange: (A2ThemeVariant) -> Unit,
    onDarkThemeChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var section by remember { mutableStateOf("general") }
    val colors = A2Colors.current

    Row(modifier.fillMaxSize().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Column(Modifier.width(180.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            sections.forEach { (key, label) ->
                val selected = section == key
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(if (selected) colors.primaryContainer else Color.Transparent, RoundedCornerShape(12.dp))
                        .clickable { section = key }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    )
                }
            }
        }

        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (section) {
                "general" -> GeneralSettings()
                "appearance" -> AppearanceSettings(variant, darkTheme, onVariantChange, onDarkThemeChange)
                "game" -> GameSettings()
                "download" -> DownloadSettings()
                "runtime" -> RuntimeSettings()
                "diagnostics" -> DiagnosticsSettings()
                else -> AboutSettings()
            }
        }
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = A2Colors.current.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
        A2Card(Modifier.fillMaxWidth(), padding = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp)) {
            content()
        }
    }
}

@Composable
private fun GeneralSettings() {
    val toast = LocalToast.current
    val (autoUpdate, setAutoUpdate) = rememberPersistedBoolean("general.autoUpdate", true)
    val (tray, setTray) = rememberPersistedBoolean("general.tray", false)
    val (isolation, setIsolation) = rememberPersistedBoolean("general.isolation", true)
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsGroup("启动器") {
            A2SettingsRow("语言", "界面显示语言", trailing = { Text("简体中文", color = A2Colors.current.onSurfaceVariant) })
            A2SettingsRow("启动时检查更新", "在后台检查新版本并提示", trailing = { A2Switch(autoUpdate) { setAutoUpdate(it) } })
            A2SettingsRow("关闭窗口时最小化到托盘", "游戏运行时保持启动器驻留", trailing = { A2Switch(tray) { setTray(it) } })
        }
        SettingsGroup("游戏") {
            A2SettingsRow("版本隔离", "每个实例使用独立的 mods / saves / config（切换游戏目录请前往「版本与实例」页）", trailing = { A2Switch(isolation) { setIsolation(it) } })
        }
    }
}

@Composable
private fun AppearanceSettings(
    variant: A2ThemeVariant,
    darkTheme: Boolean,
    onVariantChange: (A2ThemeVariant) -> Unit,
    onDarkThemeChange: (Boolean) -> Unit,
) {
    val colors = A2Colors.current
    val toast = LocalToast.current
    val (glass, setGlass) = rememberPersistedBoolean("appearance.glass", true)
    val (windowMemory, setWindowMemory) = rememberPersistedBoolean("appearance.windowMemory", true)
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsGroup("主题") {
            A2SettingsRow("暗色模式", "亮 / 暗两套色板", trailing = { A2Switch(darkTheme) { onDarkThemeChange(it) } })
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text("配色方案", style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
                Text(
                    "${variant.displayName} · 共 ${A2ThemeVariant.entries.size - 1} 套 MD3 配色",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    A2ThemeVariant.entries.filter { it != A2ThemeVariant.Dynamic }.forEach { v ->
                        val selected = v == variant
                        val swatch = colorSchemeFor(v, darkTheme).primary
                        Box(
                            Modifier
                                .size(34.dp)
                                .background(if (selected) colors.onSurface else Color.Transparent, CircleShape)
                                .padding(3.dp)
                                .background(swatch, CircleShape)
                                .clickable { onVariantChange(v) },
                        )
                    }
                }
            }
            if (!isWindowsPlatform) {
                A2SettingsRow("主页液态玻璃", "仅一级页面（主页）使用，二级页面统一 MD3", trailing = { A2Switch(glass) { setGlass(it) } })
            }
        }
        SettingsGroup("个性化") {
            A2SettingsRow("主页背景", "仅一级页面显示；支持图片或纯色", trailing = { A2OutlinedButton("选择图片", onClick = { toast("待接入") }) })
            A2SettingsRow("窗口记忆", "记住窗口大小与位置，最小 960×600", trailing = { A2Switch(windowMemory) { setWindowMemory(it) } })
        }
    }
}

@Composable
private fun GameSettings() {
    val toast = LocalToast.current
    val colors = A2Colors.current
    val (hideLauncher, setHideLauncher) = rememberPersistedBoolean("game.hideLauncher", true)
    val (keepLogs, setKeepLogs) = rememberPersistedBoolean("game.keepLogs", true)
    val (memoryText, setMemoryText) = rememberPersistedString("game.memoryMb", "")
    val (presetId, setPresetId) = rememberPersistedString("game.jvmPreset", JvmPresets.Default.id)
    val (jvmArgs, setJvmArgs) = rememberPersistedString("game.jvmArgs", "")
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsGroup("全局游戏启动（实例可覆盖）") {
            A2SettingsRow("默认内存分配（MB）", "留空 = 自动按物理内存分配", trailing = {
                A2TextField(memoryText, { input -> setMemoryText(input.filter { it.isDigit() }.take(6)) }, modifier = Modifier.width(100.dp), placeholder = "自动")
            })
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("JVM 参数预设", style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    JvmPresets.all.forEach { preset ->
                        A2TabButton(preset.name, selected = presetId == preset.id, onClick = {
                            setPresetId(preset.id); toast("全局 JVM 预设：${preset.name}")
                        })
                    }
                }
            }
            A2SettingsRow("附加 JVM 参数", "例如 -Dfoo=bar（空格分隔）", trailing = {
                A2TextField(jvmArgs, { setJvmArgs(it) }, modifier = Modifier.width(220.dp), placeholder = "留空")
            })
            A2SettingsRow("启动后隐藏启动器", "最小化窗口，游戏退出后恢复", trailing = { A2Switch(hideLauncher) { setHideLauncher(it) } })
            A2SettingsRow("崩溃后保留日志", "自动收集 crash-report 与最新日志", trailing = { A2Switch(keepLogs) { setKeepLogs(it) } })
        }
    }
}

@Composable
private fun DownloadSettings() {
    val toast = LocalToast.current
    val colors = A2Colors.current
    val (verify, setVerify) = rememberPersistedBoolean("download.verifySha1", true)
    val (concurrency, setConcurrency) = rememberPersistedString("download.concurrency", "8")
    val (rateLimit, setRateLimit) = rememberPersistedString("download.rateLimitKBps", "0")
    val (proxyType, setProxyType) = rememberPersistedString("download.proxyType", "NONE")
    val (proxyHost, setProxyHost) = rememberPersistedString("download.proxyHost", "")
    val (proxyPort, setProxyPort) = rememberPersistedString("download.proxyPort", "")
    val (proxyUser, setProxyUser) = rememberPersistedString("download.proxyUser", "")
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsGroup("下载") {
            A2SettingsRow("下载源", "官方源失败时自动回退到镜像", trailing = { Text("自动（官方 → BMCLAPI）", color = colors.onSurfaceVariant) })
            A2SettingsRow("并发下载数", "1–64，默认 8", trailing = {
                A2TextField(concurrency, { input ->
                    val v = input.filter { it.isDigit() }.take(2)
                    setConcurrency(v)
                }, modifier = Modifier.width(72.dp), placeholder = "8")
            })
            A2SettingsRow("下载限速（KB/s）", "0 表示不限速", trailing = {
                A2TextField(rateLimit, { input -> setRateLimit(input.filter { it.isDigit() }.take(6)) }, modifier = Modifier.width(90.dp), placeholder = "0")
            })
            A2SettingsRow("下载前校验 SHA1", "文件损坏时自动重新下载", trailing = { A2Switch(verify) { setVerify(it) } })
        }
        SettingsGroup("代理") {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("NONE" to "不使用", "HTTP" to "HTTP", "SOCKS5" to "SOCKS5").forEach { (key, label) ->
                    dev.airdevs.air2.presentation.components.A2TabButton(label, selected = proxyType == key, onClick = { setProxyType(key) })
                }
            }
            A2SettingsRow("代理地址", "主机名或 IP", trailing = {
                A2TextField(proxyHost, { setProxyHost(it) }, modifier = Modifier.width(180.dp), placeholder = "127.0.0.1")
            })
            A2SettingsRow("端口", "1–65535", trailing = {
                A2TextField(proxyPort, { setProxyPort(it.filter { c -> c.isDigit() }.take(5)) }, modifier = Modifier.width(90.dp), placeholder = "7890")
            })
            A2SettingsRow("用户名", "可选；密码出于安全考虑不保存，重启后需重新输入", trailing = {
                A2TextField(proxyUser, { setProxyUser(it) }, modifier = Modifier.width(140.dp), placeholder = "user")
            })
            A2SettingsRow("生效状态", if (proxyType == "NONE" || proxyHost.isBlank() || proxyPort.isBlank()) "未启用（直连）" else "已配置：$proxyType $proxyHost:$proxyPort")
        }
    }
}

@Composable
private fun RuntimeSettings() {
    val toast = LocalToast.current
    val colors = A2Colors.current
    val (autoSelect, setAutoSelect) = rememberPersistedBoolean("runtime.autoSelect", true)
    val (maskLogs, setMaskLogs) = rememberPersistedBoolean("runtime.maskLogs", true)
    val (manualPath, setManualPath) = rememberPersistedString("java.manualPath", "")
    val (customListRaw, setCustomListRaw) = rememberPersistedString("java.customList", "")
    val customList = customListRaw.split('|').filter { it.isNotBlank() }
    var javaRefresh by remember { mutableStateOf(0) }
    var javaBusy by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val detected = remember(javaRefresh) {
        (JavaRuntimeDetector.detectBuiltin(AppPaths.installDir()) + JavaRuntimeDetector.detectBuiltin(AppPaths.dataDir()) + JavaRuntimeDetector.detectSystem()).distinctBy { it.home }
    }
    val customRuntimes = remember(javaRefresh, customListRaw) {
        customList.mapNotNull { path -> JavaRuntimeDetector.inspect(path)?.let { it to path } }
    }
    fun addJavaByPicker() {
        runCatching {
            val chooser = javax.swing.JFileChooser()
            chooser.dialogTitle = "添加 Java 运行时（选择 java.exe 或 javaw.exe）"
            chooser.fileSelectionMode = javax.swing.JFileChooser.FILES_ONLY
            chooser.fileFilter = object : javax.swing.filechooser.FileFilter() {
                override fun accept(f: java.io.File) = f.isDirectory || f.extension.lowercase() in setOf("exe", "")
                override fun getDescription() = "Java 可执行文件 (java.exe / javaw.exe)"
            }
            if (chooser.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) {
                val path = chooser.selectedFile?.absolutePath ?: return@runCatching
                if (customList.contains(path)) {
                    toast("该 Java 已在列表中")
                } else {
                    val inspect = JavaRuntimeDetector.inspect(path)
                    setCustomListRaw((customList + path).joinToString("|"))
                    toast("已添加 " + (inspect?.versionLabel ?: "自定义 Java"))
                }
            }
        }.onFailure { toast("无法打开文件选择器：${it.message}") }
    }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsGroup("Java 运行时管理") {
            A2SettingsRow("自动选择 Java", "按版本 JSON 的 javaVersion.majorVersion 自动匹配", trailing = { A2Switch(autoSelect) { setAutoSelect(it) } })
            A2SettingsRow(
                "全局默认 Java",
                manualPath.ifBlank { "自动探测（未手动指定）" },
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (manualPath.isNotBlank()) A2TextButton("设为自动", onClick = { setManualPath(""); toast("已恢复自动探测") })
                        A2OutlinedButton("添加 Java", onClick = { addJavaByPicker() })
                        A2OutlinedButton("重新探测", onClick = { javaRefresh++; toast("已重新探测 Java 运行时") })
                        listOf(8, 17, 21, 25).forEach { major ->
                            A2OutlinedButton("下载 Java $major", enabled = javaBusy.isBlank(), onClick = {
                                javaBusy = "Java $major"
                                scope.launch {
                                    val res = withContext(Dispatchers.IO) {
                                        runCatching { dev.airdevs.air2.core.java.JavaRuntimeDownloader().install(major) }
                                    }
                                    javaBusy = ""
                                    res.onSuccess { r ->
                                        javaRefresh++
                                        toast("已安装 Java ${r.runtime.major ?: major}：${r.runtime.versionLabel}")
                                    }.onFailure { e -> toast("下载 Java $major 失败：${e.message}") }
                                }
                            })
                        }
                    }
                },
            )
            if (javaBusy.isNotBlank()) {
                A2SettingsRow("正在下载", "正在安装 Java $javaBusy…")
            }
            if (detected.isEmpty() && customRuntimes.isEmpty()) {
                A2SettingsRow("已检测到的 Java", "未检测到 Java，请点击「添加 Java」手动添加")
            } else {
                detected.forEach { rt ->
                    val isDefault = rt.executable.toString() == manualPath
                    A2SettingsRow(
                        title = "${rt.versionLabel}${if (rt.isBuiltin) "（内置）" else ""}",
                        description = "${rt.source.name.lowercase()} · ${rt.executable}",
                        trailing = {
                            if (isDefault) Text("全局默认", color = colors.primary)
                            else A2TextButton("设为默认", onClick = { setManualPath(rt.executable.toString()); toast("已设为全局默认 Java") })
                        },
                    )
                }
                customRuntimes.forEach { (rt, rawPath) ->
                    val isDefault = rawPath == manualPath || rt.executable.toString() == manualPath
                    A2SettingsRow(
                        title = "${rt.versionLabel} · 自定义",
                        description = rawPath,
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (isDefault) Text("全局默认", color = colors.primary)
                                else A2TextButton("设为默认", onClick = { setManualPath(rawPath); toast("已设为全局默认 Java") })
                                A2TextButton("移除", onClick = {
                                    setCustomListRaw(customList.filterNot { it == rawPath }.joinToString("|"))
                                    if (manualPath == rawPath) setManualPath("")
                                    toast("已移除自定义 Java")
                                }, color = colors.error)
                            }
                        },
                    )
                }
                // 添加了路径但无法解析出 Java 的项也列出，便于移除
                customList.filter { p -> customRuntimes.none { it.second == p } }.forEach { bad ->
                    A2SettingsRow(
                        title = "自定义 Java（无法识别）",
                        description = bad,
                        trailing = { A2TextButton("移除", onClick = { setCustomListRaw(customList.filterNot { it == bad }.joinToString("|")) }, color = colors.error) },
                    )
                }
            }
        }
        SettingsGroup("账号安全") {
            A2SettingsRow("日志脱敏", "隐藏 accessToken、refreshToken、UUID", trailing = { A2Switch(maskLogs) { setMaskLogs(it) } })
        }
    }
}

@Composable
private fun DiagnosticsSettings() {
    val toast = LocalToast.current
    val (mask, setMask) = rememberPersistedBoolean("diagnostics.maskLogs", true)
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsGroup("日志") {
            A2SettingsRow("启动器日志", "logs/air2-desktop.log", trailing = { A2OutlinedButton("查看", onClick = { toast("待接入") }) })
            A2SettingsRow("日志级别", "调试日志仅用于排查问题", trailing = { Text("INFO", color = A2Colors.current.onSurfaceVariant) })
            A2SettingsRow("日志脱敏", "隐藏 accessToken、refreshToken、UUID", trailing = { A2Switch(mask) { setMask(it) } })
        }
        SettingsGroup("崩溃与诊断") {
            A2SettingsRow("崩溃报告", "暂无崩溃报告", trailing = { A2OutlinedButton("查看", onClick = { toast("待接入") }) })
            A2SettingsRow("导出诊断信息", "包含系统信息、Java 列表与脱敏日志", trailing = { A2TonalButton("导出诊断包", onClick = { toast("待接入") }) })
        }
    }
}

@Composable
private fun AboutSettings() {
    val toast = LocalToast.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsGroup("Air2 Desktop") {
            A2SettingsRow("版本", "0.1.0", trailing = { A2OutlinedButton("检查更新", onClick = { toast("待接入") }) })
            A2SettingsRow("开源许可", "GPL-3.0-or-later 及第三方组件许可", trailing = { A2OutlinedButton("查看", onClick = { toast("待接入") }) })
            A2SettingsRow("项目主页", "github.com/Air-Devs/Air2-Desktop", trailing = { Text("打开", color = A2Colors.current.primary) })
        }
        SettingsGroup("配置") {
            A2SettingsRow("导入 / 导出配置", "备份设置、实例列表与账号元数据（不含令牌）", trailing = { A2OutlinedButton("导出", onClick = { toast("待接入") }) })
            A2SettingsRow("恢复默认设置", "不会删除实例、存档与账号", trailing = { A2OutlinedButton("恢复默认", onClick = { toast("待接入") }) })
        }
        SettingsGroup("帮助与反馈") {
            A2SettingsRow("帮助文档", "常见问题、Java 安装与崩溃排查", trailing = { Text("打开", color = A2Colors.current.primary) })
            A2SettingsRow("反馈问题", "附带脱敏日志提交到 Issue", trailing = { Text("反馈", color = A2Colors.current.primary) })
        }
    }
}
