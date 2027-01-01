package dev.airdevs.air2.core.plugin

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PluginPermissionsTest {
    @Test
    fun `catalog has 24 unique permissions and known risk rules`() {
        assertEquals(24, PluginPermissions.all.size)
        assertEquals(24, PluginPermissions.all.map { it.id }.distinct().size)
        assertEquals(24, PluginPermissions.byId.size)
        assertTrue(
            PluginPermissions.all.all {
                it.allowedOperations.isNotEmpty() && it.boundary.isNotBlank() && it.harmScenarios.isNotEmpty()
            },
        )
        assertEquals(7, PluginPermissions.hardRejectRules.size)
        assertEquals(7, PluginPermissions.warningRules.size)
        assertTrue(PluginPermissions.hardRejectRules.all { it.hardReject })
        assertTrue(PluginPermissions.warningRules.none { it.hardReject })

        val ruleIds = (PluginPermissions.hardRejectRules + PluginPermissions.warningRules).flatMap { it.allOf + it.anyOf }
        val unknown = ruleIds.filterNot { PluginPermissions.isKnown(it) }
        assertTrue(unknown.isEmpty(), "规则引用了未知权限：$unknown")
    }

    @Test
    fun `json plugins only request declaration permissions and layers follow permissions`() {
        assertEquals(5, PluginPermissions.jsonPluginIds.size)
        assertTrue(PluginPermissions.jsonPluginIds.all { PluginPermissions.isKnown(it) })
        assertTrue(PluginPermissions.jsonPluginIds.none { PluginPermissions.isCritical(it) })

        assertEquals(PluginLayer.L0, PluginPermissions.layerFor(emptyList()))
        assertEquals(PluginLayer.L0, PluginPermissions.layerFor(listOf("version.decorate")))
        assertEquals(PluginLayer.L1, PluginPermissions.layerFor(listOf("ui.contribute")))
        assertEquals(PluginLayer.L2, PluginPermissions.layerFor(listOf("ui.contribute", "ui.override")))
        assertEquals(PluginLayer.L2, PluginPermissions.layerFor(listOf("ui.override")))
    }

    @Test
    fun `grouped catalog covers every permission in declaration order`() {
        val groups = PluginPermissions.grouped()
        assertEquals(PluginPermissions.all.map { it.group }.distinct(), groups.map { it.first })
        assertEquals(PluginPermissions.all.map { it.id }, groups.flatMap { it.second }.map { it.id })
    }

    @Test
    fun `milestone mapping covers every permission`() {
        val byMilestone = PluginPermissions.all.groupBy { it.milestone }
        assertEquals(
            setOf(PluginMilestone.D1, PluginMilestone.D2, PluginMilestone.D3, PluginMilestone.D4),
            byMilestone.keys,
        )
        assertTrue(byMilestone[PluginMilestone.D0] == null)
        assertEquals(
            setOf("version.decorate", "version.filter", "ui.contribute", "ui.override"),
            byMilestone.getValue(PluginMilestone.D1).map { it.id }.toSet(),
        )
        assertEquals(
            setOf("files.game.read", "files.game.write.config", "files.game.write.content", "files.export", "version.patch", "network.http", "download.source", "download.fetch"),
            byMilestone.getValue(PluginMilestone.D3).map { it.id }.toSet(),
        )
        assertEquals(
            setOf("native.module", "ui.web"),
            byMilestone.getValue(PluginMilestone.D4).map { it.id }.toSet(),
        )
    }
}
