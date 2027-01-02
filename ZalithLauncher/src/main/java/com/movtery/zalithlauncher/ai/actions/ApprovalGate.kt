/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ai.actions

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.security.MessageDigest

/**
 * An immutable preview contract, not a file or network executor. Values must be resolved by
 * trusted launcher adapters, never accepted directly from a model as authorization.
 */
data class ModActionPlan(
    val action: Action,
    val gameId: String,
    val gameVersion: String,
    val loader: String,
    val fileName: String,
    val source: String,
    val projectId: String,
    val versionId: String,
    val downloadBytes: Long,
    /** Expected source-file hash for removal or downloaded-file hash for installation. */
    val sha256: String,
    /** Fingerprint of current target state, including absence when applicable. */
    val targetState: String,
    /** Dependencies and all other changes presented to the user, in stable order. */
    val changes: List<String>,
    val risks: List<String>
) {
    enum class Action { INSTALL, REMOVE }

    /** Snapshot the lists: external mutation must invalidate, not alter a stored approval. */
    internal fun snapshot() = copy(changes = changes.toList(), risks = risks.toList())

    fun digest(): String {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            fun writeString(value: String) {
                val encoded = value.toByteArray(Charsets.UTF_8)
                out.writeInt(encoded.size)
                out.write(encoded)
            }
            writeString("xoyo-mod-plan-v1")
            writeString(action.name)
            writeString(gameId); writeString(gameVersion); writeString(loader); writeString(fileName)
            writeString(source); writeString(projectId); writeString(versionId)
            out.writeLong(downloadBytes)
            writeString(sha256); writeString(targetState)
            out.writeInt(changes.size); changes.forEach(::writeString)
            out.writeInt(risks.size); risks.forEach(::writeString)
        }
        return MessageDigest.getInstance("SHA-256").digest(bytes.toByteArray())
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }
}

/**
 * In-memory, single-use approval. Approval is deliberately lost on process death. A caller
 * must authenticate the UI gesture, independently validate policy and target preconditions,
 * and consume immediately before executing; this class does not enforce those steps.
 */
class ApprovalGate(private val clockMillis: () -> Long) {
    private data class Ticket(val digest: String, val expiresAt: Long)
    private var ticket: Ticket? = null

    @Synchronized
    fun approve(plan: ModActionPlan, ttlMillis: Long): String {
        require(ttlMillis in 1..300_000) { "Invalid approval lifetime" }
        val now = clockMillis()
        require(now >= 0 && now <= Long.MAX_VALUE - ttlMillis) { "Invalid clock" }
        val digest = plan.snapshot().digest()
        ticket = Ticket(digest, now + ttlMillis)
        return digest
    }

    /** Consume even a failed attempt so a changed plan cannot be retried under old approval. */
    @Synchronized
    fun consume(plan: ModActionPlan): Boolean {
        val existing = ticket
        ticket = null
        return existing != null && clockMillis() < existing.expiresAt && existing.digest == plan.snapshot().digest()
    }

    @Synchronized fun cancel() { ticket = null }
}
