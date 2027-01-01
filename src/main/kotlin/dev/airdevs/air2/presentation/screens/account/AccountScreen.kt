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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.airdevs.air2.presentation.components.A2Card
import dev.airdevs.air2.presentation.components.A2Chip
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
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            A2OutlinedButton("刷新令牌", onClick = {})
            Spacer(Modifier.weight(1f))
            A2PrimaryButton("添加账号", onClick = {})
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
                }
                Column(horizontalAlignment = Alignment.End) {
                    A2TextButton("刷新令牌", onClick = {})
                    A2TextButton("重新登录", onClick = {})
                    A2TextButton("登出", onClick = {}, color = colors.error)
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
                A2OutlinedButton("切换", onClick = {})
                A2TextButton("移除", onClick = {}, color = colors.error)
            }
        }
        A2Card(Modifier.fillMaxWidth(), color = colors.errorContainer) {
            Text(
                "微软账号「Player_MS」登录失败：令牌已过期，需要重新登录。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onErrorContainer,
            )
        }

        A2SectionTitle("认证服务器（authlib-injector）")
        A2Card(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                A2IconTile("java", size = 38.dp)
                Column(Modifier.weight(1f)) {
                    Text("LittleSkin", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    Text("https://littleskin.cn/api/yggdrasil", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                A2Chip("已连接", containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer)
                A2OutlinedButton("检查", onClick = {})
                A2TextButton("移除", onClick = {}, color = colors.error)
            }
        }

        A2SectionTitle("登录方式")
        LoginOption("微软正版账号", "OAuth 设备码登录 · 自动刷新令牌", "minecraft")
        LoginOption("第三方认证（authlib-injector）", "LittleSkin、Yggdrasil 兼容服务器", "java")
        LoginOption("离线账号", "自定义用户名 · 不联网验证 · 仅限单机与离线服", "cleanroom")
        A2Card(Modifier.fillMaxWidth()) {
            Text(
                "凭据仅保存在本机安全存储中，不会写入日志或上传；界面展示与日志输出均自动脱敏。错误提示会区分密码错误、网络不可达、SSL 证书问题与服务器响应异常。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LoginOption(title: String, desc: String, icon: String) {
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
        A2TonalButton("添加", onClick = {})
    }
}
