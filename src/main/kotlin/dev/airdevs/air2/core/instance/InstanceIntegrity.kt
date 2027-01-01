package dev.airdevs.air2.core.instance

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists

data class IntegrityReport(
    val missingFiles: List<String>,
) {
    val ok: Boolean get() = missingFiles.isEmpty()
}

/** 检查实例目录中必要的组件（版本 json、jar、libraries、assets 索引等）是否齐全。 */
object InstanceIntegrity {
    private val requiredRelative = listOf(
        "versions",
        "libraries",
        "assets",
    )

    fun check(gameDir: Path, versionId: String? = null): IntegrityReport {
        val missing = mutableListOf<String>()
        for (dir in requiredRelative) {
            if (!gameDir.resolve(dir).exists()) missing += dir
        }
        if (versionId != null) {
            val vdir = gameDir.resolve("versions").resolve(versionId)
            if (!vdir.resolve("$versionId.json").exists()) missing += "versions/$versionId/$versionId.json"
            if (!vdir.resolve("$versionId.jar").exists()) missing += "versions/$versionId/$versionId.jar"
        }
        return IntegrityReport(missing)
    }
}

/** 世界锁检测：会话锁文件存在即视为被占用（游戏运行时或上次异常退出残留）。 */
object WorldLock {
    fun isLocked(worldDir: Path): Boolean = worldDir.resolve("session.lock").exists()

    fun lockFile(worldDir: Path): Path = worldDir.resolve("session.lock")

    /** 尝试清理过期的 session.lock（仅当确认没有运行中进程时由调用方决定）。 */
    fun clearStaleLock(worldDir: Path): Boolean = runCatching {
        val f = lockFile(worldDir)
        if (f.exists()) Files.delete(f)
        true
    }.getOrDefault(false)
}
