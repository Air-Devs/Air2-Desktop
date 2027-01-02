package dev.airdevs.air2.core.paths

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists

/**
 * 启动器默认目录解析：
 * - 安装式应用：数据目录 `<安装目录>/Data`，默认游戏目录 `<安装目录>/.minecraft`
 * - 若安装目录不可写（如 macOS .app 包内、Linux root 所有的 /opt），回退到平台用户目录
 * - 官方启动器 Minecraft 目录按平台探测，存在才作为预设显示
 */
object AppPaths {
    fun isWindows(): Boolean = System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)
    fun isMac(): Boolean = System.getProperty("os.name").orEmpty().startsWith("Mac", ignoreCase = true)

    /** 启动器安装目录：优先 jpackage 的 app 路径 / 可执行文件目录，其次当前工作目录。 */
    fun installDir(
        appPath: String? = System.getProperty("jpackage.app-path"),
        codeSource: String? = runCatching {
            AppPaths::class.java.protectionDomain?.codeSource?.location?.toURI()?.let { Path.of(it).toString() }
        }.getOrNull(),
        userDir: String = System.getProperty("user.dir") ?: ".",
    ): Path {
        val raw = appPath?.takeIf { it.isNotBlank() } ?: codeSource?.takeIf { it.isNotBlank() } ?: userDir
        var p = Path.of(raw).toAbsolutePath().normalize()
        if (Files.isRegularFile(p)) p = p.parent ?: p
        // jpackage 布局：<安装目录>/app/<jar> → 取上一级安装目录
        if (p.fileName?.toString() == "app" && p.parent != null) p = p.parent!!
        // macOS .app: Contents/app/Air2 -> 取 .app 所在目录的父目录（安装位置）
        val text = p.toString()
        val appIdx = text.indexOf(".app")
        if (isMac() && appIdx > 0) {
            val bundle = Path.of(text.substring(0, appIdx + 4))
            p = bundle.parent ?: p
        }
        return p
    }

    fun isWritable(dir: Path): Boolean = runCatching {
        Files.createDirectories(dir)
        Files.isWritable(dir)
    }.getOrDefault(false)

    /** 平台用户数据目录（回退用）。 */
    fun platformDataDir(env: Map<String, String> = System.getenv(), home: Path = Path.of(System.getProperty("user.home", "."))): Path {
        return when {
            isWindows() -> {
                val appData = env["APPDATA"] ?: env["LOCALAPPDATA"]
                if (!appData.isNullOrBlank()) Path.of(appData, "Air2") else home.resolve("AppData/Roaming/Air2")
            }
            isMac() -> home.resolve("Library/Application Support/Air2")
            else -> {
                val xdg = env["XDG_DATA_HOME"]
                if (!xdg.isNullOrBlank()) Path.of(xdg, "air2") else home.resolve(".local/share/air2")
            }
        }
    }

    /** 数据目录：优先 `<安装目录>/Data`，不可写则回退平台用户目录。 */
    fun dataDir(installDir: Path = installDir(), env: Map<String, String> = System.getenv()): Path {
        val installData = installDir.resolve("Data")
        return if (isWritable(installData)) installData else platformDataDir(env)
    }

    /** 默认游戏目录：优先 `<安装目录>/.minecraft`，不可写则回退平台用户目录下的 .minecraft。 */
    fun defaultMinecraftDir(installDir: Path = installDir(), env: Map<String, String> = System.getenv()): Path {
        val installMc = installDir.resolve(".minecraft")
        return if (isWritable(installMc)) installMc else platformDataDir(env).resolve(".minecraft")
    }

    /** 官方启动器默认 Minecraft 目录（仅路径约定，不保证存在）。 */
    fun officialMinecraftDir(env: Map<String, String> = System.getenv(), home: Path = Path.of(System.getProperty("user.home", "."))): Path {
        return when {
            isWindows() -> {
                val appData = env["APPDATA"]
                if (!appData.isNullOrBlank()) Path.of(appData, ".minecraft") else home.resolve("AppData/Roaming/.minecraft")
            }
            isMac() -> home.resolve("Library/Application Support/minecraft")
            else -> home.resolve(".minecraft")
        }
    }

    /** 检测官方启动器目录是否存在。 */
    fun detectOfficialMinecraftDir(env: Map<String, String> = System.getenv(), home: Path = Path.of(System.getProperty("user.home", "."))): Path? {
        val dir = officialMinecraftDir(env, home)
        return dir.takeIf { it.exists() && Files.isDirectory(it) }
    }
}
