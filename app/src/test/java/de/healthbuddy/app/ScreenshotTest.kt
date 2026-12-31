package de.healthbuddy.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.MealType
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.ai.FoodAnalysis
import de.healthbuddy.app.ai.FoodItem
import de.healthbuddy.app.body.BodyMeasurement
import de.healthbuddy.app.body.BodyPart
import de.healthbuddy.app.ui.YesterdayCard
import de.healthbuddy.app.ui.AnalysisCard
import de.healthbuddy.app.ui.BodyContent
import de.healthbuddy.app.ui.CompareWith
import de.healthbuddy.app.ui.DayContent
import de.healthbuddy.app.ui.HealthBuddyTheme
import de.healthbuddy.app.ui.HistoryContent
import de.healthbuddy.app.ui.HomeData
import de.healthbuddy.app.ui.MilestoneCard
import de.healthbuddy.app.motivation.Milestone
import de.healthbuddy.app.motivation.SMALL_STEPS
import de.healthbuddy.app.motivation.computeStreak
import de.healthbuddy.app.motivation.goalGirths
import de.healthbuddy.app.ui.ScreenActions
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Erzeugt Vorschaubilder der wichtigsten Screens mit Beispieldaten.
 * Aufruf: ./gradlew :app:recordPaparazziDebug  (Bilder landen in app/src/test/snapshots/images)
 */
class ScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(screenHeight = 3000))

    private val zone = ZoneId.systemDefault()
    private fun today(h: Int, m: Int): Instant = LocalDate.now().atTime(LocalTime.of(h, m)).atZone(zone).toInstant()

    internal val summary = DaySummary(
        steps = 8432,
        eatenKcal = 1240.0,
        totalBurnedKcal = 2380.0,
        activeBurnedKcal = 410.0,
        sleepMinutes = 410,
        proteinG = 48.5,
        foods = listOf(
            FoodEntry("1", "2 Brötchen mit Salami", 520.0, today(7, 45), MealType.MEAL_TYPE_BREAKFAST, true, 19.0),
            FoodEntry("2", "Apfel", 80.0, today(10, 15), MealType.MEAL_TYPE_SNACK, true, 0.5),
            FoodEntry("3", "Spaghetti Bolognese", 640.0, today(12, 30), MealType.MEAL_TYPE_LUNCH, true, 29.0),
        ),
        workouts = listOf(
            WorkoutEntry("w1", "Laufband", ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL, today(6, 30), today(7, 5), false, kcal = 480.0, kcalEstimated = false),
            WorkoutEntry("w2", "Krafttraining", ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING, today(18, 0), today(18, 40), true),
        ),
    )

    private val weights = (0..12).map { i ->
        WeightPoint(Instant.now().minus(Duration.ofDays((84 - i * 7).toLong())), 92.4 - i * 0.45 + (if (i % 3 == 0) 0.3 else 0.0))
    }

    private val history = (0 until 28).map { i ->
        val d = LocalDate.now().minusDays((27 - i).toLong())
        val eaten = if (i % 9 == 4) 0.0 else 1650.0 + (i * 137 % 700)
        DayTotals(d, eaten, 250.0 + (i * 53 % 400), 6000L + i * 210, if (eaten > 0) 105.0 + (i % 5) * 9 else 0.0)
    }

    internal val noActions = ScreenActions({}, {}, {}, {}, {})

    @Composable
    private fun Frame(tab: Int, content: @Composable () -> Unit) {
        Scaffold(
            bottomBar = {
                NavigationBar {
                    listOf(
                        "Heute" to Icons.Default.Today, "Verlauf" to Icons.Default.Insights,
                        "Körper" to Icons.Default.Accessibility, "Einstellungen" to Icons.Default.Settings,
                    )
                        .forEachIndexed { i, (label, icon) ->
                            NavigationBarItem(selected = i == tab, onClick = {}, icon = { Icon(icon, null) }, label = { Text(label) })
                        }
                }
            },
        ) { p -> Box(Modifier.padding(p)) { content() } }
    }

    internal val home by lazy {
        val today = LocalDate.now()
        val logged = (0L..14L).map { today.minusDays(it) }.filter { it != today.minusDays(3) }.toSet()
        HomeData(
            name = "Thomas",
            greeting = "Hallo",
            streak = computeStreak(logged, today),
            milestone = Milestone(96.0, 86.6, 9.4, 10, 5, 0.88f, 0.6, 5),
            girths = bodyHistory.last().values,
            firstGirths = bodyHistory.first().values,
            goalGirths = goalGirths(bodyHistory.last().values, 86.6, 80.0),
            step = SMALL_STEPS[0],
            stepDone = false,
            strengthDone = 2,
            strengthGoal = 2,
            enduranceMin = 95,
            enduranceGoal = 150,
        )
    }

    @Test
    fun heute_hell() = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            Frame(0) { DayContent(home, summary, 2000, noActions, {}, {}, {}, {}, {}, hour = 19, proteinGoal = 150, onResync = {}, waterMl = 1250, waterGoalMl = 2000, onWater = {}) }
        }
    }

    @Test
    fun heute_dunkel() = paparazzi.snapshot {
        HealthBuddyTheme(dark = true, dynamic = false) {
            Frame(0) { DayContent(home, summary, 2000, noActions, {}, {}, {}, {}, {}, hour = 19, proteinGoal = 150) }
        }
    }

    @Test
    fun meilenstein() = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.material3.Surface(color = androidx.compose.ui.graphics.Color(0x99000000)) {
                Box(Modifier.padding(top = 80.dp, start = 20.dp, end = 20.dp)) {
                    MilestoneCard(home.copy(milestone = Milestone(96.0, 85.8, 10.2, 15, 10, 0.04f, 4.8, null))) {}
                }
            }
        }
    }

    @Test
    fun verlauf() = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            val credit = listOf(1L, 3L, 6L, 8L, 10L, 13L).associate { LocalDate.now().minusDays(it) to 160.0 }
            Frame(1) { HistoryContent(2000, history, weights, 85.0, credit = credit) }
        }
    }

    private val bodyHistory = listOf(
        BodyMeasurement(1, LocalDate.now().minusDays(70), mapOf(
            BodyPart.NECK to 42.0, BodyPart.CHEST to 112.0, BodyPart.UPPER_ARM to 35.0, BodyPart.WAIST to 108.0,
            BodyPart.HIPS to 112.0, BodyPart.THIGH to 64.0, BodyPart.CALF to 41.0,
        )),
        BodyMeasurement(2, LocalDate.now().minusDays(35), mapOf(
            BodyPart.NECK to 41.0, BodyPart.CHEST to 109.0, BodyPart.UPPER_ARM to 35.5, BodyPart.WAIST to 103.5,
            BodyPart.HIPS to 109.0, BodyPart.THIGH to 62.0, BodyPart.CALF to 40.5,
        )),
        BodyMeasurement(3, LocalDate.now(), mapOf(
            BodyPart.NECK to 40.0, BodyPart.CHEST to 106.5, BodyPart.UPPER_ARM to 36.0, BodyPart.WAIST to 98.0,
            BodyPart.HIPS to 106.0, BodyPart.THIGH to 60.5, BodyPart.CALF to 40.0,
        )),
    )

    @Test
    fun koerper() = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            Frame(2) { BodyContent(bodyHistory, CompareWith.FIRST, {}, {}, {}) }
        }
    }

    /** Alle Grundfiguren mit ihren eigenen Umfängen, darunter Name und Bauchumfang. */
    private fun galerie(sex: de.healthbuddy.app.goal.Sex) = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.runtime.CompositionLocalProvider(de.healthbuddy.app.ui.LocalAvatarProfile provides de.healthbuddy.app.ui.AvatarProfile(sex)) {
                androidx.compose.material3.Surface {
                    val list = if (sex == de.healthbuddy.app.goal.Sex.FEMALE) de.healthbuddy.app.ui.AvatarBases.WOMEN else de.healthbuddy.app.ui.AvatarBases.MEN
                    androidx.compose.foundation.layout.Column(Modifier.padding(8.dp)) {
                        list.chunked(3).forEach { row ->
                            androidx.compose.foundation.layout.Row {
                                row.forEach { b ->
                                    androidx.compose.foundation.layout.Column(Modifier.weight(1f), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                                        de.healthbuddy.app.ui.AvatarFigure(b.girths, null, Modifier.fillMaxWidth().aspectRatio(0.8f))
                                        androidx.compose.material3.Text("${b.name} · Bauch ${b.girths[BodyPart.WAIST]!!.toInt()}")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test fun avatar_maenner() = galerie(de.healthbuddy.app.goal.Sex.MALE)
    @Test fun avatar_frauen() = galerie(de.healthbuddy.app.goal.Sex.FEMALE)

    private val bodyHistoryFrau = listOf(
        BodyMeasurement(1, LocalDate.now().minusDays(90), mapOf(
            BodyPart.NECK to 36.0, BodyPart.CHEST to 106.0, BodyPart.UPPER_ARM to 33.0, BodyPart.WAIST to 94.0,
            BodyPart.HIPS to 113.0, BodyPart.THIGH to 66.0, BodyPart.CALF to 39.0,
        )),
        BodyMeasurement(2, LocalDate.now(), mapOf(
            BodyPart.NECK to 33.5, BodyPart.CHEST to 95.0, BodyPart.UPPER_ARM to 29.0, BodyPart.WAIST to 79.0,
            BodyPart.HIPS to 101.0, BodyPart.THIGH to 59.0, BodyPart.CALF to 36.0,
        )),
    )

    @Test
    fun koerper_frau() = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.runtime.CompositionLocalProvider(de.healthbuddy.app.ui.LocalAvatarProfile provides de.healthbuddy.app.ui.AvatarProfile(de.healthbuddy.app.goal.Sex.FEMALE)) {
                Frame(2) { BodyContent(bodyHistoryFrau, CompareWith.FIRST, {}, {}, {}) }
            }
        }
    }

    @Test
    fun koerper_dunkel() = paparazzi.snapshot {
        HealthBuddyTheme(dark = true, dynamic = false) {
            Frame(2) { BodyContent(bodyHistory, CompareWith.FIRST, {}, {}, {}) }
        }
    }

    @Test
    fun ki_stueck_gramm() = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.material3.Surface(color = androidx.compose.ui.graphics.Color(0x99000000)) {
                Box(Modifier.padding(top = 24.dp)) {
                    AnalysisCard(
                        Analysis.Result(
                            FoodAnalysis(
                                isFood = true,
                                title = "Plätzchen",
                                items = de.healthbuddy.app.food.Portions.fitToSpoken(
                                    listOf(FoodItem("Zimtstern", 50.0, 237.0, 4.0, 35.0, 9.0), FoodItem("Lebkuchenherz", 60.0, 230.0, 3.0, 48.0, 3.0), FoodItem("Glühwein", 200.0, 180.0)),
                                    "2 Zimtsterne, 2 Lebkuchenherzen und ein Glühwein",
                                ),
                                source = "Groq (gpt-oss-120b)",
                            ),
                            fromVoice = true,
                            photo = null,
                        )
                    )
                }
            }
        }
    }

    /** Herkunft der Nährwerte je Zeile: Tabelle, Sorte wählen oder KI-Schätzung. */
    @Test
    fun ki_quellen() = paparazzi.snapshot {
        de.healthbuddy.app.ai.Bls.load(java.io.File("src/main/assets/bls.tsv").readLines().asSequence())
        val text = "Müsli mit Milch, eine Banane und ein Proteinriegel"
        val raw = listOf(
            FoodItem("Müsli", 60.0, 220.0, search = "Müsli"), FoodItem("Milch", 150.0, 95.0, search = "Vollmilch"),
            FoodItem("Banane", 120.0, 105.0, search = "Banane roh"), FoodItem("Proteinriegel", 45.0, 170.0, 15.0, 15.0, 6.0),
        )
        val items = de.healthbuddy.app.ai.Plausibility.fix(FoodAnalysis(true, "Frühstück", de.healthbuddy.app.food.Portions.fitToSpoken(raw, text).map { de.healthbuddy.app.ai.Bls.apply(it) }, "t")).items
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.material3.Surface(color = androidx.compose.ui.graphics.Color(0x99000000)) {
                Box(Modifier.padding(top = 24.dp)) {
                    AnalysisCard(Analysis.Result(FoodAnalysis(true, "Frühstück", items, "Groq (gpt-oss-120b)"), fromVoice = true, photo = null))
                }
            }
        }
    }

    @Test
    fun ki_eigenes() = paparazzi.snapshot {
        de.healthbuddy.app.ai.Bls.load(java.io.File("src/main/assets/bls.tsv").readLines().asSequence())
        val text = "200 Gramm Skyr Vanille und eine Banane"
        val raw = listOf(FoodItem("Skyr", 150.0, 95.0, search = "Skyr"), FoodItem("Banane", 120.0, 105.0, search = "Banane roh"))
        val a = de.healthbuddy.app.ai.FoodAi.finish(
            FoodAnalysis(true, "Skyr Vanille mit Banane", de.healthbuddy.app.food.OwnFoods.recognize(raw, text, myFoods), "Gemini Nano (lokal)"), text, myFoods,
        )
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.material3.Surface(color = androidx.compose.ui.graphics.Color(0x99000000)) {
                Box(Modifier.padding(top = 24.dp)) { AnalysisCard(Analysis.Result(a, fromVoice = true, photo = null)) }
            }
        }
    }

    @Test
    fun ki_rueckfrage() = paparazzi.snapshot {
        de.healthbuddy.app.ai.Bls.load(java.io.File("src/main/assets/bls.tsv").readLines().asSequence())
        // vorher einmal korrigiert: „Müsli“ ist bei mir Knuspermüsli, 80 g
        de.healthbuddy.app.food.Learned.remember(
            FoodItem("Müsli", 60.0, 226.0), FoodItem("Knuspermüsli", 80.0, 333.0, 7.0, 50.0, 12.0), gramsCorrected = true,
        )
        val text = "Zwei Brötchen mit Butter und mein Müsli"
        val raw = listOf(
            FoodItem("Brötchen", 120.0, 330.0, search = "Weizenbrötchen"), FoodItem("Müsli", 60.0, 220.0, search = "Müsli"),
            FoodItem("Butter", 10.0, 74.0, search = "Butter"),
        )
        val items = de.healthbuddy.app.ai.FoodAi.finish(FoodAnalysis(true, "Frühstück", raw, "t"), text).items
        de.healthbuddy.app.food.Learned.forgetAll()
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.material3.Surface(color = androidx.compose.ui.graphics.Color(0x99000000)) {
                Box(Modifier.padding(top = 24.dp)) {
                    AnalysisCard(Analysis.Result(FoodAnalysis(true, "Frühstück", items, "Groq (gpt-oss-120b)"), fromVoice = true, photo = null))
                }
            }
        }
    }

    @Test
    fun ki_wie_gestern() = paparazzi.snapshot {
        val b = androidx.health.connect.client.records.MealType.MEAL_TYPE_BREAKFAST
        val t = java.time.Instant.parse("2026-12-20T07:30:00Z")
        val foods = listOf(
            FoodEntry("1", "Haferflocken, 60 g", 209.0, t, b, true, 8.0, 35.0, 4.0),
            FoodEntry("2", "Milch, 200 ml", 128.0, t.plusMillis(1), b, true, 7.0, 10.0, 7.0),
            FoodEntry("3", "Banane, 120 g", 113.0, t.plusMillis(2), b, true, 1.0, 26.0, 0.0),
        )
        val a = de.healthbuddy.app.food.Yesterday.analysis(foods, b)!!
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.material3.Surface(color = androidx.compose.ui.graphics.Color(0x99000000)) {
                Box(Modifier.padding(top = 24.dp)) {
                    AnalysisCard(Analysis.Result(a, fromVoice = true, photo = null), initialMeal = b)
                }
            }
        }
    }

    @Test
    fun ki_broetchen() = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.material3.Surface(color = androidx.compose.ui.graphics.Color(0x99000000)) {
                Box(Modifier.padding(top = 24.dp)) {
                    AnalysisCard(
                        Analysis.Result(
                            FoodAnalysis(
                                isFood = true,
                                title = "Brötchen mit Mett und Senf",
                                items = de.healthbuddy.app.food.Portions.fitToSpoken(
                                    listOf(FoodItem("Mett", 50.0, 125.0, 9.0, 0.0, 10.0), FoodItem("Brötchen", 100.0, 270.0, 9.0, 55.0, 2.0), FoodItem("Senf", 5.0, 5.0)),
                                    "Brötchen mit Mett und Senf",
                                ),
                                source = "Gemini Nano (lokal)",
                            ),
                            fromVoice = true,
                            photo = null,
                        )
                    )
                }
            }
        }
    }

    @Test
    fun ki_sorten() = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.material3.Surface(color = androidx.compose.ui.graphics.Color(0x99000000)) {
                Box(Modifier.padding(top = 24.dp)) {
                    AnalysisCard(
                        Analysis.Result(
                            FoodAnalysis(
                                isFood = true,
                                title = "250 g Quark mit Beeren und ein Glas Milch",
                                items = listOf(
                                    FoodItem("Milch", 250.0, 6000.0, 8.0, 12.0, 9.0),
                                    FoodItem("Quark", 250.0, 168.0, 30.0, 10.0, 0.5),
                                    FoodItem("Beeren", 100.0, 45.0, 1.0, 8.0, 0.3),
                                ),
                                source = "Gemini Nano (lokal)",
                            ),
                            fromVoice = true,
                            photo = null,
                        )
                    )
                }
            }
        }
    }

    @Test
    fun mahlzeiten() = sheet {
        de.healthbuddy.app.ui.MealsCard(summary, 2160.0, 13, {}, {}, {}, {}, {}, {}, openMeal = androidx.health.connect.client.records.MealType.MEAL_TYPE_LUNCH)
    }

    private val feelMeals = listOf(
        de.healthbuddy.app.ui.FeelMeal("Frühstück", "🥐", de.healthbuddy.app.ui.FeelZone.GREEN, "passt", listOf("Magerquark", "Beeren", "Kaffee")),
        de.healthbuddy.app.ui.FeelMeal("Mittag", "🍝", de.healthbuddy.app.ui.FeelZone.ORANGE, "etwas viel", listOf("Spaghetti Bolognese")),
        de.healthbuddy.app.ui.FeelMeal("Abend", "🍲", null, "später", emptyList()),
        de.healthbuddy.app.ui.FeelMeal("Snacks", "🍎", de.healthbuddy.app.ui.FeelZone.GREEN, "passt", listOf("Apfel")),
    )

    private fun feelScreen(top: @androidx.compose.runtime.Composable () -> Unit) = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.material3.Surface(color = androidx.compose.ui.graphics.Color(0xFFFBF9FF), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    androidx.compose.material3.Text("Sonntag, 20. Dezember", fontSize = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp))
                    androidx.compose.material3.Text("Hallo Thomas 👋", fontSize = androidx.compose.ui.unit.TextUnit(26f, androidx.compose.ui.unit.TextUnitType.Sp), fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold)
                    Spacer(Modifier.height(18.dp))
                    top()
                    Spacer(Modifier.height(18.dp))
                    androidx.compose.material3.Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp), color = androidx.compose.ui.graphics.Color.White) {
                        Column(Modifier.padding(16.dp)) {
                            androidx.compose.material3.Text("Mahlzeiten", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                            de.healthbuddy.app.ui.FeelMealList(feelMeals)
                        }
                    }
                }
            }
        }
    }

    private val feelPace = de.healthbuddy.app.ui.feelPace(1000.0, 2160.0, 13.0)

    @Test fun gefuehl_a_tacho() = feelScreen { de.healthbuddy.app.ui.FeelGauge(feelPace, de.healthbuddy.app.goal.GoalDirection.LOSE) }
    @Test fun gefuehl_b_tagesweg() = feelScreen { de.healthbuddy.app.ui.FeelDayPath(feelMeals, feelPace, de.healthbuddy.app.goal.GoalDirection.LOSE) }
    @Test fun gefuehl_c_tank() = feelScreen { de.healthbuddy.app.ui.FeelTank(feelPace, de.healthbuddy.app.goal.GoalDirection.LOSE) }
    @Test fun gefuehl_a_zunehmen_wenig() = feelScreen { de.healthbuddy.app.ui.FeelGauge(0.7, de.healthbuddy.app.goal.GoalDirection.GAIN) }

    // Schlaf- und Sportseiten mit Beispieldaten (je zwei Hälften, weil die Seiten lang sind)
    private val sleepReport by lazy { de.healthbuddy.app.analysis.SleepAnalysis.analyze(AnalysisSamples.nights(), 45, AnalysisSamples.workoutDays)!! }
    private val sportReport by lazy { de.healthbuddy.app.analysis.SportAnalysis.analyze(AnalysisSamples.workouts(), AnalysisSamples.resting(), emptyList(), 45, AnalysisSamples.today) }
    private fun page(content: @Composable () -> Unit) = paparazzi.snapshot { HealthBuddyTheme(dark = false, dynamic = false) { content() } }
    @Test fun schlaf_1() = page { de.healthbuddy.app.ui.SleepContent(sleepReport, part = 1) }
    @Test fun schlaf_2() = page { de.healthbuddy.app.ui.SleepContent(sleepReport, part = 2) }
    @Test fun schlaf_3() = page {
        val today = LocalDate.now()
        val ns = (1..24).map { b ->
            val d = today.minusDays(b.toLong()); val h = listOf(5.6, 7.4, 6.1, 7.8, 7.1, 5.9)[b % 6]; val wake = d.atTime(6, 45)
            de.healthbuddy.app.analysis.SleepNight(d, wake.minusMinutes((h * 60).toLong()), wake)
        }
        val eaten = ns.associate { it.date to (if (it.asleepMin < 390) 2350.0 + it.date.dayOfMonth % 3 * 40 else 2060.0 + it.date.dayOfMonth % 4 * 30) }
        de.healthbuddy.app.ui.SleepContent(sleepReport, part = 3, hunger = de.healthbuddy.app.analysis.SleepHungerAnalysis.analyze(ns, eaten, today))
    }
    @Test fun kurze_nacht_hinweis() = sheet {
        val (t, txt) = de.healthbuddy.app.analysis.SleepHungerAnalysis.todayHint(
            5 * 60L + 20, null, true,
        )!!
        de.healthbuddy.app.ui.InfoCard("🥱", t, txt, androidx.compose.ui.graphics.Color(0xFFFFF1E0))
    }
    @Test fun schlaf_4() = page { de.healthbuddy.app.ui.SleepContent(sleepReport, part = 4) }
    @Test fun sport_1() = page { de.healthbuddy.app.ui.SportContent(sportReport, part = 1) }
    @Test fun sport_2() = page { de.healthbuddy.app.ui.SportContent(sportReport, part = 2) }
    @Test fun sport_3() = page { de.healthbuddy.app.ui.SportContent(sportReport, part = 3) }
    @Test fun sport_4() = page { de.healthbuddy.app.ui.SportContent(sportReport, part = 4) }

    /** KI-Verbrauch in den Einstellungen, 14 Tage Beispieldaten. */
    @Test fun ki_verbrauch() = paparazzi.snapshot {
        val zone = java.time.ZoneId.systemDefault()
        val today = java.time.LocalDate.of(2026, 12, 20)
        val entries = (0 until 14).flatMap { k ->
            val d = today.minusDays(k.toLong())
            (0 until (3 + (k * 7) % 4)).map { i ->
                val t = d.atTime(7 + i * 3, 10).atZone(zone).toInstant()
                when {
                    k < 3 && i < 3 -> de.healthbuddy.app.ai.CostEntry(t, "groq/openai/gpt-oss-120b", "Text", 420 + i * 30, 380 + k * 20, 0.0)
                    i == 2 -> de.healthbuddy.app.ai.CostEntry(t, "gemini-2.5-flash", "Foto", 1350, 420, 0.0009)
                    else -> de.healthbuddy.app.ai.CostEntry(t, "nano", "Text", 380, 160 + i * 20, 0.0)
                }
            }
        }
        val stats = de.healthbuddy.app.ai.UsageStats.from(entries, today, zone)
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.material3.Surface(color = androidx.compose.ui.graphics.Color(0xFFFBF9FF)) {
                Box(Modifier.padding(16.dp)) { de.healthbuddy.app.ui.UsageCard(stats, groqActive = true) }
            }
        }
    }

    @Test fun monster_rot() = feelScreen { de.healthbuddy.app.ui.MonsterGauge(0.62, de.healthbuddy.app.goal.GoalDirection.GAIN) }
    @Test fun monster_orange() = feelScreen { de.healthbuddy.app.ui.MonsterGauge(0.85, de.healthbuddy.app.goal.GoalDirection.GAIN) }
    @Test fun monster_gruen() = feelScreen { de.healthbuddy.app.ui.MonsterGauge(1.12, de.healthbuddy.app.goal.GoalDirection.GAIN) }

    /** Zunehmen: Snacks zwischen den Hauptmahlzeiten, Mini-Tacho je Mahlzeit, „mehr“ ist immer grün. */
    @Test fun gefuehl_zunehmen_mahlzeiten() = paparazzi.snapshot {
        val g = de.healthbuddy.app.goal.GoalDirection.GAIN
        val budget = 3000.0
        val slots = de.healthbuddy.app.ui.feelSlots(g)
        val eaten = listOf(700.0, 0.0, 600.0, 250.0, 0.0, 0.0)
        val foods = listOf(listOf("Haferflocken", "Banane", "Milch"), emptyList(), listOf("Nudeln mit Hähnchen"), listOf("Nüsse"), emptyList(), emptyList())
        val meals = slots.mapIndexed { i, (label, icon, share) ->
            de.healthbuddy.app.ui.feelMeal(label, icon, eaten[i], budget * share, g, due = i <= 3, optional = label.contains("nack"), foods = foods[i])
        }
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.material3.Surface(color = androidx.compose.ui.graphics.Color(0xFFFBF9FF), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    de.healthbuddy.app.ui.FeelGauge(de.healthbuddy.app.ui.feelPace(1550.0, budget, 16.0), g)
                    Spacer(Modifier.height(14.dp))
                    androidx.compose.material3.Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp), color = androidx.compose.ui.graphics.Color.White) {
                        Column(Modifier.padding(16.dp)) {
                            androidx.compose.material3.Text("Mahlzeiten", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                            de.healthbuddy.app.ui.FeelMealList(meals, direction = g)
                        }
                    }
                }
            }
        }
    }

    /** So sieht die aufgeklappte Sorten-Auswahl aus (Popups rendert die Vorschau nicht). */
    @Test
    fun sorten_auswahl() = sheet {
        androidx.compose.material3.Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp), shadowElevation = 6.dp) {
            Column(Modifier.padding(vertical = 6.dp)) {
                de.healthbuddy.app.food.Variants.forName("Milch").forEach { v ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = {
                            Column {
                                androidx.compose.material3.Text(v.name, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                                androidx.compose.material3.Text("${v.per100.kcal.toInt()} kcal · ${v.per100.protein} g Eiweiß pro 100 ml", fontSize = androidx.compose.ui.unit.TextUnit(12f, androidx.compose.ui.unit.TextUnitType.Sp))
                            }
                        },
                        onClick = {},
                    )
                }
            }
        }
    }

    @Test
    fun bestaetigung() = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.material3.Surface(color = androidx.compose.ui.graphics.Color(0x99000000)) {
                Box(Modifier.padding(top = 24.dp)) {
                    AnalysisCard(
                        Analysis.Result(
                            FoodAnalysis(
                                isFood = true,
                                title = "McDonald's Cheeseburger, Milchshake & Kaffee",
                                items = listOf(
                                    FoodItem("Cheeseburger", 200.0, 500.0, 25.0, 40.0, 25.0),
                                    FoodItem("Milchshake Vanille", 300.0, 300.0, 9.0, 50.0, 8.0),
                                    FoodItem("Kaffee", 200.0, 2.0, 0.2, 0.0, 0.0),
                                ),
                                source = "Gemini Nano (lokal)",
                            ),
                            fromVoice = true,
                            photo = null,
                        )
                    )
                }
            }
        }
    }

    private val planInput = de.healthbuddy.app.goal.PlanInput(
        sex = de.healthbuddy.app.goal.Sex.MALE, age = 45, heightCm = 182.0, weightKg = 98.0,
        activity = de.healthbuddy.app.goal.DailyActivity.SITTING, sportSessionsPerWeek = 3, sportMinutes = 45,
        direction = de.healthbuddy.app.goal.GoalDirection.LOSE, targetKg = 85.0, paceKgPerWeek = 0.5,
    )

    private fun wizard(step: Int, details: Boolean = false) = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.material3.Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.background) {
                de.healthbuddy.app.ui.PlanWizardContent(planInput, weightFromHealth = true, startStep = step, showDetails = details, onDone = { _, _ -> }, onCancel = {})
            }
        }
    }

    @Test fun fragebogen_1() = wizard(0)
    @Test fun fragebogen_2() = wizard(1)
    @Test fun fragebogen_3() = wizard(2)
    @Test fun fragebogen_4() = wizard(3, details = true)

    @Test
    fun schnell_eintragen() = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.material3.Surface(color = androidx.compose.ui.graphics.Color(0x99000000)) {
                Box(Modifier.padding(top = 60.dp, start = 16.dp, end = 16.dp)) {
                    de.healthbuddy.app.ui.QuickAddCard(
                        mealType = MealType.MEAL_TYPE_BREAKFAST,
                        mealLabel = "Frühstück",
                        favorites = listOf(de.healthbuddy.app.food.FoodTemplate("Skyr mit Beeren", 210.0, 24.0)),
                        recent = listOf(
                            de.healthbuddy.app.food.FoodTemplate("2 Brötchen mit Salami", 520.0, 19.0, count = 6),
                            de.healthbuddy.app.food.FoodTemplate("Haferflocken mit Milch", 380.0, 15.0, count = 4),
                            de.healthbuddy.app.food.FoodTemplate("Cappuccino", 90.0, 5.0, count = 9),
                        ),
                        yesterday = listOf(
                            FoodEntry("y1", "Haferflocken mit Milch", 380.0, today(7, 30), MealType.MEAL_TYPE_BREAKFAST, true),
                            FoodEntry("y2", "Cappuccino", 90.0, today(7, 35), MealType.MEAL_TYPE_BREAKFAST, true),
                        ),
                        onTemplate = {}, onPick = {}, onQuick = {}, onToggleFavorite = {}, onCopyYesterday = {}, onSpeak = {}, onPhoto = {}, onManual = {}, onDismiss = {},
                        onBarcode = {},
                    )
                }
            }
        }
    }

    @Test
    fun ki_foto_hinweis() = paparazzi.snapshot {
        de.healthbuddy.app.ai.Bls.load(java.io.File("src/main/assets/bls.tsv").readLines().asSequence())
        val bmp = android.graphics.Bitmap.createBitmap(600, 260, android.graphics.Bitmap.Config.ARGB_8888).apply {
            val c = android.graphics.Canvas(this)
            c.drawColor(0xFF7FB069.toInt())
            val p = android.graphics.Paint().apply { color = 0xFFE9F5DB.toInt() }
            c.drawCircle(300f, 130f, 110f, p)
            p.color = 0xFFD64545.toInt(); c.drawCircle(250f, 110f, 22f, p); c.drawCircle(345f, 150f, 20f, p)
        }
        // Salat mit absichtlich falschen 1.200 kcal: sanfte Rückfrage; Gramm-Modus mit Alltagsmaßen
        val items = listOf(FoodItem("Salat", 350.0, 1200.0, search = "Gemischter Salat"))
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.material3.Surface(color = androidx.compose.ui.graphics.Color(0x99000000)) {
                Box(Modifier.padding(top = 24.dp)) {
                    AnalysisCard(Analysis.Result(FoodAnalysis(true, "Salat", items, "Gemini Nano (lokal)"), fromVoice = false, photo = bmp))
                }
            }
        }
    }

    @Test
    fun abend_rueckblick() = paparazzi.snapshot {
        val list = listOf(
            FoodEntry("a", "Linsensuppe, 350 ml", 320.0, today(12, 30), MealType.MEAL_TYPE_LUNCH, true),
            FoodEntry("b", "Hamburger Bowl, 450 g", 690.0, today(19, 0), MealType.MEAL_TYPE_DINNER, true),
            FoodEntry("c", "Zimtsterne, 24 g", 110.0, today(16, 0), MealType.MEAL_TYPE_SNACK, true),
        )
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.material3.Surface(color = androidx.compose.ui.graphics.Color(0x99000000)) {
                androidx.compose.foundation.layout.Column(Modifier.padding(top = 40.dp, start = 16.dp, end = 16.dp)) {
                    de.healthbuddy.app.ui.ReviewBanner(3) {}
                    Box(Modifier.padding(top = 24.dp)) { de.healthbuddy.app.ui.ReviewCard(list, {}, {}, {}) }
                }
            }
        }
    }

    @Test fun schnell_eintragen_snacks() = sheet {
        de.healthbuddy.app.ui.QuickAddCard(
            mealType = MealType.MEAL_TYPE_SNACK,
            mealLabel = "Snacks",
            favorites = listOf(de.healthbuddy.app.food.FoodTemplate("Macarons, 3 Stück", 200.0, 3.0)),
            recent = listOf(
                de.healthbuddy.app.food.FoodTemplate("Apfel, 1 Stück", 95.0, 0.5, count = 7),
                de.healthbuddy.app.food.FoodTemplate("Skyr, 150 g", 95.0, 16.0, count = 3),
            ),
            yesterday = emptyList(),
            onTemplate = {}, onPick = {}, onQuick = {}, onToggleFavorite = {}, onCopyYesterday = {}, onSpeak = {}, onPhoto = {}, onManual = {}, onDismiss = {},
        )
    }

    @Test fun essen_bearbeiten_stueck() = sheet {
        de.healthbuddy.app.ui.FoodSheet(
            FoodEntry("e1", "Brötchen, 120 g", 324.0, today(7, 30), MealType.MEAL_TYPE_BREAKFAST, true, 11.0, 63.0, 2.0),
            MealType.MEAL_TYPE_BREAKFAST, {}, {},
        )
    }

    @Test fun essen_bearbeiten_portion() = sheet {
        de.healthbuddy.app.ui.FoodSheet(
            FoodEntry("e2", "Lasagne", 640.0, today(19, 0), MealType.MEAL_TYPE_DINNER, true, 32.0, 48.0, 34.0),
            MealType.MEAL_TYPE_DINNER, {}, {},
        )
    }

    @Test
    fun heute_zunehmen() = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            val gainHome = home.copy(
                direction = de.healthbuddy.app.goal.GoalDirection.GAIN,
                milestone = Milestone(62.0, 64.4, 2.4, 3, 2, 0.4f, 0.6, 21, de.healthbuddy.app.goal.GoalDirection.GAIN),
                girths = bodyHistory.first().values.mapValues { (p, v) -> if (p == BodyPart.WAIST) v else v + 1.5 },
                firstGirths = bodyHistory.first().values,
                step = de.healthbuddy.app.motivation.GAIN_STEPS[1],
            )
            Frame(0) { DayContent(gainHome, summary, 2900, noActions, {}, {}, {}, {}, {}, hour = 19, proteinGoal = 120) }
        }
    }

    private fun sheet(content: @Composable () -> Unit) = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.material3.Surface(color = androidx.compose.ui.graphics.Color(0x99000000)) {
                Box(Modifier.padding(horizontal = 14.dp, vertical = 30.dp)) { content() }
            }
        }
    }

    @Test fun sport_auswahl() = sheet {
        de.healthbuddy.app.ui.SportSheet({}, { _, _, _, _ -> }, emptyList(), 98.0, emptyList(), 1, 2)
    }

    @Test fun sport_schwimmen() = sheet {
        de.healthbuddy.app.ui.SportSheet(
            {}, { _, _, _, _ -> }, emptyList(), 98.0, emptyList(), 1, 2,
            initialSport = de.healthbuddy.app.sport.SportCatalog.byKey("schwimmen"),
        )
    }

    @Test fun sport_laufband() = sheet {
        val sp = de.healthbuddy.app.sport.SportSpeech.detect("10 Minuten Laufbahn mit 9 km/h und 3 % Steigung")!!
        de.healthbuddy.app.ui.SportSheet(
            {}, { _, _, _, _ -> }, emptyList(), 98.0, emptyList(), 1, 2,
            initialSport = sp.sport, initialMinutes = sp.minutes, initialIntensity = sp.intensity, initialDetail = sp.detail, maxHeight = 2000.dp,
        )
    }

    @Test fun sport_schwimmen_brust() = sheet {
        val sp = de.healthbuddy.app.sport.SportSpeech.detect("40 Bahnen Brust in 30 Minuten geschwommen")!!
        de.healthbuddy.app.ui.SportSheet(
            {}, { _, _, _, _ -> }, emptyList(), 98.0, emptyList(), 1, 2,
            initialSport = sp.sport, initialMinutes = sp.minutes, initialIntensity = sp.intensity, initialDetail = sp.detail, maxHeight = 2000.dp,
        )
    }

    @Test fun sport_sprache() = sheet {
        val sp = de.healthbuddy.app.sport.SportSpeech.detect("Eine Stunde Volleyball, war hart")!!
        de.healthbuddy.app.ui.SportSheet(
            {}, { _, _, _, _ -> }, emptyList(), 98.0, emptyList(), 1, 2,
            initialSport = sp.sport, initialMinutes = sp.minutes, initialIntensity = sp.intensity,
        )
    }

    private fun denken(style: de.healthbuddy.app.ui.ThinkingStyle, t: Float) = sheet {
        androidx.compose.material3.Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.padding(vertical = 28.dp, horizontal = 16.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                de.healthbuddy.app.ui.ThinkingFrame(style, "2 Brötchen mit Mett und Zwiebeln", t, Modifier.fillMaxWidth())
            }
        }
    }

    @Test fun denken_a_kugel() = denken(de.healthbuddy.app.ui.ThinkingStyle.ORB, 0.15f)
    @Test fun denken_b_blase() = denken(de.healthbuddy.app.ui.ThinkingStyle.BUBBLE, 0.3f)
    @Test fun denken_c_teller() = denken(de.healthbuddy.app.ui.ThinkingStyle.PLATE, 0.8f)
    @Test fun denken_d_woerter() = denken(de.healthbuddy.app.ui.ThinkingStyle.WORDS, 0.6f)

    @Test fun denken_e_kessel() = denken(de.healthbuddy.app.ui.ThinkingStyle.CAULDRON, 0.42f)

    /** Einzelbilder der Kessel-Animation, daraus wird eine Vorschau-Animation. */
    @Test fun kessel_film() {
        for (k in 0 until 24) {
            paparazzi.snapshot(name = "f%02d".format(k)) {
                HealthBuddyTheme(dark = false, dynamic = false) {
                    androidx.compose.material3.Surface(color = androidx.compose.ui.graphics.Color(0x99000000)) {
                        Box(Modifier.padding(horizontal = 14.dp, vertical = 30.dp)) {
                            androidx.compose.material3.Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
                                Box(Modifier.padding(vertical = 28.dp, horizontal = 16.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                                    de.healthbuddy.app.ui.ThinkingFrame(de.healthbuddy.app.ui.ThinkingStyle.CAULDRON, "2 Brötchen mit Mett und Zwiebeln", k / 24f, Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun sportCredit(dark: Boolean, pct: Int) = paparazzi.snapshot {
        HealthBuddyTheme(dark = dark, dynamic = false) {
            androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.background) {
                Column(Modifier.padding(16.dp)) {
                    de.healthbuddy.app.ui.SectionCard("Bedarf", Icons.Default.Insights, de.healthbuddy.app.ui.Palette.Food) {
                        de.healthbuddy.app.ui.SportCreditSetting(pct, 420.0) {}
                    }
                    Spacer(Modifier.height(16.dp))
                    de.healthbuddy.app.ui.TodayWindow(summary, 2000, pct, 150, 10000, false, {}, {}, {}, {}, {})
                }
            }
        }
    }
    @Test fun sport_prozent() = sportCredit(false, 37)
    @Test fun sport_prozent_dunkel() = sportCredit(true, 80)

    @Test fun daten_sichern() = sheet {
        val data = HealthData(List(412) { SavedFood(1, 0, "", 0.0, 0) }, List(31) { SavedWorkout(1, 2, 0, 0, "") }, List(40) { SavedWeight(1, 0, 80.0) })
        de.healthbuddy.app.ui.BackupCard("Gesichert ✓ " + BackupText.counts(data, 6, 3) + " Bewahre die Datei gut auf.", {}, {})
    }

    @Test fun daten_einlesen() = sheet {
        val data = HealthData(List(405) { SavedFood(1, 0, "", 0.0, 0) }, List(31) { SavedWorkout(1, 2, 0, 0, "") }, List(38) { SavedWeight(1, 0, 80.0) })
        de.healthbuddy.app.ui.BackupCard("Eingelesen ✓ " + BackupText.imported(data, 9) + " " + BackupText.hint(6, 3, keysMissing = true), {}, {})
    }

    @Test fun sport_gym() = sheet {
        de.healthbuddy.app.ui.SportSheet(
            {}, { _, _, _, _ -> }, emptyList(), 98.0, emptyList(), 1, 2,
            initialSport = de.healthbuddy.app.sport.SportCatalog.byKey("gym"),
        )
    }

    @Test fun ki_test() = sheet {
        androidx.compose.material3.Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(18.dp)) {
                androidx.compose.material3.Text("Gemini Nano (lokal, kostenlos): Bereit", fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                de.healthbuddy.app.ui.AiTestRow("✓ Lokale KI läuft: „1 Apfel“ ≈ 97 kcal, in 1,8 s.") {}
                Spacer(Modifier.height(16.dp))
                androidx.compose.material3.Text("Gemini Nano (lokal, kostenlos): Kann heruntergeladen werden", fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                de.healthbuddy.app.ui.AiTestRow("✗ Lokale KI nicht bereit: Kann heruntergeladen werden. Tippe auf „Gemini Nano herunterladen“.") {}
            }
        }
    }

    internal fun demoReadiness(hrvToday: Double, rhrToday: Int, sleepH: Double): de.healthbuddy.app.analysis.Readiness {
        val today = LocalDate.now()
        val nights = (0..20).map { back ->
            val d = today.minusDays(back.toLong())
            val h = if (back == 0) sleepH else 7.0 + (back % 3) * 0.4
            val wake = d.atTime(6, 45)
            de.healthbuddy.app.analysis.SleepNight(
                d, wake.minusMinutes((h * 60).toLong()), wake,
                restingHr = if (back == 0) rhrToday else 56 + back % 3,
                hrvMs = if (back == 0) hrvToday else 48.0 + (back % 5) * 3 - (if (back in 3..5) 12 else 0),
            )
        }
        val load = (1..28).associate { today.minusDays(it.toLong()) to (if (it % 2 == 0) 380.0 else 0.0) }
        return de.healthbuddy.app.analysis.ReadinessAnalysis.compute(nights, emptyList(), load, 7.5, today)!!
    }

    @Test fun fett_oder_muskeln() = sheet {
        val today = LocalDate.now()
        val pts = (0..9).map { i ->
            val d = today.minusDays((63 - i * 7).toLong())
            val w = 92.0 - i * 0.62 + (if (i % 2 == 0) 0.3 else -0.2)
            val fat = 30.5 - i * 0.55 + (if (i % 3 == 0) 0.6 else -0.3)
            de.healthbuddy.app.analysis.CompPoint(d, w, fat)
        }
        androidx.compose.foundation.layout.Column(
            Modifier.background(androidx.compose.ui.graphics.Color(0xFFF7F5FB)).padding(10.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
        ) {
            de.healthbuddy.app.ui.CompositionCard(de.healthbuddy.app.analysis.CompositionAnalysis.analyze(pts, gain = false, today = today))
            de.healthbuddy.app.ui.CompositionCard(null)
        }
    }

    @Test fun erholung_karte() = sheet {
        androidx.compose.foundation.layout.Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
            de.healthbuddy.app.ui.RecoveryHomeCard(demoReadiness(55.0, 55, 7.6)) {}
            de.healthbuddy.app.ui.RecoveryHomeCard(demoReadiness(42.0, 59, 6.3)) {}
            de.healthbuddy.app.ui.RecoveryHomeCard(demoReadiness(31.0, 64, 5.2)) {}
        }
    }

    @Test fun krank_warnung() = sheet {
        val today = LocalDate.now()
        val nights = (0..20).map { b ->
            val d = today.minusDays(b.toLong()); val wake = d.atTime(6, 45)
            de.healthbuddy.app.analysis.SleepNight(d, wake.minusMinutes(440), wake,
                restingHr = if (b == 0) 64 else 55 + b % 3,
                hrvMs = if (b == 0) 31.0 else 50.0 + (b % 5) * 2,
                breathsPerMin = if (b == 0) 16.4 else 14.0 + (b % 3) * 0.2)
        }
        val temp = (0..20).map { b -> de.healthbuddy.app.analysis.DayValue(today.minusDays(b.toLong()), if (b == 0) 0.7 else (b % 3) * 0.1 - 0.1) }
        val w = de.healthbuddy.app.analysis.IllnessAnalysis.check(nights, emptyList(), temp, emptyList(), today)!!
        androidx.compose.foundation.layout.Column(Modifier.background(androidx.compose.ui.graphics.Color(0xFFF7F5FB)).padding(10.dp)) {
            de.healthbuddy.app.ui.IllnessCard(w) {}
        }
    }

    internal fun demoWeek(): de.healthbuddy.app.analysis.WeekReport {
        val t = LocalDate.of(2026, 12, 20)
        val ds = (0L..13L).map { t.minusDays(it) }
        return de.healthbuddy.app.analysis.WeekAnalysis.build(
            t,
            eaten = ds.associateWith { 1850.0 + (it.dayOfMonth % 4) * 130 },
            protein = ds.associateWith { if (it.dayOfMonth % 3 == 0) 110.0 else 152.0 },
            steps = ds.associateWith { 7000L + (it.dayOfMonth % 5) * 900 },
            sportKcal = ds.associateWith { if (it.dayOfMonth % 2 == 0) 420.0 else 0.0 },
            credit = ds.associateWith { if (it.dayOfMonth % 2 == 0) 210.0 else 0.0 },
            sleepMin = ds.associateWith { 400 + (it.dayOfMonth % 3) * 25 },
            weights = ds.map { it to 87.0 + (t.toEpochDay() - it.toEpochDay()) * 0.05 + (it.dayOfMonth % 3) * 0.2 },
            water = ds.associateWith { if (it.dayOfMonth % 3 == 0) 1500 else 2100 },
            kcalGoal = 2240, proteinGoal = 150, stepGoal = 10000, sleepGoalH = 8.0, waterGoal = 2000, gain = false,
        )!!
    }

    @Test fun woche_karte() = sheet {
        androidx.compose.foundation.layout.Column(Modifier.background(androidx.compose.ui.graphics.Color(0xFFF7F5FB)).padding(10.dp)) {
            de.healthbuddy.app.ui.WeekHomeCard(demoWeek(), false) {}
        }
    }

    @Test fun woche_seite() = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.foundation.layout.Column { de.healthbuddy.app.ui.WeekContent(demoWeek(), false) }
        }
    }

    @Test fun trinken() = sheet {
        val today = LocalDate.now()
        val (t, txt) = de.healthbuddy.app.analysis.Hydration.waterWeightHint(listOf(today.minusDays(1) to 86.4, today to 87.3), today)!!
        androidx.compose.foundation.layout.Column(
            Modifier.background(androidx.compose.ui.graphics.Color(0xFFF7F5FB)).padding(10.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
        ) {
            de.healthbuddy.app.ui.WaterCard(1250, 2000) {}
            de.healthbuddy.app.ui.WaterCard(2250, 2500) {}
            de.healthbuddy.app.ui.InfoCard("💧", t, txt, androidx.compose.ui.graphics.Color(0xFFE6F4FD))
        }
    }

    @Test fun krank_seite() = paparazzi.snapshot {
        val today = LocalDate.now()
        val nights = (0..20).map { b ->
            val d = today.minusDays(b.toLong()); val wake = d.atTime(6, 45)
            de.healthbuddy.app.analysis.SleepNight(d, wake.minusMinutes(440), wake,
                restingHr = if (b == 0) 64 else 55 + b % 3,
                hrvMs = if (b == 0) 31.0 else 50.0 + (b % 5) * 2,
                breathsPerMin = if (b == 0) 16.4 else 14.0 + (b % 3) * 0.2)
        }
        val w = de.healthbuddy.app.analysis.IllnessAnalysis.check(nights, emptyList(), emptyList(), emptyList(), today)!!
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.foundation.layout.Column { de.healthbuddy.app.ui.RecoveryContent(demoReadiness(31.0, 64, 6.9), illness = w) }
        }
    }

    @Test fun fitness_fortschritt() = sheet {
        androidx.compose.foundation.layout.Column(Modifier.background(androidx.compose.ui.graphics.Color(0xFFF2F7FA)).padding(10.dp)) {
            de.healthbuddy.app.ui.FitnessCard(sportReport.fitness!!)
        }
    }

    @Test fun erholung_seite() = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.foundation.layout.Column {
                de.healthbuddy.app.ui.RecoveryContent(demoReadiness(42.0, 59, 6.3))
            }
        }
    }

    @Test fun gesundheitsdaten() = sheet {
        fun S(e: String, l: String, c: Int?, last: String?, g: String) = de.healthbuddy.app.DataStat(e, l, c, last, g)
        androidx.compose.foundation.layout.Column(Modifier.background(androidx.compose.ui.graphics.Color(0xFFF7F5FB)).padding(10.dp)) {
            de.healthbuddy.app.ui.HealthDataCard(
                listOf(
                    S("👣", "Schritte", 1840, "412 Schritte · 20. Dez.", "Bewegung"),
                    S("📏", "Strecke", 610, "0,31 km · 20. Dez.", "Bewegung"),
                    S("🪜", "Stockwerke", 0, null, "Bewegung"),
                    S("🏃", "Trainings", 14, "Laufband · 20. Dez.", "Bewegung"),
                    S("🔥", "Aktive kcal", 2210, "12 kcal · 20. Dez.", "Energie"),
                    S("🔋", "Gesamt-kcal", 2890, "96 kcal · 20. Dez.", "Energie"),
                    S("💧", "Trinken", null, null, "Energie"),
                    S("⚖️", "Gewicht", 22, "86,6 kg · 20. Dez.", "Körper"),
                    S("🧈", "Körperfett", 22, "24,1 % · 20. Dez.", "Körper"),
                    S("❤️", "Puls", 960, "71 bpm · 20. Dez.", "Herz & Kreislauf"),
                    S("〰️", "HRV", 30, "42 ms · 20. Dez.", "Herz & Kreislauf"),
                    S("🩸", "Sauerstoff (SpO₂)", 28, "96 % · 20. Dez.", "Herz & Kreislauf"),
                    S("🛌", "Schlaf", 30, "7 h 12 min · 20. Dez.", "Schlaf"),
                ),
                loading = false, missing = 12, onLoad = {}, onAllow = {},
            )
        }
    }

    @Test fun essen_suche() = sheet {
        de.healthbuddy.app.ai.Bls.load(java.io.File("src/main/assets/bls.tsv").readLines().asSequence())
        de.healthbuddy.app.ui.FoodSheet(
            null, MealType.MEAL_TYPE_SNACK, {}, {}, initialName = "Zimt",
            templates = listOf(de.healthbuddy.app.food.FoodTemplate("Zimtschnecke vom Bäcker", 320.0, 6.0)),
            onAskAi = {}, searchPreview = true,
        )
    }

    // ---- Werte pro 100 g ----
    private val myFoods = listOf(
        de.healthbuddy.app.food.OwnFood(1, "Brot vom Bäcker", 236.0),
        de.healthbuddy.app.food.OwnFood(2, "Proteinriegel Nuss", 364.0, 33.0, 30.0, 4.0, 13.0),
        de.healthbuddy.app.food.OwnFood(3, "Skyr Vanille", 78.0, 9.4, 9.6, 9.1, 0.2),
    )

    @Test fun pro100_anlegen() = sheet {
        de.healthbuddy.app.ui.FoodSheet(
            null, MealType.MEAL_TYPE_BREAKFAST, {}, {}, initialName = "Skyr Vanille", initialCount = 180.0, onSaveOwn = {},
            initialLabel = de.healthbuddy.app.ui.LabelValues("78", "9,4", "0,2", "9,6", "9,1"),
        )
    }

    // ---- Designs: Menge erst auf der Essensseite ----
    private val later = de.healthbuddy.app.ui.AmountLater(true, { _, _ -> }, {}, {})
    private fun einmal(name: String, font: Float = 1f, label: de.healthbuddy.app.ui.LabelValues? = null, search: Boolean = false, initial: de.healthbuddy.app.FoodEntry? = null) {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(screenHeight = 2070, fontScale = font))
        sheet {
            if (search) de.healthbuddy.app.ai.Bls.load(java.io.File("src/main/assets/bls.tsv").readLines().asSequence())
            de.healthbuddy.app.ui.FoodSheet(initial, MealType.MEAL_TYPE_BREAKFAST, {}, {}, initialName = name, ownFoods = if (search) myFoods else emptyList(), onSaveOwn = {}, onAskAi = {}, searchPreview = search, initialLabel = label, collect = "Dazulegen", later = later, per100 = initial == null)
        }
    }
    private val skyrLabel = de.healthbuddy.app.ui.LabelValues("78", "9,4", "0,2", "9,6", "9,1")
    private val pizza = de.healthbuddy.app.FoodEntry("", "Pizza beim Italiener", 850.0, java.time.Instant.now(), MealType.MEAL_TYPE_BREAKFAST, true, 32.0)
    @Test fun einmal_1_werte() = einmal("Skyr Vanille", label = skyrLabel)
    @Test fun einmal_2_bekannt() = einmal("Sky", search = true)
    @Test fun einmal_3_gesamt() = einmal("", initial = pizza)
    @Test fun einmal_4_werte_gross() = einmal("Skyr Vanille", 1.3f, skyrLabel)
    @Test fun einmal_5_gesamt_gross() = einmal("", 1.3f, initial = pizza)
    @Test fun einmal_7_tabelle() = einmal("Pizza beim Italiener")
    @Test fun einmal_6_werte_riesig() = einmal("Skyr Vanille", 1.5f, skyrLabel)

    @Test fun pro100_leer() = sheet { de.healthbuddy.app.ui.FoodSheet(null, MealType.MEAL_TYPE_BREAKFAST, {}, {}, onSaveOwn = {}) }

    @Test fun pro100_suche() = sheet {
        de.healthbuddy.app.ai.Bls.load(java.io.File("src/main/assets/bls.tsv").readLines().asSequence())
        de.healthbuddy.app.ui.FoodSheet(null, MealType.MEAL_TYPE_BREAKFAST, {}, {}, initialName = "Sky", ownFoods = myFoods, onSaveOwn = {}, onAskAi = {}, searchPreview = true)
    }

    @Test fun pro100_menge() = sheet {
        de.healthbuddy.app.ui.FoodSheet(null, MealType.MEAL_TYPE_BREAKFAST, {}, {}, initialName = "Skyr Vanille", initialCount = 250.0, ownFoods = myFoods, onSaveOwn = {})
    }

    // ---- Barcode und Nährwertfoto ----
    private fun labelPhoto(): android.graphics.Bitmap {
        val b = android.graphics.Bitmap.createBitmap(900, 480, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(b)
        c.drawColor(0xFFB7D0DE.toInt())
        c.rotate(-2f, 450f, 240f)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        p.color = 0xFFFFFFFF.toInt(); c.drawRect(120f, 40f, 780f, 440f, p)
        p.color = 0xFF111111.toInt(); p.textSize = 40f
        listOf("Nährwerte je 100 g" to "", "Energie" to "331 kJ / 78 kcal", "Fett" to "0,2 g", "Kohlenhydrate" to "9,6 g", "davon Zucker" to "9,1 g", "Eiweiß" to "9,4 g")
            .forEachIndexed { i, (l, r) -> c.drawText(l, 150f, 100f + i * 62, p); c.drawText(r, 750f - p.measureText(r), 100f + i * 62, p) }
        return b
    }

    private fun labelCheck(protein: Double) = sheet {
        de.healthbuddy.app.ui.LabelCheckCard(
            de.healthbuddy.app.food.LabelReading("Skyr Vanille", 78.0, 331.0, protein, 0.2, 9.6, 9.1), labelPhoto(), "4012345678901", emptyList(), {}, {}, {},
        )
    }

    @Test fun scan_unbekannt() = sheet {
        de.healthbuddy.app.ui.LabelMissingCard(LabelState.Missing(LabelState.Why.UNKNOWN, "4012345678901"), {}, {}, {}, {})
    }
    @Test fun scan_pruefen() = labelCheck(9.4)
    @Test fun scan_pruefen_komma() = labelCheck(94.0)

    @Test fun pro100_liste() = sheet { de.healthbuddy.app.ui.OwnFoodsCard(myFoods, {}, {}, {}, {}) }
    @Test fun pro100_aendern() = sheet { de.healthbuddy.app.ui.OwnFoodEditorCard(myFoods.last(), myFoods, {}, {}, {}) }

    @Test fun essen_portion() = sheet {
        de.healthbuddy.app.ui.FoodSheet(null, MealType.MEAL_TYPE_BREAKFAST, {}, {}, initialName = "Käse", initialCount = 2.0)
    }

    @Test
    fun gestern_karte() = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            val y = LocalDate.now().minusDays(1)
            fun at(h: Int, m: Int) = y.atTime(h, m).atZone(java.time.ZoneId.systemDefault()).toInstant()
            val foods = listOf(
                FoodEntry("y1", "Müsli mit Milch", 420.0, at(7, 30), MealType.MEAL_TYPE_BREAKFAST, true),
                FoodEntry("y2", "Linsensuppe", 560.0, at(12, 45), MealType.MEAL_TYPE_LUNCH, true),
                FoodEntry("y3", "Chips", 290.0, at(23, 45), MealType.MEAL_TYPE_SNACK, true),
            )
            Column(Modifier.background(MaterialTheme.colorScheme.background).padding(16.dp)) {
                YesterdayCard(foods, {}, {})
                Spacer(Modifier.height(12.dp))
                YesterdayCard(foods, {}, {}, initiallyOpen = true)
            }
        }
    }

    @Test
    fun heute_einfach() = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            val simpleHome = home.copy(
                simple = true, welcomeBack = true,
                adjustNote = "In 3 Wochen hast du im Schnitt 2.180 kcal gegessen und dein Trend lag bei −0,31 kg pro Woche.",
                adjustOfferKcal = 2050, adjustOldKcal = 2200,
            )
            Frame(0) { DayContent(simpleHome, summary, 2200, noActions, {}, {}, {}, {}, {}, hour = 19, proteinGoal = 150) }
        }
    }

    // ---- Farbschemas, zugeklappte Mahlzeiten, Figur nach BMI ----

    private fun themed(choice: de.healthbuddy.app.ui.ThemeChoice, collapsed: Boolean = false) {
        de.healthbuddy.app.ui.AppTheme.choice = choice
        try {
            paparazzi.snapshot {
                HealthBuddyTheme(dark = false, dynamic = false) {
                    Frame(0) {
                        DayContent(
                            home, summary, 2000, noActions, {}, {}, {}, {}, {}, hour = 19, proteinGoal = 150, onResync = {},
                            waterMl = 1250, waterGoalMl = 2000, onWater = {}, week = demoWeek(), mealsCollapsed = collapsed,
                        )
                    }
                }
            }
        } finally {
            de.healthbuddy.app.ui.AppTheme.choice = de.healthbuddy.app.ui.ThemeChoice.AUTO
        }
    }

    @Test fun farbe_0_klassisch() = themed(de.healthbuddy.app.ui.ThemeChoice.AUTO)
    @Test fun farbe_1_ozean() = themed(de.healthbuddy.app.ui.ThemeChoice.OCEAN)
    @Test fun farbe_2_sonnenuntergang() = themed(de.healthbuddy.app.ui.ThemeChoice.SUNSET)
    @Test fun farbe_3_mitternacht() = themed(de.healthbuddy.app.ui.ThemeChoice.NIGHT)
    @Test fun mahlzeiten_zugeklappt() = themed(de.healthbuddy.app.ui.ThemeChoice.AUTO, collapsed = true)

    @Test fun farbschema_auswahl() = sheet {
        androidx.compose.material3.Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("Farbschema")
                de.healthbuddy.app.ui.ThemePicker(de.healthbuddy.app.ui.ThemeChoice.OCEAN) {}
            }
        }
    }

    private fun bmiGalerie(sex: de.healthbuddy.app.goal.Sex) = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.material3.Surface {
                val list = if (sex == de.healthbuddy.app.goal.Sex.FEMALE) de.healthbuddy.app.ui.AvatarBases.WOMEN else de.healthbuddy.app.ui.AvatarBases.MEN
                // je Stufe eine Person; der BMI liegt bewusst etwas über der Stufe (abgerundet)
                val cases = listOf(
                    17.5 to "Untergewicht", 21.0 to "Normal", 23.0 to "Normal, viel Muskeln",
                    26.0 to "Übergewicht", 28.5 to "Übergewicht", 31.0 to "Adipositas I",
                    33.5 to "Adipositas I", 36.0 to "Adipositas II", 39.0 to "Adipositas II",
                ).map { (bmi, label) ->
                    val base = if (label.contains("Muskeln")) list.first { it.muscular } else de.healthbuddy.app.ui.AvatarBases.stageFor(list, bmi)
                    bmi to (label to base)
                }
                Column(Modifier.padding(8.dp)) {
                    cases.chunked(3).forEach { row ->
                        androidx.compose.foundation.layout.Row {
                            row.forEach { (bmi, info) ->
                                val (label, base) = info
                                // Normalgewicht: Bauch 8 % über der schlanken Figur (früher hätte das schon „etwas mehr“ ergeben)
                                val g = base.girths
                                androidx.compose.foundation.layout.Column(Modifier.weight(1f), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                                    androidx.compose.runtime.CompositionLocalProvider(
                                        de.healthbuddy.app.ui.LocalAvatarProfile provides de.healthbuddy.app.ui.AvatarProfile(sex, bmi),
                                    ) {
                                        de.healthbuddy.app.ui.AvatarFigure(g, null, Modifier.fillMaxWidth().aspectRatio(0.8f))
                                    }
                                    Text("BMI ${bmi.toString().replace('.', ',')}", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                                    Text(if (base.muscular) label else "$label · Stufe ${base.bmi.toString().replace(".0", "").replace('.', ',')}", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test fun figur_bmi_maenner() = bmiGalerie(de.healthbuddy.app.goal.Sex.MALE)
    @Test fun figur_bmi_frauen() = bmiGalerie(de.healthbuddy.app.goal.Sex.FEMALE)
    // ================= Neue Funktionen 1–8 =================

    private fun demoTrend(): de.healthbuddy.app.analysis.TrendReport {
        val today = LocalDate.now()
        val w = (0..55).filter { it % 2 == 0 || it % 7 == 3 }.map { i ->
            today.minusDays((55 - i).toLong()) to 94.0 - i * 0.075 + listOf(0.6, -0.4, 0.2, 0.9, -0.7, 0.1, -0.2)[i % 7]
        }
        val intake = (1..28).associate { today.minusDays(it.toLong()) to 2050.0 + (it * 97 % 300) }
        return de.healthbuddy.app.analysis.TrendAnalysis.build(w, intake, emptyMap(), 2100, -500, 85.0, de.healthbuddy.app.goal.GoalDirection.LOSE, today)!!
    }

    @Test fun neu_1_prognose() = page { de.healthbuddy.app.ui.TrendContent(demoTrend(), false, {}) }

    @Test fun neu_1_verlauf() = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            Frame(1) { HistoryContent(2000, history, weights, 85.0, trendReport = demoTrend(), onOpenTrend = {}, onOpenCoach = {}) }
        }
    }

    @Composable private fun coach(question: String? = null, ids: List<String> = emptyList(), answer: String = "") =
        de.healthbuddy.app.ui.CoachContent(
            if (question == null) emptyList() else listOf(
                de.healthbuddy.app.coach.ChatMessage(true, question, 0),
                de.healthbuddy.app.coach.Coach.message(answer, "Groq", ids.mapNotNull(de.healthbuddy.app.coach.Knowledge::card)),
            ),
            busy = false, provider = "Groq", gain = false, teen = false, onAsk = {}, onClear = {}, onBack = {},
        )

    @Test fun coach_1_start() = page { coach() }

    @Test fun coach_2_protein() = page {
        coach(
            "Wie esse ich mehr Protein?", listOf("protein"),
            """{"kern":"Dir fehlen heute noch **72 g**. Mit zwei Dingen schaffst du das.","titel":"Passt heute noch","liste":["Hähnchenbrust 150 g mit Gemüse: 45 g Protein, 300 kcal","Magerquark 250 g mit Beeren: 31 g Protein, 220 kcal"],
            "schritte":[{"titel":"Beim Frühstück ansetzen","text":"Dort sind es im Schnitt nur **9 g**. Ziel sind 25 bis 30 g, zum Beispiel mit Skyr."},{"titel":"Erst die Proteinquelle","text":"Dann Gemüse und Beilage dazu."}]}""",
        )
    }

    @Test fun coach_3_schlaf() = page {
        coach(
            "Ich kann schlecht schlafen, was sollte ich vermeiden?", listOf("schlaf"),
            """{"kern":"Bei dir fallen zwei Dinge auf: später Kaffee und wechselnde Zeiten.","titel":"Lieber vermeiden","liste":["Kaffee nach dem Mittagessen, gestern um **16:10 Uhr**","Alkohol als Einschlafhilfe","Schweres Essen am späten Abend","Nachts auf die Uhr schauen"],
            "schritte":[{"titel":"Feste Aufstehzeit","text":"Auch am Wochenende. Deine Zeiten schwanken um **±55 min**."},{"titel":"Erst müde ins Bett","text":"Nach etwa 15 Minuten noch wach? Steh auf und mach etwas Ruhiges bei wenig Licht."}]}""",
        )
    }

    @Test fun coach_4_ohne_ki() = page {
        val c = de.healthbuddy.app.coach.Knowledge.card("routine")!!
        val a = de.healthbuddy.app.coach.Expert.offline(listOf(c))!!
        de.healthbuddy.app.ui.CoachContent(
            listOf(
                de.healthbuddy.app.coach.ChatMessage(true, "Wie kann ich jetzt noch schnell Routine reinkriegen?", 0),
                de.healthbuddy.app.coach.ChatMessage(false, a.plain(), 0, "Geprüfte Grundregeln, ohne KI", a, c.topic.name, listOf(c.id)),
            ),
            busy = false, provider = "Gemini Nano", gain = false, teen = false, onAsk = {}, onClear = {}, onBack = {},
        )
    }

    /** Beim Tippen wird aus dem Mikrofon „Senden“. */
    @Test fun coach_6_getippt() = page { de.healthbuddy.app.ui.CoachContent(emptyList(), false, "Groq", false, false, {}, {}, {}, initialInput = "Wie schlafe ich besser?") }

    @Test fun coach_5_quellen() = sheet { de.healthbuddy.app.ui.SourceList(de.healthbuddy.app.coach.Knowledge.card("protein")!!.sources) }

    private val demoMenu = de.healthbuddy.app.coach.MenuResult(
        de.healthbuddy.app.coach.Menu.sorted(
            listOf(
                de.healthbuddy.app.coach.MenuDish("Gegrillte Hähnchenbrust mit Ofengemüse", 520.0, 48.0, 2, "Soße extra, dann bestimmst du die Menge"),
                de.healthbuddy.app.coach.MenuDish("Lachsfilet mit Blattspinat und Kartoffeln", 640.0, 38.0, 2, "Kartoffeln statt Kroketten"),
                de.healthbuddy.app.coach.MenuDish("Caesar Salad mit Hähnchen", 610.0, 35.0, 1, "Dressing extra, Croutons weglassen"),
                de.healthbuddy.app.coach.MenuDish("Spaghetti Carbonara", 980.0, 32.0, 0, "Halbe Portion oder teilen"),
                de.healthbuddy.app.coach.MenuDish("Schnitzel Wiener Art mit Pommes", 1150.0, 42.0, 0, "Salat statt Pommes"),
                de.healthbuddy.app.coach.MenuDish("Gemüse-Curry mit Reis", 720.0, 16.0, 1, "Mit Tofu oder Hähnchen für mehr Eiweiß"),
            ),
        ),
        kcalLeft = 780, proteinLeft = 45, source = "Gemini Cloud", costUsd = 0.0012,
    )

    @Test fun neu_4_speisekarte() = sheet { de.healthbuddy.app.ui.MenuCard(demoMenu, false, {}, {}) }

    private val demoRecipes = listOf(
        de.healthbuddy.app.food.Recipe(
            1, "Chili con Carne", 4.0,
            listOf(
                de.healthbuddy.app.food.RecipeItem("Rinderhackfleisch", 500.0, 1085.0, 100.0, 0.0, 75.0),
                de.healthbuddy.app.food.RecipeItem("Kidneybohnen", 250.0, 255.0, 18.0, 38.0, 1.0),
                de.healthbuddy.app.food.RecipeItem("Mais", 140.0, 120.0, 4.0, 22.0, 2.0),
                de.healthbuddy.app.food.RecipeItem("passierte Tomaten", 400.0, 140.0, 6.0, 24.0, 1.0),
                de.healthbuddy.app.food.RecipeItem("Zwiebeln", 160.0, 45.0, 2.0, 8.0, 0.0),
                de.healthbuddy.app.food.RecipeItem("Olivenöl", 10.0, 90.0, 0.0, 0.0, 10.0),
            ),
            "🍲",
        ),
        de.healthbuddy.app.food.Recipe(2, "Overnight Oats", 1.0, listOf(de.healthbuddy.app.food.RecipeItem("Haferflocken", 60.0, 225.0, 8.0, 35.0, 4.0), de.healthbuddy.app.food.RecipeItem("Skyr", 150.0, 95.0, 16.0, 6.0, 0.3)), "🥣"),
        de.healthbuddy.app.food.Recipe(3, "Lasagne", 6.0, listOf(de.healthbuddy.app.food.RecipeItem("Lasagne gesamt", 2400.0, 3600.0, 190.0, 300.0, 170.0)), "🍝"),
    )

    @Test fun neu_5_rezepte() = sheet { de.healthbuddy.app.ui.RecipesCard(demoRecipes, { _, _ -> }, {}, {}, {}, initialOpen = 1) }
    @Test fun neu_5_rezept_anlegen() = sheet { de.healthbuddy.app.ui.RecipeEditorCard(demoRecipes.first(), { emptyList() }, {}, {}, {}) }

    @Test fun neu_6_was_noch() = sheet {
        val own = listOf(
            de.healthbuddy.app.food.FoodTemplate("Skyr Natur, 250 g", 160.0, 27.0, 10.0, 0.5),
            de.healthbuddy.app.food.FoodTemplate("Vollkornbrot mit Käse", 280.0, 14.0, 26.0, 13.0),
        )
        val local = de.healthbuddy.app.food.Suggest.suggest(640.0, 42.0, own, demoRecipes, false)
        val ai = listOf(
            de.healthbuddy.app.food.Suggestion("🍳", de.healthbuddy.app.food.FoodTemplate("Rührei aus 3 Eiern mit Spinat und 1 Scheibe Vollkornbrot", 380.0, 26.0, 20.0, 20.0), "ki", "schnell, viel Eiweiß"),
        )
        de.healthbuddy.app.ui.SuggestCard(640.0, 42.0, false, local, ai, false, null, {}, {}, {}, {}, onFridge = {})
    }


    private fun fridgeSheet(kcal: Double, protein: Double, items: List<de.healthbuddy.app.food.FridgeItem>) = sheet {
        val v = de.healthbuddy.app.food.Fridge.judge(items, kcal, protein, false)
        de.healthbuddy.app.ui.FridgeCard(items, v, null, kcal, protein, false, "Gemini Cloud", {}, {}, { _, _ -> }, {}, {})
    }

    @Test fun kuehlschrank_passt() = fridgeSheet(640.0, 42.0, FridgeSamples.PUDDING)
    @Test fun kuehlschrank_nichts() = fridgeSheet(210.0, 42.0, FridgeSamples.NOTHING)
    @Test fun kuehlschrank_unsicher() = fridgeSheet(640.0, 42.0, FridgeSamples.NOTHING + FridgeSamples.TUNA)

    @Test fun neu_7_fasten() = page {
        val fast = de.healthbuddy.app.analysis.FastingState(Instant.now().minus(Duration.ofMinutes(13 * 60 + 20)), Duration.ofMinutes(13 * 60 + 20), 16)
        de.healthbuddy.app.ui.FastingContent(fast, true, 16, false, {}, {}, {})
    }

    private fun fakePhoto(seed: Int): androidx.compose.ui.graphics.ImageBitmap {
        val w = 300; val h = 400
        val bmp = androidx.compose.ui.graphics.ImageBitmap(w, h)
        val c = androidx.compose.ui.graphics.Canvas(bmp)
        val paint = androidx.compose.ui.graphics.Paint()
        paint.color = androidx.compose.ui.graphics.Color(0xFFE9E4EF); c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.color = androidx.compose.ui.graphics.Color(0xFF9C8FB5)
        val waist = 70f - seed * 9f
        c.drawCircle(androidx.compose.ui.geometry.Offset(150f, 80f), 34f, paint)
        c.drawRect(150f - waist, 125f, 150f + waist, 290f, paint)
        c.drawRect(150f - waist + 8f, 290f, 145f, 395f, paint)
        c.drawRect(155f, 290f, 150f + waist - 8f, 395f, paint)
        return bmp
    }

    private val demoPhotos = listOf(
        de.healthbuddy.app.ui.PhotoItem("a", LocalDate.now().minusDays(92), 94.1) { fakePhoto(0) },
        de.healthbuddy.app.ui.PhotoItem("b", LocalDate.now().minusDays(61), 92.3) { fakePhoto(1) },
        de.healthbuddy.app.ui.PhotoItem("c", LocalDate.now().minusDays(31), 90.6) { fakePhoto(2) },
        de.healthbuddy.app.ui.PhotoItem("d", LocalDate.now().minusDays(1), 89.2) { fakePhoto(3) },
    )

    @Test fun neu_8_fotos_karte() = sheet { de.healthbuddy.app.ui.ProgressPhotoCard(demoPhotos, LocalDate.now(), {}, {}, {}) }
    @Test fun neu_8_vergleich() = page { de.healthbuddy.app.ui.PhotoCompareContent(demoPhotos, {}, {}) }

    @Test fun neu_schnell_eintragen() = sheet {
        de.healthbuddy.app.ui.QuickAddCard(
            MealType.MEAL_TYPE_DINNER, "Abendessen", emptyList(), emptyList(), emptyList(), {}, {}, {}, {}, {}, {}, {}, {}, {},
            onBarcode = {}, onRecipes = {}, onOwnFoods = {}, onMenu = {},
        )
    }

    // ================= Eiweiß-Ampel =================

    /** Beispieltag, Nährwerte aus dem BLS. */
    private val proteinDay = DaySummary(
        steps = 8432, eatenKcal = 1068.0, totalBurnedKcal = 2380.0, activeBurnedKcal = 410.0, sleepMinutes = 410, proteinG = 79.1,
        foods = listOf(
            FoodEntry("p1", "Haferflocken, 60 g", 209.0, today(7, 30), MealType.MEAL_TYPE_BREAKFAST, true, 7.9),
            FoodEntry("p2", "Milch, 200 ml", 88.0, today(7, 30), MealType.MEAL_TYPE_BREAKFAST, true, 7.0),
            FoodEntry("p3", "Banane, 100 g", 79.0, today(7, 30), MealType.MEAL_TYPE_BREAKFAST, true, 1.3),
            FoodEntry("p4", "Hähnchenbrust, 150 g", 164.0, today(12, 30), MealType.MEAL_TYPE_LUNCH, true, 34.8),
            FoodEntry("p5", "Reis, 1 Portion", 246.0, today(12, 30), MealType.MEAL_TYPE_LUNCH, true, 5.5),
            FoodEntry("p6", "Brokkoli, 150 g", 53.0, today(12, 30), MealType.MEAL_TYPE_LUNCH, true, 5.4),
            FoodEntry("p7", "Skyr, 150 g", 96.0, today(15, 30), MealType.MEAL_TYPE_SNACK, true, 15.5),
            FoodEntry("p8", "Milchschokolade, 25 g", 133.0, today(15, 30), MealType.MEAL_TYPE_SNACK, true, 1.7),
        ),
    )

    private fun proteinMeals(open: Int) = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.material3.Surface {
                Box(Modifier.padding(14.dp)) {
                    de.healthbuddy.app.ui.MealsCard(proteinDay, 2240.0, 16, {}, {}, {}, {}, {}, {}, openMeal = open, proteinGoal = 130)
                }
            }
        }
    }

    @Test fun eiweiss_mahlzeiten() = proteinMeals(MealType.MEAL_TYPE_LUNCH)

    @Test fun eiweiss_mahlzeiten_dunkel() {
        de.healthbuddy.app.ui.AppTheme.choice = de.healthbuddy.app.ui.ThemeChoice.NIGHT
        try { proteinMeals(MealType.MEAL_TYPE_LUNCH) } finally { de.healthbuddy.app.ui.AppTheme.choice = de.healthbuddy.app.ui.ThemeChoice.AUTO }
    }

    @Test fun eiweiss_seite() = page {
        val ideas = de.healthbuddy.app.food.Suggest.suggest(1170.0, 51.0, emptyList(), emptyList()).filter { it.template.proteinG >= 12 }.take(3)
        de.healthbuddy.app.ui.ProteinContent(proteinDay.foods, proteinDay.proteinG, 130, ideas, onBack = {})
    }

    @Test fun eiweiss_suche() = sheet {
        de.healthbuddy.app.ai.Bls.load(java.io.File("src/main/assets/bls.tsv").readLines().asSequence())
        de.healthbuddy.app.ui.FoodSheet(
            null, MealType.MEAL_TYPE_SNACK, {}, {}, initialName = "Quark",
            templates = listOf(de.healthbuddy.app.food.FoodTemplate("Quark mit Beeren", 220.0, 31.0)),
            onAskAi = {}, searchPreview = true,
        )
    }

    // ---- Kleine Fenster beim Antippen ----
    private fun windows(dark: Boolean = false, content: @Composable () -> Unit) = paparazzi.snapshot {
        HealthBuddyTheme(dark = dark, dynamic = false) {
            Column(
                Modifier.background(if (dark) androidx.compose.ui.graphics.Color(0xFF05060F) else androidx.compose.ui.graphics.Color(0xFF8C8A99)).fillMaxWidth().padding(24.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(20.dp),
            ) { content() }
        }
    }

    private val lose = de.healthbuddy.app.goal.GoalDirection.LOSE

    @Composable
    private fun WeightAndDay() {
        de.healthbuddy.app.ui.WeightWindow(weights, 96.0, 85.0, lose, {}, {}, {})
        de.healthbuddy.app.ui.TodayWindow(summary, 2000, 50, 150, 10000, false, {}, {}, {}, {}, {})
    }

    @Test fun fenster_1_gewicht_tag() = windows { WeightAndDay() }
    @Test fun fenster_1_dunkel() = windows(dark = true) { WeightAndDay() }

    @Test fun fenster_2_tag_trinken() = windows {
        de.healthbuddy.app.ui.DayWindow(LocalDate.now().minusDays(2), summary, 2000, 50, {}, onFood = {}, onSport = {})
        de.healthbuddy.app.ui.WaterWindow(1250, 0, 2000, {}, {})
    }

    @Test fun fenster_3_schritte_medaille() = windows {
        de.healthbuddy.app.ui.StepsWindow(history.takeLast(7).map { it.date to it.steps }, 10000, {}, {})
        de.healthbuddy.app.ui.MedalWindow(home.milestone!!, 80.0, {}, {})
        de.healthbuddy.app.ui.ExplainWindow(
            de.healthbuddy.app.ui.InfoWindow.Explain("🌙", "Effizienz", "Anteil der Zeit im Bett, in der du wirklich geschlafen hast. Ab 85 % ist es gut.", "91 %"), {},
        )
    }

    @Test fun fenster_4_umfang_einheit() = windows {
        de.healthbuddy.app.ui.GirthWindow(BodyPart.WAIST, bodyHistory, {}, {})
        de.healthbuddy.app.ui.SessionWindow(sportReport.recent.first(), sportReport.zones, {}, {})
    }

    /** Karten, die bisher auf der Startseite fehlten: Zielvorschlag, Gestern, Training heute. */
    @Test fun heute_karten_zurueck() = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            Frame(0) {
                DayContent(
                    home.copy(
                        adjustNote = "In den letzten 2 Wochen hast du etwas schneller abgenommen als geplant. Du darfst mehr essen.",
                        adjustOfferKcal = 2100, adjustOldKcal = 2000, stepDone = true,
                        sleepHint = "Drei Nächte unter 7 Stunden. Heute lieber früher ins Bett.",
                    ),
                    summary, 2000, noActions, {}, {}, {}, {}, {}, hour = 15, proteinGoal = 150, onResync = {}, waterMl = 1250, onWater = {},
                    mealsCollapsed = true, yesterdayFoods = summary.foods,
                )
            }
        }
    }

    /** Stimmung und Zyklus auf der bisherigen Startseite. */
    @Test fun heute_stimmung_zyklus() = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            Frame(0) { DayContent(home, summary, 2000, noActions, {}, {}, {}, {}, {}, hour = 19, proteinGoal = 150, onResync = {}, waterMl = 1250, waterGoalMl = 2000, onWater = {}, mealsCollapsed = true, mind = de.healthbuddy.app.ui.MindTiles("gut", "Tag 19" to "Periode ab 6.1.") {}) }
        }
    }

    private val update = de.healthbuddy.app.update.UpdateInfo(
        code = 512, name = "0.3.0", url = "", sha256 = "", size = 28_400_000, builtAt = today(9, 28).toEpochMilli(),
        title = "Scanner und Nährwertfoto",
        notes = listOf("🏷️ Barcode scannen", "📸 Nährwerttabelle fotografieren", "🥫 Produkte merken sich den Barcode"),
    )

    @Composable
    private fun UpdateSteps() {
        listOf(
            de.healthbuddy.app.update.UpdateState.Available(update),
            de.healthbuddy.app.update.UpdateState.NeedsPermission(update),
            de.healthbuddy.app.update.UpdateState.Loading(update, 18_000_000),
            de.healthbuddy.app.update.UpdateState.Failed("Das Laden hat nicht geklappt. Bitte noch einmal versuchen.", update),
        ).forEach { de.healthbuddy.app.ui.UpdateWindow(it, {}, {}, {}, {}, {}, {}) }
    }

    @Test fun update_fenster() = windows { UpdateSteps() }
    @Test fun update_fenster_dunkel() = windows(dark = true) { UpdateSteps() }

    @Test fun update_einstellungen() = windows {
        de.healthbuddy.app.ui.UpdateCard("HealthBuddy 0.3.0 · Build 512 · installiert 23.12. 09:41", de.healthbuddy.app.update.UpdateState.UpToDate, true, {}, {}, {}, lastCheck = "Zuletzt nachgesehen: heute 09:42")
        de.healthbuddy.app.ui.UpdateCard("HealthBuddy 0.3.0 · Build 498 · installiert 22.12. 12:07", de.healthbuddy.app.update.UpdateState.Available(update), true, {}, {}, {}, lastCheck = "Nachsehen hat zuletzt nicht geklappt (heute 12:10), davor gestern 18:02")
    }

    /** So steht das Fenster beim Öffnen über der App. */
    @Test fun update_frage() = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            Box {
                Frame(0) {
                    DayContent(
                        home, summary, 2000, noActions, {}, {}, {}, {}, {}, hour = 15, proteinGoal = 150, onResync = {}, waterMl = 1250, onWater = {},
                        mealsCollapsed = true,
                    )
                }
                Box(Modifier.matchParentSize().background(androidx.compose.ui.graphics.Color(0x99000000)))
                Box(Modifier.padding(horizontal = 24.dp).padding(top = 170.dp)) {
                    de.healthbuddy.app.ui.UpdateWindow(de.healthbuddy.app.update.UpdateState.Available(update), {}, {}, {}, {}, {}, {})
                }
            }
        }
    }

    @Test fun update_startseite() = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            Frame(0) {
                DayContent(
                    home, summary, 2000, noActions, {}, {}, {}, {}, {}, hour = 15, proteinGoal = 150, onResync = {}, waterMl = 1250, onWater = {},
                    mealsCollapsed = true, update = update,
                )
            }
        }
    }

    // ================= Sammeln und Meine Gerichte =================

    private fun dish(name: String, kcal: Double, protein: Double, count: Int, daysAgo: Long = 1) =
        de.healthbuddy.app.food.Dish(de.healthbuddy.app.food.FoodTemplate(name, kcal, protein, count = count), System.currentTimeMillis() - daysAgo * 86_400_000L)

    private val demoDishes = listOf(
        dish("Rührei mit Tomate", 310.0, 21.0, 9), dish("Skyr mit Beeren", 210.0, 24.0, 6), dish("Käsebrot, 1 Stück", 280.0, 13.0, 4),
        dish("Nudelauflauf", 620.0, 25.0, 3, 36), dish("Linsensuppe", 390.0, 22.0, 2, 65), dish("Kartoffelsalat", 340.0, 6.0, 1, 90), dish("Pfannkuchen, 2 Stück", 420.0, 14.0, 1, 120),
    )
    private val demoFavorites = demoDishes.take(2).map { it.food }
    private val demoBasket = de.healthbuddy.app.food.Basket(
        MealType.MEAL_TYPE_BREAKFAST, today(8, 10).toEpochMilli(),
        listOf(
            de.healthbuddy.app.food.FoodTemplate("Brötchen, 2 Stück", 270.0, 9.0), de.healthbuddy.app.food.FoodTemplate("Cappuccino, 1 Tasse", 90.0, 5.0), demoDishes[0].food,
        ).map { de.healthbuddy.app.food.BasketItem(it) },
    )

    @Test fun sammeln_1_eintragen() = sheet {
        de.healthbuddy.app.ui.QuickAddCard(
            MealType.MEAL_TYPE_BREAKFAST, "Frühstück", demoFavorites, de.healthbuddy.app.food.Dishes.short(demoFavorites, emptyList(), demoDishes), emptyList(),
            {}, {}, {}, {}, {}, {}, {}, {}, {}, onBarcode = {}, onRecipes = {}, onOwnFoods = {}, onMenu = {}, basket = demoBasket, dishCount = demoDishes.size,
        )
    }
    @Test fun sammeln_2_pruefen() = sheet { de.healthbuddy.app.ui.BasketCard(demoBasket, {}, {}, {}, { _, _ -> }, {}, {}, {}) }
    @Test fun sammeln_3_gerichte() = sheet { de.healthbuddy.app.ui.DishesCard(MealType.MEAL_TYPE_BREAKFAST, demoDishes, demoFavorites, demoBasket, {}, {}, {}, {}, {}, {}) }
    @Test fun sammeln_4_sprache() = sheet {
        AnalysisCard(
            Analysis.Result(
                FoodAnalysis(true, "Nudelauflauf", listOf(FoodItem("Nudelauflauf", 0.0, 620.0, 25.0, ref = de.healthbuddy.app.food.Dishes.REF + "Nudelauflauf")), "Gemini Nano (lokal)"),
                fromVoice = true, photo = null,
            ),
        )
    }

    // ================= Nachtragen für vergangene Tage =================

    private val vorgestern = LocalDate.now().minusDays(2)
    private fun am(h: Int, m: Int) = vorgestern.atTime(h, m).atZone(java.time.ZoneId.systemDefault()).toInstant()
    private val uhrGym = de.healthbuddy.app.WorkoutEntry("u", "Krafttraining", androidx.health.connect.client.records.ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING, am(11, 10), am(11, 50), false, kcal = 240.0)
    private fun nach(content: @Composable () -> Unit) = sheet {
        val days = (1L..40L).map { LocalDate.now().minusDays(it) }
        androidx.compose.runtime.CompositionLocalProvider(
            de.healthbuddy.app.ui.LocalEntryDays provides de.healthbuddy.app.ui.EntryDays(days.filter { it.dayOfMonth % 6 != 0 }.toSet(), days.filter { it.dayOfMonth % 3 == 0 }.toSet(), { listOf(uhrGym) }),
        ) { content() }
    }
    @Test fun nachtragen_1_essen() = nach {
        de.healthbuddy.app.ui.QuickAddCard(
            MealType.MEAL_TYPE_DINNER, "Abendessen", demoFavorites, de.healthbuddy.app.food.Dishes.short(demoFavorites, emptyList(), demoDishes), emptyList(),
            {}, {}, {}, {}, {}, {}, {}, {}, {}, onBarcode = {}, onRecipes = {}, onOwnFoods = {}, onMenu = {}, dishCount = demoDishes.size, day = vorgestern, onDay = {},
        )
    }
    @Test fun nachtragen_2_pruefen() = nach { de.healthbuddy.app.ui.BasketCard(demoBasket.copy(meal = MealType.MEAL_TYPE_DINNER, at = am(19, 0).toEpochMilli()), {}, {}, {}, { _, _ -> }, {}, {}, {}) }
    @Test fun nachtragen_3_sport_auswahl() = nach { de.healthbuddy.app.ui.SportSheet({}, { _, _, _, _ -> }, emptyList(), 98.0, emptyList(), 1, 2, initialDay = vorgestern) }
    @Test fun nachtragen_4_sport_uhr() = nach {
        de.healthbuddy.app.ui.SportSheet({}, { _, _, _, _ -> }, emptyList(), 98.0, emptyList(), 1, 2, initialSport = de.healthbuddy.app.sport.SportCatalog.byKey("gym"), initialDay = vorgestern, maxHeight = 2000.dp)
    }
    @Test fun nachtragen_5_kalender() = nach { de.healthbuddy.app.ui.DayCalendar(vorgestern, LocalDate.now(), {}, {}) }
    @Test fun nachtragen_6_sprache() = nach {
        AnalysisCard(Analysis.Result(FoodAnalysis(true, "Pizza", listOf(FoodItem("Pizza Margherita", 350.0, 875.0, 35.0)), "Gemini Nano (lokal)"), fromVoice = true, photo = null), MealType.MEAL_TYPE_DINNER, vorgestern)
    }
    @Test fun nachtragen_7_tag() = windows {
        de.healthbuddy.app.ui.DayWindow(vorgestern, summary, 2000, 50, {}, onFood = {}, onSport = {}, onAddFood = {}, onAddSport = {})
    }

    private val goudas = listOf(
        de.healthbuddy.app.food.OwnFood(1, "Milbona Gouda jung", 350.0, 24.0, fatG = 28.0, code = "1"), de.healthbuddy.app.food.OwnFood(2, "Bio Gouda alt", 402.0, 27.0, fatG = 33.0, code = "2"),
    )
    private val goudaEaten = listOf(de.healthbuddy.app.food.FoodTemplate("Milbona Gouda jung, 40 g", 140.0, 9.6, fatG = 11.2, count = 4))

    @Test fun suche_gouda() = sheet {
        de.healthbuddy.app.ai.Bls.load(java.io.File("src/main/assets/bls.tsv").readLines().asSequence())
        de.healthbuddy.app.ui.FoodSheet(null, MealType.MEAL_TYPE_DINNER, {}, {}, "Gouda", templates = goudaEaten, onAskAi = {}, searchPreview = true, ownFoods = goudas, collect = "Dazulegen")
    }
    @Test fun gouda_gewaehlt() = sheet {
        de.healthbuddy.app.ui.FoodSheet(null, MealType.MEAL_TYPE_DINNER, {}, {}, "Milbona Gouda jung", templates = goudaEaten, ownFoods = goudas, collect = "Dazulegen")
    }

    // ---- Supermarkt-Produkte beim Tippen ----
    private val shopMarket by lazy { de.healthbuddy.app.ui.Market(ProductSamples.products, online = { emptyList() }, onScan = {}) }
    private fun sharp() = paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(screenHeight = 2070))
    private fun marketSearch(q: String, own: List<de.healthbuddy.app.food.OwnFood> = emptyList()) = sharp().let { sheet {
        de.healthbuddy.app.ai.Bls.load(java.io.File("src/main/assets/bls.tsv").readLines().asSequence())
        de.healthbuddy.app.ui.FoodSheet(null, MealType.MEAL_TYPE_BREAKFAST, {}, {}, q, onAskAi = {}, searchPreview = true, ownFoods = own, collect = "Dazulegen", market = shopMarket)
    } }
    @Test fun markt_1_skyr() = marketSearch("skyr", listOf(de.healthbuddy.app.food.OwnFood(1, "Skyr Mango", 78.0, 9.4, sugarG = 9.1)))
    @Test fun markt_2_lidl() = marketSearch("lidl skyr")
    @Test fun markt_3_menge() = sharp().let { sheet {
        val p = ProductSamples.products.byCode("4056489000001")!!
        de.healthbuddy.app.ui.FoodSheet(null, MealType.MEAL_TYPE_BREAKFAST, {}, {}, p.title, collect = "Dazulegen", market = shopMarket, initialProduct = p)
    } }
    @Test fun markt_4_nichts() = marketSearch("laugenecke pikant")
    @Test fun markt_5_einstellungen() = sharp().let { windows {
        de.healthbuddy.app.ui.ProductsCard(de.healthbuddy.app.food.ProductStore.State.Ready, 156_441, "2026-12-29", 4.4, {}, {})
        de.healthbuddy.app.ui.ProductsCard(de.healthbuddy.app.food.ProductStore.State.Loading(0.4f), 0, null, 0.0, {}, {})
    } }

    // ---- „Was ist neu?“ ----
    private val news = de.healthbuddy.app.update.Changelog.items
    private val skipped = news.filter { it.id in setOf("kuehlschrank", "scan", "umzug") }

    @Test fun neuerungen_fenster() = windows { de.healthbuddy.app.ui.NewsWindow(skipped, {}, {}, {}) }
    @Test fun neuerungen_fenster_dunkel() = windows(dark = true) { de.healthbuddy.app.ui.NewsWindow(skipped, {}, {}, {}) }
    @Test fun neuerungen_fenster_dieses_update() = windows { de.healthbuddy.app.ui.NewsWindow(news.filter { it.date == news.first().date }, {}, {}, {}) }
    @Test fun neuerungen_liste() = page { de.healthbuddy.app.ui.NewsPage(news, skipped.map { it.id }.toSet(), null, {}, {}) }
    @Test fun neuerungen_punkt() = page { de.healthbuddy.app.ui.NewsPage(news, skipped.map { it.id }.toSet(), "kuehlschrank", {}, {}) }

    /** Scharfe Vorlagen für die Bilder in der App (res/drawable-nodpi/news_*.webp): kurzer Bildschirm, volle Auflösung. */
    private fun newsImage(content: @Composable () -> Unit) {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(screenHeight = 1080))
        paparazzi.snapshot { HealthBuddyTheme(dark = false, dynamic = false) { content() } }
    }

    @Test fun bild_kuehlschrank() = newsImage {
        val items = FridgeSamples.PUDDING
        de.healthbuddy.app.ui.FridgeCard(items, de.healthbuddy.app.food.Fridge.judge(items, 640.0, 42.0, false), null, 640.0, 42.0, false, "Gemini Cloud", {}, {}, { _, _ -> }, {}, {})
    }
    @Test fun bild_scan() = newsImage {
        de.healthbuddy.app.ui.LabelCheckCard(
            de.healthbuddy.app.food.LabelReading("Skyr Vanille", 78.0, 331.0, 9.4, 0.2, 9.6, 9.1), labelPhoto(), "4012345678901", emptyList(), {}, {}, {},
        )
    }
    @Test fun bild_coach() = newsImage { coach() }
    @Test fun bild_lebensmittel() = newsImage { de.healthbuddy.app.ui.OwnFoodsCard(myFoods, {}, {}, {}, {}) }
    @Test fun bild_gewicht() = newsImage { de.healthbuddy.app.ui.WeightWindow(weights, 96.0, 85.0, lose, {}, {}, {}) }
    @Test fun bild_eiweiss() = newsImage { de.healthbuddy.app.ui.ProteinContent(proteinDay.foods, proteinDay.proteinG, 130, emptyList(), onBack = {}) }
    @Test fun bild_prognose() = newsImage { de.healthbuddy.app.ui.TrendContent(demoTrend(), false, {}) }
    @Test fun bild_sicherung() = newsImage { de.healthbuddy.app.ui.BackupCard(null, {}, {}) }
    @Test fun bild_rezepte() = newsImage { de.healthbuddy.app.ui.RecipesCard(demoRecipes, { _, _ -> }, {}, {}, {}, initialOpen = 1) }
    // ---- Rezept vom Foto ----
    private fun recipePhoto(): android.graphics.Bitmap {
        val b = android.graphics.Bitmap.createBitmap(900, 620, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(b)
        c.drawColor(0xFFC09A70.toInt())
        c.rotate(-2f, 450f, 310f)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        p.color = 0xFFFFFDF3.toInt(); c.drawRect(110f, 30f, 790f, 700f, p)
        p.color = 0xFFC9D8EA.toInt(); (0..8).forEach { c.drawRect(110f, 105f + it * 64, 790f, 107f + it * 64, p) }
        p.color = 0xFF26346B.toInt(); p.typeface = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.ITALIC)
        listOf("Linsensuppe", "für 4 Personen", "300 g Linsen", "400 g Kartoffeln", "3 Karotten, 1 Zwiebel", "4 Wiener Würstchen", "Öl zum Anbraten").forEachIndexed { i, t ->
            p.textSize = if (i == 0) 56f else 44f; c.drawText(t, 150f, 95f + i * 64, p)
        }
        return b
    }
    private fun recipeDraft(sure: Boolean = true) = RecipeSamples.draft().let { d -> if (sure) d else d.copy(items = d.items.mapIndexed { i, z -> if (i == 2) z.copy(sure = false) else z }) }
    private fun recipeCheck(sure: Boolean = true): @Composable () -> Unit = {
        de.healthbuddy.app.ui.RecipeCheckCard(recipeDraft(sure), listOf(recipePhoto()), {}, { _, _ -> null }, {}, {}, {})
    }
    @Test fun rezeptfoto_1_liste() = sheet { de.healthbuddy.app.ui.RecipesCard(demoRecipes, { _, _ -> }, {}, {}, {}) }
    @Test fun rezeptfoto_1_leer() = sheet { de.healthbuddy.app.ui.RecipesCard(emptyList(), { _, _ -> }, {}, {}, {}) }
    @Test fun rezeptfoto_2_pruefen() = sheet(recipeCheck())
    @Test fun rezeptfoto_2_unsicher() = sheet(recipeCheck(sure = false))
    @Test fun rezeptfoto_2_dunkel() = windows(dark = true) { recipeCheck()() }
    @Test fun rezeptfoto_3_portionen() = sheet { de.healthbuddy.app.ui.RecipePortionsCard(recipeDraft(), { _, _ -> }, {}, {}) }
    private fun waffles() = de.healthbuddy.app.food.RecipeText.parse(RecipeTextTest().waffles.also { RecipeSamples.load() })!!.let { d -> d.copy(name = "Eiswaffeln", items = d.items.map(RecipeSamples::values)) }
    @Test fun rezeptfoto_5_waffeln_1() = sheet { de.healthbuddy.app.ui.RecipeCheckCard(waffles(), emptyList(), {}, { _, _ -> null }, {}, {}, {}) }
    @Test fun rezeptfoto_5_waffeln_2() = sheet { de.healthbuddy.app.ui.RecipePortionsCard(waffles(), { _, _ -> }, {}, {}, startTimes = 2.0) }
    @Test fun rezeptfoto_5_waffeln_3() = sheet { de.healthbuddy.app.ui.RecipePortionsCard(waffles(), { _, _ -> }, {}, {}, startTimes = 2.0, startPortions = 8) }
    @Test fun rezeptfoto_3_doppelt() = sheet { de.healthbuddy.app.ui.RecipePortionsCard(recipeDraft(), { _, _ -> }, {}, {}, startTimes = 2.0) }
    @Test fun rezeptfoto_3_doppelt_10() = sheet { de.healthbuddy.app.ui.RecipePortionsCard(recipeDraft(), { _, _ -> }, {}, {}, startTimes = 2.0, startPortions = 10) }
    @Test fun rezeptfoto_3_doppelt_dunkel() = windows(dark = true) { de.healthbuddy.app.ui.RecipePortionsCard(recipeDraft(), { _, _ -> }, {}, {}, startTimes = 2.0) }
    @Test fun rezeptfoto_3_ohne_zahl() = sheet { de.healthbuddy.app.ui.RecipePortionsCard(recipeDraft().copy(portions = null, portionsText = ""), { _, _ -> }, {}, {}) }
    @Test fun rezeptfoto_3_dunkel() = windows(dark = true) { de.healthbuddy.app.ui.RecipePortionsCard(recipeDraft(), { _, _ -> }, {}, {}) }
    @Test fun rezeptfoto_4_gespeichert() = sheet { de.healthbuddy.app.ui.RecipeSavedCard(recipeDraft().recipe(4.0, 1), 3, LocalDate.now(), false, { _, _, _ -> }, {}) }
    @Test fun rezeptfoto_4_dunkel() = windows(dark = true) { de.healthbuddy.app.ui.RecipeSavedCard(recipeDraft().recipe(4.0, 1), 3, LocalDate.now(), true, { _, _, _ -> }, {}) }
    @Test fun bild_rezeptfoto() = newsImage { recipeCheck()() }

    @Test fun bild_fasten() = newsImage {
        val fast = de.healthbuddy.app.analysis.FastingState(Instant.now().minus(Duration.ofMinutes(13 * 60 + 20)), Duration.ofMinutes(13 * 60 + 20), 16)
        de.healthbuddy.app.ui.FastingContent(fast, true, 16, false, {}, {}, {})
    }
    @Test fun bild_woche() = newsImage { de.healthbuddy.app.ui.WeekPage(demoWeek(), false, {}) }
}
