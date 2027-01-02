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

package com.movtery.zalithlauncher.setting.enums

import androidx.annotation.StringRes
import com.movtery.zalithlauncher.R

/**
 * XOYO (XLPE): chính sách swap interval theo renderer.
 * [envValue] là giá trị gửi xuống tầng native qua biến môi trường
 * XOYO_SWAP_POLICY; DEFAULT gửi null (không đặt biến) và tầng native giữ
 * nguyên ngữ nghĩa legacy gồm cả toggle vsyncInZink hiện có.
 *
 * LOW_LATENCY ép interval 0 (surface async) — opt-in, có thể xé hình và
 * không đảm bảo tăng FPS. POWER_SAVING ép interval 1 (kẹp theo tốc độ làm
 * tươi màn hình). ADAPTIVE tôn trọng game nhưng kẹp interval 1 khi máy nóng.
 * Không chính sách nào áp cho renderer Vulkan thuần.
 */
enum class XlpeSwapPolicy(
    @StringRes val textRes: Int,
    val envValue: String?
) {
    DEFAULT(R.string.settings_xlpe_swap_default, null),
    LOW_LATENCY(R.string.settings_xlpe_swap_low_latency, "low_latency"),
    POWER_SAVING(R.string.settings_xlpe_swap_power_saving, "power_saving"),
    ADAPTIVE(R.string.settings_xlpe_swap_adaptive, "adaptive")
}
