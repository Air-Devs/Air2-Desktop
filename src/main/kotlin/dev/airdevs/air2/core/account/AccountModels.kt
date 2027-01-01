package dev.airdevs.air2.core.account

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import dev.airdevs.air2.core.security.CredentialStore
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlinx.serialization.Transient

/** 账户错误类型：UI 依据类型给出对应中文提示与操作。 */
sealed class AccountError(val code: String, val userMessage: String) {
    object CredentialExpired : AccountError("credential_expired", "登录令牌已过期，请重新登录")
    object NoCharacter : AccountError("no_character", "该账号没有可用角色")
    object CharacterDeleted : AccountError("character_deleted", "角色已被删除，请重新选择角色")
    object NotLoggedIn : AccountError("not_logged_in", "尚未登录，请先添加账号")
    object ServerDisconnected : AccountError("server_disconnected", "无法连接认证服务器，请检查网络或代理")
    object InvalidCredentials : AccountError("invalid_credentials", "用户名或密码错误")
    object SslError : AccountError("ssl_error", "SSL 证书校验失败，请检查系统时间、代理或服务器证书")
    object MalformedResponse : AccountError("malformed_response", "认证服务器响应异常")
    object Unknown : AccountError("unknown", "未知错误")
}

@Serializable
data class CharacterProfile(
    val id: String,
    val name: String,
    val skinUrl: String? = null,
    val capeUrl: String? = null,
    val skinModel: String = "classic",
)

@Serializable
data class AccountProfile(
    val id: String,
    val type: String, // microsoft / offline / authlib
    val username: String,
    @Transient val accessToken: String = "",
    @Transient val refreshToken: String = "",
    val expiresAtEpochMs: Long = 0L,
    val characters: List<CharacterProfile> = emptyList(),
    val selectedCharacterId: String? = null,
    val errorCode: String? = null,
) {
    val selectedCharacter: CharacterProfile?
        get() = characters.firstOrNull { it.id == selectedCharacterId } ?: characters.firstOrNull()

    fun selectCharacter(characterId: String): AccountProfile? =
        if (characters.any { it.id == characterId }) copy(selectedCharacterId = characterId, errorCode = null) else null

    fun withError(error: AccountError): AccountProfile = copy(errorCode = error.code)

    fun error(): AccountError? = errorCode?.let { code -> ALL_ERRORS.firstOrNull { it.code == code } }

    companion object {
        val ALL_ERRORS: List<AccountError> = listOf(
            AccountError.CredentialExpired, AccountError.NoCharacter, AccountError.CharacterDeleted,
            AccountError.NotLoggedIn, AccountError.ServerDisconnected, AccountError.InvalidCredentials,
            AccountError.SslError, AccountError.MalformedResponse, AccountError.Unknown,
        )

        fun errorFor(code: String): AccountError = ALL_ERRORS.firstOrNull { it.code == code } ?: AccountError.Unknown
    }
}

/** 账户列表与多角色选择（纯逻辑）。 */
class AccountManager(initial: List<AccountProfile> = emptyList()) {
    private val accounts = initial.associateBy { it.id }.toMutableMap()
    private var currentId: String? = initial.firstOrNull()?.id

    fun all(): List<AccountProfile> = accounts.values.toList()
    fun current(): AccountProfile? = currentId?.let { accounts[it] }
    fun switchTo(id: String): Boolean {
        if (!accounts.containsKey(id)) return false
        currentId = id
        return true
    }

    fun upsert(account: AccountProfile) {
        accounts[account.id] = account
        if (currentId == null) currentId = account.id
    }

    fun remove(id: String): Boolean {
        val removed = accounts.remove(id) != null
        if (currentId == id) currentId = accounts.keys.firstOrNull()
        return removed
    }

    fun selectCharacter(accountId: String, characterId: String): Boolean {
        val acc = accounts[accountId] ?: return false
        val updated = acc.selectCharacter(characterId) ?: return false
        accounts[accountId] = updated
        return true
    }

    fun updateSkin(accountId: String, characterId: String, skinUrl: String?, capeUrl: String?): Boolean {
        val acc = accounts[accountId] ?: return false
        if (acc.characters.none { it.id == characterId }) return false
        accounts[accountId] = acc.copy(characters = acc.characters.map {
            if (it.id == characterId) it.copy(skinUrl = skinUrl ?: it.skinUrl, capeUrl = capeUrl ?: it.capeUrl) else it
        })
        return true
    }
}

/**
 * 账户持久化：账号元数据写入 JSON（accessToken / refreshToken 因 @Transient 不落盘），
 * 令牌单独存入加密的 CredentialStore，重启后自动恢复登录态。
 */
class AccountStore(
    private val file: Path,
    private val credentials: CredentialStore,
    private val json: Json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true },
) {
    private fun tokenKey(id: String, field: String) = "account.$id.$field"

    fun save(manager: AccountManager) {
        runCatching {
            Files.createDirectories(file.parent)
            Files.writeString(file, json.encodeToString(manager.all()))
            manager.all().forEach { acc ->
                if (acc.accessToken.isNotEmpty()) credentials.put(tokenKey(acc.id, "access"), acc.accessToken)
                if (acc.refreshToken.isNotEmpty()) credentials.put(tokenKey(acc.id, "refresh"), acc.refreshToken)
            }
        }
    }

    fun load(): AccountManager = runCatching {
        if (!file.exists()) return AccountManager()
        val stored = json.decodeFromString<List<AccountProfile>>(file.readText())
        val restored = stored.map { acc ->
            acc.copy(
                accessToken = credentials.get(tokenKey(acc.id, "access")).orEmpty(),
                refreshToken = credentials.get(tokenKey(acc.id, "refresh")).orEmpty(),
            )
        }
        AccountManager(restored)
    }.getOrDefault(AccountManager())
}
