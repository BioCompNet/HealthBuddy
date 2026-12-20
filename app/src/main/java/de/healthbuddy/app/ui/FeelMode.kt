package de.healthbuddy.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.goal.GoalDirection
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Modus ohne Zahlen: statt kcal nur eine Richtung (grün, orange, rot).
 *
 * Grundlage: Ampel-Kennzeichnung wirkt nachweislich verständlicher als Zahlen; Kalorienzählen kann
 * bei manchen Menschen Druck und Essstörungs-Gedanken verstärken. Deshalb: zu wenig essen ist beim
 * Abnehmen nie „grün“, sondern orange (zu starke Defizite machen Heißhunger und kosten Muskeln), und
 * Rot ist ein ruhiger Hinweis, keine Strafe.
 */
enum class FeelZone(val color: Color, val soft: Color) {
    GREEN(Color(0xFF3DBE7A), Color(0xFFE5F7EC)),
    ORANGE(Color(0xFFF2A33A), Color(0xFFFFF1DD)),
    RED(Color(0xFFE5675B), Color(0xFFFDE8E5)),
}

/** Wie viel vom Tagesziel bis zu dieser Uhrzeit üblicherweise gegessen ist (Frühstück 25 %, Mittag 35 % …). */
fun expectedShare(hour: Double): Double {
    val pts = listOf(6.0 to 0.0, 9.5 to 0.25, 13.5 to 0.6, 19.5 to 0.9, 22.0 to 1.0)
    if (hour <= pts.first().first) return 0.0
    if (hour >= pts.last().first) return 1.0
    val i = pts.indexOfLast { it.first <= hour }
    val (h0, s0) = pts[i]
    val (h1, s1) = pts[i + 1]
    return s0 + (s1 - s0) * (hour - h0) / (h1 - h0)
}

/** Tempo: gegessen im Verhältnis zu dem, was bis jetzt dran wäre (1.0 = genau passend). */
fun feelPace(eaten: Double, budget: Double, hour: Double): Double =
    if (budget <= 0) 0.0 else eaten / (budget * expectedShare(hour).coerceAtLeast(0.25))

/** Bereich je nach Ziel. Beim Abnehmen ist „zu wenig“ orange, beim Zunehmen ist „zu wenig“ das Problem. */
fun feelZone(pace: Double, direction: GoalDirection): FeelZone = when (direction) {
    // Beim Zunehmen ist „mehr“ nie ein Problem: alles ab dem Ziel ist grün
    GoalDirection.GAIN -> when {
        pace < 0.75 -> FeelZone.RED
        pace < 0.92 -> FeelZone.ORANGE
        else -> FeelZone.GREEN
    }
    else -> when {
        pace < 0.6 -> FeelZone.ORANGE
        pace <= 1.06 -> FeelZone.GREEN
        pace <= 1.2 -> FeelZone.ORANGE
        else -> FeelZone.RED
    }
}

/** Kurzer, freundlicher Satz zum Bereich. */
fun feelText(zone: FeelZone, pace: Double, direction: GoalDirection): Pair<String, String> = when {
    zone == FeelZone.GREEN -> "Im grünen Bereich" to
        if (direction == GoalDirection.GAIN) "Super, passt so. Jeder Bissen bringt dich weiter." else "Genau richtig. Satt werden und trotzdem vorankommen."
    direction == GoalDirection.GAIN -> (if (zone == FeelZone.RED) "Da geht noch was" else "Fast im grünen Bereich") to
        "Ein Snack mit Nüssen, Joghurt oder ein Brot bringt dich in den grünen Bereich."
    pace < 1.0 -> "Eher wenig bisher" to "Iss ruhig eine richtige Mahlzeit. Zu wenig macht später Heißhunger."
    zone == FeelZone.ORANGE -> "Etwas über dem Plan" to "Kein Problem. Für den Rest des Tages lieber leicht: Gemüse, Suppe, Eiweiß."
    else -> "Heute deutlich drüber" to "Passiert jedem mal. Ein Tag ändert nichts, morgen geht es normal weiter."
}

/** Bereichsgrenzen für die Anzeige (Tempo 0 … 1,5). */
private fun bands(direction: GoalDirection): List<Pair<Double, FeelZone>> = when (direction) {
    GoalDirection.GAIN -> listOf(0.75 to FeelZone.RED, 0.92 to FeelZone.ORANGE, 1.5 to FeelZone.GREEN)
    else -> listOf(0.6 to FeelZone.ORANGE, 1.06 to FeelZone.GREEN, 1.2 to FeelZone.ORANGE, 1.5 to FeelZone.RED)
}

/** Zustand einer Mahlzeit ohne Zahlen. [pace] = gegessen / Ziel der Mahlzeit, null = noch nicht dran. */
data class FeelMeal(
    val label: String, val icon: String, val zone: FeelZone?, val word: String, val foods: List<String>,
    val pace: Double? = null, val optional: Boolean = false,
)

/**
 * Mahlzeiten-Aufteilung. Zunehmen: drei Hauptmahlzeiten plus Snacks dazwischen, weil mehrere
 * kleinere Portionen leichter fallen als große (geringeres Völlegefühl). Snacks sind freiwillig.
 */
fun feelSlots(direction: GoalDirection): List<Triple<String, String, Double>> = when (direction) {
    GoalDirection.GAIN -> listOf(
        Triple("Frühstück", "🥐", 0.20), Triple("Snack · vormittags", "🥜", 0.10), Triple("Mittag", "🍝", 0.25),
        Triple("Snack · nachmittags", "🍌", 0.10), Triple("Abend", "🍲", 0.25), Triple("Snack · abends", "🥛", 0.10),
    )
    else -> listOf(Triple("Frühstück", "🥐", 0.25), Triple("Mittag", "🍝", 0.35), Triple("Abend", "🍲", 0.30), Triple("Snacks", "🍎", 0.10))
}

/** Mahlzeit bewerten: Zunehmen lobt jedes Mehr, Abnehmen zeigt „etwas viel“ freundlich. */
fun feelMeal(label: String, icon: String, eaten: Double, target: Double, direction: GoalDirection, due: Boolean, optional: Boolean, foods: List<String>): FeelMeal {
    if (eaten <= 0 && optional) return FeelMeal(label, icon, null, "freiwillig", foods, null, true)
    if (eaten <= 0 && !due) return FeelMeal(label, icon, null, "später", foods)
    val pace = if (target > 0) eaten / target else 0.0
    val zone = if (optional) FeelZone.GREEN else feelZone(pace, direction)
    val word = when {
        zone == FeelZone.GREEN -> if (direction == GoalDirection.GAIN && pace > 1.1) "super" else "passt"
        direction == GoalDirection.GAIN -> if (zone == FeelZone.RED) "ruhig mehr" else "fast"
        pace < 1.0 -> "eher wenig"
        else -> "etwas viel"
    }
    return FeelMeal(label, icon, zone, word, foods, pace, optional)
}

/** Kleiner Tacho neben einer Mahlzeit. */
@Composable
fun MiniGauge(pace: Double?, direction: GoalDirection, modifier: Modifier = Modifier) {
    Canvas(modifier.size(40.dp, 24.dp)) {
        val stroke = 6.dp.toPx()
        val r = size.width / 2 - stroke / 2
        val c = Offset(size.width / 2, size.height - 1.dp.toPx())
        val topLeft = Offset(c.x - r, c.y - r)
        var start = 0.0
        bands(direction).forEach { (end, z) ->
            drawArc(
                z.color.copy(alpha = if (pace == null) 0.25f else 0.9f), 180f + (start / 1.5 * 180).toFloat(), ((end - start) / 1.5 * 180).toFloat(),
                false, topLeft, Size(r * 2, r * 2), style = Stroke(stroke),
            )
            start = end
        }
        if (pace != null) {
            val a = PI + pace.coerceIn(0.0, 1.5) / 1.5 * PI
            drawLine(Ink, c, Offset(c.x + (cos(a) * (r - 2)).toFloat(), c.y + (sin(a) * (r - 2)).toFloat()), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(Ink, 3.dp.toPx(), c)
        }
    }
}

private val Ink = Color(0xFF2E2850)
private val Muted = Color(0xFF7A7399)

// ---------- Variante A: Tacho ----------

@Composable
fun FeelGauge(pace: Double, direction: GoalDirection, modifier: Modifier = Modifier) {
    val zone = feelZone(pace, direction)
    val (title, sub) = feelText(zone, pace, direction)
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(170.dp), contentAlignment = Alignment.BottomCenter) {
            Canvas(Modifier.size(280.dp, 160.dp)) {
                val stroke = 30.dp.toPx()
                val r = size.width / 2 - stroke
                val c = Offset(size.width / 2, size.height - 6.dp.toPx())
                val topLeft = Offset(c.x - r, c.y - r)
                var start = 0.0
                bands(direction).forEach { (end, z) ->
                    val a0 = 180f + (start / 1.5 * 180).toFloat()
                    val sweep = ((end - start) / 1.5 * 180).toFloat()
                    drawArc(z.color.copy(alpha = if (z == zone) 1f else 0.35f), a0 + 1f, sweep - 2f, false, topLeft, Size(r * 2, r * 2), style = Stroke(stroke, cap = StrokeCap.Butt))
                    start = end
                }
                // Nadel
                val a = PI + pace.coerceIn(0.0, 1.5) / 1.5 * PI
                val tip = Offset(c.x + (cos(a) * (r - 6)).toFloat(), c.y + (sin(a) * (r - 6)).toFloat())
                drawLine(Ink, c, tip, strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(Ink, 11.dp.toPx(), c)
                drawCircle(Color.White, 4.dp.toPx(), c)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(title, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = zone.color)
        Text(sub, fontSize = 14.sp, color = Muted, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
    }
}

// ---------- Variante B: Tagesweg mit Ampel ----------

@Composable
fun FeelDayPath(meals: List<FeelMeal>, pace: Double, direction: GoalDirection, modifier: Modifier = Modifier) {
    val zone = feelZone(pace, direction)
    val (title, sub) = feelText(zone, pace, direction)
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(150.dp).clip(CircleShape).background(Brush.radialGradient(listOf(zone.soft, zone.color.copy(alpha = 0.25f)))),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(104.dp).clip(CircleShape).background(zone.color), contentAlignment = Alignment.Center) {
                Text(if (zone == FeelZone.GREEN) "👍" else if (zone == FeelZone.ORANGE) "👌" else "🤚", fontSize = 46.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(title, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = zone.color)
        Text(sub, fontSize = 14.sp, color = Muted, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
        Spacer(Modifier.height(16.dp))
        // Weg durch den Tag: eine Station pro Mahlzeit
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.Top) {
            meals.forEachIndexed { i, m ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().height(44.dp)) {
                        Box(Modifier.fillMaxWidth().height(4.dp).background(if (i == 0) Color.Transparent else Color(0xFFE3DEF2)).align(Alignment.CenterStart).fillMaxWidth(0.5f))
                        Box(Modifier.fillMaxWidth(0.5f).height(4.dp).background(if (i == meals.lastIndex) Color.Transparent else Color(0xFFE3DEF2)).align(Alignment.CenterEnd))
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(m.zone?.color ?: Color(0xFFEDEAF6)),
                            contentAlignment = Alignment.Center,
                        ) { Text(m.icon, fontSize = 18.sp) }
                    }
                    Text(m.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                    Text(m.word, fontSize = 11.sp, color = m.zone?.color ?: Muted)
                }
            }
        }
    }
}

// ---------- Variante C: Energie-Tank ----------

@Composable
fun FeelTank(pace: Double, direction: GoalDirection, modifier: Modifier = Modifier) {
    val zone = feelZone(pace, direction)
    val (title, sub) = feelText(zone, pace, direction)
    Row(modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        // Tank: Füllstand = Tempo, die grüne Zone ist als Band markiert
        val bs = bands(direction)
        var lo = 0.0
        var hi = 1.0
        var prev = 0.0
        bs.forEach { (end, z) -> if (z == FeelZone.GREEN) { lo = prev; hi = end }; prev = end }
        Box(Modifier.width(78.dp).height(210.dp).clip(RoundedCornerShape(26.dp)).background(Color(0xFFF1EEF9))) {
            Box(
                Modifier.fillMaxWidth().fillMaxHeight((pace.coerceIn(0.0, 1.5) / 1.5).toFloat()).align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(zone.color.copy(alpha = 0.75f), zone.color))),
            )
            // grünes Zielband
            Box(
                Modifier.align(Alignment.BottomCenter).padding(bottom = (210 * lo / 1.5).dp)
                    .fillMaxWidth().height((210 * (hi - lo) / 1.5).dp).background(Color(0x443DBE7A)),
            )
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = (210 * hi / 1.5).dp).fillMaxWidth().height(2.dp).background(Color(0xFF3DBE7A)))
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = (210 * lo / 1.5).dp).fillMaxWidth().height(2.dp).background(Color(0xFF3DBE7A)))
        }
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text("Dein Energie-Tank", fontSize = 13.sp, color = Muted)
            Text(title, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = zone.color)
            Text(sub, fontSize = 14.sp, color = Muted, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(Color(0x553DBE7A)))
                Text("  Zielbereich für jetzt", fontSize = 12.sp, color = Muted)
            }
        }
    }
}

/** Mahlzeiten-Liste ohne Zahlen: Farbpunkt, Wort und was gegessen wurde. */
@Composable
fun FeelMealList(meals: List<FeelMeal>, modifier: Modifier = Modifier, direction: GoalDirection? = null) {
    Column(modifier.fillMaxWidth()) {
        meals.forEach { m ->
            // Snacks leicht eingerückt und kleiner: Hauptmahlzeiten fallen sofort auf
            val snack = m.label.startsWith("Snack")
            Row(Modifier.fillMaxWidth().padding(start = if (snack) 18.dp else 0.dp, top = if (snack) 3.dp else 7.dp, bottom = if (snack) 3.dp else 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(m.icon, fontSize = if (snack) 16.sp else 20.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    // „Snack · vormittags“: Uhrzeit klein dahinter, damit nichts umbricht
                    val parts = m.label.split(" · ")
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(parts[0], fontWeight = if (snack) FontWeight.Medium else FontWeight.SemiBold, fontSize = if (snack) 13.5.sp else 15.sp, color = Ink, maxLines = 1)
                        if (parts.size > 1) Text(" " + parts[1], fontSize = 12.sp, color = Muted, maxLines = 1)
                    }
                    Text(
                        if (m.foods.isNotEmpty()) m.foods.joinToString(", ") else if (m.optional) "Kann, muss nicht" else "Noch nichts eingetragen",
                        fontSize = 12.sp, color = Muted, maxLines = 1,
                    )
                }
                // feste Spalten: Tacho und Wort stehen immer genau untereinander
                if (direction != null) {
                    Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) {
                        if (!(m.optional && m.pace == null)) MiniGauge(m.pace, direction)
                    }
                    Spacer(Modifier.width(6.dp))
                }
                Box(
                    Modifier.width(96.dp).clip(RoundedCornerShape(12.dp)).background(m.zone?.soft ?: Color(0xFFF1EEF9)).padding(vertical = 5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(9.dp).clip(CircleShape).background(m.zone?.color ?: Color(0xFFC9C3DD)))
                        Text("  ${m.word}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = m.zone?.color ?: Muted)
                    }
                }
            }
        }
    }
}

// ---------- Tacho mit rosa Monster (Wunsch für Jugendliche) ----------

/**
 * Tacho, bei dem ein rosa Monster (Meshy) mit ausgestrecktem Arm auf den Bereich zeigt.
 * Rot: etwas traurig, orange: zufrieden, grün: super glücklich.
 */
@Composable
fun MonsterGauge(pace: Double, direction: GoalDirection, modifier: Modifier = Modifier) {
    val zone = feelZone(pace, direction)
    val (title, sub) = feelText(zone, pace, direction)
    val face = when (zone) {
        FeelZone.RED -> de.healthbuddy.app.R.drawable.monster_traurig
        FeelZone.ORANGE -> de.healthbuddy.app.R.drawable.monster_ok
        FeelZone.GREEN -> de.healthbuddy.app.R.drawable.monster_froh
    }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(310.dp, 200.dp), contentAlignment = Alignment.BottomCenter) {
            val armAngle = PI + pace.coerceIn(0.0, 1.5) / 1.5 * PI
            // Skala
            Canvas(Modifier.size(310.dp, 200.dp)) {
                val stroke = 26.dp.toPx()
                val r = size.width / 2 - stroke
                val c = Offset(size.width / 2, size.height - 40.dp.toPx())
                var start = 0.0
                bands(direction).forEach { (end, z) ->
                    drawArc(
                        z.color.copy(alpha = if (z == zone) 1f else 0.3f), 180f + (start / 1.5 * 180).toFloat() + 1f, ((end - start) / 1.5 * 180).toFloat() - 2f,
                        false, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), style = Stroke(stroke, cap = StrokeCap.Butt),
                    )
                    start = end
                }
            }
            androidx.compose.foundation.Image(
                androidx.compose.ui.res.painterResource(face), contentDescription = "Monster: $title",
                modifier = Modifier.size(118.dp),
            )
            // Arm mit Zeigefinger, kommt aus dem Monster und zeigt auf die Skala
            Canvas(Modifier.size(310.dp, 200.dp)) {
                val stroke = 26.dp.toPx()
                val r = size.width / 2 - stroke
                val c = Offset(size.width / 2, size.height - 40.dp.toPx())
                val body = Offset(c.x, c.y - 18.dp.toPx())
                val dx = cos(armAngle).toFloat()
                val dy = sin(armAngle).toFloat()
                val from = Offset(body.x + dx * 34.dp.toPx(), body.y + dy * 30.dp.toPx())
                val hand = Offset(c.x + dx * (r - stroke / 2 - 22.dp.toPx()), c.y + dy * (r - stroke / 2 - 22.dp.toPx()))
                val tip = Offset(hand.x + dx * 16.dp.toPx(), hand.y + dy * 16.dp.toPx())
                val outline = Color(0xFFD96A9A)
                val pink = Color(0xFFF7A1C4)
                drawLine(outline, from, hand, strokeWidth = 17.dp.toPx(), cap = StrokeCap.Round)
                drawLine(pink, from, hand, strokeWidth = 13.dp.toPx(), cap = StrokeCap.Round)
                drawLine(outline, hand, tip, strokeWidth = 8.dp.toPx(), cap = StrokeCap.Round)
                drawLine(pink, hand, tip, strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(outline, 11.dp.toPx(), hand)
                drawCircle(pink, 9.dp.toPx(), hand)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(title, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = zone.color)
        Text(sub, fontSize = 14.sp, color = Muted, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
    }
}
