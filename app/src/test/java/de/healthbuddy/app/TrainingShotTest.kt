package de.healthbuddy.app

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import de.healthbuddy.app.analysis.DayValue
import de.healthbuddy.app.analysis.SportAnalysis
import de.healthbuddy.app.analysis.TrainingNote
import de.healthbuddy.app.analysis.TrainingNotes
import de.healthbuddy.app.analysis.Workout
import de.healthbuddy.app.analysis.startMs
import de.healthbuddy.app.ui.AppDesign
import de.healthbuddy.app.ui.AppTheme
import de.healthbuddy.app.ui.HealthBuddyTheme
import de.healthbuddy.app.ui.design.Acts
import de.healthbuddy.app.ui.design.Dash
import de.healthbuddy.app.ui.design.DesignPage
import de.healthbuddy.app.ui.design.trainingPage
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Bilder der Trainingsseite mit erfundenen Werten: jede Ansicht, jede Art Sport, jedes Design, große Schrift. */
class TrainingShotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 1133, screenHeight = 2516), maxPercentDifference = 100.0)
    private val s = TrainingSamples

    @After fun back() { AppTheme.design = AppDesign.CLASSIC }

    private fun dash(l: List<Workout>, notes: TrainingNotes = TrainingNotes()): Dash = DesignSamples().full.copy(
        trainings = l, workouts = emptyList(), days = emptyMap(), notes = notes, readiness = null, plan = de.healthbuddy.app.plan.WeekPlan(),
        sport = SportAnalysis.analyze(l, (0L..6L).map { DayValue(s.today.minusDays(it), 58.0) }, emptyList(), 40, s.today),
    )
    private val sports = listOf("schwimmen" to dash(s.swim), "laufband" to dash(s.run), "volleyball" to dash(s.ball), "gym" to dash(s.gym), "rudern" to dash(s.row), "ohnestrecke" to dash(s.swim.map { it.copy(distanceKm = null, laps = emptyList(), style = null) }))
    private val acts = Acts()

    private fun size(font: Float, high: Int = 2516) = paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 1133, screenHeight = high, fontScale = font))

    /** Antippen in der echten Oberfläche, damit jede Ansicht so entsteht wie auf dem Handy. */
    private fun shot(name: String, design: AppDesign, d: Dash, view: Int = 0, info: Boolean = false) {
        AppTheme.design = design
        paparazzi.snapshot("training_$name") { HealthBuddyTheme { de.healthbuddy.app.ui.design.TrainingStart(view, info) { DesignPage(design, trainingPage(d.trainings.last()), d, acts) } } }
    }

    private fun wheel(font: Float) { size(font); val f = (font * 100).toInt(); sports.forEach { (n, d) -> (0..4).forEach { v -> if (font == 1f || n in setOf("schwimmen", "volleyball", "ohnestrecke")) shot("rad_${n}_${v + 1}_$f", AppDesign.KACHELRAD, d, v) } } }
    @Test fun rad_normal() = wheel(1f)
    @Test fun rad_gross() = wheel(1.3f)
    @Test fun rad_riesig() = wheel(1.5f)

    @Test fun rad_uhr() = sports.take(2).forEach { (n, d) -> shot("rad_${n}_uhr", AppDesign.KACHELRAD, d, info = true) }
    /** Haken nur bei Werten der Uhr; selbst Gewähltes heißt „von dir“, auch bei großer Schrift. */
    @Test fun herkunft() { val w = s.swim.last()
        val own = dash(s.swim, TrainingNotes(listOf(TrainingNote(w.startMs, w.type, 1450, de.healthbuddy.app.analysis.SwimStyle.BREAST))))
        listOf(1f, 1.3f, 1.5f).forEach { f -> size(f); val p = (f * 100).toInt(); shot("uhr_haken_$p", AppDesign.KACHELRAD, sports[0].second, info = true); shot("uhr_vondir_$p", AppDesign.KACHELRAD, own, info = true) }
    }
    @Test fun drehrad() = (0..4).forEach { shot("drehrad_schwimmen_${it + 1}", AppDesign.DREHRAD, sports[0].second, it) }

    @Test fun lang() = listOf(1f, 1.3f).forEach { f -> size(f, 8600); listOf(AppDesign.COCKPIT, AppDesign.BAUSTEINE, AppDesign.CLASSIC).forEach { x -> sports.filter { f == 1f || it.first == "schwimmen" }.forEach { (n, d) -> if (x == AppDesign.COCKPIT || n == "schwimmen") shot("lang_${x.name.lowercase()}_${n}_${(f * 100).toInt()}", x, d) } } }

    @Test fun raender() {
        val d = sports[0].second; val w = s.swim.last()
        shot("rand_ohnezahlen", AppDesign.KACHELRAD, sports[1].second.copy(simple = true))
        shot("rand_ohnepuls", AppDesign.KACHELRAD, dash(s.swim.map { it.copy(hrPerMin = emptyList()) }), 1)
        shot("rand_zweites", AppDesign.KACHELRAD, dash(s.run.takeLast(2)), 2)
        shot("rand_weg", AppDesign.KACHELRAD, d.copy(trainings = listOf(w.copy(start = w.start.minusDays(1))), notes = TrainingNotes(listOf(TrainingNote(w.startMs, w.type, 1500)))))
    }

    /** Alles Antippbare führt irgendwohin, nichts stürzt ab. */
    @Test fun antippen() = sports.forEach { (n, d) -> (0..4).forEach { v ->
        AppTheme.design = AppDesign.KACHELRAD
        val got = mutableListOf<String>(); val found = mutableListOf<() -> Unit>()
        val a = Acts(session = { got += "session" }, explain = { _, t, x -> got += "explain"; assertTrue(t.isNotBlank() && "null" !in x) }, plan = { got += "plan" }, open = { got += it }, ask = { got += "ask" }, noteTraining = { got += "note" }, back = { got += "back" })
        paparazzi.snapshot("training_tipp_${n}_$v") { HealthBuddyTheme { val view = LocalView.current as ViewRootForTest
            Box(Modifier.drawWithContent { drawContent(); found.clear(); clicks(view.semanticsOwner.unmergedRootSemanticsNode, found) }) { de.healthbuddy.app.ui.design.TrainingStart(v, false) { DesignPage(AppDesign.KACHELRAD, trainingPage(d.trainings.last()), d, a) } }
        } }
        found.toList().forEach { it() }
        assertTrue("$n $v", got.isNotEmpty())
        if (v == 0) assertTrue("$n: Gefühl", got.count { it == "note" } >= 3)
        if (v == 3) assertTrue("$n: planen", "plan" in got)
    } }
    private fun clicks(n: SemanticsNode, to: MutableList<() -> Unit>) {
        if (n.config.getOrNull(SemanticsActions.SetText) == null && n.config.getOrNull(SemanticsProperties.ContentDescription) != listOf("")) n.config.getOrNull(SemanticsActions.OnClick)?.action?.let { a -> to += { a() } }
        n.children.forEach { clicks(it, to) }
    }
}
