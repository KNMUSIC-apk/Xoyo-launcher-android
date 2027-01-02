package com.movtery.zalithlauncher.ai.actions

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

class ModrinthVerifiedDownloadTest {
    @get:Rule val folder = TemporaryFolder()
    private val bytes = "synthetic".toByteArray()
    private val hash = MessageDigest.getInstance("SHA-512").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 0xff) }
    private val item = ModrinthPlanCandidate("AbCd1234", "ZyXw9876", "1", listOf("1.20.1"), listOf("fabric"), "listed", true,
        "2025-01-01", "my mod.jar", bytes.size.toLong(), hash, emptyList(), "https://cdn.modrinth.com/data/AbCd1234/versions/ZyXw9876/my%20mod.jar")

    @Test fun strictUrlMustMatchApprovedProjectVersionAndFile() {
        assertNotNull(ModrinthVerifiedDownload.validatedUrl(item))
        val bad = listOf(
            "http://cdn.modrinth.com/data/AbCd1234/versions/ZyXw9876/my%20mod.jar",
            "https://cdn.modrinth.com.evil.test/data/AbCd1234/versions/ZyXw9876/my%20mod.jar",
            "https://user@cdn.modrinth.com/data/AbCd1234/versions/ZyXw9876/my%20mod.jar",
            "https://cdn.modrinth.com/data/AbCd1234/versions/ZyXw9876/other.jar",
            "https://cdn.modrinth.com/data/AbCd1234/versions/ZyXw9876/my%20mod.jar?redirect=x",
            "https://cdn.modrinth.com/data/AbCd1234/versions/ZyXw9876/my%20mod.jar#fragment"
        )
        bad.forEach { assertNull(ModrinthVerifiedDownload.validatedUrl(item.copy(downloadUrl = it))) }
        assertNull(ModrinthVerifiedDownload.validatedUrl(item.copy(fileName = "../mod.jar")))
    }

    private class Fake(url: URL, private val code: Int, private val payload: ByteArray) : HttpURLConnection(url) {
        var disconnected = false
        override fun connect() {}
        override fun disconnect() { disconnected = true }
        override fun usingProxy() = false
        override fun getResponseCode() = code
        override fun getContentLengthLong() = payload.size.toLong()
        override fun getInputStream() = ByteArrayInputStream(payload)
    }

    @Test fun verifiesBytesWithoutFollowingRedirects() {
        val dir = folder.newFolder()
        lateinit var connection: Fake
        val result = ModrinthVerifiedDownload.download(item, dir, {}, { Fake(it, 200, bytes).also { c -> connection = c } })
        assertArrayEquals(bytes, result.readBytes())
        assertFalse(connection.instanceFollowRedirects)
        assertTrue(connection.disconnected)
        result.delete()
        try {
            ModrinthVerifiedDownload.download(item, dir, {}, { Fake(it, 302, bytes).also { c -> connection = c } })
            fail("redirect must be rejected")
        } catch (_: java.io.IOException) { }
        assertTrue(connection.disconnected)
        assertTrue(dir.listFiles()!!.isEmpty())
    }

    @Test fun rejectsCorruptFileAndDeletesStaging() {
        val dir = folder.newFolder()
        try {
            ModrinthVerifiedDownload.download(item, dir, {}, { Fake(it, 200, ByteArray(bytes.size)) })
            fail("hash mismatch must fail")
        } catch (_: VerifiedModStager.VerificationException) { }
        assertTrue(dir.listFiles()!!.isEmpty())
    }
}
