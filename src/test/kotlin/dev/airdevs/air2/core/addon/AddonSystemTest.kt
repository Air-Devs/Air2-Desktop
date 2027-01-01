package dev.airdevs.air2.core.addon

import dev.airdevs.air2.core.modpack.ModpackDetector
import dev.airdevs.air2.core.modpack.ModpackFormat
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AddonSystemTest {
    private fun zip(path: java.nio.file.Path, entries: Map<String, String>) {
        ZipOutputStream(Files.newOutputStream(path)).use { out ->
            entries.forEach { (name, content) ->
                out.putNextEntry(ZipEntry(name)); out.write(content.toByteArray()); out.closeEntry()
            }
        }
    }

    @Test
    fun `parses fabric and forge jar metadata and resolves dependencies`() {
        val dir = Files.createTempDirectory("air2-mods")
        try {
            val fabric = dir.resolve("sodium.jar")
            zip(fabric, mapOf(
                "fabric.mod.json" to """{"id":"sodium","name":"Sodium","version":"0.6.5","description":"Render","depends":{"minecraft":"1.21.1","cloth-config":"*"}}""",
                "META-INF/jars/nested.jar" to "x",
            ))
            val forge = dir.resolve("jei.jar")
            zip(forge, mapOf("META-INF/mods.toml" to "modId=\"jei\"\ndisplayName=\"JEI\"\nversion=\"1.0\""))

            val s = AddonManager.parseJar(fabric)
            assertNotNull(s)
            assertEquals("sodium", s.id)
            assertEquals("Fabric", s.loader)
            assertEquals(1, s.jarInJar.size)

            val f = AddonManager.parseJar(forge)
            assertNotNull(f)
            assertEquals("Forge", f.loader)

            val issues = AddonManager.resolve(listOf(s, f))
            assertTrue(issues.any { it.message.contains("cloth-config") })
        } finally {
            dir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `addon manager toggles enabled state`() {
        val dir = Files.createTempDirectory("air2-addons")
        try {
            val jar = dir.resolve("a.jar")
            zip(jar, mapOf("fabric.mod.json" to """{"id":"a","name":"A","version":"1"}"""))
            val manager = AddonManager(dir)
            val entry = manager.scan().single()
            assertTrue(entry.enabled)
            val disabled = manager.setEnabled(entry, false)
            assertTrue(disabled.fileName.endsWith(".disabled"))
            assertTrue(manager.scan().single().let { !it.enabled })
            assertTrue(manager.delete(disabled))
        } finally {
            dir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `detects modpack formats`() {
        val dir = Files.createTempDirectory("air2-pack")
        try {
            val mr = dir.resolve("pack.mrpack")
            zip(mr, mapOf("modrinth.index.json" to """{"name":"FO","versionId":"1.0","files":[{"path":"mods/a.jar","downloads":["https://example.com/a.jar"],"hashes":{"sha1":"abc"}}]}"""))
            val info = ModpackDetector.parse(mr)
            assertEquals(ModpackFormat.MODRINTH_MRPACK, info.format)
            assertEquals("FO", info.name)
            assertEquals(1, info.files.size)

            val cf = dir.resolve("cf.zip")
            zip(cf, mapOf("manifest.json" to """{"name":"CFPack","version":"2.0"}"""))
            assertEquals(ModpackFormat.CURSEFORGE_ZIP, ModpackDetector.parse(cf).format)

            assertEquals("UnknownMod", ModTranslations.translate("unknownmod", "UnknownMod"))
            assertTrue(AddonManager.versionSatisfies("1.2.3", ">=1.2.0"))
            assertFalse(AddonManager.versionSatisfies("1.2.3", "^2.0.0"))
            assertTrue(AddonManager.versionSatisfies("1.2.3", "1.2.x"))
            assertTrue(AddonManager.versionSatisfies("1.2.9", "~1.2.3"))
            assertFalse(AddonManager.versionSatisfies("1.9.0", "~1.2.3"))
            assertFalse(AddonManager.versionSatisfies("", ">=1.0.0"))
            assertEquals("钠 · 渲染优化", ModTranslations.translate("sodium", "x"))
        } finally {
            dir.toFile().deleteRecursively()
        }
    }
}
