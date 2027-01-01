package dev.airdevs.air2.core.crash

data class CrashFinding(val id: String, val title: String, val suggestion: String, val severity: String = "error")

/** 崩溃规则分析：识别常见崩溃原因并给出中文建议。 */
object CrashAnalyzer {
    fun analyze(log: String): List<CrashFinding> {
        val lower = log.lowercase()
        val findings = mutableListOf<CrashFinding>()

        if (lower.contains("unsupportedclassversionerror") || lower.contains("class file has wrong version")) {
            findings += CrashFinding("java_version", "Java 版本不匹配", "当前 Java 版本低于游戏要求，请在设置 → 运行时中切换/安装匹配的 Java（1.16 及以前用 8，1.17–1.20.4 用 17，1.20.5+ 用 21，2026 新版本用 25）。")
        }
        if (lower.contains("outofmemoryerror") || lower.contains("java heap space")) {
            findings += CrashFinding("out_of_memory", "内存不足", "请在实例设置中调大内存分配，或减少同时加载的 Mod/资源包。")
        }
        if (lower.contains("mixin apply failed") || lower.contains("mixintransformererror")) {
            findings += CrashFinding("mixin", "Mixin 注入失败", "常见于 Mod 与游戏版本/加载器不匹配，请检查崩溃日志中的 Mod 名称并更新或移除对应 Mod。")
        }
        if (lower.contains("duplicate mods") || lower.contains("found duplicate mod")) {
            findings += CrashFinding("duplicate_mod", "Mod 重复", "mods 目录中存在同一 Mod 的多个版本，请删除旧版本。")
        }
        if (lower.contains("could not find or load main class") || lower.contains("classnotfoundexception: net.minecraft")) {
            findings += CrashFinding("missing_jar", "游戏核心文件缺失或加载器安装不完整", "请重新安装对应版本或加载器，或在实例详情中检查组件完整性。")
        }
        if (lower.contains("exception in thread \"render thread\"") || lower.contains("glfw error") || lower.contains("opengl") && lower.contains("error")) {
            findings += CrashFinding("graphics", "图形/渲染错误", "尝试更新显卡驱动，或在实例设置中切换 OpenGL / Vulkan 渲染后端，移除光影后重试。")
        }
        if (lower.contains("session.lock") || lower.contains("world is already locked")) {
            findings += CrashFinding("world_locked", "世界被占用", "该世界可能正被另一个游戏进程使用；确认没有其他实例运行后再清理 session.lock。")
        }
        if (lower.contains("mod resolution failed") || lower.contains("requires mod") || lower.contains("missing dependency")) {
            findings += CrashFinding("missing_dependency", "Mod 缺少依赖", "请根据日志补齐缺失的前置 Mod，或安装依赖提示中列出的 Mod。")
        }
        return findings
    }

    /** 从日志中提取可疑 Mod 文件名（.jar 名称）。 */
    fun suspiciousMods(log: String): List<String> {
        val relevantLines = log.lineSequence().filter { line ->
            val l = line.lowercase()
            l.contains("mixin") || l.contains("mod") || l.contains("failed") || l.contains("error") ||
                l.contains("exception") || l.contains("crash") || l.contains("missing") || l.contains("duplicate")
        }
        val names = Regex("""([A-Za-z0-9_.\-]+\.jar)""").findAll(relevantLines.joinToString("\n"))
            .map { it.groupValues[1] }
            .filterNot { it.equals("client.jar", true) || it.equals("server.jar", true) }
            .toSet()
        return names.toList()
    }
}
