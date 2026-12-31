package de.healthbuddy.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.analysis.DayValue
import de.healthbuddy.app.analysis.SportReport
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

internal object SportColors {
    val Top = Color(0xFF0B2E6B)
    val Bottom = Color(0xFF0E7C86)
    val Page = Color(0xFFF2F7FA)
    val Ink = Color(0xFF12263F)
    val Soft = Color(0xFF5F7187)
    val Good = Color(0xFF2EB67D)
    val Warn = Color(0xFFE59A2F)
    val Heart = Color(0xFFFF5470)
    val Zones = listOf(Color(0xFF9EC5FF), Color(0xFF5BCB82), Color(0xFFFFCB45), Color(0xFFFF8A3D), Color(0xFFF2545B))
}

private fun sp(v: Float) = TextUnit(v, TextUnitType.Sp)
private fun de1(v: Double) = "%.1f".format(Locale.GERMAN, v)

/** Ganze Sportseite: Fitness-Kopf, Wochenziel, Pulszonen, Trainingslast, Ruhepuls, Fortschritt, Einheiten, Tipps. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun SportContent(r: SportReport, onBack: () -> Unit = {}, part: Int = 0, onStretch: (() -> Unit)? = null, onGym: (() -> Unit)? = null, onTrainer: ((String) -> Unit)? = null) {
    // part 1–4 nur für Vorschaubilder (lange Seite in Stücken), 0 = alles
    fun show(p: Int) = part == 0 || part == p
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val toWeek = androidx.compose.runtime.remember { BringIntoViewRequester() }
    val toResting = androidx.compose.runtime.remember { BringIntoViewRequester() }
    Column(Modifier.fillMaxWidth().background(SportColors.Page)) {
        if (show(1)) SportHeader(r, onBack, onResting = { scope.launch { toResting.bringIntoView() } }, onWeek = { scope.launch { toWeek.bringIntoView() } })
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (show(1) && onTrainer != null) listOf(Triple("run", "🎽", "Lauftrainer" to "Vom Gehen zum Laufen, mit Stimme und Vibration"), Triple("swim", "🏊", "Schwimmtrainer" to "Fertige Einheiten, Merkzettel und Technik")).forEach { (page, sign, text) ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White).clickable(onClickLabel = "${text.first} öffnen") { onTrainer(page) }.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(sign, fontSize = sp(26f)); Column(Modifier.weight(1f).padding(start = 12.dp)) { Text(text.first, fontWeight = FontWeight.Bold, fontSize = sp(17f), color = SportColors.Ink); Text(text.second, fontSize = sp(13f), color = SportColors.Soft) }
                }
            }
            if (show(1)) listOfNotNull(onGym?.let { Triple("🏋️", "Gym" to "Sätze und Gewicht mitzählen, auch am EGYM-Zirkel", it) }, onStretch?.let { Triple("🙆", "Dehnen" to "Geführt mit Atmung, morgens oder nach dem Sport", it) }).forEach { (icon, text, go) ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White).clickable(onClickLabel = "${text.first} öffnen", onClick = go).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(icon, fontSize = sp(26f)); Column(Modifier.weight(1f).padding(start = 12.dp)) { Text(text.first, fontWeight = FontWeight.Bold, fontSize = sp(17f), color = SportColors.Ink); Text(text.second, fontSize = sp(13f), color = SportColors.Soft) }
                }
            }
            if (show(1)) { r.fitness?.let { FitnessCard(it) }; Box(Modifier.bringIntoViewRequester(toWeek)) { WeekGoalCard(r) } }
            if (show(2)) { ZonesCard(r); LoadCard(r) }
            if (show(3)) { Box(Modifier.bringIntoViewRequester(toResting)) { RestingCard(r) }; ProgressCard(r) }
            if (show(4)) { RecentCard(r); SportTips(r); SportMethod() }
        }
    }
}

@Composable
private fun SCard(title: String, subtitle: String? = null, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White).padding(18.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = sp(17f), color = SportColors.Ink)
        subtitle?.let { Text(it, fontSize = sp(13f), color = SportColors.Soft) }
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun SportHeader(r: SportReport, onBack: () -> Unit, onResting: () -> Unit, onWeek: () -> Unit) {
    val openWindow = LocalOpenWindow.current
    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
            .background(Brush.linearGradient(listOf(SportColors.Top, SportColors.Bottom)))
    ) {
        // Pulslinie im Hintergrund
        Canvas(Modifier.fillMaxWidth().height(300.dp)) {
            val p = Path()
            val y = size.height * 0.42f
            p.moveTo(0f, y)
            var x = 0f
            val w = size.width / 5f
            while (x < size.width) {
                p.lineTo(x + w * 0.35f, y); p.lineTo(x + w * 0.42f, y - 40f); p.lineTo(x + w * 0.5f, y + 55f); p.lineTo(x + w * 0.58f, y - 18f); p.lineTo(x + w * 0.64f, y)
                x += w; p.lineTo(x, y)
            }
            drawPath(p, Color.White.copy(alpha = 0.08f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        }
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück", tint = Color.White) }
                Text("Sport & Fitness", color = Color.White, fontWeight = FontWeight.Bold, fontSize = sp(20f))
            }
            Spacer(Modifier.height(8.dp))
            Column(
                Modifier.clip(RoundedCornerShape(20.dp)).clickable(onClickLabel = "VO₂max kurz erklärt") {
                    openWindow(
                        InfoWindow.Explain(
                            "🫁", "VO₂max", "So viel Sauerstoff kann dein Körper bei voller Anstrengung nutzen. Je höher, desto besser deine Ausdauer. " +
                                "Regelmäßiges Ausdauertraining hebt den Wert über Wochen.",
                            value = r.vo2.lastOrNull()?.let { de1(it.value) + " ml/kg/min" },
                        ),
                    )
                }.padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Deine Ausdauer (VO₂max)", color = Color.White.copy(alpha = 0.75f), fontSize = sp(13f))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(r.vo2.lastOrNull()?.let { de1(it.value) } ?: "–", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = sp(56f))
                    Spacer(Modifier.width(6.dp))
                    Text("ml/kg/min", color = Color.White.copy(alpha = 0.7f), fontSize = sp(13f), modifier = Modifier.padding(bottom = 12.dp))
                }
                r.vo2Change?.let { c ->
                    Text(
                        (if (c >= 0) "▲ +" else "▼ ") + de1(c) + " seit " + (r.vo2.firstOrNull()?.date?.format(DateTimeFormatter.ofPattern("MMMM", Locale.GERMAN)) ?: ""),
                        color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = sp(13f),
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background((if (c >= 0) SportColors.Good else SportColors.Warn).copy(alpha = 0.85f)).padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Spark(r.vo2.map { it.value }, Modifier.width(240.dp).height(46.dp), Color.White)
                if (r.vo2Estimated) Text("geschätzt aus Ruhe- und Maximalpuls", color = Color.White.copy(alpha = 0.55f), fontSize = sp(11f))
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SChip("❤️", "${r.hrRest}", "Ruhepuls", onResting)
                SChip("🔥", "${r.hrMax}", "Maximalpuls") {
                    openWindow(
                        InfoWindow.Explain(
                            "🔥", "Maximalpuls", "So schnell schlägt dein Herz höchstens. Ich nehme deinen höchsten gemessenen Wert oder rechne ihn aus dem Alter. " +
                                "Daraus entstehen deine Pulszonen. Ein hoher oder niedriger Wert ist weder gut noch schlecht.",
                            value = "${r.hrMax} Schläge/min",
                        ),
                    )
                }
                SChip("⚡", "${r.intensityMin}", "Intensitätsmin.", onWeek)
            }
        }
    }
}

@Composable
private fun SChip(icon: String, value: String, label: String, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.14f)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("$icon $value", color = Color.White, fontWeight = FontWeight.Bold, fontSize = sp(15f))
        Text(label, color = Color.White.copy(alpha = 0.7f), fontSize = sp(11f))
    }
}

@Composable
private fun Spark(values: List<Double>, modifier: Modifier, color: Color, fill: Boolean = true) {
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val lo = values.min(); val hi = values.max(); val rg = (hi - lo).takeIf { it > 0 } ?: 1.0
        val pts = values.mapIndexed { i, v -> Offset(i * size.width / (values.size - 1), (size.height * (1 - (v - lo) / rg)).toFloat() * 0.85f + size.height * 0.075f) }
        val line = Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
        if (fill) {
            val area = Path().apply { addPath(line); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
            drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.3f), Color.Transparent)))
        }
        drawPath(line, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(color, 4.dp.toPx(), pts.last())
    }
}

@Composable
private fun WeekGoalCard(r: SportReport) {
    SCard("Diese Woche", "WHO-Empfehlung: 150 Intensitätsminuten und 2× Kraft") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(112.dp)) {
                    val w = 12.dp.toPx(); val o = Offset(w / 2, w / 2); val s = Size(size.width - w, size.height - w)
                    drawArc(Color(0xFFE8EEF4), -90f, 360f, false, o, s, style = Stroke(w))
                    val f = (r.intensityMin.toFloat() / r.intensityGoal).coerceAtMost(1f)
                    drawArc(Brush.sweepGradient(listOf(SportColors.Zones[1], SportColors.Zones[2], SportColors.Zones[3], SportColors.Zones[1])), -90f, 360f * f, false, o, s, style = Stroke(w, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${r.intensityMin}", fontWeight = FontWeight.ExtraBold, fontSize = sp(26f), color = SportColors.Ink)
                    Text("von ${r.intensityGoal}", fontSize = sp(11f), color = SportColors.Soft)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Intensitätsminuten", fontWeight = FontWeight.SemiBold, color = SportColors.Ink)
                Text("Moderat zählt einfach, intensiv (Zone 4–5) doppelt.", fontSize = sp(12f), color = SportColors.Soft)
                Spacer(Modifier.height(10.dp))
                Text("Kraft", fontWeight = FontWeight.SemiBold, color = SportColors.Ink)
                Row {
                    repeat(2) { i ->
                        Text("🏋️", fontSize = sp(22f), modifier = Modifier.padding(end = 6.dp).alpha(if (i < r.strengthDays) 1f else 0.25f))
                    }
                    Text("${r.strengthDays} von 2", fontSize = sp(13f), color = SportColors.Soft, modifier = Modifier.align(Alignment.CenterVertically))
                }
            }
        }
    }
}

/** Pulszone in zwei Sätzen: wie es sich anfühlt und was es bringt. */
private fun zoneText(n: Int) = when (n) {
    1 -> "Ganz locker, du könntest dabei singen. Gut zum Aufwärmen und Erholen."
    2 -> "Angenehm, du kannst dich gut unterhalten. Hier baust du Ausdauer und Fettstoffwechsel auf."
    3 -> "Zügig, Reden geht nur noch in kurzen Sätzen. Macht dich auf längeren Strecken schneller."
    4 -> "Anstrengend, nur noch einzelne Wörter. Verbessert dein Tempo, danach brauchst du Erholung."
    else -> "Volle Kraft, nur für kurze Abschnitte. Bringt Spitzenleistung, ein- bis zweimal pro Woche reicht."
}

@Composable
private fun ZonesCard(r: SportReport) {
    val openWindow = LocalOpenWindow.current
    SCard("Pulszonen · 7 Tage", "Nach deiner Herzfrequenzreserve (${r.hrRest}–${r.hrMax})") {
        Row(Modifier.fillMaxWidth().height(18.dp).clip(RoundedCornerShape(9.dp))) {
            r.weekZoneMin.forEachIndexed { i, m -> if (m > 0) Box(Modifier.weight(m.toFloat()).height(18.dp).background(SportColors.Zones[i])) }
        }
        Spacer(Modifier.height(12.dp))
        val maxM = r.weekZoneMin.max().coerceAtLeast(1)
        r.zones.reversed().forEach { z ->
            val m = r.weekZoneMin[z.number - 1]
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Zone kurz erklärt") {
                    openWindow(InfoWindow.Explain("❤️", "Zone ${z.number}: ${z.name}", zoneText(z.number), value = "${z.fromBpm}–${z.toBpm} Schläge/min"))
                }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(26.dp).clip(CircleShape).background(SportColors.Zones[z.number - 1]), contentAlignment = Alignment.Center) {
                    Text("${z.number}", fontWeight = FontWeight.Bold, color = Color.White, fontSize = sp(13f))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.width(108.dp)) {
                    Text(z.name, fontWeight = FontWeight.SemiBold, color = SportColors.Ink, fontSize = sp(14f))
                    Text("${z.fromBpm}–${z.toBpm} bpm", fontSize = sp(11f), color = SportColors.Soft)
                }
                Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xFFEEF2F6))) {
                    Box(Modifier.fillMaxWidth(m.toFloat() / maxM).height(10.dp).clip(RoundedCornerShape(5.dp)).background(SportColors.Zones[z.number - 1]))
                }
                Text("$m min", fontSize = sp(12f), color = SportColors.Ink, modifier = Modifier.width(56.dp).padding(start = 8.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        val below = (r.belowThresholdShare * 100).roundToInt()
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFFF2F7FA)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Aerob $below %  ·  Anaerob ${100 - below} %", fontWeight = FontWeight.Bold, color = SportColors.Ink, fontSize = sp(14f))
                Text("Unter der Schwelle (Zone 1–3) baust du Ausdauer und Fettstoffwechsel auf, darüber Tempohärte. Profis trainieren etwa 80/20.", fontSize = sp(12f), color = SportColors.Soft, lineHeight = sp(16f))
            }
        }
    }
}

@Composable
private fun LoadCard(r: SportReport) {
    val acwr = r.acwr
    val (word, color) = when {
        acwr == null -> "noch zu wenig Daten" to SportColors.Soft
        acwr < 0.8 -> "weniger als gewohnt" to Color(0xFF5B9BFF)
        acwr <= 1.3 -> "optimal" to SportColors.Good
        acwr <= 1.5 -> "fordernd" to SportColors.Warn
        else -> "zu schnell gesteigert" to Color(0xFFF2545B)
    }
    SCard("Trainingslast", "Diese Woche im Vergleich zu deinen letzten 4 Wochen") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(width = 150.dp, height = 90.dp), contentAlignment = Alignment.BottomCenter) {
                Canvas(Modifier.size(width = 150.dp, height = 90.dp)) {
                    val w = 12.dp.toPx(); val d = size.width - w
                    val o = Offset(w / 2, w / 2); val s = Size(d, d)
                    // 0..2.0 auf 180°
                    fun ang(v: Double) = 180f + (v / 2.0 * 180.0).toFloat()
                    drawArc(Color(0xFF5B9BFF).copy(alpha = 0.5f), 180f, ang(0.8) - 180f, false, o, s, style = Stroke(w))
                    drawArc(SportColors.Good, ang(0.8), ang(1.3) - ang(0.8), false, o, s, style = Stroke(w))
                    drawArc(SportColors.Warn, ang(1.3), ang(1.5) - ang(1.3), false, o, s, style = Stroke(w))
                    drawArc(Color(0xFFF2545B), ang(1.5), 360f - ang(1.5), false, o, s, style = Stroke(w))
                    acwr?.let {
                        val a = Math.toRadians(ang(it.coerceIn(0.0, 2.0)).toDouble())
                        val c = Offset(size.width / 2, w / 2 + d / 2)
                        val len = d / 2 - w
                        drawLine(SportColors.Ink, c, Offset(c.x + (len * kotlin.math.cos(a)).toFloat(), c.y + (len * kotlin.math.sin(a)).toFloat()), 3.dp.toPx(), StrokeCap.Round)
                        drawCircle(SportColors.Ink, 5.dp.toPx(), c)
                    }
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(acwr?.let { de1(it).replace(",0", ",0") } ?: "–", fontWeight = FontWeight.ExtraBold, fontSize = sp(30f), color = color)
                Text(word, fontWeight = FontWeight.SemiBold, color = color)
                Text("Bereich 0,8–1,3 steigert die Form mit wenig Verletzungsrisiko.", fontSize = sp(12f), color = SportColors.Soft, lineHeight = sp(16f))
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Belastung pro Woche", fontSize = sp(12f), color = SportColors.Soft)
        Spacer(Modifier.height(6.dp))
        val maxL = r.weeklyLoad.max().coerceAtLeast(1.0)
        Row(Modifier.fillMaxWidth().height(70.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            r.weeklyLoad.forEachIndexed { i, l ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().height((52 * l / maxL).dp.coerceAtLeast(3.dp)).clip(RoundedCornerShape(6.dp))
                        .background(if (i == r.weeklyLoad.lastIndex) SportColors.Bottom else Color(0xFFBFD9E6)))
                    Text(if (i == r.weeklyLoad.lastIndex) "jetzt" else "−${r.weeklyLoad.lastIndex - i}", fontSize = sp(10f), color = SportColors.Soft)
                }
            }
        }
    }
}

@Composable
private fun RestingCard(r: SportReport) {
    val c = r.restingChange
    SCard("Ruhepuls · 90 Tage", c?.let { if (it < 0) "Dein Herz ist ruhiger geworden" else "Leicht gestiegen" }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${r.hrRest}", fontWeight = FontWeight.ExtraBold, fontSize = sp(34f), color = SportColors.Heart)
            Text(" bpm", color = SportColors.Soft, modifier = Modifier.padding(top = 10.dp))
            Spacer(Modifier.weight(1f))
            c?.let {
                Text((if (it < 0) "▼ " else "▲ +") + "${abs(it).roundToInt()} Schläge", fontWeight = FontWeight.Bold, color = Color.White, fontSize = sp(13f),
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (it <= 0) SportColors.Good else SportColors.Warn).padding(horizontal = 10.dp, vertical = 4.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        TrendChart(r.restingTrend, SportColors.Heart)
        Spacer(Modifier.height(6.dp))
        Text("Ein sinkender Ruhepuls heißt: pro Schlag wird mehr Blut gepumpt. Das ist eine der verlässlichsten Folgen von Ausdauertraining.", fontSize = sp(12f), color = SportColors.Soft, lineHeight = sp(16f))
    }
}

/** Punkte plus Trendlinie (lineare Regression). */
@Composable
private fun TrendChart(points: List<DayValue>, color: Color) {
    Canvas(Modifier.fillMaxWidth().height(110.dp)) {
        if (points.size < 2) return@Canvas
        val vs = points.map { it.value }
        val lo = vs.min() - 2; val hi = vs.max() + 2
        val n = points.size
        fun x(i: Int) = i * size.width / (n - 1)
        fun y(v: Double) = (size.height * (1 - (v - lo) / (hi - lo))).toFloat()
        for (k in 0..2) drawLine(Color(0xFFEEF2F6), Offset(0f, size.height * k / 2), Offset(size.width, size.height * k / 2), 1.dp.toPx())
        points.forEachIndexed { i, p -> drawCircle(color.copy(alpha = 0.35f), 2.5.dp.toPx(), Offset(x(i), y(p.value))) }
        // Regression über den Index
        val mx = (n - 1) / 2.0; val my = vs.average()
        val b = vs.indices.sumOf { (it - mx) * (vs[it] - my) } / vs.indices.sumOf { (it - mx) * (it - mx) }
        val a = my - b * mx
        drawLine(color, Offset(0f, y(a)), Offset(size.width, y(a + b * (n - 1))), 3.dp.toPx(), StrokeCap.Round)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        val f = DateTimeFormatter.ofPattern("d. MMM", Locale.GERMAN)
        Text(points.firstOrNull()?.date?.format(f) ?: "", fontSize = sp(10f), color = SportColors.Soft)
        Text(points.lastOrNull()?.date?.format(f) ?: "", fontSize = sp(10f), color = SportColors.Soft)
    }
}

@Composable
private fun ProgressCard(r: SportReport) {
    if (r.progress.isEmpty() && r.recovery == null) return
    SCard("Dein Fortschritt", "Gleiche Einheit, weniger Puls: so sieht bessere Fitness aus") {
        r.progress.take(3).forEach { p ->
            val d = p.firstAvgHr - p.lastAvgHr
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(p.emoji, fontSize = sp(26f))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.type, fontWeight = FontWeight.SemiBold, color = SportColors.Ink)
                    Text("Ø ${p.firstAvgHr} → ${p.lastAvgHr} bpm · ${p.sessions}×", fontSize = sp(12f), color = SportColors.Soft)
                }
                val col = when { d > 0 -> SportColors.Good; d < 0 -> SportColors.Warn; else -> SportColors.Soft }
                Spark(p.points.map { it.toDouble() }, Modifier.width(70.dp).height(30.dp), col, fill = false)
                Spacer(Modifier.width(8.dp))
                Text(when { d > 0 -> "−$d"; d < 0 -> "+${-d}"; else -> "±0" }, fontWeight = FontWeight.Bold, color = col, modifier = Modifier.width(34.dp))
            }
        }
        r.recovery?.let { rec ->
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFFF2F7FA)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("💨", fontSize = sp(24f))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Erholungspuls: −$rec in 1 Minute", fontWeight = FontWeight.Bold, color = SportColors.Ink)
                    Text(if (rec > 12) "Gut: über 12 Schläge gilt als gesunde Erholung." else "Unter 12 Schläge: mehr lockere Einheiten helfen.", fontSize = sp(12f), color = SportColors.Soft)
                }
            }
        }
    }
}

@Composable
private fun RecentCard(r: SportReport) {
    val openWindow = LocalOpenWindow.current
    SCard("Letzte Einheiten") {
        r.recent.forEach { w ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .clickable(onClickLabel = "Einheit ansehen") { openWindow(InfoWindow.Session(w, r.zones)) }.padding(vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFEAF3F8)), contentAlignment = Alignment.Center) { Text(w.emoji, fontSize = sp(22f)) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(w.type, fontWeight = FontWeight.SemiBold, color = SportColors.Ink)
                    Text(
                        w.start.format(DateTimeFormatter.ofPattern("EE d.M.", Locale.GERMAN)) + " · ${w.minutes} min" + (w.avgHr?.let { " · Ø $it bpm" } ?: "") + (w.kcal?.let { " · $it kcal" } ?: ""),
                        fontSize = sp(12f), color = SportColors.Soft,
                    )
                    if (w.hrPerMin.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        val counts = IntArray(5)
                        w.hrPerMin.forEach { b -> de.healthbuddy.app.analysis.SportAnalysis.zoneOf(b, r.zones).takeIf { it > 0 }?.let { counts[it - 1]++ } }
                        Row(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))) {
                            counts.forEachIndexed { i, m -> if (m > 0) Box(Modifier.weight(m.toFloat()).height(6.dp).background(SportColors.Zones[i])) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SportTips(r: SportReport) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(Color(0xFFDDF4EE), Color(0xFFE1EEFF)))).padding(18.dp)) {
        Text("✨ Was dir auffällt", fontWeight = FontWeight.Bold, fontSize = sp(17f), color = SportColors.Ink)
        Spacer(Modifier.height(8.dp))
        r.insights.forEach {
            Row(Modifier.padding(vertical = 5.dp)) {
                Text("•", color = SportColors.Bottom, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Text(it, fontSize = sp(14f), color = SportColors.Ink, lineHeight = sp(19f))
            }
        }
    }
}

@Composable
private fun SportMethod() {
    Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)) {
        Text("So rechnen wir", fontWeight = FontWeight.SemiBold, fontSize = sp(13f), color = SportColors.Soft)
        Text(
            "Maximalpuls nach Tanaka (208 − 0,7 × Alter) oder dein höchster gemessener Wert. Zonen nach Herzfrequenzreserve (Karvonen). " +
                "WHO 2020: 150–300 Minuten moderat pro Woche plus 2× Kraft. Trainingslast als TRIMP nach Edwards, Verhältnis akut zu chronisch nach Gabbett 2016. " +
                "VO₂max von deiner Uhr, sonst geschätzt nach Uth et al. 2004. Erholungspuls nach Cole et al. 1999.",
            fontSize = sp(11f), color = SportColors.Soft, lineHeight = sp(15f),
        )
    }
}

/** Fitness-Fortschritt: früher gegen jetzt, grün = besser. */
@Composable
internal fun FitnessCard(f: de.healthbuddy.app.analysis.FitnessReport) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFDDF7EA), Color.White)))
            .padding(18.dp),
    ) {
        Text("Fitness-Fortschritt" + (if (f.weeks >= 2) " · ${f.weeks} Wochen" else ""), fontSize = sp(12.5f), fontWeight = FontWeight.Bold, color = SportColors.Good)
        Text(f.headline, fontWeight = FontWeight.Bold, fontSize = sp(18f), color = SportColors.Ink, lineHeight = sp(22f))
        Spacer(Modifier.height(12.dp))
        f.metrics.forEachIndexed { i, m ->
            if (i > 0) Box(Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(Color(0xFFEAF0F4)))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(Color(0xFFF2F7FA)), contentAlignment = Alignment.Center) {
                    Text(m.emoji, fontSize = sp(17f))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(m.label, fontWeight = FontWeight.SemiBold, color = SportColors.Ink, fontSize = sp(14f))
                    Text("${m.before}  →  ${m.now}", fontSize = sp(12.5f), color = SportColors.Soft)
                }
                val col = when (m.better) { true -> SportColors.Good; false -> SportColors.Warn; null -> Color(0xFF9AA8B6) }
                Text(
                    (when (m.better) { true -> "▲ "; false -> "▼ "; null -> "≈ " }) + m.change,
                    fontWeight = FontWeight.Bold, color = Color.White, fontSize = sp(12.5f),
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(col).padding(horizontal = 9.dp, vertical = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("Früher = erstes Drittel deiner Daten, jetzt = letztes Drittel. Grün heißt fitter.", fontSize = sp(11.5f), color = SportColors.Soft, lineHeight = sp(15f))
    }
}
