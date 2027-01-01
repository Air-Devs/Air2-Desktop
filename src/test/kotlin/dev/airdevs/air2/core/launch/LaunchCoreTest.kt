package dev.airdevs.air2.core.launch

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LaunchCoreTest {
    @Test
    fun `log watcher counts levels and detects crashes`() {
        val w = GameLogWatcher()
        assertEquals("INFO", w.feed("[10:00:00] [main/INFO] Launching Minecraft"))
        assertEquals("WARN", w.feed("[10:00:01] [Render thread/WARN] Slow render"))
        assertEquals("ERROR", w.feed("[10:00:02] [Render thread/ERROR] java.lang.OutOfMemoryError: Java heap space"))
        assertEquals(1, w.warnings)
        assertEquals(1, w.errors)
        assertTrue(w.crashSignals >= 1)
        assertTrue(w.looksCrashed())
        assertEquals(3, w.lines)
        assertEquals("FATAL", w.feed("[10:00:03] [main/FATAL] boom ERROR"))
    }

    @Test
    fun `redacts tokens from logs`() {
        val raw = "accessToken=abcdef123456 refresh_token: zyxwvu987654 --accessToken secretValue Authorization: Bearer tok123456"
        val redacted = LogRedactor.redact(raw)
        assertFalse(redacted.contains("abcdef123456"))
        assertFalse(redacted.contains("zyxwvu987654"))
        assertFalse(redacted.contains("secretValue"))
        assertFalse(redacted.contains("tok123456"))
    }

    @Test
    fun `instance lock prevents duplicate launch and detects stale locks`() {
        val dir = Files.createTempDirectory("air2-lock")
        try {
            val store = InstanceLockStore(dir)
            assertFalse(store.isLocked("a"))
            assertTrue(store.lock("a", pid = 123, nowMs = 1))
            assertFalse(store.lock("a"))
            assertTrue(store.isLocked("a"))
            assertTrue(store.stale("a") { false })
            assertFalse(store.stale("a") { true })
            store.unlock("a")
            assertFalse(store.isLocked("a"))
        } finally {
            dir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `exit codes give explanations`() {
        assertTrue(GameExit(0).explanation.contains("正常"))
        assertTrue(GameExit(-1).crashed)
        assertTrue(GameExit(134).explanation.contains("SIGABRT"))
    }
}
