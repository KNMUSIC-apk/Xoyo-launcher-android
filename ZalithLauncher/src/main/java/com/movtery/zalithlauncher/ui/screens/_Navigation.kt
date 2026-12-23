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

package com.movtery.zalithlauncher.ui.screens

import com.movtery.zalithlauncher.ui.theme.motionTween

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import com.movtery.zalithlauncher.ui.theme.MotionPrefs
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.scene.Scene
import com.movtery.zalithlauncher.setting.LauncherSettings
import com.movtery.zalithlauncher.utils.animation.SwapClock
import com.movtery.zalithlauncher.utils.animation.SwapTimeline
import kotlin.reflect.KClass

/**
 * 兼容嵌套NavDisplay的返回事件处理
 */
fun <E: TitledNavKey> onBack(currentBackStack: NavBackStack<E>) {
    popOneStep(currentBackStack)
}

/**
 * XOYO: ngăn xếp còn lịch sử để lùi bên trong hay không, kể cả trong màn hình con lồng nhiều tầng.
 * Chỉ còn một màn hình gốc và không có màn hình con nào còn lịch sử thì trả về false.
 */
fun NavBackStack<*>.hasInnerHistory(): Boolean {
    if (size > 1) return true
    val top = lastOrNull()
    return top is BackStackNavKey<*> && top.backStack.hasInnerHistory()
}

/**
 * XOYO: lùi đúng một bước ở tầng sâu nhất còn lịch sử, không xóa cả màn hình cha.
 * Ví dụ: Tải xuống → Mod → chi tiết mod, nhấn Lùi sẽ về danh sách mod chứ không về sảnh.
 */
private fun popOneStep(stack: NavBackStack<*>) {
    when (val key = stack.lastOrNull()) {
        //普通的屏幕，直接退出当前堆栈的上层
        is NormalNavKey -> stack.removeLastOrNull()
        is BackStackNavKey<*> -> {
            if (key.backStack.hasInnerHistory()) {
                //XOYO: stack con còn lịch sử thì lùi bên trong nó (có thể xuống tiếp tầng dưới)
                popOneStep(key.backStack)
            } else {
                //嵌套屏幕的堆栈处于最后一个屏幕的状态，退出当前堆栈的上层
                stack.removeLastOrNull()
            }
        }
        else -> stack.removeLastOrNull()
    }
}

fun <E: TitledNavKey> NavBackStack<E>.navigateOnce(key: E) {
    if (key == lastOrNull()) return //防止反复加载
    clearWith(key)
}

fun <E: TitledNavKey> NavBackStack<E>.navigateTo(screenKey: E, useClassEquality: Boolean = false) {
    val current = lastOrNull()
    if (useClassEquality) {
        if (current != null && screenKey::class == current::class) return //防止反复加载
    } else {
        if (screenKey == current) return //防止反复加载
    }
    add(screenKey)
}

fun <E: TitledNavKey> NavBackStack<E>.removeAndNavigateTo(remove: KClass<*>, screenKey: E, useClassEquality: Boolean = false) {
    removeIf { key ->
        key::class == remove
    }
    navigateTo(screenKey, useClassEquality)
}

fun <E: TitledNavKey> NavBackStack<E>.removeAndNavigateTo(removes: List<KClass<*>>, screenKey: E, useClassEquality: Boolean = false) {
    removeIf { key ->
        key::class in removes
    }
    navigateTo(screenKey, useClassEquality)
}

/**
 * 清除所有栈，并加入指定的key
 */
fun <E: TitledNavKey> NavBackStack<E>.clearWith(navKey: E) {
    val targetClass = navKey::class.java
    if (none { it::class.java == targetClass }) {
        //提前加入，避免让 Nav3 看到空帧
        add(navKey)
    }
    removeIf { it::class.java != targetClass }
}

/**
 * 清除指定的key
 */
fun <E: TitledNavKey> NavBackStack<E>.clearKeys(vararg navKeys: E) {
    val classes = navKeys.map { it::class.java }
    removeIf { it::class.java in classes }
}

fun <E: TitledNavKey> NavBackStack<E>.addIfEmpty(navKey: E) {
    if (isEmpty()) {
        add(navKey)
    }
}

@Composable
fun rememberSwapTween(): FiniteAnimationSpec<Float> {
    val level = LauncherSettings.launcherAnimateSpeedLevel.state
    return remember(level) {
        motionTween(durationMillis = SwapTimeline.time(SwapTimeline.CONTENT_BASE))
    }
}

/**
 * 串行页面切换编排
 */
@Composable
fun <T : Any> rememberTransitionSpec(): AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform {
    val level = LauncherSettings.launcherAnimateSpeedLevel.state
    return remember(level) {
        val transform: AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform = {
            val window = SwapClock.record(initialState, targetState)
            val reduced = MotionPrefs.spec.reduced || SwapTimeline.isSwapClosed()
            if (reduced) {
                ContentTransform(
                    fadeIn(animationSpec = snap(delayMillis = window.enterDelayMillis)),
                    fadeOut(animationSpec = snap(delayMillis = window.exitDelayMillis)),
                )
            } else {
                // Thêm zoom như Effects (scaleIn/scaleOut) cùng fade và trượt,
                // giữ nguyên độ trễ SwapClock và thời lượng theo mức tốc độ hoạt ảnh.
                ContentTransform(
                    fadeIn(animationSpec = motionTween(durationMillis = 220, delayMillis = window.enterDelayMillis)) +
                        slideInHorizontally(animationSpec = motionTween(durationMillis = 280, delayMillis = window.enterDelayMillis)) { it / 24 } +
                        scaleIn(animationSpec = motionTween(durationMillis = 280, delayMillis = window.enterDelayMillis), initialScale = 0.97f),
                    fadeOut(animationSpec = motionTween(durationMillis = 180)) +
                        slideOutHorizontally(animationSpec = motionTween(durationMillis = 180)) { -it / 36 } +
                        scaleOut(animationSpec = motionTween(durationMillis = 180), targetScale = 0.98f),
                )
            }
        }
        transform
    }
}