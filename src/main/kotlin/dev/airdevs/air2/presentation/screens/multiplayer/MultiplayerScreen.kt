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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.airdevs.air2.core.model.ServerEntry
import dev.airdevs.air2.core.repository.MultiplayerRepository
import dev.airdevs.air2.presentation.components.A2Card
import dev.airdevs.air2.presentation.components.A2Chip
import dev.airdevs.air2.presentation.components.A2Dialog
import dev.airdevs.air2.presentation.components.A2IconTile
import dev.airdevs.air2.presentation.components.A2OutlinedButton
import dev.airdevs.air2.presentation.components.A2PrimaryButton
import dev.airdevs.air2.presentation.components.A2TextField
import dev.airdevs.air2.presentation.components.A2TextButton
import dev.airdevs.air2.presentation.components.A2TonalButton
import dev.airdevs.air2.presentation.components.LocalToast
import dev.airdevs.air2.presentation.settings.A2SettingsStore
import dev.airdevs.air2.core.server.ServerPinger
import dev.airdevs.air2.core.server.ServersDat
import dev.airdevs.air2.core.paths.AppPaths
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import dev.airdevs.air2.presentation.theme.A2Colors
import dev.airdevs.air2.presentation.theme.A2Radius

@Composable
fun MultiplayerScreen(repository: MultiplayerRepository, modifier: Modifier = Modifier) {
    val colors = A2Colors.current
    val toast = LocalToast.current
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableStateOf(0) }
    var pinging by remember { mutableStateOf(false) }
    fun loadServers(): List<ServerEntry> = A2SettingsStore.getString("multiplayer.servers", "")
        .split('\n').filter { it.contains('|') }.map { line ->
            val p = line.split('|')
            ServerEntry(
                name = p.getOrElse(0) { "" },
                address = p.getOrElse(1) { "" },
                ping = p.getOrElse(2) { "—" },
                online = p.getOrElse(3) { "" },
                status = p.getOrElse(4) { "unknown" },
            )
        }
    fun saveServers(list: List<ServerEntry>) {
        A2SettingsStore.putString("multiplayer.servers", list.joinToString("\n") { "${it.name}|${it.address}|${it.ping}|${it.online}|${it.status}" })
        ServersDat.write(AppPaths.defaultMinecraftDir(), list)
    }
    val servers = remember(refresh) { loadServers() }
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
            A2OutlinedButton(if (pinging) "探测中…" else "刷新延迟", enabled = !pinging, onClick = {
                if (servers.isEmpty()) { toast("还没有服务器"); return@A2OutlinedButton }
                pinging = true
                scope.launch(Dispatchers.IO) {
                    val updated = servers.map { ServerPinger.ping(it.address) }
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        saveServers(updated)
                        refresh++
                        pinging = false
                        toast("延迟探测完成")
                    }
                }
            })
            A2TonalButton("直接连接", onClick = { showDirect = true })
            Spacer(Modifier.weight(1f))
            A2PrimaryButton("添加服务器", onClick = { showAdd = true })
        }
        if (servers.isEmpty()) {
            A2Card(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("还没有服务器", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    Text("点击「添加服务器」保存服务器地址，或直接连接。", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                servers.forEach { server ->
                    ServerRow(
                        server = server,
                        onJoin = { toast("请先在版本与实例页启动游戏后加入 ${server.name}") },
                        onFavorite = { toast("收藏服务器（待接入）") },
                        onDelete = { saveServers(servers - server); refresh++; toast("已删除 ${server.name}") },
                    )
                }
            }
        }
        A2Card(Modifier.fillMaxWidth()) {
            Text(
                "服务器延迟会在接入多人游戏模块后实时探测；支持直接加入、收藏与快速连接。",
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
                    val entry = ServerEntry(newName.ifBlank { newAddress }, newAddress, "—", "", "unknown")
                    saveServers(servers + entry)
                    refresh++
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
            onConfirm = { showDirect = false; toast("正在连接 ${directAddress.ifBlank { "服务器" }}（待接入）") },
        ) {
            Text("输入服务器地址直接进入游戏，可同时保存到服务器列表。", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            A2TextField(directAddress, { directAddress = it }, placeholder = "play.example.com")
        }
    }
}

@Composable
private fun ServerRow(server: ServerEntry, onJoin: () -> Unit, onFavorite: () -> Unit, onDelete: () -> Unit) {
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
            if (server.ping.isNotBlank()) A2Chip(server.ping, containerColor = colors.surfaceContainerHigh, contentColor = pingColor)
            if (server.online.isNotBlank()) Text(server.online, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
        A2TextButton("收藏", onClick = onFavorite)
        A2OutlinedButton("加入", onClick = onJoin)
        A2TextButton("删除", onClick = onDelete, color = colors.error)
    }
}
