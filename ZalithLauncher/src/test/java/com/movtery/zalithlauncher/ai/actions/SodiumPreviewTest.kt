/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ai.actions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SodiumPreviewTest {
    private fun candidate(id: String = "id", game: String = "1.21.4", loader: String = "fabric") = SodiumCandidate(
        id = id, name = "v1", gameVersions = listOf(game), loaders = listOf(loader),
        status = "listed", release = true, published = "2025-01-01T00:00:00Z",
        fileName = "sodium.jar", fileSize = 100, sha512 = "a".repeat(128), dependencies = emptyList()
    )

    @Test fun selectsNewestExactCompatibleStableVersion() {
        val older = candidate(id = "old")
        val newer = candidate(id = "new").copy(published = "2025-02-01T00:00:00Z")
        val unrelated = candidate(id = "wrong", loader = "neoforge").copy(published = "2025-03-01T00:00:00Z")
        assertEquals("new", SodiumPreview.select("1.21.4", "fabric", listOf(older, newer, unrelated))?.id)
    }

    @Test fun refusesMissingHashSizeAndUnstableOrUnlisted() {
        val item = candidate()
        val variants = listOf(item.copy(sha512 = "bad"), item.copy(fileSize = 0), item.copy(release = false), item.copy(status = "unlisted"))
        assertNull(SodiumPreview.select("1.21.4", "fabric", variants))
    }

    @Test fun refusesUnknownGameLoaderOrDifferentGameVersion() {
        val items = listOf(candidate())
        assertNull(SodiumPreview.select("", "fabric", items))
        assertNull(SodiumPreview.select("1.21.4", "forge", items))
        assertNull(SodiumPreview.select("1.20.1", "fabric", items))
    }
}
