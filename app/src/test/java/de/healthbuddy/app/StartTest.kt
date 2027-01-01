package de.healthbuddy.app

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import de.healthbuddy.app.analysis.Workout
import de.healthbuddy.app.gym.GymPlan
import de.healthbuddy.app.gym.GymSession
import de.healthbuddy.app.gym.GymState
import de.healthbuddy.app.plan.PlanItem
import de.healthbuddy.app.plan.PlanKind
import de.healthbuddy.app.plan.WeekPlan
import de.healthbuddy.app.stretch.Program
import de.healthbuddy.app.stretch.StretchState
import de.healthbuddy.app.analysis.Feel
import de.healthbuddy.app.trainer.Pain
import de.healthbuddy.app.trainer.RunGoal
import de.healthbuddy.app.trainer.RunLog
import de.healthbuddy.app.trainer.SwimGoal
import de.healthbuddy.app.trainer.TrainerState
import de.healthbuddy.app.ui.AppDesign
import de.healthbuddy.app.ui.AppTheme
import de.healthbuddy.app.ui.design.Acts
import de.healthbuddy.app.ui.design.Area
import de.healthbuddy.app.ui.design.Board
import de.healthbuddy.app.ui.design.Boards
import de.healthbuddy.app.ui.design.Brick
import de.healthbuddy.app.ui.design.Dash
import de.healthbuddy.app.ui.design.DesignPage
import de.healthbuddy.app.ui.design.StartSpot
import de.healthbuddy.app.ui.design.Tile
import de.healthbuddy.app.ui.design.favorites
import de.healthbuddy.app.ui.design.nextUp
import de.healthbuddy.app.ui.design.offer
import de.healthbuddy.app.ui.theme.HealthBuddyTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Was „Jetzt dran“ vorschlägt, Favoriten und der Umzug der alten Sportseite. */
class StartTest {
    private val day = LocalDate.of(2027, 1, 6) // Mittwoch
    private val noon = Dash(today = day, now = LocalTime.of(12, 0))
    private fun ms(ago: Long) = day.minusDays(ago).atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private fun lift(ago: Long) = GymState(sessions = listOf(GymSession(ms(ago), ms(ago) + 2_400_000, GymPlan.A, emptyList())))
    private fun planned(sport: String) = WeekPlan(listOf(PlanItem(1, day, PlanKind.SPORT, sport = sport, minutes = 30, at = 18 * 60)))
    private val volley = Workout("Volleyball", "", day.atTime(10, 0), 90)

    @Test fun ohne_daten_nach_der_uhrzeit() {
        assertEquals("stretch:OFFICE" to "Passt zur Uhrzeit", noon.nextUp())
        assertEquals("stretch:MORNING", noon.copy(now = LocalTime.of(7, 0)).nextUp().first)
    }

    @Test fun nach_dem_sport_einmal_dehnen() {
        val d = noon.copy(trainings = listOf(volley))
        assertEquals("stretch:VOLLEY", d.nextUp().first)
        assertEquals("stretch:OFFICE", d.copy(stretch = StretchState().did(Program.VOLLEY, day)).nextUp().first)
    }

    @Test fun geplantes_vor_kraft_und_laufendes_zuerst() {
        val t = TrainerState(run = RunGoal.START, swim = SwimGoal.KM1); val d = noon.copy(gym = lift(3), trainer = t)
        assertEquals("gym:B" to "Kraft 0 von 2 diese Woche", d.nextUp())
        assertEquals("run", d.copy(plan = planned("laufen")).nextUp().first)
        assertEquals("swim", d.copy(plan = planned("schwimmen")).nextUp().first)
        assertEquals("gym:EGYM", d.copy(plan = planned("laufen"), gym = lift(3).begin(GymPlan.EGYM, ms(0))).nextUp().first)
        val hurt = t.copy(runs = listOf(RunLog(ms(2), RunGoal.START, 0, 1_000, true, Feel.HARD, Pain.YES)))
        assertEquals("gym:B", d.copy(plan = planned("laufen"), trainer = hurt).nextUp().first)
    }

    @Test fun kraft_nur_wenn_es_passt() {
        assertEquals("stretch:OFFICE", noon.copy(gym = lift(1)).nextUp().first)
        assertEquals("stretch:OFFICE", noon.copy(gym = lift(3), strengthDone = 2).nextUp().first)
        assertEquals("stretch:EVENING", noon.copy(gym = lift(3), now = LocalTime.of(22, 0)).nextUp().first)
    }

    @Test fun favoriten_zuerst_dann_zuletzt_gemachtes() {
        val d = noon.copy(stars = listOf("swim", "stretch:BACK", "gibt:esnicht"), gym = lift(2), stretch = StretchState().did(Program.SWIM, day))
        assertEquals(listOf("swim", "stretch:BACK", "stretch:SWIM", "gym:A"), d.favorites("stretch:OFFICE").take(4))
        assertEquals(6, d.favorites("stretch:OFFICE").size)
        assertFalse("run" in d.favorites("run")); assertTrue("swim" in d.favorites("swim"))
        val all = Program.entries.map { "stretch:${it.name}" }
        assertEquals(all, noon.copy(stars = all).favorites("run").take(9)) // mehr Sterne als Plätze: alle bleiben
        assertNull(d.offer("gibt:esnicht"))
    }

    @Test fun ein_tipp_fuehrt_ans_ziel() {
        fun of(d: Dash, key: String) = mutableListOf<String>().also { l -> d.offer(key)!!.go(Acts(open = { l += it })) }.single()
        assertEquals("run", of(noon, "run")); assertEquals("swim", of(noon, "swim")); assertEquals("stretchown", of(noon, "stretch:OWN")); assertEquals("gymedit:OWN", of(noon, "gym:OWN"))
        val t = noon.copy(trainer = TrainerState(run = RunGoal.START, swim = SwimGoal.KM1))
        assertEquals("runlive", of(t, "run")); assertEquals("swimcard", of(t, "swim")); assertEquals("stretchrun:BACK", of(t, "stretch:BACK")); assertEquals("gymrun:A", of(t, "gym:A"))
        // Läuft schon ein Training, führt jeder Plan dorthin
        assertEquals("gymrun:B", of(t.copy(gym = GymState().begin(GymPlan.B, 1)), "gym:A"))
    }

    @Test fun eigene_sportseite_zieht_einmal_um() {
        val mine = "FOOD=MEALS:2x3;SPORT=SPORT:2x2,GYM:2x1,STEPS:1x1,RUN:1x1,STRETCH:2x1,SWIM:1x1"
        val moved = Boards.load(mine); val b = Boards.fromText(moved)
        assertEquals(listOf(Brick.NOW, Brick.SPORT, Brick.STEPS), b.of(Area.SPORT).tiles.map { it.kind })
        assertEquals(2, b.of(Area.SPORT).tiles[1].w)
        assertEquals(listOf(Brick.MEALS), b.of(Area.FOOD).tiles.map { it.kind })
        // Danach darf man Gym wieder dazulegen und „Jetzt dran“ wegnehmen
        val own = b.with(Area.SPORT, Board(listOf(Tile(Brick.GYM)))).toText()
        assertEquals(own, Boards.load(Boards.store(own)))
        assertEquals("", Boards.store("")); assertEquals("", Boards.load("")); assertEquals(6, Area.SPORT.start.tiles.size)
    }
}

/** Bilder der Seite „Starten“ und der neuen Sportseite in jedem Design. */
class StartShotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 1133, screenHeight = 2516), maxPercentDifference = 100.0)

    @After fun back() { AppTheme.design = AppDesign.CLASSIC }

    private val base = DesignSamples().full
    private val full = base.copy(
        stars = listOf("stretch:OFFICE", "gym:A"), trainer = TrainerState(run = RunGoal.START, swim = SwimGoal.KM1), gym = GymState(sessions = listOf(3L, 5L).map { ago ->
            val at = base.today.minusDays(ago).atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(); GymSession(at, at + 2_400_000, if (ago == 3L) GymPlan.A else GymPlan.B, emptyList()) }.sortedBy { it.start }),
    )
    private fun shot(name: String, design: AppDesign, page: String, d: Dash = full) { AppTheme.design = design; paparazzi.snapshot("starten_$name") { HealthBuddyTheme { DesignPage(design, page, d, Acts()) } } }
    private fun size(font: Float, high: Int = 2516) = paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 1133, screenHeight = high, fontScale = font))

    private fun rad(font: Float) { size(font); val n = (font * 100).toInt(); shot("rad_${n}_sport", AppDesign.KACHELRAD, "sport"); StartSpot.entries.forEach { shot("rad_${n}_${it.name.lowercase()}", AppDesign.KACHELRAD, "start:${it.name}") } }
    @Test fun rad_normal() = rad(1f)
    @Test fun rad_gross() = rad(1.3f)
    @Test fun rad_riesig() = rad(1.5f)
    @Test fun andere() = AppDesign.entries.filter { it != AppDesign.KACHELRAD }.forEach { x -> size(if (x == AppDesign.COCKPIT) 1.3f else 1f, 3600); val n = x.name.lowercase()
        if (x != AppDesign.CLASSIC) shot("${n}_sport", x, "sport"); listOf("start", "start:STRETCH", "start:RUN", "start:GYM").forEach { shot("${n}_${it.replace(":", "_")}", x, it) } }
    @Test fun raender() { val empty = DesignSamples().dash(false)
        shot("leer_sport", AppDesign.KACHELRAD, "sport", empty); StartSpot.entries.forEach { shot("leer_${it.name.lowercase()}", AppDesign.KACHELRAD, "start:${it.name}", empty) }
        shot("laeuft", AppDesign.KACHELRAD, "sport", full.copy(gym = full.gym.begin(GymPlan.B, 1)))
    }
}
