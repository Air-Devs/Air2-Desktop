package dev.airdevs.air2.core.security

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermission
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.io.path.exists

/**
 * 本机凭据存储：AES-256-GCM 加密后落盘，密钥保存在同目录的 key 文件（权限尽量收紧为仅当前用户可读写）。
 * 用于代理密码、账号 accessToken / refreshToken 等不能明文保存的敏感字段。
 * 说明：这是跨平台的本地加密方案；后续可替换为 Windows DPAPI / macOS Keychain / libsecret 的系统凭据库实现。
 */
class CredentialStore(private val dir: Path) {
    private val keyFile = dir.resolve("credential.key")
    private val dataFile = dir.resolve("credentials.enc")
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class Vault(val entries: Map<String, String> = emptyMap())

    private fun loadKey(): ByteArray {
        if (keyFile.exists()) return Base64.getDecoder().decode(Files.readString(keyFile).trim())
        Files.createDirectories(dir)
        val key = ByteArray(32).also { SecureRandom().nextBytes(it) }
        Files.writeString(keyFile, Base64.getEncoder().encodeToString(key))
        restrictPermissions(keyFile)
        return key
    }

    private fun restrictPermissions(path: Path) {
        runCatching {
            Files.setPosixFilePermissions(path, setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE))
        }
    }

    private fun loadVault(): Vault {
        if (!dataFile.exists()) return Vault()
        return runCatching {
            val raw = Base64.getDecoder().decode(Files.readString(dataFile).trim())
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(loadKey(), "AES"), GCMParameterSpec(128, raw.copyOfRange(0, 12)))
            val plain = cipher.doFinal(raw.copyOfRange(12, raw.size))
            json.decodeFromString<Vault>(plain.decodeToString())
        }.getOrDefault(Vault())
    }

    private fun saveVault(vault: Vault) {
        Files.createDirectories(dir)
        val key = loadKey()
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(json.encodeToString(vault).toByteArray())
        val tmp = dir.resolve("credentials.enc.tmp")
        Files.writeString(tmp, Base64.getEncoder().encodeToString(iv + encrypted))
        runCatching { Files.move(tmp, dataFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE) }
            .onFailure { Files.move(tmp, dataFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING) }
        restrictPermissions(dataFile)
    }

    fun put(key: String, value: String) {
        val vault = loadVault()
        saveVault(vault.copy(entries = vault.entries + (key to value)))
    }

    fun get(key: String): String? = loadVault().entries[key]

    fun remove(key: String) {
        val vault = loadVault()
        saveVault(vault.copy(entries = vault.entries - key))
    }

    fun clear() {
        runCatching { Files.deleteIfExists(dataFile) }
    }

    companion object {
        /** 不依赖平台实现的指纹，仅用于日志/诊断包校验是否包含敏感凭据。 */
        fun fingerprint(text: String): String =
            MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).take(8).joinToString("") { "%02x".format(it) }
    }
}
