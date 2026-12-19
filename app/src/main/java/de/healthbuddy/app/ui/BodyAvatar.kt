package de.healthbuddy.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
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
        val unit = size.height / 106f
        val cx = size.width * 0.27f
        fun P(x: Float, y: Float) = Offset(cx + x * unit, (y + 3f) * unit)

        // Schatten am Boden
        drawOval(
            Color.Black.copy(alpha = 0.08f),
            topLeft = P(-13f, 99.2f), size = androidx.compose.ui.geometry.Size(26f * unit, 2.6f * unit),
        )
        val fill = Brush.verticalGradient(listOf(Palette.Voice, Color(0xFF5C6BC0), Color(0xFF7E57C2)), startY = P(0f, 0f).y, endY = P(0f, 100f).y)
        val shine = Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0f)),
            center = P(-6f, 22f), radius = 40f * unit,
        )
        val shapes = bodyPaths(current, ::P)
        shapes.forEach {
            drawPath(it, fill)
            drawPath(it, shine)
        }
        // dezente Messlinien auf dem Körper (Brust, Bauch, Hüfte)
        val sCur = Shape(current)
        listOf(26f to sCur.chest, 39.5f to sCur.waist, 50f to sCur.hips).forEach { (y, w) ->
            val path = Path().apply {
                moveTo(P(-w * 0.97f, y).x, P(0f, y).y)
                quadraticTo(P(0f, 0f).x, P(0f, y + 1.6f).y, P(w * 0.97f, y).x, P(0f, y).y)
            }
            drawPath(path, Color.White.copy(alpha = 0.55f), style = Stroke(2f))
        }
        previous?.let { prev ->
            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
            bodyPaths(prev, ::P).take(1).forEach {
                drawPath(it, dashColor.copy(alpha = 0.85f), style = Stroke(2.5f, pathEffect = dash, cap = androidx.compose.ui.graphics.StrokeCap.Round))
            }
        }

        // Werte mit Differenz: gleichmäßig untereinander rechts, mit Linie zur Messstelle
        val labels = listOf(
            BodyPart.NECK to 14f, BodyPart.CHEST to 26f, BodyPart.UPPER_ARM to 28f, BodyPart.WAIST to 40f,
            BodyPart.HIPS to 50f, BodyPart.THIGH to 58f, BodyPart.CALF to 82f,
        )
        val lx = size.width * 0.58f
        val top = 10f * unit
        val step = (size.height - top - 6f * unit) / labels.size
        labels.forEachIndexed { i, (part, y) ->
            val now = current[part]
            val before = previous?.get(part)
            val diff = if (now != null && before != null) now - before else null
            val rowY = top + i * step
            val labelLayout = measurer.measure(part.label, TextStyle(color = dashColor, fontSize = 12.sp))
            drawText(labelLayout, topLeft = Offset(lx, rowY - 8f))
            val valueY = rowY - 8f + labelLayout.size.height
            drawLine(
                dashColor.copy(alpha = 0.45f),
                P(halfWidthAt(current, part) + 0.8f, y),
                Offset(lx - 10f, valueY + 4f),
                2.5f,
            )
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
        BodyPart.UPPER_ARM -> s.armOuterAt(0.25f)
        BodyPart.WAIST -> s.waist
        BodyPart.HIPS -> s.hips
        BodyPart.THIGH -> s.legX + s.thigh * 0.95f
        BodyPart.CALF -> s.legX + s.calf
    }
}

/**
 * Proportionen der Figur. 100 Einheiten = Körpergröße (1 Einheit ≈ 1,75 cm).
 * Breiten von vorne werden aus den Umfängen abgeleitet.
 */
private class Shape(g: Girths) {
    private fun half(cm: Double, f: Double) = (cm / PI * f / 2 / 1.75).toFloat()
    val neck = half(g.cm(BodyPart.NECK), 0.92)
    val chest = half(g.cm(BodyPart.CHEST), 1.12)
    val waist = half(g.cm(BodyPart.WAIST), 1.12)
    val hips = half(g.cm(BodyPart.HIPS), 1.15)
    val arm = half(g.cm(BodyPart.UPPER_ARM), 0.95)
    val thigh = half(g.cm(BodyPart.THIGH), 1.16)
    val calf = half(g.cm(BodyPart.CALF), 1.1)
    val shoulder = chest * 1.08f + 1.2f
    val legX = maxOf(hips - thigh * 0.92f, thigh * 0.70f)

    // Arm in leichter A-Haltung
    private val ang = Math.toRadians(15.0)
    private val ux = kotlin.math.sin(ang).toFloat()
    private val uy = kotlin.math.cos(ang).toFloat()
    private val jx = shoulder + arm * 0.30f
    private val jy = 20.3f
    private val armLen = 31f
    private val profile = listOf(
        0f to 1.0f, 0.10f to 1.10f, 0.28f to 1.0f, 0.46f to 0.78f, 0.56f to 0.84f,
        0.76f to 0.66f, 0.90f to 0.50f, 0.97f to 0.60f,
    )

    fun armOuterAt(t: Float) = jx + ux * armLen * t + uy * arm

    /** Rechte Hälfte der Kontur vom Hals über Arm, Rumpf und Bein bis zum Schritt. */
    fun rightOutline(): List<Pair<Float, Float>> {
        val pts = mutableListOf<Pair<Float, Float>>()
        pts += neck * 0.95f to 11.2f
        pts += neck to 14.2f
        pts += neck + (shoulder - neck) * 0.45f to 16.3f
        pts += shoulder - arm * 0.3f to 17.4f
        pts += shoulder + arm * 0.55f to 18.6f
        val outer = profile.map { (t, w) ->
            val cx = jx + ux * armLen * t
            val cy = jy + uy * armLen * t
            (cx + uy * arm * w) to (cy - ux * arm * w)
        }
        val inner = profile.map { (t, w) ->
            val cx = jx + ux * armLen * t
            val cy = jy + uy * armLen * t
            (cx - uy * arm * w) to (cy + ux * arm * w)
        }
        pts += outer
        pts += (jx + ux * (armLen + 2.2f)) to (jy + uy * (armLen + 2.2f))
        pts += inner.reversed().filter { it.second > 26.5f }
        pts += chest * 0.90f to 24.8f
        pts += chest to 26f
        pts += (chest + waist) / 2 * 0.99f to 33f
        pts += waist to 39.5f
        pts += (waist + hips) / 2 to 45f
        pts += hips to 50f
        val l = legX
        pts += l + thigh * 0.98f to 56f
        pts += l + thigh * 0.80f to 64f
        pts += l + thigh * 0.60f to 72.5f
        pts += l + calf * 0.70f to 76f
        pts += l + calf to 82f
        pts += l + calf * 0.70f to 90f
        pts += l + calf * 0.42f to 96f
        pts += l + calf * 0.55f to 98.6f
        pts += l + calf * 0.15f to 99.4f
        pts += l - calf * 0.45f to 99.4f
        pts += l - calf * 0.55f to 97.5f
        pts += l - calf * 0.40f to 92f
        pts += l - calf * 0.55f to 84f
        pts += l - calf * 0.45f to 76.5f
        pts += l - thigh * 0.45f to 72f
        pts += l - thigh * 0.62f to 64f
        pts += maxOf(l - thigh * 0.85f, 0.5f) to 57f
        pts += 0.45f to 53.5f
        return pts
    }
}

/** Körper (eine durchgehende Kontur) und Kopf als Pfade. */
private fun bodyPaths(g: Girths, p: (Float, Float) -> Offset): List<Path> {
    val right = Shape(g).rightOutline()
    val all = right + right.reversed().map { (x, y) -> -x to y }
    val body = smoothPath(all.map { (x, y) -> p(x, y) })
    val headPts = listOf(0f to -0.6f, 3.9f to 0.3f, 5.3f to 3.6f, 5.1f to 7.2f, 4.1f to 10f, 2.3f to 11.8f, 0f to 12.4f)
    val headAll = headPts + headPts.subList(1, headPts.size - 1).reversed().map { (x, y) -> -x to y }
    val head = smoothPath(headAll.map { (x, y) -> p(x, y) })
    return listOf(body, head)
}

/** Weiche geschlossene Kurve durch alle Punkte (Catmull-Rom als kubische Bézierkurven). */
private fun smoothPath(pts: List<Offset>): Path = Path().apply {
    val n = pts.size
    if (n < 3) return@apply
    fun at(i: Int) = pts[((i % n) + n) % n]
    moveTo(at(0).x, at(0).y)
    for (i in 0 until n) {
        val p0 = at(i - 1); val p1 = at(i); val p2 = at(i + 1); val p3 = at(i + 2)
        cubicTo(
            p1.x + (p2.x - p0.x) / 6f, p1.y + (p2.y - p0.y) / 6f,
            p2.x - (p3.x - p1.x) / 6f, p2.y - (p3.y - p1.y) / 6f,
            p2.x, p2.y,
        )
    }
    close()
}
