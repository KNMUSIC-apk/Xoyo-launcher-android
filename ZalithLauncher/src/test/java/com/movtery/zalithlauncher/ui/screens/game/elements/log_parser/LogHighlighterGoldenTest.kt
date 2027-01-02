/*
 * Copyright (C) 2025-2026 MovTery and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.movtery.zalithlauncher.ui.screens.game.elements.log_parser

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import org.junit.Assert.assertEquals
import org.junit.Test

/** Golden tests for the existing Kotlin behavior, not a Rust equivalence claim. */
class LogHighlighterGoldenTest {
    private val highlighter = LogHighlighter()

    private data class ExpectedSpan(val start: Int, val end: Int, val style: SpanStyle)

    private fun span(text: String, token: String, style: SpanStyle): ExpectedSpan {
        val start = text.indexOf(token)
        require(start >= 0) { "Missing fixture token: $token" }
        return ExpectedSpan(start, start + token.length, style)
    }

    private fun assertGolden(text: String, vararg expected: ExpectedSpan) {
        val result = highlighter.highlightInternal(text)
        assertEquals("Highlighting must preserve the input", text, result.text)
        assertEquals(
            expected.toList(),
            result.spanStyles.map { ExpectedSpan(it.start, it.end, it.item) }
        )
        // Check the public fallback wrapper too: it must not silently hide an exception.
        assertEquals(result, highlighter.highlight(text))
    }

    @Test
    fun emptyAndPlainTextArePreserved() {
        assertGolden("")
        assertGolden("plain text")
    }

    @Test
    fun timeLevelNumberAndPackageHaveExpectedStylesAndBoundaries() {
        val text = "[12:34:56] INFO 42 com.example.mod "
        assertGolden(
            text,
            span(text, "12:34:56", SpanStyle(color = highlighter.timeColor)),
            span(text, "INFO", SpanStyle(color = INFO.textColor, background = INFO.backgroundColor!!)),
            span(text, "42", SpanStyle(color = highlighter.numberColor)),
            span(text, "com.example.mod", SpanStyle(color = highlighter.packageColor))
        )
    }

    @Test
    fun quotedTextTakesPrecedenceOverLevelNumberAndUrl() {
        val text = "\"INFO 42 https://example.test\" WARN"
        assertGolden(
            text,
            span(text, "\"INFO 42 https://example.test\"", SpanStyle(color = highlighter.stringColor)),
            span(text, "WARN", SpanStyle(color = WARN.textColor, background = WARN.backgroundColor!!))
        )
    }

    @Test
    fun urlConsumesItsContentsBeforeOtherTokenRules() {
        val text = "https://example.test/INFO/123 end"
        assertGolden(text, span(text, "https://example.test/INFO/123", SpanStyle(color = highlighter.linkColor)))
    }

    @Test
    fun supplementaryCharactersUseUtf16Offsets() {
        val text = "🙂 tiếng Việt INFO 42"
        val info = span(text, "INFO", SpanStyle(color = INFO.textColor, background = INFO.backgroundColor!!))
        assertEquals(14, info.start) // emoji occupies two UTF-16 code units
        assertGolden(text, info, span(text, "42", SpanStyle(color = highlighter.numberColor)))
    }

    @Test
    fun unicodeWordBoundariesAndCaseMatchCurrentKotlinBehavior() {
        val text = "éINFO INFO_ INFO INFOé Info info"
        assertGolden(
            text,
            span(text, "INFO INFOé", SpanStyle(color = INFO.textColor, background = INFO.backgroundColor!!))
                .let { it.copy(end = it.start + "INFO".length) },
            span(text, "Info info", SpanStyle(color = INFO.textColor, background = INFO.backgroundColor!!))
                .let { it.copy(end = it.start + "Info".length) }
        )
    }

    @Test
    fun stackTraceLinesTakePrecedenceAndStopAtNextNonStackLine() {
        val text = "java.lang.RuntimeException: ERROR 42\n    at demo.Main.run(Main.java:12)\nINFO"
        assertGolden(
            text,
            span(text, "java.lang.RuntimeException: ERROR 42\n", SpanStyle(color = highlighter.stringColor)),
            span(text, "    at demo.Main.run(Main.java:12)\n", SpanStyle(color = highlighter.stringColor)),
            span(text, "INFO", SpanStyle(color = INFO.textColor, background = INFO.backgroundColor!!))
        )
    }

    @Test
    fun unmatchedQuoteDoesNotConsumeFollowingTokens() {
        val text = "\"unfinished INFO 42"
        assertGolden(
            text,
            span(text, "INFO", SpanStyle(color = INFO.textColor, background = INFO.backgroundColor!!)),
            span(text, "42", SpanStyle(color = highlighter.numberColor))
        )
    }
}
