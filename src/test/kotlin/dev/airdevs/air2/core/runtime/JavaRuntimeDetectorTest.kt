package dev.airdevs.air2.core.runtime

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class JavaRuntimeDetectorTest {
    @Test
    fun `detects bundled java under runtime directory`() {
        val appHome = Files.createTempDirectory("air2-home")
        try {
            val javaHome = appHome.resolve("runtime/jdk-25").createDirectories()
            javaHome.resolve("bin").createDirectories().resolve("java").writeText("#!/bin/sh\n")
            javaHome.resolve("release").writeText("JAVA_VERSION=\"25.0.1\"\n")

            val found = JavaRuntimeDetector.detectBuiltin(appHome).filter { it.home.startsWith(appHome) }
            assertEquals(1, found.size)
            assertEquals(25, found.first().major)
            assertTrue(found.first().isBuiltin)
        } finally {
            appHome.toFile().deleteRecursively()
        }
    }

    @Test
    fun `detects java version from release and path`() {
        val parent = Files.createTempDirectory("air2-java-test")
        val home = parent.resolve("jdk-17").createDirectories()
        try {
            assertEquals(17, JavaRuntimeDetector.detectMajor(home))
            home.resolve("release").writeText("JAVA_VERSION=\"21.0.5\"\n")
            assertEquals(21, JavaRuntimeDetector.detectMajor(home))
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun `selects builtin runtime matching required major first`() {
        val builtin21 = JavaRuntime(21, Path.of("/builtin/21"), Path.of("/builtin/21/bin/java"), JavaRuntime.Source.BUILTIN)
        val builtin25 = JavaRuntime(25, Path.of("/builtin/25"), Path.of("/builtin/25/bin/java"), JavaRuntime.Source.BUILTIN)
        val system25 = JavaRuntime(25, Path.of("/system/25"), Path.of("/system/25/bin/java"), JavaRuntime.Source.SYSTEM)

        assertEquals(builtin25, JavaRuntimeDetector.selectForMajor(25, listOf(builtin21, builtin25), listOf(system25)))
        assertEquals(builtin21, JavaRuntimeDetector.selectForMajor(21, listOf(builtin21, builtin25), listOf(system25)))
        assertNotNull(JavaRuntimeDetector.selectForMajor(17, listOf(builtin21, builtin25), listOf(system25)))
    }
}
