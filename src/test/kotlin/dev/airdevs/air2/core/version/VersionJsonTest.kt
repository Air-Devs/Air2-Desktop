package dev.airdevs.air2.core.version

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VersionJsonTest {
    private val parentJson = """
        {
          "id": "1.20.4",
          "type": "release",
          "mainClass": "net.minecraft.client.main.Main",
          "assets": "12",
          "javaVersion": { "majorVersion": 17 },
          "downloads": { "client": { "path": "client.jar", "url": "https://example.com/client.jar" } },
          "libraries": [
            { "name": "com.example:parent:1.0", "downloads": { "artifact": { "path": "com/example/parent/1.0/parent-1.0.jar" } } }
          ],
          "arguments": { "game": ["--parent"], "jvm": ["-Xmx2G"] }
        }
    """.trimIndent()

    private val childJson = """
        {
          "id": "1.20.4-forge",
          "inheritsFrom": "1.20.4",
          "libraries": [
            { "name": "com.example:child:1.0", "downloads": { "artifact": { "path": "com/example/child/1.0/child-1.0.jar" } } },
            { "name": "com.example:parent:1.0", "downloads": { "artifact": { "path": "com/example/parent/1.0/parent-1.0.jar" } } }
          ],
          "arguments": { "game": ["--child"], "jvm": [] }
        }
    """.trimIndent()

    @Test
    fun `parses version json core fields`() {
        val v = VersionJsonParser.parse(parentJson)
        assertEquals("1.20.4", v.id)
        assertEquals(17, v.javaVersion?.majorVersion)
        assertEquals("client.jar", v.downloads.client?.path)
        assertEquals(1, v.libraries.size)
    }

    @Test
    fun `merges inheritsFrom libraries and arguments`() {
        val parent = VersionJsonParser.parse(parentJson)
        val child = VersionJsonParser.parse(childJson)
        val merged = VersionMerger.merge(child, parent)
        assertEquals("1.20.4-forge", merged.id)
        assertEquals("net.minecraft.client.main.Main", merged.mainClass)
        assertEquals(17, merged.javaVersion?.majorVersion)
        assertEquals(2, merged.libraries.size)
        assertEquals(listOf("--parent", "--child"), merged.arguments.game.map { (it as kotlinx.serialization.json.JsonPrimitive).content })
    }

    @Test
    fun `evaluates rules and builds classpath`() {
        val allowOsx = Rule("allow", osName = "osx")
        val disallowOsx = Rule("disallow", osName = "osx")
        assertFalse(VersionClasspath.isAllowed(listOf(allowOsx, disallowOsx), "osx", "x86_64", emptyMap()))
        assertTrue(VersionClasspath.isAllowed(listOf(allowOsx), "osx", "x86_64", emptyMap()))
        assertTrue(VersionClasspath.isAllowed(emptyList(), "linux", "x86_64", emptyMap()))

        val version = VersionJson(
            id = "test",
            libraries = listOf(
                Library("a:b:1", LibraryArtifact("a/b/1/b-1.jar"), rules = listOf(allowOsx)),
                Library("c:d:1", LibraryArtifact("c/d/1/d-1.jar")),
            ),
        )
        val cp = VersionClasspath.build(
            version = version,
            librariesDir = java.nio.file.Path.of("libs"),
            clientJar = java.nio.file.Path.of("client.jar"),
            osName = "linux",
            osArch = "x86_64",
        )
        val expectedLib = java.nio.file.Path.of("libs").resolve("c/d/1/d-1.jar").toString()
        assertEquals(listOf(expectedLib, "client.jar"), cp)
    }
}
