package dev.airdevs.air2.core.update

import kotlinx.serialization.Serializable
import java.security.MessageDigest
import java.security.Signature

@Serializable
data class UpdateAsset(
    val name: String,
    val url: String,
    val sha256: String = "",
    val signature: String = "",
    val size: Long = 0,
)

@Serializable
data class UpdateManifest(
    val version: String,
    val channel: String = "stable",
    val notes: String = "",
    val assets: List<UpdateAsset> = emptyList(),
)

object UpdateVerifier {
    fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    fun verifyHash(bytes: ByteArray, expectedSha256: String): Boolean =
        expectedSha256.isNotBlank() && sha256(bytes).equals(expectedSha256, ignoreCase = true)

    /**
     * 校验资产签名（如 ECDSA/SHA256withECDSA，传入公钥字节与原始签名）。
     * 未配置签名（signature 为空）时返回 false，调用方应拒绝自动更新。
     */
    fun verifySignature(bytes: ByteArray, signatureBase64: String, publicKeyBytes: ByteArray, algorithm: String = "SHA256withECDSA"): Boolean = runCatching {
        if (signatureBase64.isBlank()) return false
        val sig = java.util.Base64.getDecoder().decode(signatureBase64)
        val keySpec = java.security.spec.X509EncodedKeySpec(publicKeyBytes)
        val keyFactory = java.security.KeyFactory.getInstance(if (algorithm.contains("ECDSA")) "EC" else "RSA")
        val pub = keyFactory.generatePublic(keySpec)
        val verifier = Signature.getInstance(algorithm)
        verifier.initVerify(pub)
        verifier.update(bytes)
        verifier.verify(sig)
    }.getOrDefault(false)

    /** 判断远端版本是否比当前版本新（MAJOR.MINOR.PATCH 比较）。 */
    fun isNewer(remote: String, current: String): Boolean {
        fun parse(v: String) = v.trim().removePrefix("v").substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
        val a = parse(remote); val b = parse(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        // 同版本号时：正式版 > 预发布版；同为预发布则按 SemVer 分段比较（beta.10 > beta.2）
        val ra = remote.trim().substringAfter("-", "")
        val rb = current.trim().substringAfter("-", "")
        if (ra == rb) return false
        if (ra.isEmpty()) return true
        if (rb.isEmpty()) return false
        val pa = ra.split('.')
        val pb = rb.split('.')
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val x = pa.getOrNull(i); val y = pb.getOrNull(i)
            if (x == null) return false
            if (y == null) return true
            val xi = x.toIntOrNull(); val yi = y.toIntOrNull()
            if (xi != null && yi != null) { if (xi != yi) return xi > yi }
            else { val cmp = x.compareTo(y); if (cmp != 0) return cmp > 0 }
        }
        return false
    }
}
