package dev.airdevs.air2.core.runtime

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.isDirectory
import kotlin.io.path.name
import kotlin.io.path.readText

/**
 * 一个可用的 Java 运行时。
 *
 * @param major Java 主版本（8 / 17 / 21 / 25 …），未知时为 null
 * @param source 来源：内置、系统、托管下载
 * @param path java 可执行文件或 JAVA_HOME 目录
 */
data class JavaRuntime(
    val major: Int?,
    val home: Path,
    val executable: Path,
    val source: Source,
    val versionLabel: String = major?.let { "Java $it" } ?: "未知版本",
) {
    enum class Source { BUILTIN, SYSTEM, MANAGED }

    val isBuiltin: Boolean get() = source == Source.BUILTIN
}

/**
 * 探测内置 Java 与系统 Java。
 *
 * 启动器分发内置运行时的目录约定（按优先级）：
 *   <appHome>/runtime/<任意子目录>/bin/java[.exe]
 *   <appHome>/jre/<任意子目录>/bin/java[.exe]
 *   <appHome>/java/<任意子目录>/bin/java[.exe]
 *   <appHome>/runtimes/<任意子目录>/bin/java[.exe]
 * 也支持运行时直接放在上述目录本身。
 */
object JavaRuntimeDetector {
    private val builtinRoots = listOf("runtime", "jre", "java", "runtimes")

    fun detectBuiltin(appHome: Path, source: JavaRuntime.Source = JavaRuntime.Source.BUILTIN): List<JavaRuntime> {
        val result = linkedSetOf<JavaRuntime>()
        // 首选当前进程正在使用的 Java 运行时（jpackage 的共享 runtime 在
        // Windows/macOS/Linux 上的布局不同，但 java.home 始终指向它）
        runCatching {
            val currentHome = Path.of(System.getProperty("java.home", ""))
            val exe = javaExecutable(currentHome)
            if (exe != null) {
                val major = detectMajor(currentHome)
                result += JavaRuntime(major, currentHome, exe, JavaRuntime.Source.BUILTIN)
            }
        }
        if (!appHome.exists() || !appHome.isDirectory()) return result.sortedWith(compareByDescending<JavaRuntime> { it.major ?: -1 }.thenBy { it.home.toString() })
        for (rootName in builtinRoots) {
            val root = appHome.resolve(rootName)
            if (!root.exists() || !root.isDirectory()) continue
            findJavaHomes(root, maxDepth = 3).forEach { home ->
                javaExecutable(home)?.let { exe ->
                    result += JavaRuntime(
                        major = detectMajor(home),
                        home = home,
                        executable = exe,
                        source = source,
                    )
                }
            }
        }
        return result.sortedWith(compareByDescending<JavaRuntime> { it.major ?: -1 }.thenBy { it.home.toString() })
    }

    fun detectSystem(env: Map<String, String> = System.getenv()): List<JavaRuntime> {
        val candidates = linkedSetOf<Path>()
        env["JAVA_HOME"]?.takeIf { it.isNotBlank() }?.let { candidates.add(Path.of(it)) }
        // PATH 中的 java 可执行文件所在目录的上一级作为 home 候选
        val pathKey = env.keys.firstOrNull { it.equals("PATH", ignoreCase = true) }
        env[pathKey]?.split(java.io.File.pathSeparator)?.forEach { dir ->
            val p = Path.of(dir)
            // PATH 中的目录直接包含 java/java.exe
            val exe = listOf("java.exe", "javaw.exe", "java").map { p.resolve(it) }.firstOrNull { Files.isRegularFile(it) }
            if (exe != null) candidates.add(exe.parent?.parent ?: p)
        }
        return candidates.mapNotNull { home ->
            val exe = javaExecutable(home) ?: return@mapNotNull null
            JavaRuntime(
                major = detectMajor(home),
                home = home,
                executable = exe,
                source = JavaRuntime.Source.SYSTEM,
            )
        }.distinctBy { it.home }
    }

    /**
     * 按 Minecraft 版本要求的 Java 主版本选择运行时：优先内置，其次系统；
     * 没有精确匹配时回退到内置中版本最高的运行时。
     */
    fun selectForMajor(
        requiredMajor: Int,
        builtin: List<JavaRuntime>,
        system: List<JavaRuntime> = emptyList(),
    ): JavaRuntime? {
        val all = builtin + system
        return all.firstOrNull { it.major == requiredMajor && it.isBuiltin }
            ?: all.firstOrNull { it.major == requiredMajor }
            ?: builtin.maxByOrNull { it.major ?: -1 }
            ?: system.maxByOrNull { it.major ?: -1 }
    }

    /** 解析用户指定的路径（可执行文件、bin 目录或 JAVA_HOME），识别版本与来源。 */
    fun inspect(rawPath: String): JavaRuntime? = runCatching {
        var p = Path.of(rawPath.trim())
        if (!p.exists()) return null
        if (!Files.isDirectory(p)) p = p.parent ?: return null
        // 若指向 bin 目录，回退到 JAVA_HOME
        val home = if (p.fileName?.toString().equals("bin", true) && p.parent != null) p.parent!! else p
        val exe = javaExecutable(home) ?: return null
        JavaRuntime(detectMajor(home), home, exe, JavaRuntime.Source.MANAGED)
    }.getOrNull()

    /** 从 JAVA_HOME 目录读取 release 文件或目录名推断主版本。 */
    fun detectMajor(home: Path): Int? {
        val release = home.resolve("release")
        if (release.exists()) {
            runCatching {
                val text = release.readText()
                val m = Regex("""JAVA_VERSION\s*=\s*"([^"]+)"""").find(text)
                m?.groupValues?.getOrNull(1)?.let { parseMajor(it) }?.let { return it }
            }
        }
        val name = home.name
        Regex("""(?:jdk|jre|java|temurin)?[-_]?(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)
            .find(name)?.groupValues?.getOrNull(1)?.let { raw ->
                parseMajor(raw)?.let { return it }
            }
        return null
    }

    fun parseMajor(version: String): Int? {
        val cleaned = version.trim().removePrefix("1.")
        val first = cleaned.takeWhile { it.isDigit() }
        return first.toIntOrNull()
    }

    private fun findJavaHomes(root: Path, maxDepth: Int): List<Path> {
        val homes = linkedSetOf<Path>()
        fun walk(dir: Path, depth: Int) {
            if (depth > maxDepth) return
            if (javaExecutable(dir) != null) {
                homes.add(dir)
                return
            }
            runCatching {
                Files.list(dir).use { stream ->
                    stream.filter { it.isDirectory() && !it.name.startsWith(".") }
                        .forEach { child -> walk(child, depth + 1) }
                }
            }
        }
        walk(root, 0)
        return homes.toList()
    }

    private fun javaExecutable(home: Path): Path? {
        val bin = home.resolve("bin")
        val exe = bin.resolve("java")
        if (exe.exists() && Files.isRegularFile(exe)) return exe
        val win = bin.resolve("java.exe")
        if (win.exists() && Files.isRegularFile(win)) return win
        return null
    }
}
