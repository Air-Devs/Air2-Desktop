package dev.airdevs.air2.core.settings

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readText

@Serializable
data class ProxySettings(
    val type: String = "NONE", // NONE / HTTP / SOCKS5
    val host: String = "",
    val port: Int = 0,
    val username: String = "",
    @Transient val password: String = "",
) {
    val enabled: Boolean get() = type != "NONE" && host.isNotBlank() && port in 1..65535
    fun toJavaProxyHost(): String? = if (enabled) "$host:$port" else null
}

@Serializable
data class WindowState(
    val x: Int? = null,
    val y: Int? = null,
    val width: Int = 1280,
    val height: Int = 720,
    val maximized: Boolean = false,
    val scale: Float = 1f,
)

@Serializable
data class LauncherConfig(
    val schemaVersion: Int = 2,
    val language: String = "zh-CN",
    val theme: String = "Embermire",
    val darkTheme: Boolean = true,
    val animations: Boolean = true,
    val reduceMotion: Boolean = false,
    val highContrast: Boolean = false,
    val background: String = "",
    val logLevel: String = "INFO",
    val proxy: ProxySettings = ProxySettings(),
    val window: WindowState = WindowState(),
    val gameDir: String = "",
    val downloadConcurrency: Int = 8,
    val rateLimitKBps: Int = 0,
)

/** 配置读写、旧版本迁移与导入导出（不含凭据明文：导出时移除代理密码）。 */
class LauncherConfigStore(
    private val file: Path,
    private val json: Json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true },
    private val credentials: dev.airdevs.air2.core.security.CredentialStore =
        dev.airdevs.air2.core.security.CredentialStore(file.parent?.resolve(".credentials") ?: Path.of(".credentials")),
) {
    fun load(): LauncherConfig = runCatching {
        if (!file.exists()) return LauncherConfig()
        val loaded = migrate(json.decodeFromString<LauncherConfig>(file.readText()))
        // 代理密码不写入配置文件，从加密凭据存储恢复
        val password = credentials.get(CRED_PROXY_PASSWORD).orEmpty()
        if (password.isNotEmpty()) loaded.copy(proxy = loaded.proxy.copy(password = password)) else loaded
    }.getOrDefault(LauncherConfig())

    fun save(config: LauncherConfig) {
        if (config.proxy.password.isNotEmpty()) {
            runCatching { credentials.put(CRED_PROXY_PASSWORD, config.proxy.password) }
        } else {
            runCatching { credentials.remove(CRED_PROXY_PASSWORD) }
        }
        runCatching {
            Files.createDirectories(file.parent)
            val tmp = file.resolveSibling(file.fileName.toString() + ".tmp")
            Files.writeString(tmp, json.encodeToString(config))
            try {
                Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE)
            } catch (_: Exception) {
                Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            }
        }
    }

    /** 旧 schema 迁移：补齐新字段、规范化非法值。 */
    fun migrate(config: LauncherConfig): LauncherConfig {
        val migrated = config.copy(
            schemaVersion = maxOf(config.schemaVersion, 2),
            downloadConcurrency = config.downloadConcurrency.coerceIn(1, 64),
            rateLimitKBps = config.rateLimitKBps.coerceAtLeast(0),
            language = if (config.language.isBlank()) "zh-CN" else config.language,
            window = config.window.copy(
                width = config.window.width.coerceAtLeast(960),
                height = config.window.height.coerceAtLeast(600),
                scale = config.window.scale.coerceIn(0.75f, 2f),
            ),
        )
        return migrated
    }

    fun exportSanitized(config: LauncherConfig): String {
        val sanitized = config.copy(proxy = config.proxy.copy(password = ""))
        return json.encodeToString(sanitized)
    }

    fun importConfig(text: String): Result<LauncherConfig> = runCatching {
        migrate(json.decodeFromString<LauncherConfig>(text))
    }

    companion object {
        const val CRED_PROXY_PASSWORD = "proxy.password"
    }
}

/** 简易多语言表（zh-CN / en-US），后续可替换为资源文件。 */
object A2Strings {
    private val zh = mapOf(
        "nav.home" to "首页", "nav.versions" to "版本", "nav.download" to "下载",
        "nav.multiplayer" to "多人", "nav.account" to "账号", "nav.settings" to "设置", "nav.plugins" to "插件",
        "action.launch" to "启动游戏", "action.install" to "安装", "action.download" to "下载", "action.cancel" to "取消",
        "action.confirm" to "确定", "action.retry" to "重试", "state.loading" to "加载中…", "state.empty" to "暂无内容",
        "state.error" to "出错了",
    )
    private val en = mapOf(
        "nav.home" to "Home", "nav.versions" to "Versions", "nav.download" to "Download",
        "nav.multiplayer" to "Multiplayer", "nav.account" to "Accounts", "nav.settings" to "Settings", "nav.plugins" to "Plugins",
        "action.launch" to "Launch", "action.install" to "Install", "action.download" to "Download", "action.cancel" to "Cancel",
        "action.confirm" to "Confirm", "action.retry" to "Retry", "state.loading" to "Loading…", "state.empty" to "Nothing here",
        "state.error" to "Something went wrong",
    )

    fun text(key: String, language: String = "zh-CN"): String =
        if (language.lowercase().startsWith("en")) en[key] ?: zh[key] ?: key else zh[key] ?: key
}
