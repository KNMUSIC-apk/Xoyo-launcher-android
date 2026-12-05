/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.game.version.mod.health

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.moandjiezana.toml.Toml
import java.io.File
import java.util.Locale
import java.util.zip.ZipFile

/**
 * Đọc metadata của file mod để lấy id, loader và danh sách phụ thuộc.
 *
 * Chỉ đọc phần metadata, không giải nén và không nạp mã của mod. Mọi lỗi đọc file
 * được trả về dưới dạng [ModFileInfo.readable] = false để bộ phân tích báo file hỏng
 * thay vì làm hỏng cả lần quét.
 */
object ModJarInspector {

    /** Các id do nền tảng cung cấp, không phải mod người dùng phải cài. */
    val BUILT_IN_IDS: Set<String> = setOf(
        "minecraft", "java", "fabricloader", "quilt_loader", "quiltloader",
        "forge", "neoforge", "fml", "liteloader"
    )

    private const val FABRIC_META = "fabric.mod.json"
    private const val QUILT_META = "quilt.mod.json"
    private const val FORGE_META = "META-INF/mods.toml"
    private const val NEOFORGE_META = "META-INF/neoforge.mods.toml"
    private const val OLD_FORGE_META = "mcmod.info"

    /** Quét một file mod. Hàm đọc đĩa, phải gọi trên luồng IO. */
    fun inspect(file: File, enabled: Boolean = true): ModFileInfo {
        // File đang tắt có tên dạng "foo.jar.disabled"; bỏ hậu tố trước khi kiểm tra đuôi file.
        val baseName = file.name.removeSuffix(ModFileInfo.DISABLED_SUFFIX)
        if (!file.isFile || !baseName.lowercase(Locale.ROOT).endsWith(".jar")) {
            return unreadable(file, enabled)
        }
        return runCatching {
            ZipFile(file).use { zip ->
                val entry = { name: String -> zip.getEntry(name) }
                val text = { name: String ->
                    entry(name)?.let { e -> zip.getInputStream(e).bufferedReader().use { it.readText() } }
                }

                text(FABRIC_META)?.let { return parseFabric(file, enabled, it) }
                text(QUILT_META)?.let { return parseQuilt(file, enabled, it) }
                text(NEOFORGE_META)?.let {
                    return parseForgeToml(file, enabled, it, ModHealthLoader.NEOFORGE)
                }
                text(FORGE_META)?.let {
                    return parseForgeToml(file, enabled, it, ModHealthLoader.FORGE)
                }
                text(OLD_FORGE_META)?.let { return parseOldForge(file, enabled, it) }
                // LiteLoader không khai báo phụ thuộc; vẫn ghi nhận loader để báo lệch loader.
                if (entry("litemod.json") != null) {
                    return ModFileInfo(file.name, enabled, ModHealthLoader.LITELOADER, emptyList(), emptyList(), true)
                }
                ModFileInfo(file.name, enabled, ModHealthLoader.UNKNOWN, emptyList(), emptyList(), true)
            }
        }.getOrElse { unreadable(file, enabled) }
    }

    private fun unreadable(file: File, enabled: Boolean) = ModFileInfo(
        fileName = file.name,
        enabled = enabled,
        loader = ModHealthLoader.UNKNOWN,
        modIds = emptyList(),
        dependencies = emptyList(),
        readable = false
    )

    private fun parseFabric(file: File, enabled: Boolean, text: String): ModFileInfo {
        val json = JsonParser.parseString(text).asJsonObject
        val id = json.stringOrNull("id") ?: return unknown(file, enabled)
        // environment = "server" là mod chỉ chạy phía server, bỏ qua khi kiểm tra client.
        if (json.stringOrNull("environment") == "server") {
            return ModFileInfo(file.name, enabled, ModHealthLoader.FABRIC, listOf(id.lowercase(Locale.ROOT)), emptyList(), true)
        }
        val deps = mutableListOf<ModDependency>()
        json.objectOrNull("depends")?.entrySet()?.forEach { (depId, _) ->
            deps += ModDependency(depId.lowercase(Locale.ROOT), required = true, side = ModHealthSide.BOTH)
        }
        json.objectOrNull("recommends")?.entrySet()?.forEach { (depId, _) ->
            deps += ModDependency(depId.lowercase(Locale.ROOT), required = false, side = ModHealthSide.BOTH)
        }
        return ModFileInfo(file.name, enabled, ModHealthLoader.FABRIC, listOf(id.lowercase(Locale.ROOT)), deps, true)
    }

    private fun parseQuilt(file: File, enabled: Boolean, text: String): ModFileInfo {
        val root = JsonParser.parseString(text).asJsonObject
        val loader = root.objectOrNull("quilt_loader") ?: return unknown(file, enabled)
        val id = loader.stringOrNull("id") ?: return unknown(file, enabled)
        val deps = mutableListOf<ModDependency>()
        loader.get("depends")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { element ->
            val dep = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
            val depId = dep.stringOrNull("id") ?: dep.stringOrNull("unless") ?: return@forEach
            val optional = dep.get("optional")?.takeIf { it.isJsonPrimitive }?.asBoolean ?: false
            deps += ModDependency(depId.lowercase(Locale.ROOT), required = !optional, side = ModHealthSide.BOTH)
        }
        return ModFileInfo(file.name, enabled, ModHealthLoader.QUILT, listOf(id.lowercase(Locale.ROOT)), deps, true)
    }

    private fun parseForgeToml(
        file: File,
        enabled: Boolean,
        text: String,
        loader: ModHealthLoader
    ): ModFileInfo {
        val map = runCatching { Toml().read(text).toMap() }.getOrNull()
            ?: return unknown(file, enabled)

        val mods = map["mods"] as? List<*> ?: return unknown(file, enabled)
        val ids = mods.mapNotNull { entry ->
            (entry as? Map<*, *>)?.get("modId")?.toString()?.lowercase(Locale.ROOT)
        }
        val deps = mutableListOf<ModDependency>()
        val dependencies = map["dependencies"] as? Map<*, *>
        dependencies?.values?.forEach { value ->
            val list = value as? List<*> ?: return@forEach
            for (raw in list) {
                val dep = raw as? Map<*, *> ?: continue
                val depId = dep["modId"]?.toString()?.lowercase(Locale.ROOT) ?: continue
                val mandatory = (dep["mandatory"] as? Boolean) ?: true
                val side = when (dep["side"]?.toString()?.lowercase(Locale.ROOT)) {
                    "client" -> ModHealthSide.CLIENT
                    "server" -> ModHealthSide.SERVER
                    else -> ModHealthSide.BOTH
                }
                deps += ModDependency(depId, required = mandatory, side = side)
            }
        }
        return ModFileInfo(file.name, enabled, loader, ids.distinct(), deps, true)
    }

    private fun parseOldForge(file: File, enabled: Boolean, text: String): ModFileInfo {
        val array: JsonArray = runCatching { JsonParser.parseString(text).asJsonArray }.getOrNull()
            ?: return unknown(file, enabled)
        val ids = mutableListOf<String>()
        val deps = mutableListOf<ModDependency>()
        array.forEach { element ->
            val mod = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
            val id = mod.stringOrNull("modid") ?: return@forEach
            if (mod.get("clientSideOnly")?.takeIf { it.isJsonPrimitive }?.asBoolean == true) {
                return@forEach
            }
            ids += id.lowercase(Locale.ROOT)
            mod.get("requiredMods")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { required ->
                if (required.isJsonPrimitive) {
                    deps += ModDependency(required.asString.lowercase(Locale.ROOT), true, ModHealthSide.BOTH)
                }
            }
        }
        return ModFileInfo(file.name, enabled, ModHealthLoader.FORGE, ids.distinct(), deps, true)
    }

    private fun unknown(file: File, enabled: Boolean) = ModFileInfo(
        fileName = file.name,
        enabled = enabled,
        loader = ModHealthLoader.UNKNOWN,
        modIds = emptyList(),
        dependencies = emptyList(),
        readable = true
    )

    private fun JsonObject.stringOrNull(key: String): String? {
        val element: JsonElement = get(key) ?: return null
        return if (element.isJsonPrimitive) element.asString else null
    }

    private fun JsonObject.objectOrNull(key: String): JsonObject? = get(key)?.takeIf { it.isJsonObject }?.asJsonObject
}
