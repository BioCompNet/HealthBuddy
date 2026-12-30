package de.healthbuddy.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.analysis.SleepAnalysis
import de.healthbuddy.app.analysis.SleepReport
import de.healthbuddy.app.analysis.SleepStage
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

internal object SleepColors {
    val NightTop = Color(0xFF15103A)
    val NightBottom = Color(0xFF3A2C7C)
    val Deep = Color(0xFF3949C9)
    val Light = Color(0xFF7FA8FF)
    val Rem = Color(0xFFB27CFF)
    val Awake = Color(0xFFFFB45C)
    val Card = Color.White
    val Page = Color(0xFFF5F3FC)
    val Ink = Color(0xFF221B45)
    val Soft = Color(0xFF6E6890)
    val Good = Color(0xFF2EB67D)
    fun of(s: SleepStage) = when (s) { SleepStage.DEEP -> Deep; SleepStage.LIGHT -> Light; SleepStage.REM -> Rem; SleepStage.AWAKE -> Awake; else -> Light }
}

private fun sp(v: Float) = TextUnit(v, TextUnitType.Sp)
private val HM = DateTimeFormatter.ofPattern("HH:mm")

/** Ganze Schlafseite: Kopf mit Schlafwert, Hypnogramm, Phasen, Kennzahlen, Erholung, Rhythmus, Trend, Tipps. */
@Composable
fun SleepContent(r: SleepReport, onBack: () -> Unit = {}, part: Int = 0, hunger: de.healthbuddy.app.analysis.SleepHungerReport? = null) {
    // part 1–4 nur für Vorschaubilder (lange Seite in Stücken), 0 = alles
    fun show(p: Int) = part == 0 || part == p
    Column(Modifier.fillMaxWidth().background(SleepColors.Page)) {
        if (show(1)) SleepHeader(r, onBack)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (show(1)) HypnogramCard(r)
            if (show(2)) { PhasesCard(r); SleepMetricsGrid(r) }
            if (show(3)) { RecoveryCard(r); hunger?.let { SleepHungerCard(it) }; RhythmCard(r) }
            if (show(4)) { TrendCard(r); TipsCard(r); MethodCard() }
        }
    }
}

/** Schlaf & Hunger: kcal am Tag nach kurzen und nach langen Nächten. */
@Composable
private fun SleepHungerCard(h: de.healthbuddy.app.analysis.SleepHungerReport) {
    SleepCard("Schlaf & Hunger", "Was du am Tag danach isst (letzte 30 Tage)") {
        val max = listOfNotNull(h.kcalAfterShort, h.kcalAfterLong, 1.0).max()
        @Composable
        fun bar(label: String, v: Double?, n: Int, c: Color) {
            Column(Modifier.padding(bottom = 8.dp)) {
                Row {
                    Text(label, fontSize = sp(13f), color = SleepColors.Soft, modifier = Modifier.weight(1f))
                    Text(v?.let { "${it.roundToInt()} kcal" } ?: "–", fontSize = sp(14f), fontWeight = FontWeight.Bold, color = SleepColors.Ink)
                }
                Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(Color(0xFFEFEDF7))) {
                    if (v != null) Box(Modifier.fillMaxWidth((v / max).toFloat()).height(14.dp).clip(RoundedCornerShape(7.dp)).background(c))
                }
                Text("$n Tage", fontSize = sp(11f), color = SleepColors.Soft)
            }
        }
        bar("😪 nach kurzen Nächten (unter 6,5 h)", h.kcalAfterShort, h.shortNights, SleepColors.Awake)
        bar("😴 nach langen Nächten (ab 7 h)", h.kcalAfterLong, h.longNights, SleepColors.Light)
        h.extraKcal?.let { e ->
            Text(
                (if (e >= 0) "+" else "−") + "${kotlin.math.abs(e).roundToInt()} kcal",
                fontSize = sp(26f), fontWeight = FontWeight.ExtraBold, color = if (e >= 150) SleepColors.Awake else SleepColors.Good,
            )
        }
        Text(h.text, fontSize = sp(13f), color = SleepColors.Ink, lineHeight = sp(18f))
        Text("Studien: im Schnitt rund +250 kcal nach zu wenig Schlaf (Al Khatib 2017).", fontSize = sp(11f), color = SleepColors.Soft, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Antippen öffnet eine kurze Erklärung zum Wert. */
@Composable
private fun Modifier.explains(emoji: String, title: String, text: String, value: String?): Modifier {
    val openWindow = LocalOpenWindow.current
    return clickable(onClickLabel = "$title kurz erklärt") { openWindow(InfoWindow.Explain(emoji, title, text, value)) }
}

/** Dauer und Uhrzeiten einer Nacht. */
private fun nightWindow(n: de.healthbuddy.app.analysis.SleepNight) = InfoWindow.Explain(
    "🌙", "Nacht auf " + n.date.format(DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)),
    "Im Bett von ${n.start.format(HM)} bis ${n.end.format(HM)} Uhr (${SleepAnalysis.fmtH(n.inBedMin.toDouble())})." +
        (if (n.hasStages) " Tiefschlaf ${SleepAnalysis.fmtH(n.minutesIn(SleepStage.DEEP).toDouble())}, REM ${SleepAnalysis.fmtH(n.minutesIn(SleepStage.REM).toDouble())}." else "") +
        (n.restingHr?.let { " Ruhepuls $it." } ?: ""),
    value = SleepAnalysis.fmtH(n.asleepMin.toDouble()) + " geschlafen",
)

@Composable
private fun SleepCard(title: String, subtitle: String? = null, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(SleepColors.Card).padding(18.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = sp(17f), color = SleepColors.Ink)
        subtitle?.let { Text(it, fontSize = sp(13f), color = SleepColors.Soft) }
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun SleepHeader(r: SleepReport, onBack: () -> Unit) {
    val openWindow = LocalOpenWindow.current
    val n = r.night
    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
            .background(Brush.verticalGradient(listOf(SleepColors.NightTop, SleepColors.NightBottom)))
    ) {
        // Sterne
        Canvas(Modifier.fillMaxWidth().height(330.dp)) {
            val stars = listOf(0.08 to 0.12, 0.22 to 0.30, 0.35 to 0.08, 0.62 to 0.16, 0.78 to 0.07, 0.9 to 0.28, 0.12 to 0.55, 0.88 to 0.6, 0.7 to 0.45, 0.5 to 0.33)
            stars.forEachIndexed { i, (x, y) ->
                drawCircle(Color.White.copy(alpha = if (i % 3 == 0) 0.9f else 0.45f), radius = if (i % 3 == 0) 3.2f else 2f, center = Offset((x * size.width).toFloat(), (y * size.height).toFloat()))
            }
            // Mondsichel
            val c = Offset(size.width * 0.84f, size.height * 0.16f)
            drawCircle(Color(0xFFFFE8A3), radius = 26.dp.toPx(), center = c)
            drawCircle(SleepColors.NightTop, radius = 22.dp.toPx(), center = c + Offset(12.dp.toPx(), -7.dp.toPx()))
        }
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück", tint = Color.White) }
                Text("Schlaf", color = Color.White, fontWeight = FontWeight.Bold, fontSize = sp(20f))
            }
            Text(n.date.format(DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)), color = Color.White.copy(alpha = 0.7f), fontSize = sp(13f))
            Spacer(Modifier.height(14.dp))
            ScoreRing(r.score, r.verdict.word)
            Spacer(Modifier.height(16.dp))
            androidx.compose.foundation.layout.FlowRow(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HeaderChip("😴", SleepAnalysis.fmtH(n.asleepMin.toDouble()), "geschlafen") { openWindow(nightWindow(n)) }
                HeaderChip("🛏️", "${n.start.format(HM)} – ${n.end.format(HM)}", "im Bett") { openWindow(nightWindow(n)) }
                HeaderChip("🎯", "${r.durationGoal.low.toInt()}–${r.durationGoal.high.toInt()} h", "Ziel") {
                    openWindow(InfoWindow.Explain("🎯", "Schlafziel", "So viel Schlaf empfehlen Schlafmediziner in deinem Alter. Entscheidend ist, dass du dich tagsüber wach fühlst.", "${r.durationGoal.low.toInt()} bis ${r.durationGoal.high.toInt()} Stunden"))
                }
            }
        }
    }
}

@Composable
private fun HeaderChip(icon: String, value: String, label: String, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.12f)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("$icon $value", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = sp(13f))
        Text(label, color = Color.White.copy(alpha = 0.65f), fontSize = sp(11f))
    }
}

@Composable
private fun ScoreRing(score: Int, word: String) {
    Box(
        Modifier.size(170.dp).clip(CircleShape).explains(
            "🌙", "Schlafwert", "Fasst deine Nacht in einer Zahl von 0 bis 100 zusammen: Dauer zählt am meisten, dazu Effizienz, Tief- und REM-Schlaf, Regelmäßigkeit und Ruhe.", "$score · $word",
        ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(170.dp)) {
            val w = 14.dp.toPx()
            val inset = w / 2
            val sz = Size(size.width - w, size.height - w)
            drawArc(Color.White.copy(alpha = 0.14f), 135f, 270f, false, Offset(inset, inset), sz, style = Stroke(w, cap = StrokeCap.Round))
            drawArc(
                Brush.sweepGradient(listOf(SleepColors.Rem, SleepColors.Light, SleepColors.Rem)),
                135f, 270f * score / 100f, false, Offset(inset, inset), sz, style = Stroke(w, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$score", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = sp(52f))
            Text("Schlafwert", color = Color.White.copy(alpha = 0.8f), fontSize = sp(13f), lineHeight = sp(16f))
            FitText(word, Modifier.padding(horizontal = 26.dp), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = sp(14f), lineHeight = sp(17f))
        }
    }
}

private val STAGE_ROWS = listOf(SleepStage.AWAKE, SleepStage.REM, SleepStage.LIGHT, SleepStage.DEEP)

@Composable
private fun HypnogramCard(r: SleepReport) {
    val n = r.night
    val names = (52 * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 2f)).dp
    SleepCard("Dein Schlafverlauf", "Schlafzyklen von etwa 90 Minuten: Tiefschlaf vor allem früh, REM gegen Morgen") {
        Row {
            Column(Modifier.height(150.dp).width(names), verticalArrangement = Arrangement.SpaceAround) {
                STAGE_ROWS.forEach { FitText(it.label, fontSize = sp(12f), color = SleepColors.of(it), fontWeight = FontWeight.SemiBold) }
            }
            Canvas(Modifier.fillMaxWidth().height(150.dp)) {
                val total = n.inBedMin.coerceAtLeast(1).toFloat()
                val rowH = size.height / 4f
                val barH = rowH * 0.62f
                fun y(s: SleepStage) = rowH * STAGE_ROWS.indexOf(s).coerceAtLeast(2) + (rowH - barH) / 2
                // Hilfslinien
                for (i in 0..3) drawLine(Color(0xFFEDEAF7), Offset(0f, rowH * i + rowH / 2), Offset(size.width, rowH * i + rowH / 2), 1.dp.toPx())
                val spans = n.stages.sortedBy { it.fromMin }
                spans.zipWithNext().forEach { (a, b) ->
                    val x = b.fromMin / total * size.width
                    drawLine(Color(0xFFD5D0EA), Offset(x, y(a.stage) + barH / 2), Offset(x, y(b.stage) + barH / 2), 1.5.dp.toPx())
                }
                spans.forEach { s ->
                    val x0 = s.fromMin / total * size.width
                    val x1 = s.toMin / total * size.width
                    drawRoundRect(SleepColors.of(s.stage), Offset(x0, y(s.stage)), Size((x1 - x0).coerceAtLeast(2f), barH), CornerRadius(5.dp.toPx()))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = names, top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            val step = (n.inBedMin / 4).toLong()
            for (i in 0..4) Text(n.start.plusMinutes(step * i).format(HM), fontSize = sp(11f), color = SleepColors.Soft)
        }
    }
}

@Composable
private fun PhasesCard(r: SleepReport) {
    val n = r.night
    SleepCard("Schlafphasen", "Anteil am Schlaf und typischer Bereich für Erwachsene") {
        // gestapelter Balken
        Row(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(8.dp))) {
            listOf(SleepStage.DEEP to r.deepShare, SleepStage.LIGHT to r.lightShare, SleepStage.REM to r.remShare).forEach { (s, f) ->
                if (f > 0) Box(Modifier.weight(f.toFloat()).height(16.dp).background(SleepColors.of(s)))
            }
        }
        Spacer(Modifier.height(14.dp))
        PhaseRow(SleepStage.DEEP, n.minutesIn(SleepStage.DEEP), r.deepShare, r.deepRange, "Körperliche Erholung, Wachstumshormon, Immunsystem")
        PhaseRow(SleepStage.LIGHT, n.minutesIn(SleepStage.LIGHT), r.lightShare, r.lightRange, "Übergang, Gedächtnis-Sortierung")
        PhaseRow(SleepStage.REM, n.minutesIn(SleepStage.REM), r.remShare, r.remRange, "Träume, Gefühle verarbeiten, Lernen")
        PhaseRow(SleepStage.AWAKE, n.minutesIn(SleepStage.AWAKE), null, null, "Kurzes Aufwachen ist normal, du merkst es meist nicht")
    }
}

@Composable
private fun PhaseRow(s: SleepStage, minutes: Int, share: Double?, range: de.healthbuddy.app.analysis.Range?, what: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(SleepColors.of(s)))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (s == SleepStage.AWAKE) "Wach" else "${s.label}schlaf".replace("REMschlaf", "REM-Schlaf"), fontWeight = FontWeight.SemiBold, color = SleepColors.Ink, fontSize = sp(15f))
                Spacer(Modifier.width(8.dp))
                Text(SleepAnalysis.fmtH(minutes.toDouble()) + (share?.let { " · ${(it * 100).roundToInt()} %" } ?: ""), color = SleepColors.Soft, fontSize = sp(13f))
            }
            Text(what, fontSize = sp(12f), color = SleepColors.Soft)
            if (share != null && range != null) {
                Spacer(Modifier.height(6.dp))
                RangeBar(share, range, SleepColors.of(s))
            }
        }
    }
}

/** Skala 0–70 %, der typische Bereich hell hinterlegt, dein Wert als Punkt. */
@Composable
private fun RangeBar(v: Double, range: de.healthbuddy.app.analysis.Range, color: Color, max: Double = 0.7) {
    val inRange = v in range
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.weight(1f).height(14.dp)) {
            val h = 6.dp.toPx(); val y = (size.height - h) / 2
            drawRoundRect(Color(0xFFEFEDF7), Offset(0f, y), Size(size.width, h), CornerRadius(h))
            val x0 = (range.low / max * size.width).toFloat(); val x1 = (range.high / max * size.width).toFloat()
            drawRoundRect(color.copy(alpha = 0.28f), Offset(x0, y), Size(x1 - x0, h), CornerRadius(h))
            val x = (v.coerceAtMost(max) / max * size.width).toFloat()
            drawCircle(Color.White, 7.dp.toPx(), Offset(x, size.height / 2))
            drawCircle(color, 5.dp.toPx(), Offset(x, size.height / 2))
        }
        Spacer(Modifier.width(8.dp))
        Text(
            if (inRange) "im Bereich" else if (v < range.low) "eher wenig" else "viel",
            fontSize = sp(11f), fontWeight = FontWeight.SemiBold,
            color = if (inRange) SleepColors.Good else Color(0xFFE59A2F),
        )
    }
}

@Composable
private fun SleepMetricsGrid(r: SleepReport) {
    val n = r.night
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricTile(Modifier.weight(1f), "Effizienz", "${(r.efficiency * 100).roundToInt()} %", "Zeit im Bett geschlafen · gut ab 85 %", r.efficiency >= 0.85,
                "Anteil der Zeit im Bett, in der du wirklich geschlafen hast. Ab 85 % ist es gut. Geh erst ins Bett, wenn du müde bist, das hebt den Wert.")
            MetricTile(Modifier.weight(1f), "Eingeschlafen", "${n.latencyMin} min", "normal bis 30 min", n.latencyMin <= 30,
                "So lange hast du zum Einschlafen gebraucht. Bis 30 Minuten ist normal. Unter 5 Minuten heißt oft, dass du sehr müde warst.")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricTile(Modifier.weight(1f), "Wach in der Nacht", "${n.wasoMin} min", "nach dem Einschlafen · gut unter 30 min", n.wasoMin <= 30,
                "Alle Wachzeiten nach dem ersten Einschlafen zusammen. Unter 30 Minuten ist gut, kurzes Aufwachen gehört dazu.")
            MetricTile(Modifier.weight(1f), "Atmung", n.breathsPerMin?.let { "${"%.1f".format(Locale.GERMAN, it)} /min" } ?: "–", "Ruhe-Atemfrequenz · normal 12–20", n.breathsPerMin?.let { it in 12.0..20.0 } ?: true,
                "Atemzüge pro Minute im Schlaf. 12 bis 20 sind normal. Wichtig ist dein eigener Wert: Steigt er mehrere Nächte, kann das ein Infekt oder Stress sein.")
        }
    }
}

@Composable
private fun MetricTile(modifier: Modifier, title: String, value: String, hint: String, ok: Boolean, explain: String) {
    Column(modifier.clip(RoundedCornerShape(22.dp)).background(SleepColors.Card).explains("🌙", title, explain, value).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(if (ok) SleepColors.Good else Color(0xFFE59A2F)))
            Spacer(Modifier.width(6.dp))
            Text(title, fontSize = sp(13f), color = SleepColors.Soft)
        }
        Text(value, fontSize = sp(24f), fontWeight = FontWeight.ExtraBold, color = SleepColors.Ink)
        Text(hint, fontSize = sp(11f), color = SleepColors.Soft, lineHeight = sp(14f))
    }
}

@Composable
private fun RecoveryCard(r: SleepReport) {
    val n = r.night
    SleepCard("Erholung in der Nacht", "Verglichen mit deinem eigenen Durchschnitt der letzten 30 Nächte") {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val hrDiff = if (n.restingHr != null && r.hrBaseline != null) n.restingHr - r.hrBaseline else null
            CompareTile(Modifier.weight(1f), "❤️ Ruhepuls", n.restingHr?.let { "$it" } ?: "–", "Schläge/min",
                r.hrBaseline?.let { "Ø ${it.roundToInt()}" }, hrDiff?.let { (if (it <= 0) "" else "+") + it.roundToInt() }, hrDiff?.let { it <= 2 } ?: true,
                "Dein niedrigster ruhiger Puls in der Nacht. Gut ist ein Wert um oder unter deinem Schnitt. Höher ist er oft nach Alkohol, spätem Essen, Stress oder bei einem Infekt.")
            val hrvDiff = if (n.hrvMs != null && r.hrvBaseline != null) n.hrvMs - r.hrvBaseline else null
            CompareTile(Modifier.weight(1f), "〰️ HRV", n.hrvMs?.let { "${it.roundToInt()}" } ?: "–", "ms (RMSSD)",
                r.hrvBaseline?.let { b -> r.hrvSd?.let { "Normal ${(b - it).roundToInt()}–${(b + it).roundToInt()}" } ?: "Ø ${b.roundToInt()}" },
                hrvDiff?.let { (if (it < 0) "" else "+") + it.roundToInt() }, hrvDiff?.let { d -> d >= -(r.hrvSd ?: 5.0) } ?: true,
                "Wie unterschiedlich lang die Pausen zwischen deinen Herzschlägen sind. Gut ist ein Wert in deinem Normalbereich oder darüber, dann ist dein Körper erholt. Vergleiche dich nur mit dir selbst.")
        }
        Spacer(Modifier.height(10.dp))
        Text("Ein niedriger Ruhepuls und eine HRV im oder über deinem Normalbereich zeigen: Dein Körper hat sich gut erholt.", fontSize = sp(12f), color = SleepColors.Soft)
    }
}

@Composable
private fun CompareTile(modifier: Modifier, title: String, value: String, unit: String, base: String?, diff: String?, good: Boolean, explain: String) {
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(Color(0xFFF6F4FD)).explains(title.substringBefore(" "), title.substringAfter(" "), explain, "$value $unit").padding(12.dp)) {
        Text(title, fontSize = sp(13f), color = SleepColors.Soft)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, fontSize = sp(28f), fontWeight = FontWeight.ExtraBold, color = SleepColors.Ink)
            Spacer(Modifier.width(4.dp))
            Text(unit, fontSize = sp(11f), color = SleepColors.Soft, modifier = Modifier.padding(bottom = 6.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            diff?.let {
                Text(it, fontSize = sp(12f), fontWeight = FontWeight.Bold, color = Color.White,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (good) SleepColors.Good else Color(0xFFE59A2F)).padding(horizontal = 6.dp, vertical = 1.dp))
                Spacer(Modifier.width(6.dp))
            }
            base?.let { Text(it, fontSize = sp(12f), color = SleepColors.Soft) }
        }
    }
}

@Composable
private fun RhythmCard(r: SleepReport) {
    val nights = r.history.takeLast(14)
    val openWindow = LocalOpenWindow.current
    SleepCard("Dein Rhythmus", "Wann du schläfst, letzte 14 Nächte") {
        // Achse 21:00 bis 11:00 = 14 h
        val from = 21 * 60; val span = 14 * 60
        Column {
            nights.forEach { n ->
                val s = (n.start.hour * 60 + n.start.minute).let { if (it < 12 * 60) it + 24 * 60 else it } - from
                val e = s + n.inBedMin
                val weekend = n.date.dayOfWeek.value >= 6
                Row(
                    Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClickLabel = "Nacht ansehen") { openWindow(nightWindow(n)) }.padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(n.date.format(DateTimeFormatter.ofPattern("EE", Locale.GERMAN)).take(2), fontSize = sp(11f), color = SleepColors.Soft, modifier = Modifier.width(26.dp))
                    Canvas(Modifier.weight(1f).height(10.dp)) {
                        val x0 = s.toFloat() / span * size.width; val x1 = e.toFloat() / span * size.width
                        drawRoundRect(if (weekend) SleepColors.Rem else SleepColors.Light, Offset(x0, 0f), Size(x1 - x0, size.height), CornerRadius(size.height / 2))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 26.dp, top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("21", "0", "3", "6", "9", "11").forEach { Text("$it Uhr".replace("11 Uhr", "11"), fontSize = sp(10f), color = SleepColors.Soft) }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MiniFact(Modifier.weight(1f), "Schwankung", r.midpointSdMin?.let { "± $it min" } ?: "–", r.midpointSdMin?.let { it <= 30 } ?: true, "Schlafmitte · gut unter 30",
                "So stark verschiebt sich die Mitte deines Schlafs von Nacht zu Nacht. Unter 30 Minuten ist gut. Feste Aufstehzeiten helfen am meisten.")
            MiniFact(Modifier.weight(1f), "Wochenend-Jetlag", r.socialJetlagMin?.let { SleepAnalysis.fmtH(it.toDouble()) } ?: "–", r.socialJetlagMin?.let { it < 60 } ?: true, "gut unter 1 h",
                "So viel später schläfst du am Wochenende. Unter 1 Stunde merkt dein Körper kaum etwas, darüber ist es wie eine kleine Zeitumstellung.")
        }
    }
}

@Composable
private fun MiniFact(modifier: Modifier, title: String, value: String, ok: Boolean, hint: String, explain: String) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xFFF6F4FD)).explains("🕰️", title, explain, value).padding(10.dp)) {
        Text(title, fontSize = sp(12f), color = SleepColors.Soft)
        Text(value, fontSize = sp(18f), fontWeight = FontWeight.Bold, color = if (ok) SleepColors.Ink else Color(0xFFD9822B))
        Text(hint, fontSize = sp(10f), color = SleepColors.Soft)
    }
}

@Composable
private fun TrendCard(r: SleepReport) {
    val h = r.history
    val openWindow = LocalOpenWindow.current
    SleepCard("Schlafdauer · 30 Tage", r.avgSleepMin14?.let { "Ø ${SleepAnalysis.fmtH(it.toDouble())} in den letzten 2 Wochen" }) {
        Canvas(
            Modifier.fillMaxWidth().height(120.dp).pointerInput(h) {
                detectTapGestures { p -> h.getOrNull((p.x / size.width * h.size).toInt())?.let { openWindow(nightWindow(it)) } }
            },
        ) {
            val maxH = 10.5f
            val g = r.durationGoal
            val yOf = { hrs: Float -> size.height * (1f - hrs / maxH) }
            drawRect(SleepColors.Good.copy(alpha = 0.10f), Offset(0f, yOf(g.high.toFloat())), Size(size.width, yOf(g.low.toFloat()) - yOf(g.high.toFloat())))
            val bw = size.width / h.size.coerceAtLeast(1)
            h.forEachIndexed { i, n ->
                val hrs = n.asleepMin / 60f
                val c = if (hrs >= g.low) SleepColors.Light else Color(0xFFFFC98A)
                drawRoundRect(c, Offset(i * bw + bw * 0.18f, yOf(hrs)), Size(bw * 0.64f, size.height - yOf(hrs)), CornerRadius(bw * 0.3f))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(SleepColors.Good.copy(alpha = 0.25f)))
            Spacer(Modifier.width(6.dp))
            Text("Zielbereich ${r.durationGoal.low.toInt()}–${r.durationGoal.high.toInt()} h", fontSize = sp(11f), color = SleepColors.Soft)
        }
    }
}

@Composable
private fun TipsCard(r: SleepReport) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFFEDE6FF), Color(0xFFE3F0FF)))).padding(18.dp)
    ) {
        Text("✨ Was dir auffällt", fontWeight = FontWeight.Bold, fontSize = sp(17f), color = SleepColors.Ink)
        Spacer(Modifier.height(8.dp))
        r.insights.forEach {
            Row(Modifier.padding(vertical = 5.dp)) {
                Text("•", color = SleepColors.Rem, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Text(it, fontSize = sp(14f), color = SleepColors.Ink, lineHeight = sp(19f))
            }
        }
    }
}

@Composable
private fun MethodCard() {
    Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)) {
        Text("So rechnen wir", fontWeight = FontWeight.SemiBold, fontSize = sp(13f), color = SleepColors.Soft)
        Text(
            "Schlafwert aus Dauer (35), Effizienz (20), Tief- und REM-Anteil (20), Regelmäßigkeit (15) und ruhiger Nacht (10). " +
                "Dauer nach Empfehlung von AASM/SRS und National Sleep Foundation, Phasen-Bereiche nach Ohayon et al. 2004, " +
                "Wochenend-Jetlag nach Wittmann et al. 2006. Die Phasen misst deine Uhr über Puls und Bewegung: gut für Trends, aber kein Schlaflabor.",
            fontSize = sp(11f), color = SleepColors.Soft, lineHeight = sp(15f),
        )
    }
}
