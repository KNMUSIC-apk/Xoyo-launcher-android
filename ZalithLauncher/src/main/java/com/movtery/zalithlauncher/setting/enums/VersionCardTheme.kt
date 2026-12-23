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
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.setting.enums

/**
 * XOYO: nền thẻ phiên bản hiện tại ở sảnh, đổi vòng bằng nút Sparkles.
 * DEFAULT dùng màu bề mặt mặc định; VIOLET..SUNSET là gradient (kèm vệt
 * sáng quét ngang cho nhóm gradient); các mục còn lại là lớp hiệu ứng
 * động riêng (sóng pixel, cực quang, sao đêm, than hồng, cầu vồng xoay).
 */
enum class VersionCardTheme {
    DEFAULT,
    VIOLET,
    GOLD,
    VERDANT,
    OCEAN,
    PIXEL_RIPPLE,
    AURORA,
    STARFIELD,
    SUNSET,
    EMBER,
    RAINBOW
}
