package dev.airdevs.air2.core.plugin

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PluginManifestTest {
    private val settingsUi = """
        {
          "priority": 10,
          "slots": [
            {"slot":"settings.section","component":"switch.toggle","id":"auto_fix","label":{"text":"自动修复"},"action":"toggle_auto_fix"}
          ],
          "theme": {"tokens": {"color.primary": "#112233", "shape.corner": "12"}},
          "pages": [
            {
              "id": "home_panel",
              "slot": "settings.page",
              "title": {"text": "示例设置"},
              "mode": "static",
              "root": {
                "component": "column",
                "children": [
                  {"component": "text.label","label":{"text":"你好"}},
                  {"component":"button.primary","label":{"text":"点我"},"action":"run"}
                ]
              }
            }
          ]
        }
    """.trimIndent()

    private fun jsManifest(permissions: String, extraTop: String = "", id: String = "com.airdevs.jsplugin"): String =
        manifestJson(
            id = id,
            type = "js",
            permissions = permissions,
            files = filesJson("main.js" to "console.log(1)"),
            entry = "main.js",
            extraTop = extraTop,
        )

    @Test
    fun `parses valid v3 declaration manifest with desktop slots pages and theme`() {
        val manifest = PluginManifestParser.parse(
            manifestJson(
                id = "com.airdevs.settings",
                permissions = """["version.decorate","ui.contribute"]""",
                ui = settingsUi,
                contributes = """{"versionDecorate":{"titleTemplate":"%s · 已装饰","subtitleTemplate":"本地","badge":{"text":"推荐"}}}""",
            ),
        )
        assertEquals(3, manifest.formatVersion)
        assertEquals("com.airdevs.settings", manifest.id)
        assertEquals(PluginType.Json, manifest.type)
        assertEquals(PluginLayer.L1, manifest.layer)
        assertEquals(listOf("desktop"), manifest.platforms)
        assertEquals(1, manifest.ui.slots.size)
        assertEquals("settings.section", manifest.ui.slots[0].slot)
        assertEquals("toggle_auto_fix", manifest.ui.slots[0].action?.id)
        assertEquals(2, manifest.ui.theme?.tokens?.size)
        assertEquals(1, manifest.ui.pages.size)
        assertEquals("settings.page", manifest.ui.pages[0].slot)
        assertEquals("示例设置", manifest.ui.pages[0].title.display())
        assertNotNull(manifest.ui.pages[0].root)
        assertEquals("%s · 已装饰", manifest.contributes.versionDecorate?.titleTemplate)
        assertTrue(manifest.warnings.isEmpty())
        assertTrue(manifest.criticalPermissions.isEmpty())
    }

    @Test
    fun `parses valid v3 js plugin with desktop slot overrides and data contributions`() {
        val files = filesJson("main.js" to "console.log('hi')", "data.json" to "{}")
        val manifest = PluginManifestParser.parse(
            manifestJson(
                id = "com.airdevs.jsdemo",
                type = "js",
                permissions = """["version.decorate","download.source","version.filter","ui.contribute","ui.override"]""",
                files = files,
                entry = "main.js",
                ui = """{"slots":[{"slot":"nav.rail.action","component":"button.primary","id":"demo_btn","label":{"text":"演示"},"action":"open_demo"}],"overrides":[{"target":"downloads.page","mode":"hide"}]}""",
                contributes = """{"versionDecorate":{"titleTemplate":"%s · 已装饰","badge":{"text":"推荐"}},"downloadSources":[{"name":"示例镜像","urlTemplate":"https://mirror.example.com/{path}","priority":20}],"versionFilter":{"hidePatterns":["*-snapshot"],"pinPatterns":["1.21.1"]}}""",
            ),
        )
        assertEquals(PluginType.Js, manifest.type)
        assertEquals(PluginLayer.L2, manifest.layer)
        assertEquals("main.js", manifest.entry)
        assertEquals("nav.rail.action", manifest.ui.slots[0].slot)
        assertEquals("downloads.page", manifest.ui.overrides[0].target)
        assertEquals("hide", manifest.ui.overrides[0].mode)
        assertEquals(20, manifest.contributes.downloadSources[0].priority)
        assertEquals(listOf("*-snapshot"), manifest.contributes.versionFilter?.hidePatterns)
        assertEquals(listOf("1.21.1"), manifest.contributes.versionFilter?.pinPatterns)
        assertTrue(manifest.requires("ui.override"))
    }

    @Test
    fun `parses v2 baseline slots but rejects v2 pages overrides and native`() {
        val v2 = manifestJson(
            formatVersion = 2,
            permissions = """["ui.contribute"]""",
            ui = """{"slots":[{"slot":"home.card.badge","component":"text.label","label":{"text":"Hi"}}]}""",
        )
        val parsed = PluginManifestParser.parse(v2)
        assertEquals(2, parsed.formatVersion)
        assertEquals("home.card.badge", parsed.ui.slots[0].slot)

        val v2Pages = manifestJson(
            formatVersion = 2,
            permissions = """["ui.contribute"]""",
            ui = """{"pages":[{"id":"p","slot":"home.page","title":{"text":"P"},"mode":"static","root":{"component":"text.label","label":{"text":"x"}}}]}""",
        )
        expectPluginError(PluginErrors.INVALID_MANIFEST) { PluginManifestParser.parse(v2Pages) }

        val v2Overrides = manifestJson(
            formatVersion = 2,
            permissions = """["ui.override"]""",
            ui = """{"overrides":[{"target":"home.card","mode":"hide"}]}""",
        )
        expectPluginError(PluginErrors.INVALID_MANIFEST) { PluginManifestParser.parse(v2Overrides) }

        val v2NativeFiles = manifestJson(
            formatVersion = 2,
            type = "js",
            permissions = """["native.module"]""",
            files = filesJson("main.js" to "x", "native/ios/libdemo.dylib" to "bin"),
            entry = "main.js",
            extraTop = """"native":{"ios":"native/ios/libdemo.dylib"}""",
        )
        expectPluginError(PluginErrors.INVALID_MANIFEST) { PluginManifestParser.parse(v2NativeFiles) }
    }

    @Test
    fun `rejects unsupported platform and host requirement mismatches`() {
        val iosOnly = manifestJson(platforms = """["ios"]""")
        expectPluginError(PluginErrors.PLATFORM) { PluginManifestParser.parse(iosOnly) }
        // 注册表重载时只信已安装记录，不做宿主匹配
        val lenient = PluginManifestParser.parse(iosOnly, strictHost = false)
        assertEquals(listOf("ios"), lenient.platforms)

        expectPluginError(PluginErrors.PLATFORM) { PluginManifestParser.parse(manifestJson(platforms = """["web"]""")) }
        expectPluginError(PluginErrors.API_VERSION) {
            PluginManifestParser.parse(manifestJson(air2 = """{"host":{"apiVersion":2}}"""))
        }
        expectPluginError(PluginErrors.HOST_VERSION) {
            PluginManifestParser.parse(manifestJson(air2 = """{"host":{"apiVersion":1,"minHostVersion":"9.0.0"}}"""))
        }
        expectPluginError(PluginErrors.HOST_VERSION) {
            PluginManifestParser.parse(manifestJson(air2 = """{"host":{"apiVersion":1,"maxHostVersion":"0.0.1"}}"""))
        }
        expectPluginError(PluginErrors.INVALID_MANIFEST) {
            PluginManifestParser.parse(manifestJson(air2 = """{"host":{"apiVersion":1,"minHostVersion":"2.0.0","maxHostVersion":"1.0.0"}}"""))
        }
    }

    @Test
    fun `rejects unknown permissions and format versions`() {
        expectPluginError(PluginErrors.UNKNOWN_PERMISSION) {
            PluginManifestParser.parse(jsManifest("""["launch.teleport"]"""))
        }
        expectPluginError(PluginErrors.FORMAT_VERSION) {
            PluginManifestParser.parse(manifestJson(formatVersion = 1))
        }
        expectPluginError(PluginErrors.FORMAT_VERSION) {
            PluginManifestParser.parse(manifestJson(formatVersion = 4))
        }
        expectPluginError(PluginErrors.TYPE_UNSUPPORTED) {
            PluginManifestParser.parse(manifestJson(type = "python"))
        }
        expectPluginError(PluginErrors.INVALID_MANIFEST) {
            PluginManifestParser.parse(jsManifest("""[1]"""))
        }
        expectPluginError(PluginErrors.INVALID_MANIFEST) {
            PluginManifestParser.parse(jsManifest("""["launch.args","launch.args"]"""))
        }
    }

    @Test
    fun `json plugin can only request declaration permissions`() {
        expectPluginError(PluginErrors.PERMISSION_NOT_ALLOWED) {
            PluginManifestParser.parse(manifestJson(type = "json", permissions = """["launch.args"]"""))
        }
        expectPluginError(PluginErrors.PERMISSION_NOT_ALLOWED) {
            PluginManifestParser.parse(manifestJson(type = "json", permissions = """["instance.guard"]"""))
        }
        val ok = PluginManifestParser.parse(
            manifestJson(type = "json", permissions = """["version.decorate","download.source","version.filter","ui.contribute","ui.override"]"""),
        )
        assertEquals(PluginLayer.L2, ok.layer)
    }

    @Test
    fun `rejects hard reject permission combos and surfaces warnings`() {
        expectPluginError(PluginErrors.PERMISSION_COMBO) {
            PluginManifestParser.parse(jsManifest("""["launch.args","java.agent"]"""))
        }
        expectPluginError(PluginErrors.PERMISSION_COMBO) {
            PluginManifestParser.parse(jsManifest("""["launch.args","launch.classpath"]"""))
        }
        expectPluginError(PluginErrors.PERMISSION_COMBO) {
            PluginManifestParser.parse(jsManifest("""["launch.args","launch.env.code"]"""))
        }
        expectPluginError(PluginErrors.PERMISSION_COMBO) {
            PluginManifestParser.parse(jsManifest("""["launch.gameArgs","launch.args"]"""))
        }
        expectPluginError(PluginErrors.PERMISSION_COMBO) {
            PluginManifestParser.parse(jsManifest("""["version.patch","download.source"]"""))
        }
        expectPluginError(PluginErrors.PERMISSION_COMBO) {
            PluginManifestParser.parse(jsManifest("""["ui.web","native.module"]"""))
        }

        val warned = PluginManifestParser.parse(jsManifest("""["files.game.read","network.http"]"""))
        assertEquals(1, warned.warnings.size)
        assertTrue(warned.warnings[0].contains("发送"))
        val agent = PluginManifestParser.parse(jsManifest("""["java.agent"]"""))
        assertTrue(agent.warnings.any { it.contains("java.agent") })
        assertEquals(PluginLayer.L0, agent.layer)
    }

    @Test
    fun `requires matching permission for ui and data contributions`() {
        val slot = """{"slots":[{"slot":"settings.section","component":"switch.toggle","label":{"text":"x"}}]}"""
        expectPluginError(PluginErrors.PERMISSION_REQUIRED) {
            PluginManifestParser.parse(manifestJson(permissions = "[]", ui = slot))
        }
        expectPluginError(PluginErrors.PERMISSION_REQUIRED) {
            PluginManifestParser.parse(
                manifestJson(permissions = """["ui.contribute"]""", ui = """{"overrides":[{"target":"settings","mode":"hide"}]}"""),
            )
        }
        val overrideOk = PluginManifestParser.parse(
            manifestJson(permissions = """["ui.override"]""", ui = """{"overrides":[{"target":"settings","mode":"hide"}]}"""),
        )
        assertEquals("settings", overrideOk.ui.overrides[0].target)

        expectPluginError(PluginErrors.PERMISSION_REQUIRED) {
            PluginManifestParser.parse(
                manifestJson(
                    permissions = """["ui.contribute"]""",
                    ui = """{"pages":[{"id":"vl","slot":"versions.list.page","title":{"text":"版本"},"mode":"static","root":{"component":"text.label","label":{"text":"x"}}}]}""",
                ),
            )
        }
        expectPluginError(PluginErrors.PERMISSION_REQUIRED) {
            PluginManifestParser.parse(
                manifestJson(permissions = "[]", contributes = """{"versionDecorate":{"titleTemplate":"%s"}}"""),
            )
        }
        expectPluginError(PluginErrors.PERMISSION_REQUIRED) {
            PluginManifestParser.parse(
                manifestJson(permissions = "[]", contributes = """{"downloadSources":[{"name":"镜像","urlTemplate":"https://example.com/{path}"}]}"""),
            )
        }
        expectPluginError(PluginErrors.PERMISSION_REQUIRED) {
            PluginManifestParser.parse(
                manifestJson(permissions = "[]", contributes = """{"versionFilter":{"hidePatterns":["x"]}}"""),
            )
        }
    }

    @Test
    fun `validates id version entry and unknown fields`() {
        expectPluginError(PluginErrors.INVALID_MANIFEST) { PluginManifestParser.parse(manifestJson(id = "Bad_ID")) }
        expectPluginError(PluginErrors.INVALID_MANIFEST) { PluginManifestParser.parse(manifestJson(id = "ab")) }
        expectPluginError(PluginErrors.INVALID_MANIFEST) { PluginManifestParser.parse(manifestJson(id = "con.plugin")) }
        expectPluginError(PluginErrors.INVALID_MANIFEST) { PluginManifestParser.parse(manifestJson(id = "aux.tools")) }
        expectPluginError(PluginErrors.INVALID_MANIFEST) { PluginManifestParser.parse(manifestJson(version = "1.0")) }
        expectPluginError(PluginErrors.INVALID_MANIFEST) { PluginManifestParser.parse(manifestJson(extraTop = """"unknown":1""")) }
        expectPluginError(PluginErrors.INVALID_MANIFEST) {
            PluginManifestParser.parse(manifestJson(type = "js", files = filesJson("main.js" to "x")))
        }
        expectPluginError(PluginErrors.INVALID_MANIFEST) {
            PluginManifestParser.parse(manifestJson(type = "js", entry = "main.js", files = "[]"))
        }
        expectPluginError(PluginErrors.INVALID_MANIFEST) {
            PluginManifestParser.parse(manifestJson(type = "json", entry = "main.js", files = filesJson("main.js" to "x")))
        }
    }

    @Test
    fun `validates v3 page model node vocabulary and bindings`() {
        val badComponent = manifestJson(
            permissions = """["ui.contribute"]""",
            ui = """{"pages":[{"id":"p","slot":"home.page","title":{"text":"P"},"mode":"static","root":{"component":"webview.unsafe","label":{"text":"x"}}}]}""",
        )
        expectPluginError(PluginErrors.INVALID_MANIFEST) { PluginManifestParser.parse(badComponent) }

        val jsonDynamic = manifestJson(
            type = "json",
            permissions = """["ui.contribute"]""",
            ui = """{"pages":[{"id":"p","slot":"home.page","title":{"text":"P"},"mode":"dynamic"}]}""",
        )
        expectPluginError(PluginErrors.INVALID_MANIFEST) { PluginManifestParser.parse(jsonDynamic) }

        val staticSourceMissing = manifestJson(
            permissions = """["ui.contribute"]""",
            ui = """{"pages":[{"id":"p","slot":"home.page","title":{"text":"P"},"mode":"static","source":"pages/p.json"}]}""",
        )
        expectPluginError(PluginErrors.INVALID_MANIFEST) { PluginManifestParser.parse(staticSourceMissing) }

        val staticSource = manifestJson(
            permissions = """["ui.contribute"]""",
            files = filesJson("pages/p.json" to "{}"),
            ui = """{"pages":[{"id":"p","slot":"home.page","title":{"text":"P"},"mode":"static","source":"pages/p.json"}]}""",
        )
        assertEquals("pages/p.json", PluginManifestParser.parse(staticSource).ui.pages[0].source)

        val badOverride = manifestJson(
            permissions = """["ui.override"]""",
            ui = """{"overrides":[{"target":"launch.overlay","mode":"hide"}]}""",
        )
        expectPluginError(PluginErrors.INVALID_MANIFEST) { PluginManifestParser.parse(badOverride) }

        val badTarget = manifestJson(
            permissions = """["ui.override"]""",
            ui = """{"overrides":[{"target":"plugin.manager","mode":"hide"}]}""",
        )
        expectPluginError(PluginErrors.INVALID_MANIFEST) { PluginManifestParser.parse(badTarget) }
    }

    @Test
    fun `rejects native declaration at D0 after structural validation`() {
        val nativeManifest = manifestJson(
            type = "js",
            permissions = """["native.module"]""",
            files = filesJson("main.js" to "x", "native/desktop/libdemo.so" to "bin"),
            entry = "main.js",
            extraTop = """"native":{"desktop":"native/desktop/libdemo.so"}""",
        )
        expectPluginError(PluginErrors.NATIVE_UNSUPPORTED) { PluginManifestParser.parse(nativeManifest) }

        val nativeWithoutPermission = manifestJson(
            type = "js",
            permissions = "[]",
            files = filesJson("main.js" to "x", "native/desktop/libdemo.so" to "bin"),
            entry = "main.js",
            extraTop = """"native":{"desktop":"native/desktop/libdemo.so"}""",
        )
        expectPluginError(PluginErrors.PERMISSION_REQUIRED) { PluginManifestParser.parse(nativeWithoutPermission) }

        val strayNative = manifestJson(
            type = "js",
            permissions = "[]",
            files = filesJson("main.js" to "x", "native/desktop/libdemo.so" to "bin"),
            entry = "main.js",
        )
        expectPluginError(PluginErrors.INVALID_MANIFEST) { PluginManifestParser.parse(strayNative) }
    }

    @Test
    fun `validates locales and files entries`() {
        val localeOk = manifestJson(
            files = filesJson("locales/en.json" to "{}"),
            extraTop = """"locales":{"en":"locales/en.json"}""",
        )
        assertEquals("locales/en.json", PluginManifestParser.parse(localeOk).locales["en"])

        val localeMissing = manifestJson(extraTop = """"locales":{"en":"locales/en.json"}""")
        expectPluginError(PluginErrors.INVALID_MANIFEST) { PluginManifestParser.parse(localeMissing) }

        val badLocaleTag = manifestJson(
            files = filesJson("locales/en.json" to "{}"),
            extraTop = """"locales":{"english":"locales/en.json"}""",
        )
        expectPluginError(PluginErrors.INVALID_MANIFEST) { PluginManifestParser.parse(badLocaleTag) }

        // 直接构造含 AIR2SIG.json 的 files 清单
        val rawLegacy = """{"formatVersion":3,"id":"com.airdevs.legacy","name":"旧签名","version":"1.0.0","type":"json","author":{"name":"T"},"air2":{"host":{"apiVersion":1}},"platforms":["desktop"],"files":[{"path":"AIR2SIG.json","sha256":"${"0".repeat(64)}","size":0}]}"""
        expectPluginError(PluginErrors.LEGACY_SIGNATURE) { PluginManifestParser.parse(rawLegacy) }

        val rawBadSha = """{"formatVersion":3,"id":"com.airdevs.sha","name":"坏哈希","version":"1.0.0","type":"json","author":{"name":"T"},"air2":{"host":{"apiVersion":1}},"platforms":["desktop"],"files":[{"path":"a.txt","sha256":"ABC","size":1}]}"""
        expectPluginError(PluginErrors.INVALID_MANIFEST) { PluginManifestParser.parse(rawBadSha) }
    }

    @Test
    fun `semver parser handles constraints and prerelease ordering`() {
        assertTrue(PluginSemverParser.satisfies("1.2.3", "^1.0.0"))
        assertFalse(PluginSemverParser.satisfies("2.0.0", "^1.0.0"))
        assertTrue(PluginSemverParser.satisfies("1.2.3", "~1.2.0"))
        assertFalse(PluginSemverParser.satisfies("1.3.0", "~1.2.0"))
        assertTrue(PluginSemverParser.satisfies("1.2.3", ">=1.0.0"))
        assertFalse(PluginSemverParser.satisfies("0.9.9", ">=1.0.0"))
        assertTrue(PluginSemverParser.satisfies("1.2.3", "1.2.3"))
        assertTrue(PluginSemverParser.satisfies("0.2.1", "^0.2.0"))
        assertFalse(PluginSemverParser.satisfies("0.3.0", "^0.2.0"))
        assertFalse(PluginSemverParser.satisfies("1.2.3", ">=1.0.0 <2.0.0"))
        assertFalse(PluginSemverParser.satisfies("bad", "^1.0.0"))
        val stable = PluginSemverParser.parse("1.0.0")!!
        val beta = PluginSemverParser.parse("1.0.0-beta.1")!!
        assertTrue(stable > beta)
    }

    @Test
    fun `paths reject traversal backslash reserved names and hidden manifest paths`() {
        assertNotNull(PluginPaths.invalidReason("../evil.txt"))
        assertNotNull(PluginPaths.invalidReason("a/../b.json"))
        assertNotNull(PluginPaths.invalidReason("a\\b.txt"))
        assertNotNull(PluginPaths.invalidReason("a//b.json"))
        assertNotNull(PluginPaths.invalidReason("C:/x.txt"))
        assertNotNull(PluginPaths.invalidReason("con.txt"))
        assertNotNull(PluginPaths.invalidReason("dir/nul.json"))
        assertNotNull(PluginPaths.invalidReason("trailing./a.txt"))
        assertTrue(PluginPaths.isSafe("pages/panel.json"))
        assertFalse(PluginPaths.isSafeManifestPath(".hidden.json"))
        assertFalse(PluginPaths.isSafeManifestPath("a..b.json"))
        assertTrue(PluginPaths.isReservedName("con.plugin"))
        assertFalse(PluginPaths.isReservedName("com.airdevs.plugin"))
    }
}
