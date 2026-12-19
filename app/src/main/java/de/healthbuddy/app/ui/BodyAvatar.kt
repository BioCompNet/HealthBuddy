package de.healthbuddy.app.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.R
import de.healthbuddy.app.body.BodyPart
import kotlin.math.abs
import kotlin.math.min

/** Umfänge in cm je Körperstelle (fehlende Werte = typischer Wert). */
typealias Girths = Map<BodyPart, Double>

private fun Girths.cm(p: BodyPart) = this[p] ?: p.typicalCm

/**
 * Low-Poly-Figur (mit Meshy AI gestaltet), die je Körperstelle passend zu den
 * gemessenen Umfängen verformt wird. [current] wird gezeigt, [previous] als
 * gestrichelter Umriss dahinter. Darunter stehen die Werte mit Differenz.
 */
@Composable
fun BodyAvatar(
    current: Girths,
    previous: Girths?,
    modifier: Modifier = Modifier,
    direction: de.healthbuddy.app.goal.GoalDirection = de.healthbuddy.app.goal.GoalDirection.LOSE,
    showPrevious: Boolean = true,
) {
    Column(modifier.fillMaxWidth()) {
        AvatarFigure(current, previous?.takeIf { showPrevious }, Modifier.fillMaxWidth().aspectRatio(0.86f))
        Spacer(Modifier.padding(top = 6.dp))
        val parts = BodyPart.entries
        parts.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { p -> ValueTile(p, current[p], previous?.get(p), Modifier.weight(1f), direction) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/**
 * Nur die verformte Figur, eingepasst in [modifier]. [previous] erscheint als
 * gestrichelter Umriss dort, wo die Figur früher breiter war.
 */
@Composable
fun AvatarFigure(
    currentRaw: Girths,
    previousRaw: Girths?,
    modifier: Modifier = Modifier,
    shadow: Boolean = true,
    /** Kleine Schildchen direkt am Körper, z. B. "Bauch −10". */
    tags: List<Pair<BodyPart, String>> = emptyList(),
) {
    // fehlt eine Stelle in einer der beiden Messungen, den bekannten Wert der anderen nehmen,
    // sonst zeigt der Avatar eine Veränderung, die es nicht gab
    val current = if (previousRaw != null) previousRaw + currentRaw else currentRaw
    val previous = previousRaw?.let { currentRaw + it }
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val image = ImageBitmap.imageResource(R.drawable.avatar_lowpoly)
    val dashColor = MaterialTheme.colorScheme.onSurfaceVariant
    val mesh = remember(current) { AvatarWarp.mesh(AvatarWarp.Scales(current)) }
    val outline = remember(current, previous) {
        previous?.let { AvatarWarp.outline(AvatarWarp.Scales(it)) to AvatarWarp.outline(AvatarWarp.Scales(current)) }
    }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    Canvas(modifier) {
        // Bildbereich etwas breiter als die Vorlage, damit eine kräftigere Figur Platz hat
        val boxW = AvatarWarp.BMP_W * 1.12f
        val k = min(size.width / boxW, size.height / AvatarWarp.BMP_H)
        val dx = (size.width - AvatarWarp.BMP_W * k) / 2
        val dy = (size.height - AvatarWarp.BMP_H * k) / 2
        withTransform({
            translate(dx, dy)
            scale(k, k, pivot = Offset.Zero)
        }) {
            if (shadow) {
                drawOval(
                    Color.Black.copy(alpha = 0.07f),
                    topLeft = Offset(AvatarWarp.BMP_W * 0.2f, AvatarWarp.BMP_H - 14f),
                    size = androidx.compose.ui.geometry.Size(AvatarWarp.BMP_W * 0.6f, 18f),
                )
            }
            outline?.let { (pts, now) ->
                // nur dort stricheln, wo sich der Umriss wirklich verändert hat
                val path = Path().apply {
                    var drawing = false
                    var i = 0
                    while (i < pts.size) {
                        val changed = abs(pts[i] - now[i]) > 1.5f
                        if (changed && drawing) lineTo(pts[i], pts[i + 1])
                        else if (changed) moveTo(pts[i], pts[i + 1])
                        drawing = changed
                        i += 2
                    }
                }
                drawPath(
                    path, dashColor.copy(alpha = 0.9f),
                    style = Stroke(
                        2.dp.toPx() / k,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx() / k, 5.dp.toPx() / k)),
                        cap = StrokeCap.Round,
                    ),
                )
            }
            drawIntoCanvas {
                it.nativeCanvas.drawBitmapMesh(
                    image.asAndroidBitmap(), AvatarWarp.MESH_W, AvatarWarp.MESH_H, mesh, 0, null, 0, paint,
                )
            }
        }
        val scales = AvatarWarp.Scales(current)
        tags.forEach { (part, text) ->
            val (sx, sy) = AvatarWarp.anchor(part)
            val px = dx + (AvatarWarp.forward(sx, sy, scales) - AvatarWarp.X0) * AvatarWarp.BS * k
            val py = dy + (sy - AvatarWarp.Y0) * AvatarWarp.BS * k
            val layout = measurer.measure(
                text,
                androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold),
            )
            val padH = 6.dp.toPx()
            val padV = 2.dp.toPx()
            val w = layout.size.width + 2 * padH
            val h = layout.size.height + 2 * padV
            drawRoundRect(
                Color(0xFF2E8A5E), topLeft = Offset(px - w / 2, py - h / 2),
                size = androidx.compose.ui.geometry.Size(w, h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2),
            )
            drawText(layout, topLeft = Offset(px - w / 2 + padH, py - h / 2 + padV))
        }
    }
}

@Composable
private fun ValueTile(
    part: BodyPart, now: Double?, before: Double?, modifier: Modifier,
    direction: de.healthbuddy.app.goal.GoalDirection = de.healthbuddy.app.goal.GoalDirection.LOSE,
) {
    val diff = if (now != null && before != null) now - before else null
    Row(
        modifier
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.size(8.dp).background(partColor(part), CircleShape))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(part.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(now?.let { de("%.1f cm", it) } ?: "–", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                if (diff != null && abs(diff) >= 0.05) {
                    // Fortschritt grün, alles andere neutral (nie Rot): beim Abnehmen weniger Umfang,
                    // beim Zunehmen mehr Umfang außer am Bauch; der Oberarm darf immer wachsen (blau)
                    val good = if (direction == de.healthbuddy.app.goal.GoalDirection.GAIN) part != BodyPart.WAIST && diff > 0 else diff < 0
                    val c = when {
                        good -> Palette.StepsDark
                        part == BodyPart.UPPER_ARM -> Palette.SportDark
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Text("  " + de("%+.1f", diff), color = c, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

private fun partColor(p: BodyPart) = when (p) {
    BodyPart.NECK, BodyPart.UPPER_ARM -> Color(0xFF8FD9C8)
    BodyPart.CHEST, BodyPart.WAIST -> Color(0xFFF2876F)
    BodyPart.HIPS, BodyPart.THIGH -> Color(0xFF5CC9B0)
    BodyPart.CALF -> Color(0xFFB9A6E8)
}

private fun de(fmt: String, v: Double) = String.format(java.util.Locale.GERMANY, fmt, v)

/**
 * Verformung der Vorlage. Koordinaten in Pixeln des 1024x1024-Originalbilds; die
 * Vorlage im App-Paket ist der Ausschnitt ab ([X0], [Y0]) verkleinert um [BS].
 * Verschoben wird nur waagerecht: der Rumpf je Höhe um die Mitte, Arme und Beine
 * um ihre eigene Achse. Hüfte und Beine hängen zusammen, damit nichts ausfranst.
 */
internal object AvatarWarp {
    private const val CX = 512f
    const val X0 = 152f
    const val Y0 = 40f
    const val BS = 0.75f

    /** Stelle im Originalbild, an der ein Schildchen für die Körperstelle sitzt. */
    fun anchor(p: BodyPart): Pair<Float, Float> = when (p) {
        BodyPart.NECK -> CX to 268f
        BodyPart.CHEST -> CX to 372f
        BodyPart.UPPER_ARM -> (CX + 225f) to 470f
        BodyPart.WAIST -> CX to 515f
        BodyPart.HIPS -> CX to 640f
        BodyPart.THIGH -> (CX + 75f) to 745f
        BodyPart.CALF -> (CX + 74f) to 880f
    }
    const val BMP_W = 540f
    const val BMP_H = 727f
    const val MESH_W = 40
    const val MESH_H = 72

    /** Umfänge der Figur auf dem Bild (eher kräftig). */
    private val REF = mapOf(
        BodyPart.NECK to 43.0, BodyPart.CHEST to 114.0, BodyPart.UPPER_ARM to 36.0, BodyPart.WAIST to 114.0,
        BodyPart.HIPS to 112.0, BodyPart.THIGH to 64.0, BodyPart.CALF to 41.0,
    )

    /** Unterschiede werden etwas verstärkt, damit auch 2 cm sichtbar sind. */
    private const val EX = 1.5f

    class Scales(private val g: Girths) {
        private fun s(p: BodyPart) = (1 + (g.cm(p) / REF.getValue(p) - 1) * EX).toFloat().coerceIn(0.6f, 1.6f)
        val neck = s(BodyPart.NECK)
        val chest = s(BodyPart.CHEST)
        val arm = s(BodyPart.UPPER_ARM)
        val waist = s(BodyPart.WAIST)
        val hips = s(BodyPart.HIPS)
        val thigh = s(BodyPart.THIGH)
        val calf = s(BodyPart.CALF)
    }

    private fun interp(y: Float, ys: FloatArray, vs: FloatArray): Float {
        if (y <= ys[0]) return vs[0]
        for (i in 1 until ys.size) {
            if (y <= ys[i]) {
                val t = (y - ys[i - 1]) / (ys[i] - ys[i - 1])
                return vs[i - 1] + (vs[i] - vs[i - 1]) * t
            }
        }
        return vs.last()
    }

    private fun smooth(t: Float): Float {
        val c = t.coerceIn(0f, 1f); return c * c * (3 - 2 * c)
    }

    private fun softClamp(u: Float, h: Float, band: Float = 25f): Float {
        val a = abs(u)
        val inner = min(a, h)
        val extra = (a - h).coerceIn(0f, band)
        val eased = extra - extra * extra / (2 * band)
        return Math.signum(u) * (inner + eased)
    }

    private val TORSO_Y = floatArrayOf(230f, 262f, 300f, 365f, 440f, 510f, 600f, 650f, 1024f)
    private val HT_Y = floatArrayOf(230f, 262f, 300f, 360f, 460f, 520f, 600f, 660f, 720f, 1024f)
    private val HT_V = floatArrayOf(50f, 55f, 150f, 152f, 140f, 148f, 146f, 150f, 240f, 240f)
    private val ARM_Y = floatArrayOf(400f, 560f, 640f, 700f)
    private val HA_Y = floatArrayOf(440f, 560f, 660f)
    private val HA_V = floatArrayOf(55f, 38f, 25f)
    private val LEG_Y = floatArrayOf(640f, 740f, 830f, 900f, 960f, 1000f)
    private val LC_Y = floatArrayOf(700f, 860f, 980f)
    private val LC_V = floatArrayOf(75f, 73f, 84f)
    private val HL_V = floatArrayOf(68f, 40f, 38f)

    /** Neue x-Position eines Bildpunkts (x, y) im Originalbild. */
    fun forward(x: Float, y: Float, s: Scales): Float {
        val st = interp(
            y, TORSO_Y,
            floatArrayOf(1f, s.neck, s.neck * 0.4f + s.chest * 0.6f, s.chest, (s.chest + s.waist) / 2, s.waist, (s.waist + s.hips) / 2, s.hips, s.hips),
        )
        val ht = interp(y, HT_Y, HT_V)
        var nx = x + (st - 1) * softClamp(x - CX, ht)
        // Arme um ihre Achse
        val wy = smooth((y - 400) / 60) * (1 - smooth((y - 690) / 30))
        if (wy > 0f) {
            val sa = interp(y, ARM_Y, floatArrayOf(s.arm, s.arm, 1 + (s.arm - 1) * 0.5f, 1f))
            val ha = interp(y, HA_Y, HA_V)
            for (side in intArrayOf(-1, 1)) {
                val ax = CX + side * (CX - (298f - (y - 460f) * 0.6f))
                val u = x - ax
                val w = 1 - smooth((abs(u) - ha) / 35f)
                nx += wy * w * (sa - 1) * u
            }
        }
        // Beine um ihre Mitte, relativ zur Hüfte
        val wl = smooth((y - 640) / 60)
        if (wl > 0f) {
            val sl = interp(y, LEG_Y, floatArrayOf(s.thigh, s.thigh, (s.thigh + s.calf) / 2, s.calf, 1 + (s.calf - 1) * 0.4f, 1f))
            val half = interp(y, LC_Y, HL_V)
            val off = interp(y, LC_Y, LC_V)
            for (side in intArrayOf(-1, 1)) {
                val u = x - (CX + side * off)
                val w = 1 - smooth((abs(u) - half) / 30f)
                nx += wl * w * (sl / st - 1) * u * st
            }
        }
        return nx
    }

    /** Gitterpunkte für drawBitmapMesh, in Pixeln der App-Vorlage. */
    fun mesh(s: Scales): FloatArray {
        val out = FloatArray((MESH_W + 1) * (MESH_H + 1) * 2)
        var i = 0
        for (r in 0..MESH_H) {
            val by = BMP_H * r / MESH_H
            val sy = Y0 + by / BS
            for (c in 0..MESH_W) {
                val bx = BMP_W * c / MESH_W
                val sx = X0 + bx / BS
                out[i++] = (forward(sx, sy, s) - X0) * BS
                out[i++] = by
            }
        }
        return out
    }

    /** Verformter Umriss (x,y abwechselnd) in Pixeln der App-Vorlage. */
    fun outline(s: Scales): FloatArray {
        val src = AVATAR_OUTLINE
        val out = FloatArray(src.size)
        var i = 0
        while (i < src.size) {
            out[i] = (forward(src[i], src[i + 1], s) - X0) * BS
            out[i + 1] = (src[i + 1] - Y0) * BS
            i += 2
        }
        return out
    }
}
