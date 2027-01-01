package dev.airdevs.air2.presentation.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

enum class AppDestination(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
) {
    Home("首页", "Air2 桌面启动器", Icons.Outlined.Home),
    Versions("版本与实例", "管理你的游戏实例", Icons.Outlined.List),
    Download("下载中心", "游戏、Mod、整合包与资源", Icons.Outlined.Download),
    Multiplayer("多人游戏", "服务器列表与延迟", Icons.Outlined.People),
    Account("账号管理", "微软 / 第三方 / 离线", Icons.Outlined.AccountCircle),
    Plugins("插件", "扩展与界面定制", Icons.Outlined.Extension),
    Settings("设置", "启动器偏好", Icons.Outlined.Settings),
}
