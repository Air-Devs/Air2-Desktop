package dev.airdevs.air2.core.java

import kotlinx.serialization.Serializable

@Serializable
data class JvmPreset(
    val id: String,
    val name: String,
    val args: List<String>,
    val description: String = "",
)

/** JVM 参数预设：内存、GC、漏洞缓解参数，实例可覆盖。 */
object JvmPresets {
    val Default = JvmPreset("default", "默认（G1GC）", listOf("-XX:+UseG1GC", "-XX:+UnlockExperimentalVMOptions", "-XX:G1NewSizePercent=20"))
    val LowMemory = JvmPreset("low_memory", "低内存（SerialGC）", listOf("-XX:+UseSerialGC", "-XX:MaxMetaspaceSize=256M"))
    val Zgc = JvmPreset("zgc", "低延迟（ZGC）", listOf("-XX:+UseZGC", "-XX:+ZGenerational"))
    val Log4jMitigation = JvmPreset(
        "log4j_mitigation",
        "Log4j 漏洞缓解",
        listOf("-Dlog4j2.formatMsgNoLookups=true", "-Dlog4j.configurationFile=log4j2.xml"),
        "适用于旧版本 Log4j 漏洞（CVE-2021-44228）缓解",
    )

    val all: List<JvmPreset> = listOf(Default, LowMemory, Zgc, Log4jMitigation)

    fun byId(id: String): JvmPreset = all.firstOrNull { it.id == id } ?: Default

    /** 合并预设、实例覆盖参数与内存设置，生成最终 JVM 参数。 */
    fun buildArgs(presetId: String, memoryMb: Int, overrides: List<String> = emptyList(), extra: List<String> = emptyList()): List<String> {
        val preset = byId(presetId)
        val args = mutableListOf<String>()
        if (memoryMb > 0) {
            args += "-Xms${minOf(512, memoryMb)}M"
            args += "-Xmx${memoryMb}M"
        }
        args += preset.args
        args += overrides
        args += extra
        return args.distinct()
    }
}

@Serializable
data class JavaDistribution(
    val major: Int,
    val vendor: String, // adoptium / microsoft
    val os: String,     // windows / macos / linux
    val arch: String,   // x64 / arm64
    val url: String,
    val sha256: String = "",
)

/** 按平台与主版本生成托管 Java 下载描述（URL 由 Adoptium API 规则拼装，可替换）。 */
object JavaProvisioning {
    fun adoptiumUrl(major: Int, os: String, arch: String): String {
        val osName = when (os.lowercase()) {
            "windows" -> "windows"
            "macos", "darwin" -> "mac"
            else -> "linux"
        }
        val archName = if (arch.lowercase().contains("arm")) "aarch64" else "x64"
        val feature = if (major == 8) "jdk8u" else "jdk-$major"
        return "https://api.adoptium.net/v3/binary/latest/$major/ga/$osName/$archName/jdk/hotspot/normal/eclipse?project=$feature"
    }

    fun distribution(major: Int, vendor: String, os: String, arch: String): JavaDistribution {
        val url = when (vendor.lowercase()) {
            "microsoft" -> "https://aka.ms/download-jdk/microsoft-jdk-${major}-${os}-${arch}.zip"
            else -> adoptiumUrl(major, os, arch)
        }
        return JavaDistribution(major, vendor, os, arch, url)
    }
}
