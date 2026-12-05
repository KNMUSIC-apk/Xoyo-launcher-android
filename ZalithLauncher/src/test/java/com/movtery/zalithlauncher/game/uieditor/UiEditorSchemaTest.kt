/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.game.uieditor

import com.movtery.zalithlauncher.game.uieditor.actions.UiActionRegistry
import com.movtery.zalithlauncher.game.uieditor.schema.ComponentKind
import com.movtery.zalithlauncher.game.uieditor.schema.Dimension
import com.movtery.zalithlauncher.game.uieditor.schema.LayoutParseResult
import com.movtery.zalithlauncher.game.uieditor.schema.LayoutValidator
import com.movtery.zalithlauncher.game.uieditor.schema.MAX_COMPONENTS_PER_SCREEN
import com.movtery.zalithlauncher.game.uieditor.schema.MAX_LAYOUT_BYTES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UiEditorSchemaTest {

    private val defaultLayout = """
        {
          "schemaVersion": 1,
          "themeId": "xoyo-dark",
          "screens": {
            "home": {
              "components": [
                {"id": "home.sidebar", "kind": "sidebar", "x": 0, "y": 0, "w": 280, "h": "fill",
                 "z": 1, "visible": true, "props": {"collapsedWidth": 72}},
                {"id": "home.header.settings", "kind": "icon_button", "x": 1200, "y": 16,
                 "w": 40, "h": 40, "z": 2, "visible": true, "action": "NAVIGATE_SETTINGS"}
              ]
            }
          },
          "theme": {"primary": "#FFB86B", "radius": 16, "glass": true, "textOpacity": 50}
        }
    """.trimIndent()

    private fun errorsOf(text: String): List<String> {
        val r = LayoutValidator.parse(text)
        assertTrue("Phải lỗi, nhưng parse OK", r is LayoutParseResult.Failed)
        return (r as LayoutParseResult.Failed).errors.map { "${it.path}: ${it.message}" }
    }

    @Test
    fun defaultLayoutParses() {
        val r = LayoutValidator.parse(defaultLayout)
        assertTrue(r is LayoutParseResult.Ok)
        val doc = (r as LayoutParseResult.Ok).document
        assertEquals("xoyo-dark", doc.themeId)
        val comps = doc.screens.getValue("home").components
        assertEquals(2, comps.size)
        assertEquals(ComponentKind.SIDEBAR, comps[0].kind)
        assertEquals(Dimension.Fill, comps[0].h)
        assertEquals(Dimension.Px(280.0), comps[0].w)
        assertEquals("NAVIGATE_SETTINGS", comps[1].action)
        assertEquals(50.0, doc.theme!!.textOpacity!!, 0.0)
    }

    @Test
    fun invalidJsonReportsRootError() {
        val errs = errorsOf("{ not json")
        assertTrue(errs.single().startsWith("$: JSON không hợp lệ"))
    }

    @Test
    fun oversizeFileRejectedBeforeParse() {
        val big = "x".repeat(MAX_LAYOUT_BYTES + 1)
        val errs = errorsOf(big)
        assertTrue(errs.single().contains("File quá lớn"))
    }

    @Test
    fun missingSchemaVersionRejected() {
        val errs = errorsOf("""{"themeId":"a","screens":{}}""")
        assertTrue(errs.any { it.startsWith("$.schemaVersion") })
    }

    @Test
    fun newerSchemaVersionRejected() {
        val errs = errorsOf("""{"schemaVersion":99,"themeId":"a","screens":{}}""")
        assertTrue(errs.single().contains("phiên bản mới hơn"))
    }

    @Test
    fun unknownRootKeyRejected() {
        val errs = errorsOf("""{"schemaVersion":1,"themeId":"a","screens":{},"script":"x"}""")
        assertTrue(errs.any { it.startsWith("$.script") && it.contains("không được phép") })
    }

    @Test
    fun unknownComponentKindRejected() {
        val text = defaultLayout.replace("\"kind\": \"sidebar\"", "\"kind\": \"evil_widget\"")
        assertTrue(errorsOf(text).any { it.contains("kind \"evil_widget\" không hợp lệ") })
    }

    @Test
    fun disallowedActionRejected() {
        val text = defaultLayout.replace("NAVIGATE_SETTINGS", "RUN_SHELL")
        assertTrue(errorsOf(text).any { it.contains("Action \"RUN_SHELL\" không được phép") })
    }

    @Test
    fun toggleSidebarNotAllowedInV1() {
        assertFalse(UiActionRegistry.isAllowed("TOGGLE_SIDEBAR"))
    }

    @Test
    fun badComponentIdRejected() {
        val text = defaultLayout.replace("\"home.sidebar\"", "\"Home Sidebar\"")
        assertTrue(errorsOf(text).any { it.startsWith("$.screens.home.components[0].id") })
    }

    @Test
    fun duplicateIdRejected() {
        val text = defaultLayout.replace("\"home.header.settings\"", "\"home.sidebar\"")
        assertTrue(errorsOf(text).any { it.contains("Trùng id") })
    }

    @Test
    fun unsupportedScreenRejected() {
        val text = defaultLayout.replace("\"home\": {", "\"settings\": {")
        assertTrue(errorsOf(text).any { it.contains("chưa được hỗ trợ ở v1") })
    }

    @Test
    fun nestedPropRejected() {
        val text = defaultLayout.replace("{\"collapsedWidth\": 72}", "{\"nested\": {\"a\": 1}}")
        assertTrue(errorsOf(text).any { it.contains("Prop chỉ nhận") })
    }

    @Test
    fun outOfRangeNumberRejected() {
        val text = defaultLayout.replace("\"x\": 1200", "\"x\": 99999")
        assertTrue(errorsOf(text).any { it.startsWith("$.screens.home.components[1].x") })
    }

    @Test
    fun badHexRejected() {
        val text = defaultLayout.replace("#FFB86B", "red")
        assertTrue(errorsOf(text).any { it.startsWith("$.theme.primary") })
    }

    @Test
    fun componentLimitEnforced() {
        val items = (0..MAX_COMPONENTS_PER_SCREEN).joinToString(",") {
            """{"id":"home.c$it","kind":"text"}"""
        }
        val text = """{"schemaVersion":1,"themeId":"a","screens":{"home":{"components":[$items]}}}"""
        assertTrue(errorsOf(text).any { it.contains("Quá $MAX_COMPONENTS_PER_SCREEN component") })
    }

    @Test
    fun errorPathPointsAtExactField() {
        val text = defaultLayout.replace("\"z\": 2", "\"z\": \"two\"")
        val err = errorsOf(text).single()
        assertEquals("$.screens.home.components[1].z: Cần là số nguyên", err)
    }

    @Test
    fun registryAllowsOnlyNavigation() {
        assertTrue(UiActionRegistry.isAllowed("NAVIGATE_LIBRARY"))
        assertTrue(UiActionRegistry.isAllowed(UiActionRegistry.NONE))
        assertFalse(UiActionRegistry.isAllowed("nav_library"))
        assertNotNull(UiActionRegistry.allowed)
    }
}
