package dev.airdevs.air2.core.plugin

/** 语义化版本：major.minor.patch 与可选预发布标识。 */
data class PluginSemver(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val prerelease: String? = null,
) : Comparable<PluginSemver> {
    override fun compareTo(other: PluginSemver): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        if (patch != other.patch) return patch.compareTo(other.patch)
        val a = prerelease
        val b = other.prerelease
        if (a == null && b == null) return 0
        if (a == null) return 1
        if (b == null) return -1
        return comparePrerelease(a, b)
    }

    override fun toString(): String =
        "$major.$minor.$patch" + if (prerelease != null) "-$prerelease" else ""

    private fun comparePrerelease(a: String, b: String): Int {
        val left = a.split('.')
        val right = b.split('.')
        val size = maxOf(left.size, right.size)
        for (i in 0 until size) {
            val x = left.getOrNull(i) ?: return -1
            val y = right.getOrNull(i) ?: return 1
            val xn = x.toLongOrNull()
            val yn = y.toLongOrNull()
            val cmp = when {
                xn != null && yn != null -> xn.compareTo(yn)
                xn != null -> -1
                yn != null -> 1
                else -> x.compareTo(y)
            }
            if (cmp != 0) return cmp
        }
        return 0
    }
}

object PluginSemverParser {
    private val VERSION_RE = Regex("^(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)(-[0-9A-Za-z.-]+)?$")
    private val CONSTRAINT_RE = Regex("^(\\^|~|>=|=)?(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)$")

    fun parse(raw: String): PluginSemver? {
        val m = VERSION_RE.matchEntire(raw) ?: return null
        val major = m.groupValues[1].toIntOrNull() ?: return null
        val minor = m.groupValues[2].toIntOrNull() ?: return null
        val patch = m.groupValues[3].toIntOrNull() ?: return null
        val pre = m.groupValues[4].takeIf { it.isNotEmpty() }?.removePrefix("-")
        return PluginSemver(major, minor, patch, pre)
    }

    fun isValidConstraint(raw: String): Boolean = CONSTRAINT_RE.matches(raw)

    /** 支持 >=x.y.z / ^x.y.z / ~x.y.z / x.y.z（精确）。不支持复合范围。 */
    fun satisfies(versionRaw: String, constraintRaw: String): Boolean {
        val v = parse(versionRaw) ?: return false
        val m = CONSTRAINT_RE.matchEntire(constraintRaw) ?: return false
        val op = m.groupValues[1]
        val base = PluginSemver(
            m.groupValues[2].toIntOrNull() ?: return false,
            m.groupValues[3].toIntOrNull() ?: return false,
            m.groupValues[4].toIntOrNull() ?: return false,
        )
        return when (op) {
            "", "=" -> v.compareTo(base) == 0
            ">=" -> v >= base
            "^" -> when {
                base.major > 0 -> v.major == base.major && v >= base
                base.minor > 0 -> v.major == 0 && v.minor == base.minor && v >= base
                else -> v.compareTo(base) == 0
            }
            "~" -> v.major == base.major && v.minor == base.minor && v >= base
            else -> false
        }
    }
}
