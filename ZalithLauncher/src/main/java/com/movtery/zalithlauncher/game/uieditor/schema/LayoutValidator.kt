/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.game.uieditor.schema

import com.movtery.zalithlauncher.game.uieditor.actions.UiActionRegistry
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

/**
 * Đọc và kiểm tra file bố cục. Không ném lỗi ra ngoài: mọi lỗi thành [LayoutError].
 * Khóa lạ bị từ chối, không bỏ qua im lặng.
 */
object LayoutValidator {

    private val json = Json { isLenient = false }

    private val idRegex = Regex("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)*$")
    private val themeIdRegex = Regex("^[a-z0-9][a-z0-9-]{0,63}$")
    private val hexRegex = Regex("^#[0-9A-Fa-f]{6}$")

    private val rootKeys = setOf("schemaVersion", "themeId", "screens", "theme")
    private val componentKeys = setOf("id", "kind", "x", "y", "w", "h", "z", "visible", "action", "props")
    private val themeKeys = setOf("primary", "secondary", "radius", "glass", "textOpacity")

    /** Đọc chuỗi JSON đầy đủ: kiểm kích thước, parse, migrate, validate. */
    fun parse(text: String): LayoutParseResult {
        val bytes = text.toByteArray(Charsets.UTF_8).size
        if (bytes > MAX_LAYOUT_BYTES) {
            return LayoutParseResult.Failed(
                listOf(LayoutError("$", "File quá lớn: $bytes byte (tối đa $MAX_LAYOUT_BYTES)"))
            )
        }
        val root = try {
            json.parseToJsonElement(text)
        } catch (e: SerializationException) {
            return LayoutParseResult.Failed(listOf(LayoutError("$", "JSON không hợp lệ: ${e.message}")))
        } catch (e: IllegalArgumentException) {
            return LayoutParseResult.Failed(listOf(LayoutError("$", "JSON không hợp lệ: ${e.message}")))
        }
        val migrated = when (val m = LayoutMigrations.toCurrent(root)) {
            is LayoutMigrations.Result.Ok -> m.root
            is LayoutMigrations.Result.Failed -> return LayoutParseResult.Failed(listOf(m.error))
        }
        return validate(migrated)
    }

    /** Kiểm tra cây JSON đã parse, đã ở phiên bản hiện tại. */
    fun validate(root: JsonElement): LayoutParseResult {
        val errors = mutableListOf<LayoutError>()
        val obj = asObject("$", root, errors) ?: return LayoutParseResult.Failed(errors)
        checkKeys("$", obj, rootKeys, errors)

        val version = obj["schemaVersion"]?.let { integer("$.schemaVersion", it, errors) }
        if (version != null && version != LAYOUT_SCHEMA_VERSION) {
            errors += LayoutError("$.schemaVersion", "Phiên bản phải là $LAYOUT_SCHEMA_VERSION")
        }

        val themeId = obj["themeId"]?.let { string("$.themeId", it, errors) }
        if (themeId == null) {
            errors += LayoutError("$.themeId", "Thiếu themeId")
        } else if (!themeIdRegex.matches(themeId)) {
            errors += LayoutError("$.themeId", "themeId không đúng định dạng")
        }

        val screens = mutableMapOf<String, ScreenLayout>()
        obj["screens"]?.let { screensEl ->
            val screensObj = asObject("$.screens", screensEl, errors)
            if (screensObj != null) {
                for ((name, screenEl) in screensObj) {
                    val path = "$.screens.$name"
                    if (name !in EDITABLE_SCREENS) {
                        errors += LayoutError(path, "Màn hình \"$name\" chưa được hỗ trợ ở v1")
                        continue
                    }
                    parseScreen(path, screenEl, errors)?.let { screens[name] = it }
                }
            }
        }

        val theme = obj["theme"]?.let { parseTheme("$.theme", it, errors) }

        if (errors.isNotEmpty() || themeId == null) {
            return LayoutParseResult.Failed(errors.ifEmpty { listOf(LayoutError("$.themeId", "Thiếu themeId")) })
        }
        return LayoutParseResult.Ok(
            LayoutDocument(
                schemaVersion = LAYOUT_SCHEMA_VERSION,
                themeId = themeId,
                screens = screens,
                theme = theme
            )
        )
    }

    private fun parseScreen(path: String, el: JsonElement, errors: MutableList<LayoutError>): ScreenLayout? {
        val obj = asObject(path, el, errors) ?: return null
        checkKeys(path, obj, setOf("components"), errors)
        val arr = obj["components"]?.let { it as? JsonArray } ?: run {
            errors += LayoutError("$path.components", "Thiếu danh sách components")
            return null
        }
        if (arr.size > MAX_COMPONENTS_PER_SCREEN) {
            errors += LayoutError("$path.components", "Quá ${MAX_COMPONENTS_PER_SCREEN} component")
        }
        val seen = mutableSetOf<String>()
        val nodes = arr.mapIndexedNotNull { i, item ->
            parseComponent("$path.components[$i]", item, errors)?.also { node ->
                if (!seen.add(node.id)) {
                    errors += LayoutError("$path.components[$i].id", "Trùng id \"${node.id}\"")
                }
            }
        }
        return ScreenLayout(nodes)
    }

    private fun parseComponent(path: String, el: JsonElement, errors: MutableList<LayoutError>): ComponentNode? {
        val obj = asObject(path, el, errors) ?: return null
        checkKeys(path, obj, componentKeys, errors)

        val id = obj["id"]?.let { string("$path.id", it, errors) }
        if (id == null) {
            errors += LayoutError("$path.id", "Thiếu id")
        } else if (!idRegex.matches(id) || id.length > 64) {
            errors += LayoutError("$path.id", "id không đúng định dạng")
        }

        val kindName = obj["kind"]?.let { string("$path.kind", it, errors) }
        val kind = kindName?.let { ComponentKind.fromWire(it) }
        if (kindName == null) {
            errors += LayoutError("$path.kind", "Thiếu kind")
        } else if (kind == null) {
            errors += LayoutError("$path.kind", "kind \"$kindName\" không hợp lệ")
        }

        val action = obj["action"]?.let { string("$path.action", it, errors) }
        if (action != null && !UiActionRegistry.isAllowed(action)) {
            errors += LayoutError("$path.action", "Action \"$action\" không được phép")
        }

        val props = mutableMapOf<String, JsonPrimitive>()
        obj["props"]?.let { propsEl ->
            val propsObj = asObject("$path.props", propsEl, errors)
            if (propsObj != null) {
                if (propsObj.size > MAX_PROPS_PER_COMPONENT) {
                    errors += LayoutError("$path.props", "Quá $MAX_PROPS_PER_COMPONENT prop")
                }
                for ((key, v) in propsObj) {
                    if (v is JsonPrimitive && v !is JsonNull) {
                        props[key] = v
                    } else {
                        errors += LayoutError("$path.props.$key", "Prop chỉ nhận chuỗi, số hoặc bool")
                    }
                }
            }
        }

        val x = obj["x"]?.let { bounded("$path.x", it, 0.0, 10000.0, errors) }
        val y = obj["y"]?.let { bounded("$path.y", it, 0.0, 10000.0, errors) }
        val w = obj["w"]?.let { dimension("$path.w", it, errors) }
        val h = obj["h"]?.let { dimension("$path.h", it, errors) }
        val z = obj["z"]?.let { integer("$path.z", it, errors) }?.also {
            if (it !in 0..1000) errors += LayoutError("$path.z", "z ngoài khoảng 0..1000")
        } ?: 0
        val visible = obj["visible"]?.let { bool("$path.visible", it, errors) } ?: true

        if (id == null || kind == null) return null
        return ComponentNode(id, kind, x, y, w, h, z, visible, action, props)
    }

    private fun parseTheme(path: String, el: JsonElement, errors: MutableList<LayoutError>): ThemeOverrides? {
        val obj = asObject(path, el, errors) ?: return null
        checkKeys(path, obj, themeKeys, errors)
        val primary = obj["primary"]?.let { hex("$path.primary", it, errors) }
        val secondary = obj["secondary"]?.let { hex("$path.secondary", it, errors) }
        val radius = obj["radius"]?.let { bounded("$path.radius", it, 0.0, 48.0, errors) }
        val glass = obj["glass"]?.let { bool("$path.glass", it, errors) }
        val textOpacity = obj["textOpacity"]?.let { bounded("$path.textOpacity", it, 0.0, 100.0, errors) }
        return ThemeOverrides(primary, secondary, radius, glass, textOpacity)
    }

    // ---- helpers ----

    private fun asObject(path: String, el: JsonElement, errors: MutableList<LayoutError>): JsonObject? {
        if (el is JsonObject) return el
        errors += LayoutError(path, "Cần là object")
        return null
    }

    private fun checkKeys(path: String, obj: JsonObject, allowed: Set<String>, errors: MutableList<LayoutError>) {
        for (key in obj.keys) {
            if (key !in allowed) errors += LayoutError("$path.$key", "Khóa không được phép")
        }
    }

    private fun string(path: String, el: JsonElement, errors: MutableList<LayoutError>): String? {
        val p = el as? JsonPrimitive
        if (p != null && p.isString) return p.contentOrNull
        errors += LayoutError(path, "Cần là chuỗi")
        return null
    }

    private fun bool(path: String, el: JsonElement, errors: MutableList<LayoutError>): Boolean? {
        val b = (el as? JsonPrimitive)?.booleanOrNull
        if (b != null) return b
        errors += LayoutError(path, "Cần là true hoặc false")
        return null
    }

    private fun integer(path: String, el: JsonElement, errors: MutableList<LayoutError>): Int? {
        val i = (el as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
        if (i != null) return i
        errors += LayoutError(path, "Cần là số nguyên")
        return null
    }

    private fun bounded(
        path: String, el: JsonElement, min: Double, max: Double, errors: MutableList<LayoutError>
    ): Double? {
        val d = (el as? JsonPrimitive)?.takeUnless { it.isString }?.doubleOrNull
        if (d == null) {
            errors += LayoutError(path, "Cần là số")
            return null
        }
        if (d < min || d > max) {
            errors += LayoutError(path, "Ngoài khoảng ${min.toInt()}..${max.toInt()}")
            return null
        }
        return d
    }

    private fun dimension(path: String, el: JsonElement, errors: MutableList<LayoutError>): Dimension? {
        val p = el as? JsonPrimitive
        if (p != null && p.isString && p.content == "fill") return Dimension.Fill
        return bounded(path, el, 0.0, 10000.0, errors)?.let { Dimension.Px(it) }
    }

    private fun hex(path: String, el: JsonElement, errors: MutableList<LayoutError>): String? {
        val s = string(path, el, errors) ?: return null
        if (hexRegex.matches(s)) return s
        errors += LayoutError(path, "Cần dạng #RRGGBB")
        return null
    }
}
