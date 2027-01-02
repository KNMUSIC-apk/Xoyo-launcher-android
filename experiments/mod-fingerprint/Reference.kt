// Test runner invoking the actual XOYO Kotlin implementation.
import com.movtery.zalithlauncher.utils.file.MurmurHash2Incremental
import java.io.File

fun main(args: Array<String>) {
    val skip = if (args[2] == "-") emptyList() else args[2].split(',').map(String::toInt)
    println(MurmurHash2Incremental.computeHash(File(args[0]), skip, args[1].toLong().toInt()))
}
