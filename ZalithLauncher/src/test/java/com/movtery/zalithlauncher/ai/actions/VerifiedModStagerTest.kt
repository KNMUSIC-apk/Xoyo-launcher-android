package com.movtery.zalithlauncher.ai.actions

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import java.util.concurrent.CancellationException

class VerifiedModStagerTest {
    @get:Rule val folder = TemporaryFolder()
    private val content = "synthetic mod bytes".toByteArray()
    private fun hash(data: ByteArray) = MessageDigest.getInstance("SHA-512").digest(data)
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }

    @Test fun validBytesProduceUniqueVerifiedFiles() {
        val dir = folder.newFolder()
        val a = VerifiedModStager.stage(dir, content.size.toLong(), hash(content).uppercase(), { ByteArrayInputStream(content) })
        val b = VerifiedModStager.stage(dir, content.size.toLong(), hash(content), { ByteArrayInputStream(content) })
        assertNotEquals(a, b)
        assertArrayEquals(content, a.readBytes())
        assertArrayEquals(content, b.readBytes())
    }

    @Test fun wrongHashOrSizeRemovesPartialFile() {
        val dir = folder.newFolder()
        for ((size, digest) in listOf(content.size.toLong() to "0".repeat(128), 1L to hash(content), 100L to hash(content))) {
            try {
                VerifiedModStager.stage(dir, size, digest, { ByteArrayInputStream(content) })
                fail("must reject corrupt content")
            } catch (_: VerifiedModStager.VerificationException) { }
            assertTrue(dir.listFiles()!!.isEmpty())
        }
    }

    @Test fun cancellationAndIoFailureRemovePartialFile() {
        val dir = folder.newFolder()
        var checks = 0
        try {
            VerifiedModStager.stage(dir, content.size.toLong(), hash(content), { ByteArrayInputStream(content) }) {
                if (++checks == 2) throw CancellationException()
            }
            fail("must cancel")
        } catch (_: CancellationException) { }
        assertTrue(dir.listFiles()!!.isEmpty())
        try {
            VerifiedModStager.stage(dir, content.size.toLong(), hash(content), { throw java.io.IOException("test") })
            fail("must report I/O failure")
        } catch (_: java.io.IOException) { }
        assertTrue(dir.listFiles()!!.isEmpty())
    }

    @Test fun invalidMetadataCannotCreateFile() {
        val dir = folder.newFolder()
        try { VerifiedModStager.stage(dir, 0, "x", { ByteArrayInputStream(content) }); fail() }
        catch (_: IllegalArgumentException) { }
        assertTrue(dir.listFiles()!!.isEmpty())
    }
}
