/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ai.actions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger

class ApprovalGateTest {
    private fun plan(changes: List<String> = listOf("install mod.jar")) = ModActionPlan(
        action = ModActionPlan.Action.INSTALL, gameId = "profile", gameVersion = "1.21.4", loader = "fabric",
        fileName = "mod.jar", source = "modrinth", projectId = "project", versionId = "version",
        downloadBytes = 1234, sha256 = "digest", targetState = "absent", changes = changes, risks = listOf("dependency unknown")
    )

    @Test fun approvalIsSingleUse() {
        val gate = ApprovalGate { 100L }
        gate.approve(plan(), 1000)
        assertTrue(gate.consume(plan()))
        assertFalse(gate.consume(plan()))
    }

    @Test fun everyChangeInvalidatesAndBurnsApproval() {
        val gate = ApprovalGate { 100L }
        val original = plan()
        val modified = listOf(original.copy(fileName = "other.jar"), original.copy(targetState = "changed"),
            original.copy(versionId = "other"), original.copy(downloadBytes = 1235), original.copy(risks = listOf("different")))
        modified.forEach {
            assertNotEquals(original.digest(), it.digest())
            gate.approve(original, 1000)
            assertFalse(gate.consume(it))
            assertFalse(gate.consume(original))
        }
    }

    @Test fun mutationsToListsAfterApprovalInvalidateIt() {
        val changes = mutableListOf("first")
        val candidate = plan(changes)
        val gate = ApprovalGate { 100L }
        gate.approve(candidate, 1000)
        changes.add("second")
        assertFalse(gate.consume(candidate))
    }

    @Test fun expirationAndCancellationDeny() {
        var now = 10L
        val gate = ApprovalGate { now }
        gate.approve(plan(), 10)
        now = 20
        assertFalse(gate.consume(plan()))
        gate.approve(plan(), 10)
        gate.cancel()
        assertFalse(gate.consume(plan()))
    }

    @Test fun concurrentConsumptionSucceedsOnlyOnce() {
        val gate = ApprovalGate { 10L }
        gate.approve(plan(), 1000)
        val start = CountDownLatch(1)
        val successes = AtomicInteger()
        val threads = List(10) { Thread { start.await(); if (gate.consume(plan())) successes.incrementAndGet() }.apply { start() } }
        start.countDown()
        threads.forEach { it.join() }
        assertEquals(1, successes.get())
    }

    @Test fun canonicalEncodingDoesNotConfuseBoundaries() {
        assertNotEquals(plan().copy(gameId = "ab", gameVersion = "c").digest(), plan().copy(gameId = "a", gameVersion = "bc").digest())
    }
}
