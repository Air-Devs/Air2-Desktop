package dev.airdevs.air2.presentation.screens.account

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import dev.airdevs.air2.presentation.components.A2Card
import dev.airdevs.air2.presentation.components.A2Chip
import dev.airdevs.air2.presentation.components.A2Dialog
import dev.airdevs.air2.presentation.components.A2TextField
import dev.airdevs.air2.presentation.components.LocalToast
import dev.airdevs.air2.presentation.components.A2IconTile
import dev.airdevs.air2.presentation.components.A2OutlinedButton
import dev.airdevs.air2.presentation.components.A2PrimaryButton
import dev.airdevs.air2.presentation.components.A2SectionTitle
import dev.airdevs.air2.presentation.components.A2TextButton
import dev.airdevs.air2.presentation.components.A2TonalButton
import dev.airdevs.air2.presentation.theme.A2Colors
import dev.airdevs.air2.presentation.theme.A2Radius

@Composable
fun AccountScreen(modifier: Modifier = Modifier) {
    val colors = A2Colors.current
    val toast = LocalToast.current
    var showLogin by remember { mutableStateOf(false) }
    var showSkin by remember { mutableStateOf(false) }
    var showAuthlib by remember { mutableStateOf(false) }
    var authName by remember { mutableStateOf("") }
    var authUrl by remember { mutableStateOf("") }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            A2OutlinedButton("刷新令牌", onClick = { toast("刷新全部账号令牌（示例）") })
            Spacer(Modifier.weight(1f))
            A2PrimaryButton("添加账号", onClick = { showLogin = true })
        }

        A2SectionTitle("我的账号")
        A2Card(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    Modifier.size(52.dp).background(colors.primaryContainer, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Y", color = colors.onPrimaryContainer, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge)
                }
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("yitenchen1234", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                        A2Chip("当前使用", containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer)
                    }
                    Text("第三方 (littleskin.cn) · 皮肤已同步 · 令牌有效", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(38.dp).background(colors.primaryContainer, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                            Text("Y", color = colors.onPrimaryContainer, fontWeight = FontWeight.Bold)
                        }
                        Text("角色：yitenchen1234 · 皮肤：A2 默认皮肤 · 披风：无", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        A2OutlinedButton("更换皮肤", onClick = { showSkin = true })
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    A2TextButton("刷新令牌", onClick = { toast("已刷新登录令牌（示例）") })
                    A2TextButton("重新登录", onClick = { showLogin = true })
                    A2TextButton("登出", onClick = { toast("已登出当前账号（示例）") }, color = colors.error)
                }
            }
        }
        A2Card(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    Modifier.size(52.dp).background(colors.surfaceContainerHigh, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("S", color = colors.onSurfaceVariant, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge)
                }
                Column(Modifier.weight(1f)) {
                    Text("Steve_Offline", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    Text("离线账号 · 仅限单机与离线服务器", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                A2OutlinedButton("切换", onClick = { toast("已切换账号（示例）") })
                A2TextButton("移除", onClick = { toast("移除账号（示例）") }, color = colors.error)
            }
        }
        A2Card(Modifier.fillMaxWidth(), color = colors.errorContainer) {
            Text(
                "微软账号「Player_MS」登录失败：令牌已过期，需要重新登录。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onErrorContainer,
            )
        }

        A2SectionTitle("认证服务器（authlib-injector）", action = { A2TextButton("管理", onClick = { showAuthlib = true }) })
        A2Card(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                A2IconTile(Icons.Outlined.Dns, size = 38.dp)
                Column(Modifier.weight(1f)) {
                    Text("LittleSkin", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    Text("https://littleskin.cn/api/yggdrasil", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                A2Chip("已连接", containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer)
                A2OutlinedButton("检查", onClick = { toast("认证服务器连接正常（示例）") })
                A2TextButton("移除", onClick = { toast("移除认证服务器（示例）") }, color = colors.error)
            }
        }

        A2SectionTitle("登录方式")
        LoginOption("微软正版账号", "OAuth 设备码登录 · 自动刷新令牌", Icons.Outlined.AccountCircle) { showLogin = true }
        LoginOption("第三方认证（authlib-injector）", "LittleSkin、Yggdrasil 兼容服务器", Icons.Outlined.Link) { showAuthlib = true }
        LoginOption("离线账号", "自定义用户名 · 不联网验证 · 仅限单机与离线服", Icons.Outlined.Person) { showLogin = true }
        A2Card(Modifier.fillMaxWidth()) {
            Text(
                "凭据仅保存在本机安全存储中，不会写入日志或上传；界面展示与日志输出均自动脱敏。错误提示会区分密码错误、网络不可达、SSL 证书问题与服务器响应异常。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }

    if (showLogin) {
        A2Dialog(title = "添加账号", onDismiss = { showLogin = false }, confirmText = "开始登录", onConfirm = { showLogin = false; toast("示例：打开登录流程") }) {
            Text("选择登录方式。微软账号将打开浏览器完成设备码登录，凭据仅保存在本机。", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            Text("• 微软正版账号：浏览器输入设备码完成登录\n• 第三方认证：输入认证服务器地址与账号密码\n• 离线账号：仅输入用户名，不联网验证", style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
        }
    }
    if (showSkin) {
        A2Dialog(title = "更换皮肤 / 披风", onDismiss = { showSkin = false }, confirmText = "选择文件", onConfirm = { showSkin = false; toast("选择皮肤文件（示例）") }) {
            Text("当前角色：yitenchen1234 · 皮肤：A2 默认皮肤 · 披风：无", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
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
                if (authUrl.isNotBlank()) toast("已添加认证服务器：${authName.ifBlank { authUrl }}（示例）")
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
