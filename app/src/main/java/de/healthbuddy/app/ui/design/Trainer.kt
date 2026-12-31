package de.healthbuddy.app.ui.design

import android.content.Context
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarViewWeek
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Numbers
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Pool
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.analysis.Feel
import de.healthbuddy.app.analysis.Light
import de.healthbuddy.app.analysis.TrainingNote
import de.healthbuddy.app.analysis.startMs
import de.healthbuddy.app.plan.PlanItem
import de.healthbuddy.app.plan.PlanKind
import de.healthbuddy.app.trainer.Drill
import de.healthbuddy.app.trainer.LiveRun
import de.healthbuddy.app.trainer.Pace
import de.healthbuddy.app.trainer.Pain
import de.healthbuddy.app.trainer.Part
import de.healthbuddy.app.trainer.RunGoal
import de.healthbuddy.app.trainer.RunLevel
import de.healthbuddy.app.trainer.RunLive
import de.healthbuddy.app.trainer.RunPlan
import de.healthbuddy.app.trainer.RunStep
import de.healthbuddy.app.trainer.SetKind
import de.healthbuddy.app.trainer.SwimGoal
import de.healthbuddy.app.trainer.SwimLevel
import de.healthbuddy.app.trainer.SwimLog
import de.healthbuddy.app.trainer.SwimPlan
import de.healthbuddy.app.trainer.TrainerState
import de.healthbuddy.app.trainer.TrainerWeek
import de.healthbuddy.app.trainer.knownDays
import de.healthbuddy.app.trainer.swimMeters
import de.healthbuddy.app.trainer.swimPace
import de.healthbuddy.app.trainer.swumMeters
import de.healthbuddy.app.trainer.watchOfRun
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Lauf- und Schwimmtrainer. Einmal gebaut für alle Designs, im Rahmen aus Mind.kt; Pläne und Regeln stehen in trainer/. */

internal val TRAINER_PAGES = setOf("run", "swim", "runlive", "swimcard", "swimdrill", "swimdone", "trainerrules", "trainerwatch")

/** Was die Trainer auslösen können. */
class TrainerActs(
    /** Neuer Stand; true verteilt alles Offene der Woche neu. */
    val change: (TrainerState, Boolean) -> Unit = { _, _ -> },
    /** Woche auffüllen, falls etwas fehlt. */
    val refill: () -> Unit = {},
    /** Den nächsten Lauf beginnen. */
    val start: () -> Unit = {},
    /** Der Lauf ist vorbei: merken und eintragen. */
    val ran: (LiveRun) -> Unit = {},
    /** Ohne Uhr geschwommen: Meter und Minuten. */
    val swam: (Int, Int) -> Unit = { _, _ -> },
    val print: (String, String) -> Unit = { _, _ -> },
)

private enum class View(val label: String, val icon: ImageVector, val color: Color, val tint: Color) {
    GOAL("Ziel", Icons.Rounded.Flag, Sun, Color(0xFFFFF4CF)), TODAY("Heute", Icons.AutoMirrored.Rounded.DirectionsRun, Mint, Color(0xFFDDF6E7)), PLAN("Plan", Icons.Rounded.CalendarMonth, Sky, Color(0xFFE0F0FF)),
    WAY("Fortschritt", Icons.AutoMirrored.Rounded.TrendingUp, Lavender, Color(0xFFEAE4FF)), WATCH("Uhr", Icons.Rounded.Watch, Rose, Color(0xFFFFE6F0)),
}

private val Leaf = Color(0xFF1F9D61)
private val Forest = Color(0xFF0E6B40)
private val Deep = Color(0xFF5CB0FF)
private val WaterTint = Color(0xFFE0F0FF)

@Composable
internal fun TrainerPage(page: String, d: Dash, acts: Acts) {
    val end = page.substringAfter(':', "")
    when (page.substringBefore(':')) {
        "run", "swim" -> TrainerHome(page.startsWith("run"), View.entries.firstOrNull { it.name == end }, d, acts)
        "runlive" -> RunPage(d, acts)
        "swimcard" -> SwimCard(d, acts)
        "swimdrill" -> DrillPage(Drill.entries.firstOrNull { it.name == end } ?: d.trainer.nextSwim(d.today).drill, acts)
        "swimdone" -> SwimDonePage(d, acts)
        "trainerwatch" -> CopyPage(end != "swim", d, acts)
        else -> RulesPage(acts)
    }
}

/** Zahl einer Woche für Menschen: Stufe des Plans. */
private fun week(step: Int) = "Stufe ${step + 1}"
private fun Dash.runItem() = TrainerWeek.open(plan, TrainerWeek.RUN, today).firstOrNull()
private fun Dash.swimItem() = TrainerWeek.open(plan, TrainerWeek.SWIM, today).firstOrNull()
private fun Dash.whenText(day: LocalDate?) = day?.let { if (it <= today.plusDays(1)) dayName(it, today) else longDay(it).substringBefore(',') } ?: "Wann du magst"
private fun Dash.watched(sport: String) = trainings.filter { it.start.toLocalDate() == today && it.type == sportOf(sport)?.name }.maxByOrNull { it.start }

@Composable
private fun TrainerHome(run: Boolean, first: View?, d: Dash, acts: Acts) {
    val s = d.trainer; val look = LocalMind.current
    val set = if (run) s.run != null else s.swim != null
    var at by rememberSaveable(run) { mutableStateOf(first ?: if (set) View.TODAY else View.GOAL) }
    LaunchedEffect(d.today, d.trainings.size) { acts.trainer.refill() }
    val live = RunLive.run
    val go: () -> Unit = go@{
        when {
            at == View.GOAL || !set -> if (set) at = View.TODAY else acts.explain("🚩", "Erst ein Ziel", "Tippe oben auf ein Ziel. Du kannst es jederzeit ändern.")
            at != View.TODAY -> acts.classic("coach")
            run -> { if (live == null) { if (s.hurt) { acts.explain("🩹", "Laufen pausiert", "Beim letzten Lauf hat etwas weh getan. Wenn alles wieder gut ist, tippe oben auf „Alles wieder gut“."); return@go }; acts.trainer.start() }; acts.open("runlive") }
            else -> acts.open("swimcard")
        }
    }
    val icon = if (at == View.GOAL || !set) Icons.Rounded.Check else if (at == View.TODAY) Icons.Rounded.PlayArrow else Icons.AutoMirrored.Rounded.Chat
    val label = if (at == View.GOAL || !set) "Weiter" else if (at != View.TODAY) "Coach fragen" else if (!run) "Merkzettel öffnen" else if (live?.over == true) "Lauf abschließen" else if (live != null) "Zum Lauf" else "Lauf starten"
    val roomy = LocalDensity.current.fontScale < 1.25f
    val spoke = { v: View -> when (v) {
        View.GOAL -> if (run) s.run?.short else s.swim?.short
        View.TODAY -> if (set) week(if (run) s.runPlace(d.today).step.coerceAtMost(s.run!!.steps.size - 1) else s.swimPlace(d.today).step.coerceAtMost(s.swim!!.size - 1)) else null
        View.PLAN -> if (set && roomy) "${if (run) s.run!!.steps.size else s.swim!!.size} Wochen" else null
        else -> null
    } ?: "" }
    MindFrame(
        when (at) { View.PLAN -> "Dein Plan"; View.WATCH -> "Auf die Uhr"; else -> if (run) "Lauftrainer" else "Schwimmtrainer" }, at.tint, acts.back, place = at,
        wheel = look.wheel?.let { w -> { bg -> Wheel(View.entries.map { Spoke(it.label, if (it == View.TODAY && !run) Icons.Rounded.Pool else it.icon, it.color, value = spoke(it)) }, at.ordinal, { at = View.entries[it] }, icon, label, go, look = w, ground = bg) } },
        bottom = { MainButton(label, icon, go) },
    ) {
        if (look.wheel == null) Chips(View.entries, setOf(at), { it.label }) { at = it }
        when (at) {
            View.GOAL -> if (run) RunGoals(d, acts) else SwimGoals(d, acts)
            View.TODAY -> if (!set) Empty { at = View.GOAL } else if (run) RunToday(d, acts, go) { at = View.GOAL } else SwimToday(d, acts, go) { at = View.GOAL }
            View.PLAN -> { WeekCard(d, acts); if (set) Course(run, d) else Empty { at = View.GOAL }
                Say3(Icons.Rounded.Autorenew, "Der Plan passt sich an", "Was passiert, wenn es hart war, etwas weh tut oder eine Woche ausfällt.", look.card(Sun)) { acts.open("trainerrules") } }
            View.WAY -> if (run) RunWay(d, acts) else SwimWay(d, acts)
            View.WATCH -> WatchWays(run, acts)
        }
    }
}

@Composable
private fun Empty(onGoal: () -> Unit) = MindCard(Icons.Rounded.Flag, "Noch kein Ziel", LocalMind.current.card(Sun), onClick = onGoal) { T("Such dir zuerst ein Ziel aus", 24, weight = FontWeight.Bold); T("Den Plan dazu macht die App.", 16, weight = FontWeight.Medium) }

/** Karte mit rundem Zeichen links, Titel und Text; antippbar. */
@Composable
private fun Say3(icon: ImageVector, title: String, text: String, color: Color, strong: Boolean = false, end: (@Composable RowScope.() -> Unit)? = null, onClick: (() -> Unit)? = null) {
    val look = LocalMind.current
    Row(Modifier.fillMaxWidth().then(if (strong) Modifier.border(3.dp, look.s.accent, RoundedCornerShape(26.dp)) else Modifier).tile(color, 26, title, onClick).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(if (strong) look.s.accent else look.soft()), contentAlignment = Alignment.Center) { Ic(icon, 27, if (strong) look.s.onAccent else look.s.ink) }
        Column(Modifier.weight(1f).padding(start = 13.dp)) { T(title, 20, weight = FontWeight.Bold, lines = 2, line = 24); T(text, 15.5, weight = FontWeight.Medium, line = 20) }
        end?.invoke(this)
    }
}

@Composable
private fun RowScope.Pick(text: String, on: Boolean, icon: ImageVector? = null, onClick: () -> Unit) {
    val look = LocalMind.current; val c = if (on) look.s.onAccent else look.s.ink
    Row(Modifier.weight(1f).heightIn(min = 46.dp).tile(if (on) look.s.accent else look.soft(), 23, text, onClick).semantics { stateDescription = if (on) "gewählt" else "nicht gewählt" }.padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null && LocalDensity.current.fontScale < 1.25f) Ic(icon, 21, c, Modifier.padding(end = 6.dp)); T(text, 16, c, FontWeight.Bold, lines = 1)
    }
}
@Composable private fun Picks(content: @Composable RowScope.() -> Unit) = Row(Modifier.fillMaxWidth().padding(top = 9.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
@Composable private fun Mark2(on: Boolean): @Composable RowScope.() -> Unit = { Ic(if (on) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, 28, modifier = Modifier.padding(start = 6.dp)) }

// ---------- Ziel ----------

@Composable
private fun ColumnScope.RunGoals(d: Dash, acts: Acts) {
    val s = d.trainer; val look = LocalMind.current; val now = System.currentTimeMillis()
    val icons = listOf(Icons.Rounded.AllInclusive, Icons.Rounded.Straighten, Icons.Rounded.Speed)
    RunGoal.entries.forEach { g -> val on = s.run == g
        Say3(icons[g.ordinal], g.title, g.sub, if (on) look.card(Sun) else look.plain(), on, Mark2(on)) { if (!on) acts.trainer.change(s.startRun(g, if (g == RunGoal.START) RunLevel.NEW else RunLevel.HALF, now), true) }
    }
    val goal = s.run
    if (goal != null && goal != RunGoal.FASTER && s.runs.none { it.goal == goal && it.start >= s.runFrom }) MindCard(Icons.AutoMirrored.Rounded.DirectionsRun, "Wie lange läufst du jetzt am Stück?", look.plain()) {
        Chips(RunLevel.entries, setOfNotNull(RunLevel.entries.lastOrNull { it.step <= s.runStart }), { it.label }) { acts.trainer.change(s.startRun(goal, it, now), true) }
    }
    MindCard(Icons.Rounded.CalendarViewWeek, "Wie oft pro Woche laufen?", look.plain()) { Picks { listOf(2, 3).forEach { n -> Pick("$n-mal", s.runWeek == n) { acts.trainer.change(s.copy(runWeek = n), true) } } } }
    MindCard(Icons.Rounded.HealthAndSafety, "Kurz vorher prüfen", look.card(Rose)) { T("Herzkrankheit, Schmerz in der Brust oder Schwindel? Dann bitte erst ärztlich klären.", 16, weight = FontWeight.Medium, line = 21, modifier = Modifier.padding(top = 3.dp)) }
}

@Composable
private fun ColumnScope.SwimGoals(d: Dash, acts: Acts) {
    val s = d.trainer; val look = LocalMind.current; val now = System.currentTimeMillis()
    val icons = listOf(Icons.Rounded.AllInclusive, Icons.Rounded.Speed, Icons.Rounded.Gesture)
    val level = if (s.swim == null) SwimLevel.of(swimMeters(d.trainings, d.trainer.pool)) else s.swimLevel
    SwimGoal.entries.forEach { g -> val on = s.swim == g
        Say3(icons[g.ordinal], g.title, g.sub, if (on) look.card(Sun) else look.plain(), on, Mark2(on)) { if (!on) acts.trainer.change(s.copy(swim = g, swimFrom = now, swimLevel = level), true) }
    }
    MindCard(Icons.Rounded.Straighten, "Wie viel schwimmst du jetzt?", look.plain()) {
        Chips(SwimLevel.entries, setOf(level), { it.label }) { acts.trainer.change(s.copy(swimLevel = it), false) }
        swimMeters(d.trainings, d.trainer.pool)?.let { T("Zuletzt im Schnitt ${SwimPlan.m((it / 50).roundToInt() * 50)}.", 15, weight = FontWeight.Medium, modifier = Modifier.padding(top = 7.dp)) }
    }
    MindCard(Icons.Rounded.CalendarViewWeek, "Wie oft pro Woche schwimmen?", look.plain()) { Picks { listOf(1, 2).forEach { n -> Pick("$n-mal", s.swimWeek == n) { acts.trainer.change(s.copy(swimWeek = n), true) } } } }
    Pool(d, acts)
}

@Composable
private fun Pool(d: Dash, acts: Acts) = MindCard(Icons.Rounded.Pool, "Beckenlänge", LocalMind.current.plain()) { Picks { listOf(25, 50).forEach { n -> Pick("$n m", d.trainer.pool == n) { acts.trainer.change(d.trainer.copy(pool = n), false) } } } }

// ---------- Heute ----------

@Composable
private fun runColors(): Pair<Color, Color> = if (LocalMind.current.s.dark) LocalMind.current.s.accent to LocalMind.current.s.sport else Leaf to Sky

/** Der ganze Lauf als Balken; [ms]: wie weit man ist, null = alles kräftig. */
@Composable
private fun Track(p: RunPlan, ms: Long? = null, height: Int = 15) {
    val (run, walk) = runColors()
    Row(Modifier.fillMaxWidth().height(height.dp).semantics { contentDescription = "Laufen ${p.sum(true)} Minuten, gehen ${p.sum(false)} Minuten" }, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        p.legs.forEach { l -> val c = if (l.pace == Pace.WALK) walk else if (l.pace == Pace.JOG) run.copy(alpha = .55f) else run
            Box(Modifier.weight(l.ms.toFloat().coerceAtLeast(40_000f)).fillMaxHeight().clip(RoundedCornerShape(5.dp)).background(c.copy(alpha = c.alpha * if (ms == null) 1f else .32f))) {
                if (ms != null && ms > l.from) Box(Modifier.fillMaxHeight().fillMaxWidth(((ms - l.from) / l.ms.toFloat()).coerceIn(0f, 1f)).background(c))
            }
        }
    }
}

@Composable
private fun ColumnScope.RunToday(d: Dash, acts: Acts, go: () -> Unit, onGoal: () -> Unit) {
    val s = d.trainer; val look = LocalMind.current; val step = s.nextRun(d.today); val p = RunPlan(step); val place = s.runPlace(d.today); val item = d.runItem()
    val ranToday = s.runs.any { it.date == d.today }
    if (s.runDone(d.today)) Say3(Icons.Rounded.EmojiEvents, "Ziel geschafft!", "${s.run!!.title}. Such dir dein nächstes Ziel aus.", look.card(Sun), onClick = onGoal)
    if (s.hurt) MindCard(Icons.Rounded.Healing, "Laufen pausiert", look.card(Rose)) {
        T("Beim letzten Lauf hat etwas weh getan. Bleibt der Schmerz, bitte ärztlich klären.", 16, weight = FontWeight.Medium, line = 21, modifier = Modifier.padding(top = 3.dp))
        TileButton("Alles wieder gut", Icons.Rounded.Check, look.s.accent, look.s.onAccent, Modifier.fillMaxWidth().padding(top = 10.dp)) { acts.trainer.change(s.copy(healed = System.currentTimeMillis()), true) }
    }
    Box(Modifier.fillMaxWidth().tile(look.card(Mint), 26, "Lauf starten", go)) {
        Loop("lauf", 720, Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 10.dp).height(158.dp).aspectRatio(344f / 424f))
        Column(Modifier.fillMaxWidth().padding(start = 15.dp, end = 15.dp, top = 11.dp, bottom = 13.dp)) {
            Column(Modifier.padding(end = 128.dp).heightIn(min = 146.dp)) {
                val n = s.runs.count { it.enough && TrainerWeek.monday(it.date) == TrainerWeek.monday(d.today) }
                T(if (s.hurt) "Wenn alles gut ist, geht es leicht weiter" else if (ranToday) "Heute gelaufen, der nächste" else if (item == null || item.date == d.today) "Heute, Lauf ${(n + 1).coerceAtMost(s.runWeek)} von ${s.runWeek}" else "Dein nächster Lauf", 15, lines = 2, line = 19)
                Big("${p.minutes} min", 48, weight = FontWeight.Bold)
                T(step.text, 17, weight = FontWeight.Bold, lines = 2, line = 21)
                if (item != null && item.date != d.today) T(d.whenText(item.date), 15.5, weight = FontWeight.Medium, lines = 1)
            }
            Box(Modifier.padding(top = 5.dp)) { Track(p) }
            Row(Modifier.fillMaxWidth().padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) { val (r, w) = runColors()
                listOf(r to "laufen ${p.sum(true)} min", w to "gehen ${p.sum(false)} min").forEach { (c, t) -> Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(11.dp).clip(RoundedCornerShape(4.dp)).background(c)); T(t, 15, lines = 1, modifier = Modifier.padding(start = 6.dp)) } }
            }
        }
    }
    Tired(d, acts, item)
    MindCard(Icons.Rounded.FormatListNumbered, "So läuft es ab", look.plain()) {
        val (r, w) = runColors()
        Rows(listOf(
            Triple(w, "${step.warm} min", if (step.warmPace == Pace.WALK) "zügig gehen" else "locker traben"),
            Triple(r, step.size, step.pace.doing + if (step.reps > 1) ", dazwischen ${RunStep.dur(step.rest)} ${step.between.doing}" else " am Stück"),
            Triple(w, "5 min", "ausgehen"),
        ))
        Box(Modifier.fillMaxWidth().padding(vertical = 9.dp).height(1.5.dp).background(look.s.line)); T(if (step.pace == Pace.FAST) "Zügig heißt: Einzelne Wörter gehen noch, kein Sprint." else "Richtig langsam: Du kannst dabei noch reden.", 16, line = 21)
    }
    if (!s.runDone(d.today)) Say3(Icons.Rounded.Lightbulb, week(place.step.coerceAtMost(s.run!!.steps.size - 1)) + " von ${s.run.steps.size}", place.why, look.plain())
    Pair2 {
        Box(Modifier.weight(1f)) { Kachel(look.card(if (d.readiness?.light == Light.RED) Rose else Sun), Icons.Rounded.Favorite, "Erholung", d.recovery ?: "–", when (d.readiness?.light) { Light.GREEN -> "Heute passt es"; Light.YELLOW -> "Heute ganz ruhig"; Light.RED -> "Heute lieber gehen"; null -> "noch keine Werte" }, onClick = { acts.classic("recovery") }) }
        Box(Modifier.weight(1f)) { Kachel(look.plain(), if (s.voice) Icons.Rounded.RecordVoiceOver else Icons.AutoMirrored.Rounded.VolumeOff, "Ansagen", if (s.voice) "Stimme" else "Nur Vibration", if (s.voice) "auch mit Musik" else "tippen für Stimme", onClick = { acts.trainer.change(s.copy(voice = !s.voice), false) }) }
    }
}

/** Müde oder krank: Die App schlägt vor, den Lauf zu verschieben. Laufen darf man trotzdem. */
@Composable
private fun Tired(d: Dash, acts: Acts, item: PlanItem?) {
    val look = LocalMind.current; val ill = d.illness != null
    if (!ill && d.readiness?.light != Light.RED || item?.date != d.today) return
    val to = (1L..4L).map { d.today.plusDays(it) }.firstOrNull { d.plan.sport(it) == null } ?: return
    MindCard(Icons.Rounded.Favorite, if (ill) "Deine Werte sehen nach einem Infekt aus" else "Deine Erholung ist niedrig", look.card(Rose)) {
        T(if (ill) "Mit einem Infekt bitte nicht laufen. Der Plan wartet." else "Heute reichen 20 bis 30 Minuten lockeres Gehen.", 16, weight = FontWeight.Medium, line = 21, modifier = Modifier.padding(top = 3.dp))
        TileButton("Auf ${d.whenText(to).let { if (it == "Morgen") "morgen" else it }} verschieben", Icons.Rounded.Event, look.s.accent, look.s.onAccent, Modifier.fillMaxWidth().padding(top = 10.dp)) { acts.plan(d.plan.move(item.id, to)); acts.trainer.change(d.trainer.keepFree(d.today, true, d.today), false) }
    }
}

@Composable
private fun Rows(l: List<Triple<Color, String, String>>) {
    val f = LocalDensity.current.fontScale.coerceIn(1f, 1.35f)
    l.forEach { (c, a, b) -> Row(Modifier.fillMaxWidth().heightIn(min = 36.dp).padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(13.dp).height(24.dp).clip(RoundedCornerShape(6.dp)).background(c)); T(a, 17, weight = FontWeight.Bold, lines = 1, modifier = Modifier.padding(start = 10.dp).width((92 * f).dp)); T(b, 16.5, weight = FontWeight.Medium, line = 21, modifier = Modifier.weight(1f))
    } }
}

private fun SetKind.color(drill: Boolean = this == SetKind.DRILL) = when { drill -> Lavender; this == SetKind.STEADY || this == SetKind.FAST -> Deep; else -> Aqua }

@Composable
private fun ColumnScope.SwimToday(d: Dash, acts: Acts, go: () -> Unit, onGoal: () -> Unit) {
    val s = d.trainer; val look = LocalMind.current; val p = s.nextSwim(d.today); val item = d.swimItem(); val place = s.swimPlace(d.today)
    if (s.swimDone(d.today)) Say3(Icons.Rounded.EmojiEvents, "Ziel geschafft!", "${s.swim!!.title}. Such dir dein nächstes Ziel aus.", look.card(Sun), onClick = onGoal)
    val seen = d.watched("schwimmen")
    if (seen != null && s.swims.none { it.date == d.today }) Say3(Icons.Rounded.Watch, "Deine Uhr war mit im Wasser", "${seen.swumMeters(s.pool)?.let { SwimPlan.m(it.roundToInt()) + " in " } ?: ""}${seen.minutes} min. Sag kurz, wie es war.", look.card(Mint)) { acts.open("swimdone") }
    WaterCard("kraul", if (item?.date == d.today) "Heute ist dein Schwimmtag" else "${d.whenText(item?.date)}, dein nächstes Mal", SwimPlan.m(p.meters), "${p.meters / s.pool} Bahnen, etwa ${p.minutes(swimPace(d.trainings, d.trainer.pool))} min", go)
    MindCard(Icons.Rounded.FormatListNumbered, "So läuft es ab", look.plain()) {
        Rows(p.sets.map { x -> Triple(if (look.s.dark && x.kind.color() == Aqua) Aqua.copy(alpha = .5f) else x.kind.color(), x.size, (x.drill?.let { "Technik: ${it.label}" } ?: x.kind.text) + if (x.reps > 1) ", je ${x.pause} s Pause" else "") })
    }
    Pair2 {
        Box(Modifier.weight(1f)) { Kachel(look.card(Sun), Icons.AutoMirrored.Rounded.StickyNote2, "Mitnehmen", "Merkzettel", "groß für den Rand", big = 27, onClick = { acts.open("swimcard") }) }
        Box(Modifier.weight(1f)) { Kachel(look.card(Lavender), Icons.Rounded.Gesture, "Technik heute", p.drill.label, "kurz ansehen", big = 27, onClick = { acts.open("swimdrill:${p.drill.name}") }) }
    }
    if (!s.swimDone(d.today)) Say3(Icons.Rounded.Lightbulb, week(place.step.coerceAtMost(s.swim!!.size - 1)) + " von ${s.swim.size}", place.why, look.plain())
}

/** Karte mit Wasser und der Figur darin. */
@Composable
private fun WaterCard(film: String, label: String, value: String, sub: String, onClick: (() -> Unit)? = null, icon: ImageVector = Icons.Rounded.Pool, big: Int = 48) {
    val look = LocalMind.current
    Column(Modifier.fillMaxWidth().tile(look.card(Aqua), 26, label, onClick)) {
        Column(Modifier.padding(start = 15.dp, end = 15.dp, top = 11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Ic(icon, 19, modifier = Modifier.padding(end = 6.dp)); T(label, 15, lines = 1) }
            Big(value, big, weight = FontWeight.Bold); if (sub.isNotEmpty()) T(sub, 17, weight = FontWeight.Bold, lines = 2, line = 21)
        }
        Swimmer(film, Modifier.fillMaxWidth().aspectRatio(610f / 208f))
    }
}

/** Die Figur im Wasser: Alles unter der Wellenlinie schimmert blau. */
@Composable
private fun Swimmer(film: String, modifier: Modifier) = Box(modifier) {
    Loop(film, if (film == "beine" || film == "seite") 900 else 2700, Modifier.fillMaxWidth().aspectRatio(610f / 224f).padding(horizontal = 6.dp), blend = true)
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { val t0 = withFrameMillis { it }; while (true) t = (withFrameMillis { it } - t0) % 6000 / 6000f }
    val c = if (LocalMind.current.s.dark) Color(0xFF1B6FA8) else Color(0xFF5AA7EE)
    Canvas(Modifier.fillMaxSize()) {
        listOf(0f to .38f, .5f to .30f).forEach { (o, a) ->
            val p = Path().apply { moveTo(0f, size.height); val n = 40
                for (i in 0..n) { val x = i / n.toFloat(); lineTo(x * size.width, size.height * (.36f + .035f * sin((2 * x + t + o) * 2 * PI).toFloat())) }
                lineTo(size.width, size.height); close() }
            drawPath(p, c.copy(alpha = a + .12f))
        }
    }
}

// ---------- Plan ----------

private fun paint(sport: String) = when (sport) { TrainerWeek.RUN, "laufband" -> Mint; TrainerWeek.SWIM -> Aqua; "gym" -> Lavender; else -> Sun }

/** Mo bis So für alle Sportarten; ein Tag lässt sich antippen und ändern. */
@Composable
private fun WeekCard(d: Dash, acts: Acts) {
    val look = LocalMind.current; val s = d.trainer
    var next by rememberSaveable { mutableIntStateOf(0) }
    var pick by rememberSaveable { mutableStateOf<String?>(null) }
    val known = remember(d.trainings, d.today) { knownDays(d.trainings, d.today) }
    val mon = TrainerWeek.monday(d.today).plusWeeks(next.toLong())
    val runs = TrainerWeek.open(d.plan, TrainerWeek.RUN, d.today); val swims = TrainerWeek.open(d.plan, TrainerWeek.SWIM, d.today)
    val runSteps = s.runAhead(d.today, runs.size); val swimPlans = s.swimAhead(d.today, swims.size)
    MindCard(null, "", look.plain()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Ic(Icons.Rounded.CalendarViewWeek, 19, modifier = Modifier.padding(end = 6.dp)); T(if (next == 0) "Diese Woche" else "Nächste Woche", 15, lines = 1, modifier = Modifier.weight(1f))
            if (next == 1) IconBox(Icons.Rounded.ChevronLeft, "Diese Woche", 40, 20, look.soft(), look.s.ink, 26) { next = 0; pick = null } else IconBox(Icons.Rounded.ChevronRight, "Nächste Woche", 40, 20, look.soft(), look.s.ink, 26) { next = 1; pick = null }
        }
        (0L..6L).map { mon.plusDays(it) }.forEach { day ->
            val item = d.plan.sport(day)?.takeIf { day >= d.today || it.done }; val did = d.trainings.filter { it.start.toLocalDate() == day && it.type != "Dehnen" }.maxByOrNull { it.minutes }
            val usual = known.usual[day.dayOfWeek]?.takeIf { day >= d.today && item == null && did == null && day !in s.off }
            val sport = did?.let { w -> de.healthbuddy.app.sport.SportCatalog.all.firstOrNull { it.name == w.type }?.key ?: "sonstiges" } ?: item?.sport ?: usual
            val name = when { did != null -> if (did.type == "Joggen") "Laufen" else did.type; sport == null -> "frei"; sport == TrainerWeek.RUN -> "Laufen"; else -> sportName(sport) }
            val info = when {
                did != null -> (if (sport == TrainerWeek.SWIM) did.swumMeters(s.pool) else null)?.let { SwimPlan.m(it.roundToInt()) } ?: "${did.minutes} min"
                usual != null -> "wie sonst"
                item == null -> ""
                item.done -> "geschafft"
                item.sport == TrainerWeek.RUN && s.run != null -> runSteps.getOrNull(runs.indexOf(item))?.size ?: "${item.minutes} min"
                item.sport == TrainerWeek.SWIM && s.swim != null -> swimPlans.getOrNull(swims.indexOf(item))?.let { SwimPlan.m(it.meters) } ?: "${item.minutes} min"
                else -> "${item.minutes} min"
            }
            val can = day >= d.today && did == null && item?.done != true
            Row(Modifier.fillMaxWidth().padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                T("${shortDay(day)} ${day.dayOfMonth}", 15.5, weight = if (day == d.today) FontWeight.Bold else FontWeight.Medium, lines = 1, modifier = Modifier.width((54 * LocalDensity.current.fontScale.coerceIn(1f, 1.4f)).dp))
                val c = sport?.let(::paint); val dark = look.s.dark
                Row(Modifier.weight(1f).heightIn(min = 38.dp).then(if (pick == day.toString()) Modifier.border(2.5.dp, look.s.accent, RoundedCornerShape(19.dp)) else Modifier).tile(if (c == null) look.soft() else if (dark) c.copy(alpha = .28f) else c, 19, "${longDay(day)} ändern", if (can) { { pick = if (pick == day.toString()) null else day.toString() } } else null).padding(horizontal = 13.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    sport?.let { Ic(if (did != null || item?.done == true) Icons.Rounded.CheckCircle else sportIcon(it), 20, modifier = Modifier.padding(end = 8.dp)) }
                    T(name, 16, weight = if (sport == null) FontWeight.Medium else FontWeight.Bold, lines = 1, modifier = Modifier.weight(1f)); if (info.isNotEmpty()) T(info, 15, lines = 1, modifier = Modifier.padding(start = 6.dp))
                }
            }
            if (pick == day.toString()) DayChoice(day, d, acts) { pick = null }
        }
        TileButton("Neu verteilen", Icons.Rounded.Autorenew, look.soft(), look.s.ink, Modifier.fillMaxWidth().padding(top = 10.dp)) { acts.trainer.change(s, true) }
    }
}

@Composable
private fun DayChoice(day: LocalDate, d: Dash, acts: Acts, done: () -> Unit) {
    val s = d.trainer; val now = d.plan.sport(day)
    val all = listOfNotNull(null, TrainerWeek.RUN, TrainerWeek.SWIM, "volleyball", "gym").let { listOf<String?>(null) + it }
    Chips(all, setOf(now?.sport), { k -> when (k) { null -> "frei"; TrainerWeek.RUN -> "Laufen"; else -> sportName(k) } }) { k ->
        val clean = now?.let { d.plan.remove(it.id) } ?: d.plan
        if (k == null) { acts.plan(clean); acts.trainer.change(s.keepFree(day, true, d.today), false) }
        else {
            val mine = k == TrainerWeek.RUN && s.run != null || k == TrainerWeek.SWIM && s.swim != null
            // Die Einheit kommt von ihrem alten Tag hierher, statt eine mehr zu werden
            val from = if (mine) TrainerWeek.open(clean, k, d.today).filter { it.source == TrainerWeek.MARK && TrainerWeek.monday(it.date) == TrainerWeek.monday(day) }.minByOrNull { kotlin.math.abs(it.date.toEpochDay() - day.toEpochDay()) } else null
            val base = from?.let { clean.remove(it.id) } ?: clean
            acts.plan(base.put(PlanItem(0, day, PlanKind.SPORT, meal = 0, source = if (mine) TrainerWeek.MARK else "", sport = k, minutes = if (k == "volleyball") 90 else if (k == "gym") 45 else 40, at = now?.at ?: (18 * 60))))
            acts.trainer.change(s.keepFree(day, false, d.today), false)
        }
        done()
    }
}

/** Balken je Stufe: geschafft, jetzt, was noch kommt. */
@Composable
private fun Course(run: Boolean, d: Dash) {
    val s = d.trainer; val look = LocalMind.current; val now = if (run) s.runPlace(d.today).step else s.swimPlace(d.today).step
    val v = if (run) s.run!!.steps.map { it.minutes } else (0 until s.swim!!.size).map { SwimPlan(s.swim, it, s.swimLevel, false, Drill.KICK).meters.toDouble() }
    MindCard(if (run) Icons.AutoMirrored.Rounded.DirectionsRun else Icons.Rounded.Pool, if (run) (if (s.run == RunGoal.FASTER) "Zügige Minuten je Stufe" else "Laufminuten je Lauf") + ", ${v.size} Stufen" else "Meter je Einheit, ${v.size} Stufen", look.card(if (run) Mint else Aqua)) {
        Row(Modifier.fillMaxWidth().height(142.tall()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) { v.forEachIndexed { i, x ->
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                T(if (run) "${x.roundToInt()}" else n1(x / 1000), if (v.size > 12) 11 else 13.5, weight = FontWeight.Bold, lines = 1, line = 16)
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) { Box(Modifier.fillMaxWidth().fillMaxHeight((x / v.max()).toFloat()).clip(RoundedCornerShape(7.dp)).background(if (i == now) look.s.accent else if (i < now) (if (look.s.dark) look.s.accent.copy(alpha = .5f) else if (run) Leaf else Deep) else if (look.s.dark) look.soft() else Color.White.copy(alpha = .75f))) }
                T("${i + 1}", if (v.size > 12) 11 else 13.5, lines = 1, line = 16, modifier = Modifier.padding(top = 2.dp))
            }
        } }
    }
}

@Composable
private fun RulesPage(acts: Acts) = LocalMind.current.let { look -> MindFrame("Plan passt sich an", WaterTint, acts.back) {
    Say3(Icons.Rounded.Favorite, "Erholung niedrig", "Heute locker gehen. Den Lauf verschiebst du mit einem Tipp.", look.plain())
    Say3(Icons.Rounded.LocalFireDepartment, "Es war hart", "Dieselbe Stufe kommt noch einmal, ohne Zeitdruck. Beim zweiten Mal wird es leichter.", look.card(Apricot))
    Say3(Icons.Rounded.EventBusy, "Eine Woche verpasst", "Eine Stufe leichter wieder einsteigen. Nichts verfällt.", look.plain())
    Say3(Icons.Rounded.SentimentVerySatisfied, "Es war leicht", "Eine Stufe weiter, aber nie zwei Sprünge hintereinander.", look.card(Mint))
    Say3(Icons.Rounded.Healing, "Etwas tut weh", "Laufen pausiert, bis es weg ist. Bleibt der Schmerz, bitte ärztlich klären.", look.card(Rose))
    T("Feste Regeln, keine KI. Deine Antworten nach dem Training und deine Erholung entscheiden.", 15.5, weight = FontWeight.Medium, line = 21, modifier = Modifier.padding(horizontal = 6.dp))
} }

// ---------- Fortschritt ----------

@Composable
private fun Sticks(v: List<Double>, label: String, color: Color) = Row(Modifier.fillMaxWidth().height(86.dp).padding(top = 8.dp).semantics { contentDescription = label }, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom) {
    v.forEachIndexed { i, x -> Box(Modifier.weight(1f).fillMaxHeight((x / v.max().coerceAtLeast(1.0)).toFloat().coerceIn(.05f, 1f)).clip(RoundedCornerShape(7.dp)).background(if (i == v.lastIndex) LocalMind.current.s.ink else color)) }
    repeat((6 - v.size).coerceAtLeast(0)) { Box(Modifier.weight(1f)) }
}

@Composable
private fun ColumnScope.RunWay(d: Dash, acts: Acts) {
    val s = d.trainer; val look = LocalMind.current; val l = s.runs; val soft = if (look.s.dark) look.s.sport.copy(alpha = .5f) else Color.White.copy(alpha = .7f)
    if (l.isEmpty()) { Say3(Icons.AutoMirrored.Rounded.TrendingUp, "Hier wächst dein Fortschritt", "Nach dem ersten Lauf siehst du deine Laufminuten, danach jeden Lauf im Vergleich.", look.card(Lavender)); return }
    val min = l.map { it.ran / 60_000.0 }
    MindCard(Icons.Rounded.Timer, "Laufminuten je Lauf", look.card(Lavender)) { Big("${min.last().roundToInt()} min", 40, weight = FontWeight.Bold); T(if (min.size > 1) "zuletzt, am Anfang waren es ${min.first().roundToInt()}" else "dein Startwert", 16, weight = FontWeight.Medium, lines = 1); Sticks(min.takeLast(14), "Laufminuten der letzten Läufe", soft) }
    Pair2 {
        Box(Modifier.weight(1f)) { Kachel(look.card(Mint), Icons.AutoMirrored.Rounded.DirectionsRun, "Läufe", "${l.size}", if (l.size == 1) "mit dem Trainer" else "seit ${dayMonth(l.first().date)}") }
        Box(Modifier.weight(1f)) { Kachel(look.plain(), Icons.Rounded.AllInclusive, "Zusammen", "${min.sum().roundToInt()} min", "gelaufen") }
    }
    s.run?.let { g -> val i = s.runPlace(d.today).step; g.steps.getOrNull(i + 1)?.let { n -> Say3(Icons.Rounded.Flag, "Als Nächstes: ${n.size}", "${n.text}. ${g.steps.size - i} Stufen bis „${g.title}“.", look.card(Sun)) } }
    d.trainings.filter { it.type == "Joggen" || it.type == "Laufband" }.maxByOrNull { it.start }?.let { w -> Say3(Icons.Rounded.Watch, "Letzter Lauf von der Uhr", w.facts(), look.plain()) { acts.session(w) } }
}

@Composable
private fun ColumnScope.SwimWay(d: Dash, acts: Acts) {
    val look = LocalMind.current; val all = d.trainings.filter { it.type == "Schwimmen" }.sortedBy { it.start }; val far = all.mapNotNull { it.swumMeters(d.trainer.pool) }; val soft = if (look.s.dark) look.s.sport.copy(alpha = .5f) else Color.White.copy(alpha = .7f)
    val own = d.trainer.swims.map { it.meters.toDouble() }; val v = far.ifEmpty { own }
    if (v.isEmpty()) { Say3(Icons.AutoMirrored.Rounded.TrendingUp, "Hier wächst dein Fortschritt", "Nach dem ersten Mal siehst du deine Strecke, danach jedes Mal im Vergleich.", look.card(Lavender)); return }
    MindCard(Icons.Rounded.Straighten, "Strecke je Mal", look.card(Lavender)) { Big(SwimPlan.m(v.last().roundToInt()), 40, weight = FontWeight.Bold); T(if (v.size > 1) "zuletzt, am Anfang waren es ${SwimPlan.m(v.first().roundToInt())}" else "dein Startwert", 16, weight = FontWeight.Medium, lines = 1); Sticks(v.takeLast(14), "Strecke der letzten Male", soft) }
    Pair2 {
        Box(Modifier.weight(1f)) { Kachel(look.card(Aqua), Icons.Rounded.Pool, "In 12 Wochen", "${maxOf(all.size, own.size)}-mal", "geschwommen") }
        Box(Modifier.weight(1f)) { Kachel(look.plain(), Icons.Rounded.Speed, "Je 100 m", swimPace(d.trainings, d.trainer.pool)?.let { de.healthbuddy.app.analysis.TrainingStats.ms(it) } ?: "–", "mit Pausen") }
    }
    all.lastOrNull()?.let { w -> Say3(Icons.Rounded.Waves, "Letztes Mal ansehen", w.facts(), look.plain()) { acts.session(w) } }
}

// ---------- Uhr ----------

@Composable
private fun ColumnScope.WatchWays(run: Boolean, acts: Acts) {
    val look = LocalMind.current
    Say3(Icons.Rounded.Headphones, if (run) "Handy führt, Uhr misst" else "Merkzettel führt, Uhr misst", if (run) "Die Stimme kommt vom Handy. Auf der Uhr startest du nur „Laufen“, damit Puls und Strecke dabei sind. Gezählt wird der Lauf einmal." else "Auf der Uhr startest du nur „Schwimmen“. Strecke und Zeit kommen danach von selbst hierher.", look.card(Sun), strong = true)
    Say3(Icons.Rounded.EditNote, "In Zepp nachbauen", "Die App zeigt dir die Schritte zum Abtippen. Danach sagt dir die Uhr jeden Wechsel an.", look.plain()) { acts.open("trainerwatch:${if (run) "run" else "swim"}") }
    Say3(Icons.Rounded.Sync, "Automatisch schicken", "Geht noch nicht. Der Plan würde dafür bei einem fremden Dienst (Intervals.icu) liegen, das testen wir erst mit deiner Uhr.", look.plain())
}

@Composable
private fun CopyPage(run: Boolean, d: Dash, acts: Acts) {
    val look = LocalMind.current; val s = d.trainer
    val rows = if (run) s.nextRun(d.today).let { r -> listOfNotNull("Aufwärmen" to "${r.warm} min", if (r.reps > 1) "Wiederholen" to "${r.reps}-mal" else null, "Training" to RunStep.dur(r.work) + " ${r.pace.doing}", if (r.reps > 1) "Erholung" to RunStep.dur(r.rest) + " ${r.between.doing}" else null, "Abkühlen" to "5 min") }
        else s.nextSwim(d.today).sets.map { (it.drill?.let { x -> "Technik ${x.label}" } ?: it.kind.word.replaceFirstChar { c -> c.uppercase() }) to it.size + if (it.pause > 0 && it.reps > 1) ", ${it.pause} s Pause" else "" }
    MindFrame("In Zepp nachbauen", View.WATCH.tint, acts.back) {
        MindCard(Icons.Rounded.FormatListNumbered, "So geht es", look.plain()) { listOf("Zepp-App öffnen und deine Uhr antippen", "Nach „Trainingsvorlage“ suchen, je nach Version heißt es etwas anders", "Neue Vorlage für ${if (run) "Laufen" else "Schwimmen"} anlegen", "Die Schritte unten eintippen und mit der Uhr abgleichen").forEachIndexed { i, t -> Numbered(i + 1, t, Rose) } }
        MindCard(if (run) Icons.AutoMirrored.Rounded.DirectionsRun else Icons.Rounded.Pool, "Das tippst du ein", look.card(if (run) Mint else Aqua)) { rows.forEach { (a, b) -> Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) { T(a, 17, weight = FontWeight.Medium, modifier = Modifier.weight(1f), lines = 1); T(b, 18, weight = FontWeight.Bold, lines = 1) } } }
        T("Nicht jede Uhr nimmt Vorlagen für jede Sportart an. Klappt es nicht, führt dich ${if (run) "das Handy" else "der Merkzettel"} genauso gut.", 15.5, weight = FontWeight.Medium, line = 21, modifier = Modifier.padding(horizontal = 6.dp))
    }
}

@Composable
private fun Numbered(n: Int, text: String, color: Color) = Row(Modifier.fillMaxWidth().padding(top = 9.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(32.tall()).clip(CircleShape).background(color), contentAlignment = Alignment.Center) { T("$n", 16.5, Color(0xFF1A1530), FontWeight.Bold) }; T(text, 16.5, weight = FontWeight.Medium, line = 21, modifier = Modifier.padding(start = 12.dp).weight(1f))
}

// ---------- Unterwegs ----------

@Composable
private fun RunPage(d: Dash, acts: Acts) {
    val r = RunLive.run
    // solange der Lauf läuft, kommt die Zeit aus dem Dienst; ohne ihn zählt die Seite selbst
    LaunchedEffect(r?.start, r?.over, r?.clock?.on) { if (r != null && !r.over && r.clock.on) while (true) { withFrameMillis { }; RunLive.tick() } }
    if (r == null) { MindFrame("Lauftrainer", Area.SPORT.tint, acts.back, bottom = { MainButton("Lauf starten", Icons.Rounded.PlayArrow) { acts.trainer.start() } }) { Say3(Icons.AutoMirrored.Rounded.DirectionsRun, "Gleich geht es los", "Steck das Handy ein. Stimme und Vibration sagen dir jeden Wechsel.", LocalMind.current.card(Mint)) }; return }
    if (r.over) RunDone(r, d, acts) else RunNow(r, d, acts)
}

@Composable
internal fun RunNow(r: LiveRun, d: Dash, acts: Acts) {
    val look = LocalMind.current; val c = r.clock; val p = r.plan; val leg = p.at(c.ms) ?: return
    var ask by rememberSaveable { mutableStateOf(false) }
    val left = clock2(leg.to - c.ms); val word = if (c.on) leg.pace.word else "Pause"; val hint = if (c.on) p.hint(leg) else "Tippe auf Start, dann geht es weiter."
    Awake(c.on)
    val tint = if (leg.pace.run) Color(0xFFBDEFD1) else Color(0xFFD5E8FF)
    val quiet = { val v = !RunLive.voice; RunLive.voice = v; acts.trainer.change(d.trainer.copy(voice = v), false) }
    MindFrame(p.title(leg), tint, { ask = !ask }, place = "lauf", buttons = {
        MindButton(if (RunLive.voice) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff, if (RunLive.voice) "Ansage ausschalten" else "Ansage einschalten", quiet)
    }, wheel = if (look.s.dark) { bg -> Box(Modifier.fillMaxWidth().background(bg).padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 14.dp)) { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        IconBox(Icons.Rounded.SkipPrevious, "Zurück", 78, 24, look.s.soft, look.s.ink, 32) { RunLive.back() }
        Box(Modifier.weight(1f).height(78.dp).tile(look.s.accent, 24, if (c.on) "Pause" else "Weiter") { RunLive.toggle() }, contentAlignment = Alignment.Center) { Ic(if (c.on) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 42, look.s.onAccent, label = if (c.on) "Pause" else "Weiter") }
        IconBox(Icons.Rounded.SkipNext, "Weiter zum nächsten Abschnitt", 78, 24, look.s.soft, look.s.ink, 32) { RunLive.skip() }
    } } } else { bg -> RunWheel(leg.pace.run, (c.ms - leg.from) / leg.ms.toFloat(), left, p.then(leg), c.on, bg) { RunLive.toggle() } }) {
        if (ask) Row(Modifier.fillMaxWidth().tile(look.plain(), 26).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            T("Lauf beenden?", 16, weight = FontWeight.Bold, modifier = Modifier.weight(1f)); TileButton("Nein", null, look.soft(), look.s.ink) { ask = false }; TileButton("Beenden", null, look.s.accent, look.s.onAccent) { RunLive.end() }
        }
        Track(p, c.ms, 17)
        if (look.s.dark) {
            val (run, walk) = runColors(); val col = if (leg.pace.run) run else walk
            Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) { Box(Modifier.size(300.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize().padding(14.dp)) { val w = 26.dp.toPx(); drawArc(look.s.card, 0f, 360f, false, style = Stroke(w)); drawArc(col, -90f, 360f * ((leg.to - c.ms) / leg.ms.toFloat()), false, style = Stroke(w, cap = StrokeCap.Round)) }
                Column(Modifier.width(200.dp), horizontalAlignment = Alignment.CenterHorizontally) { T(word, 25, col, FontWeight.Bold, lines = 1); Big(left, 78, weight = FontWeight.Bold, align = TextAlign.Center); T(p.then(leg), 17, look.s.mute, FontWeight.Medium, lines = 1) }
            } }
            Pair2 { Box(Modifier.weight(1f)) { Kachel(look.plain(), Icons.Rounded.Timer, "Zeit", clock2(c.active)) }; Box(Modifier.weight(1f)) { Kachel(look.plain(), Icons.Rounded.Flag, "Noch", clock2(p.total - c.ms)) } }
            MindCard(null, "") { T(hint, 18, weight = FontWeight.Medium) }
        } else {
            Box(Modifier.fillMaxWidth()) {
                val h = (LocalConfiguration.current.screenHeightDp - 470).coerceIn(190, 420)
                Column(Modifier.fillMaxWidth()) {
                    Big(word, 54, weight = FontWeight.Bold); T(hint, 20, weight = FontWeight.Medium, line = 26, modifier = Modifier.fillMaxWidth(.5f))
                    Box(Modifier.height(maxOf(20, h - 110 - ((LocalDensity.current.fontScale - 1) * 120).toInt()).dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { MindButton(Icons.Rounded.SkipPrevious, "Zurück") { RunLive.back() }; MindButton(Icons.Rounded.SkipNext, "Weiter zum nächsten Abschnitt") { RunLive.skip() } }
                }
                Loop(if (leg.pace.run) "lauf" else "gehen", if (leg.pace == Pace.FAST) 620 else if (leg.pace.run) 720 else 1080, Modifier.align(Alignment.BottomEnd).height(h.dp).aspectRatio(344f / 424f), on = c.on)
            }
        }
    }
}

/** 72.000 ms: „1:12“ */
private fun clock2(ms: Long): String { val s = (ms + 999) / 1000; return "%d:%02d".format(s / 60, s % 60) }

/** Große Scheibe: Der dunkle Teil ist geschafft, in der Mitte steht die Zeit bis zum Wechsel. */
@Composable
private fun RunWheel(run: Boolean, share: Float, left: String, then: String, on: Boolean, ground: Color, onHub: () -> Unit) {
    val w = LocalRad.current.wheel; val full = if (run) Leaf else Color(0xFF2F7FD0); val past = if (run) Forest else Color(0xFF1D5796)
    BoxWithConstraints(Modifier.fillMaxWidth().height(w.height.dp).background(ground)) {
        val cx = maxWidth / 2; val cy = w.cy.dp
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(cx.toPx(), cy.toPx()); val r = w.outer.dp.toPx(); val box = Size(2 * r, 2 * r); val o = Offset(c.x - r, c.y - r)
            drawArc(full, 180f, 180f, true, o, box); drawArc(past, 180f, 180f * share.coerceIn(0f, 1f), true, o, box)
            // Unter der Mitte geht jede Seite in ihrer Farbe weiter
            val y = c.y - 1; drawRect(if (share > .02f) past else full, Offset(o.x, y), Size(r, size.height - y)); drawRect(if (share > .98f) past else full, Offset(c.x, y), Size(r, size.height - y))
            drawCircle(ground, w.inner.dp.toPx(), c); drawCircle(w.ink, w.hub.dp.toPx(), c)
        }
        Column(Modifier.offset(cx - 120.dp, cy - (w.outer - 22).dp).width(240.dp).height((w.outer - w.inner - 26).dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Big(left, 62, Color.White, FontWeight.Bold, align = TextAlign.Center); T(then, 17, Color.White, FontWeight.Bold, lines = 1)
        }
        Box(Modifier.offset(cx - w.hub.dp, cy - w.hub.dp).size((w.hub * 2).dp).tile(Color.Transparent, w.hub, if (on) "Pause" else "Weiter", onHub).padding(bottom = 46.dp), contentAlignment = Alignment.Center) { Ic(if (on) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 46, Color.White, label = if (on) "Pause" else "Weiter") }
    }
}

private const val WORTH_IT = 60_000L

@Composable
internal fun RunDone(r: LiveRun, d: Dash, acts: Acts) {
    val look = LocalMind.current; val s = d.trainer; val counts = r.clock.active >= WORTH_IT
    LaunchedEffect(r.start) { if (counts) acts.trainer.ran(r) }
    val log = s.runs.firstOrNull { it.start == r.start }
    val leave = { RunLive.clear(); acts.back() }
    BackHandler { leave() }
    val watch = watchOfRun(d.trainings, r.start, r.clock.active)
    MindFrame(if (r.clock.enough) "Geschafft" else "Bis hierhin", Area.SPORT.tint, leave, bottom = { MainButton("Fertig") { leave() } }) {
        Box(Modifier.fillMaxWidth().tile(look.card(Mint), 26)) {
            Loop("lauf", 720, Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 10.dp).height(128.dp).aspectRatio(344f / 424f))
            Column(Modifier.padding(start = 15.dp, end = 15.dp, top = 11.dp, bottom = 13.dp)) {
                Column(Modifier.padding(end = 110.dp).heightIn(min = 112.dp)) {
                    T(if (r.clock.enough) "Einheit geschafft" else "Auch ein Teil zählt", 15, lines = 1); Big("${(r.clock.ran / 60_000.0).roundToInt()} min", 48, weight = FontWeight.Bold)
                    T("gelaufen" + (watch?.avgHr?.let { ", Puls $it von der Uhr" } ?: ""), 16.5, weight = FontWeight.Medium, lines = 2, line = 21)
                }
                val v = s.runs.map { it.ran / 60_000.0 }.takeLast(10); if (v.size > 1) Sticks(v, "Deine letzten Läufe", if (look.s.dark) look.s.sport.copy(alpha = .5f) else Color.White.copy(alpha = .65f))
                if (counts) T("Als Training eingetragen. War die Uhr dabei, zählt es trotzdem nur einmal.", 14.5, weight = FontWeight.Medium, line = 19, modifier = Modifier.padding(top = 7.dp))
            }
        }
        if (log != null) {
            fun put(f: Feel? = log.feel, p: Pain? = log.pain) = acts.trainer.change(s.ran(log.copy(feel = f, pain = p)), true)
            MindCard(Icons.Rounded.SentimentSatisfied, "Wie war es?", look.plain()) { Picks { Feels { f -> Pick(f.label, log.feel == f, f.icon) { put(f = f); acts.noteTraining((d.notes.on(log.start, "Joggen") ?: TrainingNote(log.start, "Joggen")).copy(feel = f)) } } } }
            MindCard(Icons.Rounded.Healing, "Tut etwas weh?", look.plain()) { Picks { Pain.entries.forEach { p -> Pick(p.label, log.pain == p) { put(p = p) } } }
                if (log.pain == Pain.YES) T("Dann pausiert das Laufen. Bleibt der Schmerz, bitte ärztlich klären.", 15.5, weight = FontWeight.Medium, line = 20, modifier = Modifier.padding(top = 9.dp)) }
            if (!s.hurt) { val next = s.nextRun(d.today); val item = TrainerWeek.open(d.plan, TrainerWeek.RUN, d.today).firstOrNull { it.date > d.today }
                MindCard(Icons.Rounded.Event, "Dein nächster Lauf", look.card(Sun), onClick = { leave(); acts.open("run:PLAN") }) { Big((item?.let { d.whenText(it.date) + ", " } ?: "") + next.size, 27, weight = FontWeight.Bold); T(s.runPlace(d.today).why, 16, weight = FontWeight.Medium, line = 21) } }
        } else if (!counts) Say3(Icons.Rounded.Lightbulb, "Zu kurz zum Eintragen", "Unter einer Minute zählt nicht als Lauf.", look.plain())
        Say3(Icons.Rounded.Air, "Kurz dehnen?", "Nach dem Sport, etwa sechs Minuten.", look.plain()) { leave(); acts.open("stretch:AFTER") }
    }
}

@Composable private fun Feels(one: @Composable (Feel) -> Unit) = Feel.entries.forEach { one(it) }
private val Feel.icon get() = when (this) { Feel.EASY -> Icons.Rounded.SentimentVerySatisfied; Feel.GOOD -> Icons.Rounded.SentimentSatisfied; Feel.HARD -> Icons.Rounded.LocalFireDepartment }

// ---------- Schwimmen: Merkzettel, Technik, danach ----------

private fun cardText(p: SwimPlan, pool: Int) = "Schwimmen, ${SwimPlan.m(p.meters)}\n" + p.sets.joinToString("\n") { "${it.size} ${it.label} (${it.lanes(pool)}${if (it.reps > 1) ", ${it.pause} s Pause" else ""})" } + "\n\nZum Merken: ${p.words}"
/** Groß und schwarz auf weiß, damit es in einer Folie am Beckenrand lesbar bleibt. */
private fun cardHtml(p: SwimPlan, pool: Int) = "<html><head><meta charset='utf-8'><style>body{font-family:sans-serif;margin:24px}h1{font-size:30px;margin:0 0 12px}div{border:3px solid #000;border-radius:18px;padding:10px 18px;margin:0 0 12px;overflow:hidden}b{font-size:54px}span{font-size:26px;float:right;text-align:right;margin-top:8px}p{font-size:28px;margin:0}</style></head><body><h1>${SwimPlan.m(p.meters)}, ${pool}-m-Becken</h1>" +
    p.sets.joinToString("") { "<div><span>${it.lanes(pool)}${if (it.reps > 1) "<br>${it.pause} s Pause" else ""}</span><b>${it.size.removeSuffix(" m")}</b><p>${it.label}</p></div>" } + "<p>${p.words}</p></body></html>"

@Composable
private fun SwimCard(d: Dash, acts: Acts) {
    val s = d.trainer; val p = s.nextSwim(d.today); val look = LocalMind.current
    Awake(true)
    MindFrame("Merkzettel", WaterTint, acts.back, buttons = {
        MindButton(Icons.Rounded.Print, "Drucken") { acts.trainer.print("Schwimmen ${p.meters} m", cardHtml(p, s.pool)) }
        MindButton(Icons.Rounded.Share, "Teilen") { acts.share(cardText(p, s.pool)) }
    }, bottom = { MainButton("Fertig geschwommen") { acts.back(); acts.open("swimdone") } }) {
        p.sets.forEach { x -> val c = x.kind.color()
            Row(Modifier.fillMaxWidth().heightIn(min = 104.dp).tile(if (look.s.dark) c.copy(alpha = .3f) else c, 26, x.label, x.drill?.let { { acts.open("swimdrill:${it.name}") } }).padding(horizontal = 18.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Big(x.size.removeSuffix(" m"), 50, weight = FontWeight.Bold); T(x.label, 23, weight = FontWeight.Medium, lines = 1) }
                T(x.lanes(s.pool) + if (x.reps > 1) "\n${x.pause} s Pause" else "", 19, weight = FontWeight.Bold, align = TextAlign.End, line = 25)
            }
        }
        MindCard(Icons.Rounded.Psychology, "Zum Merken", look.plain()) { T(p.words, 25, weight = FontWeight.Bold, line = 31, modifier = Modifier.padding(top = 3.dp)) }
        Pool(d, acts)
    }
}

private val Drill.icon get() = when (this) { Drill.KICK -> Icons.Rounded.Waves; Drill.BREATH -> Icons.Rounded.Air; Drill.CATCH_UP -> Icons.Rounded.Gesture; Drill.SIDE -> Icons.Rounded.Straighten; Drill.COUNT -> Icons.Rounded.Numbers }

@Composable
private fun DrillPage(first: Drill, acts: Acts) {
    var at by rememberSaveable { mutableStateOf(first) }
    val look = LocalMind.current; val colors = listOf(Apricot, Sun, Lavender, Mint, Rose)
    MindFrame("Technik: ${at.label}", View.WAY.tint, acts.back, place = at,
        wheel = look.wheel?.let { w -> { bg -> Wheel(Drill.entries.map { Spoke(it.label, it.icon, colors[it.ordinal]) }, at.ordinal, { at = Drill.entries[it] }, Icons.Rounded.Check, "Fertig", acts.back, look = w, ground = bg) } },
        bottom = { MainButton("Verstanden") { acts.back() } }) {
        if (look.wheel == null) Chips(Drill.entries, setOf(at), { it.label }) { at = it }
        WaterCard(at.film, "Kraul", at.title, "", big = 29)
        MindCard(Icons.Rounded.FormatListNumbered, "So geht es", look.plain()) { at.steps.forEachIndexed { i, t -> Numbered(i + 1, t, Lavender) } }
        Say3(Icons.Rounded.ThumbUp, "Wofür?", at.why, look.card(Mint))
    }
}

@Composable
private fun SwimDonePage(d: Dash, acts: Acts) {
    val look = LocalMind.current; val s = d.trainer; val watch = d.watched("schwimmen")
    val old = remember { s.swims.lastOrNull { it.date == d.today } }
    // Die Einheit so festhalten, wie sie vor dem Speichern war
    val plan = remember { s.nextSwim(d.today) }
    val at by rememberSaveable { mutableLongStateOf(old?.start ?: System.currentTimeMillis()) }
    var part by rememberSaveable { mutableStateOf(old?.part ?: Part.ALL) }
    var feel by rememberSaveable { mutableStateOf(old?.feel) }
    var byWatch by rememberSaveable { mutableStateOf(true) }
    val planned = old?.meters ?: plan.meters
    val meters = watch?.swumMeters(s.pool)?.roundToInt() ?: if (old != null && part == old.part) planned else when (part) { Part.ALL -> planned; Part.MOST -> (planned * .85 / 50).roundToInt() * 50; Part.LESS -> (planned * .5 / 50).roundToInt() * 50 }
    val log = SwimLog(at, old?.goal ?: s.swim ?: SwimGoal.KM1, old?.step ?: plan.step, meters, old?.extra ?: plan.extra, part, feel)
    val next = s.swam(log); val np = next.nextSwim(d.today)
    val save = {
        if (watch == null && old == null && !byWatch) acts.trainer.swam(meters, (plan.minutes(swimPace(d.trainings, d.trainer.pool)) * meters / plan.meters.toDouble()).roundToInt().coerceAtLeast(5))
        else d.plan.sport(d.today)?.takeIf { it.sport == TrainerWeek.SWIM && !it.done }?.let { acts.plan(d.plan.done(it.id)) }
        if (watch != null && feel != null) acts.noteTraining((d.notes.on(watch.startMs, watch.type) ?: TrainingNote(watch.startMs, watch.type)).copy(feel = feel))
        acts.trainer.change(next, true); acts.back()
    }
    MindFrame("Geschafft", Area.SPORT.tint, acts.back, bottom = { MainButton("Speichern", onClick = save) }) {
        WaterCard("kraul", if (watch != null) "Von deiner Uhr" else "Nach deinem Plan", SwimPlan.m(meters), watch?.let { "${it.minutes} min" } ?: "${meters / s.pool} Bahnen", icon = if (watch != null) Icons.Rounded.Watch else Icons.Rounded.Pool)
        MindCard(Icons.Rounded.Checklist, "Wie viel vom Plan?", look.plain()) { Picks { Part.entries.forEach { p -> Pick(p.label, part == p) { part = p } } } }
        MindCard(Icons.Rounded.SentimentSatisfied, "Wie war es?", look.plain()) { Picks { Feels { f -> Pick(f.label, feel == f, f.icon) { feel = f } } } }
        if (watch == null && old == null) MindCard(Icons.Rounded.Watch, "War deine Uhr dabei?", look.plain()) { Picks { Pick("ja, sie schickt es", byWatch) { byWatch = true }; Pick("nein, eintragen", !byWatch) { byWatch = false } } }
        MindCard(Icons.Rounded.Event, "Nächstes Mal", look.card(Sun)) { Big(SwimPlan.m(np.meters), 31, weight = FontWeight.Bold); T("${np.main.size} ${np.main.label}. ${next.swimPlace(d.today).why}", 16, weight = FontWeight.Medium, line = 21) }
    }
}

// ---------- Die Figur in Bewegung ----------

private fun openLoop(c: Context, name: String): Film? = runCatching { Film(c.assets.open("trainer/$name.film").use { it.readBytes() }, true, 40) }.getOrNull()

/** Eine Bewegung in Dauerschleife, eine Runde in [ms]. [blend]: zwischen zwei Bildern überblenden, gut bei langsamen Bewegungen. */
@Composable
internal fun Loop(name: String, ms: Int, modifier: Modifier = Modifier, on: Boolean = true, blend: Boolean = false) {
    val c = LocalContext.current
    val film = remember(name) { openLoop(c, name) } ?: return
    var at by remember(name) { mutableFloatStateOf(0f) }
    LaunchedEffect(film) { withContext(Dispatchers.Default) { repeat(film.size) { film.load(it) } } }
    LaunchedEffect(film, on, ms) { if (on) { var last = withFrameMillis { it }; while (true) { val t = withFrameMillis { it }; at = (at + (t - last).coerceIn(0, 100) * film.size / ms.toFloat()) % film.size; last = t } } }
    val i = at.toInt().coerceIn(0, film.size - 1)
    val last = remember(film) { arrayOfNulls<androidx.compose.ui.graphics.ImageBitmap>(1) }
    // Noch nicht entpackt: das vorige Bild stehen lassen, nur das allererste sofort laden
    val a = film.cached(i) ?: last[0] ?: film.load(i) ?: return
    last[0] = a
    val b = if (blend) film.cached((i + 1) % film.size) else null; val f = if (b == null) 0f else at - i
    Canvas(modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        val s = minOf(size.width / a.width, size.height / a.height); val w = a.width * s; val h = a.height * s
        val o = IntOffset(((size.width - w) / 2).roundToInt(), (size.height - h).roundToInt()); val z = IntSize(w.roundToInt(), h.roundToInt())
        drawImage(a, dstOffset = o, dstSize = z, alpha = 1 - f)
        if (b != null && f > 0f) drawImage(b, dstOffset = o, dstSize = z, alpha = f, blendMode = BlendMode.Plus)
    }
}

/** Standbild für Kacheln, ohne laufende Uhr. */
@Composable
private fun Still(name: String, modifier: Modifier) {
    val c = LocalContext.current
    val img = remember(name) { openLoop(c, name)?.load(if (name == "lauf") 3 else 20) } ?: return
    androidx.compose.foundation.Image(img, null, modifier, contentScale = androidx.compose.ui.layout.ContentScale.Fit)
}

// ---------- Einstiege ----------

/** Wert und Zeile darunter für Kacheln und Streifen. */
private fun Dash.trainerLine(run: Boolean): Pair<String, String> {
    val s = trainer
    if (run) { if (s.run == null) return "Starten" to "vom Gehen zum Laufen"; if (s.hurt) return "Pause" to "bis nichts mehr weh tut"; return s.nextRun(today).size to whenText(runItem()?.date) }
    if (s.swim == null) return "Starten" to "Plan und Merkzettel"
    return SwimPlan.m(s.nextSwim(today).meters) to whenText(swimItem()?.date)
}

/** Mitten im Satz klein, aber Wochentage und andere Hauptwörter bleiben groß. */
private fun inside(s: String) = if (s.substringBefore(' ') in setOf("Heute", "Morgen", "Wann")) s.replaceFirstChar { it.lowercase() } else s

internal fun trainerNext(d: Dash, run: Boolean) = d.trainerLine(run).let { (a, b) -> "Als Nächstes: $a, ${inside(b)}. Tippe für den ganzen Plan." }

@Composable
internal fun TrainerTile(run: Boolean, wide: Boolean, tall: Boolean, d: Dash, acts: Acts, c: Color) {
    val (value, sub) = d.trainerLine(run); val name = if (run) "Lauftrainer" else "Schwimmtrainer"; val open = { acts.open(if (run) "run" else "swim") }
    val end: (@Composable androidx.compose.foundation.layout.BoxScope.() -> Unit)? = if (run && wide) { { Still("lauf", Modifier.align(Alignment.CenterEnd).padding(end = 14.dp, top = 6.dp, bottom = 4.dp).fillMaxHeight(if (tall) .8f else 1f)) } } else if (run && tall) { { Still("lauf", Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).height(98.dp)) } }
        else if (!run && (wide || tall)) { { Still("kraul", Modifier.align(if (tall) Alignment.BottomCenter else Alignment.CenterEnd).padding(8.dp).then(if (tall) Modifier.fillMaxWidth() else Modifier.width(170.dp))) } } else null
    Kachel(c, if (run) Icons.AutoMirrored.Rounded.DirectionsRun else Icons.Rounded.Pool, name, value, sub, big = if (wide) 31 else 27, end = end, onClick = open)
}

/** Zwei Streifen auf der Sportseite der Designs ohne Kacheln. */
@Composable
internal fun TrainerStrips(s: Skin, d: Dash, acts: Acts) = listOf(true, false).forEach { run ->
    val (value, sub) = d.trainerLine(run); val c = if (run) Mint else Sky
    Row(Modifier.fillMaxWidth().heightIn(min = 68.dp).tile(s.box(c), s.radius, if (run) "Lauftrainer" else "Schwimmtrainer") { acts.open(if (run) "run" else "swim") }.padding(horizontal = 15.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Ic(if (run) Icons.AutoMirrored.Rounded.DirectionsRun else Icons.Rounded.Pool, 32, s.sign(c))
        Column(Modifier.weight(1f).padding(start = 12.dp)) { T(if (run) "Lauftrainer" else "Schwimmtrainer", 20, s.ink, FontWeight.Bold, lines = 1); T("$value, ${inside(sub)}".removePrefix("Starten, "), 15, s.ink, FontWeight.Medium, lines = 1) }
        Ic(Icons.Rounded.ChevronRight, 28, s.ink)
    }
}
