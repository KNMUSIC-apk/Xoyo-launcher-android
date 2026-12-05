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

package com.movtery.zalithlauncher.game.uieditor.actions

/**
 * Danh sách action được phép gán cho component ở v1: chỉ điều hướng.
 * Tên là chuỗi cố định trong file JSON. Không bao giờ dùng tên class hay reflection.
 */
object UiActionRegistry {
    const val NONE = "NONE"

    private val navigation: Set<String> = setOf(
        "NAVIGATE_HOME",
        "NAVIGATE_LIBRARY",
        "NAVIGATE_VERSIONS",
        "NAVIGATE_SETTINGS",
        "NAVIGATE_CONTENT_MODS",
        "NAVIGATE_DOWNLOAD"
    )

    val allowed: Set<String> = navigation + NONE

    fun isAllowed(name: String): Boolean = name in allowed
}
