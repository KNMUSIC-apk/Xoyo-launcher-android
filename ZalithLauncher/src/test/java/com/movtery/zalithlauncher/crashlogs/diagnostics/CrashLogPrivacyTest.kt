/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.crashlogs.diagnostics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashLogPrivacyTest {
    @Test fun masksCommonSecretsAndContactData() {
        val input = "--accessToken abc123 password=hunter2 Authorization: Bearer xyz987\ncontact: user@example.com 192.0.2.33:25565 sk-or-v1-example123\n{\"refresh_token\":\"json-secret\"}"
        val output = CrashLogPrivacy.redact(input)
        listOf("abc123", "hunter2", "xyz987", "user@example.com", "192.0.2.33", "sk-or-v1-example123", "json-secret").forEach { assertFalse(output.contains(it)) }
        assertTrue(output.contains("[ẩn"))
    }

    @Test fun preservesRelevantExceptionEvidence() {
        val log = "java.lang.OutOfMemoryError: Java heap space\n    at demo.Main.run(Main.java:42)"
        assertTrue(CrashLogPrivacy.redact(log).contains("java.lang.OutOfMemoryError"))
        assertTrue(CrashLogPrivacy.redact(log).contains("Main.java:42"))
    }
}
