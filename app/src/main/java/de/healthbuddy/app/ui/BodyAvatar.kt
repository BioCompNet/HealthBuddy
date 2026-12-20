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

/** Wer abgebildet wird: Geschlecht aus dem Profil und BMI (wenn keine Umfänge gemessen sind). */
data class AvatarProfile(val sex: de.healthbuddy.app.goal.Sex = de.healthbuddy.app.goal.Sex.MALE, val bmi: Double? = null)

val LocalAvatarProfile = androidx.compose.runtime.compositionLocalOf { AvatarProfile() }

/**
 * Nur die Figur, eingepasst in [modifier]. Es gibt sechs Grundfiguren je Geschlecht (mit Meshy AI
 * gestaltet, von sehr dünn bis kräftig, dazu muskulös); die passendste wird gewählt und je
 * Körperhöhe leicht an die gemessenen Umfänge angepasst. [previous] erscheint als gestrichelter
 * Umriss dort, wo die Figur früher anders war.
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
    val profile = LocalAvatarProfile.current
    // fehlt eine Stelle in einer der beiden Messungen, den bekannten Wert der anderen nehmen,
    // sonst zeigt der Avatar eine Veränderung, die es nicht gab
    val current = if (previousRaw != null) previousRaw + currentRaw else currentRaw
    val previous = previousRaw?.let { currentRaw + it }
    val baseNow = remember(current, profile) { AvatarBases.pick(profile.sex, current, profile.bmi) }
    val basePrev = remember(previous, profile) { previous?.let { AvatarBases.pick(profile.sex, it, profile.bmi) } }
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val image = ImageBitmap.imageResource(baseNow.res)
    val prevImage = basePrev?.let { ImageBitmap.imageResource(it.res) }
    val dashColor = MaterialTheme.colorScheme.onSurfaceVariant
    val edgesNow = remember(baseNow) { AvatarWarp.edges(image) }
    val edgesPrev = remember(basePrev) { prevImage?.let { AvatarWarp.edges(it) } }
    val scalesNow = remember(current, baseNow) { AvatarWarp.Scales(current, baseNow.girths) }
    val mesh = remember(scalesNow) { AvatarWarp.mesh(scalesNow) }
    // Gleiche Grundfigur: gestrichelter Umriss, wo sie früher breiter war.
    // Andere Grundfigur: die frühere Figur blass dahinter (ein Umriss mit Armen wäre unruhig).
    val sameBase = basePrev == baseNow
    val outline = remember(scalesNow, edgesPrev, previous) {
        if (previous == null || edgesPrev == null || basePrev == null || !sameBase) null
        else AvatarWarp.outline(edgesPrev, AvatarWarp.Scales(previous, basePrev.girths)) to AvatarWarp.outline(edgesNow, scalesNow)
    }
    val ghostMesh = remember(previous, basePrev) {
        if (previous == null || basePrev == null || sameBase) null else AvatarWarp.mesh(AvatarWarp.Scales(previous, basePrev.girths))
    }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val ghostPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 72 } }
    Canvas(modifier) {
        val boxW = AvatarWarp.BMP_W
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
                    topLeft = Offset(AvatarWarp.BMP_W * 0.25f, AvatarWarp.BMP_H - 16f),
                    size = androidx.compose.ui.geometry.Size(AvatarWarp.BMP_W * 0.5f, 16f),
                )
            }
            outline?.let { (pts, now) ->
                // nur stricheln, wo sich der Umriss wirklich verändert hat
                val path = Path().apply {
                    var drawing = false
                    var i = 0
                    while (i < pts.size) {
                        val changed = abs(pts[i] - now[i]) > 2.5f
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
            if (ghostMesh != null && prevImage != null) drawIntoCanvas {
                it.nativeCanvas.drawBitmapMesh(prevImage.asAndroidBitmap(), AvatarWarp.MESH_W, AvatarWarp.MESH_H, ghostMesh, 0, null, 0, ghostPaint)
            }
            drawIntoCanvas {
                it.nativeCanvas.drawBitmapMesh(
                    image.asAndroidBitmap(), AvatarWarp.MESH_W, AvatarWarp.MESH_H, mesh, 0, null, 0, paint,
                )
            }
        }
        tags.forEach { (part, text) ->
            val (sx, sy) = AvatarWarp.anchor(part, edgesNow)
            val px = dx + AvatarWarp.warpX(sx, sy, scalesNow) * k
            val py = dy + sy * k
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

/** Eine Grundfigur und die Umfänge (cm), die sie ungefähr zeigt. */
internal data class AvatarBase(val res: Int, val name: String, val girths: Map<BodyPart, Double>, val muscular: Boolean = false)

internal object AvatarBases {
    private fun g(neck: Double, chest: Double, arm: Double, waist: Double, hips: Double, thigh: Double, calf: Double) = mapOf(
        BodyPart.NECK to neck, BodyPart.CHEST to chest, BodyPart.UPPER_ARM to arm, BodyPart.WAIST to waist,
        BodyPart.HIPS to hips, BodyPart.THIGH to thigh, BodyPart.CALF to calf,
    )

    val MEN = listOf(
        AvatarBase(R.drawable.avatar_m1, "sehr dünn", g(35.0, 88.0, 26.0, 72.0, 86.0, 46.0, 33.0)),
        AvatarBase(R.drawable.avatar_m2, "schlank", g(38.0, 98.0, 31.0, 84.0, 96.0, 54.0, 37.0)),
        AvatarBase(R.drawable.avatar_m3, "muskulös", g(42.0, 112.0, 40.0, 84.0, 100.0, 60.0, 40.0), muscular = true),
        AvatarBase(R.drawable.avatar_m4, "etwas mehr", g(41.0, 108.0, 34.0, 100.0, 104.0, 60.0, 39.0)),
        AvatarBase(R.drawable.avatar_m5, "kräftig", g(43.0, 116.0, 36.0, 112.0, 112.0, 64.0, 41.0)),
        AvatarBase(R.drawable.avatar_m6, "sehr kräftig", g(46.0, 126.0, 39.0, 126.0, 122.0, 70.0, 44.0)),
    )
    val WOMEN = listOf(
        AvatarBase(R.drawable.avatar_w1, "sehr dünn", g(30.0, 78.0, 23.0, 62.0, 84.0, 46.0, 31.0)),
        AvatarBase(R.drawable.avatar_w2, "schlank", g(32.0, 88.0, 26.0, 70.0, 94.0, 54.0, 34.0)),
        AvatarBase(R.drawable.avatar_w3, "sportlich", g(33.0, 92.0, 30.0, 70.0, 96.0, 58.0, 36.0), muscular = true),
        AvatarBase(R.drawable.avatar_w4, "etwas mehr", g(35.0, 104.0, 32.0, 90.0, 110.0, 64.0, 38.0)),
        AvatarBase(R.drawable.avatar_w5, "kräftig", g(37.0, 112.0, 35.0, 100.0, 118.0, 70.0, 41.0)),
        AvatarBase(R.drawable.avatar_w6, "sehr kräftig", g(39.0, 124.0, 39.0, 115.0, 128.0, 76.0, 44.0)),
    )

    /** Wie stark eine Stelle bei der Wahl zählt: der Bauch am meisten, Muskeln am Oberarm deutlich. */
    private val WEIGHT = mapOf(
        BodyPart.WAIST to 3.0, BodyPart.HIPS to 1.5, BodyPart.UPPER_ARM to 2.0, BodyPart.CHEST to 1.0,
        BodyPart.THIGH to 1.0, BodyPart.NECK to 0.5, BodyPart.CALF to 0.5,
    )

    /**
     * Passendste Grundfigur: nach den gemessenen Umfängen (relativ), sonst nach dem BMI,
     * sonst die mittlere Figur.
     */
    fun pick(sex: de.healthbuddy.app.goal.Sex, g: Girths, bmi: Double?): AvatarBase {
        val list = if (sex == de.healthbuddy.app.goal.Sex.FEMALE) WOMEN else MEN
        if (g.isNotEmpty()) {
            return list.minBy { b ->
                // muskulös nur bei deutlich kräftigeren Armen, nicht schon nach dem Abnehmen
                (if (b.muscular) 0.04 else 0.0) + g.entries.sumOf { (p, cm) ->
                    val d = (cm - b.girths.getValue(p)) / b.girths.getValue(p)
                    WEIGHT.getValue(p) * d * d
                }
            }
        }
        val i = when {
            bmi == null -> 3
            bmi < 18.5 -> 0
            bmi < 23.5 -> 1
            bmi < 28.0 -> 3
            bmi < 33.0 -> 4
            else -> 5
        }
        return list[i]
    }
}

/**
 * Feinanpassung der Grundfigur an die genauen Umfänge: je Körperhöhe waagerecht um die
 * Körpermitte gestaucht oder gestreckt (nur wenige Prozent, die Grundfigur passt schon grob).
 * Alle Grundfiguren sind gleich groß ausgerichtet (Kopf oben, Füße unten).
 */
internal object AvatarWarp {
    const val BMP_W = 600f
    const val BMP_H = 727f
    private const val CX = BMP_W / 2
    private const val TOP = 19f
    private const val FIG_H = 700f
    const val MESH_W = 30
    const val MESH_H = 72

    /** Höhe der Messstellen als Anteil der Figurhöhe (0 = Scheitel, 1 = Sohle). */
    private fun frac(p: BodyPart) = when (p) {
        BodyPart.NECK -> 0.17f
        BodyPart.CHEST -> 0.27f
        BodyPart.UPPER_ARM -> 0.31f
        BodyPart.WAIST -> 0.41f
        BodyPart.HIPS -> 0.52f
        BodyPart.THIGH -> 0.62f
        BodyPart.CALF -> 0.81f
    }

    private fun yOf(f: Float) = TOP + f * FIG_H

    /** Kleine Unterschiede etwas verstärkt, große begrenzt (die Grundfigur ist schon nah dran). */
    class Scales(g: Girths, ref: Map<BodyPart, Double>) {
        private val s = BodyPart.entries.associateWith { p ->
            val cm = g[p] ?: return@associateWith 1f
            (1 + (cm / ref.getValue(p) - 1) * 1.3).toFloat().coerceIn(0.86f, 1.16f)
        }
        operator fun get(p: BodyPart) = s.getValue(p)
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

    private val BANDS = floatArrayOf(0f, 0.13f, 0.17f, 0.24f, 0.33f, 0.41f, 0.47f, 0.53f, 0.62f, 0.72f, 0.81f, 0.92f, 1f)

    /** Streckung in x für die Bildzeile y. */
    fun rowScale(y: Float, s: Scales): Float {
        val f = (y - TOP) / FIG_H
        val chest = s[BodyPart.CHEST] * 0.7f + s[BodyPart.UPPER_ARM] * 0.3f
        return interp(
            f, BANDS,
            floatArrayOf(
                1f, 1f, s[BodyPart.NECK], chest, (chest + s[BodyPart.WAIST]) / 2, s[BodyPart.WAIST],
                (s[BodyPart.WAIST] + s[BodyPart.HIPS]) / 2, s[BodyPart.HIPS], s[BodyPart.THIGH],
                (s[BodyPart.THIGH] + s[BodyPart.CALF]) / 2, s[BodyPart.CALF], 1f, 1f,
            ),
        )
    }

    fun warpX(x: Float, y: Float, s: Scales) = CX + (x - CX) * rowScale(y, s)

    /** Gitterpunkte für drawBitmapMesh, in Pixeln der Vorlage. */
    fun mesh(s: Scales): FloatArray {
        val out = FloatArray((MESH_W + 1) * (MESH_H + 1) * 2)
        var i = 0
        for (r in 0..MESH_H) {
            val y = BMP_H * r / MESH_H
            for (c in 0..MESH_W) {
                out[i++] = warpX(BMP_W * c / MESH_W, y, s)
                out[i++] = y
            }
        }
        return out
    }

    /** Linker und rechter Rand der Figur je Zeile (y, links, rechts), aus der Deckkraft des Bilds. */
    class Edges(val ys: FloatArray, val left: FloatArray, val right: FloatArray)

    fun edges(img: ImageBitmap): Edges {
        val bmp = img.asAndroidBitmap()
        val w = bmp.width
        val sx = BMP_W / w
        val sy = BMP_H / bmp.height
        val row = IntArray(w)
        val ys = ArrayList<Float>(); val l = ArrayList<Float>(); val r = ArrayList<Float>()
        var y = 0
        while (y < bmp.height) {
            bmp.getPixels(row, 0, w, 0, y, w, 1)
            var a = -1; var b = -1
            for (x in 0 until w) if ((row[x] ushr 24) > 60) { if (a < 0) a = x; b = x }
            if (a >= 0) { ys += y * sy; l += a * sx; r += b * sx }
            y += 4
        }
        return Edges(ys.toFloatArray(), l.toFloatArray(), r.toFloatArray())
    }

    /** Verformter Umriss (x,y abwechselnd): links von oben nach unten, rechts zurück. */
    fun outline(e: Edges, s: Scales): FloatArray {
        val n = e.ys.size
        val out = FloatArray(n * 4)
        for (i in 0 until n) {
            out[2 * i] = warpX(e.left[i], e.ys[i], s); out[2 * i + 1] = e.ys[i]
            val j = n - 1 - i
            out[2 * (n + i)] = warpX(e.right[j], e.ys[j], s); out[2 * (n + i) + 1] = e.ys[j]
        }
        return out
    }

    /** Stelle (x, y) in der Vorlage, an der ein Schildchen für die Körperstelle sitzt. */
    fun anchor(p: BodyPart, e: Edges): Pair<Float, Float> {
        val y = yOf(frac(p))
        val i = e.ys.indices.minByOrNull { abs(e.ys[it] - y) } ?: return CX to y
        val half = (e.right[i] - CX).coerceAtLeast(20f)
        val x = when (p) {
            BodyPart.UPPER_ARM -> e.right[i] - 16f
            BodyPart.THIGH -> CX + half * 0.5f
            BodyPart.CALF -> CX + half * 0.55f
            else -> CX
        }
        return x to y
    }
}
