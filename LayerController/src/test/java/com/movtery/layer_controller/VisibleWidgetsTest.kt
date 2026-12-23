package com.movtery.layer_controller

import com.movtery.layer_controller.data.CenterPosition
import com.movtery.layer_controller.data.DefaultSize
import com.movtery.layer_controller.data.HideLayerWhen
import com.movtery.layer_controller.data.NormalData
import com.movtery.layer_controller.data.VisibilityType
import com.movtery.layer_controller.data.lang.EmptyTranslatableString
import com.movtery.layer_controller.layout.ControlLayer
import com.movtery.layer_controller.observable.ObservableControlLayer
import com.movtery.layer_controller.observable.ObservableWidget
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class VisibleWidgetsTest {
    private fun button(id: String, visibility: VisibilityType) = NormalData(
        text = EmptyTranslatableString, uuid = id, position = CenterPosition, buttonSize = DefaultSize,
        visibilityType = visibility, isSwipple = false, isPenetrable = false, isToggleable = false
    )
    private fun layer(id: Int, buttons: List<NormalData>, visibility: VisibilityType = VisibilityType.ALWAYS) =
        ObservableControlLayer(ControlLayer(name = "$id", uuid = "$id", hide = false,
            hideWhenMouse = false, hideWhenGamepad = false, visibilityType = visibility, normalButtons = buttons))

    // The pre-change implementation is the ordering and filtering reference.
    private fun reference(layers: List<ObservableControlLayer>, mode: HideLayerWhen, grabbing: Boolean): List<ObservableWidget> {
        fun visible(v: VisibilityType) = v == VisibilityType.ALWAYS || (v == VisibilityType.IN_GAME && grabbing) || (v == VisibilityType.IN_MENU && !grabbing)
        return layers.filter { l ->
            !l.hide && visible(l.visibilityType) && when (mode) {
                HideLayerWhen.None -> true
                HideLayerWhen.WhenMouse -> !l.hideWhenMouse
                HideLayerWhen.WhenGamepad -> !l.hideWhenGamepad
                HideLayerWhen.Hidden -> false
            }
        }.flatMap { it.normalButtons.value.reversed() }.filter { it.canTouch() && visible(it.onCheckVisibilityType()) }
    }

    @Test fun preservesLayerOrderAndReverseButtonOrder() {
        val a = layer(1, listOf(button("a", VisibilityType.ALWAYS), button("b", VisibilityType.ALWAYS)))
        val b = layer(2, listOf(button("c", VisibilityType.ALWAYS), button("d", VisibilityType.ALWAYS)))
        assertEquals(listOf(a.normalButtons.value[1], a.normalButtons.value[0], b.normalButtons.value[1], b.normalButtons.value[0]),
            collectVisibleWidgets(listOf(a, b), HideLayerWhen.None, true))
    }

    @Test fun matchesOriginalAcrossVisibilityModesAndChanges() {
        val random = Random(7222)
        repeat(250) { n ->
            val layers = (0 until random.nextInt(0, 8)).map { i ->
                layer(i, (0 until random.nextInt(0, 10)).map { j -> button("$n-$i-$j", VisibilityType.entries.random(random)) }, VisibilityType.entries.random(random)).apply {
                    hide = random.nextBoolean(); hideWhenMouse = random.nextBoolean(); hideWhenGamepad = random.nextBoolean()
                }
            }
            for (mode in HideLayerWhen.entries) for (grabbing in listOf(false, true)) {
                assertEquals(reference(layers, mode, grabbing), collectVisibleWidgets(layers, mode, grabbing))
                // A previous pointer can switch a layer before the next pointer is processed.
                layers.firstOrNull()?.let { it.hide = !it.hide }
                assertEquals(reference(layers, mode, grabbing), collectVisibleWidgets(layers, mode, grabbing))
            }
        }
    }
}
