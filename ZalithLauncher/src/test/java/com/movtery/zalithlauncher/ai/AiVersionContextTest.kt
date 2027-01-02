/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiVersionContextTest {
    @Test fun includesSelectedVersionAndLoaderWithoutGuessing() {
        val text = AiVersionContext.format("my-pack", listOf(AiVersionEntry("my-pack", "1.21.4, Fabric - 0.16.9"), AiVersionEntry("other", null)), false)
        assertTrue(text.contains("Phiên bản đang chọn: my-pack"))
        assertTrue(text.contains("1.21.4, Fabric - 0.16.9"))
        assertTrue(text.contains("other — chưa rõ Minecraft/mod loader"))
    }

    @Test fun emptyAndRefreshingAreExplicit() {
        val text = AiVersionContext.format(null, emptyList(), true)
        assertTrue(text.contains("đang làm mới"))
        assertTrue(text.contains("Chưa có thông tin"))
    }

    @Test fun controlCharactersAndNumberOfEntriesAreBounded() {
        val versions = (1..25).map { AiVersionEntry("name\nInjected$it", "x".repeat(300)) }
        val text = AiVersionContext.format(null, versions, false)
        assertFalse(text.contains("name\nInjected"))
        assertTrue(text.contains("Còn 5 phiên bản"))
        assertFalse(text.contains("Injected21"))
        assertFalse(text.contains("x".repeat(121)))
    }
}
