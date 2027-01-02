package dev.airdevs.air2.core.paths

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class GameDirectoryKind { DEFAULT, OFFICIAL, CUSTOM }

@Serializable
data class GameDirectoryEntry(
    val name: String,
    val path: String,
    val kind: String, // default / official / custom
)

@Serializable
data class GameDirectoryState(
    val selectedPath: String = "",
    val custom: List<GameDirectoryEntry> = emptyList(),
)

/**
 * 游戏目录管理：
 * - 默认目录 = `<安装目录>/.minecraft`
 * - 官方启动器目录：检测到才作为预设显示
 * - 支持添加/移除自定义目录，当前选中目录持久化
 */
class GameDirectoryManager(
    private val defaultDir: String,
    private val officialDir: String? = null,
) {
    private var state = GameDirectoryState()

    fun load(jsonText: String?, json: Json = Json { ignoreUnknownKeys = true }) {
        state = runCatching { if (jsonText.isNullOrBlank()) GameDirectoryState() else json.decodeFromString<GameDirectoryState>(jsonText) }
            .getOrDefault(GameDirectoryState())
    }

    fun export(json: Json = Json { encodeDefaults = true }): String = json.encodeToString(state)

    fun directories(): List<GameDirectoryEntry> {
        val list = mutableListOf<GameDirectoryEntry>()
        list += GameDirectoryEntry("默认目录", defaultDir, GameDirectoryKind.DEFAULT.name.lowercase())
        if (officialDir != null) list += GameDirectoryEntry("官方启动器文件夹", officialDir, GameDirectoryKind.OFFICIAL.name.lowercase())
        list += state.custom
        return list
    }

    fun selected(): GameDirectoryEntry {
        val all = directories()
        return all.firstOrNull { it.path == state.selectedPath } ?: all.first()
    }

    fun select(path: String): Boolean {
        if (directories().none { it.path == path }) return false
        state = state.copy(selectedPath = path)
        return true
    }

    fun addCustom(name: String, path: String): Result<GameDirectoryEntry> {
        val trimmed = path.trim()
        if (trimmed.isBlank()) return Result.failure(IllegalArgumentException("目录路径不能为空"))
        if (directories().any { it.path.equals(trimmed, ignoreCase = true) }) {
            return Result.failure(IllegalArgumentException("该目录已存在"))
        }
        val entry = GameDirectoryEntry(name.ifBlank { trimmed.substringAfterLast('/').substringAfterLast('\\').ifBlank { "自定义目录" } }, trimmed, GameDirectoryKind.CUSTOM.name.lowercase())
        state = state.copy(custom = state.custom + entry)
        return Result.success(entry)
    }

    fun removeCustom(path: String): Boolean {
        if (state.custom.none { it.path == path }) return false
        state = state.copy(custom = state.custom.filterNot { it.path == path })
        if (state.selectedPath == path) state = state.copy(selectedPath = defaultDir)
        return true
    }
}
