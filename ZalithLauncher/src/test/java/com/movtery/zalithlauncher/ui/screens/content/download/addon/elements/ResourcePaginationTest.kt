package com.movtery.zalithlauncher.ui.screens.content.download.addon.elements

import org.junit.Assert.*
import org.junit.Test

class ResourcePaginationTest {
    @Test fun boundedNearbyPages() {
        assertEquals(listOf(1, 2), visibleResourcePages(1, 10))
        assertEquals(listOf(4, 5, 6), visibleResourcePages(5, 10))
        assertEquals(listOf(9, 10), visibleResourcePages(10, 10))
        assertEquals(listOf(1), visibleResourcePages(1, 0))
        assertEquals(listOf(Int.MAX_VALUE - 1, Int.MAX_VALUE), visibleResourcePages(Int.MAX_VALUE, Int.MAX_VALUE))
    }
    @Test fun invalidAndOverflowingOffsetsRejected() {
        assertEquals(0, resourcePageOffset(1, 20))
        assertEquals(40, resourcePageOffset(3, 20))
        assertNull(resourcePageOffset(0, 20))
        assertNull(resourcePageOffset(2, 0))
        assertNull(resourcePageOffset(Int.MAX_VALUE, 20))
    }
}
