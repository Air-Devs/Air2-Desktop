package dev.airdevs.air2.core.download

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DownloadTest {
    @Test
    fun `cache reuses by url and sha1 and evicts least recently used`() {
        val root = Files.createTempDirectory("air2-cache")
        try {
            val src = Files.createTempFile("air2-src", ".bin")
            Files.writeString(src, "hello")
            val cache = DownloadCache(root)
            val e = cache.putFile("https://example.com/a.jar", src, sha1 = "abc", etag = "e1", nowMs = 10)
            assertEquals("abc", cache.lookup("https://example.com/a.jar", "abc")?.sha1)
            assertNull(cache.lookup("https://example.com/a.jar", "different"))
            assertEquals(e, cache.findBySha1("ABC"))

            val src2 = Files.createTempFile("air2-src2", ".bin")
            Files.writeString(src2, "world!")
            cache.putFile("https://example.com/b.jar", src2, sha1 = "def", nowMs = 20)

            val reopened = DownloadCache(root)
            assertEquals(2, reopened.entries().size)

            val removed = reopened.evictTo(6)
            assertEquals(listOf("https://example.com/a.jar"), removed)
            assertNull(reopened.lookup("https://example.com/a.jar"))
            assertNotNull(reopened.lookup("https://example.com/b.jar"))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `queue persists, dedupes, respects concurrency and pause resume`() {
        val dir = Files.createTempDirectory("air2-queue")
        try {
            val file = dir.resolve("queue.json")
            val q = DownloadQueue(file)
            q.updateSettings(DownloadSettings(concurrency = 2, rateLimitKBps = 1024))
            val a = q.enqueue("A", "https://example.com/a", "/tmp/a")
            val dup = q.enqueue("A again", "https://example.com/a", "/tmp/a")
            assertEquals(a.id, dup.id)
            q.enqueue("B", "https://example.com/b", "/tmp/b")
            q.enqueue("C", "https://example.com/c", "/tmp/c")

            val first = q.takeRunnable()
            assertEquals(2, first.size)
            q.pause(a.id)
            assertEquals(TaskState.PAUSED, q.find(a.id)?.state)
            q.resume(a.id)
            assertEquals(TaskState.QUEUED, q.find(a.id)?.state)
            q.fail("task-2", "timeout")
            q.retry("task-2")
            assertEquals(1, q.find("task-2")?.attempts)
            q.complete("task-2")
            q.clearDone()
            assertNull(q.find("task-2"))

            val reopened = DownloadQueue(file)
            assertEquals(2, reopened.settings.concurrency)
            assertTrue(reopened.all().isNotEmpty())
            assertTrue(reopened.all().none { it.state == TaskState.RUNNING })
        } finally {
            dir.toFile().deleteRecursively()
        }
    }
}
