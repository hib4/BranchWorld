package id.branchworld.game.ui.world.onboarding

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import id.branchworld.game.domain.onboarding.Gesture
import id.branchworld.game.domain.onboarding.TourTarget
import id.branchworld.game.ui.theme.LocalUi
import id.branchworld.game.ui.theme.Wood
import id.branchworld.simulation.projection.CameraInput
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Where the interface drew each piece the tour may point at, in root coordinates, as the pieces report themselves.
 * Nothing is placed by hand-written coordinates: a piece that is not on screen simply has no entry.
 */
@Stable
internal class TourAnchors {
    private val bounds = mutableStateMapOf<TourTarget, Rect>()

    operator fun get(target: TourTarget): Rect? = bounds[target]

    fun report(target: TourTarget, rect: Rect) {
        if (bounds[target] != rect) bounds[target] = rect
    }

    fun forget(target: TourTarget) {
        bounds.remove(target)
    }
}

internal val LocalTourAnchors = staticCompositionLocalOf<TourAnchors?> { null }

/** Reports where this piece is drawn, so the tour can light it; forgets it when the piece leaves the screen. */
@Composable
internal fun Modifier.tourAnchor(target: TourTarget): Modifier {
    val anchors = LocalTourAnchors.current ?: return this
    DisposableEffect(anchors, target) { onDispose { anchors.forget(target) } }
    return onGloballyPositioned { anchors.report(target, it.boundsInRoot()) }
}

/** A slow breath from 0 to 1 and back, or a still middle when the player asked for less motion. */
@Composable
internal fun tourBreath(periodMillis: Int = 1400): State<Float> {
    val reduced = LocalUi.current.reducedMotion
    val still = remember { androidx.compose.runtime.mutableFloatStateOf(0.5f) }
    if (reduced) return still
    val transition = rememberInfiniteTransition()
    return transition.animateFloat(0f, 1f, infiniteRepeatable(tween(periodMillis, easing = LinearEasing), RepeatMode.Reverse))
}

private val Dim = Wood.Walnut.copy(alpha = 0.42f)

/**
 * Lights [target]: a warm walnut dim over everything else (only when [dim]), with the piece cut clear, and a breathing
 * leaf ring around it. It draws only; every touch and click passes through to the world and the pieces beneath.
 */
@Composable
internal fun TourSpotlight(target: Rect?, dim: Boolean, modifier: Modifier = Modifier) {
    if (target == null && !dim) return
    val breath = tourBreath()
    Canvas(modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        val radius = 16.dp.toPx()
        if (dim) drawRect(Dim)
        if (target == null) return@Canvas
        // A round peg gets a round light; blocks and boards get a rounded rectangle.
        val round = target.width <= 64.dp.toPx() && kotlin.math.abs(target.width - target.height) < 8.dp.toPx()
        val clear = target.inflate(if (round) 2.dp.toPx() else 6.dp.toPx())
        val corner = if (round) clear.minDimension / 2 else radius
        if (dim) drawRoundRect(Color.Transparent, clear.topLeft, clear.size, CornerRadius(corner), blendMode = BlendMode.Clear)
        val grow = (4 + 6 * breath.value).dp.toPx()
        val ring = clear.inflate(grow)
        drawRoundRect(Wood.BeechLight.copy(alpha = 0.55f * (1f - breath.value * 0.5f)), ring.topLeft, ring.size,
            CornerRadius(corner + grow), style = Stroke(6.dp.toPx()))
        drawRoundRect(Wood.Leaf.copy(alpha = 0.95f - breath.value * 0.45f), ring.topLeft, ring.size,
            CornerRadius(corner + grow), style = Stroke(3.dp.toPx()))
    }
}

/** A breathing leaf ring drawn around this piece itself: for a single piece outside the world, such as the title's. */
@Composable
internal fun Modifier.tourGlow(on: Boolean): Modifier {
    if (!on) return this
    val breath = tourBreath()
    return drawBehind {
        val grow = (3 + 5 * breath.value).dp.toPx()
        val rect = Rect(Offset.Zero, size).inflate(grow)
        drawRoundRect(Wood.Leaf.copy(alpha = 0.9f - breath.value * 0.45f), rect.topLeft, rect.size,
            CornerRadius(18.dp.toPx() + grow), style = Stroke(3.dp.toPx()))
    }
}

/**
 * A small drawn hand showing how to move the camera: a mouse with the button or wheel to use, or fingertips sliding,
 * pinching or turning. It moves gently unless the player asked for less motion.
 */
@Composable
internal fun GestureGlyph(gesture: Gesture, input: CameraInput, modifier: Modifier = Modifier) {
    val phase = tourBreath(1600)
    Canvas(modifier) {
        val t = phase.value
        if (input == CameraInput.Touch) touchGlyph(gesture, t) else mouseGlyph(gesture, t)
    }
}

private fun DrawScope.fingertip(center: Offset) {
    drawCircle(Wood.Shadow, radius = 9.dp.toPx(), center = center + Offset(0f, 2.dp.toPx()))
    drawCircle(Wood.BeechLight, radius = 9.dp.toPx(), center = center)
    drawCircle(Wood.Leaf, radius = 6.dp.toPx(), center = center)
}

private fun DrawScope.trail(from: Offset, to: Offset) {
    drawLine(Wood.WalnutSoft.copy(alpha = 0.45f), from, to, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
}

private fun DrawScope.touchGlyph(gesture: Gesture, t: Float) {
    val c = center
    val reach = size.minDimension * 0.32f
    when (gesture) {
        Gesture.Turn -> {
            // One finger sweeping along an arc, with the arc it leaves behind.
            val sweep = 140f
            val start = 200f
            val path = Path()
            for (i in 0..24) {
                val a = (start + sweep * i / 24f) * PI.toFloat() / 180f
                val p = Offset(c.x + cos(a) * reach * 1.3f, c.y + sin(a) * reach * 0.7f + reach * 0.5f)
                if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            drawPath(path, Wood.WalnutSoft.copy(alpha = 0.4f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            val a = (start + sweep * t) * PI.toFloat() / 180f
            fingertip(Offset(c.x + cos(a) * reach * 1.3f, c.y + sin(a) * reach * 0.7f + reach * 0.5f))
        }
        Gesture.Zoom -> {
            // Two fingers pinching apart along a diagonal.
            val spread = reach * (0.35f + 0.65f * t)
            val d = Offset(spread * 0.85f, -spread * 0.55f)
            trail(c - d * 1.25f, c + d * 1.25f)
            fingertip(c - d)
            fingertip(c + d)
        }
        Gesture.Slide -> {
            // Two fingers moving together.
            val shift = (t - 0.5f) * reach * 1.6f
            val gap = Offset(0f, reach * 0.45f)
            trail(Offset(c.x - reach, c.y), Offset(c.x + reach, c.y))
            fingertip(Offset(c.x + shift, c.y) - gap)
            fingertip(Offset(c.x + shift, c.y) + gap)
        }
    }
}

private fun DrawScope.mouseGlyph(gesture: Gesture, t: Float) {
    val w = size.minDimension * 0.42f
    val h = w * 1.45f
    val drift = when (gesture) {
        Gesture.Zoom -> 0f
        else -> (t - 0.5f) * size.width * 0.32f
    }
    val topLeft = Offset(center.x - w / 2 + drift, center.y - h / 2)
    val body = Size(w, h)
    val corner = CornerRadius(w * 0.48f)
    val stroke = 2.5.dp.toPx()
    drawRoundRect(Wood.Shadow, topLeft + Offset(0f, 2.dp.toPx()), body, corner)
    drawRoundRect(Wood.BeechLight, topLeft, body, corner)
    // Light the button or wheel this gesture uses.
    val half = Size(w / 2, h * 0.42f)
    when (gesture) {
        Gesture.Turn -> drawRoundRect(Wood.Leaf, topLeft, half, CornerRadius(w * 0.48f, w * 0.48f))
        Gesture.Slide -> drawRoundRect(Wood.Leaf, topLeft + Offset(w / 2, 0f), half, CornerRadius(w * 0.48f, w * 0.48f))
        Gesture.Zoom -> Unit
    }
    drawRoundRect(Wood.Walnut, topLeft, body, corner, style = Stroke(stroke))
    drawLine(Wood.Walnut, topLeft + Offset(0f, h * 0.42f), topLeft + Offset(w, h * 0.42f), stroke)
    drawLine(Wood.Walnut, topLeft + Offset(w / 2, 0f), topLeft + Offset(w / 2, h * 0.42f), stroke)
    val wheel = Rect(Offset(topLeft.x + w / 2 - w * 0.09f, topLeft.y + h * 0.1f), Size(w * 0.18f, h * 0.22f))
    drawRoundRect(if (gesture == Gesture.Zoom) Wood.Leaf else Wood.Walnut, wheel.topLeft, wheel.size, CornerRadius(w * 0.09f))
    if (gesture == Gesture.Zoom) {
        // Chevrons above and below the wheel, nudging up and down.
        val bob = (t - 0.5f) * 6.dp.toPx()
        val x = center.x + w * 0.85f
        for (direction in listOf(-1f, 1f)) {
            val y = center.y + direction * (h * 0.28f) + bob * direction
            val tip = Offset(x, y + direction * 5.dp.toPx())
            drawLine(Wood.Walnut, Offset(x - 6.dp.toPx(), y), tip, stroke, cap = StrokeCap.Round)
            drawLine(Wood.Walnut, Offset(x + 6.dp.toPx(), y), tip, stroke, cap = StrokeCap.Round)
        }
    }
}
