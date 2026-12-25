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

package com.movtery.layer_controller.observable

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.movtery.layer_controller.data.ButtonPosition
import com.movtery.layer_controller.data.ButtonSize
import com.movtery.layer_controller.data.NormalData
import com.movtery.layer_controller.data.VisibilityType
import com.movtery.layer_controller.data.cloneNew
import com.movtery.layer_controller.data.filterValidEvent
import com.movtery.layer_controller.event.ClickEvent
import com.movtery.layer_controller.event.EventHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 可观察的NormalData包装类
 */
class ObservableNormalData(data: NormalData) : ObservableWidget() {
    val text = ObservableTranslatableString(data.text)
    val uuid: String = data.uuid
    var position by mutableStateOf(data.position)
    var buttonSize by mutableStateOf(data.buttonSize)
    var buttonStyle by mutableStateOf(data.buttonStyle)
    var textAlignment by mutableStateOf(data.textAlignment)
    var textBold by mutableStateOf(data.textBold)
    var textItalic by mutableStateOf(data.textItalic)
    var textUnderline by mutableStateOf(data.textUnderline)
    var visibilityType by mutableStateOf(data.visibilityType)
    var clickEvents by mutableStateOf(data.clickEvents)
    var isSwipple by mutableStateOf(data.isSwipple)
    var isPenetrable by mutableStateOf(data.isPenetrable)
    var isToggleable by mutableStateOf(data.isToggleable)
    var sequenceHoldRepeat by mutableStateOf(data.sequenceHoldRepeat)

    override val behavior: InteractionBehavior
        get() = InteractionBehavior.from(
            isSwipple = isSwipple,
            isToggleable = isToggleable
        )

    /**
     * 当前是否处于按下状态
     */
    var isPressed by mutableStateOf(false)
        private set

    /** 事件链（宏）的协程作用域，仅在需要重复/延迟/按住循环时使用 */
    private val macroScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }
    private var macroJob: Job? = null

    private fun ClickEvent.isTapStep(): Boolean =
        type == ClickEvent.Type.Key ||
            (type == ClickEvent.Type.LauncherEvent && key in MOUSE_BUTTON_KEYS)

    /** 是否启用宏执行：任一步骤设了重复/延迟，或开启了按住循环 */
    private fun isMacroEnabled(): Boolean =
        sequenceHoldRepeat || clickEvents.any { it.repeatCount > 1 || it.delayMs > 0 }

    private fun startMacro(
        eventHandler: EventHandler,
        allLayers: List<ObservableControlLayer>
    ) {
        if (macroJob?.isActive == true) return
        macroJob = macroScope.launch {
            runMacroSequence(eventHandler, allLayers)
        }
    }

    /**
     * 执行有序链：每个步骤按自己的重复次数"点击"（按下→抬起）；
     * 同一步骤第 2 次起点击前，先把该步骤之前的所有步骤再执行一遍，
     * 因此 "1 → 右键 → 2 → 左键×2" 等价于 "放置 → 打击" 整套动作重复 2 次。
     * 每步 delayMs 为该步每次点击后等待的毫秒数。
     * 开启 [sequenceHoldRepeat] 时整条链循环执行，放开按钮立刻停在当前一步。
     */
    private suspend fun runMacroSequence(
        eventHandler: EventHandler,
        allLayers: List<ObservableControlLayer>
    ) {
        val steps = clickEvents
        if (steps.isEmpty()) return

        suspend fun exec(upto: Int) {
            for (index in 0..upto) {
                val step = steps[index]
                val repeats = step.repeatCount.coerceIn(1, 99)
                for (round in 0 until repeats) {
                    if (round > 0) exec(index - 1)
                    tapMacroStep(step, eventHandler, allLayers)
                    if (step.delayMs > 0) delay(step.delayMs.toLong())
                    if (sequenceHoldRepeat && !isPressed) return
                }
            }
        }

        if (sequenceHoldRepeat) {
            while (isPressed) {
                exec(steps.lastIndex)
            }
        } else {
            exec(steps.lastIndex)
        }
    }

    private suspend fun tapMacroStep(
        step: ClickEvent,
        eventHandler: EventHandler,
        allLayers: List<ObservableControlLayer>
    ) {
        if (step.isTapStep()) {
            var downSent = false
            try {
                eventHandler.onKeyPressed(listOf(step), true)
                downSent = true
                delay(25)
            } finally {
                // 被取消（放开按钮/关闭切换）时也要补发抬起，避免按键卡住
                if (downSent) eventHandler.onKeyPressed(listOf(step), false)
            }
        } else {
            eventHandler.onKeyPressed(listOf(step), true) { event ->
                eventHandler.onSwitchLayer(
                    clickEvent = event,
                    allLayers = allLayers,
                    switch = { layer -> layer.hide = !layer.hide },
                    show = { layer -> layer.hide = false },
                    hide = { layer -> layer.hide = true }
                )
                true
            }
        }
    }

    private companion object {
        val MOUSE_BUTTON_KEYS = setOf(
            "GLFW_MOUSE_BUTTON_LEFT",
            "GLFW_MOUSE_BUTTON_MIDDLE",
            "GLFW_MOUSE_BUTTON_RIGHT"
        )
    }

    /**
     * 开始触摸事件处理
     */
    private fun pressStart(
        eventHandler: EventHandler,
        allLayers: List<ObservableControlLayer>
    ) {
        when (behavior) {
            is InteractionBehavior.Toggle -> isPressed = !isPressed
            else -> {
                if (isPressed) return
                isPressed = true
            }
        }
        if (isMacroEnabled()) {
            if (isPressed) {
                startMacro(eventHandler, allLayers)
            } else {
                macroJob?.cancel()
                macroJob = null
            }
            return
        }
        eventHandler.onKeyPressed(clickEvents, isPressed) { event ->
            eventHandler.onSwitchLayer(
                clickEvent = event,
                allLayers = allLayers,
                switch = { layer ->
                    layer.hide = !layer.hide
                },
                show = { layer ->
                    layer.hide = false
                },
                hide = { layer ->
                    layer.hide = true
                }
            )
            true
        }
    }

    override val internalRenderPosition: ButtonPosition
        get() = position

    override fun putRenderPosition(position: ButtonPosition) {
        this.position = position
    }

    override fun putWidgetSize(size: ButtonSize) {
        this.buttonSize = size
    }

    override val styleId: String?
        get() = buttonStyle

    override val widgetSize: ButtonSize
        get() = buttonSize

    override fun onCompositionStart(eventHandler: EventHandler?) {

    }

    override fun onCompositionDispose(eventHandler: EventHandler?) {
        if (isMacroEnabled()) {
            isPressed = false
            macroJob?.cancel()
            macroJob = null
            return
        }
        if (isPressed) {
            //fix: 若本身未按下，不应该输出抬起事件
            isPressed = false
            eventHandler?.onKeyPressed(clickEvents, isPressed)
        }
    }

    override fun onCheckVisibilityType(): VisibilityType {
        return visibilityType
    }

    override fun supportsDeepTouchDetection(): Boolean {
        //如果有不可穿透按钮，只保留最顶层的一个不可穿透按钮及其上层的所有可穿透按钮
        return !isSwipple || !(isSwipple && isPenetrable)
    }

    override fun canProcess(): Boolean {
        //作为特性存在，筛除即可穿透又可滑动的按钮
        //因为我发现我怎么都修不好:(
        return isPenetrable && isSwipple
    }

    override fun onTouchEvent(
        eventHandler: EventHandler,
        allLayers: List<ObservableControlLayer>,
        activeWidgets: List<ObservableWidget>,
        addThis: () -> Unit,
        consumeEvent: (Boolean) -> Unit
    ) {
        if (activeWidgets.isEmpty()) {
            //新的按下事件
            addThis()
            consumeEvent(!isPenetrable)
            pressStart(eventHandler, allLayers)
        } else if (this !in activeWidgets && behavior.canBeSwipedTo) {
            //滑动联动
            //该控件允许被滑入，且活跃控件中无阻止滑动链的类型
            if (activeWidgets.none { it.behavior.blocksSwipeChain }) {
                addThis()
                pressStart(eventHandler, allLayers)
            }
        }
    }

    override fun isReleaseOnOutOfBounds(): Boolean = behavior.releaseOnOutOfBounds

    override fun onPointerBackInBounds(
        eventHandler: EventHandler,
        allLayers: List<ObservableControlLayer>
    ) {
        if (behavior.releaseOnOutOfBounds) {
            pressStart(eventHandler, allLayers)
        }
    }

    override fun onReleaseEvent(
        eventHandler: EventHandler,
        allLayers: List<ObservableControlLayer>
    ) {
        if (isMacroEnabled()) {
            if (behavior is InteractionBehavior.Toggle) return
            isPressed = false
            if (sequenceHoldRepeat) {
                // 按住循环：放开即在当前步停下（job 取消后点击的抬起仍由 finally 补发）
                macroJob?.cancel()
                macroJob = null
            }
            return
        }
        if (behavior is InteractionBehavior.Toggle || !isPressed) return
        isPressed = false
        eventHandler.onKeyPressed(clickEvents, isPressed)
    }

    fun addEvent(event: ClickEvent) {
        if (clickEvents.none { it.type == event.type && it.key == event.key }) {
            clickEvents = clickEvents + event
        }
    }

    fun removeEvent(event: ClickEvent) {
        removeEvent(event.type, event.key)
    }

    fun removeEvent(eventType: ClickEvent.Type, key: String) {
        clickEvents = clickEvents.filterNot { it.type == eventType && it.key == key }
    }

    /**
     * 移除所有匹配类型的点击事件
     */
    fun removeAllEvent(eventType: ClickEvent.Type) {
        clickEvents = clickEvents.filterNot { it.type == eventType }
    }

    fun removeAllEvent(events: Collection<ClickEvent>) {
        val keysToRemove = events.map { it.type to it.key }.toSet()
        clickEvents = clickEvents.filterNot { (it.type to it.key) in keysToRemove }
    }

    /**
     * 交换两个点击事件在列表中的位置（其余事件相对顺序不变）
     */
    fun swapEvent(first: ClickEvent, second: ClickEvent) {
        val firstIndex = clickEvents.indexOf(first)
        val secondIndex = clickEvents.indexOf(second)
        if (firstIndex < 0 || secondIndex < 0 || firstIndex == secondIndex) return
        clickEvents = clickEvents.toMutableList().apply {
            this[firstIndex] = second
            this[secondIndex] = first
        }
    }

    fun replaceEvent(oldEvent: ClickEvent, newEvent: ClickEvent) {
        val index = clickEvents.indexOfFirst { it.type == oldEvent.type && it.key == oldEvent.key }
        if (index >= 0) {
            clickEvents = clickEvents.toMutableList().apply { this[index] = newEvent }
        }
    }

    fun packNormal(): NormalData {
        return NormalData(
            text = text.pack(),
            uuid = uuid,
            position = position,
            buttonSize = buttonSize,
            buttonStyle = buttonStyle,
            textAlignment = textAlignment,
            textBold = textBold,
            textItalic = textItalic,
            textUnderline = textUnderline,
            visibilityType = visibilityType,
            _clickEvents = clickEvents.filterValidEvent(),
            isSwipple = isSwipple,
            isPenetrable = isPenetrable,
            isToggleable = isToggleable,
            sequenceHoldRepeat = sequenceHoldRepeat
        )
    }
}

fun ObservableNormalData.cloneNormal(): ObservableNormalData {
    return ObservableNormalData(packNormal().cloneNew())
}