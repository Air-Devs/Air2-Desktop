package dev.airdevs.air2.core.repository

import dev.airdevs.air2.core.model.Account
import dev.airdevs.air2.core.model.AuthServer
import dev.airdevs.air2.core.model.ContentEntry
import dev.airdevs.air2.core.model.CrashReport
import dev.airdevs.air2.core.model.DownloadItem
import dev.airdevs.air2.core.model.HomeSummary
import dev.airdevs.air2.core.model.Instance
import dev.airdevs.air2.core.model.LogEntry
import dev.airdevs.air2.core.model.ModEntry
import dev.airdevs.air2.core.model.ServerEntry
import dev.airdevs.air2.core.model.WorldEntry

/**
 * 前端与后端之间的数据契约。当前提供空实现（EmptyA2Repositories），
 * 后续接入启动核心 / 下载器 / 账号系统时逐个替换实现，页面无需改动。
 */
interface HomeRepository {
    fun summary(): HomeSummary
}

interface InstanceRepository {
    fun list(): List<Instance>
    fun mods(instanceId: String): List<ModEntry> = emptyList()
    fun resourcePacks(instanceId: String): List<ContentEntry> = emptyList()
    fun shaders(instanceId: String): List<ContentEntry> = emptyList()
    fun worlds(instanceId: String): List<WorldEntry> = emptyList()
    fun logs(instanceId: String): List<LogEntry> = emptyList()
    fun crashReports(instanceId: String): List<CrashReport> = emptyList()
    fun create(instance: Instance) {}
    fun delete(instanceId: String) {}
    fun launch(instanceId: String): Result<Unit> = Result.failure(NotImplementedError("启动核心尚未接入"))
}

data class DownloadOptions(
    val instanceName: String = "",
    val loader: String = "原版",
    val isolated: Boolean = true,
    val loaderVersion: String = "",
    val withApi: Boolean = false,
)

interface DownloadRepository {
    /** category: game / loader / mod / modpack / resource / shader / datapack */
    fun list(category: String): List<DownloadItem> = emptyList()
    fun submit(item: DownloadItem, options: DownloadOptions = DownloadOptions()): Result<Unit> = Result.failure(NotImplementedError("下载器尚未接入"))
    fun reload() {}
}

interface MultiplayerRepository {
    fun servers(): List<ServerEntry> = emptyList()
    fun add(server: ServerEntry) {}
    fun remove(server: ServerEntry) {}
}

interface AccountRepository {
    fun accounts(): List<Account> = emptyList()
    fun authServers(): List<AuthServer> = emptyList()
}

interface RuntimeRepository {
    /** 已探测到的 Java 运行时（内置 / 系统 / 托管）。 */
    fun installed(): List<String> = emptyList()
}

/** 默认空实现：页面显示空状态，不展示任何假数据。 */
object EmptyA2Repositories : HomeRepository, InstanceRepository, DownloadRepository, MultiplayerRepository, AccountRepository, RuntimeRepository {
    override fun summary(): HomeSummary = HomeSummary()
    override fun list(): List<Instance> = emptyList()
    override fun list(category: String): List<DownloadItem> = emptyList()
}

/** 一组仓库，供界面注入。 */
data class A2Repositories(
    val home: HomeRepository = EmptyA2Repositories,
    val instances: InstanceRepository = EmptyA2Repositories,
    val downloads: DownloadRepository = EmptyA2Repositories,
    val multiplayer: MultiplayerRepository = EmptyA2Repositories,
    val accounts: AccountRepository = EmptyA2Repositories,
    val runtimes: RuntimeRepository = EmptyA2Repositories,
)
