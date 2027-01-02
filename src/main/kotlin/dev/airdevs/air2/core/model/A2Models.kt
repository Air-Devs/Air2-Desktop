package dev.airdevs.air2.core.model

/** 游戏实例。 */
data class Instance(
    val id: String,
    val name: String,
    val icon: String,
    val gameVersion: String,
    val loader: String,
    val javaLabel: String,
    val lastPlayed: String = "",
    val isolated: Boolean = true,
    val gameDir: String = "",
)

data class ModEntry(
    val name: String,
    val description: String,
    val icon: String = "mod",
    val enabled: Boolean = true,
    val badge: String? = null,
)

data class ContentEntry(
    val name: String,
    val description: String,
    val icon: String,
    val enabled: Boolean = true,
)

data class WorldEntry(
    val name: String,
    val description: String,
    val badge: String? = null,
    val icon: String = "world",
)

data class LogEntry(val line: String, val level: String = "INFO")

data class CrashReport(
    val fileName: String,
    val summary: String,
)

/** 下载中心的资源条目。 */
data class DownloadItem(
    val icon: String,
    val name: String,
    val description: String,
    val tags: List<String>,
    val action: String,
    val source: String = "",
    val installed: Boolean = false,
)

/** 多人游戏服务器。 */
data class ServerEntry(
    val name: String,
    val address: String,
    val ping: String,
    val online: String,
    val status: String = "unknown",
)

/** 账号信息。 */
data class Account(
    val username: String,
    val typeLabel: String,
    val detail: String = "",
    val isCurrent: Boolean = false,
    val isOffline: Boolean = false,
    val tokenValid: Boolean = true,
)

data class AuthServer(
    val name: String,
    val url: String,
    val connected: Boolean = false,
)

/** 首页汇总状态。 */
data class HomeSummary(
    val account: Account? = null,
    val currentInstance: Instance? = null,
    val recentInstances: List<Instance> = emptyList(),
    val javaReady: Boolean = false,
    val javaSummary: String = "",
)
