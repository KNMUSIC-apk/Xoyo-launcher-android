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

package com.movtery.zalithlauncher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.ui.theme.MotionPrefs
import com.movtery.zalithlauncher.ui.theme.motionTween

/**
 * Hiện dần và trượt nhẹ từ dưới lên, mỗi mục trễ thêm một chút theo [index].
 * Chỉ chạy một lần khi mục xuất hiện lần đầu.
 */
@Composable
fun Modifier.staggeredEntrance(index: Int, stepMillis: Int = 40): Modifier {
    val reduced = MotionPrefs.spec.reduced
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = motionTween<Float>(
                durationMillis = 260,
                delayMillis = index.coerceIn(0, 8) * stepMillis
            )
        )
    }
    return this.graphicsLayer {
        alpha = progress.value
        translationY = if (reduced) 0f else (1f - progress.value) * 12.dp.toPx()
    }
}
