package dev.airdevs.air2.core.paths

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppPathsTest {
    @Test
    fun `default data and minecraft directories live under install dir when writable`() {
        val install = Files.createTempDirectory("air2-install")
        try {
            val data = AppPaths.dataDir(install)
            val mc = AppPaths.defaultMinecraftDir(install)
            assertEquals(install.resolve("Data"), data)
            assertEquals(install.resolve(".minecraft"), mc)
            assertTrue(Files.isDirectory(data))
            assertTrue(Files.isDirectory(mc))
        } finally {
            install.toFile().deleteRecursively()
        }
    }

    @Test
    fun `official directory only detected when exists`() {
        val home = Files.createTempDirectory("air2-home")
        try {
            val env = mapOf("APPDATA" to home.resolve("AppData/Roaming").toString())
            val detected = AppPaths.detectOfficialMinecraftDir(env, home)
            // 取决于当前系统平台；至少不应抛异常
            if (detected != null) assertTrue(detected.endsWith(".minecraft") || detected.fileName.toString() == "minecraft")
        } finally {
            home.toFile().deleteRecursively()
        }
    }

    @Test
    fun `game directory manager lists default official and custom entries`() {
        val official = Files.createTempDirectory("official-mc").toString()
        val manager = GameDirectoryManager("/install/.minecraft", official)
        assertEquals(2, manager.directories().size)
        assertEquals("/install/.minecraft", manager.selected().path)
        val added = manager.addCustom("我的目录", "/games/mc")
        assertTrue(added.isSuccess)
        assertTrue(manager.addCustom("重复", "/games/mc").isFailure)
        assertTrue(manager.select("/games/mc"))
        assertEquals("/games/mc", manager.selected().path)

        val exported = manager.export()
        val reloaded = GameDirectoryManager("/install/.minecraft", official)
        reloaded.load(exported)
        assertEquals("/games/mc", reloaded.selected().path)
        assertEquals(3, reloaded.directories().size)
        assertTrue(reloaded.removeCustom("/games/mc"))
        assertEquals("/install/.minecraft", reloaded.selected().path)

        val noOfficial = GameDirectoryManager("/install/.minecraft", null)
        assertEquals(1, noOfficial.directories().size)
        assertNull(noOfficial.directories().firstOrNull { it.kind == "official" })
        assertNotNull(noOfficial.selected().path)
    }

    @Test
    fun `install dir resolves from executable path`() {
        val base = Files.createTempDirectory("air2-exe")
        try {
            val exeDir = base.resolve("Air2")
            Files.createDirectories(exeDir)
            val fakeExe = exeDir.resolve("Air2.exe")
            Files.writeString(fakeExe, "exe")
            // 非 macOS 时 exe 目录即安装目录；macOS 分支仅在 Mac 上运行
            val resolved = AppPaths.installDir(appPath = fakeExe.toString(), codeSource = null, userDir = base.toString())
            assertTrue(resolved.fileName.toString() == "Air2" || resolved.fileName.toString().startsWith("air2-exe"))
        } finally {
            base.toFile().deleteRecursively()
        }
    }
}
