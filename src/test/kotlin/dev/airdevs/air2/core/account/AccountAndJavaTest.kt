package dev.airdevs.air2.core.account

import dev.airdevs.air2.core.java.JavaProvisioning
import dev.airdevs.air2.core.java.JvmPresets
import dev.airdevs.air2.core.security.CredentialStore
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountAndJavaTest {
    @Test
    fun `account manager handles multiple characters and errors`() {
        val acc = AccountProfile(
            id = "1", type = "microsoft", username = "Steve",
            characters = listOf(CharacterProfile("c1", "Steve"), CharacterProfile("c2", "Alex")),
            selectedCharacterId = "c1",
        )
        val m = AccountManager(listOf(acc))
        assertEquals("c1", m.current()?.selectedCharacter?.id)
        assertTrue(m.selectCharacter("1", "c2"))
        assertEquals("c2", m.current()?.selectedCharacter?.id)
        assertFalse(m.selectCharacter("1", "missing"))
        assertTrue(m.updateSkin("1", "c2", "https://example.com/skin.png", "https://example.com/cape.png"))
        assertEquals("https://example.com/cape.png", m.current()?.selectedCharacter?.capeUrl)

        val failed = acc.withError(AccountError.CredentialExpired)
        assertEquals("credential_expired", failed.error()?.code)
        assertEquals(AccountError.Unknown, AccountProfile.errorFor("nope"))
        assertNull(acc.copy(errorCode = null).error())
    }

    @Test
    fun `account store persists tokens encrypted and restores them`() {
        val dir = Files.createTempDirectory("air2-accounts")
        try {
            val store = AccountStore(dir.resolve("accounts.json"), CredentialStore(dir.resolve(".credentials")))
            val acc = AccountProfile(
                id = "1", type = "microsoft", username = "Steve",
                accessToken = "access-secret-123", refreshToken = "refresh-secret-456",
                characters = listOf(CharacterProfile("c1", "Steve")),
            )
            store.save(AccountManager(listOf(acc)))
            assertFalse(Files.readString(dir.resolve("accounts.json")).contains("access-secret-123"))
            val loaded = store.load().all().single()
            assertEquals("access-secret-123", loaded.accessToken)
            assertEquals("refresh-secret-456", loaded.refreshToken)
        } finally {
            dir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `jvm presets build memory and mitigation args`() {
        val args = JvmPresets.buildArgs("log4j_mitigation", 4096, overrides = listOf("-Dfoo=bar"))
        assertTrue(args.contains("-Xmx4096M"))
        assertTrue(args.contains("-Dlog4j2.formatMsgNoLookups=true"))
        assertTrue(args.contains("-Dfoo=bar"))
        assertEquals(JvmPresets.Default, JvmPresets.byId("unknown"))
    }

    @Test
    fun `java distribution urls map platform and arch`() {
        assertTrue(JavaProvisioning.adoptiumUrl(21, "windows", "x64").contains("/windows/x64/"))
        assertTrue(JavaProvisioning.adoptiumUrl(25, "macos", "arm64").contains("/mac/aarch64/"))
        assertNotNull(JavaProvisioning.distribution(17, "microsoft", "linux", "x64").url)
    }
}
