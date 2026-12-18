// Standalone experiment: executes the launcher's actual LogParseCore level rules.
package com.movtery.zalithlauncher.ui.screens.game.elements.log_parser

import java.io.File

private data class Result(val count: Long, val checksum: Long)

private fun scan(text: String, verify: Boolean): Result {
    var i = 0
    var count = 0L
    var checksum = 0L
    while (i < text.length) {
        if (LogParseCore.isLogLevel(text, i)) {
            val id = LogParseCore.matchLogLevel(text, i)
            if (id != null) {
                if (verify) println("$i:${id.length}:$id")
                count++
                checksum += i.toLong() * 31 + id.length
                i += id.length
                continue
            }
        }
        i++
    }
    return Result(count, checksum)
}

fun main(args: Array<String>) {
    require(args.size == 3) { "usage: LevelScanner <file> <verify|bench> <iterations>" }
    val text = File(args[0]).readText(Charsets.UTF_8)
    require(text.all { it.code < 128 }) { "ASCII-only prototype; non-ASCII must use Kotlin" }
    val iterations = args[2].toInt()
    require(iterations > 0)
    when (args[1]) {
        "verify" -> scan(text, true)
        "bench" -> {
            repeat(10) { scan(text, false) }
            val start = System.nanoTime()
            var result = Result(0, 0)
            repeat(iterations) { result = scan(text, false) }
            println("${System.nanoTime() - start} ${result.count} ${result.checksum}")
        }
        else -> error("unknown mode")
    }
}
