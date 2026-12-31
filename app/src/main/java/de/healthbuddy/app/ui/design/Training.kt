package de.healthbuddy.app.ui.design

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pool
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RemoveCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.analysis.Best
import de.healthbuddy.app.analysis.Feel
import de.healthbuddy.app.analysis.Light
import de.healthbuddy.app.analysis.Mood3
import de.healthbuddy.app.analysis.PlanType
import de.healthbuddy.app.analysis.Session
import de.healthbuddy.app.analysis.Shape
import de.healthbuddy.app.analysis.SwimStyle
import de.healthbuddy.app.analysis.TrainingKind
import de.healthbuddy.app.analysis.TrainingNote
import de.healthbuddy.app.analysis.TrainingNotes
import de.healthbuddy.app.analysis.TrainingStats
import de.healthbuddy.app.analysis.Versus
import de.healthbuddy.app.analysis.Workout
import de.healthbuddy.app.analysis.startMs
import de.healthbuddy.app.plan.PlanItem
import de.healthbuddy.app.plan.PlanKind
import de.healthbuddy.app.sport.SportCatalog
import de.healthbuddy.app.ui.AppDesign
import de.healthbuddy.app.ui.SportColors
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Die Seite eines Trainings heißt „training:<Beginn in Millisekunden>“. */
fun isTrainingPage(page: String) = page.startsWith("training:")
fun trainingPage(w: Workout) = "training:${w.startMs}"

/** Selbst angegebene Strecken gehen vor der Messung, auch in allen Listen. */
fun List<Workout>.noted(notes: TrainingNotes): List<Workout> = if (notes.list.isEmpty()) this else map { w -> notes.on(w.startMs, w.type)?.meters?.let { w.copy(distanceKm = it / 1000.0) } ?: w }

/** Die fünf Ansichten; [wheel]: Farbe im Drehrad. */
private enum class Look(val label: String, val icon: ImageVector, val color: Color, val tint: Color, val wheel: Color) {
    NOW("Training", Icons.Rounded.FitnessCenter, Mint, Color(0xFFDDF6E7), Color(0xFFFFC83D)),
    COURSE("Verlauf", Icons.Rounded.MonitorHeart, Sky, Color(0xFFE0F0FF), Color(0xFFA9C7F5)),
    PROGRESS("Fortschritt", Icons.AutoMirrored.Rounded.TrendingUp, Lavender, Color(0xFFEAE4FF), Color(0xFF9FD3C1)),
    NEXT("Nächstes", Icons.Rounded.Flag, Sun, Color(0xFFFFF4CF), Color(0xFFFF8A66)),
    BEST("Bestwerte", Icons.Rounded.EmojiEvents, Rose, Color(0xFFFFE6F0), Color(0xFFF7A8C4)),
}

private val GOOD = Color(0xFF1B7543)

/** Alles, was die Kacheln einer Trainingsseite brauchen. */
private class Tr(val s: TrainingStats, val d: Dash, val acts: Acts, val look: MindLook, val icon: ImageVector) {
    val w get() = s.w
    val name = if (w.type.length > 22) "Training" else w.type
    val noun = when (s.kind) { TrainingKind.SWIM -> "geschwommen"; TrainingKind.RIDE -> "gefahren"; TrainingKind.ROW -> "gerudert"; TrainingKind.RUN -> if (w.type == "Spazieren" || w.type == "Wandern") "gegangen" else "gelaufen"; else -> "dabei gewesen" }
    fun paint(v: Look) = look.card(if (look.design == AppDesign.DREHRAD) v.wheel else v.color)
    fun card(c: Color) = look.card(c)
    val plain get() = look.plain()
    val ink get() = look.s.ink
    val good get() = if (look.s.dark) look.s.accent else GOOD
    val line get() = if (look.s.dark) look.s.sport else Color(0xFF5B3FD0)
    fun day(x: LocalDate) = if (x == d.today) "heute" else if (x == d.today.minusDays(1)) "gestern" else dayMonth(x)
    fun tell(icon: String, title: String, text: String) = acts.explain(icon, title, text)
    fun note(change: (TrainingNote) -> TrainingNote) = acts.noteTraining(change((s.now.note ?: TrainingNote(w.startMs, w.type)).copy(start = w.startMs, type = w.type)))
}

/** Erste Ansicht; nur Vorschaubilder fangen woanders an. */
private val LocalStart = staticCompositionLocalOf { 0 to false }
@Composable internal fun TrainingStart(view: Int, info: Boolean, content: @Composable () -> Unit) = CompositionLocalProvider(LocalStart provides (view to info), content = content)

@Composable
internal fun TrainingPage(design: AppDesign, page: String, d: Dash, acts: Acts) = MindScope(design) {
    val look = LocalMind.current
    val ms = page.substringAfter(':').toLongOrNull() ?: 0L
    val w = remember(d.trainings, d.workouts, d.days, ms) { d.allSport.let { l -> l.firstOrNull { it.startMs == ms } ?: l.filter { abs(it.startMs - ms) < 10 * 60_000 }.minByOrNull { abs(it.startMs - ms) } } }
    if (w == null) {
        MindFrame("Training", Look.NOW.tint, acts.back) { MindCard(Icons.Rounded.Info, if (d.syncing) "Wird geladen" else "Nicht gefunden") { T(if (d.syncing) "Deine Trainings werden gerade gelesen." else "Dieses Training ist nicht mehr da oder liegt länger als 12 Wochen zurück.", 16, weight = FontWeight.Medium, modifier = Modifier.padding(top = 4.dp)) } }
        return@MindScope
    }
    val s = remember(d.allSport, d.notes, d.sport, w) { TrainingStats(w, d.allSport, d.notes, d.sport?.zones.orEmpty(), d.sport?.hrRest ?: 60, d.sport?.hrMax ?: 180, d.today) }
    val t = Tr(s, d, acts, look, workoutIcon(w.type))
    val start = LocalStart.current
    var at by rememberSaveable { mutableIntStateOf(start.first) }
    var info by rememberSaveable { mutableStateOf(start.second) }
    var edit by rememberSaveable { mutableStateOf(false) }
    var pick by rememberSaveable { mutableStateOf(false) }
    BackHandler(info) { info = false }
    val v = Look.entries[at]
    val coach = { acts.ask(question(t)); acts.open("coach") }
    val own = w.entry?.ownEntry == true
    val title = if (info) (if (own) "Deine Angaben" else "Von der Uhr") else t.name
    val data: @Composable ColumnScope.() -> Unit = { Data(t, own, onDistance = { info = false; at = 0; edit = true }, onStyle = { info = false; at = 0; pick = true }) }
    val view: @Composable ColumnScope.(Look) -> Unit = { x -> when (x) {
        Look.NOW -> Now(t, edit, { edit = it }, pick, { pick = it }); Look.COURSE -> Course(t); Look.PROGRESS -> Way(t); Look.NEXT -> Next(t); Look.BEST -> Bests(t)
    } }
    if (look.wheel != null) {
        val items = Look.entries.map { x -> Spoke(x.label, if (x == Look.NOW) t.icon else x.icon, if (design == AppDesign.DREHRAD) x.wheel else x.color, value = when (x) {
            Look.NOW -> s.now.meters?.takeIf { s.kind.distance }?.let(s::dist) ?: "${w.minutes} min"; Look.COURSE -> w.avgHr?.let { "Puls $it" } ?: ""; Look.PROGRESS -> s.now.kmh?.takeIf { s.kind.distance }?.let(s::pace) ?: ""; Look.NEXT -> "Mal"; Look.BEST -> ""
        }) }
        RadFrame(if (design == AppDesign.DREHRAD) look.s.bg else v.tint, "$at $info", head = { HeadTitle(title); if (!info) HeadButton(Icons.Rounded.MoreHoriz, "Welche Werte da sind") { info = true }; HeadButton(Icons.Rounded.Close, "Schließen") { if (info) info = false else acts.back() } },
            wheel = { bg -> Wheel(items, at, { at = it; info = false }, Icons.AutoMirrored.Rounded.Chat, "Coach zu diesem Training fragen", coach, look = LocalRad.current.wheel, ground = bg) }) { if (info) data() else view(v) }
    } else MindFrame(title, look.s.bg, { if (info) info = false else acts.back() }, place = "$info", buttons = {
        if (!info) { MindButton(Icons.AutoMirrored.Rounded.Chat, "Coach zu diesem Training fragen", coach); MindButton(Icons.Rounded.MoreHoriz, "Welche Werte da sind") { info = true } }
    }) {
        if (info) data() else listOf(Look.NOW, Look.PROGRESS, Look.NEXT, Look.COURSE, Look.BEST).forEachIndexed { i, x ->
            if (i > 0) T(if (x == Look.NEXT) "Nächstes Mal" else x.label, 20, weight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, top = 8.dp), lines = 1)
            view(x)
        }
    }
}

private fun question(t: Tr): String {
    val facts = listOfNotNull(t.s.now.meters?.takeIf { t.s.kind.distance }?.let(t.s::dist), "${t.w.minutes} min", t.w.avgHr?.let { "Puls im Schnitt $it" }, t.s.paceVs?.takeIf { it.dir != Mood3.SAME }?.let { "${it.text} als zuletzt" })
    return "Mein Training ${t.day(t.s.now.date)}: ${t.w.type}, ${facts.joinToString(", ")}. Wie war das, und was kann ich beim nächsten Mal verbessern?"
}

// ---------- Bausteine ----------

/** Kleine Kachel mit Zahl; ein Vergleich steht mit Pfeil darunter, grün nur auf weißem Grund. */
@Composable
private fun RowScope.Num(t: Tr, color: Color, icon: ImageVector, label: String, value: String, sub: String = "", vs: Versus? = null, big: Int = 31, onClick: () -> Unit) = Box(Modifier.weight(1f)) {
    val up = vs?.dir == Mood3.UP
    Kachel(color, icon, label, value, if (vs == null) sub else "", big = big, onClick = onClick, body = if (vs == null) null else { { T((if (up) "↑ " else "") + vs.text, 14.5, if (up && color == t.plain) t.good else t.ink, if (up) FontWeight.Bold else FontWeight.Medium, lines = if (LocalDensity.current.fontScale > 1.15f) 2 else 1, line = 18) } })
}

/** Zwei Kacheln je Reihe; eine einzelne bekommt die ganze Breite. */
@Composable
private fun Tiles(list: List<@Composable RowScope.() -> Unit>) = list.chunked(2).forEach { two -> Pair2 { two.forEach { it() } } }

/** Text in einer Karte, so hoch wie nötig. */
@Composable
private fun Say(icon: ImageVector, label: String, text: String, color: Color, onClick: (() -> Unit)? = null) = MindCard(icon, label, color, onClick = onClick) { T(text, 16, weight = FontWeight.Medium, line = 21, modifier = Modifier.padding(top = 4.dp)) }

/** Ein Balken je Training, das offene dunkel; ein Tipp öffnet das andere Training. */
@Composable
private fun ColumnScope.SessionBars(t: Tr, list: List<Pair<Session, Double>>, base: Color = t.ink.copy(alpha = .2f), modifier: Modifier = Modifier.weight(1f)) {
    val top = list.maxOf { it.second }.coerceAtLeast(1e-6)
    Row(modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom) {
        list.forEach { (s, v) -> val on = s === t.s.now
            Box(Modifier.weight(1f, fill = false).width(46.dp).fillMaxHeight().tile(Color.Transparent, 8, "Training vom ${dayMonth(s.date)}") { if (!on) t.acts.session(s.w) }, contentAlignment = Alignment.BottomCenter) {
                Box(Modifier.fillMaxWidth().fillMaxHeight((v / top).toFloat().coerceIn(.08f, 1f)).clip(RoundedCornerShape(8.dp)).background(if (on) t.ink else base))
            }
        }
    }
}

private val ZONE_NAMES = listOf("leicht", "locker", "zügig", "hart", "Maximum")

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ZoneBar(z: List<Int>, modifier: Modifier = Modifier) = Column(modifier) {
    Row(Modifier.fillMaxWidth().height(14.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) { z.forEachIndexed { i, n -> if (n > 0) Box(Modifier.weight(n.toFloat()).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(SportColors.Zones[i])) } }
    FlowRow(Modifier.padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) { z.forEachIndexed { i, n -> if (n > 0) Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(11.dp).clip(RoundedCornerShape(4.dp)).background(SportColors.Zones[i])); T("${ZONE_NAMES[i]} $n", 14.5, modifier = Modifier.padding(start = 5.dp), lines = 1)
    } } }
}

/** Zwei Hilfslinien mit Beschriftung rechts. */
private class Grid(val value: Double, val text: String)

/** Linie mit Fläche; ein Tipp wählt den nächsten Punkt. [dots]: jeden Punkt zeigen. */
@Composable
private fun Curve(v: List<Double>, grid: List<Grid>, color: Color, ink: Color, sel: Int?, dots: Boolean, label: String, modifier: Modifier, onSel: (Int) -> Unit) = Row(modifier.fillMaxWidth()) {
    val lo = minOf(v.min(), grid.minOfOrNull { it.value } ?: v.min()); val hi = maxOf(v.max(), grid.maxOfOrNull { it.value } ?: v.max()); val span = (hi - lo).coerceAtLeast(1e-6)
    Canvas(Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = label }.pointerInput(v) { detectTapGestures { p -> val pad = 7.dp.toPx(); onSel(((p.x - pad) / (size.width - 2 * pad) * (v.size - 1)).roundToInt().coerceIn(0, v.lastIndex)) } }) {
        val pad = 7.dp.toPx()
        val x = { i: Int -> pad + (size.width - 2 * pad) * i / (v.size - 1).coerceAtLeast(1) }; val y = { a: Double -> pad + ((hi - a) / span).toFloat() * (size.height - 2 * pad) }
        grid.forEach { g -> drawLine(ink.copy(alpha = .16f), Offset(0f, y(g.value)), Offset(size.width, y(g.value)), 1.2.dp.toPx()) }
        val line = Path().apply { v.forEachIndexed { i, a -> if (i == 0) moveTo(x(i), y(a)) else lineTo(x(i), y(a)) } }
        drawPath(Path().apply { addPath(line); lineTo(x(v.lastIndex), size.height); lineTo(x(0), size.height); close() }, color.copy(alpha = .17f))
        drawPath(line, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (dots) v.forEachIndexed { i, a -> drawCircle(Color.White, 5.dp.toPx(), Offset(x(i), y(a))); drawCircle(color, 3.4.dp.toPx(), Offset(x(i), y(a))) }
        (sel ?: if (dots) v.lastIndex else null)?.let { i -> drawCircle(Color.White, 7.5.dp.toPx(), Offset(x(i), y(v[i]))); drawCircle(if (ink == Color.White) color else ink, 5.8.dp.toPx(), Offset(x(i), y(v[i]))) }
    }
    if (grid.isNotEmpty()) Box(Modifier.fillMaxHeight().padding(start = 6.dp).width((40 * LocalDensity.current.fontScale.coerceIn(1f, 1.3f)).dp)) { grid.distinctBy { it.text }.forEach { g ->
        // auf Höhe der Linie
        Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.BiasAlignment(1f, ((hi - g.value) / span).toFloat() * 2 - 1)) { T(g.text, 13, ink.copy(alpha = .8f), lines = 1, line = 15) }
    } }
}

@Composable
private fun Under(vararg text: String) = Row(Modifier.fillMaxWidth().padding(top = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) { text.forEach { T(it, 13.5, lines = 1, line = 17) } }

@Composable
private fun Pill(text: String, icon: ImageVector?, on: Boolean, t: Tr, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Row(modifier.heightIn(min = 44.dp).tile(if (on) t.look.s.accent else t.look.soft(), 22, text, onClick).padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        val c = if (on) t.look.s.onAccent else t.ink
        icon?.let { Ic(it, 21, c, Modifier.padding(end = 6.dp)) }; T(text, 16, c, FontWeight.Bold, lines = 1)
    }

/** Trainingswochen als Kästchen: [need] übereinander, volle sind geschafft. */
@Composable
private fun ColumnScope.WeekBoxes(t: Tr, need: Int) = Row(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    t.s.weeks.forEach { (mon, n) -> Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) { (need downTo 1).forEach { k -> Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(7.dp)).background(if (n >= k) t.ink else t.ink.copy(alpha = .18f))) } }
        T("${TrainingStats.weekNumber(mon)}", 13, lines = 1, line = 16, modifier = Modifier.padding(top = 3.dp))
    } }
}

// ---------- 1 Training ----------

@Composable
private fun ColumnScope.Now(t: Tr, edit: Boolean, onEdit: (Boolean) -> Unit, pick: Boolean, onPick: (Boolean) -> Unit) {
    val s = t.s; val w = t.w; val k = s.kind; val narrow = LocalDensity.current.fontScale > 1.15f
    val end = w.start.plusMinutes(w.minutes.toLong())
    val span = "${t.day(s.now.date).replaceFirstChar { it.uppercase() }}, ${clock(w.start.toLocalTime())} bis ${clock(end.toLocalTime())}" + if (narrow) "" else " Uhr"
    val swim = k == TrainingKind.SWIM
    val hero = if (s.first) "Premiere!" else if (s.hasDistance) s.dist(s.now.meters!!) else "${w.minutes} min"
    // Strecke, wenn alle gezeigten Trainings eine haben, sonst Minuten
    val last = (s.before.takeLast(8) + s.now); val far = last.filter { it.meters != null }
    val bars = if (s.hasDistance && far.size >= 2) far.map { it to it.meters!! } else last.map { it to it.w.minutes.toDouble() }
    Pair2(2) { Kachel(
        t.paint(Look.NOW), Icons.Rounded.Schedule, span, hero, s.headline(t.d.strengthGoal), big = 46, subLines = 2,
        onClick = { t.tell("📏", t.name, "Verglichen wird mit deinen Trainings derselben Sportart aus den letzten 12 Wochen, so weit reicht das Lesen aus Health Connect.\n\nDie Balken sind deine letzten Male, der dunkle ist dieses. Ein Tipp auf einen Balken öffnet das Training.") },
        end = if (swim || narrow) null else { { Ic(t.icon, 56, t.ink.copy(alpha = .26f), Modifier.align(Alignment.TopEnd).padding(top = 28.dp, end = 20.dp)) } },
        sideW = (118 * LocalDensity.current.fontScale.coerceIn(1f, 1.25f)).toInt(),
        side = if (swim) { { Row(Modifier.padding(top = 24.dp).fillMaxWidth().heightIn(min = 42.dp).tile(if (t.look.s.dark) t.look.soft() else Color.White.copy(alpha = .55f), 21, "Schwimmstil wählen") { onPick(!pick) }.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            T(s.now.style?.label ?: "Stil?", 15.5, weight = FontWeight.Bold, lines = 1, modifier = Modifier.weight(1f, fill = false)); Ic(Icons.Rounded.ExpandMore, 20)
        } } } else null,
    ) {
        if (s.first) Row(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            listOf("1. Mal", "2.", "3.", "4.").forEachIndexed { i, x -> Box(Modifier.weight(1f).height(44.tall()).tile(if (i == 0) t.ink else t.ink.copy(alpha = .13f), 14), contentAlignment = Alignment.Center) { T(x, 16, if (i > 0) t.ink else if (t.look.s.dark) t.look.s.bg else Color.White, FontWeight.Bold, lines = 1) } }
        }
        else if (k == TrainingKind.GYM) WeekBoxes(t, 2)
        else if (k == TrainingKind.GAME && s.zoneMinutes.sum() > 0) Column(Modifier.weight(1f), verticalArrangement = Arrangement.Bottom) { ZoneBar(s.zoneMinutes, Modifier.fillMaxWidth().tile(if (t.look.s.dark) t.look.s.soft else Color.White.copy(alpha = .8f), 18).padding(horizontal = 12.dp, vertical = 10.dp)) }
        else SessionBars(t, bars)
    } }
    if (swim && pick) MindCard(Icons.Rounded.Waves, "Wie bist du geschwommen?", t.plain) {
        Chips(SwimStyle.entries, setOfNotNull(s.now.style), { it.label }) { x -> t.note { n -> n.copy(style = if (n.style == x) null else x) }; onPick(false) }
        T("Verglichen wird dann nur mit Trainings im selben Stil.", 14.5, weight = FontWeight.Medium, modifier = Modifier.padding(top = 8.dp))
    }
    if (k.distance && (s.now.meters == null || edit)) Distance(t) { onEdit(false) }
    val tiles = buildList<@Composable RowScope.() -> Unit> {
        s.now.kmh?.takeIf { k.distance }?.let { v -> add { Num(t, t.plain, Icons.Rounded.Speed, if (s.paceUnit.isEmpty()) "Tempo" else "Tempo ${s.paceUnit}", s.pace(v), if (s.paceUnit.isEmpty()) "${TrainingStats.ms(3600 / v)} min je km" else "dein Startwert", s.paceVs?.takeIf { it.dir != Mood3.SAME || s.paceUnit.isNotEmpty() }) {
            t.tell("⏱️", "Tempo", "${s.dist(s.now.meters!!)} in ${w.minutes} min, Pausen zählen mit." + (if (k.per == 0) "\n\nDas sind ${TrainingStats.ms(3600 / v)} min je Kilometer." else "") + (s.paceVs?.let { "\n\nIm Vergleich zu deinen letzten Malen: ${it.text}." } ?: ""))
        } } }
        if (k == TrainingKind.GAME) s.hard(w)?.let { h -> add { Num(t, t.plain, Icons.Rounded.Bolt, if (LocalDensity.current.fontScale > 1.15f) "Richtig Gas" else "Richtig Gas gegeben", "$h min", "zügig oder härter", s.hardVs) { t.tell("⚡", "Richtig Gas gegeben", "Minuten mit Puls ab ${s.zones[2].fromBpm}. Das ist ab 70 % deiner Pulsreserve, also zwischen Ruhepuls ${s.hrRest} und Höchstpuls ${s.hrMax}.") } } }
        if (k == TrainingKind.GYM) add { Num(t, t.plain, Icons.Rounded.CalendarMonth, "Kraft-Wochen", "${s.weeks.count { it.second >= 2 }} von 8", "mit zwei Trainings") { t.tell("🏋️", "Kraft-Wochen", "In so vielen der letzten 8 Wochen warst du an mindestens zwei Tagen beim Krafttraining. Die laufende Woche zählt mit.") } }
        else if (s.hasDistance || s.first) add { Num(t, t.plain, Icons.Rounded.Timer, "Dauer", "${w.minutes} min", "dein Startwert", s.minutesVs) { t.tell("⏲️", "Dauer", "Vom Start bis zum Ende, mit Pausen." + (s.minutesVs?.let { "\n\nIm Vergleich zu deinen letzten Malen: ${it.text}." } ?: "")) } }
        if (s.first && s.hasDistance) add { Num(t, t.plain, Icons.Rounded.Straighten, "Strecke", s.dist(s.now.meters!!), "dein Startwert") { onEdit(true) } }
        w.kcal?.takeIf { !t.d.simple }?.let { c -> add { Num(t, t.card(Apricot), Icons.Rounded.LocalFireDepartment, "Verbrauch", "${n0(c.toDouble())} kcal", if (w.kcalEstimated) "geschätzt" else "${(c.toDouble() / w.minutes).roundToInt()} je Minute") { t.tell("🔥", "Verbrauch", if (w.kcalEstimated) "Die Uhr hat für dieses Training keine brauchbaren Kalorien geschickt. Der Wert ist aus Sportart, Dauer, Strecke und deinem Gewicht geschätzt." else "Aktive Kalorien, also ohne das, was dein Körper in Ruhe verbraucht.") } } }
        w.avgHr?.let { p -> add { Num(t, t.card(Rose), Icons.Rounded.Favorite, "Puls", "$p", "höchstens ${w.maxHr}") { t.tell("❤️", "Puls", "Im Schnitt $p, höchstens ${w.maxHr}." + if (swim) "\n\nUnter Wasser misst das Handgelenk oft ungenau. Deinen Fortschritt berechnet die App deshalb aus Tempo und Strecke." else "") } } }
        w.recoveryDrop1Min?.takeIf { it > 0 && !swim }?.let { r -> add { Num(t, t.plain, Icons.Rounded.MonitorHeart, "Erholung", "−$r", "Schläge nach 1 Minute") { t.tell("💓", "Erholung", "So viel ist dein Puls in der ersten Minute nach dem Ende gesunken. Mehr als 12 gilt als normal. Mit mehr Fitness sinkt er meist schneller.") } } }
    }
    Tiles(tiles)
    s.samePulse?.let { p -> val up = p.change >= .2; Pair2 { Kachel(t.paint(Look.PROGRESS), Icons.AutoMirrored.Rounded.TrendingUp, "Tempo bei Puls ${s.refHr}", "${signed(p.change)} km/h", if (up) "↑ klares Zeichen für Ausdauer" else if (p.change > -.2) "gleich geblieben" else "gerade etwas ruhiger", onClick = { t.tell("🫀", "Tempo bei gleichem Puls", samePulseText(t)) }, end = { if (!narrow) Spark(p.points.map { it.second }, t.line, Modifier.align(Alignment.CenterEnd).padding(end = 20.dp).size(110.dp, 40.dp)) }) } }
    if (k == TrainingKind.GAME && s.loads.size >= 2) Loads(t)
    if (k == TrainingKind.GYM) Dashed(t)
    if (s.first) Say(Icons.AutoMirrored.Rounded.TrendingUp, "So geht es weiter", "Ab dem 2. Mal siehst du den Vergleich, ab dem 4. Mal deinen Fortschritt.", t.paint(Look.PROGRESS))
    MindCard(Icons.Rounded.SentimentVerySatisfied, "Wie war es?", t.plain) {
        Row(Modifier.fillMaxWidth().padding(top = 9.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { Feel.entries.forEach { f ->
            Pill(f.label, when (f) { Feel.EASY -> Icons.Rounded.SentimentVerySatisfied; Feel.GOOD -> Icons.Rounded.SentimentSatisfied; Feel.HARD -> Icons.Rounded.LocalFireDepartment }, s.now.note?.feel == f, t, Modifier.weight(1f)) { t.note { n -> n.copy(feel = if (n.feel == f) null else f) } }
        } }
    }
}

private fun samePulseText(t: Tr): String { val p = t.s.samePulse!!
    return "Wie schnell du bei Puls ${t.s.refHr} unterwegs bist: ${n1(p.before)} km/h am Anfang, ${n1(p.now)} km/h zuletzt. Verglichen wird das erste mit dem letzten Drittel deiner Trainings.\n\nBei gleicher Anstrengung schneller zu sein heißt, Herz und Muskeln arbeiten sparsamer."
}

@Composable
private fun Loads(t: Tr) { val vs = t.s.loadVs
    Pair2 { Kachel(t.plain, Icons.Rounded.Bolt, "Belastung im Vergleich", onClick = { t.tell("📊", "Belastung", "Minuten mal Pulszone: Eine harte Minute zählt mehr als eine lockere. Verglichen wird mit den letzten Malen.") }, sideW = (150 * LocalDensity.current.fontScale.coerceIn(1f, 1.2f)).toInt(), side = {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            T(when (vs) { Mood3.UP -> "höher als sonst"; Mood3.DOWN -> "lockerer als sonst"; else -> "wie sonst" }, 19, weight = FontWeight.Bold, lines = 1, align = TextAlign.End)
            T(when (vs) { Mood3.UP -> "morgen lieber locker"; Mood3.DOWN -> "gut zum Erholen"; else -> "passt so" }, 14.5, weight = FontWeight.Medium, lines = 1, align = TextAlign.End)
        }
    }, end = { Column(Modifier.align(Alignment.BottomStart).padding(start = 15.dp, bottom = 11.dp).fillMaxWidth(.5f).fillMaxHeight(.52f)) { SessionBars(t, t.s.loads, if (t.look.s.dark) t.look.s.sport.copy(alpha = .55f) else Mint) } }) }
}

@Composable
private fun Dashed(t: Tr) = Column(Modifier.fillMaxWidth().drawBehind { drawRoundRect(t.ink.copy(alpha = .4f), cornerRadius = CornerRadius(26.dp.toPx()), style = Stroke(1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx())))) }.padding(horizontal = 15.dp, vertical = 12.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) { Ic(Icons.Rounded.FitnessCenter, 19); T("Übungen und Gewichte", 15, modifier = Modifier.padding(start = 6.dp), lines = 1) }
    T("Kommen mit dem Gym-Tracker: deine Sätze und die Kraftkurve je Übung.", 16, weight = FontWeight.Medium, line = 21, modifier = Modifier.padding(top = 4.dp))
}

/** Strecke eintragen: Bahnen beim Schwimmen, sonst Kilometer; antippen, um eine Zahl zu tippen. */
@Composable
private fun Distance(t: Tr, done: () -> Unit) {
    val s = t.s; val swim = s.kind == TrainingKind.SWIM && t.w.type != "Freiwasser"
    var pool by rememberSaveable { mutableIntStateOf(s.now.note?.pool ?: s.all.mapNotNull { it.note?.pool }.lastOrNull() ?: 25) }
    val start = s.now.meters ?: s.before.mapNotNull { it.meters }.lastOrNull() ?: when (s.kind) { TrainingKind.SWIM -> 1000.0; TrainingKind.RIDE -> 10_000.0; TrainingKind.ROW -> 3000.0; else -> 3000.0 }
    var m by rememberSaveable { mutableIntStateOf(start.roundToInt().let { if (swim) (it.toDouble() / pool).roundToInt() * pool else it }) }
    var typed by rememberSaveable { mutableStateOf<String?>(null) }
    val step = if (swim) pool * 2 else if (s.kind == TrainingKind.RIDE) 500 else 100
    fun read() { typed?.replace(',', '.')?.toDoubleOrNull()?.let { x -> m = (if (swim) x * pool else if (s.kind == TrainingKind.SWIM) x else x * 1000).roundToInt().coerceIn(25, 300_000) }; typed = null }
    MindCard(Icons.Rounded.Straighten, "Wie weit bist du ${t.noun}?", t.paint(Look.NEXT)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBox(Icons.Rounded.Remove, "Weniger", 56, 28, if (t.look.s.dark) t.look.s.soft else Color.White, t.ink, 26) { read(); m = (m - step).coerceAtLeast(if (swim) pool else 100) }
            Column(Modifier.weight(1f).padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (typed != null) Line(typed!!, { typed = it.take(6) }, if (swim) "Bahnen" else if (s.kind == TrainingKind.SWIM) "Meter" else "Kilometer", t.ink, t.ink.copy(alpha = .6f), 30, Modifier.fillMaxWidth().padding(horizontal = 12.dp), ImeAction.Done, number = true) { read() }
                else Big(if (swim) "${m / pool} Bahnen" else if (s.kind == TrainingKind.SWIM) "${n0(m.toDouble())} m" else "${n1(m / 1000.0)} km", 38, weight = FontWeight.Bold, align = TextAlign.Center, modifier = Modifier.fillMaxWidth().tile(Color.Transparent, 12, "Zahl eintippen") { typed = "" })
                if (swim) T("zu $pool m, also ${n0(m.toDouble())} m", 15, weight = FontWeight.Medium, lines = 1, modifier = Modifier.tile(Color.Transparent, 10, "Beckenlänge wechseln") { read(); val n = m / pool; pool = if (pool == 25) 50 else 25; m = n * pool }.padding(horizontal = 8.dp, vertical = 5.dp))
                else T("Zahl antippen zum Eintippen", 14.5, weight = FontWeight.Medium, lines = 1)
            }
            IconBox(Icons.Rounded.Add, "Mehr", 56, 28, if (t.look.s.dark) t.look.s.soft else Color.White, t.ink, 26) { read(); m = (m + step).coerceAtMost(300_000) }
        }
        TileButton("Speichern und Tempo sehen", null, t.look.s.accent, t.look.s.onAccent, Modifier.fillMaxWidth().padding(top = 8.dp)) { read(); t.note { it.copy(meters = m, pool = if (swim) pool else null) }; done() }
        if (s.now.note?.meters != null) T("Angabe löschen", 15, weight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp).tile(Color.Transparent, 12, "Angabe löschen") { t.note { it.copy(meters = null, pool = null) }; done() }.padding(horizontal = 12.dp, vertical = 8.dp))
    }
}

// ---------- 2 Verlauf ----------

@Composable
private fun ColumnScope.Course(t: Tr) {
    val s = t.s; val h = t.w.hrPerMin
    if (h.size >= 3) {
        var sel by remember(t.w) { mutableStateOf<Int?>(null) }
        val lo = h.min(); val hi = h.max(); val mid = ((lo + hi) / 2 / 10) * 10
        MindCard(Icons.Rounded.MonitorHeart, "Puls", t.plain) {
            Big(sel?.let { "${h[it]}" } ?: "${t.w.avgHr} im Schnitt", 31, weight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
            T(sel?.let { "nach ${it + 1} Minuten" } ?: s.pulseNote ?: "höchstens $hi", 15, weight = FontWeight.Medium, lines = 1)
            Curve(h.map { it.toDouble() }, listOf(mid - 20, mid + 20).filter { it in lo..hi }.ifEmpty { listOf(mid) }.map { Grid(it.toDouble(), "$it") }, if (t.look.s.dark) t.look.s.sport else Color(0xFF2B86E0), t.ink, sel, false, "Pulsverlauf", Modifier.height(130.dp).padding(top = 8.dp)) { sel = if (sel == it) null else it }
            Under("0 min", "${t.w.minutes / 3}", "${t.w.minutes * 2 / 3}", "${t.w.minutes}")
        }
        if (s.zoneMinutes.sum() > 0) MindCard(Icons.Rounded.Bolt, "Anstrengung in Minuten", t.plain, onClick = { t.tell("⚡", "Anstrengung", s.zones.mapIndexed { i, z -> "${ZONE_NAMES[i]}: " + if (i == 0) "bis ${z.toBpm}" else if (i == 4) "ab ${z.fromBpm}" else "${z.fromBpm} bis ${z.toBpm}" }.joinToString("\n") + "\n\nGerechnet aus deinem Ruhepuls ${s.hrRest} und Höchstpuls ${s.hrMax}.") }) { ZoneBar(s.zoneMinutes, Modifier.padding(top = 9.dp)) }
    } else Say(Icons.Rounded.MonitorHeart, "Puls", "Zu diesem Training hat keine Uhr einen Puls geschickt.", t.plain)
    if (s.splits.isNotEmpty()) {
        val avg = s.splits.average(); val far = if (s.splitMeters >= 1000) "${s.splitMeters / 1000} km" else "${s.splitMeters} m"
        MindCard(Icons.Rounded.FormatListNumbered, "Jede ${far}".replace("Jede 1 km", "Jeder Kilometer").replace("Jede 5 km", "Alle 5 km"), t.paint(Look.COURSE), onClick = { t.tell("🔢", "Zeit je Abschnitt", s.splits.mapIndexed { i, x -> "${i + 1}. ${TrainingStats.ms(x)}" }.joinToString("\n")) }) {
            Big(TrainingStats.ms(avg), 31, weight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
            T("im Schnitt" + (s.pauses?.let { ", Pausen zusammen ${TrainingStats.ms(it.toDouble())} min" } ?: ""), 15, weight = FontWeight.Medium, lines = 1)
            val lo = s.splits.min(); val range = (s.splits.max() - lo).coerceAtLeast(1.0)
            Row(Modifier.fillMaxWidth().height(70.dp).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) { s.splits.forEachIndexed { i, x ->
                Box(Modifier.weight(1f).fillMaxHeight((.45 + .55 * (1 - (x - lo) / range)).toFloat()).clip(RoundedCornerShape(6.dp)).background(if (i == s.splits.lastIndex) t.ink else t.ink.copy(alpha = .22f)))
            } }
            Under("Anfang ${TrainingStats.ms(s.splits.first())}", "hoch ist schnell", "Ende ${TrainingStats.ms(s.splits.last())}")
        }
    } else if (s.kind.distance) Say(Icons.Rounded.FormatListNumbered, if (s.kind == TrainingKind.SWIM) "Einzelne Bahnen" else "Runden", "Hat die Uhr nicht mitgeschickt. Sobald sie es tut, siehst du hier dein Tempo für jeden Abschnitt.", t.plain)
    if (s.kind == TrainingKind.SWIM && h.isNotEmpty()) Say(Icons.Rounded.Info, "Gut zu wissen", "Unter Wasser misst das Handgelenk den Puls oft ungenau. Deinen Fortschritt berechnet die App deshalb aus Tempo und Strecke.", t.card(Color(0xFFFFD3E5)))
}

// ---------- 3 Fortschritt ----------

@Composable
private fun ColumnScope.Way(t: Tr) {
    val s = t.s; val k = s.kind
    val p = s.paceProgress
    if (p != null) {
        var sel by remember(t.w) { mutableStateOf<Int?>(null) }
        val vs = s.paceDiff(p.before, p.now); val from = s.since(p.points.first().first); val pts = p.points.takeLast(14)
        MindCard(Icons.Rounded.Speed, (if (s.paceUnit.isEmpty()) "Tempo" else "Tempo ${s.paceUnit}") + (if (k == TrainingKind.SWIM) s.now.style?.let { ", ${it.label}" } ?: "" else ""), t.paint(Look.PROGRESS), onClick = { t.tell("📈", "Dein Tempo", "Verglichen wird der Schnitt deiner ersten mit dem deiner letzten Trainings (jeweils ein Drittel, mindestens zwei). So zählt nicht ein einzelner guter Tag.") }) {
            Big(sel?.let { s.pace(pts[it].second) } ?: vs.text, 31, weight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
            T(sel?.let { dayMonth(pts[it].first) } ?: "als $from: ${s.pace(p.before)} damals, ${s.pace(p.now)} jetzt".let { if (vs.dir == Mood3.SAME) "${s.pace(p.before)} $from, ${s.pace(p.now)} jetzt" else it }, 15, weight = FontWeight.Medium, lines = 2)
            val v = pts.map { it.second }
            Curve(v, listOf(v.max(), v.min()).map { Grid(it, s.pace(it).removeSuffix(" km/h")) }, t.line, t.ink, sel, true, "Tempo je Training", Modifier.height(120.dp).padding(top = 8.dp)) { sel = if (sel == it) null else it }
            Under(dayMonth(pts.first().first), "oben ist schneller", t.day(pts.last().first))
        }
    } else if (k.distance) {
        val n = s.paces.size
        Say(Icons.Rounded.Speed, "Tempo", if (s.now.meters == null) "Trag bei „Training“ die Strecke ein, dann rechnet die App dein Tempo aus." else "Ab dem 4. Mal mit Strecke siehst du hier, wie sich dein Tempo entwickelt. Bisher sind es $n.", t.paint(Look.PROGRESS))
    } else if (k == TrainingKind.GYM) Pair2(2) { Kachel(t.paint(Look.PROGRESS), Icons.Rounded.CalendarMonth, "Krafttage je Woche", "${s.weeks.count { it.second >= 2 }} von 8 Wochen", "mit mindestens zwei Krafttagen", big = 34, onClick = { t.tell("🏋️", "Krafttage je Woche", "Unten steht die Kalenderwoche. Zwei volle Kästchen heißen: zwei Tage mit Krafttraining.") }) { WeekBoxes(t, 2) } }
    else Pair2(2) { val n = s.weeks.count { it.second > 0 }; Kachel(t.paint(Look.PROGRESS), Icons.Rounded.CalendarMonth, "Regelmäßig dabei", "$n von 8 Wochen", "mit mindestens einem Mal ${t.name}", big = 34, onClick = { t.tell("📅", "Regelmäßig dabei", "Unten steht die Kalenderwoche. Volle Kästchen sind Tage mit ${t.name}.") }) { WeekBoxes(t, s.weeks.maxOf { it.second }.coerceIn(1, 3)) } }
    val tiles = buildList<@Composable RowScope.() -> Unit> {
        if (p != null) { val a = s.sampleTime(p.before); val b = s.sampleTime(p.now); add { Num(t, t.plain, Icons.Rounded.Timer, "${s.dist(s.sample)} dauern", TrainingStats.ms(b.toDouble()), "", when { a - b >= 15 -> Versus("${TrainingStats.ms((a - b).toDouble())} min gespart", Mood3.UP); b - a >= 15 -> Versus("${TrainingStats.ms((b - a).toDouble())} min länger", Mood3.DOWN); else -> Versus("wie am Anfang", Mood3.SAME) }) { t.tell("⏲️", "${s.dist(s.sample)}", "Gerechnet aus deinem Tempo, nicht gestoppt: am Anfang ${TrainingStats.ms(a.toDouble())}, zuletzt ${TrainingStats.ms(b.toDouble())}.") } } }
        val total = s.totalMeters?.takeIf { k.distance }
        add { Num(t, t.plain, Icons.Rounded.CalendarMonth, "In 12 Wochen", if (total != null) (if (total >= 1000) "${n1(total / 1000)} km" else s.dist(total)) else if (s.totalMinutes >= 120) "${hm(s.totalMinutes)} h" else "${s.totalMinutes} min", "${s.all.size}-mal ${t.noun}") { t.acts.open("trainings") } }
        s.recovery?.takeIf { k != TrainingKind.SWIM }?.let { r -> add { Num(t, t.plain, Icons.Rounded.MonitorHeart, "Erholung", "−${r.now.roundToInt()}", "Schläge nach 1 Minute", (r.change.roundToInt()).let { x -> if (abs(x) < 2) Versus("wie am Anfang", Mood3.SAME) else Versus("${abs(x)} ${if (x > 0) "mehr" else "weniger"} als am Anfang", if (x > 0) Mood3.UP else Mood3.DOWN) }) { t.tell("💓", "Erholung", "So stark sinkt dein Puls in der ersten Minute nach dem Training: ${r.before.roundToInt()} Schläge am Anfang, ${r.now.roundToInt()} zuletzt. Mehr ist besser.") } } }
        s.hardProgress?.takeIf { k == TrainingKind.GAME }?.let { r -> add { Num(t, t.plain, Icons.Rounded.Bolt, if (LocalDensity.current.fontScale > 1.15f) "Richtig Gas" else "Richtig Gas gegeben", "${r.now.roundToInt()} min", "zuletzt im Schnitt", r.change.roundToInt().let { x -> if (abs(x) < 3) Versus("wie am Anfang", Mood3.SAME) else Versus("${abs(x)} min ${if (x > 0) "mehr" else "weniger"} als am Anfang", if (x > 0) Mood3.UP else Mood3.DOWN) }) { t.tell("⚡", "Richtig Gas gegeben", "Minuten mit Puls ab ${s.zones[2].fromBpm}, je Training im Schnitt.") } } }
    }
    Tiles(tiles)
    s.samePulse?.let { q -> Pair2 { Kachel(t.plain, Icons.Rounded.Favorite, "Tempo bei Puls ${s.refHr}", "${n1(q.now)} km/h", if (q.change >= .2) "↑ ${n1(q.change)} km/h mehr als am Anfang" else if (q.change > -.2) "wie am Anfang" else "${n1(-q.change)} km/h ruhiger als am Anfang", onClick = { t.tell("🫀", "Tempo bei gleichem Puls", samePulseText(t)) }, end = { if (LocalDensity.current.fontScale <= 1.15f) Spark(q.points.map { it.second }, t.line, Modifier.align(Alignment.CenterEnd).padding(end = 20.dp).size(110.dp, 40.dp)) }) } }
    val far = s.all.filter { it.meters != null }.takeLast(12)
    if (k.distance && far.size >= 2) MindCard(Icons.Rounded.Straighten, "Strecke je Training", t.plain) {
        val c = s.distProgress?.change
        if (c != null) T(if (abs(c) < s.distProgress!!.before * .03) "gleich lang wie ${s.since(far.first().date)}" else "im Schnitt ${s.dist(abs(c))} ${if (c > 0) "mehr" else "weniger"} als ${s.since(s.distProgress!!.points.first().first)}", 15, if (c > 0) t.good else t.ink, FontWeight.Bold, lines = 2)
        Column(Modifier.height(64.dp)) { SessionBars(t, far.map { it to it.meters!! }, if (t.look.s.dark) t.look.s.sport.copy(alpha = .55f) else Lavender) }
    }
    if (!k.distance && k != TrainingKind.GYM && s.all.size >= 2) MindCard(Icons.Rounded.Timer, "Minuten je Training", t.plain) { Column(Modifier.height(72.dp)) { SessionBars(t, s.all.takeLast(12).map { it to it.w.minutes.toDouble() }, if (t.look.s.dark) t.look.s.sport.copy(alpha = .55f) else Lavender) } }
    s.milestone?.let { m -> Goalcard(t, "Nächster Meilenstein", m.title, m.text, m.share) { t.tell("🚩", "Nächster Meilenstein", "Die nächste runde ${if (k.distance) "Strecke" else "Zeit"} nach deinem Bestwert der letzten 12 Wochen.") } }
    if (k == TrainingKind.GYM) Dashed(t)
}

@Composable
private fun Goalcard(t: Tr, label: String, title: String, sub: String, share: Float, onClick: () -> Unit) = MindCard(Icons.Rounded.Flag, label, t.paint(Look.NEXT), onClick = onClick) {
    Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) { Big(title, 29, weight = FontWeight.Bold, modifier = Modifier.weight(1f)); T(sub, 15.5, modifier = Modifier.padding(start = 8.dp).weight(.8f), align = TextAlign.End, lines = 2) }
    RadGauge(share)
}

// ---------- 4 Nächstes Mal ----------

@Composable
private fun ColumnScope.Next(t: Tr) {
    val s = t.s; val d = t.d; val key = SportCatalog.all.firstOrNull { it.name == t.w.type }?.key ?: "sonstiges"
    val planned = d.plan.items.filter { it.kind == PlanKind.SPORT && it.sport == key && !it.done && it.date >= d.today && (it.date > d.today || s.all.last().date < d.today) }.minByOrNull { it.date }
    // Wer mit dem Trainer übt, bekommt nur einen Plan zu sehen
    val coach = if (key == "laufen" && d.trainer.run != null) "run" else if (key == "schwimmen" && d.trainer.swim != null) "swim" else null
    if (coach != null) Say(if (coach == "run") Icons.AutoMirrored.Rounded.DirectionsRun else Icons.Rounded.Pool, if (coach == "run") "Dein Lauftrainer" else "Dein Schwimmtrainer", trainerNext(d, coach == "run"), t.paint(Look.NEXT)) { t.acts.open(coach) }
    val busy = d.plan.items.filter { it.kind == PlanKind.SPORT && it.sport != key }.map { it.date }.toSet()
    val p = s.next(Shape(d.illness != null, d.readiness?.light == Light.RED, d.teen, d.strengthDone, d.strengthGoal, busy))
    if (coach == null) MindCard(Icons.Rounded.Flag, if (p.type == PlanType.REST) "Vorschlag" else "Vorschlag, ${p.size}", t.paint(Look.NEXT)) {
        Big(p.title, 31, weight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp, bottom = 4.dp))
        p.steps.forEach { (a, b) -> Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) { T(a, 16, weight = FontWeight.Bold, modifier = Modifier.width((92 * LocalDensity.current.fontScale.coerceIn(1f, 1.3f)).dp).padding(end = 6.dp), line = 20); T(b, 16, weight = FontWeight.Medium, modifier = Modifier.weight(1f), line = 20) } }
        if (planned != null) TileButton("Geplant für ${longDay(planned.date)}", Icons.Rounded.EventAvailable, t.look.soft(), t.ink, Modifier.fillMaxWidth().padding(top = 10.dp)) { t.acts.plan(d.plan.remove(planned.id)) }
        else if (p.type != PlanType.REST) TileButton("Für ${longDay(p.day)} planen", Icons.Rounded.Event, t.look.s.accent, t.look.s.onAccent, Modifier.fillMaxWidth().padding(top = 10.dp)) { t.acts.plan(d.plan.put(PlanItem(0, p.day, PlanKind.SPORT, meal = 0, sport = key, minutes = p.minutes, at = p.at))) }
        if (planned != null) T("${clock(planned.at)} Uhr, ${planned.minutes} min. Noch einmal tippen nimmt es zurück.", 14.5, weight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp))
    }
    if (coach == null) Say(Icons.Rounded.Lightbulb, "Warum genau das?", p.why, t.plain)
    Say(Icons.Rounded.ThumbUp, "Das läuft gut", s.good, t.paint(Look.NOW))
    Say(Icons.AutoMirrored.Rounded.TrendingUp, "Da geht noch was", s.more, t.plain)
    if (s.kind != TrainingKind.CALM) T("Bei Schmerzen oder Krankheit lieber pausieren.", 14.5, if (t.look.s.dark) t.look.s.mute else t.ink.copy(alpha = .75f), FontWeight.Medium, Modifier.padding(horizontal = 6.dp))
}

// ---------- 5 Bestwerte ----------

@Composable
private fun ColumnScope.Bests(t: Tr) {
    val s = t.s; val open = { b: Best -> if (b.session === s.now) t.tell("🏆", b.label, "Aus deinen Trainings der letzten 12 Wochen." + (b.beforeText?.let { "\n\nDavor: $it am ${dayMonth(b.before!!.date)}." } ?: "")) else t.acts.session(b.session.w) }
    val list = listOfNotNull(s.bestDistance, s.bestPace, s.bestLoad, s.bestTime, s.bestDrop?.takeIf { s.kind != TrainingKind.SWIM })
    // Oben steht ein Bestwert von diesem Training, sonst der wichtigste
    val top = list.firstOrNull { it.session === s.now && it.before != null } ?: list.first()
    val fresh = top.session === s.now && !s.first
    Pair2(2) { Kachel(t.paint(Look.BEST), Icons.Rounded.EmojiEvents, if (fresh && top.beforeText != top.value) "Neu seit ${t.day(top.session.date).let { if (it == "heute" || it == "gestern") it else "dem $it" }}" else if (s.first) "Dein Startwert" else if (top.session === s.now) "Bestwert von diesem Training" else "Bestwert vom ${dayMonth(top.session.date)}", top.value, top.label + if (top.label.startsWith("Bestes Tempo") && s.paceUnit.isNotEmpty()) " ${s.paceUnit}" else "", big = 46, onClick = { open(top) },
        end = { Ic(Icons.Rounded.EmojiEvents, 84, t.ink.copy(alpha = if (LocalDensity.current.fontScale > 1.15f) .18f else .85f), Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 16.dp)) }) {
        T(top.beforeText?.let { if (it == top.value) "wie schon am ${dayMonth(top.before!!.date)}" else "bisher $it\nam ${dayMonth(top.before!!.date)}" } ?: "aus den letzten 12 Wochen", 15, weight = FontWeight.Medium, line = 20, modifier = Modifier.padding(top = 2.dp))
    } }
    Tiles(list.filter { it !== top }.map { b -> { Num(t, t.plain, when { b.label.startsWith("Bestes Tempo") -> Icons.Rounded.Speed; b.label == "Längste Zeit" -> Icons.Rounded.Timer; b.label == "Am intensivsten" -> Icons.Rounded.Bolt; b.label == "Beste Erholung" -> Icons.Rounded.MonitorHeart; else -> Icons.Rounded.Straighten }, if (LocalDensity.current.fontScale > 1.15f) b.label.replace("Bestes Tempo, ", "Tempo, ") else b.label, b.value, (if (b.label.startsWith("Bestes Tempo") && s.paceUnit.isNotEmpty()) "${s.paceUnit}, " else if (b.label == "Am intensivsten") "zügig, " else "") + t.day(b.session.date)) { open(b) } } })
    val months = s.months
    if (months.isNotEmpty()) { val best = months.maxBy { it.second }; val count = s.all.count { java.time.YearMonth.from(it.date) == best.first }
        fun name(m: java.time.YearMonth) = m.month.getDisplayName(TextStyle.FULL, Locale.GERMAN)
        Pair2 { Kachel(t.plain, Icons.Rounded.CalendarMonth, if (s.kind.distance && s.totalMeters != null) "Meiste Strecke im Monat" else "Meiste Zeit im Monat", s.monthText(best.second), "${name(best.first)}, $count-mal", onClick = { t.tell("🗓️", "Nach Monaten", months.joinToString("\n") { "${name(it.first)}: ${s.monthText(it.second)}" } + "\n\nGelesen werden 12 Wochen, der älteste Monat kann deshalb unvollständig sein.") }, sideW = 130, side = if (months.size < 2) null else { { Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) { months.takeLast(3).forEach { m -> Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) { Box(Modifier.fillMaxWidth().fillMaxHeight((m.second / best.second).toFloat().coerceIn(.06f, 1f)).clip(RoundedCornerShape(8.dp)).background(if (m == best) t.ink else if (t.look.s.dark) t.look.s.sport.copy(alpha = .55f) else Rose)) }
            T(name(m.first).take(3), 13, lines = 1, line = 16, modifier = Modifier.padding(top = 2.dp))
        } } } } }) }
    }
    s.inReach?.let { g -> Goalcard(t, "Als Nächstes in Reichweite", g.title, g.text, g.share) { t.tell("🚩", g.title, "${g.text.replaceFirstChar { it.uppercase() }}. Gerechnet ab deinem Bestwert der letzten 12 Wochen.") } }
}

// ---------- Welche Werte da sind ----------

@Composable
private fun ColumnScope.Data(t: Tr, own: Boolean, onDistance: () -> Unit, onStyle: () -> Unit) {
    val s = t.s; val w = t.w; val swim = s.kind == TrainingKind.SWIM
    @Composable
    fun line(icon: ImageVector, color: Color, label: String, value: String, there: Boolean, watch: Boolean = there, onClick: (() -> Unit)? = null) = Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).tile(Color.Transparent, 10, label, onClick), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(if (t.look.s.dark) t.look.s.soft else color.copy(alpha = .35f)), contentAlignment = Alignment.Center) { Ic(icon, 21) }
        T(label, 16, modifier = Modifier.padding(start = 10.dp).weight(1f), lines = 1)
        T(value, 16, if (there) t.ink else t.ink.copy(alpha = .72f), if (there) FontWeight.Bold else FontWeight.Medium, Modifier.padding(horizontal = 7.dp), lines = 1)
        Ic(if (watch) Icons.Rounded.CheckCircle else if (onClick != null) Icons.Rounded.Edit else Icons.Rounded.RemoveCircle, 21, if (watch) t.good else t.ink.copy(alpha = .72f))
    }
    MindCard(null, "", t.plain) {
        line(Icons.Rounded.Schedule, Mint, "Beginn und Dauer", "${clock(w.start.toLocalTime())}, ${w.minutes} min", true)
        line(Icons.Rounded.Favorite, Rose, "Puls", if (w.hrPerMin.isEmpty()) "nicht da" else "${w.hrPerMin.size} Werte", w.hrPerMin.isNotEmpty())
        if (s.kind.distance) line(Icons.Rounded.Straighten, Mint, "Strecke", s.now.meters?.let { s.dist(it) + if (s.now.note?.meters != null) ", von dir" else "" } ?: "eintragen", s.now.meters != null, s.now.meters != null && s.now.note?.meters == null && !own, onDistance)
        if (!t.d.simple) line(Icons.Rounded.LocalFireDepartment, Apricot, "Kalorien", if (w.kcal == null) "nicht da" else if (w.kcalEstimated) "geschätzt" else if (own) "eingetragen" else "gemessen", w.kcal != null && !w.kcalEstimated)
        if (!swim) line(Icons.Rounded.MonitorHeart, Sky, "Erholung danach", if (w.recoveryDrop1Min == null) "nicht da" else "−${w.recoveryDrop1Min}", w.recoveryDrop1Min != null)
        if (s.kind.distance) line(Icons.Rounded.FormatListNumbered, Sky, if (swim) "Einzelne Bahnen" else "Runden", if (w.laps.isEmpty()) "nicht geschickt" else "${w.laps.size}", w.laps.isNotEmpty())
        if (swim) { line(Icons.Rounded.Waves, Sky, "Schwimmstil", s.now.style?.let { it.label + if (s.now.note?.style != null) ", von dir" else "" } ?: "wählen", s.now.style != null, s.now.style != null && s.now.note?.style == null && !own, onStyle); line(Icons.Rounded.Waves, Lavender, "Züge und SWOLF", "nur in Zepp", false) }
        if (s.kind.distance) T(if (own) "Antippen zum Ändern." else if (swim) "Haken: von der Uhr. Strecke und Stil kannst du antippen und ändern." else "Haken: von der Uhr. Die Strecke kannst du antippen und ändern.", 14.5, t.ink.copy(alpha = .72f), FontWeight.Medium, Modifier.padding(top = 6.dp))
    }
    if (swim) { Say(Icons.Rounded.Info, "Züge und SWOLF", "SWOLF verbindet Züge und Zeit je Bahn. Dafür gibt es in Health Connect kein Feld, deshalb steht es nur in der App der Uhr.", t.plain)
        Say(Icons.Rounded.Favorite, "Puls im Wasser", "Unter Wasser misst das Handgelenk oft ungenau. Deinen Fortschritt berechnet die App deshalb aus Tempo und Strecke.", t.card(Color(0xFFFFD3E5))) }
    else Say(Icons.Rounded.Info, "Gut zu wissen", "Was fehlt, wird nicht erfunden: Die Auswertung zeigt nur, was aus den vorhandenen Werten folgt.", t.card(Color(0xFFFFD3E5)))
    if (own && w.entry != null) TileButton("Training löschen", Icons.Rounded.Delete, t.look.soft(), t.ink, Modifier.fillMaxWidth()) { t.acts.deleteTraining(w.entry); t.acts.back() }
}
