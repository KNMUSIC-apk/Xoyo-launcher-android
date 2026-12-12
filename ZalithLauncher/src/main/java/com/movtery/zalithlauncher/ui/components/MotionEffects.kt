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
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.ui.theme.MotionPrefs
import com.movtery.zalithlauncher.ui.theme.motionTween
import kotlinx.coroutines.launch

/**
 * Co nhẹ khi nhấn (lò xo), trả về kích thước khi thả.
 * Không nuốt sự kiện chạm nên nút bên trong vẫn nhận nhấn bình thường.
 * Tắt khi bật "Giảm chuyển động".
 */
fun Modifier.pressScale(pressedScale: Float = 0.97f): Modifier = composed {
    val reduced = MotionPrefs.spec.reduced
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    this
        .graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
        .pointerInput(reduced, pressedScale) {
            if (reduced) return@pointerInput
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                scope.launch {
                    scale.animateTo(
                        pressedScale,
                        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
                    )
                }
                waitForUpOrCancellation()
                scope.launch {
                    scale.animateTo(
                        1f,
                        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
                    )
                }
            }
        }
}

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
