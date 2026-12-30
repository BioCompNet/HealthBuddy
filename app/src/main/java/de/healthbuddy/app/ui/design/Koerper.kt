package de.healthbuddy.app.ui.design

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.analysis.BodyStats
import de.healthbuddy.app.analysis.Outlook
import de.healthbuddy.app.body.BodyPart
import de.healthbuddy.app.goal.GoalDirection
import de.healthbuddy.app.goal.Sex
import de.healthbuddy.app.ui.AvatarFigure
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

private val Ink: Color @Composable get() = LocalRad.current.ink
private val Dim: Color @Composable get() = LocalRad.current.ink.copy(alpha = .72f)
/** „94“ oder „94,5“ */
private fun cm(v: Double) = n1(v).removeSuffix(",0")
private fun Dash.last(p: BodyPart) = BodyStats.latest(body, p)
private fun less(diff: Double, unit: String) = if (abs(diff) < .05) "wie am Anfang" else "${cm(abs(diff))} $unit ${if (diff < 0) "weniger" else "mehr"}"
private val Dash.fat get() = BodyStats.fat(sex, heightCm, body, scale, today)
private val Dash.ratio get() = BodyStats.waistToHeight(last(BodyPart.WAIST), heightCm)
/** Zuletzt bekannter Wert jeder Stelle: Nicht jede Messung hat alle. */
private val Dash.sizes: Map<BodyPart, Double> get() = BodyPart.entries.mapNotNull { p -> last(p)?.let { p to it } }.toMap()
private val Dash.firstSizes: Map<BodyPart, Double> get() = BodyPart.entries.mapNotNull { p -> body.firstOrNull { p in it.values }?.values?.get(p)?.let { p to it } }.toMap()
/** Veränderung des Gewichts seit dem Start, negativ = leichter. */
private val Dash.kgDiff: Double? get() = kg?.let { k -> start?.let { k - it } }
private fun ratioText(v: Double) = String.format(Locale.GERMANY, "%.2f", v)
private fun range(o: Outlook, unit: String) = "${n1(o.low)} bis ${n1(o.high)} $unit"

// ---------- Kacheln ----------

/** Kacheln zu Figur, Maßen, Statistik und Vorhersage. */
@Composable
internal fun BodyBrick(t: Tile<Brick>, at: Area, d: Dash, acts: Acts, c: Color = t.kind.color, go: (Area) -> Unit) {
    val k = t.kind; val ic = k.icon; val tall = t.h > 1; val wide = t.w == 2; val large = tall && wide; val flat = wide && !tall; val size = if (large) 42 else if (tall) 38 else 31
    val measure = { acts.open("measure") }
    when (k) {
        Brick.FIGURE -> Figure(t, d, acts)
        Brick.WEIGHT -> {
            val pace = d.trend?.perWeek?.let { "${signed(it, 2)} kg je Woche" }
            val since = d.kgDiff?.let { x -> less(x, "kg") + if (large && abs(x) >= .05) d.weights.firstOrNull()?.let { " seit ${month(it.first)}" }.orEmpty() else "" }
            val sub = if (large) since else if (tall || wide) pace else if (at == Area.BODY) since else d.remaining?.let { "noch ${kgText(it)} kg" }
            val f = d.trend?.forecast
            Kachel(c, ic, k.label, d.kg?.let { "${n1(it)} kg" } ?: "–", sub ?: if (d.kg == null) "eintragen" else if (d.targetKg > 0) "Ziel ${kgText(d.targetKg)} kg" else "zuletzt", bars = if (t.w * t.h > 1) emptyList() else d.weights.takeLast(7).map { it.second }, zoom = true, big = size, onClick = { if (at == Area.BODY || at == Area.STATS) acts.weightInfo() else go(Area.BODY) }, sideW = if (large) 140 else 186,
                side = if (flat && d.weights.size > 1) { { WeightPath(d, Ink, Color.White.copy(alpha = .35f), Ink, Sun, Modifier.fillMaxWidth().weight(1f), 3.dp) } } else if (large && d.targetKg > 0) { { T("Ziel ${kgText(d.targetKg)} kg" + (f?.let { "\num den ${dayMonth(it)}" } ?: d.remaining?.let { "\nnoch ${kgText(it)} kg" }.orEmpty()), 14.5, weight = FontWeight.Bold, lines = 2, line = 18, align = TextAlign.End, modifier = Modifier.fillMaxWidth()) } } else null) {
                if (tall) WeightPath(d, Ink, Color.White.copy(alpha = .35f), Ink, Sun, Modifier.fillMaxWidth().weight(1f).padding(top = 4.dp), 3.dp)
            }
        }
        Brick.BELLY -> { val l = d.body.mapNotNull { m -> m.values[BodyPart.WAIST]?.let { m.date to it } }
            val ends: @Composable () -> Unit = { Row(Modifier.fillMaxWidth()) { T("${cm(l.first().second)} im ${month(l.first().first)}", 14, weight = FontWeight.Medium, lines = 1, modifier = Modifier.weight(1f)); T(cm(l.last().second), 14, weight = FontWeight.Bold, lines = 1) } }
            val v = d.last(BodyPart.WAIST); val ch = BodyStats.changes(d.body).firstOrNull { it.part == BodyPart.WAIST }
            Kachel(c, ic, k.label, v?.let { "${cm(it)} cm" } ?: "messen", ch?.let { less(it.diff, "cm") } ?: if (v == null) "noch kein Wert" else "erste Messung", big = size, onClick = { acts.open("measure:WAIST") }, sideW = if (large) 150 else 186, side = if (flat && l.size > 1) { { Spark(l.map { it.second }, Ink, Modifier.fillMaxWidth().height(34.dp)); ends() } } else if (large && l.size > 1) { { val x = l[l.size - 2]; T("${signed(l.last().second - x.second)} cm\nseit ${dayMonth(x.first)}", 14.5, weight = FontWeight.Bold, lines = 2, line = 18, align = TextAlign.End, modifier = Modifier.fillMaxWidth()) } } else null) {
                if (tall && l.size > 1) { Spark(l.map { it.second }, Ink, Modifier.fillMaxWidth().weight(1f).padding(top = 12.dp, bottom = 8.dp)); ends() } else if (tall) T("Beim nächsten Messen siehst du den Verlauf.", 14.5, weight = FontWeight.Medium, lines = 3, modifier = Modifier.padding(top = 6.dp))
            }
        }
        Brick.FAT -> { val f = d.fat; val kilo = f?.let { x -> d.kg?.let { it * x.pct / 100 } }
            Kachel(c, ic, k.label, f?.let { (if (it.measured) "" else "ca. ") + "${n0(it.pct)} %" } ?: "–", f?.let { if (it.measured) "von deiner Waage" else "geschätzt" } ?: if (d.heightCm < 100) "Größe fehlt" else if (d.sex == Sex.FEMALE) "Hals, Bauch, Hüfte" else "Hals und Bauch", subLines = if (tall) 3 else 1, big = size, sideW = 190, side = if (flat) { { if (kilo == null) T("Miss diese Stellen, dann rechne ich es aus.", 14.5, weight = FontWeight.Medium, lines = 3) else { Row2("Fett", "${n0(kilo)} kg"); Row2("ohne Fett", "${n0(d.kg!! - kilo)} kg"); RadGauge((f!!.pct / 100).toFloat(), modifier = Modifier.padding(top = 5.dp)) } } } else null, onClick = {
                if (f == null) measure() else acts.explain("💧", "Fettanteil", if (f.measured) "Der letzte Wert deiner Körperfettwaage. Solche Waagen schwanken von Tag zu Tag, der Verlauf zählt mehr als ein einzelner Wert." else "Geschätzt aus Hals, Bauch${if (d.sex == Sex.FEMALE) ", Hüfte" else ""} und Größe, mit der Formel der US Navy (Hodgdon und Beckett 1984). Einzelne Werte können um einige Prozentpunkte danebenliegen. Gut geeignet ist sie, um deinen Verlauf zu sehen.")
            }) { if (tall) { Box(Modifier.weight(1f)); if (kilo == null) T(if (f == null) "Miss diese Stellen, dann rechne ich es aus." else "Tippe für die Erklärung", 14.5, weight = FontWeight.Medium, lines = 3) else { if (large) T("Der Verlauf zählt mehr als ein einzelner Wert.", 14.5, weight = FontWeight.Medium, lines = 2, modifier = Modifier.padding(bottom = 6.dp)); Row2("Fett", "${n0(kilo)} kg"); Row2("ohne Fett", "${n0(d.kg!! - kilo)} kg", Modifier.padding(top = 3.dp, bottom = 8.dp)); RadGauge((f!!.pct / 100).toFloat()) } } }
        }
        Brick.MUSCLE -> { val x = d.comp; val s = x?.fatShare
            Kachel(c, ic, k.label, when { x == null -> "offen"; x.good == true -> if (d.gain) "wachsen" else "gut gehalten"; s == null -> "stabil"; else -> "mehr Kraft" }, when { x == null -> "braucht Fettwaage"; s != null && x.weightChange < 0 -> "${pct(s)} % war Fett"; else -> "${signed(x.leanChange)} kg ohne Fett" }, big = if (large) 32 else if (x?.good == true && !d.gain) 24 else 27, subLines = if (tall) 2 else 1, side = if (flat) { { if (x == null) T("Vier Messungen über zwei Wochen reichen.", 14.5, weight = FontWeight.Medium, lines = 3) else { Row2("Fett", "${signed(x.fatChange)} kg"); Row2("ohne Fett", "${signed(x.leanChange)} kg"); Row2("Gewicht", "${signed(x.weightChange)} kg") } } } else null, onClick = {
                acts.explain("💪", x?.title ?: "Muskeln", x?.advice ?: "Dafür braucht die App den Fettanteil von einer Körperfettwaage, die ihre Werte an Health Connect gibt: mindestens vier Messungen über zwei Wochen.")
            }) { if (tall) { Box(Modifier.weight(1f)); if (large && x != null) { Row2("Fett", "${signed(x.fatChange)} kg"); Row2("ohne Fett", "${signed(x.leanChange)} kg", Modifier.padding(vertical = 3.dp)) }; T(x?.advice ?: "Vier Messungen über zwei Wochen reichen.", 14, weight = FontWeight.Medium, lines = if (wide) 2 else 4, line = 17.5) } }
        }
        Brick.STATS -> { val l = BodyStats.changes(d.body); val sum = l.sumOf { it.diff }; val n = l.size
            Kachel(c, ic, k.label, if (n > 0) "${cm(abs(sum))} cm" else d.kgDiff?.takeIf { abs(it) >= .05 }?.let { "${n1(abs(it))} kg" } ?: "ansehen", if (n > 0) (if (sum <= 0) "weniger Umfang" else "mehr Umfang") else d.kgDiff?.takeIf { abs(it) >= .05 }?.let { if (it <= 0) "weniger" else "mehr" } ?: "Vergleiche", big = if (large) 38 else 29, onClick = { go(Area.STATS) }, end = if (t.w * t.h > 1) null else { { Next() } },
                side = if (flat && n > 0) { { l.take(3).forEach { Row2(it.part.label, "${signed(it.diff)} cm") } } } else null) {
                if (tall) Column(Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.SpaceEvenly) {
                    l.take(if (large) 3 else 4).forEach { Row2(it.part.label, "${signed(it.diff)} cm") }
                    if (large) d.kgDiff?.let { Row2("Gewicht", "${signed(it)} kg") }
                }
            }
        }
        Brick.FORECAST -> Goal(d, wide, tall, end = { if (flat) Next() }, c = c) { acts.open("forecast") }
        Brick.SIZES -> { val v = d.sizes
            Kachel(c, ic, k.label, if (tall && wide) "" else if (v.isEmpty()) "messen" else "${v.size} von ${BodyPart.entries.size}", if (tall && wide) "" else d.body.lastOrNull()?.let { "am ${it.date.dayOfMonth}.${it.date.monthValue}." } ?: "mit dem Rad", onClick = if (wide && tall) null else measure, sideW = 200, side = if (flat && v.isNotEmpty()) { { v.entries.toList().take(6).chunked(2).forEach { two -> Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) { two.forEach { (p, x) -> Row2(if (p == BodyPart.THIGH) "Schenkel" else p.label, cm(x), Modifier.weight(1f)) }; if (two.size == 1) Box(Modifier.weight(1f)) } } } } else null) {
                if (tall && !wide) Column(Modifier.weight(1f).fillMaxWidth().padding(top = 3.dp), verticalArrangement = Arrangement.SpaceEvenly) { v.entries.take(5).forEach { (p, x) -> Row2(p.label, "${cm(x)} cm") } }
                if (tall && wide) Column(Modifier.fillMaxSize().padding(top = 2.dp), verticalArrangement = Arrangement.SpaceEvenly) { (BodyPart.entries.map { it } + listOf(null)).chunked(2).forEach { two -> Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { two.forEach { p ->
                    Row(Modifier.weight(1f).height(34.tall()).tile(Color.Transparent, 8, p?.let { "${it.label} messen" } ?: "Alle Messungen") { if (p != null) acts.open("measure:${p.name}") else acts.tab(2, null) }, verticalAlignment = Alignment.CenterVertically) {
                        T(p?.label ?: "Alle Messungen ›", 15, if (p == null) Dim else Ink, lines = 1, modifier = Modifier.weight(1f)); if (p != null) T(v[p]?.let { cm(it) } ?: "+", 16, weight = FontWeight.Bold)
                    }
                } } } }
            }
        }
        Brick.PHOTOS -> Kachel(c, ic, k.label, "${d.photos}", if (d.photos == 1) "Foto" else if (d.photos == 0) "erstes machen" else "Fotos vergleichen", big = size, onClick = { acts.classic("photos") }, side = if (flat) { { T("Gleiche Haltung, gleiches Licht: so siehst du den Unterschied am besten.", 14, weight = FontWeight.Medium, lines = 4, line = 17.5) } } else null) {
            if (tall) { Box(Modifier.weight(1f)); T(if (wide) "Gleiche Haltung, gleiches Licht: so siehst du den Unterschied am besten." else "Gleiche Haltung, gleiches Licht.", 14.5, weight = FontWeight.Medium, lines = 3, line = 18, modifier = Modifier.padding(bottom = 7.dp)); TileButton(if (d.photos > 1) "Vergleichen" else "Ansehen") { acts.classic("photos") } }
        }
        Brick.RATIO -> Ratio(d, wide, tall, acts)
        Brick.GIRTHS -> { val l = BodyStats.changes(d.body); val sum = l.sumOf { it.diff }
            Kachel(c, ic, if (l.isEmpty() || !large) k.label else "Umfang seit ${month(l.minOf { it.since })}", if (l.isEmpty()) (if (d.body.isEmpty()) "Noch 2 Messungen" else "Noch 1 Messung") else "${cm(abs(sum))} cm" + if (large) (if (sum <= 0) " weniger" else " mehr") else "", if (l.isEmpty()) (if (d.body.isEmpty()) "Miss zweimal, dann siehst du den Unterschied." else "Beim nächsten Messen siehst du den Unterschied.") else if (large) "" else if (sum <= 0) "weniger" else "mehr", big = if (l.isEmpty()) 25 else 29, subLines = 2, onClick = { if (l.isEmpty()) measure() else acts.tab(2, null) }, sideW = 160, side = if (flat && l.isNotEmpty()) { { l.take(3).forEach { Row2(it.part.label, "${signed(it.diff)} cm") } } } else null) {
                if (tall && l.isNotEmpty()) { val max = l.maxOf { abs(it.diff) }.coerceAtLeast(.1)
                    Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.SpaceEvenly) { l.take(5).forEach { x -> Row(verticalAlignment = Alignment.CenterVertically) {
                        T(if (x.part == BodyPart.THIGH) "Schenkel" else x.part.label, 14, lines = 1, line = 17, modifier = Modifier.width(if (wide) 74.dp else 66.dp))
                        if (wide) Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.fillMaxWidth((abs(x.diff) / max * .74f).toFloat().coerceAtLeast(.03f)).height(12.dp).clip(CircleShape).background(if (x.diff <= 0) Rose else Sky)); T((if (x.diff > .04) "+" else "") + cm(if (x.diff > 0) x.diff else -x.diff) + " cm", 14, lines = 1, line = 17, modifier = Modifier.padding(start = 7.dp)) }
                        else T(signed(x.diff), 14.5, weight = FontWeight.Bold, lines = 1)
                    } } }
                }
            }
        }
        Brick.LOST -> { val s = d.comp?.takeIf { it.weightChange < 0 }?.fatShare; val x = d.kgDiff
            Kachel(c, ic, k.label, if (s != null) "${pct(s)} % Fett" else x?.takeIf { it <= -.05 }?.let { "${n1(-it)} kg" } ?: "–", if (s != null) "${n1((-d.comp!!.fatChange).coerceAtLeast(0.0))} von ${n1(-d.comp.weightChange)} kg" else if (x != null && x <= -.05) "seit dem Start" else "kommt noch", big = if (large) 38 else 28, onClick = { acts.classic("trend") }, side = if (flat && s != null) { { RadGauge(s.toFloat()); Column(Modifier.padding(top = 5.dp)) { Row2("Fett", "${signed(d.comp!!.fatChange)} kg"); Row2("ohne Fett", "${signed(d.comp.leanChange)} kg") } } } else null) {
                if (tall && s != null) { Box(Modifier.weight(1f)); Row2("Fett", "${signed(d.comp!!.fatChange)} kg"); Row2("ohne Fett", "${signed(d.comp.leanChange)} kg", Modifier.padding(top = 3.dp, bottom = 8.dp)); RadGauge(s.toFloat()) } else if (tall) { Box(Modifier.weight(1f)); T("Mit einer Körperfettwaage siehst du hier, wie viel davon Fett war.", 14.5, weight = FontWeight.Medium, lines = 4, line = 18) }
            }
        }
        Brick.BUTTER -> { val n = d.kgDiff?.takeIf { it < 0 }?.let { BodyStats.butter(-it) } ?: 0
            Kachel(c, ic, k.label, if (n > 0) "$n Stück" else "–", if (n > 0) "je 250 g sind weg" else "kommt noch", onClick = { acts.explain("🧈", "So viel Butter", if (n > 0) "Du bist ${n1(-(d.kgDiff ?: 0.0))} kg leichter als am Start. Das wiegt so viel wie $n Stück Butter zu 250 g." else "Sobald du leichter bist als am Start, siehst du hier, wie vielen Stück Butter das entspricht.") }, side = if (flat && n > 0) { { Sticks(minOf(n, 40), 10) } } else null) {
                if (tall) Column(Modifier.weight(1f), verticalArrangement = Arrangement.Bottom) { Sticks(minOf(n, if (wide) 64 else 32), if (wide) 16 else 8) }
            }
        }
        Brick.CURVE -> Kachel(c, ic, if (wide) k.label else "Kurve", d.kg?.let { "${n1(it)} kg" } ?: "–", d.trend?.perWeek?.let { "${signed(it, 2)} kg je Woche" } ?: "Tempo braucht mehr Werte", big = if (large) 38 else 29, onClick = { acts.classic("trend") }, side = if (flat && d.weights.size > 1) { { WeightPath(d, Ink, Rose.copy(alpha = .28f), Ink, Sun, Modifier.fillMaxWidth().weight(1f), 3.dp) } } else null) {
            if (tall) WeightPath(d, Ink, Rose.copy(alpha = .28f), Ink, Sun, Modifier.fillMaxWidth().weight(1f).padding(top = 4.dp), 3.5.dp)
        }
        else -> Unit
    }
}
private fun pct(share: Double) = n0((share * 100).coerceIn(0.0, 100.0))
private fun month(d: LocalDate) = d.format(DateTimeFormatter.ofPattern("MMMM", Locale.GERMAN))
@Composable private fun BoxScope.Next() = Ic(Icons.Rounded.ChevronRight, 27, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 7.dp))

/** Butterstücke in Reihen. */
@Composable private fun Sticks(n: Int, per: Int) = Column { (0 until n).chunked(per).forEach { r -> Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) { r.forEach { Box(Modifier.size(14.dp, 9.dp).clip(RoundedCornerShape(3.dp)).background(Ink)) } } } }

/** Zieldatum immer mit Spanne; ohne klares Tempo steht der Grund da. */
@Composable
private fun Goal(d: Dash, wide: Boolean, tall: Boolean = false, end: (@Composable BoxScope.() -> Unit)? = null, c: Color = Sun, onClick: () -> Unit) {
    val t = d.trend; val f = t?.forecast
    val (value, sub) = when {
        d.kg == null -> "Noch offen" to "Wieg dich ein paar Mal, dann rechne ich."
        d.direction == GoalDirection.HOLD || d.targetKg <= 0 -> "Kein Zielgewicht" to "Ohne Ziel zeige ich nur den Verlauf."
        t?.reached == true -> "Ziel erreicht" to "${kgText(d.targetKg)} kg"
        f != null -> (if (wide) "${kgText(d.targetKg)} kg um den ${dayMonth(f)}" else dayMonth(f)) to (if (t.earliest != null && t.latest != null) (if (wide) "zwischen ${dayMonth(t.earliest)} und ${dayMonth(t.latest)}" else "${t.earliest.dayOfMonth}.${t.earliest.monthValue}. bis ${t.latest.dayOfMonth}.${t.latest.monthValue}.") else "bei deinem Tempo")
        t?.perWeek == null -> "Noch zu früh" to "Es fehlen noch ein paar Tage auf der Waage."
        else -> "Kein Datum" to "Dein Gewicht hält gerade."
    }
    Kachel(c, Icons.Rounded.Timeline, "Vorhersage", value, sub, big = if (wide) 26 else 23, subLines = if (tall) 3 else 1, end = end, onClick = onClick) {
        if (tall) WeightPath(d, Ink, Color.White.copy(alpha = .4f), Ink, Color.White, Modifier.fillMaxWidth().weight(1f).padding(top = 4.dp), 3.dp)
    }
}

@Composable
private fun Figure(t: Tile<Brick>, d: Dash, acts: Acts) {
    var then by rememberSaveable { mutableStateOf(false) }
    val now = d.sizes; val before = d.firstSizes; val first = d.body.firstOrNull()?.date
    val two = d.body.size > 1 && before != now
    Kachel(Color.White, if (t.h == 1) t.kind.icon else null, if (then && first != null) "Am ${first.dayOfMonth}.${first.monthValue}." else t.kind.label, if (t.h == 1) (if (now.isEmpty()) "messen" else "ansehen") else "", big = 25, onClick = { acts.open("measure") }, side = if (t.h == 1 && t.w == 2 && now.isNotEmpty()) { { now.entries.take(3).forEach { (p, x) -> Row2(p.label, "${cm(x)} cm") } } } else null) {
        if (t.h > 1) {
            AvatarFigure(if (then) before else now, null, Modifier.fillMaxWidth().weight(1f).padding(top = 2.dp), onPart = { acts.open("measure:${it.name}") })
            if (two) Box(Modifier.fillMaxWidth().height(34.tall()).tile(Area.BODY.tint, 17, "Vergleichen") { then = !then }, contentAlignment = Alignment.Center) { T(if (then) "Heute zeigen" else "Damals zeigen", 14.5, weight = FontWeight.Bold, lines = 1) }
            else if (now.isEmpty()) Box(Modifier.fillMaxWidth().height(34.tall()).tile(Area.BODY.tint, 17, "Messen") { acts.open("measure") }, contentAlignment = Alignment.Center) { T("Jetzt messen", 14.5, weight = FontWeight.Bold, lines = 1) }
        }
    }
}

/** Bauchumfang geteilt durch Körpergröße, mit dem Bereich, der für Erwachsene als gesund gilt. */
@Composable
private fun Ratio(d: Dash, wide: Boolean, tall: Boolean, acts: Acts) {
    val v = d.ratio; val waist = d.last(BodyPart.WAIST); val first = d.body.firstOrNull { BodyPart.WAIST in it.values }?.values?.get(BodyPart.WAIST)
    val explain = { acts.explain("📏", "Bauch und Größe", "Bauchumfang geteilt durch Körpergröße. Für Erwachsene gelten 0,4 bis 0,49 als gesunder Bereich. Ab 0,5 steigt das Risiko für Herz und Stoffwechsel, ab 0,6 deutlicher (Leitlinie NICE NG246). Bei einem BMI über 35 und in der Schwangerschaft sagt der Wert weniger aus.") }
    if (v == null || waist == null) { Kachel(Color.White, Icons.Rounded.Straighten, if (wide) "Bauch im Verhältnis zur Größe" else "Bauch zu Größe", if (d.heightCm < 100) "Größe fehlt" else "Bauch messen", if (d.heightCm < 100) "in den Einstellungen" else "dann rechne ich es aus", big = 25, onClick = { if (d.heightCm < 100) acts.tab(3, "target") else acts.open("measure:WAIST") }); return }
    val rest = waist - d.heightCm * BodyStats.HEALTHY
    val hint = if (rest > 0) "noch ${cm(ceil(rest * 2) / 2)} cm bis 0,5" else "im gesunden Bereich"
    val ink = Ink; val a = .4; val b = .7
    val x = { q: Double -> ((q - a) / (b - a)).toFloat().coerceIn(.03f, .97f) }
    val scale: @Composable ColumnScope.() -> Unit = {
            Canvas(Modifier.fillMaxWidth().height(28.dp)) {
                val y = size.height / 2; val h = 14.dp.toPx(); val m5 = x(.5) * size.width; val m6 = x(.6) * size.width
                clipPath(Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, y - h / 2, size.width, y + h / 2, CornerRadius(h / 2))) }) {
                    drawRect(Mint, Offset(0f, 0f), Size(m5, size.height)); drawRect(Sun, Offset(m5, 0f), Size(m6 - m5, size.height)); drawRect(Apricot, Offset(m6, 0f), Size(size.width - m6, size.height))
                }
                if (first != null && abs(first - waist) >= .5) drawCircle(ink.copy(alpha = .4f), 5.dp.toPx(), Offset(x(first / d.heightCm) * size.width, y))
                val p = Offset(x(v) * size.width, y); drawCircle(ink, 13.dp.toPx(), p); drawCircle(Color.White, 7.dp.toPx(), p)
            }
            val fs = androidx.compose.ui.platform.LocalDensity.current.fontScale
            BoxWithConstraints(Modifier.fillMaxWidth().height(20.tall())) {
                val w = maxWidth
                T("0,5", 13.5, weight = FontWeight.Bold, modifier = Modifier.offset(x = w * x(.5) - 11.dp), lines = 1)
                if (wide && first != null && x(first / d.heightCm) - x(.5) > .14f * fs) T("Start", 13.5, weight = FontWeight.Medium, modifier = Modifier.offset(x = (w * x(first / d.heightCm) - 16.dp).coerceAtMost(w - 36.dp * fs)), lines = 1)
            }
    }
    Kachel(Color.White, Icons.Rounded.Straighten, if (wide && tall) "Bauch im Verhältnis zur Größe" else "Bauch zu Größe", ratioText(v), if (wide && tall) "" else hint, onClick = explain, sideW = 176, side = if (wide && !tall) scale else null, end = if (!wide || !tall) null else { { T(hint, 15.5, weight = FontWeight.Bold, lines = 1, modifier = Modifier.align(Alignment.TopEnd).padding(top = 42.dp, end = 15.dp)) } }) {
        if (tall) {
            Box(Modifier.weight(1f)); scale()
            if (wide) T("Unter 0,5 gilt als gesunder Bereich.", 14.5, weight = FontWeight.Medium, lines = 2, modifier = Modifier.padding(top = 3.dp))
        }
    }
}

// ---------- Statistiken als eigene Seite (für das Drehrad) ----------

@Composable
internal fun StatsPage(d: Dash, acts: Acts) = RadFrame(Area.STATS.tint, "statistik", head = { HeadTitle("Statistiken"); HeadPill(Icons.Rounded.Straighten, "Messen", dark = true) { acts.open("measure") }; HeadButton(Icons.Rounded.Close, "Schließen", acts.back) }, wheel = null) {
    BrickGrid(Board((Area.STATS.start.tiles + listOf(Tile(Brick.FAT), Tile(Brick.MUSCLE), Tile(Brick.SIZES, 2, 2))).filter { it.kind.fits(d) })) { BodyBrick(it, Area.STATS, d, acts, go = {}) }
}

// ---------- Messen ----------

private const val KG = "KG"
private fun decode(s: String) = s.split(";").mapNotNull { p -> p.substringAfter("=", "").toDoubleOrNull()?.let { p.substringBefore("=") to it } }.toMap()
private fun encode(m: Map<String, Double>) = m.entries.joinToString(";") { "${it.key}=${it.value}" }

/** Das Rad als Maßband: Letztes Mal ist eingestellt, gedreht wird nur, was sich geändert hat. */
@Composable
internal fun MeasurePage(d: Dash, acts: Acts, first: BodyPart?) {
    val keys = listOf(KG) + BodyPart.entries.map { it.name }
    var key by rememberSaveable { mutableStateOf(first?.name ?: if (d.weights.lastOrNull()?.first == d.today) BodyPart.NECK.name else KG) }
    var text by rememberSaveable { mutableStateOf("") }
    var typing by rememberSaveable { mutableStateOf(false) }
    var typed by rememberSaveable(key) { mutableStateOf("") }
    var leaving by rememberSaveable { mutableStateOf(false) }
    val vals = decode(text); val ink = Ink
    val part = BodyPart.entries.firstOrNull { it.name == key }
    val name = part?.label ?: "Gewicht"; val unit = if (part == null) "kg" else "cm"
    fun old(k: String): Double? = if (k == KG) d.kg else d.last(BodyPart.valueOf(k))
    val known = old(key); val value = vals[key] ?: known ?: part?.typicalCm ?: d.start ?: 80.0
    val set = { v: Double -> text = encode(vals + (key to (v * 10).roundToInt() / 10.0)); leaving = false }
    val save = {
        vals[KG]?.let(acts.addWeight)
        acts.measure(vals.filterKeys { it != KG }.mapKeys { BodyPart.valueOf(it.key) })
        text = ""; acts.back()
    }
    val next = {
        val done = vals + (key to (value * 10).roundToInt() / 10.0); text = encode(done)
        val i = keys.indexOf(key); (keys.drop(i + 1) + keys.take(i)).firstOrNull { it !in done }?.let { key = it }
        Unit
    }
    val type = { typed.replace(',', '.').toDoubleOrNull()?.takeIf { it in (if (part == null) 25.0..350.0 else 10.0..250.0) }?.let { set(it); typed = ""; typing = false } }
    val close = { if (vals.isEmpty()) acts.back() else leaving = true }
    BackHandler(enabled = vals.isNotEmpty() && !leaving) { leaving = true }
    val dial = DialLook(Rose, ink, ink, 296, 282, 256, 72, 186, 2.6f, 10, 36, 2.5f)
    RadFrame(Area.BODY.tint, "messen", below = dial.height, head = {
        HeadTitle("Messen"); if (vals.isEmpty()) HeadPill(Icons.Rounded.Keyboard, "Tippen") { typing = !typing } else HeadPill(Icons.Rounded.Check, if (vals.size == 1) "Speichern" else "${vals.size} speichern", dark = true, onClick = save); HeadButton(Icons.Rounded.Close, "Schließen", close)
    }, wheel = { Dial(value, .1, key, set, next, dial, "$name übernehmen", if (part == null) 250..3500 else 100..2500) }) {
        if (leaving) Row(Modifier.fillMaxWidth().tile(Color.White, 26).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            T(if (vals.size == 1) "1 Wert speichern?" else "${vals.size} Werte speichern?", 16, weight = FontWeight.Bold, modifier = Modifier.weight(1f)); TileButton("Nein", null, ink.copy(alpha = .08f), ink) { text = ""; acts.back() }; TileButton("Ja", Icons.Rounded.Check, onClick = save)
        }
        val chips = rememberScrollState()
        LaunchedEffect(key, chips.maxValue) { if (chips.maxValue in 1 until Int.MAX_VALUE) chips.animateScrollTo(chips.maxValue * keys.indexOf(key) / (keys.size - 1)) }
        Row(Modifier.fillMaxWidth().horizontalScroll(chips), horizontalArrangement = Arrangement.spacedBy(7.dp)) { keys.forEach { k -> val on = k == key; val done = k in vals; val fg = if (on) Color.White else ink; val label = if (k == KG) "Gewicht" else BodyPart.valueOf(k).label
            Row(Modifier.height(42.tall()).tile(if (on) ink else Color.White, 21, label) { key = k }.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) { if (done) Ic(Icons.Rounded.Check, 18, fg, Modifier.padding(end = 3.dp)); T(label, 15.5, fg, FontWeight.Bold, lines = 1) }
        } }
        Row(Modifier.fillMaxWidth().height(440.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val figure = d.sizes + vals.filterKeys { it != KG }.mapKeys { BodyPart.valueOf(it.key) }
            AvatarFigure(figure, null, Modifier.weight(1.12f).fillMaxHeight(), ring = part, onPart = { key = it.name })
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Column {
                    T(name, 19, weight = FontWeight.Bold, lines = 1)
                    if (typing) Row(Modifier.fillMaxWidth().height(62.dp).tile(Color.White, 22).padding(start = 14.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) { Line(typed, { typed = it.take(6) }, cm(value), ink, ink.copy(alpha = .45f), 27, Modifier.weight(1f), action = ImeAction.Done, number = true) { type() }; IconBox(Icons.Rounded.Check, "Übernehmen", 44, 22, ink, Color.White, 24) { type() } }
                    else Big(n1(value), 68, weight = FontWeight.Bold, tight = -0.05, modifier = Modifier.tile(Color.Transparent, 10, "Wert tippen") { typing = true })
                    T(unit, 19, weight = FontWeight.Bold)
                }
                val before = if (part == null) d.weights.lastOrNull { it.first < d.today } else d.body.lastOrNull { part in it.values && it.date < d.today }?.let { it.date to it.values.getValue(part) }
                Column(Modifier.fillMaxWidth().tile(Color.White, 20).padding(horizontal = 14.dp, vertical = 10.dp)) {
                    if (before == null) T("Dein erster Wert", 15.5, weight = FontWeight.Bold) else if (key !in vals && abs(value - before.second) < .05) {
                        val days = ChronoUnit.DAYS.between(before.first, d.today)
                        T("Letzter Wert", 15.5, weight = FontWeight.Bold); T(if (days == 1L) "von gestern" else "vor $days Tagen", 14.5, weight = FontWeight.Medium)
                    } else {
                        val diff = (value * 10).roundToInt() / 10.0 - before.second; val days = ChronoUnit.DAYS.between(before.first, d.today)
                        T(if (abs(diff) < .05) "Unverändert" else less(diff, unit), 15.5, weight = FontWeight.Bold)
                        T((if (abs(diff) < .05) "seit " else "als vor ") + if (days == 1L) (if (abs(diff) < .05) "gestern" else "1 Tag") else "$days Tagen", 14.5, weight = FontWeight.Medium)
                    }
                }
                T(part?.hint?.replaceFirstChar { it.uppercase() } ?: "Am besten morgens, vor dem Frühstück", 15, weight = FontWeight.Medium, line = 19.5, modifier = Modifier.padding(horizontal = 4.dp))
                T(if (known == null) "Dreh das Rad auf deinen Wert und tippe auf den Haken." else "Der letzte Wert ist eingestellt. Dreh nur, was sich geändert hat.", 15, Dim, FontWeight.Medium, line = 19.5, modifier = Modifier.padding(horizontal = 4.dp))
            }
        }
    }
}

// ---------- Vorhersage ----------

@Composable
internal fun ForecastPage(d: Dash, acts: Acts) {
    val t = d.trend; val goal = t?.forecast; val ink = Ink
    val days = remember(d.today, goal) { BodyStats.forecastDays(d.today, goal) }
    var at by rememberSaveable { mutableIntStateOf(minOf(2, days.lastIndex)) }
    val i = at.coerceIn(days.indices); val day = days[i]; val ahead = ChronoUnit.DAYS.between(d.today, day)
    fun kgOn(x: LocalDate) = if (x == d.today) d.kg?.let { Outlook(it, it, it) } else t?.let { BodyStats.weightOn(it, d.today, x) }
    val turn = listOf(Rose, Sky, Sun, Mint, Lavender)
    val items = days.mapIndexed { n, x -> val last = x == goal
        Spoke(if (x == d.today) "Heute" else "${x.dayOfMonth}. ${x.format(DateTimeFormatter.ofPattern("MMM", Locale.GERMAN)).removeSuffix(".").take(3)}", if (last) Icons.Rounded.Flag else if (n == 0) Icons.Rounded.Today else Icons.Rounded.Event, if (last) Apricot else turn[n % turn.size], value = kgOn(x)?.let { n1(it.mid) } ?: "")
    }
    RadFrame(Area.ALL.tint, "vorhersage", head = {
        HeadTitle("Vorhersage")
        HeadButton(Icons.Rounded.Info, "So rechne ich") { acts.explain("🔮", "So rechne ich", "Ich schreibe dein Tempo weiter: beim Gewicht das der letzten vier Wochen, bei den Maßen den Verlauf der letzten vier Monate. Je weiter weg, desto größer die Spanne. Es ist keine Zusage: Oft wird es mit der Zeit langsamer, und Urlaub oder Krankheit kann niemand vorhersehen.") }
        HeadButton(Icons.Rounded.Close, "Schließen", acts.back)
    }, wheel = { bg -> Wheel(items, i, { at = it }, Icons.AutoMirrored.Rounded.KeyboardReturn, "Zurück", acts.back, loop = false, look = LocalRad.current.wheel, ground = bg) }) {
        val w = kgOn(day); val unit = cell()
        Box(Modifier.fillMaxWidth().height((unit * 2 + SPACE).dp)) {
            Kachel(Color.White, Icons.Rounded.MonitorWeight, if (ahead == 0L) "Gewicht heute" else "Gewicht am ${dayMonth(day)}", w?.let { (if (ahead == 0L) "" else "etwa ") + "${n1(it.mid)} kg" } ?: "Noch offen",
                if (w == null) (if (d.kg == null) "Wieg dich ein paar Mal, dann geht es los." else "Dafür fehlen noch ein paar Tage auf der Waage.") else if (ahead == 0L) "Dreh am Rad in die Zukunft" else range(w, "kg"), big = 41, subLines = 2, onClick = { acts.classic("trend") }) {
                if (d.weights.size > 1) Fan(d, days.last(), day, Modifier.fillMaxWidth().weight(1f).padding(top = 6.dp))
            }
        }
        val waist = BodyStats.trend(d.body, BodyPart.WAIST, d.today); val far = ahead > BodyStats.HORIZON
        val belly = d.last(BodyPart.WAIST)
        if (waist != null && belly != null) Pair2 {
            val o = if (ahead == 0L) Outlook(belly, belly, belly) else waist.inDays(minOf(ahead, BodyStats.HORIZON))
            val note = if (ahead == 0L) "gemessen" else if (far) "in 12 Wochen" else "${n0(o.low)} bis ${n0(o.high)} cm"
            Box(Modifier.weight(1f)) { Kachel(Rose, Icons.Rounded.Straighten, "Bauch", (if (ahead == 0L) "" else "ca. ") + "${if (ahead == 0L) cm(o.mid) else n0(o.mid)} cm", note, onClick = { acts.open("measure:WAIST") }) }
            Box(Modifier.weight(1f)) {
                if (!d.teen && d.heightCm >= 100) Kachel(Color.White, Icons.Rounded.AccessibilityNew, "Bauch zu Größe", ratioText(o.mid / d.heightCm), if (ahead == 0L) "unter 0,5 ist gesund" else "heute ${ratioText(belly / d.heightCm)}", onClick = { acts.open("stats") })
                else Kachel(Color.White, Icons.Rounded.Straighten, "Bauch heute", "${cm(belly)} cm", "gemessen", onClick = { acts.open("measure:WAIST") })
            }
        }
        Pair2 { Goal(d, true) { acts.classic("trend") } }
        val more = BodyPart.entries.filter { it != BodyPart.WAIST }.mapNotNull { BodyStats.trend(d.body, it, d.today) }
        more.chunked(2).forEach { two -> Pair2 { two.forEach { p -> val now = d.last(p.part)!!; val o = p.inDays(minOf(ahead, BodyStats.HORIZON))
            Box(Modifier.weight(1f)) { Kachel(Color.White, Icons.Rounded.Straighten, p.part.label, if (ahead == 0L) "${cm(now)} cm" else "ca. ${n0(o.mid)} cm", if (ahead == 0L) "gemessen" else "heute ${cm(now)} cm", onClick = { acts.open("measure:${p.part.name}") }) }
        }; if (two.size == 1) Box(Modifier.weight(1f)) } }
        val none = BodyPart.entries.filter { p -> (p == BodyPart.WAIST && waist == null) || (p != BodyPart.WAIST && more.none { it.part == p }) }
        if (none.isNotEmpty()) { val n = none.maxOf { BodyStats.count(d.body, it, d.today) }
            Row(Modifier.fillMaxWidth().tile(ink.copy(alpha = .06f), 26, "Messen") { acts.open("measure:${none.first().name}") }.padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                Ic(Icons.Rounded.HourglassTop, 24)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    T(if (none.size > 3) "Körpermaße" else none.joinToString(", ") { it.label }, 15.5, weight = FontWeight.Bold)
                    T(when { n == 0 -> "Noch keine Messung. "; n == 1 -> "Erst 1 Messung. "; n < BodyStats.MIN_POINTS -> "Erst $n Messungen. "; else -> "Die Messungen liegen noch dicht beieinander. " } + "Ab ${BodyStats.MIN_POINTS} Messungen über drei Wochen gibt es eine Vorhersage.", 14.5, weight = FontWeight.Medium, line = 18.5)
                }
            }
        }
    }
}

/** Gewicht bis heute als Linie, danach gepunktet mit wachsender Spanne; [mark] ist der gewählte Tag. */
@Composable
private fun Fan(d: Dash, end: LocalDate, mark: LocalDate, modifier: Modifier) {
    val ink = Ink; val t = d.trend
    val ahead = if (t?.perWeek == null) 0L else ChronoUnit.DAYS.between(d.today, end)
    val past = maxOf(42L, ahead).let { p -> if (ahead > 0) p else minOf(p, ChronoUnit.DAYS.between(d.weights.first().first, d.today)).coerceAtLeast(7L) }; val from = d.today.minusDays(past)
    val pts = d.weights.filter { !it.first.isBefore(from) }.ifEmpty { d.weights.takeLast(1) }
    val steps = if (t == null) emptyList() else (0L..ahead step maxOf(1L, ahead / 24)).toList().let { if (it.last() == ahead) it else it + ahead }.mapNotNull { n -> BodyStats.weightOn(t, d.today, d.today.plusDays(n))?.let { n to it } }
    val target = d.targetKg.takeIf { it > 0 && d.direction != GoalDirection.HOLD && abs(it - pts.last().second) < 25 }
    val all = pts.map { it.second } + steps.flatMap { listOf(it.second.low, it.second.high) } + listOfNotNull(target)
    val lo = all.min(); val hi = maxOf(all.max(), lo + 1)
    val meter = rememberTextMeasurer(); val style = LocalTextStyle.current.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = ink)
    Canvas(modifier) {
        val pad = 8.dp.toPx(); val total = (past + ahead).coerceAtLeast(1)
        fun x(n: Long) = pad + (n + past).toFloat() / total * (size.width - 2 * pad)
        fun y(k: Double) = pad + ((hi - k) / (hi - lo)).toFloat() * (size.height - 2 * pad)
        if (target != null) {
            drawLine(ink.copy(alpha = .55f), Offset(0f, y(target)), Offset(size.width, y(target)), 1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 5.dp.toPx())))
            val l = meter.measure("Ziel ${kgText(target)}", style); val below = y(target) - l.size.height < 0
            drawText(l, topLeft = Offset(0f, if (below) y(target) + 2.dp.toPx() else y(target) - l.size.height - 1.dp.toPx()))
        }
        if (steps.size > 1) {
            drawPath(Path().apply { steps.forEachIndexed { n, (s, o) -> if (n == 0) moveTo(x(s), y(o.high)) else lineTo(x(s), y(o.high)) }; steps.reversed().forEach { (s, o) -> lineTo(x(s), y(o.low)) }; close() }, ink.copy(alpha = .16f))
            drawPath(Path().apply { steps.forEachIndexed { n, (s, o) -> if (n == 0) moveTo(x(s), y(o.mid)) else lineTo(x(s), y(o.mid)) } }, ink, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f, 9.dp.toPx()))))
        }
        drawPath(Path().apply { pts.forEachIndexed { n, (a, k) -> val p = Offset(x(ChronoUnit.DAYS.between(d.today, a)), y(k)); if (n == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }, ink, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        val n = ChronoUnit.DAYS.between(d.today, mark)
        val k = if (n == 0L || ahead == 0L) pts.last().second else t?.let { BodyStats.weightOn(it, d.today, mark)?.mid }
        if (k != null) { drawCircle(ink, 9.dp.toPx(), Offset(x(minOf(n, ahead)), y(k))); drawCircle(Sun, 5.5.dp.toPx(), Offset(x(minOf(n, ahead)), y(k))) }
    }
}
