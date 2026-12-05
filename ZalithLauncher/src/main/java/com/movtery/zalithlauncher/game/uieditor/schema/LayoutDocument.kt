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

import kotlinx.serialization.json.JsonPrimitive

/** Phiên bản schema hiện tại. Đổi số này phải kèm migration. */
const val LAYOUT_SCHEMA_VERSION = 1

/** Giới hạn cứng, khớp `schema/layout.schema.json`. */
const val MAX_LAYOUT_BYTES = 256 * 1024
const val MAX_COMPONENTS_PER_SCREEN = 200
const val MAX_PROPS_PER_COMPONENT = 32

/** Màn hình được phép chỉnh ở v1. */
val EDITABLE_SCREENS: Set<String> = setOf("home")

enum class ComponentKind(val wire: String) {
    SIDEBAR("sidebar"),
    BUTTON("button"),
    ICON_BUTTON("icon_button"),
    CARD("card"),
    TEXT("text"),
    CONTAINER("container"),
    WIDGET("widget"),
    NAVIGATION_ITEM("navigation_item");

    companion object {
        fun fromWire(value: String): ComponentKind? = entries.firstOrNull { it.wire == value }
    }
}

/** Kích thước: số pixel logic, hoặc "fill" (lấp đầy vùng cha). */
sealed interface Dimension {
    data class Px(val value: Double) : Dimension
    data object Fill : Dimension
}

data class ComponentNode(
    val id: String,
    val kind: ComponentKind,
    val x: Double?,
    val y: Double?,
    val w: Dimension?,
    val h: Dimension?,
    val z: Int,
    val visible: Boolean,
    val action: String?,
    /** Chỉ giữ giá trị nguyên thủy (chuỗi, số, bool). Không lồng object/array. */
    val props: Map<String, JsonPrimitive>
)

data class ScreenLayout(val components: List<ComponentNode>)

data class ThemeOverrides(
    val primary: String?,
    val secondary: String?,
    val radius: Double?,
    val glass: Boolean?,
    val textOpacity: Double?
)

data class LayoutDocument(
    val schemaVersion: Int,
    val themeId: String,
    val screens: Map<String, ScreenLayout>,
    val theme: ThemeOverrides?
)

/** Lỗi có đường dẫn (ví dụ `screens.home.components[2].id`) để hiện ở code editor. */
data class LayoutError(val path: String, val message: String)

/** Kết quả đọc file: hoặc có [document], hoặc có [errors]. Không bao giờ cả hai. */
sealed interface LayoutParseResult {
    data class Ok(val document: LayoutDocument) : LayoutParseResult
    data class Failed(val errors: List<LayoutError>) : LayoutParseResult
}
