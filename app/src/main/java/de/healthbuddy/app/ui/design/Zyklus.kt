package de.healthbuddy.app.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.goal.Sex
import de.healthbuddy.app.mind.CyclePause
import de.healthbuddy.app.mind.CycleReport
import de.healthbuddy.app.mind.Flow
import de.healthbuddy.app.mind.MOODS
import de.healthbuddy.app.mind.Symptom
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

private val FLOW_COLORS = listOf(Color.White, Color(0xFFFFD0D6), Color(0xFFFFA8B2), Coral, Color(0xFFE0485C))
private val FLOW_ICONS = listOf(Icons.Rounded.Block, Icons.Rounded.Grain, Icons.Rounded.WaterDrop, Icons.Rounded.WaterDrop, Icons.Rounded.WaterDrop)
/** Weinrot ist auf dunklem Grund kaum zu sehen. */
private val Blood: Color @Composable get() = if (LocalMind.current.s.dark) Coral else Wine

// ---------- Kurze Texte ----------

private fun month(d: LocalDate) = d.month.getDisplayName(TextStyle.FULL, Locale.GERMAN)
/** „7. bis 11. Januar“ oder „29. Januar bis 2. Februar“ */
internal fun span(r: ClosedRange<LocalDate>): String = if (r.start.month == r.endInclusive.month) "${r.start.dayOfMonth}. bis ${r.endInclusive.dayOfMonth}. ${month(r.endInclusive)}" else "${r.start.dayOfMonth}. ${month(r.start)} bis ${r.endInclusive.dayOfMonth}. ${month(r.endInclusive)}"
private fun days(n: Int) = if (n == 1) "1 Tag" else "$n Tage"
private fun later(n: Int) = "$n ${if (n == 1) "Tag" else "Tage"} später"

/** „Tag 19“, für Rad und Übersichten. */
internal val CycleReport.dayText: String get() = pause?.let { "Pause" } ?: day?.let { "Tag $it" } ?: "offen"
internal val CycleReport.nextText: String get() = when {
    pause != null -> pause.label
    day == null -> "Periode eintragen"
    bleeding -> "Periode"
    lateDays > 0 -> later(lateDays)
    next != null && today >= next.start -> "kann bald kommen"
    else -> next?.let { "Periode ab ${it.start.dayOfMonth}.${it.start.monthValue}." } ?: ""
}
/** Dieselben Worte für die Übersicht des bisherigen Designs. */
internal object CycleWords {
    fun CycleReport.day() = dayText
    fun CycleReport.next() = nextText.ifEmpty { "Zyklus" }
}
private val CycleReport.basis: String get() = if (!own) "grob geschätzt, noch ohne deine Zyklen" else if (lengths.size == 1) "geschätzt aus 1 Zyklus" else "geschätzt aus ${lengths.size} Zyklen"

private fun explainWeight(acts: Acts) = acts.explain("💧", "Gewicht und Zyklus", "Während der Periode hält der Körper oft Wasser. In einer Studie mit 42 Frauen waren es im Schnitt rund 0,5 kg mehr auf der Waage. Das ist kein Fett und geht von selbst wieder weg. Am besten vergleichst du dein Gewicht immer mit demselben Zyklustag im Monat davor.\n\nQuelle: Kanellakis 2023, Am J Hum Biol, 10.1002/ajhb.23951")
private fun explainHunger(acts: Acts) = acts.explain("🍽️", "Hunger und Zyklus", "In den etwa zwei Wochen vor der Periode essen viele Frauen etwas mehr, im Schnitt rund 170 kcal am Tag. Das ist normal und kein Rückschritt. Eiweiß und Ballaststoffe halten länger satt.\n\nQuelle: Tucker 2025, Nutr Rev, 10.1093/nutrit/nuae093")
private fun explainLate(acts: Acts) = acts.explain("🩸", "Später als geschätzt", "Zyklen schwanken, zum Beispiel durch Stress, Krankheit, Reisen oder wenig Essen. Könntest du schwanger sein, hilft ein Test. Bleibt die Periode länger als drei Monate aus, lass es in einer Frauenarztpraxis abklären.")

// ---------- Kacheln ----------

@Composable
internal fun CycleBrick(t: Tile<Brick>, c: Color, d: Dash, acts: Acts) {
    val look = LocalMind.current; val k = t.kind; val ic = k.icon; val tall = t.h > 1; val wide = t.w == 2
    if (k == Brick.PRIVACY) {
        val s = d.mindSet; val net = (if (s.coachCloudMood) 1 else 0) + if (s.coachCloudCycle && d.cycle != null) 1 else 0
        Kachel(c, ic, k.label, if (net == 0) "nur hier" else "geteilt", if (net == 0) "auf dem Handy" else "mit dem Coach", big = 27, onClick = { acts.open("mindata") }) { if (tall) { Box(Modifier.weight(1f)); T("Hier stellst du ein, wer was sehen darf.", 14.5, weight = FontWeight.Medium, lines = 3) } }
        return
    }
    val r = d.cycle ?: return
    // Breit steht die Erklärung rechts, hoch und groß darunter
    fun more(text: String): (@Composable ColumnScope.() -> Unit)? = if (wide && !tall && text.isNotEmpty()) { { T(text, 14.5, weight = FontWeight.Medium, lines = 4, line = 18) } } else null
    val foot: @Composable ColumnScope.(String) -> Unit = { x -> Box(Modifier.weight(1f)); T(x, if (wide) 16 else 14.5, weight = FontWeight.Medium, lines = 4) }
    when (k) {
        Brick.CYCLE -> when {
            tall && wide -> Box(Modifier.fillMaxSize().tile(c, LocalRad.current.radius, k.label) { if (r.day == null || r.bleeding) acts.open("cycleadd") else if (r.lateDays > 0) explainLate(acts) else acts.open("cyclecal") }) {
                Row(Modifier.fillMaxSize().padding(start = 14.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ring(r, 172)
                    Column(Modifier.weight(1f).padding(start = 16.dp)) {
                        T(if (r.day == null) "Dein Zyklus" else "Nächste Periode", 15, lines = 1)
                        T(when { r.pause != null -> "Pause"; r.day == null -> "Trag den ersten Tag deiner Periode ein"; r.lateDays > 0 -> later(r.lateDays); else -> r.next?.let(::span) ?: "" }, if (r.day == null && r.pause == null) 21 else 25, weight = FontWeight.Bold, line = if (r.day == null && r.pause == null) 25 else 29, modifier = Modifier.padding(top = 3.dp))
                        T(when { r.pause != null -> r.pause.label; r.day == null -> "Danach schätze ich die nächste."; r.lateDays > 0 -> "als geschätzt. Tippe für mehr."; else -> r.basis }, 14.5, weight = FontWeight.Medium, modifier = Modifier.padding(top = 5.dp))
                    }
                }
            }
            tall -> Box(Modifier.fillMaxSize().tile(c, LocalRad.current.radius, k.label) { acts.open("cycleadd") }, contentAlignment = Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Ring(r, 138); T(r.nextText, 15, lines = 1, modifier = Modifier.padding(top = 6.dp)) } }
            else -> Kachel(c, ic, k.label, r.dayText, if (wide && r.next != null && !r.bleeding && r.lateDays == 0) "nächste Periode ${span(r.next)}" else r.nextText, onClick = { acts.open("cycleadd") })
        }
        Brick.CYCWEIGHT -> Kachel(c, ic, k.label, if (r.waterDays) "+ 0,5 kg" else "wie sonst", if (r.waterDays) "oft nur Wasser" else "mehr in der Periode", big = if (r.waterDays) 31 else 24, onClick = { explainWeight(acts) }, side = more("Vergleiche mit demselben Zyklustag im Monat davor.")) { if (tall) foot(if (wide) "In der Periode hält der Körper oft Wasser. Vergleiche dein Gewicht mit demselben Zyklustag im Monat davor." else "Vergleiche dein Gewicht mit demselben Zyklustag im Monat davor.") }
        Brick.APPETITE -> Kachel(c, ic, k.label, onClick = { explainHunger(acts) }) {
            T(if (r.secondHalf) "Mehr Hunger ist jetzt normal" else "Mehr Hunger erst vor der Periode", if (wide) 22 else 18.5, weight = FontWeight.Bold, line = if (wide) 26 else 22, lines = 2, modifier = Modifier.padding(top = 3.dp))
            if (wide && !tall) T("Eiweiß und Ballaststoffe halten länger satt.", 14.5, weight = FontWeight.Medium, lines = 1)
            if (tall) foot(if (wide) "In den zwei Wochen vor der Periode sind es im Schnitt rund 170 kcal mehr am Tag. Eiweiß und Ballaststoffe halten länger satt." else "Eiweiß und Ballaststoffe halten länger satt.")
        }
        Brick.CYCLEN -> { val l = r.lengths
            Kachel(c, ic, k.label, if (l.isEmpty()) "–" else days(r.length), if (l.isEmpty()) "ab der 2. Periode" else if (l.min() == l.max()) "bisher immer" else "${l.min()} bis ${l.max()}", onClick = { acts.open("cyclecal") }, side = more(if (l.size > 1) "Zuletzt ${l.takeLast(4).joinToString(", ")} Tage" else "Mit jedem Zyklus genauer")) { if (tall) foot(if (l.size > 1) "Zuletzt ${l.takeLast(4).joinToString(", ")} Tage" else "Mit jedem Zyklus genauer") }
        }
        Brick.PERIOD -> { val last = r.periods.lastOrNull()?.let { "Zuletzt ab ${dayMonth(it.start)}" } ?: ""
            Kachel(c, ic, k.label, r.periodLength?.let(::days) ?: "–", if (r.periodLength == null) "noch kein Wert" else "im Schnitt", onClick = { acts.open("cyclecal") }, side = more(last)) { if (tall) foot(last) } }
        Brick.BEFORE -> { val b = r.before
            Kachel(c, ic, k.label, onClick = { acts.open("cycleadd") }) {
                T(b?.what?.joinToString(" und ") ?: "Noch kein Muster", if (wide) 21 else 18, weight = FontWeight.Bold, line = if (wide) 25 else 21, lines = if (wide && !tall) 1 else 2, modifier = Modifier.padding(top = 3.dp))
                if (wide || tall) T(b?.let { "vor ${it.times} von ${it.of} Perioden" } ?: if (wide) "Trag Beschwerden ein, dann siehst du es hier." else "", 14.5, weight = FontWeight.Medium, lines = if (tall) 3 else 1)
            }
        }
        Brick.CYCCAL -> Kachel(c, ic, k.label, if (r.periods.isEmpty()) "leer" else "${r.periods.size}", if (r.periods.size == 1) "Periode" else if (r.periods.isEmpty()) "noch nichts da" else "Perioden", onClick = { acts.open("cyclecal") }, side = more("Alle Tage im Überblick")) { if (tall) { Box(Modifier.weight(1f)); T("Alle Tage im Überblick", 14.5, weight = FontWeight.Medium, lines = 2) } }
        else -> Unit
    }
}

/** Der Zyklus als Ring: Periode rot, heute dunkel, der Rest bis zur geschätzten nächsten Periode. */
@Composable
private fun Ring(r: CycleReport, size: Int) {
    val s = LocalMind.current.s; val blood = Blood; val n = maxOf(r.length, r.day ?: 0)
    val now = if (s.dark) Color.White else s.ink; val rest = if (s.dark) Color.White.copy(alpha = .22f) else Color.White.copy(alpha = .55f); val past = if (s.dark) Color.White.copy(alpha = .55f) else Color.White
    val start = r.periods.lastOrNull()?.start
    Box(Modifier.size(size.dp).semantics { contentDescription = r.dayText }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 14.dp.toPx(); val step = 360f / n; val gap = minOf(2.6f, step * .25f)
            for (i in 1..n) {
                val date = start?.plusDays(i - 1L)
                val c = when { r.day == null -> rest; i == r.day -> now; date != null && r.periodOn(date) -> blood; i < r.day -> past; else -> rest }
                val b = if (i == r.day) w + 5.dp.toPx() else w
                drawArc(c, -90 + (i - 1) * step + gap / 2, step - gap, false, Offset(w / 2 + 3.dp.toPx(), w / 2 + 3.dp.toPx()), Size(this.size.width - w - 6.dp.toPx(), this.size.height - w - 6.dp.toPx()), style = Stroke(b))
            }
        }
        if (r.pause == null && r.day != null) Column(horizontalAlignment = Alignment.CenterHorizontally) { T("Tag", 15, line = 17); Big("${r.day}", size * 50 / 172, weight = FontWeight.Bold) } else Ic(Icons.Rounded.WaterDrop, size * .28f)
    }
}

// ---------- Eintragen ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CycleEntry(d: Dash, acts: Acts, first: LocalDate) = DraftPage(d, acts, first) { day, n, change, save, close, strip, onDay ->
    val look = LocalMind.current; val turn = look.wheel; val blood = Blood; val onBlood = if (look.s.dark) look.s.bg else Color.White
    // Mitten in der Periode steht das Rad auf der Stärke vom Tag davor, sonst auf „keine“
    val flow = n.flow ?: d.cycle?.flow?.get(day) ?: d.cycle?.flow?.get(day.minusDays(1))?.takeIf { it.period } ?: Flow.NONE
    MindFrame("Zyklus", CoralTint, close, place = day, wheel = if (turn == null) null else { bg ->
        Wheel(Flow.entries.map { Spoke(it.short, FLOW_ICONS[it.ordinal], FLOW_COLORS[it.ordinal]) }, flow.ordinal, { change(n.copy(flow = Flow.entries[it])) }, Icons.Rounded.Check, "Speichern", { save(n.copy(flow = flow)) }, loop = false, look = turn, ground = bg)
    }, bottom = { MainButton("Speichern") { save(n) } }) {
        strip(); DayPick(day, d.today, onDay)
        if (turn == null) MindCard(Icons.Rounded.WaterDrop, "Blutung") { Chips(Flow.entries, setOfNotNull(n.flow ?: d.cycle?.flow?.get(day)), { it.short }, blood, onBlood) { change(n.copy(flow = if (n.flow == it) null else it)) } }
        MindCard(Icons.Rounded.Healing, "Beschwerden") { Chips(Symptom.entries, n.symptoms, { it.label }, blood, onBlood) { s -> change(n.copy(symptoms = if (s in n.symptoms) n.symptoms - s else n.symptoms + s)) } }
        Row(horizontalArrangement = Arrangement.spacedBy(SPACE.dp)) {
            MindCard(Icons.Rounded.Bolt, "Schmerzen", modifier = Modifier.weight(1f)) { Steps5(n.pain, blood, "Schmerzen") { change(n.copy(pain = it)) } }
            // Ein Tipp schaltet die Stimmung weiter; ausführlich geht es im Bereich Stimmung
            MindCard(Icons.Rounded.Mood, "Stimmung", modifier = Modifier.weight(1f), onClick = { change(n.copy(mood = (n.mood ?: 2) % 5 + 1)) }) {
                Row(Modifier.padding(top = 4.dp).heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) { if (n.mood != null) Face(n.mood, 42) else Box(Modifier.size(42.dp).clip(CircleShape).background(look.soft()), contentAlignment = Alignment.Center) { Ic(Icons.Rounded.Add, 24) }; T(n.mood?.let { MOODS[it - 1] } ?: "antippen", 17, weight = FontWeight.Bold, lines = 1, modifier = Modifier.padding(start = 9.dp)) }
            }
        }
        MindCard(Icons.Rounded.Add, "Mehr") {
            Chips(if (d.teen) listOf("pill") else listOf("pill", "sex"), setOfNotNull("pill".takeIf { n.pill }, "sex".takeIf { n.sex }), { if (it == "pill") "Tablette genommen" else "Sex" }, blood, onBlood) { change(if (it == "pill") n.copy(pill = !n.pill) else n.copy(sex = !n.sex)) }
            Note(n.note, "Notiz", acts, Modifier.padding(top = 9.dp)) { change(n.copy(note = it)) }
        }
        if (turn != null) T("Das Rad stellt die Blutung ein.", 15, align = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
    }
}

// ---------- Kalender ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CycleCalendar(d: Dash, acts: Acts) = MindFrame("Kalender", CoralTint, acts.back, bottom = { MainButton("Heute eintragen", Icons.Rounded.Add) { acts.open("cycleadd") } }) {
    val r = d.cycle; val look = LocalMind.current; val blood = Blood
    val now = YearMonth.from(d.today); val last = r?.next?.let { YearMonth.from(it.endInclusive) }?.takeIf { it > now } ?: now
    // Das Neueste zuerst: der nächste Monat und dieser oben, ältere darunter
    val first = r?.periods?.firstOrNull()?.let { YearMonth.from(it.start) }?.coerceAtLeast(now.minusMonths(11)) ?: now
    MindCard(null, "") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            Key("Periode") { Box(Modifier.size(15.dp).clip(CircleShape).background(blood)) }; Key("Beginn geschätzt") { Box(Modifier.size(15.dp).dashed(blood)) }; Key("Beschwerden") { Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFE8A000))) }
            if (r?.fertile != null) Key("fruchtbar, geschätzt") { Box(Modifier.size(15.dp).clip(CircleShape).background(Teal.copy(alpha = .55f))) }
        }
        if (r != null && r.lengths.isNotEmpty()) T(if (r.lengths.size == 1) "Letzter Zyklus: ${r.lengths[0]} Tage" else "Letzte Zyklen: ${r.lengths.dropLast(1).joinToString(", ")} und ${r.lengths.last()} Tage", 15.5, modifier = Modifier.padding(top = 9.dp).fillMaxWidth().tile(look.soft(), 14).padding(horizontal = 12.dp, vertical = 9.dp))
        if (r?.fertile != null) T("Die fruchtbaren Tage sind grob geschätzt und taugen nicht zur Verhütung.", 14.5, weight = FontWeight.Medium, modifier = Modifier.padding(top = 7.dp))
    }
    generateSequence(last) { it.minusMonths(1) }.takeWhile { it >= minOf(first, now) }.forEach { Month(it, d, r, acts, blood) }
}

@Composable
private fun Key(text: String, sign: @Composable () -> Unit) = Row(Modifier.heightIn(min = 24.dp), verticalAlignment = Alignment.CenterVertically) { sign(); T(text, 14.5, lines = 1, modifier = Modifier.padding(start = 6.dp)) }

private fun Modifier.dashed(c: Color) = drawBehind { drawCircle(c, size.minDimension / 2 - 1.dp.toPx(), style = Stroke(1.8.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))) }

@Composable
private fun Month(m: YearMonth, d: Dash, r: CycleReport?, acts: Acts, blood: Color) {
    val look = LocalMind.current
    MindCard(null, "") {
        T(m.month.getDisplayName(TextStyle.FULL, Locale.GERMAN) + if (m.year != d.today.year) " ${m.year}" else "", 18, weight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) { listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So").forEach { T(it, 13, look.s.mute, align = TextAlign.Center, lines = 1, modifier = Modifier.weight(1f)) } }
        val lead = m.atDay(1).dayOfWeek.value - 1
        (List<LocalDate?>(lead) { null } + (1..m.lengthOfMonth()).map { m.atDay(it) }).chunked(7).forEach { week -> Row(Modifier.fillMaxWidth()) {
            (0..6).forEach { i -> val x = week.getOrNull(i)
                if (x == null) Box(Modifier.weight(1f).height(43.dp)) else {
                    val period = r?.periodOn(x) == true; val today = x == d.today; val guess = !x.isBefore(d.today) && r?.next?.let { x in it } == true; val fertile = r?.fertile?.let { x in it } == true; val some = d.mind.on(x).let { it.symptoms.isNotEmpty() || it.pain != null }
                    Box(Modifier.weight(1f).height(43.dp).then(if (x.isAfter(d.today)) Modifier else Modifier.tile(Color.Transparent, 20, "${longDay(x)} eintragen") { acts.open("cycleadd:$x") }), contentAlignment = Alignment.Center) {
                        val bg = when { period -> blood; today -> look.s.ink; fertile -> Teal.copy(alpha = .55f); else -> Color.Transparent }
                        Box(Modifier.size(36.dp).then(if (guess && !period) Modifier.dashed(blood) else Modifier).clip(CircleShape).background(bg).then(if (today && period) Modifier.drawBehind { drawCircle(look.s.ink, size.minDimension / 2 - 1.5.dp.toPx(), style = Stroke(3.dp.toPx())) } else Modifier), contentAlignment = Alignment.Center) {
                            T("${x.dayOfMonth}", 16, if (period || today) (if (look.s.dark) look.s.bg else Color.White) else look.s.ink, lines = 1)
                        }
                        if (some) Box(Modifier.align(Alignment.BottomCenter).offset(y = (-2).dp).size(5.dp).clip(CircleShape).background(Color(0xFFE8A000)))
                    }
                }
            }
        } }
    }
}

// ---------- Deine Daten ----------

@Composable
private fun Switch(title: String, sub: String, on: Boolean, onSet: (Boolean) -> Unit) {
    val look = LocalMind.current
    Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).tile(Color.Transparent, 12, title) { onSet(!on) }.semantics { role = Role.Switch; stateDescription = if (on) "an" else "aus" }.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) { T(title, 16.5, weight = FontWeight.Bold, line = 20); T(sub, 14.5, weight = FontWeight.Medium, line = 18.5) }
        Box(Modifier.size(52.dp, 31.dp).clip(CircleShape).background(if (on) look.s.accent else look.s.ink.copy(alpha = .2f)), contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart) { Box(Modifier.padding(4.dp).size(23.dp).clip(CircleShape).background(if (on) look.s.onAccent else Color.White)) }
    }
}

@Composable
internal fun DataPage(d: Dash, acts: Acts) = MindFrame("Deine Daten", if (d.cycle != null) CoralTint else TealTint, acts.back) {
    val look = LocalMind.current; val s = d.mindSet; val set = acts.mind.settings; val area = s.showsCycle(d.sex == Sex.FEMALE); val share = s.coachCloudMood || (s.coachCloudCycle && area)
    Row(Modifier.fillMaxWidth().tile(if (look.s.dark) look.s.soft else look.s.ink, 26).padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Ic(Icons.Rounded.Lock, 32, Color.White); T(if (share) "Was unten an ist, geht mit deiner Frage an den Coach im Internet. Alles andere bleibt auf diesem Handy." else "Stimmung und Zyklus bleiben auf diesem Handy, solange du hier nichts erlaubst.", 16, Color.White, modifier = Modifier.padding(start = 14.dp))
    }
    MindCard(Icons.AutoMirrored.Rounded.Chat, "Coach") {
        Switch("Coach auf dem Handy", "Darf beides nutzen, nichts verlässt das Gerät", s.coachLocal) { set(s.copy(coachLocal = it)) }
        Switch("Stimmung an Coach im Internet", "Nur Werte, nie deine Notizen", s.coachCloudMood) { set(s.copy(coachCloudMood = it)) }
        if (area) Switch("Zyklus an Coach im Internet", "Nur der Zyklustag, keine Beschwerden", s.coachCloudCycle) { set(s.copy(coachCloudCycle = it)) }
    }
    MindCard(Icons.Rounded.WaterDrop, "Zyklus") {
        Switch("Bereich Zyklus zeigen", "An bei „weiblich“, sonst aus", area) { set(s.copy(cycleArea = it)) }
        if (area) {
            Switch("Aus Health Connect lesen", "Zum Beispiel aus einer anderen Zyklus-App", s.healthConnect) { set(s.copy(healthConnect = it)) }
            if (!d.teen) Switch("Fruchtbare Tage schätzen", "Taugt nicht zur Verhütung", s.fertile) { set(s.copy(fertile = it)) }
            Switch("Pause", s.pause?.label?.let { "Grund: $it" } ?: "Schwanger, stillend oder keine Periode", s.pause != null) { set(s.copy(pause = if (it) CyclePause.NO_PERIOD else null)) }
            if (s.pause != null) Chips(CyclePause.entries, setOf(s.pause), { it.label }) { set(s.copy(pause = it)) }
        }
    }
    MindCard(Icons.Rounded.Edit, "Sicherung") { T("Erstellst du in den Einstellungen eine Sicherung, sind Stimmung, Zyklus und Notizen dabei. Gib die Datei also nur dir selbst.", 15.5, weight = FontWeight.Medium, modifier = Modifier.padding(top = 5.dp)) }
}

// ---------- Ein Tag ----------

/** Zyklustag an einem Datum; ohne Periode davor null. */
internal fun CycleReport.dayOn(x: LocalDate): Int? = if (pause != null) null else periods.lastOrNull { it.start <= x }?.let { ChronoUnit.DAYS.between(it.start, x).toInt() + 1 }

@Composable
internal fun CycleDay(d: Dash, acts: Acts, day: LocalDate) {
    val r = d.cycle ?: return; val n = d.mind.on(day); val flow = r.flow[day]; val open = { acts.open("cycleadd:$day") }
    Pair2 {
        Box(Modifier.weight(1f)) { Kachel(LocalRad.current.paint(Area.CYCLE), Icons.Rounded.WaterDrop, "Zyklus", r.dayOn(day)?.let { "Tag $it" } ?: "–", if (r.pause != null) r.pause.label else if (r.periodOn(day)) "Periode" else "", onClick = open) }
        Box(Modifier.weight(1f)) { Kachel(Color.White, Icons.Rounded.WaterDrop, "Blutung", flow?.short ?: "–", if (flow == null) "nichts eingetragen" else "", big = 27, onClick = open) }
    }
    Pair2 { Kachel(Color.White, Icons.Rounded.Healing, "Beschwerden", if (n.symptoms.isEmpty()) "–" else n.symptoms.joinToString(", ") { it.label }, n.pain?.let { "Schmerzen $it von 5" } ?: if (n.symptoms.isEmpty()) "nichts eingetragen" else "", big = 21, onClick = open) }
}
