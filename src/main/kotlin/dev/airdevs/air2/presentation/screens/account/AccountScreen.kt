package dev.airdevs.air2.presentation.screens.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.airdevs.air2.core.model.Account
import dev.airdevs.air2.core.model.AuthServer
import dev.airdevs.air2.core.repository.AccountRepository
import dev.airdevs.air2.presentation.components.A2Card
import dev.airdevs.air2.presentation.components.A2Chip
import dev.airdevs.air2.presentation.components.A2Dialog
import dev.airdevs.air2.presentation.components.A2IconTile
import dev.airdevs.air2.presentation.components.A2OutlinedButton
import dev.airdevs.air2.presentation.components.A2PrimaryButton
import dev.airdevs.air2.presentation.components.A2SectionTitle
import dev.airdevs.air2.presentation.components.A2TextButton
import dev.airdevs.air2.presentation.components.A2TabButton
import dev.airdevs.air2.presentation.components.A2TextField
import dev.airdevs.air2.presentation.components.A2TonalButton
import dev.airdevs.air2.presentation.components.LocalToast
import dev.airdevs.air2.presentation.settings.A2SettingsStore
import dev.airdevs.air2.presentation.theme.A2Colors
import dev.airdevs.air2.presentation.theme.A2Radius

@Composable
fun AccountScreen(repository: AccountRepository, modifier: Modifier = Modifier, onAccountChanged: () -> Unit = {}) {
    val colors = A2Colors.current
    val toast = LocalToast.current
    val repositoryAccounts = remember { repository.accounts() }
    val authServers = remember { repository.authServers() }
    var showLogin by remember { mutableStateOf(false) }
    var showOffline by remember { mutableStateOf(false) }
    var offlineNameInput by remember { mutableStateOf("") }
    fun loadOfflineList(): List<String> =
        A2SettingsStore.getString("account.offline.list", "Steve").split('|').map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { listOf("Steve") }
    var offlineList by remember { mutableStateOf(loadOfflineList()) }
    var currentOffline by remember { mutableStateOf(A2SettingsStore.getString("account.offlineUsername", offlineList.first())) }
    fun persistOffline(list: List<String>, current: String) {
        val clean = list.map { it.trim() }.filter { it.isNotBlank() }.distinct().ifEmpty { listOf("Steve") }
        offlineList = clean
        currentOffline = if (clean.contains(current)) current else clean.first()
        A2SettingsStore.putString("account.offline.list", clean.joinToString("|"))
        A2SettingsStore.putString("account.offlineUsername", currentOffline)
        onAccountChanged()
    }
    val accounts: List<Account> = offlineList.map { name ->
        Account(
            username = name,
            typeLabel = "离线账号",
            detail = if (name == currentOffline) "当前使用 · 仅限单机与离线服务器" else "仅限单机与离线服务器",
            isCurrent = name == currentOffline,
            isOffline = true,
        )
    } + repositoryAccounts.filter { !it.isOffline }
    var showSkin by remember { mutableStateOf(false) }
    var showAuthlib by remember { mutableStateOf(false) }
    var authName by remember { mutableStateOf("") }
    var authUrl by remember { mutableStateOf("") }
    val characters = remember { listOf("yitenchen1234" to "Y", "Alex" to "A") }
    var selectedCharacter by remember { mutableStateOf(characters.first()) }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            A2OutlinedButton("刷新令牌", onClick = { toast("刷新全部账号令牌（待接入）") })
            Spacer(Modifier.weight(1f))
            A2PrimaryButton("添加账号", onClick = { showLogin = true })
        }

        A2SectionTitle("我的账号")
        if (accounts.isEmpty()) {
            A2Card(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("还没有账号", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    Text("添加微软正版、第三方认证或离线账号。", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                }
            }
        } else {
            accounts.forEach { account ->
                AccountCard(
                    account,
                    toast,
                    onRelogin = { showLogin = true },
                    onSkin = { showSkin = true },
                    onSwitch = {
                        if (account.isOffline) {
                            persistOffline(offlineList, account.username)
                            toast("已切换到离线账号：${account.username}")
                        } else toast("账号切换（待接入）")
                    },
                    onRemove = {
                        if (account.isOffline) {
                            if (offlineList.size <= 1) {
                                toast("至少保留一个离线账号")
                            } else {
                                persistOffline(offlineList - account.username, currentOffline)
                                toast("已移除离线账号：${account.username}")
                            }
                        } else toast("移除账号（待接入）")
                    },
                )
            }
        }

        A2SectionTitle("认证服务器（authlib-injector）", action = { A2TextButton("管理", onClick = { showAuthlib = true }) })
        if (authServers.isEmpty()) {
            A2Card(Modifier.fillMaxWidth()) {
                Text("还没有认证服务器，点击「管理」添加 authlib-injector 兼容服务器。", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        } else {
            authServers.forEach { server -> AuthServerRow(server, toast) }
        }

        A2SectionTitle("登录方式")
        LoginOption("微软正版账号", "OAuth 设备码登录 · 自动刷新令牌", Icons.Outlined.AccountCircle) { showLogin = true }
        LoginOption("第三方认证（authlib-injector）", "LittleSkin、Yggdrasil 兼容服务器", Icons.Outlined.Link) { showAuthlib = true }
        LoginOption("离线账号", "自定义用户名 · 不联网验证 · 仅限单机与离线服", Icons.Outlined.Person) { showOffline = true }
        A2Card(Modifier.fillMaxWidth()) {
            Text(
                "凭据仅保存在本机安全存储中，不会写入日志或上传；界面展示与日志输出均自动脱敏。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }

    if (showLogin) {
        A2Dialog(title = "添加账号", onDismiss = { showLogin = false }, confirmText = "开始登录", onConfirm = { showLogin = false; toast("登录流程（待接入）") }) {
            Text("选择登录方式。微软账号将打开浏览器完成设备码登录，凭据仅保存在本机。", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            Text("• 微软正版账号：浏览器输入设备码完成登录\n• 第三方认证：输入认证服务器地址与账号密码\n• 离线账号：仅输入用户名，不联网验证", style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
        }
    }
    if (showOffline) {
        A2Dialog(
            title = "添加离线账号",
            onDismiss = { showOffline = false },
            confirmText = "添加并设为当前",
            onConfirm = {
                val name = offlineNameInput.trim()
                if (name.isBlank()) {
                    toast("请输入用户名")
                } else if (name.length > 16) {
                    toast("用户名最长 16 个字符")
                } else if (offlineList.contains(name)) {
                    toast("该用户名已存在")
                    persistOffline(offlineList, name)
                    showOffline = false
                } else {
                    persistOffline(offlineList + name, name)
                    offlineNameInput = ""
                    showOffline = false
                    toast("已添加离线账号：$name")
                }
            },
        ) {
            Text("离线账号仅用于单机与离线服务器；用户名将用于生成离线 UUID。", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            A2TextField(offlineNameInput, { input -> offlineNameInput = input.filter { it.isLetterOrDigit() || it == '_' }.take(16) }, placeholder = "例如 Steve")
        }
    }
    if (showSkin) {
        A2Dialog(title = "更换皮肤 / 披风", onDismiss = { showSkin = false }, confirmText = "选择文件", onConfirm = { showSkin = false; toast("皮肤管理（待接入）") }) {
            Text("可从本地文件上传皮肤，或从当前认证服务器同步角色皮肤。", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
    }
    if (showAuthlib) {
        A2Dialog(
            title = "认证服务器管理",
            onDismiss = { showAuthlib = false },
            confirmText = "添加",
            onConfirm = {
                showAuthlib = false
                if (authUrl.isNotBlank()) toast("认证服务器管理（待接入）：${authName.ifBlank { authUrl }}")
                authName = ""; authUrl = ""
            },
        ) {
            Text("添加 authlib-injector 兼容的认证服务器，用于外置登录。", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            Text("服务器名称", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            A2TextField(authName, { authName = it }, placeholder = "LittleSkin")
            Text("API 根地址", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            A2TextField(authUrl, { authUrl = it }, placeholder = "https://example.com/api/yggdrasil")
        }
    }
}

@Composable
private fun AccountCard(account: Account, toast: (String) -> Unit, onRelogin: () -> Unit, onSkin: () -> Unit, onSwitch: () -> Unit = {}, onRemove: () -> Unit = {}) {
    val colors = A2Colors.current
    A2Card(Modifier.fillMaxWidth(), color = if (account.isCurrent) colors.primaryContainer.copy(alpha = 0.35f) else colors.surfaceContainer) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                Modifier.size(52.dp).background(if (account.isOffline) colors.surfaceContainerHigh else colors.primaryContainer, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    account.username.take(1).uppercase(),
                    color = if (account.isOffline) colors.onSurfaceVariant else colors.onPrimaryContainer,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(account.username, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    if (account.isCurrent) A2Chip("当前使用", containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer)
                }
                Text(
                    listOfNotNull(account.typeLabel.takeIf { it.isNotBlank() }, account.detail.takeIf { it.isNotBlank() }).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                if (!account.isOffline) {
                    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        A2OutlinedButton("更换皮肤", onClick = onSkin)
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                if (!account.isOffline) {
                    A2TextButton("刷新令牌", onClick = { toast("刷新令牌（待接入）") })
                    A2TextButton("重新登录", onClick = onRelogin)
                    A2TextButton("登出", onClick = { toast("登出账号（待接入）") }, color = colors.error)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (!account.isCurrent) A2OutlinedButton("切换", onClick = onSwitch)
                        A2TextButton("移除", onClick = onRemove, color = colors.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthServerRow(server: AuthServer, toast: (String) -> Unit) {
    val colors = A2Colors.current
    A2Card(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            A2IconTile(Icons.Outlined.Dns, size = 38.dp)
            Column(Modifier.weight(1f)) {
                Text(server.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                Text(server.url, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            A2Chip(if (server.connected) "已连接" else "未连接", containerColor = if (server.connected) colors.primaryContainer else colors.surfaceContainerHigh, contentColor = if (server.connected) colors.onPrimaryContainer else colors.onSurfaceVariant)
            A2OutlinedButton("检查", onClick = { toast("检查认证服务器（待接入）") })
            A2TextButton("移除", onClick = { toast("移除认证服务器（待接入）") }, color = colors.error)
        }
    }
}

@Composable
private fun LoginOption(title: String, desc: String, icon: ImageVector, onClick: () -> Unit) {
    val colors = A2Colors.current
    Row(
        Modifier.fillMaxWidth().background(colors.surfaceContainer, RoundedCornerShape(A2Radius.M)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        A2IconTile(icon, size = 38.dp)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        A2TonalButton("添加", onClick = onClick)
    }
}
