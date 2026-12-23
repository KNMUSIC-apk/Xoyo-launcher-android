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
 * XOYO: chính sách CPU affinity của XACS (Xoyo Adaptive CPU Scheduler).
 * [nativeId] là giá trị gửi xuống tầng native qua JNI (khớp enum
 * AffinityPolicy trong AdaptiveScheduler.h).
 *
 * AUTO giữ nguyên hành vi mặc định hiện tại: ưu tiên ADPF; affinity chỉ
 * được thử (với cổng bằng chứng + rollback) trên backend legacy không có
 * ADPF. BALANCED không bao giờ pin luồng. PERFORMANCE cho phép thử cả trên
 * backend hiện đại. THERMAL_AWARE chỉ thử khi máy mát (nhiệt độ NONE) và
 * đóng ADPF sớm hơn khi nóng.
 */
enum class XacsAffinityPolicy(
    @StringRes val textRes: Int,
    val nativeId: Int
) {
    AUTO(R.string.settings_xoyo_affinity_auto, 0),
    BALANCED(R.string.settings_xoyo_affinity_balanced, 1),
    PERFORMANCE(R.string.settings_xoyo_affinity_performance, 2),
    THERMAL_AWARE(R.string.settings_xoyo_affinity_thermal_aware, 3)
}
