/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ai.actions

import java.io.File
import java.nio.file.Files
import java.security.MessageDigest

/** Read-only advisory, not an authorization to install or proof that there are no conflicts. */
internal object LocalModPreflight {
    data class Existing(val name: String, val matches: List<String>, val filenameConflicts: List<String>)
    data class Result(val modsDirectoryExists: Boolean, val items: List<Existing>, val unchecked: List<String>)

    fun inspect(gameDir: File, plan: List<ModrinthPlanCandidate>, checkCancelled: () -> Unit = {}): Result {
        require(gameDir.isDirectory) { "Game directory is unavailable" }
        val dir = File(gameDir, "mods")
        if (!dir.exists() && !Files.isSymbolicLink(dir.toPath())) return Result(false, plan.map { Existing(it.fileName, emptyList(), emptyList()) }, emptyList())
        require(!Files.isSymbolicLink(dir.toPath()) && dir.isDirectory) { "Mods directory is invalid or a symlink" }
        val files = dir.listFiles() ?: throw java.io.IOException("Cannot list mods directory")
        require(files.size <= 2000) { "Too many files in mods directory" }
        val matches = plan.associate { it.fileName to mutableListOf<String>() }
        val conflicts = plan.associate { it.fileName to mutableListOf<String>() }
        val unchecked = mutableListOf<String>()
        var totalHashed = 0L
        for (file in files) {
            checkCancelled()
            val relevantName = file.name.endsWith(".jar", true) || file.name.endsWith(".jar.disabled", true)
            val named = plan.filter { it.fileName.equals(file.name, ignoreCase = true) || (it.fileName + ".disabled").equals(file.name, ignoreCase = true) }
            if (!relevantName && named.isEmpty()) continue
            if (Files.isSymbolicLink(file.toPath()) || !file.isFile) {
                unchecked += file.name
                named.forEach { conflicts.getValue(it.fileName).add(file.name) }
                continue
            }
            val length = file.length()
            val sameSize = plan.filter { it.size == length }
            if (sameSize.isEmpty()) {
                named.forEach { conflicts.getValue(it.fileName).add(file.name) }
                continue
            }
            if (length > 1024L * 1024 * 1024 - totalHashed) {
                unchecked += file.name
                named.forEach { conflicts.getValue(it.fileName).add(file.name) }
                continue
            }
            totalHashed += length
            val modified = file.lastModified()
            val digest = MessageDigest.getInstance("SHA-512")
            file.inputStream().buffered().use { stream ->
                val buf = ByteArray(32768)
                while (true) {
                    checkCancelled()
                    val n = stream.read(buf)
                    if (n == -1) break
                    if (n == 0) throw java.io.IOException("Zero-byte read")
                    digest.update(buf, 0, n)
                }
            }
            if (file.length() != length || file.lastModified() != modified || !file.isFile || Files.isSymbolicLink(file.toPath()))
                throw java.io.IOException("File changed during scan")
            val hash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
            val matching = sameSize.filter { it.sha512.equals(hash, true) }
            matching.forEach { matches.getValue(it.fileName).add(file.name) }
            named.filterNot { it in matching }.forEach { conflicts.getValue(it.fileName).add(file.name) }
        }
        return Result(true, plan.map { Existing(it.fileName, matches.getValue(it.fileName), conflicts.getValue(it.fileName)) }, unchecked)
    }
}
