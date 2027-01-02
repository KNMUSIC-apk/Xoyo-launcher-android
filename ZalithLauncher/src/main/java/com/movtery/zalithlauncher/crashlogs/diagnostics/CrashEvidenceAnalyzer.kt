/*
 * XOYO Launcher, GPL-3.0-or-later; see NOTICE.md.
 */
package com.movtery.zalithlauncher.crashlogs.diagnostics

/** A local, rule-based diagnostic. It does not identify a root cause with certainty. */
enum class CrashCategory { MEMORY, JAVA_COMPATIBILITY, MOD_DEPENDENCY, RENDERER, UNKNOWN }
enum class EvidenceStrength { STRONG_SIGNAL, UNDETERMINED }

data class CrashEvidence(val lineNumber: Int, val text: String)

data class CrashFinding(
    val category: CrashCategory,
    val strength: EvidenceStrength,
    val evidence: List<CrashEvidence>
)

data class CrashAnalysis(
    val findings: List<CrashFinding>,
    /** True when only the tail of the supplied text was analyzed. */
    val truncated: Boolean
)

/**
 * Analyzes supplied text only: no file, network, permission, or mutation operations.
 * Callers must bound file reads themselves and keep source/session provenance separately.
 * The evidence may contain private information and must not be uploaded or logged automatically.
 */
object CrashEvidenceAnalyzer {
    const val MAX_INPUT_CHARS = 1_000_000
    private const val MAX_EVIDENCE_PER_CATEGORY = 3
    private const val MAX_EVIDENCE_CHARS = 400

    fun analyze(text: String): CrashAnalysis {
        val truncated = text.length > MAX_INPUT_CHARS
        val input = if (truncated) text.takeLast(MAX_INPUT_CHARS) else text
        // Offsets are relative to the provided text, not a file read before this call.
        val firstLine = if (truncated) {
            var lines = 1
            for (i in 0 until text.length - input.length) if (text[i] == '\n') lines++
            lines
        } else 1
        val results = linkedMapOf<CrashCategory, MutableList<CrashEvidence>>()
        input.lineSequence().forEachIndexed { index, line ->
            val category = classify(line) ?: return@forEachIndexed
            val evidence = results.getOrPut(category) { mutableListOf() }
            if (evidence.size < MAX_EVIDENCE_PER_CATEGORY) {
                evidence.add(CrashEvidence(firstLine + index, line.take(MAX_EVIDENCE_CHARS)))
            }
        }
        val findings = results.map { (category, evidence) ->
            CrashFinding(category, EvidenceStrength.STRONG_SIGNAL, evidence.toList())
        }.ifEmpty { listOf(CrashFinding(CrashCategory.UNKNOWN, EvidenceStrength.UNDETERMINED, emptyList())) }
        return CrashAnalysis(findings, truncated)
    }

    private fun classify(line: String): CrashCategory? = when {
        line.contains("java.lang.OutOfMemoryError", ignoreCase = false) -> CrashCategory.MEMORY
        line.contains("java.lang.UnsupportedClassVersionError", ignoreCase = false) -> CrashCategory.JAVA_COMPATIBILITY
        line.contains("Incompatible mod set!", ignoreCase = true) -> CrashCategory.MOD_DEPENDENCY
        line.contains("ModResolutionException", ignoreCase = false) -> CrashCategory.MOD_DEPENDENCY
        line.contains("org.lwjgl.glfw.GLFWException", ignoreCase = false) -> CrashCategory.RENDERER
        else -> null
    }
}
