package dev.airdevs.air2.core.launch

import dev.airdevs.air2.core.runtime.JavaRuntime
import dev.airdevs.air2.core.runtime.JavaRuntimeDetector
import dev.airdevs.air2.core.version.Rule
import dev.airdevs.air2.core.version.VersionJson
import dev.airdevs.air2.core.version.VersionClasspath
import dev.airdevs.air2.core.version.VersionJsonParser
import dev.airdevs.air2.core.version.VersionMerger
import dev.airdevs.air2.core.version.mavenPath
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipFile
import kotlin.io.path.exists

data class LaunchAccount(
    val username: String,
    val uuid: String = offlineUuid(username),
    val accessToken: String = "0",
    val userType: String = "legacy",
    val clientId: String = "0",
    val xuid: String = "0",
) {
    companion object {
        /** 离线模式 UUID：与 Minecraft 一致的 MD5("OfflinePlayer:<name>") version 3。 */
        fun offlineUuid(name: String): String {
            val md = MessageDigest.getInstance("MD5").digest("OfflinePlayer:$name".toByteArray())
            md[6] = ((md[6].toInt() and 0x0f) or 0x30).toByte()
            md[8] = ((md[8].toInt() and 0x3f) or 0x80).toByte()
            return UUID.nameUUIDFromBytes(("OfflinePlayer:$name").toByteArray()).toString()
        }
    }
}

data class LaunchRequest(
    val gameRoot: Path,
    val gameDir: Path? = null,
    val versionId: String,
    val account: LaunchAccount = LaunchAccount("Steve"),
    val memoryMb: Int = 4096,
    val presetId: String = "default",
    val extraJvmArgs: List<String> = emptyList(),
    val javaOverride: Path? = null,
    val versionType: String = "Air2",
)

data class PreparedLaunch(
    val javaExecutable: Path,
    val command: List<String>,
    val mainClass: String,
    val nativesDir: Path,
    val classpath: String,
)

/** 启动核心：版本合并、Java 选择、natives 解压、参数拼装与进程启动。 */
class GameLauncher(
    private val launcherName: String = "Air2",
    private val launcherVersion: String = "0.1.0",
) {
    private val osName = System.getProperty("os.name").orEmpty()
    private val osArch = System.getProperty("os.arch").orEmpty()

    private fun platformOs(): String = when {
        osName.startsWith("Windows", true) -> "windows"
        osName.startsWith("Mac", true) || osName.startsWith("Darwin", true) -> "osx"
        else -> "linux"
    }

    private fun platformArch(): String = when {
        osArch.contains("aarch64", true) || osArch.contains("arm64", true) -> "arm64"
        else -> "x86_64"
    }

    private fun classifierOs(): String = if (platformOs() == "osx") "macos" else platformOs()

    /** 读取并递归合并 inheritsFrom。 */
    fun resolveVersion(gameRoot: Path, versionId: String): VersionJson {
        val file = gameRoot.resolve("versions").resolve(versionId).resolve("$versionId.json")
        if (!file.exists()) error("版本不存在：$versionId（缺少 $file）")
        val child = VersionJsonParser.parse(Files.readString(file))
        val parentId = child.inheritsFrom ?: return child
        val parent = resolveVersion(gameRoot, parentId)
        return VersionMerger.merge(child, parent)
    }

    /** 找到真正拥有 client 下载信息的版本（inheritsFrom 时在父版本目录）。 */
    private fun findClientJar(gameRoot: Path, versionId: String): Path {
        val jsonFile = gameRoot.resolve("versions").resolve(versionId).resolve("$versionId.json")
        if (!jsonFile.exists()) return gameRoot.resolve("versions").resolve(versionId).resolve("$versionId.jar")
        val parsed = VersionJsonParser.parse(Files.readString(jsonFile))
        if (parsed.downloads.client != null || parsed.inheritsFrom == null) {
            return gameRoot.resolve("versions").resolve(versionId).resolve("$versionId.jar")
        }
        return findClientJar(gameRoot, parsed.inheritsFrom)
    }

    fun prepare(request: LaunchRequest): PreparedLaunch {
        val version = resolveVersion(request.gameRoot, request.versionId)
        val versionDir = request.gameRoot.resolve("versions").resolve(request.versionId)
        val gameDir = request.gameDir ?: request.gameRoot
        val clientJar = findClientJar(request.gameRoot, request.versionId)
        val librariesDir = request.gameRoot.resolve("libraries")
        val assetsDir = request.gameRoot.resolve("assets")
        val nativesDir = versionDir.resolve("natives")
        Files.createDirectories(nativesDir)

        // 1) Java 选择：手动指定 > 内置/系统匹配
        val java = selectJava(request, version)
        val effectivePreset = if ((java.major ?: 99) <= 8 && request.presetId == "zgc") "default" else request.presetId

        // 2) 解压 natives
        extractNatives(version, librariesDir, nativesDir)

        // 3) classpath
        val cp = buildList {
            for (lib in version.libraries) {
                if (!VersionClasspath.isAllowed(lib.rules, platformOs(), platformArch(), emptyMap())) continue
                val artifact = lib.artifact
                val rel = artifact?.path ?: lib.mavenPath()
                val file = librariesDir.resolve(rel)
                if (file.exists()) add(file.toString())
                else if (artifact != null) add(file.toString())
            }
            add(clientJar.toString())
        }
        val separator = if (platformOs() == "windows") ";" else ":"
        val classpath = cp.joinToString(separator)

        // 4) 占位符
        val params = mapOf(
            "auth_player_name" to request.account.username,
            "version_name" to version.id,
            "game_directory" to gameDir.toString(),
            "assets_root" to assetsDir.toString(),
            "game_assets" to assetsDir.toString(),
            "assets_index_name" to (version.assetIndex?.id ?: version.assets ?: "legacy"),
            "auth_uuid" to request.account.uuid.replace("-", ""),
            "auth_access_token" to request.account.accessToken,
            "clientid" to request.account.clientId,
            "auth_xuid" to request.account.xuid,
            "user_type" to request.account.userType,
            "version_type" to request.versionType,
            "natives_directory" to nativesDir.toString(),
            "launcher_name" to launcherName,
            "launcher_version" to launcherVersion,
            "classpath" to classpath,
            "classpath_separator" to separator,
            "library_directory" to librariesDir.toString(),
            "primary_jar" to clientJar.toString(),
        )
        fun substitute(s: String): String = Regex("""\$\{([a-zA-Z0-9_]+)}""").replace(s) { m -> params[m.groupValues[1]] ?: m.value }

        // 5) JVM 参数
        val jvmArgs = mutableListOf<String>()
        val rawJvm = version.arguments.jvm
        if (rawJvm.isNotEmpty()) {
            jvmArgs += extractArgs(rawJvm, version).map(::substitute)
        } else {
            jvmArgs += listOf("-Djava.library.path=${nativesDir}", "-Dminecraft.launcher.brand=$launcherName", "-Dminecraft.launcher.version=$launcherVersion")
            jvmArgs += listOf("-cp", classpath)
        }
        // 版本 JSON 的 arguments.jvm 可能缺少 -cp（老版本），补齐
        if (jvmArgs.none { it == "-cp" || it == "-classpath" }) {
            jvmArgs += listOf("-cp", classpath)
        }
        if (jvmArgs.none { it.startsWith("-Djava.library.path=") }) {
            jvmArgs += "-Djava.library.path=${nativesDir}"
        }
        // 内存与预设
        jvmArgs += dev.airdevs.air2.core.java.JvmPresets.buildArgs(effectivePreset, request.memoryMb, request.extraJvmArgs)

        // 6) 游戏参数
        val gameArgs = mutableListOf<String>()
        val rawGame = version.arguments.game
        if (rawGame.isNotEmpty()) {
            gameArgs += extractArgs(rawGame, version).map(::substitute)
        } else if (!version.arguments.minecraftArguments.isNullOrBlank()) {
            val tokens = version.arguments.minecraftArguments!!.split(Regex("\\s+")).filter { it.isNotBlank() }.map(::substitute)
            gameArgs += tokens
            // 老版本 minecraftArguments 已含账号参数；若不包含则补充
            if (tokens.none { it == "--username" }) {
                gameArgs += listOf("--username", request.account.username, "--version", version.id,
                    "--gameDir", request.gameRoot.toString(), "--assetsDir", assetsDir.toString(),
                    "--assetIndex", version.assetIndex?.id ?: "legacy", "--uuid", request.account.uuid.replace("-", ""),
                    "--accessToken", request.account.accessToken, "--userType", request.account.userType, "--versionType", request.versionType)
            }
        } else {
            gameArgs += listOf("--username", request.account.username, "--version", version.id,
                "--gameDir", request.gameRoot.toString(), "--assetsDir", assetsDir.toString(),
                "--assetIndex", version.assetIndex?.id ?: "legacy", "--uuid", request.account.uuid.replace("-", ""),
                "--accessToken", request.account.accessToken, "--userType", request.account.userType, "--versionType", request.versionType)
        }

        val mainClass = version.mainClass ?: error("版本 JSON 缺少 mainClass")
        val command = buildList {
            add(java.executable.toString())
            addAll(jvmArgs)
            add(mainClass)
            addAll(gameArgs)
        }
        return PreparedLaunch(java.executable, command, mainClass, nativesDir, classpath)
    }

    /** 启动进程并返回；stdout/stderr 合并输出供日志观察器消费。 */
    fun launch(
        request: LaunchRequest,
        onProcess: (Process, PreparedLaunch) -> Unit = { _, _ -> },
    ): Process {
        val prepared = prepare(request)
        val pb = ProcessBuilder(prepared.command)
        pb.directory((request.gameDir ?: request.gameRoot).toFile())
        pb.redirectErrorStream(true)
        val process = pb.start()
        onProcess(process, prepared)
        return process
    }

    private fun selectJava(request: LaunchRequest, version: VersionJson): JavaRuntime {
        val required = version.javaVersion?.majorVersion
        if (request.javaOverride != null && Files.isExecutable(request.javaOverride)) {
            return JavaRuntime(required, request.javaOverride.parent?.parent ?: request.javaOverride.parent, request.javaOverride, JavaRuntime.Source.MANAGED)
        }
        val appHome = dev.airdevs.air2.core.paths.AppPaths.installDir()
        val builtin = (JavaRuntimeDetector.detectBuiltin(appHome) + JavaRuntimeDetector.detectBuiltin(dev.airdevs.air2.core.paths.AppPaths.dataDir(), dev.airdevs.air2.core.runtime.JavaRuntime.Source.MANAGED))
            .distinctBy { it.home }
        val system = JavaRuntimeDetector.detectSystem()
        val selected = if (required != null) {
            // Minecraft 版本对 Java 主版本有严格要求（如 26.x 需要 Java 25），不能用低版本顶替
            (builtin + system).firstOrNull { it.major == required }
                ?: error("未找到 Java $required 运行时，请在设置 → 运行时中安装/指定对应版本的 Java")
        } else {
            (builtin + system).maxByOrNull { it.major ?: -1 } ?: error("未找到可用的 Java 运行时")
        }
        // Windows 优先使用 javaw.exe，避免出现控制台黑框
        val exe = if (platformOs() == "windows") {
            val javaw = selected.executable.resolveSibling("javaw.exe")
            if (javaw.exists()) javaw else selected.executable
        } else selected.executable
        return selected.copy(executable = exe)
    }

    private fun extractArgs(elements: List<JsonElement>, version: VersionJson): List<String> {
        val result = mutableListOf<String>()
        for (el in elements) {
            when (el) {
                is JsonPrimitive -> if (el.isString) result += el.content
                is JsonObject -> {
                    val rules = parseRules(el["rules"])
                    val allowed = if (rules.isEmpty()) true else {
                        // 与 VersionClasspath 一致的 allow/disallow 规则
                        var allow = false
                        for (rule in rules) if (rule.matches(platformOs(), platformArch(), mapOf("has_custom_resolution" to false, "is_demo_user" to false))) allow = rule.action == "allow"
                        allow
                    }
                    if (!allowed) continue
                    val value = el["value"]
                    when (value) {
                        is JsonPrimitive -> result += value.content
                        is JsonArray -> value.forEach { v -> if (v is JsonPrimitive) result += v.content }
                        else -> {}
                    }
                }
                else -> {}
            }
        }
        return result
    }

    private fun parseRules(arr: JsonElement?): List<Rule> {
        val array = arr as? JsonArray ?: return emptyList()
        return array.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val action = (o["action"] as? JsonPrimitive)?.content ?: return@mapNotNull null
            val os = o["os"] as? JsonObject
            val osNameRule = (os?.get("name") as? JsonPrimitive)?.content
            val osArchRule = (os?.get("arch") as? JsonPrimitive)?.content
            val osVersionRule = (os?.get("version") as? JsonPrimitive)?.content
            val features = (o["features"] as? JsonObject)?.mapNotNull { (k, v) -> (v as? JsonPrimitive)?.content?.toBooleanStrictOrNull()?.let { k to it } }?.toMap() ?: emptyMap()
            Rule(action = action, osName = osNameRule, osArch = osArchRule, osVersion = osVersionRule, features = features)
        }
    }

    private fun extractNatives(version: VersionJson, librariesDir: Path, nativesDir: Path) {
        val os = platformOs()
        val clsOs = classifierOs()
        val archSuffix = if (platformArch() == "arm64") "-arm64" else ""
        for (lib in version.libraries) {
            if (!VersionClasspath.isAllowed(lib.rules, os, platformArch(), emptyMap())) continue
            val candidates = buildList {
                if (archSuffix.isNotEmpty()) add("natives-$clsOs$archSuffix")
                add("natives-$clsOs")
                lib.natives[os]?.let { add(it.replace("\${arch}", "64")) }
            }
            val classifierKey = candidates.firstOrNull { lib.classifiers.containsKey(it) }
            val jarFile: Path? = when {
                classifierKey != null -> lib.classifiers[classifierKey]?.path?.let { librariesDir.resolve(it) }
                lib.natives.containsKey(os) -> lib.natives[os]?.let { name ->
                    librariesDir.resolve("${lib.name.substringBeforeLast(':').replace('.', '/').replace(':', '/')}/${lib.name.substringAfterLast(':')}/${lib.name.substringAfterLast(':')}-${name.replace("\${arch}", if (platformArch() == "arm64") "arm64" else "64")}.jar")
                }
                else -> null
            }
            if (jarFile != null && jarFile.exists()) {
                val excluded = lib.extractExclude
                ZipFile(jarFile.toFile()).use { zip ->
                    for (entry in zip.entries()) {
                        if (entry.isDirectory) continue
                        val name = entry.name
                        if (name.startsWith("META-INF/")) continue
                        if (excluded.any { name.startsWith(it) }) continue
                        val target = nativesDir.resolve(name).normalize()
                        if (!target.startsWith(nativesDir.normalize())) continue
                        Files.createDirectories(target.parent)
                        zip.getInputStream(entry).use { input -> Files.copy(input, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING) }
                    }
                }
            }
        }
    }
}

/** 简单的日志泵：把进程输出逐行送入监听，并写入 versions/<id>/logs/ 或 gameRoot/logs/latest.log。 */
class ProcessLogPump(private val gameRoot: Path, private val versionId: String) {
    fun start(process: Process, listener: (String) -> Unit = {}): Thread {
        val logFile = gameRoot.resolve("logs").resolve("latest.log")
        runCatching { Files.createDirectories(logFile.parent) }
        val thread = Thread {
            runCatching {
                process.inputStream.bufferedReader().use { reader ->
                    Files.newBufferedWriter(logFile, java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.TRUNCATE_EXISTING).use { writer ->
                        var line: String?
                        while (true) {
                            line = reader.readLine() ?: break
                            writer.write(line); writer.newLine(); writer.flush()
                            listener(line)
                        }
                    }
                }
            }
        }
        thread.isDaemon = true
        thread.start()
        return thread
    }
}
