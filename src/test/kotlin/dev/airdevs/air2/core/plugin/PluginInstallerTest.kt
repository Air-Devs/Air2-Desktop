package dev.airdevs.air2.core.plugin

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PluginInstallerTest {
    private val fixedClock: () -> String = { "2027-01-01T00:00:00Z" }

    private fun <T> withTemp(name: String, block: (Path) -> T): T {
        val dir = Files.createTempDirectory("air2-plugin-$name-")
        try {
            return block(dir)
        } finally {
            dir.toFile().deleteRecursively()
        }
    }

    private fun manager(tempDir: Path, dir: String = "data", clock: () -> String = fixedClock): PluginManager =
        PluginManager(tempDir.resolve(dir), clock = clock)

    private fun jsonPlugin(
        id: String = "com.airdevs.demo",
        version: String = "1.0.0",
        permissions: String = "[]",
        files: List<Pair<String, String>> = emptyList(),
        ui: String? = null,
        contributes: String? = null,
        depends: String? = null,
        formatVersion: Int = 3,
    ): String = manifestJson(
        id = id,
        version = version,
        formatVersion = formatVersion,
        type = "json",
        permissions = permissions,
        files = filesJson(*files.toTypedArray()),
        ui = ui,
        contributes = contributes,
        depends = depends,
    )

    private fun jsPlugin(
        id: String = "com.airdevs.jsdemo",
        version: String = "1.0.0",
        permissions: String = "[]",
        script: String = "console.log(1)",
        depends: String? = null,
    ): String = manifestJson(
        id = id,
        version = version,
        type = "js",
        permissions = permissions,
        files = filesJson("main.js" to script),
        entry = "main.js",
        depends = depends,
    )

    @Test
    fun `installs new plugin persists registry and defaults low medium grants`() = withTemp("install") { tempDir ->
        val m = manager(tempDir)
        val pkg = writePackage(
            tempDir.resolve("pkgs"),
            fileName = "demo.air2plugin",
            manifest = jsonPlugin(permissions = """["version.decorate","ui.contribute"]"""),
        )
        val inspection = m.inspect(pkg)
        assertEquals(InstallRelation.New, inspection.relation)
        assertEquals(listOf("version.decorate", "ui.contribute"), inspection.defaultLowMediumGrants)
        assertTrue(inspection.packageHash.startsWith("sha256:"))
        assertEquals(71, inspection.packageHash.length)
        assertTrue(inspection.criticalPermissions.isEmpty())

        val installed = m.install(pkg, expectedPackageHash = inspection.packageHash)
        assertEquals("com.airdevs.demo", installed.id)
        assertEquals(setOf("version.decorate", "ui.contribute"), installed.grantedPermissions().toSet())
        assertTrue(installed.enabled)
        assertEquals(1, installed.grantRevision)
        assertEquals(PluginLayer.L1, installed.layer)
        assertEquals(PluginLayer.L1, installed.manifest.layer)
        val manifestFile = tempDir.resolve("data").resolve("plugins/com.airdevs.demo/1.0.0/manifest.json")
        assertTrue(Files.exists(manifestFile))

        val restored = manager(tempDir, clock = { "2028-01-01T00:00:00Z" }).find("com.airdevs.demo")
        assertNotNull(restored)
        assertEquals(installed, restored)
    }

    @Test
    fun `critical grant requires explicit consent binds package hash and survives upgrade rollback`() = withTemp("critical") { tempDir ->
        val m = manager(tempDir)
        val pkgs = tempDir.resolve("pkgs")
        val v1 = writePackage(
            pkgs,
            fileName = "agent-v1.air2plugin",
            manifest = jsPlugin(id = "com.airdevs.agent", version = "1.0.0", permissions = """["java.agent"]""", script = "v1"),
            files = listOf("main.js" to "v1"),
        )
        val inspection = m.inspect(v1)
        assertTrue(inspection.defaultLowMediumGrants.isEmpty())
        assertEquals(listOf("java.agent"), inspection.criticalPermissions.map { it.id })

        val first = m.install(v1)
        assertFalse(first.isGranted("java.agent"))
        assertTrue(first.grantedPermissions().isEmpty())
        assertEquals(1, first.grantRevision)

        val granted = m.updateGrants(first.id, emptySet(), setOf("java.agent"))
        assertNotNull(granted)
        assertTrue(granted.isGranted("java.agent"))
        assertTrue(granted.hasGrantedCritical)
        val grant = granted.criticalGrantFor("java.agent")
        assertNotNull(grant)
        assertEquals("three-step", grant.method)
        assertEquals("2027-01-01T00:00:00Z", grant.grantedAt)
        assertEquals(granted.packageHash, grant.packageHash)
        assertEquals(2, granted.grantRevision)

        val v2 = writePackage(
            pkgs,
            fileName = "agent-v2.air2plugin",
            manifest = jsPlugin(id = "com.airdevs.agent", version = "1.0.1", permissions = """["java.agent"]""", script = "v2"),
            files = listOf("main.js" to "v2"),
        )
        assertEquals(InstallRelation.Upgrade, m.inspect(v2).relation)
        val upgraded = m.install(v2)
        assertTrue(upgraded.criticalGrants.isEmpty())
        assertFalse(upgraded.isGranted("java.agent"))
        assertEquals("1.0.0", upgraded.previousVersion)
        assertEquals(granted.packageHash, upgraded.previousPackageHash)
        assertEquals(listOf(grant), upgraded.previousCriticalGrants)
        assertTrue(upgraded.hasPrevious)

        val rolled = m.rollback(first.id)
        assertNotNull(rolled)
        assertEquals("1.0.0", rolled.version)
        assertEquals(granted.packageHash, rolled.packageHash)
        assertTrue(rolled.isGranted("java.agent"))
        assertEquals("2027-01-01T00:00:00Z", rolled.criticalGrantFor("java.agent")?.grantedAt)
        assertEquals("1.0.1", rolled.previousVersion)
        assertEquals(upgraded.packageHash, rolled.previousPackageHash)

        val reloaded = manager(tempDir).find(first.id)
        assertNotNull(reloaded)
        assertEquals("1.0.0", reloaded.version)
        assertTrue(reloaded.isGranted("java.agent"))
        assertEquals(rolled.grantRevision, reloaded.grantRevision)
    }

    @Test
    fun `install records only explicitly consented critical grants`() = withTemp("consent") { tempDir ->
        val m = manager(tempDir)
        val pkg = writePackage(
            tempDir.resolve("pkgs"),
            manifest = jsPlugin(
                id = "com.airdevs.agent",
                permissions = """["java.agent","launch.env"]""",
            ),
            files = listOf("main.js" to "console.log(1)"),
        )
        // ui.override 未在 manifest 申请，即使传入 criticalGrants 也不会被记录
        val installed = m.install(pkg, criticalGrants = setOf("java.agent", "ui.override"))
        assertEquals(setOf("java.agent", "launch.env"), installed.grantedPermissions().toSet())
        assertEquals(setOf("java.agent"), installed.grantedCriticalIds())
        assertNull(installed.criticalGrantFor("ui.override"))

        val grant = installed.criticalGrantFor("java.agent")
        assertNotNull(grant)
        assertEquals(installed.packageHash, grant.packageHash)
        assertEquals("three-step", grant.method)
        assertEquals("2027-01-01T00:00:00Z", grant.grantedAt)
        assertEquals(PluginHost.HOST_VERSION, grant.hostVersion)

        val reloaded = manager(tempDir).find("com.airdevs.agent")
        assertNotNull(reloaded)
        assertTrue(reloaded.isGranted("java.agent"))
        assertEquals(grant, reloaded.criticalGrantFor("java.agent"))
    }

    @Test
    fun `reinstalling same version with same content is idempotent`() = withTemp("idempotent") { tempDir ->
        var now = "2027-01-01T00:00:00Z"
        val m = manager(tempDir, clock = { now })
        val pkg = writePackage(
            tempDir.resolve("pkgs"),
            manifest = jsonPlugin(permissions = """["version.decorate"]"""),
        )
        val first = m.install(pkg)
        val seqAfterFirst = m.snapshot().seq
        val userSeqAfterFirst = m.snapshot().userSeq

        now = "2027-02-02T00:00:00Z"
        val second = m.install(pkg)
        assertEquals(first, second)
        assertEquals(seqAfterFirst, m.snapshot().seq)
        assertEquals(userSeqAfterFirst, m.snapshot().userSeq)
        assertEquals(InstallRelation.Reinstall, m.inspect(pkg).relation)
    }

    @Test
    fun `same version with different content is rejected and leaves registry untouched`() = withTemp("same-version") { tempDir ->
        val m = manager(tempDir)
        val pkgs = tempDir.resolve("pkgs")
        val pkgA = writePackage(
            pkgs,
            fileName = "a.air2plugin",
            manifest = jsonPlugin(permissions = """["version.decorate"]""", files = listOf("data.txt" to "a")),
            files = listOf("data.txt" to "a"),
        )
        val first = m.install(pkgA)
        val seqAfterFirst = m.snapshot().seq
        val pkgB = writePackage(
            pkgs,
            fileName = "b.air2plugin",
            manifest = jsonPlugin(permissions = """["version.decorate"]""", files = listOf("data.txt" to "b")),
            files = listOf("data.txt" to "b"),
        )
        expectPluginError(PluginErrors.SAME_VERSION_DIFFERENT_CONTENT) { m.inspect(pkgB) }
        expectPluginError(PluginErrors.SAME_VERSION_DIFFERENT_CONTENT) { m.install(pkgB) }
        assertEquals(first, m.find(first.id))
        assertEquals(seqAfterFirst, m.snapshot().seq)
        assertEquals("a", Files.readString(tempDir.resolve("data/plugins/com.airdevs.demo/1.0.0/data.txt")))
    }

    @Test
    fun `downgrade is rejected by default`() = withTemp("downgrade") { tempDir ->
        val m = manager(tempDir)
        val pkgs = tempDir.resolve("pkgs")
        val pkgNew = writePackage(pkgs, fileName = "new.air2plugin", manifest = jsonPlugin(version = "1.1.0"))
        val pkgOld = writePackage(pkgs, fileName = "old.air2plugin", manifest = jsonPlugin(version = "1.0.0"))
        m.install(pkgNew)
        expectPluginError(PluginErrors.DOWNGRADE) { m.inspect(pkgOld) }
        expectPluginError(PluginErrors.DOWNGRADE) { m.install(pkgOld) }
        assertEquals("1.1.0", m.find("com.airdevs.demo")?.version)
    }

    @Test
    fun `upgrade carries over authorized low medium grants and enables newly requested ones`() = withTemp("upgrade") { tempDir ->
        val m = manager(tempDir)
        val pkgs = tempDir.resolve("pkgs")
        val v1 = writePackage(
            pkgs,
            fileName = "v1.air2plugin",
            manifest = jsonPlugin(
                version = "1.0.0",
                permissions = """["version.decorate","version.filter"]""",
                contributes = """{"versionFilter":{"hidePatterns":["*-snapshot"]}}""",
            ),
        )
        val first = m.install(v1, lowMediumGrants = setOf("version.decorate"))
        assertEquals(listOf("version.decorate"), first.lowMediumGrants)

        val v2 = writePackage(
            pkgs,
            fileName = "v2.air2plugin",
            manifest = jsonPlugin(
                version = "1.1.0",
                permissions = """["version.decorate","version.filter","ui.override"]""",
                ui = """{"overrides":[{"target":"settings","mode":"hide"}]}""",
            ),
        )
        val inspection = m.inspect(v2)
        assertEquals(InstallRelation.Upgrade, inspection.relation)
        assertEquals(listOf("version.decorate", "ui.override"), inspection.defaultLowMediumGrants)

        val second = m.install(v2)
        assertEquals("1.1.0", second.version)
        assertEquals(listOf("version.decorate", "ui.override"), second.lowMediumGrants)
        assertEquals("1.0.0", second.previousVersion)
        assertEquals(first.packageHash, second.previousPackageHash)
        assertEquals(listOf("version.decorate"), second.previousLowMediumGrants)
        assertEquals(2, second.grantRevision)
        assertTrue(Files.isDirectory(tempDir.resolve("data/plugins/com.airdevs.demo/1.0.0")))
        assertTrue(Files.isDirectory(tempDir.resolve("data/plugins/com.airdevs.demo/1.1.0")))
    }

    @Test
    fun `successive upgrades keep only active and previous version directories`() = withTemp("prune") { tempDir ->
        val m = manager(tempDir)
        val pkgs = tempDir.resolve("pkgs")
        m.install(writePackage(pkgs, fileName = "v1.air2plugin", manifest = jsonPlugin(version = "1.0.0")))
        m.install(writePackage(pkgs, fileName = "v11.air2plugin", manifest = jsonPlugin(version = "1.1.0")))
        val latest = m.install(writePackage(pkgs, fileName = "v12.air2plugin", manifest = jsonPlugin(version = "1.2.0")))
        assertEquals("1.2.0", latest.version)
        assertEquals("1.1.0", latest.previousVersion)

        val pluginRoot = tempDir.resolve("data/plugins/com.airdevs.demo")
        val versions = Files.list(pluginRoot).use { stream ->
            stream.map { it.fileName.toString() }.toList().sorted()
        }
        assertEquals(listOf("1.1.0", "1.2.0"), versions)
    }

    @Test
    fun `rollback swaps active and previous snapshots and rejects missing directory`() = withTemp("rollback") { tempDir ->
        val m = manager(tempDir)
        val pkgs = tempDir.resolve("pkgs")
        val pkg10 = writePackage(
            pkgs,
            fileName = "v10.air2plugin",
            manifest = jsonPlugin(version = "1.0.0", permissions = """["version.decorate"]"""),
        )
        val pkg11 = writePackage(
            pkgs,
            fileName = "v11.air2plugin",
            manifest = jsonPlugin(version = "1.1.0", permissions = """["version.decorate","version.filter"]"""),
        )
        val first = m.install(pkg10, lowMediumGrants = setOf("version.decorate"))
        assertNull(m.rollback(first.id))
        val second = m.install(pkg11, lowMediumGrants = setOf("version.decorate", "version.filter"))
        assertEquals("1.1.0", second.version)

        val rolledBack = m.rollback(first.id)
        assertNotNull(rolledBack)
        assertEquals("1.0.0", rolledBack.version)
        assertEquals(first.packageHash, rolledBack.packageHash)
        assertEquals("1.1.0", rolledBack.previousVersion)
        assertEquals(second.packageHash, rolledBack.previousPackageHash)
        assertEquals(listOf("version.decorate"), rolledBack.lowMediumGrants)
        assertEquals(listOf("version.decorate", "version.filter"), rolledBack.previousLowMediumGrants)
        assertEquals(3, rolledBack.grantRevision)

        val forward = m.rollback(first.id)
        assertNotNull(forward)
        assertEquals("1.1.0", forward.version)
        assertEquals(second.packageHash, forward.packageHash)
        assertEquals(listOf("version.decorate", "version.filter"), forward.lowMediumGrants)
        assertEquals("1.0.0", forward.previousVersion)
        assertEquals(4, forward.grantRevision)

        assertNull(m.rollback("com.airdevs.missing"))

        val m2 = manager(tempDir, dir = "data2")
        val pkgs2 = tempDir.resolve("pkgs2")
        m2.install(writePackage(pkgs2, fileName = "v10.air2plugin", manifest = jsonPlugin(version = "1.0.0")))
        m2.install(writePackage(pkgs2, fileName = "v11.air2plugin", manifest = jsonPlugin(version = "1.1.0")))
        val oldDir = tempDir.resolve("data2/plugins/com.airdevs.demo/1.0.0")
        assertTrue(oldDir.toFile().deleteRecursively())
        expectPluginError(PluginErrors.ROLLBACK_UNAVAILABLE) { m2.rollback("com.airdevs.demo") }
        assertEquals("1.1.0", m2.find("com.airdevs.demo")?.version)
    }

    @Test
    fun `setEnabled and uninstall persist and clean directories`() = withTemp("lifecycle") { tempDir ->
        var now = "2027-01-01T00:00:00Z"
        val m = manager(tempDir, clock = { now })
        val pkg = writePackage(
            tempDir.resolve("pkgs"),
            manifest = jsonPlugin(permissions = """["version.decorate"]"""),
        )
        val installed = m.install(pkg)
        assertTrue(installed.enabled)
        assertNull(m.setEnabled("com.airdevs.missing", false))

        now = "2027-01-02T00:00:00Z"
        val disabled = m.setEnabled(installed.id, false)
        assertNotNull(disabled)
        assertFalse(disabled.enabled)
        assertEquals("2027-01-02T00:00:00Z", disabled.lastEnabledChangeAt)

        val seqAfterDisable = m.snapshot().seq
        assertEquals(disabled, m.setEnabled(installed.id, false))
        assertEquals(seqAfterDisable, m.snapshot().seq)

        val reloaded = manager(tempDir).find(installed.id)
        assertNotNull(reloaded)
        assertFalse(reloaded.enabled)
        assertEquals("2027-01-02T00:00:00Z", reloaded.lastEnabledChangeAt)

        assertTrue(m.uninstall(installed.id))
        assertNull(m.find(installed.id))
        assertFalse(Files.exists(tempDir.resolve("data/plugins/com.airdevs.demo")))
        assertFalse(m.uninstall(installed.id))
        assertNull(manager(tempDir).find(installed.id))
    }

    @Test
    fun `rejects missing self and unsatisfied dependencies`() = withTemp("deps") { tempDir ->
        val pkgs = tempDir.resolve("pkgs")
        val needsBase = """[{"id":"com.airdevs.base","version":">=1.0.0"}]"""
        val needsBase2 = """[{"id":"com.airdevs.base","version":">=2.0.0"}]"""

        val missing = manager(tempDir, dir = "data-missing")
        val needsPkg = writePackage(
            pkgs,
            fileName = "needs.air2plugin",
            manifest = jsonPlugin(id = "com.airdevs.needs", depends = needsBase),
        )
        expectPluginError(PluginErrors.DEPENDENCY) { missing.inspect(needsPkg) }
        expectPluginError(PluginErrors.DEPENDENCY) { missing.install(needsPkg) }

        val unsatisfied = manager(tempDir, dir = "data-unsat")
        unsatisfied.install(
            writePackage(pkgs, fileName = "base10.air2plugin", manifest = jsonPlugin(id = "com.airdevs.base", version = "1.0.0")),
        )
        val needs2Pkg = writePackage(
            pkgs,
            fileName = "needs2.air2plugin",
            manifest = jsonPlugin(id = "com.airdevs.needs2", depends = needsBase2),
        )
        expectPluginError(PluginErrors.DEPENDENCY) { unsatisfied.inspect(needs2Pkg) }
        expectPluginError(PluginErrors.DEPENDENCY) { unsatisfied.install(needs2Pkg) }

        val self = manager(tempDir, dir = "data-self")
        val selfPkg = writePackage(
            pkgs,
            fileName = "self.air2plugin",
            manifest = jsonPlugin(
                id = "com.airdevs.self",
                depends = """[{"id":"com.airdevs.self","version":">=1.0.0"}]""",
            ),
        )
        expectPluginError(PluginErrors.DEPENDENCY) { self.install(selfPkg) }

        val ok = manager(tempDir, dir = "data-ok")
        ok.install(
            writePackage(pkgs, fileName = "base-ok.air2plugin", manifest = jsonPlugin(id = "com.airdevs.base", version = "1.0.0")),
        )
        val needOk = writePackage(
            pkgs,
            fileName = "needs-ok.air2plugin",
            manifest = jsonPlugin(id = "com.airdevs.needs", depends = needsBase),
        )
        assertEquals(InstallRelation.New, ok.inspect(needOk).relation)
        assertEquals("com.airdevs.needs", ok.install(needOk).id)
    }

    @Test
    fun `rejects cyclic dependency introduced by upgrade`() = withTemp("cycle") { tempDir ->
        val pkgs = tempDir.resolve("pkgs")
        val m = manager(tempDir)
        val basePkg = writePackage(
            pkgs,
            fileName = "base.air2plugin",
            manifest = jsonPlugin(id = "com.airdevs.base", version = "1.0.0"),
        )
        val needsPkg = writePackage(
            pkgs,
            fileName = "needs.air2plugin",
            manifest = jsonPlugin(
                id = "com.airdevs.needs",
                version = "1.0.0",
                depends = """[{"id":"com.airdevs.base","version":">=1.0.0"}]""",
            ),
        )
        m.install(basePkg)
        m.install(needsPkg)

        val base11 = writePackage(
            pkgs,
            fileName = "base11.air2plugin",
            manifest = jsonPlugin(
                id = "com.airdevs.base",
                version = "1.1.0",
                depends = """[{"id":"com.airdevs.needs","version":">=1.0.0"}]""",
            ),
        )
        expectPluginError(PluginErrors.DEPENDENCY) { m.inspect(base11) }
        expectPluginError(PluginErrors.DEPENDENCY) { m.install(base11) }
        val base = m.find("com.airdevs.base")
        assertNotNull(base)
        assertEquals("1.0.0", base.version)
        assertTrue(base.manifest.depends.isEmpty())
    }

    @Test
    fun `corrupt registry is quarantined and rebuilt empty`() {
        withTemp("corrupt") { tempDir ->
            val root = tempDir.resolve("data")
            Files.createDirectories(root)
            Files.writeString(root.resolve("registry.json"), "{ this is not json", StandardCharsets.UTF_8)
            val m = manager(tempDir)
            assertTrue(m.installations().isEmpty())
            val quarantined = Files.list(root).use { stream ->
                stream.map { it.fileName.toString() }.filter { it.startsWith("registry.json.corrupt-") }.toList()
            }
            assertEquals(1, quarantined.size)

            val pkg = writePackage(
                tempDir.resolve("pkgs"),
                manifest = jsonPlugin(permissions = """["version.decorate"]"""),
            )
            val installed = m.install(pkg)
            assertEquals("com.airdevs.demo", installed.id)
            assertNotNull(manager(tempDir).find(installed.id))
        }
    }

    @Test
    fun `install rejects mismatched expected package hash without writing`() = withTemp("hash-guard") { tempDir ->
        val m = manager(tempDir)
        val pkg = writePackage(
            tempDir.resolve("pkgs"),
            manifest = jsPlugin(id = "com.airdevs.guard", permissions = """["java.agent"]"""),
            files = listOf("main.js" to "console.log(1)"),
        )
        val inspection = m.inspect(pkg)
        expectPluginError(PluginErrors.PACKAGE_CHANGED) {
            m.install(
                pkg,
                criticalGrants = setOf("java.agent"),
                expectedPackageHash = "sha256:" + "0".repeat(64),
            )
        }
        assertNull(m.find("com.airdevs.guard"))
        assertTrue(m.snapshot().plugins.isEmpty())
        assertEquals(0L, m.snapshot().seq)

        val installed = m.install(
            pkg,
            criticalGrants = setOf("java.agent"),
            expectedPackageHash = inspection.packageHash,
        )
        assertEquals(inspection.packageHash, installed.packageHash)
        assertTrue(installed.isGranted("java.agent"))
    }

    @Test
    fun `package hash ignores manifest key order and whitespace`() = withTemp("canonical") { tempDir ->
        val files = listOf("data.json" to """{"hello":"world"}""")
        val original = manifestJson(files = filesJson(*files.toTypedArray()))
        val obj = Json.parseToJsonElement(original).jsonObject
        val reversedMap = LinkedHashMap<String, JsonElement>()
        obj.keys.reversed().forEach { key -> reversedMap[key] = obj.getValue(key) }
        val reversed = JsonObject(reversedMap)
        assertNotEquals(original, reversed.toString())

        val pkgA = writePackage(tempDir.resolve("a"), fileName = "a.air2plugin", manifest = original, files = files)
        val pkgB = writePackage(tempDir.resolve("b"), fileName = "b.air2plugin", manifest = reversed.toString(), files = files)

        val m = manager(tempDir)
        val infoA = m.inspect(pkgA)
        val infoB = m.inspect(pkgB)
        assertEquals(infoA.packageHash, infoB.packageHash)
        assertEquals(71, infoA.packageHash.length)

        val installed = m.install(pkgA)
        assertEquals(InstallRelation.Reinstall, m.inspect(pkgB).relation)
        assertEquals(installed, m.install(pkgB))
    }

    @Test
    fun `rejects missing bom and non zip packages`() {
        withTemp("pkg-basic") { tempDir ->
            val m = manager(tempDir)
            val pkgs = tempDir.resolve("pkgs")
            val noManifest = writeRawZip(
                pkgs.resolve("nom.air2plugin"),
                listOf("a.txt" to "x".toByteArray(StandardCharsets.UTF_8)),
            )
            expectPluginError(PluginErrors.MISSING_MANIFEST) { m.inspect(noManifest) }

            val bomBytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
                manifestJson().toByteArray(StandardCharsets.UTF_8)
            val bom = writePackage(pkgs, fileName = "bom.air2plugin", rawManifest = bomBytes)
            expectPluginError(PluginErrors.MANIFEST_ENCODING) { m.inspect(bom) }

            val notZip = pkgs.resolve("notzip.air2plugin")
            Files.createDirectories(pkgs)
            Files.writeString(notZip, "this is not a zip file", StandardCharsets.UTF_8)
            expectPluginError(PluginErrors.INVALID_PACKAGE) { m.inspect(notZip) }
            expectPluginError(PluginErrors.INVALID_PACKAGE) { m.inspect(pkgs.resolve("missing.air2plugin")) }

            val legacy = writePackage(
                pkgs,
                fileName = "legacy.air2plugin",
                manifest = manifestJson(),
                extraEntries = mapOf("AIR2SIG.json" to "{}".toByteArray(StandardCharsets.UTF_8)),
            )
            expectPluginError(PluginErrors.LEGACY_SIGNATURE) { m.inspect(legacy) }

            val nested = writeRawZip(
                pkgs.resolve("nested.air2plugin"),
                listOf(
                    "manifest.json" to manifestJson().toByteArray(StandardCharsets.UTF_8),
                    "sub/manifest.json" to manifestJson().toByteArray(StandardCharsets.UTF_8),
                ),
            )
            expectPluginError(PluginErrors.EXTRA_MANIFEST) { m.inspect(nested) }
        }
    }

    @Test
    fun `rejects unsafe archive entry paths`() = withTemp("pkg-paths") { tempDir ->
        val m = manager(tempDir)
        val manifestBytes = manifestJson().toByteArray(StandardCharsets.UTF_8)
        for ((index, badPath) in listOf("../evil.txt", "a\\b.txt", "con.txt", "/abs.txt").withIndex()) {
            val zip = writeRawZip(
                tempDir.resolve("pkgs/unsafe-$index.air2plugin"),
                listOf(
                    "manifest.json" to manifestBytes,
                    badPath to "x".toByteArray(StandardCharsets.UTF_8),
                ),
            )
            expectPluginError(PluginErrors.UNSAFE_PATH) { m.inspect(zip) }
        }
    }

    @Test
    fun `enforces declared file set and hashes`() = withTemp("pkg-files") { tempDir ->
        val m = manager(tempDir)
        val pkgs = tempDir.resolve("pkgs")
        val declared = manifestJson(id = "com.airdevs.demo", files = filesJson("a.txt" to "hello"))

        val extra = writePackage(
            pkgs,
            fileName = "extra.air2plugin",
            manifest = declared,
            files = listOf("a.txt" to "hello"),
            extraEntries = mapOf("extra.txt" to "x".toByteArray(StandardCharsets.UTF_8)),
        )
        expectPluginError(PluginErrors.FILE_SET_MISMATCH) { m.inspect(extra) }

        val missing = writePackage(
            pkgs,
            fileName = "missing.air2plugin",
            manifest = manifestJson(files = filesJson("a.txt" to "hello", "b.txt" to "world")),
            files = listOf("a.txt" to "hello"),
        )
        expectPluginError(PluginErrors.FILE_SET_MISMATCH) { m.inspect(missing) }

        val wrongContent = writePackage(pkgs, fileName = "content.air2plugin", manifest = declared, files = listOf("a.txt" to "world"))
        expectPluginError(PluginErrors.HASH_MISMATCH) { m.inspect(wrongContent) }

        val wrongSize = writePackage(pkgs, fileName = "size.air2plugin", manifest = declared, files = listOf("a.txt" to "hello!"))
        expectPluginError(PluginErrors.HASH_MISMATCH) { m.inspect(wrongSize) }

        val ok = writePackage(pkgs, fileName = "ok.air2plugin", manifest = declared, files = listOf("a.txt" to "hello"))
        assertEquals(InstallRelation.New, m.inspect(ok).relation)
        assertEquals("com.airdevs.demo", m.install(ok).id)
        assertTrue(Files.exists(tempDir.resolve("data/plugins/com.airdevs.demo/1.0.0/a.txt")))
    }
}
