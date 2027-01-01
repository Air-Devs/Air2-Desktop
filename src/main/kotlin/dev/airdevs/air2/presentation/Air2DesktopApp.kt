package dev.airdevs.air2.presentation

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.airdevs.air2.presentation.navigation.AppDestination
import dev.airdevs.air2.presentation.screens.account.AccountScreen
import dev.airdevs.air2.presentation.screens.download.DownloadScreen
import dev.airdevs.air2.presentation.screens.home.Air2HomeScreen
import dev.airdevs.air2.presentation.screens.multiplayer.MultiplayerScreen
import dev.airdevs.air2.presentation.screens.settings.SettingsScreen
import dev.airdevs.air2.presentation.screens.versions.VersionsScreen
import dev.airdevs.air2.presentation.theme.A2Colors
import dev.airdevs.air2.presentation.theme.A2Theme
import dev.airdevs.air2.presentation.theme.A2ThemeVariant

@Composable
fun Air2DesktopApp() {
    var variant by remember { mutableStateOf(A2ThemeVariant.Embermire) }
    var darkTheme by remember { mutableStateOf(true) }

    A2Theme(variant = variant, darkTheme = darkTheme) {
        AppContent(
            variant = variant,
            darkTheme = darkTheme,
            onVariantChange = { variant = it },
            onDarkThemeChange = { darkTheme = it },
        )
    }
}

@Composable
private fun AppContent(
    variant: A2ThemeVariant,
    darkTheme: Boolean,
    onVariantChange: (A2ThemeVariant) -> Unit,
    onDarkThemeChange: (Boolean) -> Unit,
) {
    var destination by remember { mutableStateOf(AppDestination.Home) }
    val colors = A2Colors.current

    Row(Modifier.fillMaxSize().background(colors.surface)) {
        AppNavRail(
            current = destination,
            onSelect = { destination = it },
        )
        Box(Modifier.fillMaxSize()) {
            if (destination == AppDestination.Home) {
                Air2HomeScreen(
                    versionName = "1.21.1",
                    versionType = "原版 · 隔离 · 关闭",
                    accountName = "yitenchen1234",
                    accountType = "第三方 (littleskin.cn)",
                    onLaunch = { /* TODO: 接启动核心 */ },
                    onOpenAccount = { destination = AppDestination.Account },
                    onOpenDownloads = { destination = AppDestination.Download },
                    onOpenSettings = { destination = AppDestination.Settings },
                )
            } else {
                Column(Modifier.fillMaxSize()) {
                    PageTopBar(destination)
                    when (destination) {
                        AppDestination.Versions -> VersionsScreen()
                        AppDestination.Download -> DownloadScreen()
                        AppDestination.Multiplayer -> MultiplayerScreen()
                        AppDestination.Account -> AccountScreen()
                        AppDestination.Settings -> SettingsScreen(
                            variant = variant,
                            darkTheme = darkTheme,
                            onVariantChange = onVariantChange,
                            onDarkThemeChange = onDarkThemeChange,
                        )
                        else -> Unit
                    }
                }
            }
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
            val contentColor = if (selected) colors.primary else colors.onSurfaceVariant
            Column(
                modifier = Modifier
                    .width(76.dp)
                    .padding(vertical = 3.dp)
                    .background(
                        color = if (selected) colors.primaryContainer.copy(alpha = 0.35f) else Color.Transparent,
                        shape = RoundedCornerShape(16.dp),
                    )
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
private fun PageTopBar(destination: AppDestination) {
    val colors = A2Colors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            destination.title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            destination.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
    }
}
