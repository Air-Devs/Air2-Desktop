package dev.airdevs.air2.core.instance

import kotlinx.serialization.Serializable

@Serializable
data class ManagedInstance(
    val id: String,
    val name: String,
    val gameVersion: String,
    val loader: String,
    val icon: String = "minecraft",
    val group: String = "默认",
    val favorite: Boolean = false,
    val isolated: Boolean = true,
    val gameDir: String = "",
    val lastPlayedEpochMs: Long = 0L,
)

enum class InstanceSort { Name, LastPlayed, GameVersion }

data class InstanceQuery(
    val search: String = "",
    val group: String? = null,
    val favoritesOnly: Boolean = false,
    val sort: InstanceSort = InstanceSort.LastPlayed,
    val descending: Boolean = true,
)

/** 实例分组、排序、收藏、搜索与隔离模式管理（纯逻辑）。 */
class InstanceManager(initial: List<ManagedInstance> = emptyList()) {
    private val instances = initial.associateBy { it.id }.toMutableMap()

    fun all(): List<ManagedInstance> = instances.values.toList()

    fun upsert(instance: ManagedInstance) {
        instances[instance.id] = instance
    }

    fun delete(id: String): Boolean = instances.remove(id) != null

    fun setFavorite(id: String, favorite: Boolean) {
        instances[id]?.let { instances[id] = it.copy(favorite = favorite) }
    }

    fun setGroup(id: String, group: String) {
        instances[id]?.let { instances[id] = it.copy(group = group) }
    }

    fun setIcon(id: String, icon: String) {
        instances[id]?.let { instances[id] = it.copy(icon = icon) }
    }

    fun setLastPlayed(id: String, epochMs: Long) {
        instances[id]?.let { instances[id] = it.copy(lastPlayedEpochMs = epochMs) }
    }

    fun groups(): List<String> = instances.values.map { it.group }.distinct().sorted()

    fun query(q: InstanceQuery): List<ManagedInstance> {
        val filtered = instances.values.filter { inst ->
            (q.search.isBlank() || inst.name.contains(q.search, ignoreCase = true) ||
                inst.gameVersion.contains(q.search, ignoreCase = true) ||
                inst.loader.contains(q.search, ignoreCase = true)) &&
                (q.group == null || inst.group == q.group) &&
                (!q.favoritesOnly || inst.favorite)
        }
        val sorted = when (q.sort) {
            InstanceSort.Name -> filtered.sortedBy { it.name.lowercase() }
            InstanceSort.GameVersion -> filtered.sortedBy { it.gameVersion }
            InstanceSort.LastPlayed -> filtered.sortedBy { it.lastPlayedEpochMs }
        }
        return if (q.descending) sorted.reversed() else sorted
    }

    /**
     * 计算实例的实际游戏目录：采用官方启动器结构 `.minecraft/versions/<实例名>`。
     * 隔离模式使用版本独立目录，非隔离模式共享游戏根目录（.minecraft）。
     */
    fun gameDir(instance: ManagedInstance, gameRoot: String): String =
        if (instance.isolated) {
            instance.gameDir.ifBlank { "$gameRoot/versions/${instance.id}" }
        } else {
            gameRoot
        }
}
