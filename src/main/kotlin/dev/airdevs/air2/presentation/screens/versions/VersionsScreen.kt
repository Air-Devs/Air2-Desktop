package dev.airdevs.air2.presentation.screens.versions

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.airdevs.air2.presentation.components.A2Card
import dev.airdevs.air2.presentation.components.A2Chip
import dev.airdevs.air2.presentation.components.A2Dialog
import dev.airdevs.air2.presentation.components.A2TextField
import dev.airdevs.air2.presentation.components.LocalToast
import dev.airdevs.air2.presentation.components.A2Icon
import dev.airdevs.air2.presentation.components.A2IconTile
import dev.airdevs.air2.presentation.components.A2OutlinedButton
import dev.airdevs.air2.presentation.components.A2PrimaryButton
import dev.airdevs.air2.presentation.components.A2SectionTitle
import dev.airdevs.air2.presentation.components.A2Switch
import dev.airdevs.air2.presentation.components.A2TabButton
import dev.airdevs.air2.presentation.components.A2TextButton
import dev.airdevs.air2.presentation.components.A2TonalButton
import dev.airdevs.air2.presentation.theme.A2Colors
import dev.airdevs.air2.presentation.theme.A2Radius

private data class InstanceInfo(
    val name: String,
    val icon: String,
    val game: String,
    val loader: String,
    val java: String,
    val lastPlayed: String,
)

private val demoInstances = listOf(
    InstanceInfo("1.21.1 原版", "minecraft", "1.21.1", "原版（Vanilla）", "Java 21 · 内置 JDK 21.0.5", "2 小时前"),
    InstanceInfo("Fabulously Optimized", "fabric", "1.21.1", "Fabric 0.16.5 · 42 个 Mod", "Java 21 · 内置 JDK 21.0.5", "昨天"),
    InstanceInfo("Create: Above & Beyond", "modpack", "1.18.2", "Forge 40.2.0 · 整合包", "Java 17 · 已托管", "3 天前"),
    InstanceInfo("1.20.4 原版", "minecraft", "1.20.4", "原版（Vanilla）", "Java 17 · 已托管", "1 周前"),
    InstanceInfo("NeoForge 1.21.1 测试", "neoforge", "1.21.1", "NeoForge 21.1.72", "Java 21 · 内置 JDK 21.0.5", "1 个月前"),
)

private val versionTabs = listOf("概览", "Mod", "资源包 / 光影", "世界与存档", "实例设置", "日志与崩溃")

@Composable
fun VersionsScreen(modifier: Modifier = Modifier) {
    var selectedIndex by remember { mutableStateOf(0) }
    var selectedTab by remember { mutableStateOf(0) }
    var showNew by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("1.21.4 原版") }
    val selected = demoInstances[selectedIndex]
    val colors = A2Colors.current
    val toast = LocalToast.current

    Row(modifier.fillMaxSize().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.width(290.dp).fillMaxHeight()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("实例", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                Spacer(Modifier.weight(1f))
                A2TonalButton("新建实例", onClick = { showNew = true }, modifier = Modifier.height(40.dp))
            }
            Spacer(Modifier.height(10.dp))
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                demoInstances.forEachIndexed { index, item ->
                    val active = index == selectedIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (active) colors.secondaryContainer else colors.surfaceContainer,
                                RoundedCornerShape(A2Radius.M),
                            )
                            .clickable { selectedIndex = index }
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
                            )
                            Text(
                                item.loader,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (active) colors.onSecondaryContainer else colors.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        Text(item.lastPlayed, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    }
                }
            }
        }

        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            A2Card(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    A2IconTile(selected.icon, size = 68.dp, containerColor = colors.primaryContainer)
                    Column(Modifier.weight(1f)) {
                        Text(selected.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                        Text(
                            "Minecraft ${selected.game} · ${selected.loader} · ${selected.java.substringBefore(" · ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            A2PrimaryButton("启动", onClick = { toast("示例：启动核心尚未接入") })
                            A2TonalButton("实例设置", onClick = { selectedTab = 4 })
                            A2OutlinedButton("打开文件夹", onClick = { toast("打开实例文件夹（示例）") })
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                versionTabs.forEachIndexed { index, tab ->
                    A2TabButton(tab, selected = index == selectedTab, onClick = { selectedTab = index })
                }
            }

            when (selectedTab) {
                0 -> OverviewPanel(selected)
                1 -> ModPanel()
                2 -> ResourcePanel()
                3 -> WorldPanel()
                4 -> InstanceSettingsPanel()
                else -> LogPanel()
            }
        }
    }

    if (showNew) {
        A2Dialog(
            title = "新建实例",
            onDismiss = { showNew = false },
            confirmText = "创建",
            onConfirm = { showNew = false; toast("已创建实例：$newName（示例）") },
        ) {
            Text("选择游戏版本与加载器，创建后会按版本 JSON 自动补齐运行时。", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            Text("实例名称", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            A2TextField(newName, { newName = it }, placeholder = "1.21.4 原版")
            Text("加载器：原版 / Fabric / Forge / NeoForge / Quilt（后续选择）", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun OverviewPanel(instance: InstanceInfo) {
    val toast = LocalToast.current
    val colors = A2Colors.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoCard("游戏版本", instance.game, Modifier.weight(1f))
            InfoCard("加载器", instance.loader, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoCard("Java 运行时", instance.java, Modifier.weight(1f))
            InfoCard("内存分配", "4 GB / 16 GB", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoCard("游戏目录", ".minecraft/instances/1.21.1-vanilla", Modifier.weight(1f))
            InfoCard("版本隔离", "开启（独立 mods / saves）", Modifier.weight(1f))
        }
        A2Card(Modifier.fillMaxWidth()) {
            A2SectionTitle("快速操作")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                A2TonalButton("Mod 管理", onClick = { toast("示例操作（待接入核心）") })
                A2TonalButton("世界与存档", onClick = { toast("示例操作（待接入核心）") })
                A2TonalButton("日志与崩溃", onClick = { toast("示例操作（待接入核心）") })
                A2OutlinedButton("导出整合包", onClick = { toast("示例操作（待接入核心）") })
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
private fun ModPanel() {
    val toast = LocalToast.current
    val colors = A2Colors.current
    var sodium by remember { mutableStateOf(true) }
    var iris by remember { mutableStateOf(true) }
    var xaero by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("已安装 3 个 Mod", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            A2OutlinedButton("检查更新", onClick = { toast("示例操作（待接入核心）") })
            Spacer(Modifier.width(8.dp))
            A2TonalButton("从文件安装", onClick = { toast("示例操作（待接入核心）") })
        }
        ModRow("Sodium", "0.6.5+mc1.21.1 · 渲染优化", "mod", enabled = sodium, onToggle = { sodium = it }, badge = "可更新 0.6.6")
        ModRow("Iris Shaders", "1.8.1+mc1.21.1 · 光影支持", "shader", enabled = iris, onToggle = { iris = it })
        ModRow("Xaero's Minimap", "24.2.0 · 需要 Cloth Config", "mod", enabled = xaero, onToggle = { xaero = it }, badge = "缺少依赖")
    }
}

@Composable
private fun ModRow(name: String, desc: String, icon: String, enabled: Boolean, onToggle: (Boolean) -> Unit, badge: String? = null) {
    val colors = A2Colors.current
    val toast = LocalToast.current
    Row(
        Modifier.fillMaxWidth().background(colors.surfaceContainer, RoundedCornerShape(A2Radius.M)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        A2IconTile(icon, size = 38.dp)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                if (badge != null) {
                    A2Chip(badge, containerColor = if (badge.startsWith("可更新")) colors.primaryContainer else colors.tertiaryContainer, contentColor = if (badge.startsWith("可更新")) colors.onPrimaryContainer else colors.onTertiaryContainer)
                }
            }
            Text(desc, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        A2Switch(checked = enabled, onCheckedChange = onToggle)
        A2TextButton("删除", onClick = { toast("示例操作（待接入核心）") }, color = colors.error)
    }
}

@Composable
private fun ResourcePanel() {
    val toast = LocalToast.current
    val colors = A2Colors.current
    var fresh by remember { mutableStateOf(true) }
    var faithful by remember { mutableStateOf(false) }
    var comp by remember { mutableStateOf(true) }
    var bsl by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        A2SectionTitle("资源包")
        ResourceRow("Fresh Animations", "1.21.1 · 已启用", "resourcepack", fresh) { fresh = it }
        ResourceRow("Faithful 32x", "通用 · 已禁用", "resourcepack", faithful) { faithful = it }
        A2SectionTitle("光影包", modifier = Modifier.padding(top = 6.dp))
        ResourceRow("Complementary Reimagined", "Iris · 已启用", "shader", comp) { comp = it }
        ResourceRow("BSL Shaders", "Iris · 已禁用", "shader", bsl) { bsl = it }
    }
}

@Composable
private fun ResourceRow(name: String, desc: String, icon: String, enabled: Boolean, onToggle: (Boolean) -> Unit) {
    val colors = A2Colors.current
    val toast = LocalToast.current
    Row(
        Modifier.fillMaxWidth().background(colors.surfaceContainer, RoundedCornerShape(A2Radius.M)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        A2IconTile(icon, size = 38.dp)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        A2Switch(checked = enabled, onCheckedChange = onToggle)
        A2TextButton("删除", onClick = { toast("示例操作（待接入核心）") }, color = colors.error)
    }
}

@Composable
private fun WorldPanel() {
    val toast = LocalToast.current
    val colors = A2Colors.current
    var autoBackup by remember { mutableStateOf(true) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("2 个世界 · 共 1.2 GB", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            A2OutlinedButton("导入世界", onClick = { toast("示例操作（待接入核心）") })
        }
        WorldRow("新的世界", "生存模式 · 1.21.1 · 842 MB · 2 小时前", "最近游玩")
        WorldRow("创造测试", "创造模式 · 1.21.1 · 356 MB · 3 天前", null)
        A2SectionTitle("自动备份", modifier = Modifier.padding(top = 6.dp))
        Row(
            Modifier.fillMaxWidth().background(colors.surfaceContainer, RoundedCornerShape(A2Radius.M)).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            A2IconTile(Icons.Outlined.Warning, size = 38.dp)
            Column(Modifier.weight(1f)) {
                Text("启动前自动备份", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                Text("保留最近 5 份 · 上次备份 2 小时前", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            A2Switch(checked = autoBackup, onCheckedChange = { autoBackup = it })
            A2OutlinedButton("备份列表", onClick = { toast("示例操作（待接入核心）") })
        }
    }
}

@Composable
private fun WorldRow(name: String, desc: String, badge: String?) {
    val colors = A2Colors.current
    val toast = LocalToast.current
    Row(
        Modifier.fillMaxWidth().background(colors.surfaceContainer, RoundedCornerShape(A2Radius.M)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        A2IconTile("world", size = 40.dp, containerColor = colors.tertiaryContainer)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                if (badge != null) A2Chip(badge, containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer)
            }
            Text(desc, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        A2OutlinedButton("备份", onClick = { toast("示例操作（待接入核心）") })
        A2OutlinedButton("导出", onClick = { toast("示例操作（待接入核心）") })
        A2TextButton("删除", onClick = { toast("示例操作（待接入核心）") }, color = colors.error)
    }
}

@Composable
private fun InstanceSettingsPanel() {
    val toast = LocalToast.current
    val colors = A2Colors.current
    var isolated by remember { mutableStateOf(true) }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        A2Card(Modifier.fillMaxWidth()) {
            Text("实例设置", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            Spacer(Modifier.height(6.dp))
            SettingLine("Java 运行时", "自动（Java 21）")
            SettingLine("内存分配", "4 GB / 16 GB")
            SettingLine("版本隔离", if (isolated) "开启（独立 mods / saves）" else "关闭", trailing = {
                A2Switch(checked = isolated, onCheckedChange = { isolated = it })
            })
            SettingLine("JVM 参数", "留空使用全局默认（G1GC 预设）")
            SettingLine("游戏窗口", "854 × 480 窗口")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            A2OutlinedButton("导出整合包", onClick = { toast("示例操作（待接入核心）") })
            A2OutlinedButton("复制实例", onClick = { toast("示例操作（待接入核心）") })
            Spacer(Modifier.weight(1f))
            A2OutlinedButton("删除实例", onClick = { toast("示例操作（待接入核心）") })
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
private fun LogPanel() {
    val toast = LocalToast.current
    val colors = A2Colors.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            A2OutlinedButton("导出日志", onClick = { toast("示例操作（待接入核心）") })
            A2OutlinedButton("复制", onClick = { toast("示例操作（待接入核心）") })
            A2TonalButton("分析崩溃", onClick = { toast("示例操作（待接入核心）") })
        }
        A2Card(Modifier.fillMaxWidth(), color = colors.errorContainer) {
            Text(
                "最近一次启动异常退出：java.lang.OutOfMemoryError · 建议把内存从 2 GB 调到 4 GB，或检查 Mod 冲突。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onErrorContainer,
            )
        }
        A2Card(Modifier.fillMaxWidth(), color = colors.surfaceContainerLowest) {
            Text(
                "[10:22:01] [main/INFO] Launching Minecraft 1.21.1\n" +
                    "[10:22:01] [main/INFO] Java: 21.0.5 Temurin, 64-bit\n" +
                    "[10:22:02] [main/INFO] Loading 42 mods from mods/\n" +
                    "[10:22:04] [Render thread/INFO] Backend: OpenGL 4.6\n" +
                    "[10:22:06] [Render thread/WARN] Sodium: unsupported GPU driver, falling back\n" +
                    "[10:22:09] [Render thread/INFO] Sound engine started\n" +
                    "[10:31:44] [Render thread/ERROR] java.lang.OutOfMemoryError: Java heap space\n" +
                    "[10:31:45] [main/ERROR] Game crashed with exit code -1",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        A2Card(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                A2IconTile(Icons.Outlined.Warning, size = 38.dp)
                Column(Modifier.weight(1f)) {
                    Text("crash-2027-01-01_10.31.45-client.txt", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    Text("OutOfMemoryError · 堆内存不足", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                A2OutlinedButton("查看", onClick = { toast("查看崩溃报告（示例）") })
                A2OutlinedButton("上传", onClick = { toast("上传崩溃报告（示例）") })
            }
        }
    }
}
