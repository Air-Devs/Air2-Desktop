package dev.airdevs.air2.core.world

import dev.airdevs.air2.core.crash.CrashAnalyzer
import dev.airdevs.air2.core.diagnostics.DiagnosticExporter
import dev.airdevs.air2.core.settings.A2Strings
import dev.airdevs.air2.core.settings.LauncherConfig
import dev.airdevs.air2.core.settings.LauncherConfigStore
import dev.airdevs.air2.core.settings.ProxySettings
import dev.airdevs.air2.core.update.UpdateVerifier
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class WorldAndCrashTest {
    @Test
    fun `world list backup and restore`() {
        val root = Files.createTempDirectory("air2-worlds")
        try {
            val saves = root.resolve("saves")
            val world = saves.resolve("myworld").toFile().mkdirs()
            Files.writeString(saves.resolve("myworld/level.dat"), "data")
            val manager = WorldManager(saves, root.resolve("backups"))
            val list = manager.list()
            assertEquals(1, list.size)
            assertEquals("myworld", list.first().name)
            assertFalse(list.first().locked)

            val backup = manager.backup("myworld", "20270101")
            assertNotNull(backup)
            Files.writeString(saves.resolve("myworld/level.dat"), "changed")
            assertTrue(manager.restore(backup, "myworld"))
            assertEquals("data", Files.readString(saves.resolve("myworld/level.dat")))
            assertTrue(manager.delete("myworld"))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `parses server ping json`() {
        val json = """{"version":{"name":"1.21.1"},"players":{"max":20,"online":5},"description":{"text":"Hello Server"}}"""
        val r = ServerPingParser.parse(json, 42)
        assertTrue(r.online)
        assertEquals(5, r.players)
        assertEquals(20, r.maxPlayers)
        assertEquals("Hello Server", r.motd)
        assertEquals("1.21.1", r.version)
        assertEquals(42, r.latencyMs)
    }

    @Test
    fun `crash analyzer detects common causes`() {
        val log = """
            [Render thread/ERROR] java.lang.OutOfMemoryError: Java heap space
            [main/ERROR] UnsupportedClassVersionError: net/minecraft/client/main/Main
            [main/ERROR] Mixin apply failed for sodium.jar
        """.trimIndent()
        val ids = CrashAnalyzer.analyze(log).map { it.id }
        assertTrue(ids.contains("out_of_memory"))
        assertTrue(ids.contains("java_version"))
        assertTrue(ids.contains("mixin"))
        assertTrue(CrashAnalyzer.suspiciousMods(log).contains("sodium.jar"))
    }

    @Test
    fun `config store migrates sanitizes and roundtrips`() {
        val dir = Files.createTempDirectory("air2-config")
        try {
            val store = LauncherConfigStore(dir.resolve("config.json"))
            val config = LauncherConfig(
                downloadConcurrency = 100, rateLimitKBps = -5,
                proxy = ProxySettings("HTTP", "127.0.0.1", 7890, "user", "secret"),
            )
            val migrated = store.migrate(config)
            assertEquals(64, migrated.downloadConcurrency)
            assertEquals(0, migrated.rateLimitKBps)
            store.save(migrated)
            assertEquals(64, store.load().downloadConcurrency)
            assertFalse(store.exportSanitized(migrated).contains("secret"))
            assertFalse(Files.readString(dir.resolve("config.json")).contains("secret"))
            assertEquals("secret", store.load().proxy.password)
            assertTrue(store.importConfig(store.exportSanitized(migrated)).isSuccess)
            assertEquals("Home", A2Strings.text("nav.home", "en-US"))
            assertEquals("首页", A2Strings.text("nav.home", "zh-CN"))
        } finally {
            dir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `world manager rejects path traversal and hot backups`() {
        val root = Files.createTempDirectory("air2-worldsafe")
        try {
            val saves = root.resolve("saves")
            Files.createDirectories(saves.resolve("w"))
            Files.writeString(saves.resolve("w/level.dat"), "x")
            val manager = WorldManager(saves, root.resolve("backups"))
            assertEquals(null, manager.backup("../evil", "t"))
            assertFalse(manager.restore(root.resolve("backups"), "../evil"))
            Files.writeString(saves.resolve("w/session.lock"), "lock")
            assertEquals(null, manager.backup("w", "t"))
            assertFalse(manager.restore(root.resolve("backups/any"), "w"))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `unified redactor covers password uuid and token variants`() {
        val raw = "password=secretpass session_token=abc123456 uuid=12345678-1234-1234-1234-1234567890ab client_secret=cs123456 api_key=k123456"
        val out = DiagnosticExporter.redact(raw)
        assertFalse(out.contains("secretpass"))
        assertFalse(out.contains("abc123456"))
        assertFalse(out.contains("cs123456"))
        assertFalse(out.contains("k123456"))
        assertFalse(out.contains("12345678-1234-1234-1234-1234567890ab"))
        assertTrue(DiagnosticExporter.containsSecrets(raw))
        assertFalse(DiagnosticExporter.containsSecrets("nothing sensitive here"))
        assertFalse(DiagnosticExporter.containsSecrets(out))
        assertFalse(DiagnosticExporter.containsSecrets("accessToken=***"))
    }

    @Test
    fun `diagnostics redaction and update verification`() {
        val report = DiagnosticExporter.build(
            mapOf("OS" to "Windows"), listOf("Java 21"),
            listOf("accessToken=abcdef123456", "uuid=12345678-1234-1234-1234-1234567890ab"),
        )
        assertFalse(report.content.contains("abcdef123456"))
        assertFalse(report.content.contains("12345678-1234-1234-1234-1234567890ab"))
        assertTrue(DiagnosticExporter.containsSecrets("accessToken=abcdef123456"))

        assertTrue(UpdateVerifier.verifyHash("hello".toByteArray(), UpdateVerifier.sha256("hello".toByteArray())))
        assertFalse(UpdateVerifier.verifyHash("hello".toByteArray(), "bad"))
        assertTrue(UpdateVerifier.isNewer("1.0.10", "1.0.9"))
        assertFalse(UpdateVerifier.isNewer("1.0.9", "1.0.10"))
        assertTrue(UpdateVerifier.isNewer("1.0.0", "1.0.0-beta.1"))
        assertFalse(UpdateVerifier.isNewer("1.0.0-beta.1", "1.0.0"))
        assertTrue(UpdateVerifier.isNewer("1.0.0-beta.10", "1.0.0-beta.2"))
        assertFalse(UpdateVerifier.verifySignature("x".toByteArray(), "", ByteArray(0)))
    }
}
