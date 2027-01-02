package dev.airdevs.air2.core.instance

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InstanceManagerTest {
    private fun sample() = listOf(
        ManagedInstance("a", "Alpha 原版", "1.21.1", "原版", group = "原版", favorite = true, lastPlayedEpochMs = 100),
        ManagedInstance("b", "Beta Fabric", "1.21.1", "Fabric", group = "模组", lastPlayedEpochMs = 300),
        ManagedInstance("c", "Gamma Forge", "1.18.2", "Forge", group = "模组", lastPlayedEpochMs = 200),
    )

    @Test
    fun `filters by search group and favorites`() {
        val m = InstanceManager(sample())
        assertEquals(listOf("b", "c"), m.query(InstanceQuery(group = "模组", sort = InstanceSort.LastPlayed)).map { it.id })
        assertEquals(listOf("a"), m.query(InstanceQuery(favoritesOnly = true)).map { it.id })
        assertEquals(listOf("b"), m.query(InstanceQuery(search = "fabric")).map { it.id })
        assertEquals(listOf("a", "b", "c"), m.groups().flatMap { g -> m.query(InstanceQuery(group = g)).map { it.id } }.sorted())
    }

    @Test
    fun `sorts by name and toggles favorite icon`() {
        val m = InstanceManager(sample())
        assertEquals(listOf("a", "b", "c"), m.query(InstanceQuery(sort = InstanceSort.Name, descending = false)).map { it.id })
        m.setFavorite("c", true)
        m.setIcon("c", "forge")
        assertEquals(true, m.all().first { it.id == "c" }.favorite)
        assertEquals("forge", m.all().first { it.id == "c" }.icon)
        assertTrue(m.delete("c"))
        assertFalse(m.delete("c"))
    }

    @Test
    fun `resolves isolated and shared game directories`() {
        val m = InstanceManager(sample())
        val iso = m.all().first { it.id == "a" }
        assertEquals("/root/.minecraft/versions/a", m.gameDir(iso, "/root/.minecraft"))
        val shared = iso.copy(isolated = false)
        assertEquals("/root/.minecraft", m.gameDir(shared, "/root/.minecraft"))
    }

    @Test
    fun `checks instance integrity and world lock`() {
        val dir = Files.createTempDirectory("air2-inst")
        try {
            val report = InstanceIntegrity.check(dir, "1.21.1")
            assertFalse(report.ok)
            assertTrue(report.missingFiles.contains("libraries"))
            listOf("libraries", "assets", "versions/1.21.1").forEach { dir.resolve(it).toFile().mkdirs() }
            dir.resolve("versions/1.21.1/1.21.1.json").toFile().writeText("{}")
            dir.resolve("versions/1.21.1/1.21.1.jar").toFile().writeText("jar")
            assertTrue(InstanceIntegrity.check(dir, "1.21.1").ok)

            val world = dir.resolve("saves/world")
            world.toFile().mkdirs()
            world.resolve("session.lock").toFile().writeText("lock")
            assertTrue(WorldLock.isLocked(world))
            assertTrue(WorldLock.clearStaleLock(world))
            assertFalse(WorldLock.isLocked(world))
        } finally {
            dir.toFile().deleteRecursively()
        }
    }
}
