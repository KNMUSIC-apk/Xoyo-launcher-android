/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ai.actions

import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/**
 * Writes untrusted bytes only to a new, app-private staging file. The caller owns the
 * verified result and must delete it when the plan is cancelled or completed. This is
 * not an installer: the game directory is never opened or modified here.
 */
internal object VerifiedModStager {
    private const val MAX_BYTES = 512L * 1024 * 1024
    private val sha512 = Regex("[0-9a-fA-F]{128}")

    class VerificationException(message: String) : Exception(message)

    fun stage(
        stagingDir: File,
        expectedSize: Long,
        expectedSha512: String,
        open: () -> InputStream,
        checkCancelled: () -> Unit = {},
    ): File {
        require(expectedSize in 1..MAX_BYTES) { "Invalid expected size" }
        require(sha512.matches(expectedSha512)) { "Invalid SHA-512" }
        require(stagingDir.isDirectory) { "Staging directory must already exist" }
        checkCancelled()
        val temp = File.createTempFile("xoyo-mod-", ".part", stagingDir)
        var verified = false
        try {
            val digest = MessageDigest.getInstance("SHA-512")
            var count = 0L
            open().use { input ->
                temp.outputStream().buffered().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        checkCancelled()
                        val read = input.read(buffer)
                        if (read == -1) break
                        if (read == 0) throw VerificationException("Input returned zero bytes")
                        count += read
                        if (count > expectedSize) throw VerificationException("File exceeds declared size")
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                    }
                }
            }
            checkCancelled()
            if (count != expectedSize) throw VerificationException("File size does not match")
            val actual = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
            if (!actual.equals(expectedSha512, ignoreCase = true)) throw VerificationException("SHA-512 does not match")
            verified = true
            return temp
        } finally {
            if (!verified) temp.delete()
        }
    }
}
