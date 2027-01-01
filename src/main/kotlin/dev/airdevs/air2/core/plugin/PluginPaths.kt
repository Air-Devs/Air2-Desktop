package dev.airdevs.air2.core.plugin

/** 包内相对路径校验（防穿越、防 Windows 保留名、防超长路径）。 */
object PluginPaths {
    private val ALLOWED_CHARS = Regex("^[A-Za-z0-9._/-]+$")
    private val RESERVED_NAMES: Set<String> = buildSet {
        addAll(listOf("con", "prn", "aux", "nul", "conin$", "conout$", "clock$"))
        for (i in 1..9) {
            add("com$i")
            add("lpt$i")
        }
    }

    const val MAX_LENGTH_BYTES = 255
    const val MAX_DEPTH = 8

    fun invalidReason(path: String): String? {
        if (path.isEmpty()) return "路径为空"
        if (path.toByteArray(Charsets.UTF_8).size > MAX_LENGTH_BYTES) return "路径超过 255 字节"
        if (path.startsWith("/")) return "不允许绝对路径"
        if (path.contains('\\')) return "不允许反斜杠"
        if (path.contains(':')) return "不允许盘符或冒号"
        if (!ALLOWED_CHARS.matches(path)) return "路径包含非法字符或控制字符"
        if (path.endsWith("/")) return "文件路径不能以 / 结尾"
        val segments = path.split('/')
        if (segments.size > MAX_DEPTH) return "路径深度超过 8 层"
        for (segment in segments) {
            if (segment.isEmpty()) return "路径包含空段"
            if (segment == "." || segment == "..") return "不允许相对路径段"
            if (segment.endsWith(".")) return "路径段不能以 . 结尾"
            val base = segment.substringBefore('.').lowercase()
            if (base in RESERVED_NAMES) return "不允许使用系统保留名：$segment"
        }
        return null
    }

    fun isSafe(path: String): Boolean = invalidReason(path) == null

    /** manifest.files / entry / page.source 的路径必须同时满足 schema 的 ASCII 路径模式。 */
    fun invalidManifestPathReason(path: String): String? {
        invalidReason(path)?.let { return it }
        if (path.startsWith(".")) return "路径不能以 . 开头"
        if (path.contains("..")) return "路径不能包含 .."
        if (path.length > MAX_LENGTH_BYTES) return "路径超过 255 字节"
        return null
    }

    fun isSafeManifestPath(path: String): Boolean = invalidManifestPathReason(path) == null

    /** 插件 id 会作为插件根目录下的目录名：首段命中 Windows 保留设备名（如 con.plugin）会被拒绝。 */
    fun isReservedName(value: String): Boolean = value.substringBefore('.').lowercase() in RESERVED_NAMES
}
