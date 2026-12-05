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

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/**
 * Đưa file từ phiên bản cũ lên [LAYOUT_SCHEMA_VERSION].
 * Mỗi bước `v -> v+1` là một hàm trong [steps]. Hiện chỉ có v1, nên chưa có bước nào.
 */
object LayoutMigrations {

    sealed interface Result {
        data class Ok(val root: JsonElement) : Result
        data class Failed(val error: LayoutError) : Result
    }

    private val steps: Map<Int, (JsonObject) -> JsonObject> = emptyMap()

    fun toCurrent(root: JsonElement): Result {
        val obj = root as? JsonObject
            ?: return Result.Failed(LayoutError("$", "Cần là object"))
        val versionEl = obj["schemaVersion"] as? JsonPrimitive
            ?: return Result.Failed(LayoutError("$.schemaVersion", "Thiếu schemaVersion"))
        var version = versionEl.intOrNull
            ?: return Result.Failed(LayoutError("$.schemaVersion", "schemaVersion phải là số nguyên"))

        if (version > LAYOUT_SCHEMA_VERSION) {
            return Result.Failed(
                LayoutError("$.schemaVersion", "File tạo bởi phiên bản mới hơn ($version). Hãy cập nhật launcher")
            )
        }
        if (version < 1) {
            return Result.Failed(LayoutError("$.schemaVersion", "schemaVersion không hợp lệ: $version"))
        }

        var current: JsonObject = obj
        while (version < LAYOUT_SCHEMA_VERSION) {
            val step = steps[version]
                ?: return Result.Failed(LayoutError("$.schemaVersion", "Không có migration từ $version"))
            current = step(current)
            version++
        }
        return Result.Ok(current)
    }
}
