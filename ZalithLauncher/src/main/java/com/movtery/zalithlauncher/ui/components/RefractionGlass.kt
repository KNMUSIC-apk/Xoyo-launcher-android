/*
 * Adapted from Cryogenic Launcher, CryoLiquidGlass.kt, commit
 * c6f95e0ea689194e95ebbf14835f6b763630548a, GPL-3.0-or-later.
 * https://github.com/RussoViller/Cryogenic-Launcher
 * XOYO changes: opt-in, static image only, window isolation, bounded effects and fallback.
 */
package com.movtery.zalithlauncher.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.os.IBinder
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.findNearestAncestor
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.min

/** One source in the main activity; never sample across activity/dialog windows. */
internal object RefractionBackdrop {
    var layer by mutableStateOf<GraphicsLayer?>(null)
        private set
    var origin by mutableStateOf(Offset.Zero)
        private set
    var token by mutableStateOf<IBinder?>(null)
        private set
    var failed by mutableStateOf(false)
        private set
    private var owner: Any? = null

    fun publish(source: Any, value: GraphicsLayer, position: Offset, window: IBinder?) {
        owner = source
        if (layer !== value) layer = value
        if (origin != position) origin = position
        if (token !== window) token = window
    }
    fun withdraw(source: Any) {
        if (owner !== source) return
        owner = null; layer = null; token = null
    }
    fun disableForSession() { failed = true }
    fun available(view: View): Boolean = Build.VERSION.SDK_INT >= 33 && !failed && layer != null &&
        token != null && token === view.windowToken
}

/** Caller enables this only for a static wallpaper and an explicit opt-in. */
internal fun Modifier.refractionSource(enabled: Boolean): Modifier =
    if (enabled && Build.VERSION.SDK_INT >= 33) this then SourceElement else this

private data object SourceElement : ModifierNodeElement<SourceNode>() {
    override fun create() = SourceNode()
    override fun update(node: SourceNode) = Unit
}

private class SourceNode : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode, CompositionLocalConsumerModifierNode {
    private var context: GraphicsContext? = null
    private var layer: GraphicsLayer? = null
    private var origin = Offset.Zero
    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val position = coordinates.positionOnScreen()
        if (position.isSpecified && origin != position) { origin = position; invalidateDraw() }
    }
    override fun ContentDrawScope.draw() {
        if (RefractionBackdrop.failed) { drawContent(); return }
        val target = layer ?: currentValueOf(LocalGraphicsContext).let { graphics ->
            context = graphics
            graphics.createGraphicsLayer().also { layer = it }
        }
        target.record { this@draw.drawContent() }
        drawLayer(target)
        RefractionBackdrop.publish(this@SourceNode, target, origin, currentValueOf(LocalView).windowToken)
    }
    override fun onDetach() {
        RefractionBackdrop.withdraw(this)
        layer?.let { context?.releaseGraphicsLayer(it) }
        layer = null; context = null
    }
}

private object LensKey
internal fun Modifier.refractionLens(shape: Shape): Modifier =
    if (Build.VERSION.SDK_INT >= 33) this then LensElement(shape) else this

private data class LensElement(val shape: Shape) : ModifierNodeElement<LensNode>() {
    override fun create() = LensNode(shape)
    override fun update(node: LensNode) { node.shape = shape; node.invalidateDraw() }
}

private class LensNode(var shape: Shape) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode,
    CompositionLocalConsumerModifierNode, TraversableNode {
    override val traverseKey: Any get() = LensKey
    private var nested = false
    private var otherWindow = false
    private var context: GraphicsContext? = null
    private var lens: GraphicsLayer? = null
    private var origin = Offset.Zero
    private var positioned = false

    override fun onAttach() {
        nested = findNearestAncestor(this) != null
        otherWindow = runCatching {
            val view = currentValueOf(LocalView)
            var context: android.content.Context? = view.context
            while (context is android.content.ContextWrapper && context !is android.app.Activity) context = context.baseContext
            val decor = (context as? android.app.Activity)?.window?.decorView
            decor == null || view.rootView !== decor
        }.getOrDefault(true)
    }
    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val position = coordinates.positionOnScreen()
        if (position.isSpecified && (!positioned || origin != position)) {
            origin = position; positioned = true; invalidateDraw()
        }
    }
    override fun ContentDrawScope.draw() {
        val view = currentValueOf(LocalView)
        val background = RefractionBackdrop.layer
        if (nested || otherWindow || !positioned || background == null || !RefractionBackdrop.available(view) || size.minDimension <= 1f) {
            drawContent(); return
        }
        val width = size.width.toInt()
        val height = size.height.toInt()
        if (width <= 1 || height <= 1) { drawContent(); return }
        val outline = shape.createOutline(size, layoutDirection, this)
        val radius = if (outline is Outline.Rounded) outline.roundRect.topLeftCornerRadius.x else 0f
        val edge = min(24.dp.toPx(), min(width, height) * .34f).coerceAtLeast(2f)
        val frost = 3.dp.toPx()
        val effect = if (Build.VERSION.SDK_INT >= 33) runCatching {
            RefractionEffects.get(width, height, radius.coerceIn(0f, min(width, height) / 2f), edge, frost)
        }.getOrElse { RefractionBackdrop.disableForSession(); null } else null
        if (effect == null) { drawContent(); return }
        val target = lens ?: currentValueOf(LocalGraphicsContext).let { graphics ->
            context = graphics
            graphics.createGraphicsLayer().also { lens = it }
        }
        target.renderEffect = effect
        val from = RefractionBackdrop.origin
        target.record(IntSize(width, height)) {
            translate(from.x - origin.x, from.y - origin.y) { drawLayer(background) }
        }
        drawLayer(target)
        drawContent()
    }
    override fun onDetach() {
        lens?.let { context?.releaseGraphicsLayer(it) }
        lens = null; context = null; positioned = false
    }
}

/** Each cached effect owns its shader/uniforms; the key includes all effect parameters. */
private object RefractionEffects {
    private data class Key(val width: Int, val height: Int, val radius: Float, val edge: Float, val frost: Float)
    private val cache = object : LinkedHashMap<Key, androidx.compose.ui.graphics.RenderEffect>(16, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, androidx.compose.ui.graphics.RenderEffect>?) = size > 24
    }
    @RequiresApi(33)
    fun get(width: Int, height: Int, radius: Float, edge: Float, frost: Float): androidx.compose.ui.graphics.RenderEffect {
        val key = Key(width, height, radius, edge, frost)
        cache[key]?.let { return it }
        val shader = RuntimeShader(REFRACTION_SHADER)
        shader.setFloatUniform("size", width.toFloat(), height.toFloat())
        shader.setFloatUniform("radius", radius)
        shader.setFloatUniform("edge", edge)
        shader.setFloatUniform("strength", edge * .7f)
        shader.setFloatUniform("dispersion", .12f)
        val lens = RenderEffect.createRuntimeShaderEffect(shader, "content")
        val blur = RenderEffect.createBlurEffect(frost, frost, Shader.TileMode.CLAMP)
        return RenderEffect.createChainEffect(lens, blur).asComposeRenderEffect().also { cache[key] = it }
    }
}
private const val REFRACTION_SHADER = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float edge;
uniform float strength;
uniform float dispersion;

half4 main(float2 p) {
    float2 c = size * 0.5;
    float2 rel = p - c;
    float2 q = abs(rel) - (c - float2(radius));
    float outside = length(max(q, float2(0.0)));
    float d = outside + min(max(q.x, q.y), 0.0) - radius;
    float inside = -d;
    float t = clamp(1.0 - inside / edge, 0.0, 1.0);

    float2 s = float2(rel.x >= 0.0 ? 1.0 : -1.0, rel.y >= 0.0 ? 1.0 : -1.0);
    float2 n;
    if (q.x > 0.0 && q.y > 0.0) {
        n = normalize(q) * s;
    } else if (q.x > q.y) {
        n = float2(s.x, 0.0);
    } else {
        n = float2(0.0, s.y);
    }

    float bend = 1.0 - sqrt(max(1.0 - t * t, 0.0));
    float2 off = -n * strength * bend;

    half4 g = content.eval(p + off);
    half4 r = content.eval(p + off * (1.0 + dispersion));
    half4 b = content.eval(p + off * (1.0 - dispersion));
    half4 col = half4(r.r, g.g, b.b, g.a);

    float rim = smoothstep(0.55, 1.0, t);
    float lit = clamp(dot(n, normalize(float2(-0.6, -1.0))), 0.0, 1.0);
    float back = clamp(dot(n, normalize(float2(0.6, 1.0))), 0.0, 1.0);
    half glow = half(rim * (lit * lit * 0.42 + back * back * 0.16));
    col.rgb = col.rgb + half3(glow) * col.a + half3(glow * 0.35);
    col.a = max(col.a, glow);
    // fora do retângulo arredondado não desenha nada (borda suavizada em 1 px): sem isso os cantos
    // mostravam um quadrado reto e bem transparente (fundo refratado + brilho da borda)
    half cover = half(clamp(0.5 - d, 0.0, 1.0));
    return col * cover;
}
"""

