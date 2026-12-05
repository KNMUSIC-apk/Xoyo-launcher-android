/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.game.modhealth

/**
 * So sánh phiên bản và kiểm tra khoảng phiên bản mà mod khai báo.
 *
 * Hỗ trợ hai kiểu khai báo đang dùng trong hệ sinh thái Minecraft:
 * - Fabric/Quilt: `>=1.20 <1.21`, `~1.20.1`, `^1.20`, `1.20.x`, nhiều lựa chọn ngăn bằng `||`.
 * - Forge/NeoForge: khoảng Maven `[1.20,1.21)`, `[1.20.1]`, `[1.20,)`, `(,1.21]`.
 *
 * Không phụ thuộc Android, có test riêng. Hàm thuần, không đọc mạng hay đĩa.
 */
object VersionRange {

    /** Phiên bản so sánh được: chỉ gồm số và dấu chấm, có thể kèm hậu tố `-beta.1`. */
    private val comparable = Regex("^[0-9]+(\\.[0-9]+)*([-+][0-9A-Za-z.\\-]+)?$")

    /**
     * [version] có nằm trong [range] không.
     * Trả false khi thiếu dữ liệu hoặc phiên bản không so sánh được (ví dụ snapshot `24w14a`),
     * để nơi gọi chủ động bỏ qua thay vì báo lỗi sai.
     */
    fun satisfies(range: String?, version: String?): Boolean {
        if (version.isNullOrBlank()) return false
        val trimmedRange = range?.trim().orEmpty()
        if (trimmedRange.isEmpty() || trimmedRange == "*") return true
        if (!isComparable(version)) return false

        return if (trimmedRange.startsWith("[") || trimmedRange.startsWith("(")) {
            satisfiesMaven(trimmedRange, version)
        } else {
            trimmedRange.split("||").any { alternative ->
                val tokens = alternative.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
                tokens.isNotEmpty() && tokens.all { satisfiesToken(it, version) }
            }
        }
    }

    fun isComparable(version: String?): Boolean =
        !version.isNullOrBlank() && comparable.matches(version.trim())

    /** So sánh hai phiên bản: âm nếu [a] nhỏ hơn [b], 0 nếu bằng, dương nếu lớn hơn. */
    fun compare(a: String, b: String): Int {
        val left = ParsedVersion.of(a)
        val right = ParsedVersion.of(b)
        val size = maxOf(left.numbers.size, right.numbers.size)
        for (index in 0 until size) {
            val l = left.numbers.getOrElse(index) { 0 }
            val r = right.numbers.getOrElse(index) { 0 }
            if (l != r) return l.compareTo(r)
        }
        // Cùng phần số: bản không có hậu tố mới hơn bản có hậu tố (1.20.1 > 1.20.1-rc1).
        if (left.preRelease.isEmpty() && right.preRelease.isEmpty()) return 0
        if (left.preRelease.isEmpty()) return 1
        if (right.preRelease.isEmpty()) return -1
        return comparePreRelease(left.preRelease, right.preRelease)
    }

    private fun satisfiesToken(token: String, version: String): Boolean {
        val value = token.trim()
        if (value.isEmpty() || value == "*") return true

        return when {
            value.startsWith(">=") -> compare(version, value.drop(2)) >= 0
            value.startsWith("<=") -> compare(version, value.drop(2)) <= 0
            value.startsWith(">") -> compare(version, value.drop(1)) > 0
            value.startsWith("<") -> compare(version, value.drop(1)) < 0
            value.startsWith("=") -> compare(version, value.drop(1)) == 0
            value.startsWith("~") -> {
                val base = value.drop(1)
                compare(version, base) >= 0 && compare(version, tildeUpperBound(base)) < 0
            }
            value.startsWith("^") -> {
                val base = value.drop(1)
                compare(version, base) >= 0 && compare(version, caretUpperBound(base)) < 0
            }
            value.endsWith("+") -> compare(version, value.dropLast(1)) >= 0
            else -> if (value.contains('x') || value.contains('X') || value.contains('*')) {
                matchesWildcard(value, version)
            } else {
                compare(version, value) == 0
            }
        }
    }

    /** `1.20.x` khớp mọi bản 1.20.*; `1.*` khớp mọi bản 1.*. */
    private fun matchesWildcard(pattern: String, version: String): Boolean {
        val patternParts = pattern.split('.')
        val versionParts = ParsedVersion.of(version).numbers
        val fixed = patternParts.takeWhile { part ->
            part != "x" && part != "X" && part != "*"
        }
        if (fixed.size > versionParts.size) return false
        return fixed.withIndex().all { (index, part) ->
            part.toIntOrNull() == versionParts[index]
        }
    }

    /** `~1.20.1` → nhỏ hơn 1.21; `~1.20` → nhỏ hơn 1.21; `~1` → nhỏ hơn 2. */
    private fun tildeUpperBound(base: String): String {
        val numbers = ParsedVersion.of(base).numbers
        return when {
            numbers.isEmpty() -> "0"
            numbers.size == 1 -> "${numbers[0] + 1}"
            else -> "${numbers[0]}.${numbers[1] + 1}"
        }
    }

    /** `^1.20` → nhỏ hơn 2.0; `^0.5` → nhỏ hơn 0.6 (giữ nguyên quy ước semver cho bản 0.x). */
    private fun caretUpperBound(base: String): String {
        val numbers = ParsedVersion.of(base).numbers
        return when {
            numbers.isEmpty() -> "0"
            numbers[0] > 0 -> "${numbers[0] + 1}"
            numbers.size > 1 -> "0.${numbers[1] + 1}"
            else -> "1"
        }
    }

    private fun satisfiesMaven(range: String, version: String): Boolean {
        if (range.length < 2) return false
        val lowerInclusive = range.first() == '['
        val upperInclusive = range.last() == ']'
        val inner = range.substring(1, range.length - 1)
        val parts = inner.split(',')
        if (parts.size == 1) {
            val exact = parts[0].trim()
            return exact.isNotEmpty() && compare(version, exact) == 0
        }
        if (parts.size > 2) return false

        val lower = parts[0].trim()
        if (lower.isNotEmpty()) {
            val order = compare(version, lower)
            if (order < 0 || (order == 0 && !lowerInclusive)) return false
        }
        val upper = parts[1].trim()
        if (upper.isNotEmpty()) {
            val order = compare(version, upper)
            if (order > 0 || (order == 0 && !upperInclusive)) return false
        }
        return true
    }

    private fun comparePreRelease(left: List<String>, right: List<String>): Int {
        val size = maxOf(left.size, right.size)
        for (index in 0 until size) {
            val l = left.getOrNull(index) ?: return -1
            val r = right.getOrNull(index) ?: return 1
            val leftNumber = l.toIntOrNull()
            val rightNumber = r.toIntOrNull()
            val result = if (leftNumber != null && rightNumber != null) {
                leftNumber.compareTo(rightNumber)
            } else {
                l.compareTo(r)
            }
            if (result != 0) return result
        }
        return 0
    }

    private data class ParsedVersion(val numbers: List<Int>, val preRelease: List<String>) {
        companion object {
            fun of(raw: String): ParsedVersion {
                val value = raw.trim().removePrefix("v").substringBefore('+')
                val core = value.substringBefore('-')
                val preRelease = value.substringAfter('-', "").split('.').filter { it.isNotEmpty() }
                val numbers = core.split('.')
                    .map { part -> part.takeWhile(Char::isDigit) }
                    .filter { it.isNotEmpty() }
                    .map { it.toIntOrNull() ?: 0 }
                return ParsedVersion(numbers, preRelease)
            }
        }
    }
}
