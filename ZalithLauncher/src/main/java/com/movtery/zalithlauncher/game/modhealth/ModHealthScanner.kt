/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.game.modhealth

import java.io.File
import java.util.zip.ZipFile

/**
 * Quét thư mục mod và trả về báo cáo sức khỏe.
 *
 * Chỉ đọc metadata nhỏ trong từng file jar, không giải nén mod và không dùng mạng.
 * Một file lỗi không làm hỏng cả lần quét: lỗi được ghi thành một kết quả riêng.
 * Hàm này đọc đĩa, phải gọi trên luồng IO.
 */
object ModHealthScanner {

    /** Giới hạn metadata đọc từ một file, tránh file zip được chế để phình bộ nhớ. */
    private const val MAX_METADATA_CHARS = 1_000_000

    /** Giới hạn số file mỗi lần quét, đủ cho mọi modpack thực tế. */
    private const val MAX_FILES = 2_000

    fun scan(modsDir: File, instance: InstanceProfile): ModHealthReport {
        val files = modsDir.listFiles { file -> file.isFile && file.isModFile() }
            ?.sortedBy { it.name.lowercase() }
            ?.take(MAX_FILES)
            .orEmpty()

        val scanned = files.map { file -> readMod(file) }
        return ModHealthAnalyzer.analyze(scanned, instance)
    }

    private fun File.isModFile(): Boolean {
        val lower = name.lowercase()
        val base = if (lower.endsWith(".disabled")) lower.dropLast(".disabled".length) else lower
        return base.endsWith(".jar") || base.endsWith(".zip") || base.endsWith(".litemod")
    }

    private fun readMod(file: File): ScannedMod {
        val enabled = !file.name.lowercase().endsWith(".disabled")
        val base = ScannedMod(fileName = file.name, enabled = enabled)
        return try {
            ZipFile(file).use { zip ->
                val parsed = readParsedMods(zip)
                if (parsed.isEmpty()) {
                    base.copy(readIssue = ModReadIssue.NO_METADATA)
                } else {
                    val first = parsed.first()
                    base.copy(
                        modIds = parsed.map { it.id }.distinct(),
                        provides = parsed.flatMap { it.provides }.distinct(),
                        name = first.name,
                        version = first.version,
                        platform = first.platform,
                        minecraftRange = parsed.firstNotNullOfOrNull { it.minecraftRange },
                        dependencies = parsed.flatMap { it.dependencies }.distinct()
                    )
                }
            }
        } catch (e: Exception) {
            // File hỏng, tải dở hoặc không phải zip: ghi nhận để người dùng thấy.
            base.copy(readIssue = ModReadIssue.UNREADABLE)
        }
    }

    private fun readParsedMods(zip: ZipFile): List<ParsedMod> {
        zip.readMetadata("quilt.mod.json")
            ?.let { text -> ModMetadataParsers.parseQuilt(text)?.let { return listOf(it) } }

        zip.readMetadata("fabric.mod.json")
            ?.let { text -> ModMetadataParsers.parseFabric(text)?.let { return listOf(it) } }

        zip.readMetadata("META-INF/neoforge.mods.toml")
            ?.let { text ->
                ModMetadataParsers.parseForge(text, ModPlatform.NEOFORGE)
                    .takeIf { it.isNotEmpty() }
                    ?.let { return it }
            }

        zip.readMetadata("META-INF/mods.toml")
            ?.let { text ->
                ModMetadataParsers.parseForge(text, ModPlatform.FORGE)
                    .takeIf { it.isNotEmpty() }
                    ?.let { return it }
            }

        zip.readMetadata("mcmod.info")
            ?.let { text -> ModMetadataParsers.parseMcmodInfo(text)?.let { return listOf(it) } }

        return emptyList()
    }

    private fun ZipFile.readMetadata(entryName: String): String? {
        val entry = getEntry(entryName) ?: return null
        if (entry.isDirectory) return null
        return getInputStream(entry).use { stream ->
            val reader = stream.bufferedReader(Charsets.UTF_8)
            val buffer = CharArray(8_192)
            val builder = StringBuilder()
            var remaining = MAX_METADATA_CHARS
            while (remaining > 0) {
                val read = reader.read(buffer, 0, minOf(buffer.size, remaining))
                if (read < 0) break
                builder.append(buffer, 0, read)
                remaining -= read
            }
            builder.toString()
        }
    }
}
