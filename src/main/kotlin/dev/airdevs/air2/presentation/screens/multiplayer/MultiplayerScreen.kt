package dev.airdevs.air2.presentation.screens.multiplayer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.airdevs.air2.presentation.components.A2Card
import dev.airdevs.air2.presentation.components.A2Chip
import dev.airdevs.air2.presentation.components.A2Dialog
import dev.airdevs.air2.presentation.components.A2TextField
import dev.airdevs.air2.presentation.components.A2TextButton
import dev.airdevs.air2.presentation.components.LocalToast
import dev.airdevs.air2.presentation.components.A2IconTile
import dev.airdevs.air2.presentation.components.A2OutlinedButton
import dev.airdevs.air2.presentation.components.A2PrimaryButton
import dev.airdevs.air2.presentation.components.A2TonalButton
import dev.airdevs.air2.presentation.theme.A2Colors
import dev.airdevs.air2.presentation.theme.A2Radius

private data class ServerInfo(val name: String, val address: String, val ping: String, val online: String, val status: String)

private val initialServers = listOf(
    ServerInfo("Hypixel", "mc.hypixel.net", "38 ms", "34,215 在线", "ok"),
    ServerInfo("2b2t", "connect.2b2t.org", "126 ms", "582 在线", "warn"),
    ServerInfo("Mineplex", "us.mineplex.com", "超时", "不可达", "bad"),
    ServerInfo("LittleSkin 测试服", "mc.littleskin.cn:25565", "21 ms", "12 在线", "ok"),
)

@Composable
fun MultiplayerScreen(modifier: Modifier = Modifier) {
    val colors = A2Colors.current
    val toast = LocalToast.current
    val servers = remember { mutableStateListOf<ServerInfo>().apply { addAll(initialServers) } }
    var showAdd by remember { mutableStateOf(false) }
    var showDirect by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newAddress by remember { mutableStateOf("") }
    var directAddress by remember { mutableStateOf("") }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            A2OutlinedButton("刷新延迟", onClick = { toast("正在刷新全部服务器延迟（示例）") })
            A2TonalButton("直接连接", onClick = { showDirect = true })
            Spacer(Modifier.weight(1f))
            A2PrimaryButton("添加服务器", onClick = { showAdd = true })
        }
        A2Card(Modifier.fillMaxWidth(), color = colors.tertiaryContainer) {
            Text(
                "「LittleSkin 测试服」要求 Minecraft 1.21.1 + Fabric，当前选中实例为 Forge 1.18.2，加入前请切换实例。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onTertiaryContainer,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            servers.forEach { server ->
                ServerRow(server, onJoin = { toast("正在加入 ${server.name}（示例）") }, onFavorite = { toast("已收藏 ${server.name}（示例）") }, onDelete = { servers.remove(server); toast("已删除 ${server.name}") })
            }
        }
        A2Card(Modifier.fillMaxWidth()) {
            Text(
                "服务器延迟通过每个实例的服务器列表实时探测；支持直接加入、收藏与快速连接。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }

    if (showAdd) {
        A2Dialog(
            title = "添加服务器",
            onDismiss = { showAdd = false },
            confirmText = "添加",
            onConfirm = {
                if (newAddress.isNotBlank()) {
                    servers.add(ServerInfo(newName.ifBlank { newAddress }, newAddress, "— ms", "0 在线", "ok"))
                    toast("已添加服务器：${newName.ifBlank { newAddress }}")
                }
                newName = ""; newAddress = ""; showAdd = false
            },
        ) {
            Text("服务器地址", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            A2TextField(newAddress, { newAddress = it }, placeholder = "play.example.com")
            Text("名称（可选）", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            A2TextField(newName, { newName = it }, placeholder = "我的服务器")
        }
    }
    if (showDirect) {
        A2Dialog(
            title = "直接连接",
            onDismiss = { showDirect = false },
            confirmText = "连接",
            onConfirm = { showDirect = false; toast("正在连接 ${directAddress.ifBlank { "服务器" }}（示例）") },
        ) {
            Text("输入服务器地址直接进入游戏，可同时保存到服务器列表。", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            A2TextField(directAddress, { directAddress = it }, placeholder = "play.example.com")
        }
    }
}

@Composable
private fun ServerRow(server: ServerInfo, onJoin: () -> Unit, onFavorite: () -> Unit, onDelete: () -> Unit) {
    val colors = A2Colors.current
    val pingColor = when (server.status) {
        "bad" -> colors.error
        "warn" -> colors.tertiary
        else -> colors.primary
    }
    Row(
        Modifier.fillMaxWidth().background(colors.surfaceContainer, RoundedCornerShape(A2Radius.L)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        A2IconTile("world", size = 46.dp)
        Column(Modifier.weight(1f)) {
            Text(server.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            Text(server.address, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            A2Chip(server.ping, containerColor = colors.surfaceContainerHigh, contentColor = pingColor)
            Text(server.online, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
        A2TextButton("收藏", onClick = onFavorite)
        A2OutlinedButton("加入", onClick = onJoin)
        A2TextButton("删除", onClick = onDelete, color = colors.error)
    }
}
