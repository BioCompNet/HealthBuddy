package de.healthbuddy.app.ui.design

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

/** Ein Feld des Rads. [white]: Schrift weiß statt dunkel. */
internal class Spoke(val label: String, val icon: ImageVector, val color: Color, val tint: Color = Color(0xFFFCE9D2), val value: String = "", val white: Boolean = false)

/** Maße des Rads in dp; [cy] ist der Abstand der Mitte vom oberen Rand. */
internal data class WheelLook(val ink: Color, val height: Int, val cy: Int, val outer: Int, val inner: Int, val lift: Int, val hub: Int, val near: Int, val far: Int)
internal val BIG_WHEEL = WheelLook(Color(0xFF173B35), 312, 284, 262, 112, 20, 80, 196, 163)

/** Aussehen des Reglers: [every] Rasten bis zur nächsten Zahl, [deg] Grad je Rastung. */
internal data class DialLook(
    val color: Color, val marks: Color, val ink: Color, val height: Int, val cy: Int, val outer: Int, val hub: Int, val text: Int, val deg: Float = 3.4f, val every: Int = 5, val tick: Int = 40, val thin: Float = 3f, val onHub: Color = Color.White,
)
internal val BIG_DIAL = DialLook(Color(0xFFF4502F), Color.White, Color(0xFF173B35), 332, 304, 282, 80, 202)

/** Kreis um das Rad mit etwas Rand. */
private class DiscShape(private val look: WheelLook) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        Outline.Generic(Path().apply { addOval(Rect(Offset(size.width / 2, look.cy.dp.toPx()), (look.outer + look.lift + 10).dp.toPx())) })
    }
}

/**
 * Das Rad. Drehen wählt aus, ein Tipp auf ein Feld ebenso ([onTap] überschreibt das), die Mitte ist die große Taste.
 * [onLong]: ein Feld gedrückt halten; auf der Mitte zählt das gewählte Feld.
 * Die Felder laufen im Kreis, egal wie viele es sind.
 */
@Composable
internal fun Wheel(
    items: List<Spoke>, sel: Int, onSel: (Int) -> Unit, hub: ImageVector, hubLabel: String, onHub: () -> Unit, onTap: ((Int) -> Unit)? = null, onLong: ((Int) -> Unit)? = null, loop: Boolean = true,
    look: WheelLook = BIG_WHEEL, ground: Color = Color.Transparent,
) {
    val step = 38f
    val rot = remember(items.size) { Animatable(sel.toFloat()) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val select by rememberUpdatedState(onSel); val tap by rememberUpdatedState(onTap); val long by rememberUpdatedState(onLong); val press by rememberUpdatedState(onHub)
    // ohne [loop] hat das Rad einen Anfang und ein Ende (Tage: nach heute kommt nichts mehr)
    fun mod(k: Int) = if (loop) ((k % items.size) + items.size) % items.size else k.coerceIn(0, items.size - 1)
    fun there(k: Int) = loop || k in items.indices
    LaunchedEffect(sel, items.size) {
        // kürzester Weg um das Rad
        val n = items.size; val at = rot.value
        var diff = if (loop) (sel - at) % n else sel - at
        if (!loop) Unit else if (diff > n / 2f) diff -= n else if (diff < -n / 2f) diff += n
        if (abs(diff) > 0.001f) rot.animateTo(at + diff)
    }
    BoxWithConstraints(Modifier.fillMaxWidth().height(look.height.dp).clipToBounds()) {
        val cx = maxWidth / 2; val cy = look.cy.dp
        // Nur die Scheibe nimmt Berührungen an: Was daneben liegt, bleibt antippbar
        val disc = remember(look) { DiscShape(look) }
        Canvas(
            Modifier.fillMaxSize().clip(disc).background(ground)
                .pointerInput(items.size, onLong != null) {
                    val c = Offset(cx.toPx(), cy.toPx())
                    detectTapGestures(
                        onLongPress = if (long == null) null else { p ->
                            val v = p - c
                            val k = if (hypot(v.x, v.y) < (look.hub + 4).dp.toPx()) rot.value.roundToInt() else (rot.value + (Math.toDegrees(atan2(v.y, v.x).toDouble()) + 90).toFloat() / step).roundToInt()
                            if (there(k)) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); long?.invoke(mod(k)) }
                        },
                        onTap = { p ->
                            val v = p - c
                            val r = hypot(v.x, v.y)
                            if (r < (look.hub + 4).dp.toPx()) press()
                            else if (r < (look.outer + 28).dp.toPx()) {
                                val k = (rot.value + (Math.toDegrees(atan2(v.y, v.x).toDouble()) + 90).toFloat() / step).roundToInt()
                                if (!there(k)) Unit else if (tap != null) tap!!(mod(k)) else select(mod(k))
                            }
                        },
                    )
                }
                .pointerInput(items.size) {
                    val c = Offset(cx.toPx(), cy.toPx())
                    val end = { val k = rot.value.roundToInt(); scope.launch { rot.animateTo(k.toFloat()) }; select(mod(k)) }
                    detectDragGestures(onDragEnd = { end() }, onDragCancel = { end() }) { ch, by ->
                        val a = ch.position - by - c; val b = ch.position - c
                        val turn = Math.toDegrees((atan2(b.y, b.x) - atan2(a.y, a.x)).toDouble()).toFloat()
                        ch.consume()
                        if (abs(turn) < 90) {
                            val before = rot.value.roundToInt()
                            scope.launch { (rot.value - turn / step).let { rot.snapTo(if (loop) it else it.coerceIn(0f, items.size - 1f)) } }
                            if (rot.value.roundToInt() != before) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                },
        ) {
            val c = Offset(cx.toPx(), cy.toPx())
            val from = floor(rot.value).toInt() - 2
            for (k in from..from + 5) {
                if (!there(k)) continue
                val off = k - rot.value
                val mid = -90f + off * step
                val big = (1 - abs(off)).coerceIn(0f, 1f) * look.lift.dp.toPx()
                val r1 = look.outer.dp.toPx() + big; val r0 = look.inner.dp.toPx()
                drawPath(Path().apply {
                    arcTo(Rect(c, r1), mid - step / 2 + .8f, step - 1.6f, true)
                    arcTo(Rect(c, r0), mid + step / 2 - .8f, -(step - 1.6f), false)
                    close()
                }, items[mod(k)].color)
            }
            drawCircle(look.ink, look.hub.dp.toPx(), c)
        }
        val from = floor(rot.value).toInt() - 2
        for (k in from..from + 5) {
            val off = k - rot.value
            if (abs(off) > 2.3f || !there(k)) continue
            val m = Math.toRadians((-90 + off * step).toDouble())
            val len = if (abs(off) < 1.5f) look.near else look.far
            val s = items[mod(k)]
            val on = abs(off) < 0.5f
            val fg = if (s.white) Color.White else look.ink
            // das Tortenstück wächst nicht mit der Schrift
            val fit = (1.2f / androidx.compose.ui.platform.LocalDensity.current.fontScale).coerceAtMost(1f)
            Column(
                Modifier.offset(cx + (len * cos(m)).dp - 60.dp, cy + (len * sin(m)).dp - (if (s.value.isEmpty()) 34 else 42).dp).width(120.dp).rotate(off * step * .8f)
                    .semantics(mergeDescendants = true) { role = Role.Tab; selected = on; onClick(s.label) { (onTap ?: onSel)(mod(k)); true }; if (onLong != null) onLongClick("${s.label}: Tage ansehen") { onLong(mod(k)); true } },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Ic(s.icon, if (s.value.isEmpty()) (if (on) 40 else 32) else if (on) 34 else 27, fg)
                T(s.label, (if (on) 18f else 15.5f) * fit * (if (fit < 1f && s.label.length >= 9) .9f else 1f), fg, FontWeight.Bold, lines = 1)
                if (s.value.isNotEmpty()) T(s.value, if (on) 16 else 14, fg, lines = 1, line = if (on) 18 else 16)
            }
        }
        Box(Modifier.offset(cx - 30.dp, cy - (look.hub - 22).dp).size(60.dp).semantics { role = Role.Button; contentDescription = hubLabel; onClick(hubLabel) { onHub(); true } }, contentAlignment = Alignment.Center) { Ic(hub, 44, Color.White) }
    }
}

/** Mengenregler: eine Rastung ist [step], alle fünf Rasten steht eine Zahl. */
@Composable
internal fun Dial(value: Double, step: Double, key: Any, onChange: (Double) -> Unit, onOk: () -> Unit, look: DialLook = BIG_DIAL, okLabel: String = "Eintragen", range: IntRange = 1..400, show: (Double) -> String = { n1(it).removeSuffix(",0") }) {
    val deg = look.deg
    var ticks by remember(key, step) { mutableFloatStateOf((value / step).toFloat()) }
    LaunchedEffect(value) { if (abs(value / step - ticks) > 0.6) ticks = (value / step).toFloat() }
    val change by rememberUpdatedState(onChange); val ok by rememberUpdatedState(onOk)
    val haptic = LocalHapticFeedback.current
    BoxWithConstraints(Modifier.fillMaxWidth().height(look.height.dp).clipToBounds()) {
        val cx = maxWidth / 2; val cy = look.cy.dp
        Canvas(
            Modifier.fillMaxSize()
                .pointerInput(Unit) { val c = Offset(cx.toPx(), cy.toPx()); detectTapGestures { p -> if (hypot(p.x - c.x, p.y - c.y) < (look.hub + 4).dp.toPx()) ok() } }
                .pointerInput(key, step) {
                    val c = Offset(cx.toPx(), cy.toPx())
                    detectDragGestures(onDragEnd = { ticks = ticks.roundToInt().toFloat() }) { ch, by ->
                        val a = ch.position - by - c; val b = ch.position - c
                        val turn = Math.toDegrees((atan2(b.y, b.x) - atan2(a.y, a.x)).toDouble()).toFloat()
                        ch.consume()
                        if (abs(turn) < 90) {
                            val before = ticks.roundToInt()
                            ticks = (ticks - turn / deg).coerceIn(range.first.toFloat(), range.last.toFloat())
                            if (ticks.roundToInt() != before) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); change(ticks.roundToInt() * step) }
                        }
                    }
                },
        ) {
            val c = Offset(cx.toPx(), cy.toPx())
            drawCircle(look.color, look.outer.dp.toPx(), c)
            val mid = ticks.roundToInt()
            for (n in mid - 34..mid + 34) {
                // bei groben Rasten nicht mehrmals um den Kreis zeichnen
                if (n < 0 || abs((n - ticks) * deg) > 120) continue
                val t = Math.toRadians((-90 + (n - ticks) * deg).toDouble())
                val v = Offset(cos(t).toFloat(), sin(t).toFloat()); val main = n % look.every == 0; val half = look.every > 5 && n % 5 == 0; val r = look.outer - 12
                drawLine(look.marks, c + v * r.dp.toPx(), c + v * (r - if (main) look.tick else if (half) look.tick * 7 / 10 else look.tick * 11 / 20).dp.toPx(), (if (main) 4.5f else look.thin).dp.toPx(), StrokeCap.Round)
            }
            drawPath(Path().apply { val o = look.outer; moveTo(c.x, c.y - (o - 40).dp.toPx()); lineTo(c.x - 14.dp.toPx(), c.y - (o + 14).dp.toPx()); lineTo(c.x + 14.dp.toPx(), c.y - (o + 14).dp.toPx()); close() }, look.ink)
            drawCircle(look.ink, look.hub.dp.toPx(), c)
        }
        val mid = ticks.roundToInt()
        for (n in mid - look.every * 3..mid + look.every * 3) {
            if (n < 0 || n % look.every != 0) continue
            val a = (n - ticks) * deg; val m = Math.toRadians((-90 + a).toDouble())
            T(show(n * step), if (abs(n - ticks) < 2) 24 else 19, look.marks, FontWeight.ExtraBold, Modifier.offset(cx + (look.text * cos(m)).dp - 35.dp, cy + (look.text * sin(m)).dp - 14.dp).width(70.dp).rotate(a), TextAlign.Center)
        }
        Box(Modifier.offset(cx - 30.dp, cy - (look.hub - 22).dp).size(60.dp).semantics { role = Role.Button; contentDescription = okLabel; onClick(okLabel) { onOk(); true } }, contentAlignment = Alignment.Center) { Ic(Icons.Rounded.Check, 44, look.onHub) }
    }
}
