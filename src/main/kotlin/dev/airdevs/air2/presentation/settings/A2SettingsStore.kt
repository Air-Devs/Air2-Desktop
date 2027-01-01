package dev.airdevs.air2.presentation.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.airdevs.air2.presentation.theme.A2ThemeVariant
import java.util.prefs.Preferences

/**
 * 启动器设置持久化（跨平台，Windows 写入用户注册表，macOS 写入用户偏好，Linux 写入 ~/.java）。
 * 主题、亮暗与各设置开关都会保存，重启后恢复。
 */
object A2SettingsStore {
    private val prefs: Preferences = Preferences.userRoot().node("dev/airdevs/air2/desktop")

    fun getBoolean(key: String, default: Boolean): Boolean =
        runCatching { prefs.getBoolean(key, default) }.getOrDefault(default)

    fun putBoolean(key: String, value: Boolean) {
        runCatching {
            prefs.putBoolean(key, value)
            prefs.flush()
        }
    }

    fun getString(key: String, default: String): String =
        runCatching { prefs.get(key, default) }.getOrDefault(default)

    fun putString(key: String, value: String) {
        runCatching {
            prefs.put(key, value)
            prefs.flush()
        }
    }

    fun themeVariant(): A2ThemeVariant =
        runCatching { A2ThemeVariant.valueOf(getString(KEY_THEME_VARIANT, A2ThemeVariant.Embermire.name)) }
            .getOrDefault(A2ThemeVariant.Embermire)

    fun setThemeVariant(variant: A2ThemeVariant) = putString(KEY_THEME_VARIANT, variant.name)

    fun darkTheme(): Boolean = getBoolean(KEY_DARK_THEME, true)

    fun setDarkTheme(dark: Boolean) = putBoolean(KEY_DARK_THEME, dark)

    fun getInt(key: String, default: Int): Int = getString(key, default.toString()).toIntOrNull() ?: default

    fun putInt(key: String, value: Int) = putString(key, value.toString())

    const val KEY_THEME_VARIANT = "theme.variant"
    const val KEY_DARK_THEME = "theme.dark"
    const val KEY_WINDOW_X = "window.x"
    const val KEY_WINDOW_Y = "window.y"
    const val KEY_WINDOW_W = "window.width"
    const val KEY_WINDOW_H = "window.height"
    const val KEY_WINDOW_MAXIMIZED = "window.maximized"
}

/** 记住一个字符串设置：首次读取持久化值，修改时立即写回。 */
@Composable
fun rememberPersistedString(key: String, default: String): Pair<String, (String) -> Unit> {
    var value by remember { mutableStateOf(A2SettingsStore.getString(key, default)) }
    return value to { next ->
        value = next
        A2SettingsStore.putString(key, next)
    }
}

/** 记住一个布尔设置：首次读取持久化值，修改时立即写回。 */
@Composable
fun rememberPersistedBoolean(key: String, default: Boolean): Pair<Boolean, (Boolean) -> Unit> {
    var value by remember { mutableStateOf(A2SettingsStore.getBoolean(key, default)) }
    return value to { next ->
        value = next
        A2SettingsStore.putBoolean(key, next)
    }
}

val isWindowsPlatform: Boolean
    get() = System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)
