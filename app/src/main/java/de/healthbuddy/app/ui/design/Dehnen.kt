package de.healthbuddy.app.ui.design

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarViewWeek
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.stretch.Cue
import de.healthbuddy.app.stretch.Feel
import de.healthbuddy.app.stretch.Move
import de.healthbuddy.app.stretch.Program
import de.healthbuddy.app.stretch.Shot
import de.healthbuddy.app.stretch.StretchPlan
import de.healthbuddy.app.stretch.StretchState

/** Dehnen: Programm wählen, mitmachen, fertig. Einmal gebaut für alle Designs, im Rahmen aus Mind.kt. */

/** Was das Dehnen auslösen kann. */
class StretchActs(
    val change: (StretchState) -> Unit = {},
    /** Gedehnt: Programm und Dauer in Millisekunden. */
    val done: (Program, Long) -> Unit = { _, _ -> },
    val speak: (String) -> Unit = {},
    /** Erinnerung an oder aus, mit Uhrzeit in Minuten. */
    val remind: (Boolean, Int) -> Unit = { _, _ -> },
)

private val StretchTint = Color(0xFFFFF4CF)
private val Program.icon: ImageVector get() = when (this) { Program.MORNING -> Icons.Rounded.WbSunny; Program.AFTER -> Icons.Rounded.FitnessCenter; Program.EVENING -> Icons.Rounded.Bedtime; Program.BACK -> Icons.Rounded.SelfImprovement; Program.OWN -> Icons.Rounded.Edit }
private val Program.color: Color get() = when (this) { Program.MORNING -> Sun; Program.AFTER -> Mint; Program.EVENING -> Lavender; Program.BACK -> Sky; Program.OWN -> Rose }
private val Program.tint: Color get() = when (this) { Program.MORNING -> StretchTint; Program.AFTER -> Area.SPORT.tint; Program.EVENING -> Area.SLEEP.tint; Program.BACK -> Area.COACH.tint; Program.OWN -> Area.BODY.tint }

private fun breathText(s: StretchState, p: Program, m: Move) = "${if (m.sides) "je " else ""}${s.breaths(p, m)} Atemzüge"
private fun count(n: Int) = if (n == 1) "1 Übung" else "$n Übungen"
private fun List<Move>.place() = when { isEmpty() -> ""; none { it.floor } -> "Im Stehen, ohne Matte"; all { it.floor } -> "Am Boden, am besten mit Matte"; else -> "Im Stehen und am Boden" }

/** Letztes Training von heute, das kein Dehnen war. */
private fun Dash.trained() = sportOn(today).filter { it.type != "Dehnen" }.maxByOrNull { it.start.plusMinutes(it.minutes.toLong()) }
internal fun Dash.stretchNow(): Program = Program.suggest(today.atTime(now), trained()?.let { it.start.plusMinutes(it.minutes.toLong()) })
/** Über dem Vorschlag: „Nach Volleyball“ oder der Name des Programms. */
internal fun Dash.stretchWhy(p: Program): String = if (p == Program.AFTER) trained()?.let { "Nach ${it.type}" } ?: p.title else p.title

@Composable
internal fun StretchPage(page: String, d: Dash, acts: Acts) {
    val p = Program.of(page.substringAfter(':', ""))
    when (page.substringBefore(':')) {
        "stretchrun" -> StretchRun(p?.takeIf { d.stretch.moves(it).isNotEmpty() } ?: d.stretchNow(), d, acts)
        "stretchown" -> StretchOwn(d, acts)
        else -> StretchHome(p ?: d.stretchNow(), d, acts)
    }
}

// ---------- Programm wählen ----------

@Composable
private fun StretchHome(first: Program, d: Dash, acts: Acts) {
    var at by rememberSaveable { mutableStateOf(first) }
    val s = d.stretch; val look = LocalMind.current; val moves = s.moves(at)
    val go = { acts.open(if (moves.isEmpty()) "stretchown" else "stretchrun:${at.name}") }
    val goLabel = if (moves.isEmpty()) "Übungen wählen" else "Starten"; val goIcon = if (moves.isEmpty()) Icons.Rounded.Add else Icons.Rounded.PlayArrow
    val wheel = look.wheel
    MindFrame(
        at.title, at.tint, acts.back, place = at, buttons = { if (at == Program.OWN) MindButton(Icons.Rounded.Edit, "Übungen wählen") { acts.open("stretchown") } },
        wheel = wheel?.let { w -> { bg -> Wheel(Program.entries.map { Spoke(it.label, it.icon, it.color, value = if (s.moves(it).isEmpty()) "" else "${s.minutes(it)} min") }, at.ordinal, { at = Program.entries[it] }, goIcon, goLabel, go, look = w, ground = bg) } },
        bottom = { MainButton(goLabel, goIcon, go) },
    ) {
        if (wheel == null) Chips(Program.entries, setOf(at), { it.label }) { at = it }
        if (moves.isEmpty()) MindCard(Icons.Rounded.Edit, "Noch leer", look.card(at.color), onClick = go) { T("Such dir deine Übungen aus", 24, weight = FontWeight.Bold); T("Die Reihenfolge und die Zeiten macht die App.", 15.5, weight = FontWeight.Medium) }
        else Row(Modifier.fillMaxWidth().tile(look.s.accent, 26, "Starten", go).padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { T("${count(moves.size)}, ${s.minutes(at)} min", 26, look.s.onAccent, FontWeight.Bold, lines = 1); T(moves.place(), 15.5, look.s.onAccent, FontWeight.Medium, lines = 1) }
            Box(Modifier.size(52.dp).clip(CircleShape).background(look.s.onAccent), contentAlignment = Alignment.Center) { Ic(Icons.Rounded.PlayArrow, 32, look.s.accent) }
        }
        moves.chunked(2).forEach { two -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SPACE.dp)) {
            two.forEach { m -> Box(Modifier.weight(1f).height(162.tall())) { Kachel(look.plain(), null, m.title, sub = breathText(s, at, m), body = { FigureStill(m, Modifier.fillMaxWidth().weight(1f).padding(top = 4.dp)) }, onClick = { acts.explain("🙆", m.title, "${m.how}\n\nEinatmen: ${m.inhale}.\nAusatmen: ${m.exhale}.") }) } }
            if (two.size == 1) Box(Modifier.weight(1f))
        } }
        T("Es darf ziehen, aber nicht weh tun. Atme ruhig, und wenn dir schwindelig wird, normal weiter.", 15.5, weight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 6.dp))
        Remind(d, acts)
    }
}

/** Tägliche Erinnerung: antippen schaltet, Plus und Minus stellen die Zeit in Viertelstunden. */
@Composable
private fun Remind(d: Dash, acts: Acts) {
    val look = LocalMind.current; val on = d.stretchReminder; val min = d.stretchReminderMin
    val set = { m: Int -> acts.stretch.remind(on, (m + 1440) % 1440) }
    Row(Modifier.fillMaxWidth().heightIn(min = 76.dp).tile(look.card(if (on) Sun else Color.White), 26, if (on) "Erinnerung ausschalten" else "Erinnerung einschalten") { acts.stretch.remind(!on, min) }.padding(start = 15.dp, end = 10.dp, top = 9.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Ic(if (on) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff, 19, modifier = Modifier.padding(end = 6.dp)); T(if (on) "Täglich erinnern" else "Erinnerung aus", 15, lines = 1) }
            Big(clock(min), 29, weight = FontWeight.Bold)
        }
        IconBox(Icons.Rounded.Remove, "15 Minuten früher", 46, 23, look.soft(), look.s.ink) { set(min - 15) }
        Box(Modifier.size(8.dp)); IconBox(Icons.Rounded.Add, "15 Minuten später", 46, 23, look.soft(), look.s.ink) { set(min + 15) }
    }
}

@Composable
private fun StretchOwn(d: Dash, acts: Acts) = MindFrame("Dein Programm", Program.OWN.tint, acts.back, bottom = { MainButton(if (d.stretch.own.isEmpty()) "Fertig" else "Fertig, ${d.stretch.minutes(Program.OWN)} min") { acts.back() } }) {
    listOf(false to "Im Stehen", true to "Am Boden").forEach { (floor, label) -> MindCard(null, label) { Chips(Move.entries.filter { it.floor == floor }, d.stretch.own.toSet(), { it.title }) { acts.stretch.change(d.stretch.toggle(it)) } } }
    T("Tippe an, was du machen möchtest.", 15.5, weight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 6.dp))
}

// ---------- Mitmachen ----------

/** [startAt] nur für Bilder: mitten im Ablauf beginnen. */
@Composable
internal fun StretchRun(p: Program, d: Dash, acts: Acts, startAt: Long = 0L, running: Boolean = startAt == 0L) {
    // Ein geändertes „zu leicht“ gilt erst für die nächste Runde
    val plan = remember(p) { StretchPlan(d.stretch, p) }
    var ms by rememberSaveable { mutableLongStateOf(startAt) }
    /** Wirklich gedehnte Zeit, ohne Übersprungenes. */
    var active by rememberSaveable { mutableLongStateOf(startAt) }
    var on by rememberSaveable { mutableStateOf(running) }
    var ended by rememberSaveable { mutableStateOf(false) }
    val over = ended || ms >= plan.total
    val haptic = LocalHapticFeedback.current
    // Ohne Bild (Handy aus, andere App) steht die Zeit still, so verpasst man nichts
    LaunchedEffect(on, over) {
        if (!on || over) return@LaunchedEffect
        var last = withFrameMillis { it }
        while (ms < plan.total) { val t = withFrameMillis { it }; val step = (t - last).coerceIn(0, 250); last = t; ms = (ms + step).coerceAtMost(plan.total); active += step }
    }
    Awake(on && !over)
    val leave: () -> Unit = { on = false; if (active < WORTH_IT) acts.back() else ended = true }
    if (over) return StretchDone(p, plan, active, complete = !ended && active * 2 >= plan.total, d, acts)
    BackHandler { leave() }
    val step = plan.at(ms) ?: return
    val cue = Cue(step, ms)
    LaunchedEffect(cue.key, on) {
        if (!on) return@LaunchedEffect
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (d.stretch.voice) cue.speech?.let(acts.stretch.speak)
    }
    val go = { to: Long -> ms = to.coerceIn(0, plan.total) }
    MindFrame(step.move.title, p.tint, leave, place = p, buttons = {
        MindButton(if (d.stretch.voice) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff, if (d.stretch.voice) "Ansage ausschalten" else "Ansage einschalten") { acts.stretch.change(d.stretch.copy(voice = !d.stretch.voice)) }
    }, wheel = { bg -> BreathWheel(cue, on, bg) { on = !on } }) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            plan.moves.indices.forEach { i -> val from = plan.steps.first { it.index == i }.from; val to = plan.steps.last { it.index == i }.to
                Box(Modifier.weight(1f)) { RadGauge((ms - from) / (to - from).toFloat()) }
            }
        }
        T(cue.count, 17, weight = FontWeight.Bold, lines = 1, modifier = Modifier.padding(horizontal = 6.dp))
        Figure(step.move, Shot.of(step, ms), Modifier.fillMaxWidth().height(figureHeight()))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Big(if (on) cue.word else "Pause", 42, weight = FontWeight.Bold, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            T(if (on) cue.hint else "Tippe in die Mitte, dann geht es weiter.", 20, weight = FontWeight.Medium, align = TextAlign.Center, line = 26, modifier = Modifier.fillMaxWidth().heightIn(min = 90.tall()).padding(horizontal = 16.dp, vertical = 6.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            MindButton(Icons.Rounded.SkipPrevious, "Übung zurück") { go(plan.back(ms)) }
            val then = plan.moves.getOrNull(step.index + 1)
            T(then?.let { "Danach ${it.title}" } ?: "Letzte Übung", 16, weight = FontWeight.Medium, lines = 1, align = TextAlign.Center, modifier = Modifier.weight(1f))
            MindButton(Icons.Rounded.SkipNext, "Übung überspringen") { go(plan.next(ms)) }
        }
    }
}

/** So groß, dass Text und Knöpfe über dem Atemrad ohne Schieben Platz haben. */
@Composable
private fun figureHeight(): Dp {
    val c = LocalConfiguration.current; val rest = 64 + LocalRad.current.wheel.height + 92 + 5 * SPACE
    return (c.screenHeightDp - rest - (24 + 52 + 90) * c.fontScale.coerceAtLeast(1f)).coerceIn(150f, 380f).dp
}

/** Ab hier lohnt sich ein Eintrag. */
private const val WORTH_IT = 60_000L
private val FAN = listOf(Rose, Apricot, Sun, Mint, Sky)

/** Das Atemrad: Beim Einatmen gehen die Felder auf, beim Ausatmen zu. In der Mitte zählen die Sekunden. */
@Composable
internal fun BreathWheel(cue: Cue, on: Boolean, ground: Color, onHub: () -> Unit) {
    val w = LocalRad.current.wheel; val look = LocalMind.current
    val hub = if (look.s.dark) look.s.accent else w.ink; val fg = if (look.s.dark) look.s.onAccent else Color.White
    BoxWithConstraints(Modifier.fillMaxWidth().height(w.height.dp).background(ground)) {
        val cx = maxWidth / 2; val cy = w.cy.dp
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(cx.toPx(), cy.toPx()); val r0 = w.inner.dp.toPx(); val full = w.outer.dp.toPx()
            val r1 = r0 + (full - r0) * (.2f + .8f * cue.open)
            // zusammengeklappt stehen die Felder dichter, offen füllen sie den Halbkreis
            val step = 26f + 12f * cue.open
            FAN.forEachIndexed { i, color -> val mid = -90f + (i - 2) * step
                drawPath(Path().apply { arcTo(Rect(c, r1), mid - step / 2 + .8f, step - 1.6f, true); arcTo(Rect(c, r0), mid + step / 2 - .8f, -(step - 1.6f), false); close() }, color)
            }
            drawCircle(hub, w.hub.dp.toPx(), c)
        }
        Box(Modifier.offset(cx - w.hub.dp, cy - w.hub.dp).size((w.hub * 2).dp).tile(Color.Transparent, w.hub, if (on) "Pause" else "Weiter", onHub).padding(bottom = 46.dp), contentAlignment = Alignment.Center) {
            if (!on) Ic(Icons.Rounded.PlayArrow, 46, fg) else Big("${cue.seconds}", 44, fg, FontWeight.Bold, align = TextAlign.Center)
        }
    }
}

// ---------- Fertig ----------

@Composable
private fun StretchDone(p: Program, plan: StretchPlan, active: Long, complete: Boolean, d: Dash, acts: Acts) {
    var saved by rememberSaveable { mutableStateOf(false) }
    var feel by rememberSaveable { mutableStateOf<Feel?>(null) }
    val before by rememberSaveable { mutableStateOf(d.stretch.extra[p] ?: 0) }
    val save: () -> Unit = { if (!saved) { saved = true; acts.stretch.done(p, active) } }
    // Ganz durch: gleich eintragen. Vorher aufgehört: erst fragen
    LaunchedEffect(Unit) { if (complete && active >= WORTH_IT) save() }
    val min = (active / 60_000.0).let { Math.round(it).coerceAtLeast(1) }; val look = LocalMind.current
    val ask = !saved && active >= WORTH_IT && !complete
    BackHandler { acts.back() }
    MindFrame(if (complete) "Fertig" else "Bis hierhin", Area.SPORT.tint, acts.back, bottom = { if (ask) MainButton("Eintragen") { save(); acts.back() } else MainButton("Fertig") { acts.back() } }) {
        MindCard(Icons.Rounded.CheckCircle, if (complete) "Geschafft" else "Schon etwas getan", look.card(Mint)) {
            Big("$min min", 46, weight = FontWeight.Bold); T(if (complete) "Alle ${count(plan.moves.size)} gedehnt" else "Auch ein Teil zählt.", 17, weight = FontWeight.Medium)
            if (!ask && active >= WORTH_IT) T("Als Training eingetragen", 15.5, weight = FontWeight.Medium)
        }
        val week = (if (saved || complete) d.stretch.did(p, d.today) else d.stretch).week(d.today)
        if (week > 0) MindCard(Icons.Rounded.CalendarViewWeek, "Diese Woche gedehnt") { T(if (week == 1) "1 Tag" else "$week Tage", 28, weight = FontWeight.Bold) }
        MindCard(Icons.Rounded.Mood, "Wie war es?") {
            Chips(Feel.entries, setOfNotNull(feel), { it.label }) { f -> feel = f; acts.stretch.change(d.stretch.copy(extra = d.stretch.extra + (p to before)).feel(p, f)) }
            when (feel) { Feel.EASY -> "Nächstes Mal ein Atemzug mehr je Übung."; Feel.HARD -> "Nächstes Mal ein Atemzug weniger je Übung."; Feel.GOOD -> "Dann bleibt es so."; null -> null }?.let { T(it, 15.5, weight = FontWeight.Medium, modifier = Modifier.padding(top = 8.dp)) }
        }
        Remind(d, acts)
    }
}

// ---------- Einstieg in den anderen Designs ----------

/** Streifen auf der Sportseite: der passende Vorschlag, ein Tipp öffnet das Programm. */
@Composable
internal fun StretchStrip(s: Skin, d: Dash, acts: Acts) {
    val p = d.stretchNow()
    Row(Modifier.fillMaxWidth().heightIn(min = 68.dp).tile(s.box(p.color), s.radius, "Dehnen") { acts.open("stretch:${p.name}") }.padding(horizontal = 15.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Ic(Icons.Rounded.SelfImprovement, 32, s.sign(p.color))
        Column(Modifier.weight(1f).padding(start = 12.dp)) { T("Dehnen, ${d.stretch.minutes(p)} min", 20, s.ink, FontWeight.Bold, lines = 1); T(d.stretchWhy(p), 15, s.ink, FontWeight.Medium, lines = 1) }
        Ic(Icons.Rounded.PlayArrow, 28, s.ink)
    }
}
