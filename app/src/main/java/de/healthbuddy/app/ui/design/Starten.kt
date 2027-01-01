package de.healthbuddy.app.ui.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Pool
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SportsVolleyball
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.gym.GymPlan
import de.healthbuddy.app.stretch.Program
import de.healthbuddy.app.trainer.LiveRun
import de.healthbuddy.app.trainer.RunLive
import de.healthbuddy.app.trainer.SwimPlan
import de.healthbuddy.app.trainer.TrainerWeek

/**
 * „Starten“: alle Trainings zum Mitmachen auf einer Seite, am Rad nach Sportart sortiert. Neue Programme und Trainer
 * kommen hierher und nicht auf die Sportseite; die zeigt nur, was gerade passt ([nextUp]).
 */

/** Etwas zum Loslegen. [key] bleibt gleich, daran hängt der Stern; [page] zeigt alles dazu, [go] beginnt sofort. */
internal class Offer(val key: String, val title: String, val kind: String, val size: String, val icon: ImageVector, val color: Color, val film: String?, val page: String, val label: String = "Starten", val go: (Acts) -> Unit) {
    /** Zum Vorschlag der Grund; dass es läuft, steht dort schon. */
    fun because(why: String) = if (size in RUNNING) why else "$why, $size"
    val start get() = if (label == PICK) Icons.Rounded.Add else Icons.Rounded.PlayArrow
    val sub get() = listOf(kind, size).filter { it.isNotEmpty() }.joinToString(", ")
}

private val RUNNING = setOf("läuft", "fertig gelaufen")
private const val PICK = "Übungen wählen"

/** Was hinter einem Schlüssel steckt; null, wenn es ihn nicht (mehr) gibt. */
internal fun Dash.offer(key: String, live: LiveRun? = null): Offer? {
    val id = key.substringAfter(':', "")
    return when (key.substringBefore(':')) {
        "stretch" -> Program.of(id)?.let { p -> val moves = stretch.moves(p); val none = moves.isEmpty()
            Offer(key, p.title, "Dehnen", if (none) "noch leer" else "${stretch.minutes(p)} min", p.icon, p.color, moves.firstOrNull()?.let { "dehnen/${it.name.lowercase()}" }, "stretch:$id", if (none) PICK else "Starten") { it.open(if (none) "stretchown" else "stretchrun:$id") }
        }
        "gym" -> GymPlan.of(id)?.let { p -> val lifts = gym.lifts(p); val none = lifts.isEmpty() && p != GymPlan.FREE; val run = gym.run
            Offer(key, p.title, "Gym", if (run?.plan == p) "läuft" else if (p == GymPlan.FREE) "du wählst" else if (none) "noch leer" else "${gym.minutes(p)} min", p.icon, p.color, (lifts.getOrNull(if (p.circuit) 1 else 0) ?: lifts.firstOrNull())?.film, "gym:$id", if (run != null) "Weiter trainieren" else if (none) PICK else "Starten") { it.open(if (run != null) "gymrun:${run.plan.name}" else if (none) "gymedit:$id" else "gymrun:$id") }
        }
        "run" -> { val s = trainer
            Offer(key, "Lauftrainer", "", if (live != null) (if (live.over) "fertig gelaufen" else "läuft") else if (s.run == null) "Ziel wählen" else if (s.hurt) "pausiert" else s.nextRun(today).size, Icons.AutoMirrored.Rounded.DirectionsRun, Mint, "lauf", "run",
                if (live != null) (if (live.over) "Lauf abschließen" else "Zum Lauf") else if (s.run == null) "Einrichten" else if (s.hurt) "Ansehen" else "Lauf starten") {
                if (live == null && (s.run == null || s.hurt)) it.open("run") else { if (live == null) it.trainer.start(); it.open("runlive") }
            }
        }
        "swim" -> { val none = trainer.swim == null
            Offer(key, "Schwimmtrainer", "", if (none) "Ziel wählen" else SwimPlan.m(trainer.nextSwim(today).meters), Icons.Rounded.Pool, Sky, "kraul", "swim", if (none) "Einrichten" else "Merkzettel öffnen") { it.open(if (none) "swim" else "swimcard") }
        }
        else -> null
    }
}

/** Was jetzt passt, als Schlüssel und mit dem Grund dafür. Feste Regeln, das Dringendste zuerst. */
internal fun Dash.nextUp(live: LiveRun? = null): Pair<String, String> {
    gym.run?.let { return "gym:${it.plan.name}" to "Gerade dabei" }
    if (live != null) return "run" to if (live.over) "Noch nicht ausgewertet" else "Gerade dabei"
    // Bis drei Stunden nach dem Sport, aber nur einmal
    val fit = stretchNow()
    if (fit.after && fit !in stretch.days[today].orEmpty()) return "stretch:${fit.name}" to "Passt zu deinem Training"
    openSport(this, today)?.let { p ->
        when {
            p.sport == TrainerWeek.RUN && !trainer.hurt -> return "run" to "Heute geplant"
            p.sport == TrainerWeek.SWIM -> return "swim" to "Heute geplant"
            sportOf(p.sport)?.strength == true -> return "gym:${gym.suggest().name}" to "Heute geplant"
        }
    }
    // Kraft nur vorschlagen, wenn man sie macht: nicht zwei Tage nacheinander, nicht müde und nicht nachts
    val lifted = allSport.filter { it.strength }.map { it.start.toLocalDate() } + gym.sessions.map { it.date }
    if (lifted.isNotEmpty() && lifted.none { it >= today.minusDays(1) } && sportOn(today).none { it.type != "Dehnen" } && strengthDone < strengthGoal && recovery != "niedrig" && now.hour in 7..20) return "gym:${gym.suggest().name}" to "Kraft $strengthDone von $strengthGoal diese Woche"
    val calm = if (fit.after) Program.suggest(today.atTime(now), null) else fit
    return "stretch:${calm.name}" to "Passt zur Uhrzeit"
}

/** Favoriten: mit Stern zuerst, dann zuletzt Gemachtes, dann ein paar zum Ausprobieren. Ohne Stern fehlt, was schon oben als Vorschlag steht. */
internal fun Dash.favorites(next: String, count: Int = 6): List<String> {
    val used = stretch.days.flatMap { (day, l) -> l.map { day to "stretch:${it.name}" } } + gym.sessions.map { it.date to "gym:${it.plan.name}" } + trainer.runs.map { it.date to "run" } + trainer.swims.map { it.date to "swim" }
    val marked = stars.filter { offer(it) != null }
    val more = (used.sortedByDescending { it.first }.map { it.second } + listOf("gym:${gym.suggest().name}", "run", "swim", "stretch:BACK", "stretch:OFFICE", "stretch:MORNING", "stretch:EVENING")).distinct().filter { it != next && it !in marked && offer(it) != null }
    return marked + more.take((count - marked.size).coerceAtLeast(marked.size % 2))
}

internal enum class StartSpot(val label: String, val icon: ImageVector, val color: Color, val tint: Color) {
    FAVORITES("Favoriten", Icons.Rounded.Star, Sun, Color(0xFFFFF4CF)), STRETCH("Dehnen", Icons.Rounded.SelfImprovement, Lavender, Color(0xFFEAE4FF)), RUN("Laufen", Icons.AutoMirrored.Rounded.DirectionsRun, Mint, Color(0xFFDDF6E7)),
    SWIM("Schwimmen", Icons.Rounded.Pool, Sky, Color(0xFFE0F0FF)), GYM("Gym", Icons.Rounded.FitnessCenter, Apricot, Color(0xFFFFE5DA)), MORE("Mehr", Icons.Rounded.SportsVolleyball, Rose, Color(0xFFFFE6F0)),
}

@Composable
internal fun StartPage(page: String, d: Dash, acts: Acts) {
    var at by rememberSaveable(page) { mutableStateOf(StartSpot.entries.firstOrNull { it.name == page.substringAfter(':', "") } ?: StartSpot.FAVORITES) }
    val look = LocalMind.current; val live = RunLive.run; val (next, why) = d.nextUp(live)
    val top = when (at) { StartSpot.FAVORITES -> next; StartSpot.STRETCH -> "stretch:${d.stretchNow().name}"; StartSpot.RUN -> "run"; StartSpot.SWIM -> "swim"; StartSpot.GYM -> "gym:${(d.gym.run?.plan ?: d.gym.suggest()).name}"; StartSpot.MORE -> null }?.let { d.offer(it, live) }
    val go = { if (top != null) top.go(acts) else acts.addSport(null, null) }
    val label = top?.label ?: "Training eintragen"; val icon = top?.start ?: Icons.Rounded.Add
    val value = { s: StartSpot -> when (s) { StartSpot.STRETCH -> "${Program.entries.size}"; StartSpot.GYM -> "${GymPlan.entries.size}"; StartSpot.RUN -> if (d.trainer.run != null) d.trainer.nextRun(d.today).size else ""; StartSpot.SWIM -> if (d.trainer.swim != null) SwimPlan.m(d.trainer.nextSwim(d.today).meters) else ""; else -> "" } }
    MindFrame(
        if (at == StartSpot.FAVORITES) "Starten" else if (at == StartSpot.MORE) "Mehr Sport" else at.label, at.tint, acts.back, place = at,
        wheel = look.wheel?.let { w -> { bg -> Wheel(StartSpot.entries.map { Spoke(it.label, it.icon, it.color, value = value(it)) }, at.ordinal, { at = StartSpot.entries[it] }, icon, label, go, look = w, ground = bg) } },
        bottom = { MainButton(label, icon, go) },
    ) {
        if (look.wheel == null) Chips(StartSpot.entries, setOf(at), { it.label }) { at = it }
        if (top != null) Start(top.title, if (at == StartSpot.FAVORITES) top.because(why) else top.sub.replaceFirstChar { it.uppercase() }, label, icon, go)
        when (at) {
            StartSpot.FAVORITES -> { Offers(d.favorites(next), d, acts, live); Later(acts) }
            StartSpot.STRETCH -> Offers(Program.entries.map { "stretch:${it.name}" }, d, acts, live)
            StartSpot.GYM -> {
                Offers(GymPlan.entries.map { "gym:${it.name}" } + "stretch:GYM", d, acts, live)
                Pair2 { Way(Icons.Rounded.AddPhotoAlternate, "EGYM", "Einlesen", "vom Bildschirmfoto") { acts.open("gym:PHOTO") }; Way(Icons.AutoMirrored.Rounded.TrendingUp, "Kraft", "Verlauf", "aus den Krafttests") { acts.open("gym:MAX") } }
            }
            StartSpot.RUN -> Trainer(true, d, acts, live)
            StartSpot.SWIM -> Trainer(false, d, acts, live)
            StartSpot.MORE -> {
                T("Dafür gibt es noch keinen Trainer. Die Uhr zählt mit, ohne Uhr trägst du es danach ein.", 15.5, weight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 6.dp))
                val led = setOf("gym", TrainerWeek.RUN, TrainerWeek.SWIM, "dehnen")
                d.recentSports.filter { it.key !in led }.chunked(2).forEach { two -> Pair2 {
                    two.forEach { s -> Box(Modifier.weight(1f)) { Kachel(look.plain(), sportIcon(s.key), s.name, "Eintragen", "nach dem Sport", big = 25, onClick = { acts.addSport(s, null) }) } }
                    if (two.size == 1) Box(Modifier.weight(1f))
                } }
                Later(acts)
            }
        }
    }
}

/** Plan, Fortschritt, Ziel und Uhr eines Trainers, dazu das passende Dehnen. */
@Composable
private fun Trainer(run: Boolean, d: Dash, acts: Acts, live: LiveRun?) {
    val page = if (run) "run" else "swim"; val set = if (run) d.trainer.run != null else d.trainer.swim != null
    if (set) Course(run, d)
    Pair2 { Way(Icons.Rounded.CalendarMonth, "Plan", "Deine Woche", if (set) "und alle Stufen" else "nach dem Ziel") { acts.open("$page:PLAN") }; Way(Icons.AutoMirrored.Rounded.TrendingUp, "Fortschritt", if (run) "Alle Läufe" else "Alle Bahnen", "im Vergleich") { acts.open("$page:WAY") } }
    Pair2 { Way(Icons.Rounded.Flag, "Ziel", (if (run) d.trainer.run?.short else d.trainer.swim?.short) ?: "Wählen", if (set) "ändern" else "dann geht es los") { acts.open("$page:GOAL") }
        if (run) Way(Icons.Rounded.Watch, "Uhr", "So geht es", "Plan auf der Uhr") { acts.open("run:WATCH") } else Way(Icons.Rounded.Gesture, "Technik", "Üben", "mit Figur") { acts.open("swimdrill") } }
    Offers(listOf(if (run) "stretch:AFTER" else "stretch:SWIM"), d, acts, live)
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Way(icon: ImageVector, label: String, value: String, sub: String, onClick: () -> Unit) = Box(Modifier.weight(1f)) { Kachel(LocalMind.current.plain(), icon, label, value, sub, big = 25, onClick = onClick) }

/** Ohne Uhr trainiert: von Hand eintragen. */
@Composable
private fun Later(acts: Acts) = Box(Modifier.fillMaxWidth().height(cell().dp)) { Kachel(LocalMind.current.plain(), Icons.Rounded.Edit, "Nachtragen", "Schon trainiert?", "Ohne Uhr gemacht, hier eintragen", big = 25, onClick = { acts.addSport(null, null) }) }

@Composable
private fun Offers(keys: List<String>, d: Dash, acts: Acts, live: LiveRun?) = keys.mapNotNull { d.offer(it, live) }.chunked(2).forEach { two ->
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SPACE.dp)) { two.forEach { OfferTile(it, it.key in d.stars, acts, Modifier.weight(1f)) }; if (two.size == 1) Box(Modifier.weight(1f)) }
}

/** Ein Programm: Der runde Knopf startet, der Stern merkt es vor, ein Tipp daneben zeigt alles dazu. */
@Composable
private fun OfferTile(o: Offer, star: Boolean, acts: Acts, modifier: Modifier) {
    val look = LocalMind.current; val s = look.s
    // Große Schrift: Der Stern rutscht neben den Startknopf, damit der Name ganz hinpasst
    val big = LocalDensity.current.fontScale > 1.2f
    Box(modifier.height(116.tall()).tile(look.plain(), 26, "${o.title} ansehen") { acts.open(o.page) }) {
        Shape(o, Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 6.dp).width(if (big) 64.dp else 88.dp).height((if (big) 46 else 66).tall()))
        Column(Modifier.fillMaxSize().padding(start = 14.dp, top = 9.dp, bottom = 10.dp)) {
            T(o.title, 17, weight = FontWeight.Bold, lines = if (big && ' ' in o.title) 2 else 1, modifier = Modifier.padding(end = if (big) 10.dp else 42.dp)); T(o.sub, 14.5, weight = FontWeight.Medium, lines = 1, line = 18, modifier = Modifier.padding(end = 10.dp))
            Filler()
            IconBox(o.start, "${o.title}: ${o.label}", 42, 21, s.accent, s.onAccent, 26) { o.go(acts) }
        }
        Box((if (big) Modifier.align(Alignment.BottomStart).padding(start = 58.dp, bottom = 9.dp) else Modifier.align(Alignment.TopEnd)).size(44.dp).tile(Color.Transparent, 22, if (star) "${o.title} aus den Favoriten nehmen" else "${o.title} zu den Favoriten") { acts.star(o.key) }, contentAlignment = Alignment.Center) {
            Ic(if (star) Icons.Rounded.Star else Icons.Rounded.StarBorder, 23, if (star) s.ink else s.ink.copy(alpha = .45f), label = if (star) "Favorit" else "Kein Favorit")
        }
    }
}

/** Die Figur zum Programm, sonst sein Zeichen. */
@Composable
private fun Shape(o: Offer, modifier: Modifier) = when (o.film) {
    null -> Box(modifier, contentAlignment = Alignment.CenterEnd) { Ic(o.icon, 44, modifier = Modifier.padding(end = 8.dp), color = LocalMind.current.s.ink.copy(alpha = .3f)) }
    "lauf", "kraul" -> Still(o.film, modifier)
    else -> FigureStill(o.film, modifier)
}

// ---------- Auf der Sportseite ----------

/** Kachel „Jetzt dran“. */
@Composable
internal fun NowTile(wide: Boolean, tall: Boolean, d: Dash, acts: Acts, c: Color) {
    val live = RunLive.run; val (key, why) = d.nextUp(live); val o = d.offer(key, live) ?: return
    val ink = LocalRad.current.ink; val go = { o.go(acts) }
    val figure: @Composable BoxScope.() -> Unit = {
        if (tall) Shape(o, Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 8.dp).then(if (wide) Modifier.width(150.dp).fillMaxHeight(.64f) else Modifier.width(74.dp).fillMaxHeight(.42f)))
        else IconBox(Icons.Rounded.PlayArrow, o.label, if (wide) 52 else 42, 26, ink, Color.White, 28, Modifier.align(if (wide) Alignment.CenterEnd else Alignment.TopEnd).padding(end = if (wide) 14.dp else 10.dp, top = if (wide) 0.dp else 10.dp), go)
    }
    Kachel(c, Brick.NOW.icon, Brick.NOW.label, o.title, if (wide) o.because(why) else o.size, big = if (wide) 29 else 24, onClick = { acts.open(o.page) }, end = figure) {
        if (tall) { Filler(); if (wide) Row { TileButton(o.label, Icons.Rounded.PlayArrow, onClick = go) } else IconBox(Icons.Rounded.PlayArrow, o.label, 48, 24, ink, Color.White, 28, onClick = go) }
    }
}

/** Derselbe Vorschlag als Streifen in den Designs ohne Kacheln. */
@Composable
internal fun NowStrip(s: Skin, d: Dash, acts: Acts) {
    val live = RunLive.run; val (key, why) = d.nextUp(live); val o = d.offer(key, live) ?: return
    Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).tile(s.box(o.color), s.radius, "${o.title} ansehen") { acts.open(o.page) }.padding(start = 15.dp, end = 11.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Ic(o.icon, 32, s.sign(o.color))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) { T(o.title, 20, s.ink, FontWeight.Bold, lines = 1); T(o.because(why), 15, s.ink, FontWeight.Medium, lines = 1) }
        IconBox(Icons.Rounded.PlayArrow, o.label, 48, 24, s.accent, s.onAccent, 28) { o.go(acts) }
    }
}
