package de.healthbuddy.app.ui.design

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cyclone
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.gym.Count
import de.healthbuddy.app.gym.GymPlan
import de.healthbuddy.app.gym.GymReport
import de.healthbuddy.app.gym.GymRun
import de.healthbuddy.app.gym.GymSession
import de.healthbuddy.app.gym.GymState
import de.healthbuddy.app.gym.Lift
import de.healthbuddy.app.gym.SetDone
import de.healthbuddy.app.sport.SameWorkout
import de.healthbuddy.app.stretch.Program
import de.healthbuddy.app.stretch.Shot
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.cos

/** Gym: Plan wählen, Sätze am Rad eintragen, Pause, Auswertung. Einmal gebaut für alle Designs, im Rahmen aus Mind.kt. */

class GymActs(
    val change: (GymState) -> Unit = {},
    /** Laufendes Training abschließen und als Training eintragen. */
    val finish: () -> Unit = {},
    /** EGYM: Bildschirmfoto auswählen, gelesene Werte ändern (null = verwerfen) und übernehmen; Antwort: Beginn des Trainings, 0 beim Krafttest. */
    val pick: () -> Unit = {},
    val scan: (de.healthbuddy.app.gym.EgymScan?) -> Unit = {},
    val save: () -> Long = { 0L },
    /** Pause vorbei: vibrieren und ansagen. */
    val signal: (String) -> Unit = {},
)

private val GymPlan.icon: ImageVector get() = when (this) { GymPlan.EGYM -> Icons.Rounded.Cyclone; GymPlan.OWN -> Icons.Rounded.Edit; GymPlan.FREE -> Icons.Rounded.Add; else -> Icons.Rounded.FitnessCenter }
private val GymPlan.color: Color get() = when (this) { GymPlan.A -> Mint; GymPlan.B -> Sky; GymPlan.EGYM -> Lavender; GymPlan.FREE -> Sun; GymPlan.OWN -> Rose }
private val GymPlan.tint: Color get() = when (this) { GymPlan.A -> Area.SPORT.tint; GymPlan.B -> Area.COACH.tint; GymPlan.EGYM -> Area.SLEEP.tint; GymPlan.FREE -> Area.ALL.tint; GymPlan.OWN -> Area.BODY.tint }
private val Lift.film get() = "kraft/${name.lowercase()}"

private fun Lift.goalText(p: GymPlan) = if (p.circuit) "${p.rounds} Runden" else "${p.rounds} Sätze" + when (count) { Count.TIME -> ", $goal s"; else -> ", $goal Mal" }
/** „47,5 kg × 10“, „12 Mal“ oder „40 s“. */
private fun SetDone.text() = when (lift.count) { Count.KG -> "${kgText(kg)} kg × $n"; Count.REPS -> "$n Mal"; Count.TIME -> "$n s" }
private fun best(l: List<SetDone>) = l.maxWithOrNull(compareBy<SetDone> { it.kg }.thenBy { it.n })
private fun SetDone.short() = if (lift.count == Count.KG) "${kgText(kg)} kg" else text()
private fun count(n: Int) = if (n == 1) "1 Übung" else "$n Übungen"
private fun setCount(n: Int) = if (n == 1) "1 Satz" else "$n Sätze"

@Composable
internal fun GymPage(page: String, d: Dash, acts: Acts) {
    val args = page.split(':').drop(1); val p = GymPlan.of(args.firstOrNull()); val now = System.currentTimeMillis()
    when (page.substringBefore(':')) {
        "gymedit" -> GymEdit(p ?: GymPlan.OWN, d, acts)
        "gymlift" -> LiftPage(Lift.entries.firstOrNull { it.name == args.getOrNull(1) } ?: Lift.LEG_PRESS, p ?: GymPlan.A, d, acts)
        "gymscan" -> ScanLiftPage(Lift.entries.firstOrNull { it.name == args.firstOrNull() } ?: Lift.LEG_PRESS, d, acts)
        "gymmax" -> MaxPage(Lift.entries.firstOrNull { it.name == args.firstOrNull() }, d, acts)
        "gymrun" -> {
            // Einmal beim Öffnen starten; danach zeigt dieselbe Seite die Auswertung
            var started by rememberSaveable { mutableLongStateOf(0L) }
            val run = d.gym.run
            val plan = p ?: d.gym.suggest()
            val can = plan == GymPlan.FREE || d.gym.lifts(plan).isNotEmpty()
            LaunchedEffect(Unit) { if (started == 0L) { started = run?.start ?: now; if (run == null && can) acts.gym.change(d.gym.begin(plan, started)) } }
            val done = d.gym.sessions.lastOrNull()?.takeIf { it.start == started }
            when {
                run != null -> GymRunPage(run, d, acts)
                done != null -> GymDone(done, d, acts)
                else -> GymHome(GymSpot.of(plan), page, d, acts)
            }
        }
        else -> GymHome(GymSpot.entries.firstOrNull { it.plan == null && it.name == args.firstOrNull() } ?: GymSpot.of(p ?: d.gym.run?.plan ?: d.gym.suggest()), page, d, acts)
    }
}

// ---------- Plan wählen ----------

/** Felder am Rad: die Pläne, neben EGYM das Einlesen und die Maximalkraft, am Ende das Dehnen. */
private enum class GymSpot(val plan: GymPlan? = null) {
    A(GymPlan.A), B(GymPlan.B), EGYM(GymPlan.EGYM), PHOTO, MAX, FREE(GymPlan.FREE), OWN(GymPlan.OWN), STRETCH;
    val label get() = plan?.label ?: when (this) { PHOTO -> "Foto"; MAX -> "Kraft"; else -> "Dehnen" }
    val icon get() = plan?.icon ?: when (this) { PHOTO -> Icons.Rounded.AddPhotoAlternate; MAX -> Icons.AutoMirrored.Rounded.TrendingUp; else -> Icons.Rounded.SelfImprovement }
    val color get() = plan?.color ?: when (this) { PHOTO -> Rose; MAX -> Apricot; else -> Area.MOOD.color }
    val tint get() = plan?.tint ?: when (this) { PHOTO -> Area.BODY.tint; MAX -> Area.FOOD.tint; else -> Area.MOOD.tint }
    companion object { fun of(p: GymPlan) = entries.first { it.plan == p } }
}

@Composable
private fun GymHome(first: GymSpot, page: String, d: Dash, acts: Acts) {
    val g = d.gym; val look = LocalMind.current; val wheel = look.wheel; val run = g.run
    var spot by rememberSaveable(page) { mutableStateOf(first) }
    /** Gerade eingelesenes Training: erst die Auswertung, dann zurück zum Rad. */
    var added by rememberSaveable(page) { mutableLongStateOf(0L) }
    g.sessions.lastOrNull { added != 0L && it.start == added }?.let { s -> androidx.activity.compose.BackHandler { added = 0L }; return GymDone(s, d, acts.copy(back = { added = 0L })) }
    val p = spot.plan; val lifts = p?.let(g::lifts).orEmpty(); val empty = p != null && p != GymPlan.FREE && lifts.isEmpty(); val scan = d.egym.scan
    val go: () -> Unit = when {
        spot == GymSpot.STRETCH -> { { acts.open("stretch:${Program.GYM.name}") } }
        spot == GymSpot.MAX -> { { acts.open("gymmax") } }
        spot == GymSpot.PHOTO && scan == null -> acts.gym.pick
        spot == GymSpot.PHOTO -> { { if (scan!!.ready > 0) { added = acts.gym.save(); spot = if (scan.test) GymSpot.MAX else GymSpot.EGYM } } }
        empty -> { { acts.open("gymedit:${p!!.name}") } }
        else -> { { acts.open("gymrun:${p!!.name}") } }
    }
    val (label, icon) = when {
        spot == GymSpot.MAX -> "Krafttest eintragen" to Icons.Rounded.Add
        spot == GymSpot.PHOTO -> if (scan == null) "Bild auswählen" to Icons.Rounded.AddPhotoAlternate else "Eintragen" to Icons.Rounded.Check
        empty -> "Übungen wählen" to Icons.Rounded.Add
        else -> (if (run != null && p != null) "Weiter trainieren" else "Starten") to Icons.Rounded.PlayArrow
    }
    fun hint(x: GymSpot): String { val q = x.plan ?: return when (x) { GymSpot.PHOTO -> if (scan != null) "prüfen" else "einlesen"; GymSpot.MAX -> "Verlauf"; else -> "danach" }
        return when { q == GymPlan.FREE -> "ohne Plan"; run?.plan == q -> "läuft"; g.lifts(q).isEmpty() -> "leer"; q == g.suggest() -> "heute"; else -> g.lastOf(q)?.date?.let { if (it > d.today.minusDays(7)) "zuletzt ${it.short}" else "am ${it.dayOfMonth}.${it.monthValue}." }.orEmpty() } }
    MindFrame(
        if (spot == GymSpot.PHOTO) "Einlesen" else spot.label, spot.tint, acts.back, place = spot,
        buttons = {
            if (p != null && p != GymPlan.FREE) MindButton(Icons.Rounded.Edit, "Plan ändern") { acts.open("gymedit:${p.name}") }
            if (spot == GymSpot.PHOTO && scan != null) MindButton(Icons.Rounded.Delete, "Gelesenes verwerfen") { acts.gym.scan(null) }
        },
        wheel = wheel?.let { w -> { bg -> Wheel(GymSpot.entries.map { Spoke(it.label, it.icon, it.color, value = hint(it)) }, spot.ordinal, { spot = GymSpot.entries[it] }, icon, label, go, look = w, ground = bg) } },
        bottom = { MainButton(label, icon, go) },
    ) {
        if (wheel == null) Chips(GymSpot.entries.filter { it != GymSpot.STRETCH }, setOf(spot), { if (it == GymSpot.PHOTO) "Einlesen" else it.label }) { spot = it }
        when (spot) { GymSpot.PHOTO -> { PhotoSpot(d, acts); return@MindFrame }; GymSpot.MAX -> { MaxSpot(d, acts); return@MindFrame }; else -> {} }
        if (run != null) Running(run, acts)
        if (p == null) { Start("Nach dem Gym, ${d.stretch.minutes(Program.GYM)} min", "Brust, Schultern, Beine und Gesäß", "Starten", go = go); return@MindFrame }
        if (empty) MindCard(Icons.Rounded.Edit, "Noch leer", look.card(p.color), onClick = go) { T("Stell dir deinen Plan zusammen", 24, weight = FontWeight.Bold); T("Übungen antippen, Reihenfolge ändern, fertig.", 15.5, weight = FontWeight.Medium) }
        else if (run == null) Start(p.title, if (p == GymPlan.FREE) "Du wählst jede Übung selbst" else "${count(lifts.size)}, etwa ${g.minutes(p)} min", "Starten", go = go)
        if (lifts.isNotEmpty()) MindCard(p.icon, if (g.lastOf(p) == null) "Übungen" else "Übungen, Gewicht vom letzten Mal") {
            lifts.forEachIndexed { i, l ->
                if (i > 0) Line1()
                Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).tile(Color.Transparent, 0, l.title) { acts.open("gymlift:${p.name}:${l.name}") }, verticalAlignment = Alignment.CenterVertically) {
                    if (p.circuit) Badge(l) else FigureStill(l.film, Modifier.size(44.dp))
                    Column(Modifier.weight(1f).padding(start = 11.dp, end = 8.dp)) { T(l.title, 17, weight = FontWeight.Bold, lines = 1); T(l.goalText(p), 14.5, weight = FontWeight.Medium, lines = 1) }
                    T(best(g.before(l, p.circuit))?.short() ?: "neu", 18, weight = FontWeight.Bold, lines = 1)
                }
            }
        }
        if (p.circuit) T("Das Gewicht liest du am Gerät ab oder holst es danach mit „${if (wheel == null) "Einlesen" else "Foto"}“ aus der EGYM-App.", 15.5, weight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 6.dp))
        Pair2 {
            Box(Modifier.weight(1f)) { Kachel(look.card(Sun), Icons.Rounded.FitnessCenter, "Kraft", "${d.strengthDone} von ${d.strengthGoal}", if (d.strengthDone >= d.strengthGoal) "Ziel erreicht" else "diese Woche") }
            Box(Modifier.weight(1f)) { Kachel(look.card(Rose), Icons.Rounded.Favorite, "Erholung", d.recovery ?: "–", when (d.recovery) { "gut" -> "volles Training passt"; "mittel" -> "heute etwas leichter"; "niedrig" -> "besser morgen"; else -> "noch zu wenig Daten" }) }
        }
        if (!p.circuit) RestCard(d, acts)
    }
}

/** Dunkle Karte mit Startknopf. */
@Composable
internal fun Start(title: String, sub: String, label: String, icon: ImageVector = Icons.Rounded.PlayArrow, go: () -> Unit) {
    val s = LocalMind.current.s
    Row(Modifier.fillMaxWidth().tile(s.accent, 26, label, go).padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { T(title, 26, s.onAccent, FontWeight.Bold, lines = 1); T(sub, 15.5, s.onAccent, FontWeight.Medium, lines = 1) }
        Box(Modifier.size(52.dp).clip(CircleShape).background(s.onAccent), contentAlignment = Alignment.Center) { Ic(icon, 32, s.accent) }
    }
}

@Composable private fun Running(r: GymRun, acts: Acts) = Start("${r.plan.label} läuft", "${setCount(r.sets.size)} geschafft", "Weiter trainieren") { acts.open("gymrun:${r.plan.name}") }
@Composable internal fun Line1() = Box(Modifier.fillMaxWidth().height(1.5.dp).background(LocalMind.current.s.ink.copy(alpha = .08f)))
/** Nummer des EGYM-Geräts. */
@Composable internal fun Badge(l: Lift) = Box(Modifier.width(48.dp).heightIn(min = 30.dp).tile(LocalMind.current.soft(), 15), contentAlignment = Alignment.Center) { T(l.egym.orEmpty(), 15, weight = FontWeight.Bold, lines = 1) }

/** Pause zwischen den Sätzen einstellen. */
@Composable
private fun RestCard(d: Dash, acts: Acts) {
    val look = LocalMind.current; val g = d.gym; val set = { s: Int -> acts.gym.change(g.copy(rest = s.coerceIn(15, 300))) }
    Row(Modifier.fillMaxWidth().heightIn(min = 76.dp).tile(look.plain(), 26).padding(start = 15.dp, end = 10.dp, top = 9.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Row(verticalAlignment = Alignment.CenterVertically) { Ic(Icons.Rounded.HourglassBottom, 19, modifier = Modifier.padding(end = 6.dp)); T("Pause nach jedem Satz", 15, lines = 1) }; Big(hm(g.rest), 29, weight = FontWeight.Bold) }
        IconBox(Icons.Rounded.Remove, "15 Sekunden weniger", 46, 23, look.soft(), look.s.ink) { set(g.rest - 15) }
        Box(Modifier.size(8.dp)); IconBox(Icons.Rounded.Add, "15 Sekunden mehr", 46, 23, look.soft(), look.s.ink) { set(g.rest + 15) }
    }
}

@Composable
private fun GymEdit(p: GymPlan, d: Dash, acts: Acts) {
    val g = d.gym; val lifts = g.lifts(p); val look = LocalMind.current
    MindFrame(p.title, p.tint, acts.back, buttons = { if (p.lifts.isNotEmpty() && lifts != p.lifts) MindButton(Icons.AutoMirrored.Rounded.Undo, "Plan zurücksetzen") { acts.gym.change(g.reset(p)) } }, bottom = { MainButton(if (lifts.isEmpty()) "Fertig" else "Fertig, ${count(lifts.size)}") { acts.back() } }) {
        if (lifts.isNotEmpty()) MindCard(Icons.AutoMirrored.Rounded.FormatListBulleted, "In dieser Reihenfolge") {
            lifts.forEachIndexed { i, l ->
                if (i > 0) Line1()
                Row(Modifier.fillMaxWidth().heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (p.circuit) Badge(l) else FigureStill(l.film, Modifier.size(44.dp))
                    T(l.title, 17, weight = FontWeight.Bold, lines = 1, modifier = Modifier.weight(1f).padding(horizontal = 11.dp))
                    if (i > 0) IconBox(Icons.Rounded.ArrowUpward, "${l.title} nach oben", 44, 22, look.soft(), look.s.ink, 22) { acts.gym.change(g.move(p, l)) }
                    Box(Modifier.size(6.dp)); IconBox(Icons.Rounded.Close, "${l.title} entfernen", 44, 22, look.soft(), look.s.ink, 22) { acts.gym.change(g.toggle(p, l)) }
                }
            }
        }
        val more = p.choice.filter { it !in lifts }
        if (more.isNotEmpty()) MindCard(Icons.Rounded.Add, if (p.circuit) "Geräte, die dein Studio noch hat" else "Dazunehmen") { Chips(more, emptySet(), { if (p.circuit) "${it.egym} ${it.title}" else it.title }) { acts.gym.change(g.toggle(p, it)) } }
    }
}

/** Eine Übung: Figur, Erklärung und wie sich das Gewicht entwickelt hat. */
@Composable
private fun LiftPage(l: Lift, p: GymPlan, d: Dash, acts: Acts) {
    val look = LocalMind.current; val all = d.gym.history(l, p.circuit)
    MindFrame(l.title, p.tint, acts.back, buttons = { if (p.circuit) Badge(l) }, bottom = { MainButton("Fertig") { acts.back() } }) {
        Moving(l, Modifier.fillMaxWidth().height(300.dp))
        MindCard(null, l.muscle) { T(l.how, 18, weight = FontWeight.Medium, line = 24) }
        if (all.isEmpty()) MindCard(Icons.AutoMirrored.Rounded.TrendingUp, "Verlauf") { T("Nach dem ersten Training steht hier, wie es vorangeht.", 16, weight = FontWeight.Medium) }
        else MindCard(Icons.AutoMirrored.Rounded.TrendingUp, "Verlauf", look.card(Mint)) {
            val tops = all.takeLast(7).mapNotNull { s -> best(s.of(l))?.let { s to it } }; val v = tops.map { (_, b) -> if (l.count == Count.KG) b.kg else b.n.toDouble() }
            Big(tops.last().second.short(), 40, weight = FontWeight.Bold)
            all.flatMap { it.of(l) }.let { best(it) }?.let { T("Bestwert ${it.text()}", 15.5, weight = FontWeight.Medium, lines = 1) }
            // Balken nicht bei null beginnen lassen, sonst sieht man 2,5 kg nicht; die Zahl steht darüber
            if (v.size > 1) { val lo = v.min() * .75; Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) { tops.forEachIndexed { i, (s, _) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    T(kgText(v[i]), 14.5, weight = FontWeight.Bold, lines = 1); Box(Modifier.padding(vertical = 4.dp).fillMaxWidth().height((16 + 64 * (v[i] - lo) / (v.max() - lo).coerceAtLeast(.1)).dp).clip(RoundedCornerShape(8.dp)).background(look.s.ink.copy(alpha = if (i == v.lastIndex) 1f else .28f)))
                    T("${s.date.dayOfMonth}.${s.date.monthValue}.", 13.5, weight = FontWeight.Medium, lines = 1)
                }
            } } }
        }
    }
}

/** Die Figur macht Wiederholungen: zügig in die Endstellung, langsam zurück. */
@Composable
internal fun Moving(l: Lift, modifier: Modifier) {
    val c = androidx.compose.ui.platform.LocalContext.current
    // Wer am Handy „Animationen entfernen“ eingestellt hat, sieht ein Standbild
    val still = remember { runCatching { android.provider.Settings.Global.getFloat(c.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false) }
    var ms by remember(l) { mutableLongStateOf(HOLD + UP) }
    LaunchedEffect(l) { if (still) return@LaunchedEffect; val from = androidx.compose.runtime.withFrameMillis { it } - ms; while (true) ms = androidx.compose.runtime.withFrameMillis { it } - from }
    Figure(l.film, Shot(1f, rep(ms), false, 1f), modifier)
}
private const val UP = 1500L
private const val HOLD = 400L
private const val DOWN = 2400L
private fun rep(ms: Long): Float { val t = ms % (UP + DOWN + 2 * HOLD)
    val x = when { t < HOLD -> 0.0; t < HOLD + UP -> (t - HOLD) / UP.toDouble(); t < 2 * HOLD + UP -> 1.0; else -> 1 - (t - 2 * HOLD - UP) / DOWN.toDouble() }
    return ((1 - cos(x * PI)) / 2).toFloat()
}

// ---------- Trainieren ----------

/** [clock] nur für Bilder: feste Uhrzeit. */
@Composable
internal fun GymRunPage(run: GymRun, d: Dash, acts: Acts, clock: Long? = null) {
    val g = d.gym; val save = { r: GymRun -> acts.gym.change(g.copy(run = r)) }
    var picking by rememberSaveable { mutableStateOf(false) }
    /** Zurückgenommener Satz: Seine Werte stehen wieder am Rad, damit man nur ändern muss, was falsch war. */
    var redo by remember { mutableStateOf<SetDone?>(null) }
    val undo = { redo = run.sets.lastOrNull(); save(run.undo()) }
    var now by remember { mutableLongStateOf(clock ?: System.currentTimeMillis()) }
    val resting = run.rest > now
    Awake(clock == null)
    // Die Pause richtet sich nach der Uhr: Auch wenn das Handy aus war, stimmt der Rest
    LaunchedEffect(run.rest) {
        if (clock != null || run.rest == 0L) return@LaunchedEffect
        now = System.currentTimeMillis()
        if (run.rest <= now) return@LaunchedEffect
        while (now < run.rest) { delay(100); now = System.currentTimeMillis() }
        run.now?.let { acts.gym.signal("Weiter mit ${it.title}, Satz ${run.round}.") }
    }
    val lift = run.now
    when {
        run.stale(now) && run.sets.isNotEmpty() -> StaleRun(run, d, acts) { save(run.copy(last = System.currentTimeMillis())); now = System.currentTimeMillis() }
        picking || lift == null || run.complete -> PickPage(run, d, acts, { picking = false }) { picking = false; save(run.go(it)) }
        resting -> RestPage(run, lift, now, d, acts, { save(run.copy(rest = (run.rest + it).coerceAtLeast(System.currentTimeMillis()))) }, { save(run.copy(rest = 0)) }, undo)
        else -> SetPage(run, lift, redo?.takeIf { it.lift == lift }, d, acts, { picking = true }, undo) { kg, n ->
            redo = null
            val r = run.add(kg, n, System.currentTimeMillis(), g.rest * 1000L)
            save(r)
            if (r.complete && r.plan != GymPlan.FREE) acts.gym.finish()
        }
    }
}

@Composable
private fun ProgressBars(run: GymRun) = Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) { run.lifts.forEach { l -> Box(Modifier.weight(1f)) { RadGauge(run.done(l) / run.plan.rounds.toFloat()) } } }

@Composable
private fun SetPage(run: GymRun, l: Lift, redo: SetDone?, d: Dash, acts: Acts, onPick: () -> Unit, onUndo: () -> Unit, onSet: (Double, Int) -> Unit) {
    val g = d.gym; val p = run.plan; val look = LocalMind.current; val key = "${l.name} ${run.sets.size}"; val preset = remember(key) { redo ?: g.preset(run) }
    var kg by rememberSaveable(key) { mutableDoubleStateOf(preset.kg) }
    var n by rememberSaveable(key) { mutableIntStateOf(preset.n) }
    /** Stoppuhr fürs Halten: Beginn, 0 = aus. */
    var watch by rememberSaveable(key) { mutableLongStateOf(0L) }
    LaunchedEffect(watch) { while (watch > 0) { n = ((System.currentTimeMillis() - watch) / 1000).toInt().coerceIn(0, 600); delay(200) } }
    val ok = { if (n > 0) onSet(if (l.count == Count.KG) kg else 0.0, n) }
    val ink = if (look.s.dark) look.s.accent else look.s.ink; val face = if (look.s.dark) look.s.card else p.color; val marks = look.s.ink
    val dial = DialLook(face, marks, ink, 296, 282, 256, 72, 186, 6.5f, 2, 36, 3f, if (look.s.dark) look.s.onAccent else Color.White)
    MindFrame(l.title, p.tint, acts.back, place = p, buttons = {
        if (p.circuit) l.egym?.let { Badge(l) }
        MindButton(Icons.AutoMirrored.Rounded.FormatListBulleted, "Andere Übung oder beenden", onPick)
    }, fill = true, below = dial.height, wheel = { bg -> Box(Modifier.background(bg)) { when (l.count) {
        Count.KG -> Dial(kg, p.step, key, { kg = it }, ok, if (p.circuit) dial.copy(deg = 3.4f, every = 5) else dial, "Satz eintragen", 0..(500 / p.step).toInt())
        Count.REPS -> Dial(n.toDouble(), 1.0, key, { n = it.toInt() }, ok, dial, "Satz eintragen", 1..100)
        Count.TIME -> Dial(n.toDouble(), 5.0, key, { watch = 0; n = it.toInt() }, ok, dial, "Satz eintragen", 1..120)
    } } }) {
        val mine = run.sets.filter { it.lift == l }; val word = if (p.circuit) "Runde" else "Satz"
        val next = run.copy(sets = run.sets + SetDone(l, kg, n)).let { r -> r.next()?.let { r.lifts[it] } }
        Stage(170.dp, top = {
            ProgressBars(run)
            // Höchstens drei nebeneinander, der jetzige ist immer dabei
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                val all = maxOf(p.rounds, mine.size + 1); val first = (mine.size - 1).coerceIn(0, (all - 3).coerceAtLeast(0))
                (first until minOf(all, first + 3)).forEach { i ->
                    val s = mine.getOrNull(i); val newest = s != null && run.sets.last() === s; val name = "$word ${i + 1}"
                    when {
                        s != null -> SetChip(name, s.brief(), look.card(p.color), look.s.ink, if (newest) Icons.AutoMirrored.Rounded.Undo else Icons.Rounded.Check, if (newest) onUndo else null)
                        i == mine.size -> SetChip(name, "jetzt", look.s.accent, look.s.onAccent)
                        else -> SetChip(name, "offen", look.plain().copy(alpha = .55f), look.s.ink)
                    }
                }
            }
            g.raise(l, p)?.takeIf { it != kg && run.done(l) == 0 }?.let { more -> TileButton("Letztes Mal ging es leicht: ${kgText(more)} kg", Icons.AutoMirrored.Rounded.TrendingUp, look.card(Sun), look.s.ink, Modifier.fillMaxWidth()) { kg = more } }
        }, middle = { Moving(l, Modifier.wide()) }) {
            val last = best(g.before(l, p.circuit)); val before = last?.let { "letztes Mal ${it.short()}" }
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    T(when (l.count) { Count.KG -> "Gewicht"; Count.REPS -> "Wiederholungen"; Count.TIME -> "Halten" }, 16, weight = FontWeight.Bold, lines = 1)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Big(when (l.count) { Count.KG -> kgText(kg); else -> "$n" }, 58, weight = FontWeight.Bold, modifier = Modifier.weight(1f, fill = false)); T(when (l.count) { Count.KG -> "kg"; Count.REPS -> "Mal"; Count.TIME -> "s" }, 22, weight = FontWeight.Bold, lines = 1, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
                    }
                }
                if (l.count == Count.KG) Column(Modifier.weight(1f)) {
                    T("Wiederholungen", 16, weight = FontWeight.Bold, lines = 1)
                    Row(Modifier.height(66.tall()), verticalAlignment = Alignment.CenterVertically) {
                        IconBox(Icons.Rounded.Remove, "Eine weniger", 46, 23, look.plain(), look.s.ink) { n = (n - 1).coerceAtLeast(1) }
                        Big("$n", 42, weight = FontWeight.Bold, align = TextAlign.Center, modifier = Modifier.weight(1f)); IconBox(Icons.Rounded.Add, "Eine mehr", 46, 23, look.plain(), look.s.ink) { n = (n + 1).coerceAtMost(100) }
                    }
                }
                if (l.count == Count.TIME) TileButton(if (watch > 0) "Stopp" else "Stoppuhr", if (watch > 0) Icons.Rounded.Stop else Icons.Rounded.Timer, look.s.accent, look.s.onAccent, Modifier.weight(1f).padding(bottom = 6.dp)) { if (watch > 0) watch = 0 else { n = 0; watch = System.currentTimeMillis() } }
            }
            val then = if (next == null) if (p == GymPlan.FREE) "" else "letzter Satz" else if (next == l) "" else "danach ${next.title}"
            T(listOf(before ?: if (l.count == Count.KG) "Fang leicht an, die letzten zwei dürfen schwer sein" else "Nur so lange es sauber klappt", then).filter { it.isNotEmpty() }.joinToString(", "), 15.5, weight = FontWeight.Medium, lines = 1, modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp))
        }
    }
}

private fun SetDone.brief() = when (lift.count) { Count.KG -> "${kgText(kg)} × $n"; Count.REPS -> "$n Mal"; Count.TIME -> "$n s" }

@Composable
private fun RowScope.SetChip(name: String, text: String, bg: Color, fg: Color, icon: ImageVector? = null, onClick: (() -> Unit)? = null) = Column(Modifier.weight(1f).heightIn(min = 56.dp).tile(bg, 20, if (onClick != null) "$name zurücknehmen" else name, onClick).padding(horizontal = 13.dp, vertical = 7.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) { T(name, 14.5, fg.copy(alpha = .78f), FontWeight.Bold, Modifier.weight(1f), lines = 1); icon?.let { Ic(it, 18, fg, label = if (onClick != null) "Zurücknehmen" else null) } }
    T(text, 18, fg, FontWeight.Bold, lines = 1)
}

/** Übung wechseln, dazunehmen oder aufhören. */
@Composable
private fun PickPage(run: GymRun, d: Dash, acts: Acts, close: () -> Unit, go: (Lift) -> Unit) {
    val look = LocalMind.current; val p = run.plan; val any = run.sets.isNotEmpty()
    var sure by rememberSaveable { mutableStateOf(false) }
    val end = { if (run.lifts.all { run.full(it) } || !any || sure) { acts.gym.finish(); if (!any) acts.back() } else sure = true }
    MindFrame(if (run.lifts.isEmpty()) "Womit fängst du an?" else "Übungen", p.tint, if (run.now == null || run.complete) acts.back else close, place = "pick", buttons = {
        MindButton(if (d.gym.sound) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff, if (d.gym.sound) "Ansage ausschalten" else "Ansage einschalten") { acts.gym.change(d.gym.copy(sound = !d.gym.sound)) }
    }, bottom = { MainButton(if (!any) "Doch nicht trainieren" else if (sure) "Ja, ${setCount(run.sets.size)} eintragen" else "Training beenden", if (any) Icons.Rounded.Check else Icons.Rounded.Close, end) }) {
        if (sure) MindCard(Icons.Rounded.CheckCircle, "Schluss für heute?", look.card(Sun)) { T("${run.sets.size} von ${run.total} Sätzen sind geschafft, und die zählen.", 17, weight = FontWeight.Medium) }
        if (run.lifts.isNotEmpty()) MindCard(p.icon, if (p == GymPlan.FREE) "Heute dabei" else "Gerät besetzt? Nimm ein anderes") {
            run.lifts.forEachIndexed { i, l ->
                if (i > 0) Line1()
                Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).tile(Color.Transparent, 0, l.title) { go(l) }, verticalAlignment = Alignment.CenterVertically) {
                    if (p.circuit) Badge(l) else FigureStill(l.film, Modifier.size(44.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 11.dp)) { T(l.title, 17, weight = FontWeight.Bold, lines = 1); T("${run.done(l)} von ${p.rounds} ${if (p.circuit) "Runden" else "Sätzen"}", 14.5, weight = FontWeight.Medium, lines = 1) }
                    Ic(if (run.full(l)) Icons.Rounded.CheckCircle else Icons.AutoMirrored.Rounded.ArrowForward, 24)
                }
            }
        }
        MindCard(Icons.Rounded.Add, if (run.lifts.isEmpty()) "Alle Übungen" else "Dazunehmen") { Chips(p.choice.filter { it !in run.lifts }, emptySet(), { if (p.circuit) "${it.egym} ${it.title}" else it.title }, onToggle = go) }
    }
}

/** Seit Stunden kein Satz: Das Training war wohl schon vorbei. */
@Composable
private fun StaleRun(run: GymRun, d: Dash, acts: Acts, goOn: () -> Unit) = MindFrame("Noch offen", run.plan.tint, acts.back, bottom = { MainButton("Eintragen") { acts.gym.finish() } }) {
    val s = run.session()
    MindCard(Icons.Rounded.FitnessCenter, "${run.plan.label}, ${dayShort(s.date, d.today)}", LocalMind.current.card(run.plan.color)) { T("${setCount(run.sets.size)} in ${s.minutes} min", 28, weight = FontWeight.Bold); T("Das Ende ist dein letzter Satz.", 15.5, weight = FontWeight.Medium) }
    TileButton("Weiter trainieren", Icons.Rounded.PlayArrow, LocalMind.current.plain(), LocalMind.current.s.ink, Modifier.fillMaxWidth(), goOn)
}

// ---------- Pause ----------

@Composable
private fun RestPage(run: GymRun, l: Lift, now: Long, d: Dash, acts: Acts, change: (Long) -> Unit, skip: () -> Unit, onUndo: () -> Unit) {
    val look = LocalMind.current; val p = run.plan; val s = run.sets.last(); val before = best(d.gym.before(s.lift, p.circuit)); val left = run.rest - now
    MindFrame(l.title, p.tint, acts.back, place = p, buttons = {
        MindButton(if (d.gym.sound) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff, if (d.gym.sound) "Ansage ausschalten" else "Ansage einschalten") { acts.gym.change(d.gym.copy(sound = !d.gym.sound)) }
    }, fill = true, wheel = { bg -> RestWheel(left, (run.rest - run.last).coerceAtLeast(1), p.color, bg, skip) }) {
        val next = d.gym.preset(run); val then = run.lifts.getOrNull(run.lifts.indexOf(l) + 1)?.takeIf { !run.full(it) }
        Stage(150.dp, top = {
            ProgressBars(run)
            MindCard(Icons.Rounded.CheckCircle, "${s.lift.title}, ${if (p.circuit) "Runde" else "Satz"} ${run.done(s.lift)} geschafft", look.card(p.color)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Big(s.text(), 31, weight = FontWeight.Bold)
                        val more = before?.let { s.kg - it.kg } ?: 0.0
                        if (more > 0) T("${kgText(more)} kg mehr als letztes Mal", 15.5, weight = FontWeight.Medium, lines = 1) }
                    IconBox(Icons.AutoMirrored.Rounded.Undo, "Satz ändern", 46, 23, look.soft(), look.s.ink, 24, onClick = onUndo)
                }
            }
        }, middle = {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) { T("Gleich", 15, lines = 1); T(if (l == s.lift) "Satz ${run.round} von ${p.rounds}" else l.title, 25, weight = FontWeight.Bold, lines = 1) }
                    T(next.text(), 21, weight = FontWeight.Bold, lines = 1)
                }
                Box(Modifier.weight(1f)) { Moving(l, Modifier.wide()) }
                then?.let { T("Danach ${it.title}", 15.5, weight = FontWeight.Medium, lines = 1) }
            }
        }) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) { listOf(-15_000L to "15 s weniger", 15_000L to "15 s mehr").forEach { (ms, t) -> TileButton(t, null, look.plain(), look.s.ink, Modifier.weight(1f)) { change(ms) } } }
        }
    }
}

/** Das Rad läuft ab: Der farbige Teil ist die Zeit, die noch bleibt. */
@Composable
private fun RestWheel(left: Long, total: Long, color: Color, ground: Color, skip: () -> Unit) {
    val w = LocalRad.current.wheel; val look = LocalMind.current; val hub = if (look.s.dark) look.s.accent else w.ink; val fg = if (look.s.dark) look.s.onAccent else Color.White; val sec = ((left + 999) / 1000).toInt()
    BoxWithConstraints(Modifier.fillMaxWidth().height(w.height.dp).background(ground)) {
        val cx = maxWidth / 2; val cy = w.cy.dp
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(cx.toPx(), cy.toPx()); val r0 = w.inner.dp.toPx(); val r1 = (w.outer + w.lift).dp.toPx(); val share = (left / total.toFloat()).coerceIn(0f, 1f)
            fun part(from: Float, sweep: Float, col: Color) { if (sweep > .1f) drawPath(Path().apply { arcTo(Rect(c, r1), from, sweep, true); arcTo(Rect(c, r0), from + sweep, -sweep, false); close() }, col) }
            part(180f, 180f, look.s.ink.copy(alpha = .1f)); part(180f, 180f * share, color); drawCircle(hub, w.hub.dp.toPx(), c)
        }
        Column(Modifier.fillMaxWidth().offset(y = cy - (w.outer - 26).dp).padding(horizontal = 110.dp).tile(look.plain().copy(alpha = if (look.s.dark) .9f else .5f), 26).padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) { T("Pause", 17, look.s.ink, FontWeight.Bold, lines = 1, line = 20); Big(hm(sec), 56, look.s.ink, FontWeight.Bold, align = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
        Box(Modifier.offset(cx - w.hub.dp, cy - w.hub.dp).size((w.hub * 2).dp).tile(Color.Transparent, w.hub, "Pause überspringen", skip).padding(bottom = 46.dp), contentAlignment = Alignment.Center) { Ic(Icons.Rounded.SkipNext, 44, fg, label = "Pause überspringen") }
    }
}

// ---------- Fertig ----------

@Composable
internal fun GymDone(s: GymSession, d: Dash, acts: Acts) {
    val look = LocalMind.current; val r = remember(s, d.gym) { GymReport(s, d.gym) }; val zone = ZoneId.systemDefault()
    MindFrame("Fertig", Area.SPORT.tint, acts.back, bottom = { MainButton("Fertig") { acts.back() } }) {
        Box(Modifier.fillMaxWidth().tile(look.card(Mint), 26)) {
            (r.best.firstOrNull()?.first ?: s.sets.last().lift).let { FigureStill(it.film, Modifier.align(Alignment.CenterEnd).padding(end = 6.dp, top = 6.dp).size(150.dp)) }
            Column(Modifier.fillMaxWidth().padding(start = 15.dp, end = 160.dp, top = 11.dp, bottom = 13.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Ic(Icons.Rounded.EmojiEvents, 19, modifier = Modifier.padding(end = 6.dp)); T("Geschafft", 15, lines = 1) }
                if (r.moved > 0) { Big("${n0(r.moved)} kg", 44, weight = FontWeight.Bold); T("bewegt" + (r.diff?.takeIf { it >= 1 }?.let { ", ${n0(it)} kg mehr als ${r.previous?.let { p -> "am ${p.date.dayOfMonth}.${p.date.monthValue}." }}" } ?: ""), 15.5, weight = FontWeight.Medium) }
                else Big(setCount(s.sets.size), 44, weight = FontWeight.Bold)
                T("${s.minutes} min, ${setCount(s.sets.size)}", 16, weight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
            }
        }
        d.sportOn(s.date).firstOrNull { w -> w.entry?.ownEntry == false && w.start.atZone(zone).toInstant().let { SameWorkout.twice(it, it.plusSeconds(w.minutes * 60L), Instant.ofEpochMilli(s.start), Instant.ofEpochMilli(s.end)) } }?.let { w ->
            MindCard(Icons.Rounded.Watch, "Deine Uhr hat es auch", onClick = { acts.session(w) }) { T(listOfNotNull("${w.minutes} min", w.avgHr?.let { "Puls $it" }, w.kcal?.let { "$it kcal" }).joinToString(), 23, weight = FontWeight.Bold, lines = 1); T("Zusammengelegt, zählt nur einmal", 15.5, weight = FontWeight.Medium, lines = 1) }
        }
        if (r.best.isNotEmpty()) MindCard(Icons.AutoMirrored.Rounded.TrendingUp, if (r.best.size == 1) "Neuer Bestwert" else "Neue Bestwerte", look.card(Sun)) {
            r.best.take(4).forEach { (l, was, is_) -> Row(Modifier.fillMaxWidth().heightIn(min = 34.dp), verticalAlignment = Alignment.CenterVertically) { T(l.title, 17, weight = FontWeight.Bold, lines = 1, modifier = Modifier.weight(1f)); T("${kgText(is_)} kg", 19, weight = FontWeight.Bold, lines = 1); T("vorher ${kgText(was)}", 14.5, weight = FontWeight.Medium, lines = 1, modifier = Modifier.padding(start = 8.dp)) } }
        }
        MindCard(Icons.Rounded.FitnessCenter, "Kraft diese Woche") { T("${d.strengthDone} von ${d.strengthGoal}" + if (d.strengthDone >= d.strengthGoal) ", Ziel erreicht" else "", 24, weight = FontWeight.Bold, lines = 1) }
        val go = { acts.open("stretch:${Program.GYM.name}") }
        Row(Modifier.fillMaxWidth().tile(look.card(Rose), 26, "Dehnen", go).padding(start = 15.dp, end = 14.dp, top = 11.dp, bottom = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Row(verticalAlignment = Alignment.CenterVertically) { Ic(Icons.Rounded.SelfImprovement, 19, modifier = Modifier.padding(end = 6.dp)); T("Zum Runterkommen", 15, lines = 1) }; T("Dehnen, ${d.stretch.minutes(Program.GYM)} min", 25, weight = FontWeight.Bold, lines = 1) }
            Box(Modifier.size(50.dp).clip(CircleShape).background(look.s.accent), contentAlignment = Alignment.Center) { Ic(Icons.Rounded.PlayArrow, 30, look.s.onAccent) }
        }
    }
}

// ---------- Einstieg in den anderen Designs ----------

/** Streifen auf der Sportseite: der nächste Plan oder das laufende Training. */
@Composable
internal fun GymStrip(s: Skin, d: Dash, acts: Acts) {
    val r = d.gym.run; val p = r?.plan ?: d.gym.suggest()
    Row(Modifier.fillMaxWidth().heightIn(min = 68.dp).tile(s.box(p.color), s.radius, "Gym") { acts.open("gym:${p.name}") }.padding(horizontal = 15.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Ic(Icons.Rounded.FitnessCenter, 32, s.sign(p.color))
        Column(Modifier.weight(1f).padding(start = 12.dp)) { T(if (r != null) "Training läuft" else "Gym, ${p.label}", 20, s.ink, FontWeight.Bold, lines = 1); T(if (r != null) "${setCount(r.sets.size)} geschafft" else d.gym.lastOf(p)?.let { "zuletzt ${dayShort(it.date, d.today)}" } ?: "Sätze und Gewicht mitzählen", 15, s.ink, FontWeight.Medium, lines = 1) }
        Ic(Icons.Rounded.PlayArrow, 28, s.ink)
    }
}
