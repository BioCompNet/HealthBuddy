package de.healthbuddy.app.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.gym.EgymScan
import de.healthbuddy.app.gym.GymPlan
import de.healthbuddy.app.gym.GymState
import de.healthbuddy.app.gym.Lift
import de.healthbuddy.app.gym.ScanRow
import de.healthbuddy.app.gym.Strength
import de.healthbuddy.app.gym.StrengthTest
import de.healthbuddy.app.gym.filled
import de.healthbuddy.app.gym.tested
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** EGYM: Bildschirmfoto der EGYM-App einlesen und prüfen, Maximalkraft aus den Krafttests über die Monate. */

/** Gelesenes Bildschirmfoto, bevor es jemand bestätigt hat. */
data class EgymInput(val scan: EgymScan? = null, val busy: Boolean = false, val error: String? = null)

private fun rounds(n: Int) = if (n == 1) "1 Runde" else "$n Runden"
private fun devices(n: Int) = if (n == 1) "1 Gerät" else "$n Geräte"
private fun LocalDate.dm() = "$dayOfMonth.$monthValue."

// ---------- Einlesen ----------

/** Inhalt am Rad unter „Foto“. */
@Composable
internal fun ColumnScope.PhotoSpot(d: Dash, acts: Acts) {
    val look = LocalMind.current; val e = d.egym; val s = e.scan
    if (e.busy) MindCard(Icons.Rounded.AddPhotoAlternate, "Einen Moment", look.card(Rose)) { T("Ich lese dein Bild", 26, weight = FontWeight.Bold) }
    e.error?.let { MindCard(Icons.Rounded.Info, "Das hat nicht geklappt", look.card(Sun)) { T(it, 17, weight = FontWeight.Medium) } }
    if (s == null) {
        if (!e.busy) Start("Bild auswählen", "Bildschirmfoto aus der EGYM-App", "Bild auswählen", Icons.Rounded.AddPhotoAlternate, acts.gym.pick)
        MindCard(Icons.Rounded.Checklist, "So geht es") {
            listOf("Öffne in der EGYM-App dein Training oder deinen Krafttest.", "Mach ein Bildschirmfoto von der Liste mit den Geräten.", "Wähl es hier aus oder teile es mit HealthBuddy.").forEachIndexed { i, t ->
                Row(Modifier.fillMaxWidth().padding(top = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(look.card(Rose)), contentAlignment = Alignment.Center) { T("${i + 1}", 16, weight = FontWeight.Bold) }
                    T(t, 16.5, weight = FontWeight.Medium, modifier = Modifier.weight(1f).padding(start = 11.dp))
                }
            }
        }
        T("Dein Handy liest das Bild selbst, es verlässt das Gerät nicht. Du prüfst alles, bevor es zählt.", 15.5, weight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 6.dp))
        return
    }
    var adding by rememberSaveable { mutableStateOf(false) }
    Start("${devices(s.rows.size)} erkannt", "${if (s.test) "Krafttest" else "Training"} vom ${s.date.dm()}, Bild dazunehmen", "Noch ein Bild", Icons.Rounded.AddPhotoAlternate, acts.gym.pick)
    MindCard(Icons.Rounded.Checklist, "Stimmt das so? Antippen zum Ändern") {
        s.rows.forEachIndexed { i, r -> if (i > 0) Line1(); ReadRow(r, s, d, acts) }
        val missing = s.rows.size - s.ready
        if (missing > 0) T("Ohne Gewicht zählt ein Gerät nicht mit.", 14.5, weight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp))
        if (adding) Chips(GymPlan.EGYM.choice.filter { l -> s.rows.none { it.lift == l } }, emptySet(), { "${it.egym} ${it.title}" }) { adding = false; acts.gym.scan(s.with(ScanRow(it, sure = false))); acts.open("gymscan:${it.name}") }
        else TileButton("Gerät ergänzen", Icons.Rounded.Add, look.soft(), look.s.ink, Modifier.fillMaxWidth().padding(top = 8.dp)) { adding = true }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(false to "Training", true to "Krafttest").forEach { (t, name) -> val on = s.test == t; TileButton(name, if (on) Icons.Rounded.Check else null, if (on) look.s.accent else look.plain(), if (on) look.s.onAccent else look.s.ink, Modifier.weight(1f)) { acts.gym.scan(s.copy(test = t)) } }
    }
    DayCard(if (s.dated) "Datum aus dem Bild" else "Wann war das?", s.date, d.today) { acts.gym.scan(s.copy(date = it, dated = true)) }
    if (!s.test) d.sportOn(s.date).firstOrNull { it.strength && it.entry?.ownEntry == false }?.let { w ->
        MindCard(Icons.Rounded.Watch, "Deine Uhr hat es auch") { T(listOfNotNull("${w.minutes} min", w.avgHr?.let { "Puls $it" }, w.kcal?.let { "$it kcal" }).joinToString(), 23, weight = FontWeight.Bold, lines = 1); T("Zusammengelegt, zählt nur einmal", 15.5, weight = FontWeight.Medium, lines = 1) }
    }
}

@Composable
private fun ReadRow(r: ScanRow, s: EgymScan, d: Dash, acts: Acts) {
    val look = LocalMind.current; val (sets, n) = d.gym.filled(r); val good = r.sure && r.kg != null
    val was = if (s.test) d.gym.tests.lastOrNull { it.lift == r.lift && it.day < s.date }?.kg else d.gym.copy(sessions = d.gym.sessions.filter { it.date < s.date }).before(r.lift, true).maxOfOrNull { it.kg }
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).tile(Color.Transparent, 0, "${r.lift.title} ändern") { acts.open("gymscan:${r.lift.name}") }, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(if (good) Mint else Sun), contentAlignment = Alignment.Center) { Ic(if (good) Icons.Rounded.Check else Icons.Rounded.PriorityHigh, 22, Color(0xFF1A1530), label = if (good) "gelesen" else "bitte prüfen") }
        Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
            T(r.lift.title, 17, weight = FontWeight.Bold, lines = 1)
            T(when { r.kg == null -> "Gewicht fehlt, antippen"; !r.sure -> "schlecht lesbar, antippen"; s.test -> "Maximalkraft"; else -> "${rounds(sets)}, $n Mal" + if (r.n == null || r.sets == null) " angenommen" else "" }, 14.5, weight = FontWeight.Medium, lines = 1)
        }
        Column(horizontalAlignment = Alignment.End) {
            T(r.kg?.let { "${kgText(it)} kg" + if (r.sure) "" else "?" } ?: "–", 19, weight = FontWeight.Bold, lines = 1)
            val diff = if (r.kg != null && was != null) r.kg - was else 0.0
            if (diff > 0) T("+${kgText(diff)}", 14.5, weight = FontWeight.Bold, lines = 1)
        }
    }
}

/** Tag mit Weniger und Mehr, nie in der Zukunft. */
@Composable
private fun DayCard(label: String, day: LocalDate, today: LocalDate, set: (LocalDate) -> Unit) {
    val look = LocalMind.current
    Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).tile(look.plain(), 26).padding(start = 15.dp, end = 10.dp, top = 9.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Row(verticalAlignment = Alignment.CenterVertically) { Ic(Icons.Rounded.CalendarMonth, 19, modifier = Modifier.padding(end = 6.dp)); T(label, 15, lines = 1) }; T(dayShort(day, today), 24, weight = FontWeight.Bold, lines = 1) }
        IconBox(Icons.Rounded.Remove, "Ein Tag früher", 46, 23, look.soft(), look.s.ink) { set(day.minusDays(1)) }
        Box(Modifier.size(8.dp)); IconBox(Icons.Rounded.Add, "Ein Tag später", 46, 23, look.soft(), if (day < today) look.s.ink else look.s.ink.copy(alpha = .3f)) { if (day < today) set(day.plusDays(1)) }
    }
}

/** Ein gelesenes Gerät am Rad berichtigen. */
@Composable
internal fun ScanLiftPage(l: Lift, d: Dash, acts: Acts) {
    val s = d.egym.scan ?: return Gone(l, acts)
    val r = s.rows.firstOrNull { it.lift == l } ?: return Gone(l, acts); val (sets0, n0) = d.gym.filled(r)
    var sets by rememberSaveable(l) { mutableIntStateOf(sets0) }; var n by rememberSaveable(l) { mutableIntStateOf(n0) }
    val before = if (s.test) d.gym.tests.lastOrNull { it.lift == l }?.kg else d.gym.before(l, true).maxOfOrNull { it.kg }
    WeightPage(l, r.kg ?: before ?: l.first, Rose, Area.BODY.tint, acts.back, buttons = { MindButton(Icons.Rounded.Delete, "${l.title} entfernen") { acts.gym.scan(s.without(l)); acts.back() } },
        ok = { acts.gym.scan(s.with(ScanRow(l, it, n, sets, true))); acts.back() }) { kg ->
        if (s.test) { Weight("Maximalkraft", kg); return@WeightPage }
        Weight("Gewicht", kg)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) { Less("Runden", sets) { sets = it.coerceIn(1, 10) }; Less("Wiederholungen", n) { n = it.coerceIn(1, 100) } }
    }
}

/** Nach einem Neustart kann das gelesene Bild weg sein. */
@Composable
private fun Gone(l: Lift, acts: Acts) = MindFrame(l.title, Area.BODY.tint, acts.back, bottom = { MainButton("Zurück", null) { acts.back() } }) { MindCard(Icons.Rounded.Info, "Nicht mehr da") { T("Wähl das Bild bitte noch einmal aus.", 18, weight = FontWeight.Medium) } }

@Composable
private fun RowScope.Less(label: String, v: Int, set: (Int) -> Unit) {
    val look = LocalMind.current
    Column(Modifier.weight(1f).tile(look.plain(), 22).padding(horizontal = 9.dp, vertical = 8.dp)) {
        T(label, 15, weight = FontWeight.Bold, lines = 1, modifier = Modifier.padding(start = 4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBox(Icons.Rounded.Remove, "$label weniger", 44, 22, look.soft(), look.s.ink) { set(v - 1) }
            Big("$v", 30, weight = FontWeight.Bold, align = TextAlign.Center, modifier = Modifier.weight(1f)); IconBox(Icons.Rounded.Add, "$label mehr", 44, 22, look.soft(), look.s.ink) { set(v + 1) }
        }
    }
}

@Composable
private fun Weight(label: String, kg: Double) = Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.Bottom) {
    T(label, 18, weight = FontWeight.Bold, lines = 1, modifier = Modifier.weight(1f).padding(bottom = 10.dp))
    Big(kgText(kg), 58, weight = FontWeight.Bold); T("kg", 22, weight = FontWeight.Bold, lines = 1, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
}

/** Figur groß, Gewicht am Rad, Mitte antippen. */
@Composable
private fun WeightPage(l: Lift, start: Double, color: Color, tint: Color, back: () -> Unit, buttons: @Composable RowScope.() -> Unit = {}, ok: (Double) -> Unit, top: @Composable ColumnScope.() -> Unit = {}, under: @Composable ColumnScope.(Double) -> Unit) {
    val look = LocalMind.current; var kg by rememberSaveable(l) { mutableDoubleStateOf(start) }
    val step = remember(l) { if (start % 1.0 == 0.0) 1.0 else .5 }
    val dial = DialLook(if (look.s.dark) look.s.card else color, look.s.ink, if (look.s.dark) look.s.accent else look.s.ink, 296, 282, 256, 72, 186, 3.4f, 5, 36, 3f, if (look.s.dark) look.s.onAccent else Color.White)
    MindFrame(l.title, tint, back, place = l, buttons = { Badge(l); buttons() }, fill = true, below = dial.height, wheel = { bg -> Box(Modifier.background(bg)) { Dial(kg, step, l, { kg = it }, { ok(kg) }, dial, "${l.title} übernehmen", 1..(400 / step).toInt()) } }) {
        Stage(170.dp, top = top, middle = { Moving(l, Modifier.wide()) }) { under(kg) }
    }
}

// ---------- Maximalkraft ----------

/** Inhalt am Rad unter „Kraft“. */
@Composable
internal fun ColumnScope.MaxSpot(d: Dash, acts: Acts) {
    val look = LocalMind.current; val s = remember(d.gym.tests) { Strength(d.gym.tests) }; val last = s.last
    if (last == null) {
        Start("Krafttest eintragen", "Gerät für Gerät am Rad", "Krafttest eintragen", Icons.Rounded.Add) { acts.open("gymmax") }
        MindCard(Icons.Rounded.EmojiEvents, "Wofür das gut ist") { T("EGYM misst beim Krafttest, wie viel du höchstens bewegen kannst. Hier siehst du, wie das über die Monate steigt.", 17, weight = FontWeight.Medium) }
        T("Du hast ein Bildschirmfoto vom Krafttest? Dann ${if (look.wheel == null) "geh auf „Einlesen“" else "dreh das Rad auf „Foto“"}.", 15.5, weight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 6.dp))
        return
    }
    val p = s.percent?.roundToInt(); val top = s.lifts.maxByOrNull { (_, t) -> Strength.change(t) ?: -1e9 }!!.first
    Box(Modifier.fillMaxWidth().tile(look.card(Mint), 26)) {
        FigureStill("kraft/${top.name.lowercase()}", Modifier.align(Alignment.CenterEnd).padding(end = 6.dp, top = 6.dp).size(150.dp))
        Column(Modifier.fillMaxWidth().padding(start = 15.dp, end = 160.dp, top = 11.dp, bottom = 13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Ic(Icons.Rounded.EmojiEvents, 19, modifier = Modifier.padding(end = 6.dp)); T("Maximalkraft", 15, lines = 1) }
            Big(if (p == null) devices(s.lifts.size) else signed(p), 44, weight = FontWeight.Bold)
            T(when { p == null -> "getestet. Ab dem nächsten Test siehst du, was sich tut."; p < 0 -> "im Schnitt seit dem ersten Test. Ein Test schwankt mit der Tagesform."; else -> "im Schnitt seit dem ersten Test" }, 15.5, weight = FontWeight.Medium)
            T("Letzter Test ${last.dm()}", 15.5, weight = FontWeight.Bold, lines = 1, modifier = Modifier.padding(top = 10.dp))
        }
    }
    s.lifts.forEachIndexed { i, (l, t) ->
        Box(Modifier.fillMaxWidth().height(cell().dp)) { Kachel(if (i % 3 == 1) look.card(Sun) else look.plain(), Icons.AutoMirrored.Rounded.TrendingUp, l.title, "${kgText(t.last().kg)} kg", Strength.change(t)?.let { "${signed(it.roundToInt())} seit ${since(t.first().day, d.today)}" } ?: "gemessen am ${t.last().day.dm()}", bars = t.map { it.kg }, zoom = true, onClick = { acts.open("gymmax:${l.name}") }) }
    }
}

private fun signed(p: Int) = if (p > 0) "+$p %" else if (p < 0) "−${abs(p)} %" else "±0 %"
private fun since(a: LocalDate, today: LocalDate) = if (a > today.minusDays(45)) a.dm() else a.month.getDisplayName(TextStyle.FULL, Locale.GERMAN) + if (a.year != today.year && a < today.minusMonths(10)) " ${a.year}" else ""

/** Werte vom Krafttest eintragen: ein Gerät oder alle nacheinander. */
@Composable
internal fun MaxPage(only: Lift?, d: Dash, acts: Acts) {
    val look = LocalMind.current; val g = d.gym
    val all = remember { only?.let { listOf(it) } ?: (g.lifts(GymPlan.EGYM) + g.tests.map { it.lift }).distinct().ifEmpty { GymPlan.EGYM.lifts } }
    var at by rememberSaveable { mutableIntStateOf(0) }; var day by rememberSaveable { mutableLongStateOf(d.today.toEpochDay()) }
    val l = all[at.coerceAtMost(all.lastIndex)]; val date = LocalDate.ofEpochDay(day); val mine = g.tests.filter { it.lift == l }; val last = mine.lastOrNull()
    val next = { if (at >= all.lastIndex) acts.back() else at++ }
    WeightPage(l, last?.kg ?: g.before(l, true).maxOfOrNull { it.kg } ?: l.first, Apricot, Area.FOOD.tint, acts.back, buttons = {
        if (all.size > 1) MindButton(Icons.Rounded.SkipNext, "Überspringen") { next() }
        else if (last != null) MindButton(Icons.Rounded.Delete, "Letzten Test löschen") { acts.gym.change(g.copy(tests = g.tests - last)); acts.back() }
    }, ok = { acts.gym.change(g.tested(listOf(StrengthTest(date, l, it)))); next() }, top = {
        if (all.size > 1) Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) { all.indices.forEach { i -> Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(look.s.ink.copy(alpha = if (i <= at) 1f else .15f))) } }
        DayCard("Krafttest vom", date, d.today) { day = it.toEpochDay() }
    }) { kg ->
        Weight("Maximalkraft", kg)
        T(last?.let { "zuletzt ${kgText(it.kg)} kg am ${it.day.dm()}" } ?: "Den Wert zeigt dir das Gerät nach dem Krafttest", 15.5, weight = FontWeight.Medium, lines = 1, modifier = Modifier.padding(horizontal = 6.dp))
    }
}
