package de.healthbuddy.app

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import de.healthbuddy.app.analysis.Feel
import de.healthbuddy.app.analysis.Workout
import de.healthbuddy.app.plan.WeekPlan
import de.healthbuddy.app.trainer.*
import de.healthbuddy.app.ui.AppDesign
import de.healthbuddy.app.ui.AppTheme
import de.healthbuddy.app.ui.HealthBuddyTheme
import de.healthbuddy.app.ui.design.Acts
import de.healthbuddy.app.ui.design.Dash
import de.healthbuddy.app.ui.design.DesignPage
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import de.healthbuddy.app.ui.design.TrainerActs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Rule
import org.junit.Test
import java.time.ZoneId

/** Bilder von Lauf- und Schwimmtrainer mit erfundenen Werten: jede Seite, jedes Design, große Schrift. */
class TrainerShotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 1133, screenHeight = 2516), maxPercentDifference = 100.0)

    @After fun back() { AppTheme.design = AppDesign.CLASSIC; RunLive.clear() }

    private val today = DesignSamples().full.today
    private fun ms(daysAgo: Long) = today.minusDays(daysAgo).atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val state = TrainerState(
        run = RunGoal.START, runFrom = ms(12), swim = SwimGoal.KM1, swimFrom = ms(12), swimLevel = SwimLevel.LITTLE,
        runs = listOf(11L, 8L, 4L, 1L).mapIndexed { i, d -> RunLog(ms(d), RunGoal.START, i / 2, (8L + 2 * i) * 60_000, true, Feel.GOOD, Pain.NO) },
        swims = listOf(10L, 3L).map { SwimLog(ms(it), SwimGoal.KM1, 0, 500, false, Part.ALL, Feel.GOOD) },
    )
    private fun dash(s: TrainerState, l: List<Workout> = TrainingSamples.swim.dropLast(1)): Dash = DesignSamples().full.copy(trainer = s, trainings = l, workouts = emptyList(), plan = planTrainerWeek(WeekPlan(), s, l, today))
    private val full = dash(state)
    private val hurt = state.copy(runs = state.runs.dropLast(1) + state.runs.last().copy(pain = Pain.YES))

    private fun size(font: Float, high: Int = 2516) = paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 1133, screenHeight = high, fontScale = font))
    private fun shot(name: String, design: AppDesign, page: String, d: Dash = full) { AppTheme.design = design; paparazzi.snapshot("trainer_$name") { HealthBuddyTheme { DesignPage(design, page, d, Acts()) } } }
    private val views = listOf("GOAL", "TODAY", "PLAN", "WAY", "WATCH")
    private val pages = views.flatMap { listOf("run:$it", "swim:$it") } + listOf("swimcard", "swimdrill:KICK", "swimdrill:SIDE", "swimdone", "trainerrules", "trainerwatch:run", "trainerwatch:swim")

    private fun wheel(font: Float) { size(font); pages.forEach { shot("rad_${it.replace(":", "_")}_${(font * 100).toInt()}", AppDesign.KACHELRAD, it) }; live("rad_${(font * 100).toInt()}", AppDesign.KACHELRAD) }
    @Test fun rad_normal() = wheel(1f)
    @Test fun rad_gross() = wheel(1.3f)
    @Test fun rad_riesig() = wheel(1.5f)

    /** Der Puls am Ende gehört zu diesem Lauf, nicht zu einem anderen vom selben Tag. */
    @Test fun puls_nur_vom_selben_lauf() {
        val zone = java.time.ZoneId.systemDefault(); val at = today.atTime(18, 30); val start = at.atZone(zone).toInstant().toEpochMilli()
        val early = Workout("Joggen", "", today.atTime(17, 0), 45, hrPerMin = List(45) { 132 }); val same = early.copy(start = at.minusMinutes(1), minutes = 31, hrPerMin = List(31) { 140 })
        assertEquals(null, watchOfRun(listOf(early), start, 60_000)); assertEquals(null, watchOfRun(listOf(early), start, 0))
        assertEquals(same, watchOfRun(listOf(early, same), start, 29 * 60_000L))
    }

    /** Unterwegs: laufen, gehen, Pause und der Abschluss. */
    private fun live(name: String, design: AppDesign) {
        val step = state.nextRun(today); val plan = RunPlan(step); val runs = plan.legs.filter { it.pace.run }; val walk = plan.legs.first { it.from > runs[1].from && !it.pace.run }
        fun at(ms: Long, on: Boolean = true) = LiveRun(RunClock(plan, ms, 0L, on, ms / 2, ms), RunGoal.START, step.let { state.runPlace(today).step }, false, ms(0))
        fun put(n: String, r: LiveRun, d: Dash = full) { RunLive.run = r; shot("${name}_live_$n", design, "runlive", d) }
        put("laufen", at(runs[3].from + 40_000, false)); put("gehen", at(walk.from + 40_000, false))
        val end = at(plan.total, false).copy(ended = true)
        put("fertig", end, dash(state.ran(RunLog(end.start, RunGoal.START, end.step, end.clock.ran, true, Feel.GOOD, Pain.NO))))
        RunLive.clear()
    }

    private fun long(design: AppDesign, font: Float) { size(font, 5200); val n = "${design.name.lowercase()}_${(font * 100).toInt()}"
        pages.forEach { shot("${n}_${it.replace(":", "_")}", design, it) }; size(font); live(n, design) }
    @Test fun cockpit() = long(AppDesign.COCKPIT, 1f)
    @Test fun cockpit_gross() = long(AppDesign.COCKPIT, 1.3f)
    @Test fun bausteine() = long(AppDesign.BAUSTEINE, 1f)
    @Test fun klassisch() = long(AppDesign.CLASSIC, 1.3f)
    @Test fun drehrad() { listOf("run:TODAY", "swim:TODAY", "run:PLAN", "swimdrill:BREATH").forEach { shot("drehrad_${it.replace(":", "_")}", AppDesign.DREHRAD, it) }; live("drehrad", AppDesign.DREHRAD) }

    @Test fun raender() { size(1f, 4200)
        shot("rand_leer_run", AppDesign.KACHELRAD, "run", dash(TrainerState(), emptyList())); shot("rand_leer_swim", AppDesign.KACHELRAD, "swim", dash(TrainerState(), emptyList()))
        shot("rand_leer_plan", AppDesign.KACHELRAD, "run:PLAN", dash(TrainerState(), emptyList())); shot("rand_leer_way", AppDesign.KACHELRAD, "run:WAY", dash(TrainerState(), emptyList())); shot("rand_leer_wayswim", AppDesign.KACHELRAD, "swim:WAY", dash(TrainerState(), emptyList()))
        shot("rand_schmerz", AppDesign.KACHELRAD, "run", dash(hurt)); shot("rand_uhr_schwimmen", AppDesign.KACHELRAD, "swimdone", dash(state, TrainingSamples.swim))
        val done = state.copy(runs = state.runs + (0..23).map { RunLog(ms(1) + it, RunGoal.START, it / 2, 1_800_000, true, Feel.EASY, Pain.NO) })
        shot("rand_ziel", AppDesign.KACHELRAD, "run", dash(done)); shot("rand_naechstes", AppDesign.COCKPIT, de.healthbuddy.app.ui.design.trainingPage(TrainingSamples.swim.last()), dash(state, TrainingSamples.swim))
    }

    @Test fun lauf_uebersteht_das_ende_der_app() {
        RunGoal.entries.forEach { g -> listOf(false, true).forEach { easy ->
            val plan = RunPlan(if (easy) RunGoal.easy(2) else g.steps[2]); val r = LiveRun(RunClock(plan, plan.total, 0, false, 500_000, 700_000), g, 2, easy, 1_000, ended = true)
            val back = LiveRun.read(r.save())!!
            assertEquals(r.save(), back.save()); assertEquals(plan.total, back.plan.total); assertTrue(back.over); assertEquals(r.clock.enough, back.clock.enough)
        } }
        listOf(null, "", "x;1").forEach { assertEquals(null, LiveRun.read(it)) }
    }

    /** Alles Antippbare führt irgendwohin, nichts stürzt ab, und jeder neue Stand lässt sich speichern und planen. */
    @Test fun antippen() { AppTheme.design = AppDesign.KACHELRAD; pages.forEach { page ->
        val got = mutableListOf<String>(); val found = mutableListOf<() -> Unit>()
        val change = { s: TrainerState, again: Boolean -> assertEquals(s, TrainerState.fromJson(s.toJson())); planTrainerWeek(full.plan, s, full.trainings, today, again); got += "change"; Unit }
        val a = Acts(explain = { _, t, x -> got += "explain"; assertTrue(t.isNotBlank() && "null" !in x) }, plan = { got += "plan" }, open = { got += it }, classic = { got += it }, share = { assertTrue("Bahnen" in it); got += "share" }, session = { got += "session" }, back = { got += "back" },
            trainer = TrainerActs(change = change, start = { got += "start" }, swam = { m, min -> assertTrue(m > 0 && min >= 5); got += "swam" }, print = { _, h -> assertTrue("null" !in h); got += "print" }))
        paparazzi.snapshot("trainer_tipp_${page.replace(":", "_")}") { HealthBuddyTheme { val view = LocalView.current as ViewRootForTest
            Box(Modifier.drawWithContent { drawContent(); found.clear(); clicks(view.semanticsOwner.unmergedRootSemanticsNode, found) }) { DesignPage(AppDesign.KACHELRAD, page, full, a) } } }
        assertEquals("$page: Zeichnen allein löst nichts aus", emptyList<String>(), got.toList())
        found.toList().forEach { it() }
        assertTrue(page, got.isNotEmpty())
        when (page) { "run:TODAY" -> assertTrue("start" in got && "runlive" in got); "swimcard" -> assertTrue(listOf("print", "share", "swimdone").all { it in got }); "swimdone" -> assertTrue("change" in got); "run:GOAL" -> assertTrue(got.count { it == "change" } >= 3) }
    } }
    private fun clicks(n: SemanticsNode, to: MutableList<() -> Unit>) {
        n.config.getOrNull(SemanticsActions.OnClick)?.action?.let { a -> to += { a() } }
        n.children.forEach { clicks(it, to) }
    }
}
