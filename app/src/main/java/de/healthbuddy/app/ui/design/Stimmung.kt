package de.healthbuddy.app.ui.design

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.mind.DayNote
import de.healthbuddy.app.mind.EffectKind
import de.healthbuddy.app.mind.Feeling
import de.healthbuddy.app.mind.MOODS
import de.healthbuddy.app.mind.MindLog
import de.healthbuddy.app.mind.MoodAnalysis
import de.healthbuddy.app.mind.WellCheck
import de.healthbuddy.app.mind.moodWord
import de.healthbuddy.app.mind.stressWord
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.PI
import kotlin.math.cos

private val Gold = Color(0xFFE8A800)
private val Purple = Color(0xFF7A5BE0)

/** „gut“ für heute, sonst leer; steht auf dem Rad und in den Übersichten. */
internal val Dash.moodToday: String get() = moodWord(mind.on(today).mood) ?: ""
internal val Dash.moodSub: String get() = mind.on(today).let { n -> n.energy?.let { "Energie $it von 5" } ?: if (n.mood == null) "wie geht’s dir?" else "heute" }
internal val Dash.lowMood: Boolean get() = MoodAnalysis.lowForLong(mind.days.values, today)
private fun Dash.moodReport() = MoodAnalysis.report(mind.days.values, mindData)
private fun trendWord(now: Int?, before: Int?) = when { now == null -> "heute offen"; before == null -> "heute"; now == before -> "wie gestern"; now > before -> "mehr als gestern"; else -> "weniger als gestern" }

/** Nach zwei schweren Wochen: Übungen und Hilfe anbieten, ohne etwas zu diagnostizieren. */
@Composable
internal fun LowHint(d: Dash, acts: Acts) {
    if (d.lowMood) MindCard(Icons.Rounded.Favorite, "Die letzten zwei Wochen waren oft schwer", LocalMind.current.card(Sun), onClick = { acts.open("good") }) {
        T("Hier ist etwas, das guttun kann. Hält es an, sprich bitte mit jemandem, dem du vertraust, oder in deiner Arztpraxis.", 15.5, weight = FontWeight.Medium, modifier = Modifier.padding(top = 5.dp)); T("Ansehen ›", 16, weight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
    }
}

// ---------- Kacheln ----------

/** Kacheln zu Stimmung und Zyklus in vier Größen: klein nur der Wert, hoch und breit etwas mehr, groß alles. */
@Composable
internal fun MindBrick(t: Tile<Brick>, d: Dash, acts: Acts) {
    val look = LocalMind.current; val k = t.kind; val tall = t.h > 1; val wide = t.w == 2
    val c = if (k.color == Color.White) look.plain() else look.card(k.color); val ic = k.icon
    val n = d.mind.on(d.today); val y = d.mind.on(d.today.minusDays(1))
    when (k) {
        Brick.MOOD -> if (tall && wide) Week(k, c, d, acts, 60) else Kachel(c, ic, k.label, if (wide && n.mood == null) "Wie geht’s dir?" else moodWord(n.mood) ?: "offen", when { n.mood == null -> "tippen und eintragen"; wide -> listOfNotNull(n.energy?.let { "Energie $it" }, n.stress?.let { "Stress $it" }).joinToString(", ").ifEmpty { "heute" }; else -> "heute" }, big = if (tall) 38 else 31, end = {
            if (n.mood != null && (wide || tall)) Face(n.mood, if (tall) 74 else 58, Modifier.align(if (tall) Alignment.BottomCenter else Alignment.CenterEnd).padding(if (tall) 18.dp else 16.dp))
        }, onClick = { acts.open("moodadd") })
        Brick.MOODWEEK -> if (wide) Week(k, c, d, acts, if (tall) 60 else 0) else {
            val m = d.last7.mapNotNull { d.mind.on(it).mood }
            Kachel(c, ic, k.label, if (m.isEmpty()) "offen" else moodWord(Math.round(m.average()).toInt()) ?: "", if (m.isEmpty()) "noch kein Tag" else if (m.size == 1) "1 Tag" else "im Schnitt, ${m.size} Tage", bars = if (tall) emptyList() else m.map { it.toDouble() }, onClick = { acts.open(if (m.isEmpty()) "moodadd" else daysOf(Area.MOOD, d.today)) }) {
                if (tall) Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) { d.last7.takeLast(3).forEach { x -> Column(horizontalAlignment = Alignment.CenterHorizontally) { Dot(d.mind.on(x).mood, 40); T(x.short, 14, lines = 1) } } }
            }
        }
        Brick.ENERGY, Brick.STRESS -> { val e = k == Brick.ENERGY; val v = if (e) n.energy else n.stress; val before = if (e) y.energy else y.stress
            Kachel(c, ic, k.label, if (e) v?.let { "$it von 5" } ?: "–" else stressWord(v) ?: "–", if (e || v == null) trendWord(v, before) else "$v von 5", onClick = { acts.open("moodadd") }, side = if (wide && !tall) { { Level(d.last7.map { x -> d.mind.on(x).let { if (e) it.energy else it.stress } }, d.last7.map { it.short }, if (e) Gold else Purple, Modifier.height(66.dp)) } } else null) {
                if (tall) Level(d.last7.map { x -> d.mind.on(x).let { if (e) it.energy else it.stress } }, d.last7.map { it.short }, if (e) Gold else Purple, Modifier.weight(1f))
            }
        }
        Brick.GOODFOR -> { val r = d.moodReport()
            Kachel(c, ic, k.label, if (wide) "" else if (r.ready) "${r.days} Tage" else "${r.days} von ${MoodAnalysis.MIN_DAYS}", if (wide) "" else if (r.ready) "ausgewertet" else "Tagen", onClick = { acts.open("moodwhy") }, end = { if (wide && !tall) Ic(Icons.Rounded.ChevronRight, 28, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 8.dp)) }) {
                if (wide || tall) T(MoodAnalysis.headline(r), if (wide) 21 else 18, weight = FontWeight.Bold, line = if (wide) 25 else 22, lines = if (tall) 4 else 2, modifier = Modifier.padding(top = 4.dp, end = if (tall) 0.dp else 26.dp))
                if (wide && tall) { Box(Modifier.weight(1f)); T(if (r.ready) "Aus ${r.days} Tagen. Ein Muster, kein Beweis." else "Dann vergleiche ich deine Stimmung mit Schlaf, Sport und Snacks.", 15, weight = FontWeight.Medium) }
            }
        }
        Brick.BREATHE -> Kachel(c, ic, k.label, "3 min", if (tall) "4 Sek. ein, 6 Sek. aus" else "sofort starten", subLines = if (tall) 2 else 1, onClick = { acts.open("breathe") }) { if (tall) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { Bubble(.62f, 84) } }
        Brick.HELP -> Kachel(c, ic, k.label, "Übungen", if (wide) "Durchatmen, Muskeln lösen, Gedanken loswerden" else "kurz und einfach", big = 28, onClick = { acts.open("good") }) { if (tall) { Box(Modifier.weight(1f)); T("Und eine Nummer, wenn du reden willst.", 14.5, weight = FontWeight.Medium, lines = 3) } }
        Brick.CHECK -> { val l = d.mind.lastCheck; val old = l?.let { ChronoUnit.DAYS.between(it.date, d.today) }
            Kachel(c, ic, k.label, if (l == null || old!! >= 28) "5 Fragen" else "${l.score}", if (l == null) "dauert 1 Minute" else if (old!! >= 28) "zuletzt ${l.score} von 100" else "von 100", big = if (l == null || old!! >= 28) 27 else 31, onClick = { acts.open("check") }) { if (tall) { Box(Modifier.weight(1f)); T(if (l == null) "Wie ging es dir in den letzten zwei Wochen?" else "Am ${dayMonth(l.date)}", 14.5, weight = FontWeight.Medium, lines = 3) } }
        }
        else -> CycleBrick(t, c, d, acts)
    }
}

@Composable private fun Dot(mood: Int?, size: Int) = if (mood != null) Face(mood, size) else Box(Modifier.size(size.dp), contentAlignment = Alignment.Center) { Box(Modifier.size((size * .3f).dp).clip(CircleShape).background(LocalMind.current.s.ink.copy(alpha = .22f))) }

/** Sieben Gesichter; mit [rise] stehen gute Tage höher. Ein Tipp öffnet den Tag. */
@Composable
private fun Week(k: Brick, c: Color, d: Dash, acts: Acts, rise: Int) = Kachel(c, k.icon, "Deine Woche") {
    if (rise > 0 && d.last7.all { d.mind.on(it).mood == null }) T("Wie geht’s dir? Tippe auf einen Tag.", 19, weight = FontWeight.Bold, lines = 2, modifier = Modifier.padding(top = 4.dp))
    Row(Modifier.fillMaxSize()) { d.last7.forEach { x -> val m = d.mind.on(x).mood
        Column(Modifier.weight(1f).fillMaxHeight().tile(Color.Transparent, 8, "${longDay(x)} eintragen") { acts.open("moodadd:$x") }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
            Dot(m, if (rise > 0) 40 else 34); if (rise > 0) Box(Modifier.height((((m ?: 3) - 1) * rise / 4 + 8).dp)); T(x.short, 14, lines = 1, line = 18)
        }
    } }
}

/** Sieben Tage als Stufen 1 bis 5. */
@Composable
private fun Level(v: List<Int?>, labels: List<String>, color: Color, modifier: Modifier) = Row(modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    v.forEachIndexed { i, x -> Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) { Box(Modifier.fillMaxWidth().fillMaxHeight(((x ?: 0) / 5f).coerceAtLeast(.05f)).clip(CircleShape).background(if (x == null) LocalMind.current.soft() else color)) }
        T(labels[i].take(1), 12.5, lines = 1, line = 16)
    } }
}

// ---------- Ein Tag ----------

@Composable
internal fun MoodDay(d: Dash, acts: Acts, day: LocalDate) {
    val n = d.mind.on(day); val open = { acts.open("moodadd:$day") }
    Pair2 { Kachel(LocalRad.current.paint(Area.MOOD), Icons.Rounded.Mood, "Stimmung", moodWord(n.mood) ?: "–", if (n.mood == null) "nichts eingetragen" else n.feelings.joinToString(", ") { it.label }.ifEmpty { "ohne Gefühle dazu" }, onClick = open, end = { if (n.mood != null) Face(n.mood, 58, Modifier.align(Alignment.CenterEnd).padding(16.dp)) }) }
    Pair2 {
        Box(Modifier.weight(1f)) { Kachel(Color.White, Icons.Rounded.Bolt, "Energie", n.energy?.let { "$it von 5" } ?: "–", onClick = open) }
        Box(Modifier.weight(1f)) { Kachel(Color.White, Icons.Rounded.Psychology, "Stress", stressWord(n.stress) ?: "–", n.stress?.let { "$it von 5" } ?: "", onClick = open) }
    }
    listOf("Notiz" to n.note, "Gute Dinge" to n.good.filter { it.isNotBlank() }.joinToString(", ")).filter { it.second.isNotBlank() }.forEach { (t, x) ->
        MindCard(null, t, onClick = open) { T(x, 16, weight = FontWeight.Medium, modifier = Modifier.padding(top = 4.dp)) }
    }
}

// ---------- Eintragen ----------

private fun DayNote.text() = MindLog().put(this).toJson()
private fun noteFrom(s: String, day: LocalDate) = MindLog.fromJson(s).on(day)

/** Entwurf eines Tages: bleibt beim Drehen des Handys erhalten und wird erst mit dem Haken gespeichert. */
@Composable
internal fun DraftPage(d: Dash, acts: Acts, first: LocalDate, content: @Composable (day: LocalDate, note: DayNote, change: (DayNote) -> Unit, save: (DayNote) -> Unit, close: () -> Unit, strip: @Composable () -> Unit, onDay: (LocalDate) -> Unit) -> Unit) {
    var at by rememberSaveable { mutableStateOf(first.toString()) }
    val day = LocalDate.parse(at); val saved = d.mind.on(day)
    var draft by rememberSaveable(at) { mutableStateOf<String?>(null) }
    var leaving by rememberSaveable { mutableStateOf<String?>(null) }
    val note = draft?.let { noteFrom(it, day) } ?: saved
    val changed = note != saved
    val go = { to: String -> leaving = null; if (to.isEmpty()) acts.back() else at = to }
    GuardBack(changed, leaving != null) { leaving = "" }
    content(day, note, { draft = it.text(); leaving = null }, { acts.mind.save(it); draft = null; acts.back() }, { if (changed) leaving = "" else acts.back() }, {
        LeaveStrip(leaving != null, { draft = null; go(leaving ?: "") }) { acts.mind.save(note); draft = null; go(leaving ?: "") }
    }) { to -> if (!to.isAfter(d.today)) { if (changed) leaving = to.toString() else at = to.toString() } }
}

@Composable
internal fun MoodEntry(d: Dash, acts: Acts, first: LocalDate) = DraftPage(d, acts, first) { day, n, change, save, close, strip, onDay ->
    val look = LocalMind.current; val turn = look.wheel
    // Das Rad steht am Anfang in der Mitte; erst der Haken macht daraus einen Eintrag
    val sel = (n.mood ?: 3) - 1
    MindFrame("Wie geht’s dir?", TealTint, close, place = day, wheel = if (turn == null) null else { bg ->
        Wheel(MOODS.mapIndexed { i, m -> Spoke(m, MOOD_ICONS[i], MOOD_COLORS[i]) }, sel, { change(n.copy(mood = it + 1)) }, Icons.Rounded.Check, "Speichern", { save(n.copy(mood = sel + 1)) }, loop = false, look = turn, ground = bg)
    }, bottom = { MainButton(if (n.mood == null) "Tippe auf ein Gesicht" else "Speichern", if (n.mood == null) null else Icons.Rounded.Check) { if (!n.isEmpty) save(n) } }) {
        strip(); DayPick(day, d.today, onDay)
        if (turn == null) MindCard(null, "") { Row(Modifier.fillMaxWidth()) { MOODS.forEachIndexed { i, m ->
            Column(Modifier.weight(1f).tile(Color.Transparent, 16, m) { change(n.copy(mood = i + 1)) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(62.dp).clip(CircleShape).background(if (n.mood == i + 1) look.s.accent else Color.Transparent), contentAlignment = Alignment.Center) { Face(i + 1, if (n.mood == i + 1) 52 else 46) }
                T(m, 14.5, weight = if (n.mood == i + 1) FontWeight.Bold else FontWeight.Medium, lines = 1)
            }
        } } }
        MindCard(null, "Gefühle dazu, wenn du magst") { Chips(Feeling.entries, n.feelings, { it.label }) { f -> change(n.copy(feelings = if (f in n.feelings) n.feelings - f else n.feelings + f)) } }
        Row(horizontalArrangement = Arrangement.spacedBy(SPACE.dp)) {
            MindCard(Icons.Rounded.Bolt, "Energie", modifier = Modifier.weight(1f)) { Steps5(n.energy, Gold, "Energie") { change(n.copy(energy = it)) } }
            MindCard(Icons.Rounded.Psychology, "Stress", modifier = Modifier.weight(1f)) { Steps5(n.stress, Purple, "Stress") { change(n.copy(stress = it)) } }
        }
        MindCard(Icons.Rounded.Edit, "Was war los?") { Note(n.note, if (acts.mind.listen != null) "Schreiben oder sagen" else "Schreiben", acts, Modifier.padding(top = 9.dp)) { change(n.copy(note = it)) } }
        T(if (turn != null) "Drehen, Haken, fertig. Alles darüber ist freiwillig." else "Ein Gesicht reicht. Alles andere ist freiwillig.", 15, align = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
    }
}

// ---------- Was dir guttut ----------

@Composable
private fun Compare(icon: ImageVector, title: String, rows: List<Pair<String, Double>>, max: Double, color: Color, text: (Double) -> String) = MindCard(icon, title) {
    rows.forEach { (l, v) -> Row(Modifier.fillMaxWidth().padding(top = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        T(l, 15.5, lines = 1, modifier = Modifier.width(112.dp))
        Box(Modifier.weight(1f).height(15.dp).clip(CircleShape).background(LocalMind.current.soft())) { Box(Modifier.fillMaxHeight().fillMaxWidth((v / max).toFloat().coerceIn(.03f, 1f)).clip(CircleShape).background(color)) }
        T(text(v), 16, weight = FontWeight.Bold, lines = 1, align = TextAlign.End, modifier = Modifier.padding(start = 10.dp))
    } }
}

@Composable
internal fun MoodWhy(d: Dash, acts: Acts) = MindFrame("Was dir guttut", TealTint, acts.back) {
    val look = LocalMind.current; val r = d.moodReport(); val limit = MoodAnalysis.sleepLimit(d.mind.days.values, d.mindData)
    if (!r.ready) MindCard(Icons.Rounded.Lightbulb, "Noch am Sammeln", look.card(Sun)) {
        Big("${r.days} von ${MoodAnalysis.MIN_DAYS} Tagen", 31, weight = FontWeight.Bold, modifier = Modifier.padding(vertical = 6.dp)); RadGauge(r.days / MoodAnalysis.MIN_DAYS.toFloat())
    }
    r.effects.forEach { e -> when (e.kind) {
        EffectKind.SLEEP -> Compare(Icons.Rounded.Bedtime, "Stimmung (1 bis 5) und Schlaf", listOf("ab 7 Std." to e.high, "unter $limit Std." to e.low), 5.0, Lavender, ::n1)
        EffectKind.SPORT -> Compare(Icons.AutoMirrored.Rounded.DirectionsRun, "Stimmung (1 bis 5) und Sport", listOf("mit Sport" to e.high, "ohne Sport" to e.low), 5.0, Mint, ::n1)
        // Im Modus ohne Zahlen bleiben auch hier die Kalorien weg
        EffectKind.SNACKS -> Compare(Icons.Rounded.Cookie, "Stress und Snacks", listOf("viel Stress" to e.high, "wenig Stress" to e.low), maxOf(e.high, e.low, 1.0) * 1.15, Apricot) { if (d.simple) "" else "${n0(it)} kcal" }
    } }
    MindCard(Icons.Rounded.Lightbulb, "Was heißt das für dich?", look.card(Teal)) {
        T(MoodAnalysis.advice(r, clock(d.plan.bedMin)), 20, line = 26, modifier = Modifier.padding(top = 7.dp))
        if (r.ready) T("Aus ${r.days} Tagen. Ein Muster, kein Beweis.", 15, weight = FontWeight.Medium, modifier = Modifier.padding(top = 9.dp))
    }
    if (d.moodToday.isEmpty()) MainButton("Heute eintragen", Icons.Rounded.Add) { acts.open("moodadd") }
}

// ---------- Gut für dich ----------

internal const val HOTLINE = "116123"

@Composable
internal fun GoodPage(d: Dash, acts: Acts) = MindFrame("Gut für dich", TealTint, acts.back) {
    val look = LocalMind.current; val good = d.mind.on(d.today).good.size
    Pair2(2) {
        Kachel(look.card(Lavender), Icons.Rounded.Air, "Durchatmen", "3 min", "4 Sek. ein, 6 Sek. aus", Modifier.weight(1f), subLines = 2, onClick = { acts.open("breathe") }) { Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { Bubble(.62f, 84) } }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SPACE.dp)) {
            Kachel(look.card(Sun), Icons.Rounded.Favorite, "Drei gute Dinge", if (good > 0) "$good von 3" else "", if (good > 0) "für heute" else "", Modifier.weight(1f), onClick = { acts.open("three") }) { if (good == 0) T("Was war heute schön?", 18.5, weight = FontWeight.Bold, line = 22, modifier = Modifier.padding(top = 3.dp), lines = 2) }
            Kachel(look.card(Mint), Icons.AutoMirrored.Rounded.DirectionsWalk, "Kurz raus", "10 min", "Spaziergang", Modifier.weight(1f), onClick = { acts.open("walk") })
        }
    }
    MindCard(Icons.Rounded.EditNote, "Gedanken loswerden", onClick = { acts.open("worry") }) { T("Aufschreiben, was kreist", 21, weight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp)); T("liest niemand, auch nicht der Coach", 14.5, weight = FontWeight.Medium) }
    Pair2 {
        Kachel(look.card(Sky), Icons.Rounded.SelfImprovement, "Muskeln lösen", "5 min", "anspannen, loslassen", Modifier.weight(1f), onClick = { acts.open("muscles") })
        Kachel(look.plain(), Icons.AutoMirrored.Rounded.Chat, "Mit Coach reden", modifier = Modifier.weight(1f), onClick = { acts.open("coach") }) { T("Was belastet dich?", 18.5, weight = FontWeight.Bold, line = 22, modifier = Modifier.padding(top = 3.dp), lines = 2) }
    }
    Human(acts)
}

/** Echte Hilfe, immer erreichbar. */
@Composable
private fun Human(acts: Acts) = MindCard(Icons.Rounded.Call, "Lieber mit einem Menschen reden?", onClick = { acts.mind.call(HOTLINE) }) {
    Big("116 123", 29, weight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp)); T("Telefonseelsorge, kostenlos, Tag und Nacht. Bei akuter Gefahr 112.", 14.5, weight = FontWeight.Medium)
}

@Composable
private fun Bubble(share: Float, size: Int) = Box(Modifier.size(size.dp), contentAlignment = Alignment.Center) {
    val c = if (LocalMind.current.s.dark) Lavender else Color.White
    Box(Modifier.size(size.dp).clip(CircleShape).background(c.copy(alpha = .28f))); Box(Modifier.size((size * share).dp).clip(CircleShape).background(c.copy(alpha = .5f))); Box(Modifier.size((size * .3f).dp).clip(CircleShape).background(LocalMind.current.s.ink))
}

/** Läuft weiter, auch wenn der Bildschirm kurz aus ist: gezählt wird die echte Zeit. */
@Composable
private fun Clock(running: Boolean, total: Long, base: Long, onTick: (Long) -> Unit, onEnd: () -> Unit) = LaunchedEffect(running) {
    if (!running) return@LaunchedEffect
    val from = SystemClock.elapsedRealtime() - base
    while (true) {
        val ms = SystemClock.elapsedRealtime() - from
        onTick(ms.coerceAtMost(total)); if (ms >= total) { onEnd(); break }
        withFrameMillis { }
    }
}

@Composable
internal fun Awake(on: Boolean) { val view = LocalView.current; DisposableEffect(on) { view.keepScreenOn = on; onDispose { view.keepScreenOn = false } } }

private const val IN = 4000L
private const val OUT = 6000L

@Composable
internal fun BreathePage(acts: Acts) {
    val total = 180_000L
    var ms by rememberSaveable { mutableLongStateOf(0L) }; var on by rememberSaveable { mutableStateOf(false) }
    val done = ms >= total
    Clock(on, total, ms, { ms = it }) { on = false }; Awake(on)
    MindFrame("Durchatmen", Color(0xFFEAE4FF), acts.back, bottom = { MainButton(if (done) "Fertig" else if (on) "Pause" else if (ms > 0) "Weiter" else "Starten", if (done) Icons.Rounded.Check else if (on) Icons.Rounded.Pause else Icons.Rounded.PlayArrow) { if (done) acts.back() else on = !on } }) {
        val p = ms % (IN + OUT); val inhale = p < IN; val x = if (inhale) p / IN.toFloat() else 1 - (p - IN) / OUT.toFloat()
        val size = 110 + 190 * (1 - cos(x * PI)).toFloat() / 2
        Box(Modifier.fillMaxWidth().height(380.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(310.dp).clip(CircleShape).background(Lavender.copy(alpha = .22f))); Box(Modifier.size(size.dp).clip(CircleShape).background(Lavender))
            T(if (done) "Geschafft" else if (ms == 0L) "Bereit?" else if (inhale) "einatmen" else "ausatmen", 25, Color(0xFF1A1530), FontWeight.Bold)
        }
        val left = (total - ms + 999) / 1000
        Big("%d:%02d".format(left / 60, left % 60), 44, weight = FontWeight.Bold, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        T(if (done) "Gut gemacht. Spür kurz nach, wie es dir jetzt geht." else "Atme ein, solange der Kreis wächst, und aus, solange er kleiner wird. Wird dir schwindelig, atme normal weiter.", 16, weight = FontWeight.Medium, align = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp))
    }
}

internal class Guide(val title: String, val text: String, val sec: Int)
internal val MUSCLES = listOf(
    Guide("Hände", "Mach zwei Fäuste, fünf Sekunden fest. Dann loslassen und nachspüren.", 40), Guide("Arme", "Beug die Arme und spann sie an. Dann sinken lassen.", 40),
    Guide("Schultern", "Zieh die Schultern zu den Ohren. Dann fallen lassen.", 40), Guide("Gesicht", "Kneif die Augen zu und beiß leicht die Zähne zusammen. Dann alles weich werden lassen.", 40),
    Guide("Bauch", "Zieh den Bauch ein und halte kurz. Dann locker lassen und ruhig atmen.", 40), Guide("Beine", "Drück die Knie durch und spann die Oberschenkel an. Dann loslassen.", 40),
    Guide("Füße", "Krall die Zehen ein. Dann strecken und loslassen.", 40), Guide("Nachspüren", "Bleib noch einen Moment so. Du musst nichts tun.", 20),
)
internal val WALK = listOf(Guide("Geh eine Runde", "Steck das Handy in die Tasche und geh einfach los. Schau unterwegs nach drei Dingen, die dir sonst nicht auffallen.", 600))

@Composable
internal fun StepsPage(title: String, list: List<Guide>, acts: Acts, awake: Boolean = true) {
    val total = list.sumOf { it.sec } * 1000L
    var ms by rememberSaveable { mutableLongStateOf(0L) }; var on by rememberSaveable { mutableStateOf(false) }
    val done = ms >= total
    Clock(on, total, ms, { ms = it }) { on = false }; if (awake) Awake(on)
    val ends = list.runningFold(0L) { a, g -> a + g.sec * 1000L }.drop(1); val i = ends.indexOfFirst { ms < it }.let { if (it < 0) list.lastIndex else it }
    MindFrame(title, if (awake) Color(0xFFE0F0FF) else Color(0xFFDDF6E7), acts.back, bottom = { MainButton(if (done) "Fertig" else if (on) "Pause" else if (ms > 0) "Weiter" else "Starten", if (done) Icons.Rounded.Check else if (on) Icons.Rounded.Pause else Icons.Rounded.PlayArrow) { if (done) acts.back() else on = !on } }) {
        val left = ((if (done) 0L else ends[i] - ms) + 999) / 1000
        MindCard(null, "", LocalMind.current.card(if (awake) Sky else Mint)) {
            if (list.size > 1) T("${i + 1} von ${list.size}", 15); T(if (done) "Geschafft" else list[i].title, 32, weight = FontWeight.Bold); T(if (done) "Gut gemacht. Spür kurz nach, wie es dir jetzt geht." else list[i].text, 18.5, weight = FontWeight.Medium, line = 25, modifier = Modifier.padding(top = 5.dp))
            Big("%d:%02d".format(left / 60, left % 60), 64, weight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp)); RadGauge(ms / total.toFloat(), modifier = Modifier.padding(top = 6.dp))
        }
        list.forEachIndexed { q, g -> if (list.size > 1) Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(26.dp).clip(CircleShape).background(if (q < i || done) LocalMind.current.s.ink else LocalMind.current.soft()), contentAlignment = Alignment.Center) { if (q < i || done) Ic(Icons.Rounded.Check, 18, if (LocalMind.current.s.dark) LocalMind.current.s.bg else Color.White) }
            T(g.title, 16.5, weight = if (q == i && !done) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.padding(start = 10.dp))
        } }
    }
}

@Composable
internal fun ThreePage(d: Dash, acts: Acts) = DraftPage(d, acts, d.today) { day, n, change, save, close, strip, onDay ->
    MindFrame("Drei gute Dinge", Color(0xFFFFF4CF), close, place = day, bottom = { MainButton("Speichern") { save(n.copy(good = n.good.map { it.trim() }.filter { it.isNotEmpty() })) } }) {
        strip(); DayPick(day, d.today, onDay)
        T("Was war schön, auch wenn es klein war?", 17, modifier = Modifier.padding(horizontal = 6.dp))
        listOf("Zum Beispiel: die Sonne beim Frühstück", "Zum Beispiel: ein nettes Gespräch", "Zum Beispiel: etwas geschafft").forEachIndexed { i, hint -> MindCard(Icons.Rounded.Favorite, "${i + 1}.") {
            Note(n.good.getOrElse(i) { "" }, hint, acts, Modifier.padding(top = 7.dp)) { t -> change(n.copy(good = List(maxOf(n.good.size, i + 1)) { q -> if (q == i) t else n.good.getOrElse(q) { "" } }.dropLastWhile { it.isBlank() })) }
        } }
    }
}

@Composable
internal fun WorryPage(d: Dash, acts: Acts) = DraftPage(d, acts, d.today) { day, n, change, save, close, strip, _ ->
    MindFrame("Gedanken loswerden", TealTint, close, place = day, bottom = { Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        val look = LocalMind.current
        WideButton("Wegwerfen", 60, 26, look.plain(), look.s.ink, Modifier.weight(1f), Icons.Rounded.Delete, 18) { save(n.copy(worry = "")) }
        WideButton("Behalten", 60, 26, look.s.accent, look.s.onAccent, Modifier.weight(1f), Icons.Rounded.Check, 18) { save(n) }
    } }) {
        strip()
        MindCard(Icons.Rounded.EditNote, "Schreib auf, was kreist") { Note(n.worry, "Einfach drauflos", acts, Modifier.padding(top = 9.dp), minHeight = 260) { change(n.copy(worry = it)) } }
        T("Das bleibt auf deinem Handy. Auch der Coach liest es nicht. „Wegwerfen“ löscht es ganz.", 15.5, weight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 6.dp))
    }
}

// ---------- Monats-Check ----------

@Composable
internal fun CheckPage(d: Dash, acts: Acts) {
    var text by rememberSaveable { mutableStateOf("") }; var at by rememberSaveable { mutableIntStateOf(0) }
    val a = text.split(',').mapNotNull { it.toIntOrNull() }; val done = a.size == WellCheck.QUESTIONS.size; val look = LocalMind.current
    // Die letzten Antworten zählen für heute, auch wenn man den Check schon gemacht hat
    MindFrame("Monats-Check", TealTint, acts.back, place = at) {
        if (!done) {
            T("In den letzten zwei Wochen …", 17, modifier = Modifier.padding(horizontal = 6.dp))
            MindCard(null, "${at + 1} von ${WellCheck.QUESTIONS.size}") {
                T(WellCheck.QUESTIONS[at], 24, weight = FontWeight.Bold, line = 29, modifier = Modifier.padding(top = 5.dp, bottom = 10.dp).heightIn(min = 60.dp)); RadGauge(at / WellCheck.QUESTIONS.size.toFloat(), Teal)
            }
            WellCheck.ANSWERS.withIndex().reversed().forEach { (i, t) -> WideButton(t, 56, 24, look.card(MOOD_COLORS[i]), look.s.ink, size = 18, weight = FontWeight.Bold) {
                val all = a.take(at) + i; text = all.joinToString(","); if (all.size == WellCheck.QUESTIONS.size) acts.mind.check(WellCheck(d.today, all)) else at++
            } }
            if (at > 0) T("‹ Frage davor", 16, modifier = Modifier.tile(Color.Transparent, 12, "Frage davor") { at--; text = a.take(at).joinToString(",") }.padding(10.dp))
        } else {
            val c = WellCheck(d.today, a); val before = d.mind.checks.lastOrNull { it.date < d.today }
            MindCard(null, "Dein Wert heute", look.card(Teal)) {
                Row(verticalAlignment = Alignment.Bottom) { Big("${c.score}", 72, weight = FontWeight.Bold, modifier = Modifier.semantics { contentDescription = "${c.score} von 100" }); T("von 100", 19, weight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp, bottom = 12.dp)) }
                RadGauge(c.score / 100f)
                T(before?.let { "Am ${dayMonth(it.date)} waren es ${it.score}." } ?: "Beim nächsten Mal siehst du hier den Vergleich.", 16, modifier = Modifier.padding(top = 9.dp))
            }
            T(if (c.score < 50) "Das klingt nach einer schweren Zeit. Wenn das länger so bleibt, sprich in deiner Arztpraxis darüber. Hier sind auch ein paar Dinge für jetzt." else "Schön. Mach den Check in einem Monat wieder, dann siehst du, was sich ändert.", 17.5, weight = FontWeight.Medium, line = 24, modifier = Modifier.padding(horizontal = 6.dp))
            if (c.score < 50) { MainButton("Gut für dich", Icons.Rounded.Favorite) { acts.open("good") }; Human(acts) }
            T("Eigene Fragen der App, kein medizinischer Test.", 14.5, weight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 6.dp))
        }
    }
}
