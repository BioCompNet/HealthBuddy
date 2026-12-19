package de.healthbuddy.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.body.BodyPart
import kotlin.math.PI

/** Umfänge in cm je Körperstelle (fehlende Werte = typischer Wert). */
typealias Girths = Map<BodyPart, Double>

private fun Girths.cm(p: BodyPart) = this[p] ?: p.typicalCm

/**
 * Figur von vorne, deren Breiten aus den gemessenen Umfängen berechnet werden.
 * [current] wird farbig gefüllt, [previous] gestrichelt darübergelegt, damit man
 * die Veränderung sieht. Rechts stehen die Werte mit Differenz.
 */
@Composable
fun BodyAvatar(current: Girths, previous: Girths?, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val textColor = MaterialTheme.colorScheme.onSurface
    val dashColor = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(modifier.fillMaxWidth().aspectRatio(0.78f)) {
        // Figur links (Mitte bei 32 % der Breite), Werte rechts
        val unit = size.height / 104f
        val cx = size.width * 0.27f
        fun P(x: Float, y: Float) = Offset(cx + x * unit, (y + 2f) * unit)

        previous?.let { prev ->
            val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
            bodyPaths(prev, ::P).forEach { drawPath(it, dashColor, style = Stroke(3.5f, pathEffect = dash)) }
        }
        val fill = Brush.verticalGradient(listOf(Palette.Voice, Palette.Weight))
        bodyPaths(current, ::P).forEach {
            drawPath(it, fill, alpha = 0.85f)
            drawPath(it, Palette.VoiceDark, style = Stroke(3f))
        }

        // Werte mit Differenz: gleichmäßig untereinander rechts, mit Linie zur Messstelle
        val labels = listOf(
            BodyPart.NECK to 14f, BodyPart.CHEST to 24f, BodyPart.UPPER_ARM to 30f, BodyPart.WAIST to 40f,
            BodyPart.HIPS to 50f, BodyPart.THIGH to 60f, BodyPart.CALF to 82f,
        )
        val lx = size.width * 0.58f
        val top = 10f * unit
        val step = (size.height - top - 6f * unit) / labels.size
        labels.forEachIndexed { i, (part, y) ->
            val now = current[part]
            val before = previous?.get(part)
            val diff = if (now != null && before != null) now - before else null
            val rowY = top + i * step
            drawLine(
                dashColor.copy(alpha = 0.45f),
                P(halfWidthAt(current, part) + 0.8f, y),
                Offset(lx - 10f, valueY + 4f),
                2.5f,
            )
            val labelLayout = measurer.measure(part.label, TextStyle(color = dashColor, fontSize = 12.sp))
            drawText(labelLayout, topLeft = Offset(lx, rowY - 8f))
            val valueY = rowY - 8f + labelLayout.size.height
            val valueLayout = measurer.measure(
                now?.let { de("%.1f cm", it) } ?: "–",
                TextStyle(color = textColor, fontSize = 16.sp, fontWeight = FontWeight.Bold),
            )
            drawText(valueLayout, topLeft = Offset(lx, valueY))
            if (diff != null && kotlin.math.abs(diff) >= 0.05) {
                // weniger Umfang = Fortschritt; beim Oberarm kann mehr auch Muskeln bedeuten (blau)
                val color = when {
                    part == BodyPart.UPPER_ARM -> Palette.SportDark
                    diff < 0 -> Palette.StepsDark
                    else -> Palette.Over
                }
                drawText(
                    measurer, de("%+.1f", diff), Offset(lx + valueLayout.size.width + 12f, valueY + 2f),
                    TextStyle(color = color, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

private fun de(fmt: String, v: Double) = String.format(java.util.Locale.GERMANY, fmt, v)

/** Halbe Breite (in Einheiten) der Figur auf Höhe einer Messstelle, für die Hilfslinien. */
private fun halfWidthAt(g: Girths, part: BodyPart): Float {
    val s = Shape(g)
    return when (part) {
        BodyPart.NECK -> s.neck
        BodyPart.CHEST -> s.chest
        BodyPart.UPPER_ARM -> s.armX + s.arm
        BodyPart.WAIST -> s.waist
        BodyPart.HIPS -> s.hips
        BodyPart.THIGH -> s.legX + s.thigh
        BodyPart.CALF -> s.legX + s.calf
    }
}

/** Halbe Breiten in Zeichen-Einheiten (1 Einheit ≈ 1,75 cm Körpergröße). */
private class Shape(g: Girths) {
    // Umfang -> Breite von vorne: Durchmesser × 1,2 (Körper ist breiter als tief)
    private fun half(cm: Double, factor: Double = 1.2) = (cm / PI * factor / 2 / 1.75).toFloat()
    val neck = half(g.cm(BodyPart.NECK))
    val chest = half(g.cm(BodyPart.CHEST), 1.25)
    val shoulder = chest * 1.12f
    val waist = half(g.cm(BodyPart.WAIST), 1.25)
    val hips = half(g.cm(BodyPart.HIPS), 1.2)
    val arm = half(g.cm(BodyPart.UPPER_ARM), 1.0)
    val thigh = half(g.cm(BodyPart.THIGH), 1.0)
    val calf = half(g.cm(BodyPart.CALF), 1.0)
    val legX = (hips - thigh).coerceAtLeast(thigh * 0.55f)
    val armX = shoulder + arm * 0.35f
}

/** Baut Rumpf+Beine, beide Arme und Kopf als Pfade. */
private fun DrawScope.bodyPaths(g: Girths, p: (Float, Float) -> Offset): List<Path> {
    val s = Shape(g)
    // rechte Außenkontur von oben (Hals) nach unten und innen wieder hoch (Schritt)
    val right = listOf(
        s.neck to 12.5f, s.neck to 15f, s.shoulder * 0.8f to 16.5f, s.shoulder to 18.5f,
        s.chest to 25f, (s.chest + s.waist) / 2 to 33f, s.waist to 40f, s.hips to 49f,
        s.legX + s.thigh to 58f, s.legX + s.thigh * 0.62f to 73f, s.legX + s.calf to 82f,
        s.legX + s.calf * 0.5f to 96f, s.legX + s.calf * 0.5f to 99f,
        s.legX - s.calf * 0.5f to 99f, s.legX - s.calf * 0.5f to 96f, s.legX - s.calf * 0.8f to 82f,
        s.legX - s.thigh * 0.55f to 73f, (s.legX - s.thigh).coerceAtLeast(0.6f) to 58f, 0.6f to 54f,
    )
    val outline = right + right.reversed().map { (x, y) -> -x to y }
    val body = smoothPath(outline.map { (x, y) -> p(x, y) }, closed = true)

    fun arm(sign: Float): Path {
        val x = s.armX * sign
        val pts = listOf(
            (x - s.arm * sign * 0.2f) to 17.5f, (x + s.arm * sign) to 23f, (x + s.arm * sign * 0.95f) to 31f,
            (x + s.arm * sign * 0.75f) to 42f, (x + s.arm * sign * 0.55f) to 52f, (x + s.arm * sign * 0.2f) to 55f,
            (x - s.arm * sign * 0.45f) to 52f, (x - s.arm * sign * 0.6f) to 42f, (x - s.arm * sign * 0.8f) to 31f,
            (x - s.arm * sign * 0.9f) to 23f,
        )
        return smoothPath(pts.map { (px, py) -> p(px, py) }, closed = true)
    }

    val head = Path().apply {
        val c = p(0f, 6.5f)
        val r = 6f * (p(1f, 0f).x - p(0f, 0f).x)
        addOval(androidx.compose.ui.geometry.Rect(c.x - r * 0.85f, c.y - r, c.x + r * 0.85f, c.y + r))
    }
    return listOf(arm(1f), arm(-1f), body, head)
}

/** Weiche Kurve durch Punkte (Mittelpunkte als Ankerpunkte, Punkte als Kontrollpunkte). */
private fun smoothPath(pts: List<Offset>, closed: Boolean): Path = Path().apply {
    if (pts.size < 3) return@apply
    fun mid(a: Offset, b: Offset) = Offset((a.x + b.x) / 2, (a.y + b.y) / 2)
    val n = pts.size
    moveTo(mid(pts[n - 1], pts[0]).x, mid(pts[n - 1], pts[0]).y)
    for (i in 0 until n) {
        val cur = pts[i]
        val next = pts[(i + 1) % n]
        val m = mid(cur, next)
        quadraticTo(cur.x, cur.y, m.x, m.y)
    }
    if (closed) close()
}
