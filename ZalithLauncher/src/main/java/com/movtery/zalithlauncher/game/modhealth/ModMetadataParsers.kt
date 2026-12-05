/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.game.modhealth

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.moandjiezana.toml.Toml

/** Kết quả đọc metadata của một mod, chưa gắn với file cụ thể. */
data class ParsedMod(
    val id: String,
    val name: String,
    val version: String?,
    val platform: ModPlatform,
    val minecraftRange: String? = null,
    val dependencies: List<ModDependency> = emptyList(),
    /** Các id khác mà mod này cung cấp (fabric `provides`, biến thể tên...). */
    val provides: List<String> = emptyList()
)

/**
 * Đọc metadata mod từ chuỗi văn bản lấy trong file jar.
 *
 * Chỉ đọc những trường cần cho việc kiểm tra phụ thuộc: id, tên, phiên bản, mod loader
 * và các phụ thuộc. Không dùng Android, có test riêng với dữ liệu mẫu.
 */
object ModMetadataParsers {

    /**
     * `fabric.mod.json`. Trả null nếu không có `id`.
     */
    fun parseFabric(jsonText: String): ParsedMod? {
        val root = jsonObjectOrNull(jsonText) ?: return null
        val id = root.stringOrNull("id") ?: return null
        val dependencies = root.getAsJsonObject("depends")
            ?.entrySet()
            ?.mapNotNull { (key, value) -> dependencyOf(key, value, mandatory = true) }
            .orEmpty()
        return ParsedMod(
            id = id,
            name = root.stringOrNull("name") ?: id,
            version = root.stringOrNull("version"),
            platform = ModPlatform.FABRIC,
            minecraftRange = dependencies.firstOrNull { it.modId == "minecraft" }?.range,
            dependencies = dependencies,
            provides = stringList(root.get("provides"))
        )
    }

    /**
     * `quilt.mod.json`, phần `quilt_loader`.
     */
    fun parseQuilt(jsonText: String): ParsedMod? {
        val root = jsonObjectOrNull(jsonText) ?: return null
        val loader = root.getAsJsonObject("quilt_loader") ?: return null
        val id = loader.stringOrNull("id") ?: return null
        val metadata = loader.getAsJsonObject("metadata")
        val dependencies = loader.getAsJsonArray("depends")
            ?.mapNotNull { element ->
                element as? JsonObject ?: return@mapNotNull null
                val dependencyId = element.stringOrNull("id") ?: return@mapNotNull null
                ModDependency(
                    modId = dependencyId,
                    range = rangeOf(element.get("versions")),
                    mandatory = !(element.get("optional")?.takeIf { it.isJsonPrimitive }?.asBoolean ?: false)
                )
            }
            .orEmpty()
        return ParsedMod(
            id = id,
            name = metadata?.stringOrNull("name") ?: id,
            version = loader.stringOrNull("version"),
            platform = ModPlatform.QUILT,
            minecraftRange = dependencies.firstOrNull { it.modId == "minecraft" }?.range,
            dependencies = dependencies,
            provides = stringList(loader.get("provides"))
        )
    }

    /**
     * `META-INF/mods.toml` (Forge) hoặc `META-INF/neoforge.mods.toml` (NeoForge).
     * Một file có thể khai báo nhiều mod, nên trả về danh sách.
     */
    fun parseForge(tomlText: String, platform: ModPlatform): List<ParsedMod> {
        val root = runCatching { Toml().read(tomlText).toMap() }.getOrNull() ?: return emptyList()
        val mods = (root["mods"] as? List<*>)
            ?.filterIsInstance<Map<*, *>>()
            .orEmpty()
        if (mods.isEmpty()) return emptyList()

        val dependenciesByMod = root["dependencies"] as? Map<*, *>
        return mods.mapNotNull { mod ->
            val id = mod["modId"]?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val dependencies = (dependenciesByMod?.get(id) as? List<*>)
                ?.filterIsInstance<Map<*, *>>()
                ?.mapNotNull { dependency ->
                    val dependencyId = dependency["modId"]?.toString()?.takeIf { it.isNotBlank() }
                        ?: return@mapNotNull null
                    ModDependency(
                        modId = dependencyId,
                        range = dependency["versionRange"]?.toString()?.takeIf { it.isNotBlank() },
                        mandatory = dependency["mandatory"]?.toString()?.toBooleanStrictOrNull() ?: true
                    )
                }
                .orEmpty()
            ParsedMod(
                id = id,
                name = mod["displayName"]?.toString()?.takeIf { it.isNotBlank() } ?: id,
                version = mod["version"]?.toString()?.takeIf { it.isNotBlank() },
                platform = platform,
                minecraftRange = dependencies.firstOrNull { it.modId == "minecraft" }?.range,
                dependencies = dependencies
            )
        }
    }

    /**
     * `mcmod.info` của Forge cũ. Chỉ lấy mod đầu tiên: các trường còn lại không đủ tin cậy
     * để kiểm tra phụ thuộc.
     */
    fun parseMcmodInfo(jsonText: String): ParsedMod? {
        val root = runCatching { JsonParser.parseString(jsonText) }.getOrNull() ?: return null
        val entry = when {
            root.isJsonArray -> root.asJsonArray.firstObjectOrNull()
            root.isJsonObject -> root.asJsonObject.getAsJsonArray("modList")?.firstObjectOrNull()
            else -> null
        } ?: return null

        val id = entry.stringOrNull("modid") ?: return null
        val required = stringList(entry.get("requiredMods"))
            .mapNotNull { raw -> raw.substringBefore(':').takeIf { it.isNotBlank() } }
            .distinct()
            .map { ModDependency(modId = it) }
        return ParsedMod(
            id = id,
            name = entry.stringOrNull("name") ?: id,
            version = entry.stringOrNull("version"),
            platform = ModPlatform.LEGACY_FORGE,
            minecraftRange = entry.stringOrNull("mcversion"),
            dependencies = required
        )
    }

    /**
     * Fabric khai báo `depends` với giá trị chuỗi hoặc mảng chuỗi (mảng là các lựa chọn).
     */
    private fun dependencyOf(modId: String, value: JsonElement, mandatory: Boolean): ModDependency? {
        val range = rangeOf(value) ?: return ModDependency(modId = modId, mandatory = mandatory)
        return ModDependency(modId = modId, range = range, mandatory = mandatory)
    }

    private fun rangeOf(value: JsonElement?): String? {
        if (value == null || value.isJsonNull) return null
        if (value.isJsonPrimitive) return value.asString.takeIf { it.isNotBlank() }
        if (value.isJsonArray) {
            val alternatives = value.asJsonArray
                .mapNotNull { element -> element.takeIf { it.isJsonPrimitive }?.asString }
                .filter { it.isNotBlank() }
            return alternatives.takeIf { it.isNotEmpty() }?.joinToString(" || ")
        }
        return null
    }

    private fun jsonObjectOrNull(text: String): JsonObject? =
        runCatching { JsonParser.parseString(text) }.getOrNull()
            ?.takeIf { it.isJsonObject }
            ?.asJsonObject

    private fun JsonObject.stringOrNull(key: String): String? {
        val value = get(key) ?: return null
        if (value.isJsonNull || !value.isJsonPrimitive) return null
        return runCatching { value.asString }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun JsonArray.firstObjectOrNull(): JsonObject? =
        firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject

    private fun stringList(element: JsonElement?): List<String> {
        if (element == null || element.isJsonNull) return emptyList()
        if (element.isJsonArray) {
            return element.asJsonArray
                .mapNotNull { item -> item.takeIf { it.isJsonPrimitive }?.asString }
                .filter { it.isNotBlank() }
        }
        if (element.isJsonPrimitive) {
            return listOf(element.asString).filter { it.isNotBlank() }
        }
        return emptyList()
    }
}
