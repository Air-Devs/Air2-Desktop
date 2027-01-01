package dev.airdevs.air2.core.diagnostics

import java.nio.file.Path

data class DiagnosticReport(val fileName: String, val content: String)

/** 诊断包脱敏导出：收集系统/Java/日志信息，导出前扫描并移除 token、密码、UUID 等敏感字段。 */
/** 统一脱敏器：日志、诊断包共用同一套规则。 */
object Redactor {
    private val sensitive = listOf(
        Regex("""(?i)(access[_-]?token["'\s:=]+)([A-Za-z0-9._\-]{6,})"""),
        Regex("""(?i)(refresh[_-]?token["'\s:=]+)([A-Za-z0-9._\-]{6,})"""),
        Regex("""(?i)(session[_-]?token["'\s:=]+)([A-Za-z0-9._\-]{6,})"""),
        Regex("""(?i)(client[_-]?secret["'\s:=]+)([A-Za-z0-9._\-]{6,})"""),
        Regex("""(?i)(api[_-]?key["'\s:=]+)([A-Za-z0-9._\-]{6,})"""),
        Regex("""(?i)(password["'\s:=]+)(\S+)"""),
        Regex("""(?i)(authorization:\s*bearer\s+)(\S+)"""),
        Regex("""(?i)(--accessToken\s+)(\S+)"""),
        Regex("""(?i)(--refreshToken\s+)(\S+)"""),
        Regex("""(?i)(--session\s+)([A-Za-z0-9._\-]{6,})"""),
        Regex("""(?i)\b(token["'\s:=]+)([A-Za-z0-9._\-]{6,})"""),
    )
    private val uuid = Regex("""[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}""")
    private val secretHint = Regex("""(?i)(access[_-]?token|refresh[_-]?token|session[_-]?token|client[_-]?secret|api[_-]?key|password|authorization:\s*bearer|--accessToken|--refreshToken|--session)""")

    fun redact(text: String): String {
        var out = text
        for (p in sensitive) out = p.replace(out) { m -> m.groupValues[1] + "***" }
        out = uuid.replace(out, "********-****-****-****-************")
        return out
    }

    /** 仅当文本中仍存在可被脱敏的实际敏感值时返回 true；已脱敏为 *** 的文本返回 false。 */
    fun containsSecrets(text: String): Boolean = redact(text) != text
}

object DiagnosticExporter {
    fun redact(text: String): String = Redactor.redact(text)
    fun containsSecrets(text: String): Boolean = Redactor.containsSecrets(text)

    fun build(systemInfo: Map<String, String>, javaList: List<String>, logs: List<String>): DiagnosticReport {
        val body = buildString {
            appendLine("=== Air2 Desktop Diagnostic Report ===")
            systemInfo.forEach { (k, v) -> appendLine("$k: $v") }
            appendLine("=== Java ===")
            javaList.forEach { appendLine("- $it") }
            appendLine("=== Logs ===")
            logs.forEach { appendLine(it) }
        }
        return DiagnosticReport("air2-diagnostic.txt", redact(body))
    }

    fun write(report: DiagnosticReport, dir: Path): Path {
        java.nio.file.Files.createDirectories(dir)
        val target = dir.resolve(report.fileName)
        java.nio.file.Files.writeString(target, report.content)
        return target
    }
}
