package dev.airdevs.air2.core.world

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.io.path.exists
import kotlin.io.path.name

data class WorldInfo(
    val name: String,
    val directory: Path,
    val sizeBytes: Long,
    val lastModifiedEpochMs: Long,
    val locked: Boolean,
) {
    val displayTime: String
        get() = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(lastModifiedEpochMs))
    val displaySize: String
        get() = when {
            sizeBytes >= 1024L * 1024 * 1024 -> "%.2f GB".format(sizeBytes / (1024.0 * 1024 * 1024))
            sizeBytes >= 1024L * 1024 -> "%.1f MB".format(sizeBytes / (1024.0 * 1024))
            sizeBytes >= 1024 -> "%.1f KB".format(sizeBytes / 1024.0)
            else -> "$sizeBytes B"
        }
}

class WorldManager(private val savesDir: Path, private val backupsDir: Path) {
    fun list(): List<WorldInfo> {
        if (!savesDir.exists()) return emptyList()
        return runCatching {
            savesDir.toFile().listFiles()?.filter { it.isDirectory && !it.name.endsWith(".restoring") && !it.name.endsWith(".old") }?.map { dir ->
                val path = dir.toPath()
                WorldInfo(
                    name = dir.name,
                    directory = path,
                    sizeBytes = directorySize(path),
                    lastModifiedEpochMs = dir.lastModified(),
                    locked = path.resolve("session.lock").exists(),
                )
            }?.sortedByDescending { it.lastModifiedEpochMs } ?: emptyList()
        }.getOrDefault(emptyList())
    }

    fun backup(worldName: String, timestamp: String): Path? {
        if (!isSafeName(worldName) || !isSafeName(timestamp)) return null
        val world = savesDir.resolve(worldName)
        if (!world.exists()) return null
        // 热备份可能导致存档不一致：存在 session.lock 时拒绝
        if (world.resolve("session.lock").exists()) return null
        val target = backupsDir.resolve("$worldName-$timestamp")
        if (target.exists()) return null
        val staging = backupsDir.resolve("$worldName-$timestamp.partial")
        return try {
            if (staging.exists()) staging.toFile().deleteRecursively()
            copyDirectory(world, staging)
            if (!staging.toFile().renameTo(target.toFile())) {
                staging.toFile().deleteRecursively()
                null
            } else target
        } catch (_: Exception) {
            runCatching { if (staging.exists()) staging.toFile().deleteRecursively() }
            null
        }
    }

    fun restore(backupDir: Path, worldName: String): Boolean {
        if (!isSafeName(worldName)) return false
        if (!backupDir.exists() || !backupDir.toFile().isDirectory) return false
        if (!backupDir.startsWith(backupsDir.normalize())) return false
        val target = savesDir.resolve(worldName)
        if (target.resolve("session.lock").exists()) return false
        // 先复制到临时目录，成功后再替换，失败时保留原存档
        val staging = savesDir.resolve("$worldName.restoring")
        return try {
            if (staging.exists()) staging.toFile().deleteRecursively()
            copyDirectory(backupDir, staging)
            if (target.exists()) {
                val old = savesDir.resolve("$worldName.old")
                if (old.exists()) old.toFile().deleteRecursively()
                if (!target.toFile().renameTo(old.toFile())) throw IllegalStateException("无法替换旧存档")
                if (!staging.toFile().renameTo(target.toFile())) {
                    old.toFile().renameTo(target.toFile())
                    throw IllegalStateException("无法写入新存档")
                }
                old.toFile().deleteRecursively()
            } else {
                if (!staging.toFile().renameTo(target.toFile())) throw IllegalStateException("无法写入存档")
            }
            true
        } catch (_: Exception) {
            runCatching { if (staging.exists()) staging.toFile().deleteRecursively() }
            false
        }
    }

    private fun isSafeName(name: String): Boolean =
        name.isNotBlank() && name != "." && name != ".." && !name.contains('/') && !name.contains('\\')

    fun backups(): List<Path> = if (!backupsDir.exists()) emptyList() else
        backupsDir.toFile().listFiles()?.filter { it.isDirectory }?.map { it.toPath() }?.sortedByDescending { it.name } ?: emptyList()

    fun delete(worldName: String): Boolean = runCatching { savesDir.resolve(worldName).toFile().deleteRecursively() }.getOrDefault(false)

    private fun directorySize(path: Path): Long = runCatching {
        Files.walk(path).use { stream -> stream.filter { Files.isRegularFile(it) }.mapToLong { Files.size(it) }.sum() }
    }.getOrDefault(0L)

    private fun copyDirectory(from: Path, to: Path) {
        Files.walk(from).use { stream ->
            stream.forEach { src ->
                val dest = to.resolve(from.relativize(src).toString())
                if (Files.isDirectory(src)) Files.createDirectories(dest)
                else {
                    Files.createDirectories(dest.parent)
                    Files.copy(src, dest, StandardCopyOption.REPLACE_EXISTING)
                }
            }
        }
    }
}

/** 服务器状态 ping 响应解析（MOTD / 在线人数 / 延迟）。 */
data class ServerPingResult(val online: Boolean, val players: Int = 0, val maxPlayers: Int = 0, val motd: String = "", val latencyMs: Long = -1, val version: String = "")

private fun flattenMOTD(el: kotlinx.serialization.json.JsonElement): String {
    if (el is kotlinx.serialization.json.JsonPrimitive) return el.content
    val obj = el as? kotlinx.serialization.json.JsonObject ?: return ""
    val base = obj["text"]?.jsonPrimitive?.content ?: ""
    val extra = (obj["extra"] as? kotlinx.serialization.json.JsonArray)?.joinToString("") { flattenMOTD(it) } ?: ""
    return base + extra
}

object ServerPingParser {
    fun parse(json: String, latencyMs: Long = -1): ServerPingResult = runCatching {
        val root = kotlinx.serialization.json.Json.parseToJsonElement(json).jsonObject
        val players = root["players"] as? kotlinx.serialization.json.JsonObject
        val desc = root["description"]
        val motd = when (desc) {
            is kotlinx.serialization.json.JsonPrimitive -> desc.content
            is kotlinx.serialization.json.JsonObject -> flattenMOTD(desc)
            else -> ""
        }
        val version = (root["version"] as? kotlinx.serialization.json.JsonObject)?.get("name")?.jsonPrimitive?.content ?: ""
        ServerPingResult(
            online = true,
            players = players?.get("online")?.jsonPrimitive?.content?.toIntOrNull() ?: 0,
            maxPlayers = players?.get("max")?.jsonPrimitive?.content?.toIntOrNull() ?: 0,
            motd = motd,
            latencyMs = latencyMs,
            version = version,
        )
    }.getOrElse { ServerPingResult(online = false, latencyMs = latencyMs) }
}
