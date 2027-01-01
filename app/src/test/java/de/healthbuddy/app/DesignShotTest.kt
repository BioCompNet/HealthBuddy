package de.healthbuddy.app

import de.healthbuddy.app.ui.design.fits
import de.healthbuddy.app.ui.design.cell
import de.healthbuddy.app.ui.design.TileKind
import de.healthbuddy.app.ui.design.Tile
import de.healthbuddy.app.ui.design.RAD_STYLE
import de.healthbuddy.app.ui.design.Outfit
import de.healthbuddy.app.ui.design.LocalRad
import de.healthbuddy.app.ui.design.DesignText
import de.healthbuddy.app.ui.design.BrickBody
import de.healthbuddy.app.ui.design.Brick
import de.healthbuddy.app.ui.design.Boards
import de.healthbuddy.app.ui.design.Board
import de.healthbuddy.app.ui.design.Area
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.MealType
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import de.healthbuddy.app.goal.Sex
import de.healthbuddy.app.mind.CycleAnalysis
import de.healthbuddy.app.mind.CyclePause
import de.healthbuddy.app.mind.DayNote
import de.healthbuddy.app.mind.Feeling
import de.healthbuddy.app.mind.Flow
import de.healthbuddy.app.mind.MindData
import de.healthbuddy.app.mind.MindLog
import de.healthbuddy.app.mind.MindSettings
import de.healthbuddy.app.mind.Symptom
import de.healthbuddy.app.mind.WellCheck
import de.healthbuddy.app.ui.design.MindActs
import de.healthbuddy.app.ui.design.MindScope
import de.healthbuddy.app.ui.design.StretchRun
import de.healthbuddy.app.ui.design.GymDone
import de.healthbuddy.app.ui.design.GymRunPage
import de.healthbuddy.app.gym.GymPlan
import de.healthbuddy.app.gym.GymSession
import de.healthbuddy.app.gym.GymState
import de.healthbuddy.app.gym.EgymScan
import de.healthbuddy.app.gym.Lift
import de.healthbuddy.app.gym.ScanRow
import de.healthbuddy.app.gym.StrengthTest
import de.healthbuddy.app.ui.design.EgymInput
import de.healthbuddy.app.gym.SetDone
import de.healthbuddy.app.stretch.Move
import de.healthbuddy.app.stretch.Program
import de.healthbuddy.app.stretch.StretchPlan
import de.healthbuddy.app.stretch.StretchState
import de.healthbuddy.app.ai.CostSummary
import de.healthbuddy.app.analysis.CompositionReport
import de.healthbuddy.app.analysis.DayValue
import de.healthbuddy.app.analysis.Light
import de.healthbuddy.app.analysis.Readiness
import de.healthbuddy.app.analysis.SleepAnalysis
import de.healthbuddy.app.analysis.SleepNight
import de.healthbuddy.app.analysis.SleepStage
import de.healthbuddy.app.analysis.SportAnalysis
import de.healthbuddy.app.analysis.StageSpan
import de.healthbuddy.app.analysis.TrendAnalysis
import de.healthbuddy.app.analysis.TrendReport
import de.healthbuddy.app.analysis.WeekReport
import de.healthbuddy.app.analysis.Workout
import de.healthbuddy.app.body.BodyMeasurement
import de.healthbuddy.app.body.BodyPart
import de.healthbuddy.app.coach.ChatMessage
import de.healthbuddy.app.coach.Coach
import de.healthbuddy.app.food.Basket
import de.healthbuddy.app.food.BasketItem
import de.healthbuddy.app.food.FoodTemplate
import de.healthbuddy.app.food.Suggestion
import de.healthbuddy.app.goal.GoalDirection
import de.healthbuddy.app.plan.PlanItem
import de.healthbuddy.app.plan.PlanKind
import de.healthbuddy.app.plan.Planner
import de.healthbuddy.app.plan.WeekPlan
import de.healthbuddy.app.sport.SportCatalog
import de.healthbuddy.app.ui.AppDesign
import de.healthbuddy.app.ui.AppTheme
import de.healthbuddy.app.ui.HealthBuddyTheme
import de.healthbuddy.app.ui.design.Acts
import de.healthbuddy.app.ui.design.Dash
import de.healthbuddy.app.ui.design.HandDraft
import de.healthbuddy.app.ui.design.DesignPage
import de.healthbuddy.app.ui.design.MenuCard
import de.healthbuddy.app.ui.design.Notice
import org.junit.After
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Erfundene Beispielwerte für alle Bilder. */
internal class DesignSamples {
    private val today = LocalDate.of(2026, 12, 28)
    private fun at(h: Int, m: Int) = today.atTime(h, m).atZone(ZoneId.systemDefault()).toInstant()

    private fun nights(): List<SleepNight> = listOf(445, 470, 430, 485, 460, 455, 410).mapIndexed { i, total ->
        val day = today.minusDays(6L - i); val start = day.minusDays(1).atTime(22, 30).plusMinutes((i * 17L) % 40 + if (i == 6) 22 else 0)
        val parts = listOf(25 to SleepStage.LIGHT, 35 to SleepStage.DEEP, 40 to SleepStage.LIGHT, 15 to SleepStage.REM, 35 to SleepStage.LIGHT, 35 to SleepStage.DEEP, 45 to SleepStage.LIGHT, 5 to SleepStage.AWAKE, 25 to SleepStage.REM, 60 to SleepStage.LIGHT, 7 to SleepStage.AWAKE, 20 to SleepStage.REM, 50 to SleepStage.LIGHT, (total - 385) to SleepStage.REM)
        var t = 0
        SleepNight(day, start, start.plusMinutes(parts.sumOf { it.first }.toLong()), parts.map { (m, s) -> StageSpan(t, t + m, s).also { t += m } }, restingHr = 58, hrvMs = if (i == 6) 42.0 else 48.0)
    }

    private fun workouts(): List<Workout> {
        val run = (0 until 35).map { 100 + minOf(it * 6, 48) + if (it in 14..18 || it in 24..27) 18 else 0 }
        return listOf(
            Workout("Volleyball", "🏐", today.minusDays(9).atTime(19, 0), 80, 460), Workout("Gym", "🏋️", today.minusDays(12).atTime(18, 0), 45, 260, strength = true), Workout("Schwimmen", "🏊", today.minusDays(16).atTime(18, 0), 40, 360),
            Workout("Schwimmen", "🏊", today.minusDays(6).atTime(18, 0), 45, 400), Workout("Gym", "🏋️", today.minusDays(4).atTime(18, 0), 30, 180, strength = true),
            Workout("Gym", "🏋️", today.minusDays(2).atTime(11, 0), 40, 240, strength = true), Workout("Laufband", "🏃", today.atTime(6, 30), 35, 480, run, distanceKm = 5.6),
        )
    }

    private fun y(h: Int, m: Int) = today.minusDays(1).atTime(h, m).atZone(ZoneId.systemDefault()).toInstant()
    private val gestern = listOf(
        FoodEntry("y1", "Skyr mit Apfel", 320.0, y(8, 5), MealType.MEAL_TYPE_BREAKFAST, true, 31.0), FoodEntry("y2", "Hackpfanne", 640.0, y(13, 0), MealType.MEAL_TYPE_LUNCH, true, 52.0),
        FoodEntry("y3", "Lachs mit Kartoffeln", 680.0, y(19, 0), MealType.MEAL_TYPE_DINNER, true, 45.0), FoodEntry("y4", "Käsebrot", 250.0, y(21, 30), MealType.MEAL_TYPE_SNACK, true, 15.0),
    )

    private val dishes = listOf(
        FoodTemplate("Lachs mit Kartoffeln", 580.0, 38.0), FoodTemplate("Rührei mit Brot", 460.0, 27.0), FoodTemplate("Linsensuppe", 390.0, 24.0), FoodTemplate("Käsebrot", 280.0, 14.0),
        FoodTemplate("Brötchen", 160.0, 5.0), FoodTemplate("Hackpfanne", 560.0, 40.0), FoodTemplate("Skyr mit Apfel", 220.0, 22.0), FoodTemplate("Nudelsalat", 420.0, 12.0),
    )
    val collected = Basket(MealType.MEAL_TYPE_DINNER, at(18, 20).toEpochMilli(), listOf(FoodTemplate("Lachs, 150 g", 300.0, 31.0), FoodTemplate("Kartoffeln, 250 g", 175.0, 5.0), FoodTemplate("Salat, 1 Schale", 105.0, 2.0)).map { BasketItem(it) })

    private val plan = Planner.suggest(WeekPlan(bedMin = 22 * 60 + 10, bought = setOf("tomaten", "eier", "zwiebeln"), extra = listOf("Äpfel")), today, Planner.options(dishes, emptyList(), 600.0), 600.0, 2)
        .put(PlanItem(0, today, PlanKind.SPORT, meal = 0, sport = "gym", minutes = 40, at = 17 * 60 + 30))

    fun dash(full: Boolean = true): Dash {
        if (!full) return Dash(today = today, now = LocalTime.of(9, 10), starters = Coach.starters(null, false, false), recentSports = SportCatalog.quick(emptyList(), 4))
        val kg = listOf(96.0, 95.2, 94.6, 93.6, 93.0, 92.1, 91.7, 91.0, 90.6, 90.4, 89.6, 89.2, 88.7, 88.1, 87.5, 87.0, 86.6).mapIndexed { i, v -> today.minusDays(112L - i * 7) to v } + listOf(today.minusDays(3) to 86.9, today.minusDays(1) to 86.7)
        val kcal = listOf(1980, 2110, 2350, 2480, 2220, 1890, 1240); val prot = listOf(121, 110, 104, 98, 132, 143, 48)
        return Dash(
            today = today, now = LocalTime.of(18, 20), budget = 2240.0, eaten = 1240.0, protein = 48.0, proteinGoal = 150,
            foods = listOf(
                FoodEntry("1", "2 Salamibrötchen", 520.0, at(7, 45), MealType.MEAL_TYPE_BREAKFAST, true, 19.0), FoodEntry("2", "Apfel", 80.0, at(12, 40), MealType.MEAL_TYPE_LUNCH, true, 0.5),
                FoodEntry("3", "Spaghetti Bolognese", 640.0, at(12, 30), MealType.MEAL_TYPE_LUNCH, true, 28.5),
            ),
            workouts = listOf(WorkoutEntry("w", "Laufband", ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL, at(6, 30), at(7, 5), false, kcal = 480.0)),
            steps = 8432, sleepMin = 410, waterMl = 1250, weights = kg.sortedBy { it.first }, startKg = 96.0, targetKg = 82.0,
            trend = TrendReport(TrendAnalysis.curve(kg, today), 86.8, -0.45, 2670, 28, 2172, 2500, 82.0, LocalDate.of(2027, 3, 10), LocalDate.of(2027, 2, 24), LocalDate.of(2027, 4, 1), false, false),
            readiness = Readiness(today, 61, Light.YELLOW, "Mittel", "Die Nacht war kurz. Heute locker, morgen Kraft.", listOf(
                de.healthbuddy.app.analysis.ReadinessFactor("〰️", "HRV", "42 ms", "44–52 ms", "", 40), de.healthbuddy.app.analysis.ReadinessFactor("💓", "Ruhepuls", "58 bpm", "Ø 57 bpm", "", 70),
                de.healthbuddy.app.analysis.ReadinessFactor("😴", "Schlaf", "6:50 h", "Ziel 8 h", "", 60), de.healthbuddy.app.analysis.ReadinessFactor("🏋️", "Training gestern", "430 kcal", "Ø 280 kcal", "", 60))),
            sleep = SleepAnalysis.analyze(nights(), 40, emptySet()), sport = SportAnalysis.analyze(workouts(), (0L..6L).map { DayValue(today.minusDays(it), 58.0) }, emptyList(), 40, today), trainings = workouts(),
            pulse = (0..72).map { it * 15 to if (it in 26..28) 148 else if (it < 25) 56 + it % 5 else 74 + (it * 7) % 9 },
            history = kcal.mapIndexed { i, k -> DayTotals(today.minusDays(6L - i), k.toDouble(), 400.0, 8000, prot[i].toDouble()) }, credit = mapOf(today.minusDays(6) to 200.0, today.minusDays(5) to 100.0),
            week = WeekReport(today.minusDays(6), today, 7, 2100.0, 0.3, -0.4, emptyList(), "An 5 von 7 Tagen warst du im Plan.", "Mehr Eiweiß zum Frühstück."),
            strengthDone = 1, enduranceMin = 80, often = dishes, dishes = dishes, meal = MealType.MEAL_TYPE_DINNER, ideas = listOf(Suggestion("🐟", dishes[0], "deine"), Suggestion("🍳", dishes[1], "deine")),
            body = listOf(
                BodyMeasurement(1, today.minusDays(112), mapOf(BodyPart.NECK to 41.5, BodyPart.CHEST to 110.0, BodyPart.UPPER_ARM to 35.5, BodyPart.WAIST to 108.0, BodyPart.HIPS to 112.0, BodyPart.THIGH to 64.0, BodyPart.CALF to 40.5)),
                BodyMeasurement(2, today.minusDays(70), mapOf(BodyPart.CHEST to 108.0, BodyPart.WAIST to 104.5, BodyPart.HIPS to 110.0)),
                BodyMeasurement(3, today.minusDays(42), mapOf(BodyPart.NECK to 40.6, BodyPart.CHEST to 106.0, BodyPart.WAIST to 101.8, BodyPart.HIPS to 108.2, BodyPart.THIGH to 62.0)),
                BodyMeasurement(4, today.minusDays(14), mapOf(BodyPart.NECK to 40.0, BodyPart.CHEST to 104.5, BodyPart.UPPER_ARM to 35.0, BodyPart.WAIST to 98.8, BodyPart.HIPS to 106.0, BodyPart.THIGH to 61.0, BodyPart.CALF to 40.0)),
            ),
            heightCm = 183.0, comp = CompositionReport(emptyList(), 84, -6.4, -4.9, -1.5, .77, true, "Du verlierst vor allem Fett", "Weiter so: Kraft und Eiweiß halten die Muskeln."),
            coach = listOf(ChatMessage(true, "Soll ich heute noch Krafttraining machen?"), ChatMessage(false, "Heute besser nicht. Die Nacht war kurz und du bist schon gelaufen. 15 Minuten spazieren reichen heute.")),
            starters = Coach.starters(null, false, false), costs = CostSummary(0.01, 0.42, 38, 5.0, emptyList()), provider = AiProvider.NANO, photos = 6, watchPhotos = true, bedReminder = true, plan = plan,
            recentSports = SportCatalog.quick(listOf("gym", "schwimmen", "volleyball", "gehen"), 4), version = "Build 514",
            streak = 12, jokers = 1, medal = "noch 0,7 kg" to "bis zur Medaille", step = "Iss heute eine Portion Gemüse mehr als gestern.", activeKcal = 620.0, activeGoal = 600, nights = nights(),
            yesterday = gestern, days = mapOf(today.minusDays(1) to DaySummary(steps = 10240, eatenKcal = 1890.0, proteinG = 143.0, foods = gestern, workouts = listOf(
                WorkoutEntry("g", "Volleyball", ExerciseSessionRecord.EXERCISE_TYPE_VOLLEYBALL, today.minusDays(1).atTime(19, 0).atZone(ZoneId.systemDefault()).toInstant(), today.minusDays(1).atTime(20, 15).atZone(ZoneId.systemDefault()).toInstant(), true, kcal = 430.0)))),
        )
    }

    val full = dash()

    /** Erfundene Einträge einer Frau: 40 Tage Stimmung, vier Perioden, Beschwerden davor. */
    fun mind(cycle: Boolean = true): Dash {
        val moods = listOf(4, 4, 5, 3, 2, 4, 3)
        var log = MindLog(checks = listOf(WellCheck(today.minusDays(33), listOf(2, 3, 3, 2, 3))))
        for (i in 0L..40L) log = log.put(DayNote(today.minusDays(i), moods[(i % 7).toInt()], if (i == 0L) setOf(Feeling.CALM, Feeling.TIRED) else emptySet(), 1 + ((i * 3 + 2) % 5).toInt(), if (i % 7 in 3..4) 4 else 2))
        val sleep = (0L..40L).associate { today.minusDays(it) to if (moods[(it % 7).toInt()] >= 4) 455 else 340 }
        val data = MindData(sleep, (0L..40L step 3).associate { today.minusDays(it) to 40 }, (0L..40L).associate { today.minusDays(it) to if (it % 7 in 3..4) 410.0 else 230.0 }, sleep.keys)
        if (!cycle) return full.copy(mind = log, mindData = data)
        listOf(105L to 5, 77L to 5, 47L to 5, 18L to 5).forEach { (ago, n) ->
            repeat(n) { x -> val day = today.minusDays(ago - x); log = log.put(log.on(day).copy(flow = if (x == 0 || x == n - 1) Flow.LIGHT else if (x == 1) Flow.HEAVY else Flow.MEDIUM, symptoms = if (x < 2) setOf(Symptom.CRAMPS) else emptySet(), pain = if (x == 0) 3 else null)) }
            if (ago < 100) log = log.put(log.on(today.minusDays(ago + 2)).copy(symptoms = setOf(Symptom.HEADACHE), energy = 2))
        }
        return full.copy(sex = Sex.FEMALE, budget = 1900.0, eaten = 1020.0, mind = log, mindData = data, cycle = CycleAnalysis.analyze(log.days.values, today))
    }
}

/** Bilder aller Seiten der vier Designs, 412 × 915 dp, mit erfundenen Beispielwerten. */
class DesignShotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 1133, screenHeight = 2516), maxPercentDifference = 100.0)

    private val data = DesignSamples()
    private val full = data.full
    private val collected = data.collected
    private fun dash(full: Boolean) = data.dash(full)

    @After fun back() { AppTheme.design = AppDesign.CLASSIC }

    private fun shot(name: String, content: @Composable () -> Unit) = paparazzi.snapshot(name) { HealthBuddyTheme { content() } }
    private fun pages(design: AppDesign, list: List<Pair<String, Dash>>) {
        AppTheme.design = design
        list.forEach { (p, d) -> shot("${design.name.lowercase()}_${p.ifEmpty { "start" }.replace("+", "_leer").replace(":", "_")}") { DesignPage(design, p.removeSuffix("+"), d, Acts()) } }
    }

    @Test fun cockpit() = pages(AppDesign.COCKPIT, listOf("", "weight", "sleep", "sport", "coach", "week", "tech").map { it to full } + ("food" to full.copy(basket = collected)) + ("food+" to full))
    @Test fun drehrad() = pages(AppDesign.DREHRAD, listOf("", "eat", "weight", "sleep", "sport", "coach", "week").map { it to full } + ("food" to full.copy(basket = collected)) + ("food+" to full))
    @Test fun bausteine() = pages(AppDesign.BAUSTEINE, listOf("", "edit", "weight", "sleep", "sport", "coach", "week").map { it to full } + ("food" to full.copy(basket = collected)) + ("food+" to full))
    @Test fun kachelrad() = pages(AppDesign.KACHELRAD, listOf("", "eat", "sport", "sleep", "body", "coach", "stats", "edit", "other", "measure", "measure:WAIST", "forecast", "plan", "plansport", "shop", "bed").map { it to full } + ("food" to full.copy(basket = collected)) + ("food+" to full))
    /** Vorschläge beim Tippen: Treffer, Händler, eigenes Lebensmittel, nichts gefunden, mehrere Sachen. */
    @Test fun suche() {
        de.healthbuddy.app.ai.Bls.load(java.io.File("src/main/assets/bls.tsv").readLines().asSequence()); de.healthbuddy.app.food.Bakery.load(java.io.File("src/main/assets/baecker.tsv").readLines().asSequence())
        val shop = full.copy(market = de.healthbuddy.app.ui.Market(ProductSamples.products, online = { emptyList() }))
        AppDesign.entries.drop(1).forEach { x -> AppTheme.design = x; val n = x.name.lowercase()
            shot("suche_${n}_skyr") { DesignPage(x, "food", shop.copy(typed = "skyr", often = emptyList(), dishes = emptyList()), Acts()) }
            shot("suche_${n}_lidl") { DesignPage(x, "food", shop.copy(typed = "skyr lidl"), Acts()) }
            shot("suche_${n}_eigenes") { DesignPage(x, "food", shop.copy(typed = "skyr", ownFoods = listOf(de.healthbuddy.app.food.OwnFood(1, "Skyr Mango", 78.0, 9.4))), Acts()) }
        }
        AppTheme.design = AppDesign.KACHELRAD
        val zopf = de.healthbuddy.app.food.Bakery.named("Marzipanzopf")!!
        AppDesign.entries.drop(1).forEach { x -> AppTheme.design = x; val n = x.name.lowercase()
            shot("baecker_${n}_hefezopf") { DesignPage(x, "food", shop.copy(typed = "hefezopf"), Acts()) }
            shot("baecker_${n}_menge") { DesignPage(x, "food", shop.copy(picked = listOf(zopf), basket = Basket(3, 0, listOf(BasketItem(de.healthbuddy.app.food.QuickLine.portion(zopf.title, zopf.per100, 60.0))))), Acts()) }
        }
        AppTheme.design = AppDesign.KACHELRAD
        listOf("marzipan bäcker", "skyr edeka", "zopf", "käse", "brötchen", "bäcker").forEach { q -> shot("baecker_${q.replace(" ", "_").replace("ä", "ae").replace("ö", "oe")}") { DesignPage(AppDesign.KACHELRAD, "food", shop.copy(typed = q), Acts()) } }
        shot("suche_penny") { DesignPage(AppDesign.KACHELRAD, "food", shop.copy(typed = "skyr penny"), Acts()) }
        shot("suche_netto") { DesignPage(AppDesign.KACHELRAD, "food", shop.copy(typed = "skyr netto"), Acts()) }
        shot("suche_nichts") { DesignPage(AppDesign.KACHELRAD, "food", shop.copy(typed = "laugenecke pikant"), Acts()) }
        shot("suche_mehrere") { DesignPage(AppDesign.KACHELRAD, "food", shop.copy(typed = "lachs 150 kartoffeln 250"), Acts()) }
        val p = ProductSamples.products.byCode("4056489000001")!!
        val lays = de.healthbuddy.app.food.Product("4062139005864", "Lays Chips", "Lay's", emptyList(), 526.0, 6.6, 51.0, 32.0, 0.7, 30.0, 150.0)
        fun chips(g: Double) = shop.copy(basket = Basket(3, 0, listOf(BasketItem(de.healthbuddy.app.food.QuickLine.portion(lays.title, lays.per100, g)))), picked = listOf(lays))
        AppDesign.entries.drop(1).forEach { x -> AppTheme.design = x; val n = x.name.lowercase()
            shot("mass_${n}_chips") { DesignPage(x, "food", chips(25.0), Acts()) }
            val skyr = de.healthbuddy.app.food.QuickLine.portion("Skyr Vanille", de.healthbuddy.app.ai.NutritionTable.Per100(78.0, 9.4, 9.6, 0.2, 9.1), 150.0)
            shot("einmal_${n}") { DesignPage(x, "food", shop.copy(basket = Basket(1, 0, listOf(BasketItem(skyr))), meal = 1), Acts()) }
            shot("mass_${n}_ei") { DesignPage(x, "food", shop.copy(basket = Basket(3, 0, listOf(BasketItem(de.healthbuddy.app.food.FoodTemplate("Ei, 2 Eier", 186.0, 15.0))))), Acts()) }
        }
        AppTheme.design = AppDesign.KACHELRAD
        shot("mass_zwei") { DesignPage(AppDesign.KACHELRAD, "food", chips(50.0), Acts()) }
        shot("mass_unbekannt") { DesignPage(AppDesign.KACHELRAD, "food", shop.copy(basket = Basket(3, 0, listOf(BasketItem(de.healthbuddy.app.food.FoodTemplate("Salat, 1 Schale", 105.0, 2.0))))), Acts()) }
        shot("suche_menge") { DesignPage(AppDesign.KACHELRAD, "food", shop.copy(basket = Basket(3, 0, listOf(BasketItem(de.healthbuddy.app.food.QuickLine.portion(p.title, p.per100, 125.0))))), Acts()) }
    }

    /** Von Hand auf der Essensseite: Name, Werte, gesamte Menge, danach die Menge. */
    private fun vonHand(font: Float) {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 1133, screenHeight = 2516, fontScale = font))
        de.healthbuddy.app.ai.Bls.load(java.io.File("src/main/assets/bls.tsv").readLines().asSequence()); de.healthbuddy.app.food.Bakery.load(java.io.File("src/main/assets/baecker.tsv").readLines().asSequence())
        val own = listOf(de.healthbuddy.app.food.OwnFood(1, "Skyr Vanille", 78.0, 9.4))
        val base = full.copy(market = de.healthbuddy.app.ui.Market(ProductSamples.products, online = { emptyList() }), ownFoods = own, meal = 3)
        val h = HandDraft("Skyr Vanille", per = de.healthbuddy.app.ui.LabelValues("78", "9,4"), field = 1)
        val list = listOf(
            "1_name" to base.copy(hand = HandDraft("Skyr V", naming = true), typed = ""), "2_start" to base.copy(hand = HandDraft("Skyr Vanille")), "3_werte" to base.copy(hand = h),
            "4_letztes" to base.copy(hand = h.copy(per = de.healthbuddy.app.ui.LabelValues("78", "9,4", "0,2", "9,6", "9,1"), field = 4)),
            "5_gesamt" to base.copy(hand = HandDraft("Pizza beim Italiener", whole = true, sum = de.healthbuddy.app.ui.LabelValues("850"))),
            "6_fehler" to base.copy(hand = h.copy(per = de.healthbuddy.app.ui.LabelValues("78", "9,4", "0,2", "9,6", "19"), field = 4)), "7_leer" to base.copy(hand = HandDraft()),
            "8_menge" to base.copy(basket = Basket(3, 0, listOf(BasketItem(de.healthbuddy.app.food.QuickLine.portion("Skyr Vanille", de.healthbuddy.app.ai.NutritionTable.Per100(78.0, 9.4, 9.6, 0.2, 9.1), 150.0))))),
        )
        AppDesign.entries.drop(1).forEach { x -> AppTheme.design = x
            (if (font > 1f) list.filter { it.first[0] in "345678" } else list).forEach { (n, d) -> shot("hand_${x.name.lowercase()}_${n}_${(font * 100).toInt()}") { DesignPage(x, "food", d, Acts()) } }
        }
    }
    /** Rezept aus dem Kochbuch: Bestätigung in allen Designs, auch mit Lücken. */
    private fun kochbuch(font: Float) {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 1133, screenHeight = 2516, fontScale = font))
        val tacos = (de.healthbuddy.app.food.CookLink.parse("healthbuddy://essen?v=1&name=Smash%20Burger%20Tacos&g=150&kcal=380&eiweiss=21.5&kh=15.7&zucker=2.1&fett=25.3&gesfett=9.4&ballast=0.8&salz=1.0") as de.healthbuddy.app.food.CookLink.Result.Ok).meal
        val one = de.healthbuddy.app.food.CookDraft(tacos, 3, full.today)
        val list = listOf(
            "1_portion" to one, "2_halbe" to one.copy(amount = de.healthbuddy.app.food.CookAmount(1.5)), "3_gramm" to one.copy(amount = de.healthbuddy.app.food.CookAmount(200.0, true)),
            "4_luecken" to one.copy(code = tacos.copy(grams = null, carbsG = null, satFatG = null, fiberG = null)), "5_ohne_kcal" to one.copy(code = tacos.copy(name = null, kcal = null)),
        )
        AppDesign.entries.forEach { x -> AppTheme.design = x
            list.forEach { (n, h) -> shot("kochbuch_${x.name.lowercase()}_${n}_${(font * 100).toInt()}") {
                if (x == AppDesign.CLASSIC) Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF55505C)).padding(14.dp), contentAlignment = androidx.compose.ui.Alignment.Center) { de.healthbuddy.app.ui.CookCard(h, 240.0, {}, {}, {}) }
                else DesignPage(x, "cook", full.copy(cook = h), Acts())
            } }
        }
    }
    @Test fun kochbuch_normal() = kochbuch(1f)
    @Test fun kochbuch_gross() = kochbuch(1.3f)

    @Test fun hand_normal() = vonHand(1f)
    @Test fun hand_gross() = vonHand(1.3f)
    @Test fun hand_riesig() = vonHand(1.5f)

    /** Beim Umbauen und die Tage je Bereich. */
    @Test fun tage() = listOf(AppDesign.KACHELRAD, AppDesign.DREHRAD).forEach { x -> pages(x, listOf("FOOD", "SPORT", "SLEEP", "BODY").flatMap { a -> listOf("day@$a:2026-12-27", "day@$a:2026-12-28") }.map { it to full }); AppTheme.design = x; listOf("FOOD", "SPORT", "SLEEP", "BODY").forEach { a -> shot("tage_leer_${x.name.lowercase()}_$a") { DesignPage(x, "day@$a:2026-12-28", dash(false), Acts()) } } }

    /** Essensseite für einen vergangenen Tag, leer und mit Gesammeltem. */
    @Test fun nachtragen() = AppDesign.entries.drop(1).forEach { x -> AppTheme.design = x
        val past = full.copy(entryDay = full.today.minusDays(2), before = full.yesterday, meal = 3)
        shot("nachtragen_${x.name.lowercase()}_leer") { DesignPage(x, "food", past, Acts()) }
        shot("nachtragen_${x.name.lowercase()}_korb") { DesignPage(x, "food", past.copy(basket = collected), Acts()) }
    }

    @Test fun drehrad_koerper() = pages(AppDesign.DREHRAD, listOf("measure:WAIST", "forecast", "stats").map { it to full })

    private val mindPages = listOf("moodadd", "moodwhy", "good", "breathe", "muscles", "three", "worry", "check", "cycleadd:2026-12-11", "cyclecal", "mindata")
    /** Stimmung und Zyklus in allen Designs; das bisherige hat dafür eigene Seiten. */
    @Test fun stimmung() = AppDesign.entries.forEach { design ->
        val d = data.mind(); val n = design.name.lowercase()
        AppTheme.design = design
        (listOf("mood", "cycle") + mindPages).forEach { p -> shot("mind_${n}_${p.replace(":", "_")}") { DesignPage(design, p, d, Acts(mind = MindActs(listen = {}))) } }
        if (design != AppDesign.CLASSIC) shot("mind_${n}_start") { DesignPage(design, "", d, Acts()) }
        AppTheme.design = AppDesign.CLASSIC
    }

    /** Beispieltrainings: zwei Wochen Plan A und B und zweimal der Zirkel. */
    private fun gymSample(today: java.time.LocalDate): GymState {
        fun at(back: Long) = today.minusDays(back).atTime(18, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        fun session(back: Long, p: GymPlan, plus: Double) = GymSession(at(back), at(back) + 42 * 60_000, p, p.lifts.flatMap { l -> List(p.rounds) { SetDone(l, if (l.first > 0 && l != Lift.PLANK) l.first + 20 + plus else 0.0, if (l == Lift.PLANK) 40 else if (l == Lift.CHEST_PRESS) 12 else 10) } })
        return GymState(sessions = listOf(session(19, GymPlan.A, 0.0), session(16, GymPlan.B, 0.0), session(12, GymPlan.A, 2.5), session(9, GymPlan.EGYM, 1.0), session(8, GymPlan.B, 2.5), session(5, GymPlan.A, 5.0), session(3, GymPlan.B, 5.0)))
    }

    /** Gym: Pläne, Satz eintragen mit Gewicht, Wiederholungen und Zeit, Pause, Übung wechseln, Auswertung, Verlauf. */
    @Test fun gym() = AppDesign.entries.forEach { design ->
        AppTheme.design = design; val n = design.name.lowercase(); val g = gymSample(full.today); val d = full.copy(gym = g); val t0 = System.currentTimeMillis()
        listOf("gym:A", "gym:EGYM", "gym:OWN", "gymedit:A", "gymlift:A:CHEST_PRESS").forEach { p -> shot("gym_${n}_${p.replace(":", "_")}") { DesignPage(design, p, d, Acts()) } }
        var a = g.begin(GymPlan.A, t0).run!!; repeat(4) { a = a.add(if (it < 3) 65.0 else 47.5, 10, t0 + it * 120_000, 90_000) }
        val plank = g.begin(GymPlan.A, t0).run!!.go(Lift.PLANK); val push = g.begin(GymPlan.FREE, t0).run!!.go(Lift.PUSH_UP)
        val egym = g.begin(GymPlan.EGYM, t0).run!!.go(Lift.CHEST_PRESS).add(41.0, 15, t0, 0).go(Lift.CHEST_PRESS)
        listOf("satz" to a.copy(rest = 0), "halten" to plank, "ohnegewicht" to push, "egym" to egym, "frei" to g.begin(GymPlan.FREE, t0).run!!, "pause" to a, "offen" to a.copy(last = t0 - 5 * 3600_000, rest = 0)).forEach { (k, r) ->
            shot("gym_${n}_$k") { MindScope(design) { GymRunPage(r, d.copy(gym = g.copy(run = r)), Acts(), clock = if (k == "pause") a.rest - 62_000 else t0) } }
        }
        val last = g.sessions.last { it.plan == GymPlan.A }
        shot("gym_${n}_fertig") { MindScope(design) { GymDone(last, d, Acts()) } }
        // EGYM: Bild einlesen, prüfen, Maximalkraft
        val rows = listOf(ScanRow(Lift.LEG_PRESS, 97.0, 15, 2), ScanRow(Lift.CHEST_PRESS, 42.0, 15, 2), ScanRow(Lift.ROW, 45.0, 15, 2), ScanRow(Lift.LEG_EXTENSION, 38.0), ScanRow(Lift.LAT_PULL, null, sure = false), ScanRow(Lift.ABS, 30.0, sure = false))
        val read = d.copy(egym = EgymInput(EgymScan(false, d.today.minusDays(1), true, 27, rows))); val day = d.today
        val tests = listOf(108L to 1.0, 70L to 1.04, 40L to 1.09, 12L to 1.14).flatMap { (b, f) -> listOf(Lift.LEG_PRESS to 120, Lift.CHEST_PRESS to 56, Lift.LAT_PULL to 62).map { (l, kg) -> StrengthTest(day.minusDays(b), l, Math.round(kg * f).toDouble()) } }
        listOf(Triple("foto", "gym:PHOTO", d), Triple("fotofehler", "gym:PHOTO", d.copy(egym = EgymInput(error = "Auf dem Bild ist kein EGYM-Gerät zu erkennen. Nimm die Seite, auf der die Geräte mit Gewicht stehen."))), Triple("fotoliste", "gym:PHOTO", read), Triple("fotogewicht", "gymscan:CHEST_PRESS", read),
            Triple("kraftleer", "gym:MAX", d), Triple("kraft", "gym:MAX", d.copy(gym = g.copy(tests = tests))), Triple("kraftgewicht", "gymmax", d.copy(gym = g.copy(tests = tests)))).forEach { (k, p, x) -> shot("egym_${n}_$k") { DesignPage(design, p, x, Acts()) } }
        if (design != AppDesign.CLASSIC) shot("gym_${n}_sport") { DesignPage(design, "sport", d, Acts()) }
        AppTheme.design = AppDesign.CLASSIC
    }

    /** Dehnen: Programme, eigenes, mitten in Ein- und Ausatmen, Pause vor dem Start und fertig. */
    @Test fun dehnen() = AppDesign.entries.forEach { design ->
        AppTheme.design = design; val n = design.name.lowercase()
        val d = full.copy(stretch = StretchState(own = listOf(Move.NECK, Move.CAT_COW), days = mapOf(full.today.minusDays(1) to setOf(Program.MORNING))))
        listOf("stretch:MORNING", "stretch:AFTER", "stretch:GYM", "stretch:SWIM", "stretch:VOLLEY", "stretch:OFFICE", "stretch:OWN", "stretchown", "stretchrun:MORNING").forEach { p -> shot("dehnen_${n}_${p.replace(":", "_")}") { DesignPage(design, p, d, Acts()) } }
        val plan = StretchPlan(d.stretch, Program.MORNING); val side = plan.steps.first { it.move == Move.SIDE && it.breath == 2 }.from
        listOf("ein" to side + 3000, "aus" to side + 7500, "fertig" to plan.total).forEach { (k, ms) -> shot("dehnen_${n}_$k") { MindScope(design) { StretchRun(Program.MORNING, d, Acts(), ms, running = true) } } }
        // Jede Übung einmal in der Haltung, damit man Größe und Ausschnitt sieht
        if (design == AppDesign.KACHELRAD) listOf(Program.EVENING, Program.GYM, Program.SWIM, Program.VOLLEY, Program.OFFICE).forEach { p -> val x = StretchPlan(d.stretch, p); x.moves.forEach { m -> shot("dehnen_uebung_${p.name.lowercase()}_${m.name.lowercase()}") { MindScope(design) { StretchRun(p, d, Acts(), x.steps.first { it.move == m && it.breath == 1 }.from + 9500, running = true) } } } }
        if (design != AppDesign.CLASSIC) shot("dehnen_${n}_sport") { DesignPage(design, "sport", d, Acts()) }
        AppTheme.design = AppDesign.CLASSIC
    }

    /** Noch nichts eingetragen, ohne Zyklus, spät dran, gerade Periode, Pause, schwere Wochen, jede Kachelgröße. */
    @Test fun stimmung_raender() {
        AppTheme.design = AppDesign.KACHELRAD
        val d = data.mind(); val day = d.today
        val empty = full.copy(sex = Sex.FEMALE, cycle = CycleAnalysis.analyze(emptyList(), day))
        fun at(log: MindLog) = d.copy(mind = log, cycle = CycleAnalysis.analyze(log.days.values, day))
        val late = MindLog(d.mind.days.filterKeys { it < day.minusDays(30) }); val now = MindLog((0L..2L).associate { day.minusDays(it) to DayNote(day.minusDays(it), flow = Flow.MEDIUM) })
        val pause = d.copy(mindSet = MindSettings(pause = CyclePause.PREGNANT, coachCloudMood = true), cycle = CycleAnalysis.analyze(d.mind.days.values, day, pause = CyclePause.PREGNANT))
        val low = data.mind(false).let { x -> x.copy(mind = MindLog((0L..9L).associate { day.minusDays(it) to DayNote(day.minusDays(it), 2, stress = 5) })) }
        listOf("leer" to empty, "spaet" to at(late), "jetzt" to at(now), "pause" to pause).forEach { (n, x) -> listOf("mood", "cycle", "cyclecal", "moodwhy", "mindata").forEach { p -> shot("mindrand_${n}_$p") { DesignPage(AppDesign.KACHELRAD, p, x, Acts()) } } }
        listOf("mood", "mindata", "").forEach { p -> shot("mindrand_mann_${p.ifEmpty { "start" }}") { DesignPage(AppDesign.KACHELRAD, p, data.mind(false), Acts()) } }
        listOf(AppDesign.KACHELRAD, AppDesign.DREHRAD).forEach { g -> AppTheme.design = g; listOf("MOOD", "CYCLE").forEach { a -> shot("mindtag_${g.name.lowercase()}_$a") { DesignPage(g, "day@$a:${day.minusDays(17)}", d, Acts()) } } }; AppTheme.design = AppDesign.KACHELRAD
        shot("mindrand_schwer") { DesignPage(AppDesign.KACHELRAD, "mood", low, Acts()) }
        shot("mindrand_fruchtbar") { DesignPage(AppDesign.KACHELRAD, "cyclecal", d.copy(cycle = CycleAnalysis.analyze(d.mind.days.values, day, fertile = true)), Acts()) }
        listOf(1 to 1, 2 to 1, 1 to 2, 2 to 2).forEach { (w, h) -> listOf(Area.MOOD, Area.CYCLE).forEach { a ->
            val kinds = if (a == Area.MOOD) Brick.MOOD..Brick.PRIVACY else Brick.CYCLE..Brick.CYCCAL
            shot("kachel_${a.name.lowercase()}_${w}x$h") { DesignPage(AppDesign.KACHELRAD, a.name.lowercase(), d.copy(boards = Boards().with(a, Board(Brick.entries.filter { it in kinds }.map { Tile(it, w, h) })).toText()), Acts()) }
        } }
    }

    /** Körper ohne Messungen, mit wenigen, ohne Ziel und für Jugendliche. */
    @Test fun koerper_raender() {
        AppTheme.design = AppDesign.KACHELRAD
        val few = full.copy(body = full.body.takeLast(2), trend = null, comp = null, weights = full.weights.takeLast(2))
        listOf("leer" to dash(false), "wenig" to few, "jung" to full.copy(teen = true), "zunehmen" to full.copy(direction = GoalDirection.GAIN, targetKg = 90.0, trend = null), "halten" to full.copy(direction = GoalDirection.HOLD, targetKg = 0.0)).forEach { (n, d) ->
            listOf("body", "stats", "forecast", "measure").forEach { p -> shot("koerper_${n}_$p") { DesignPage(AppDesign.KACHELRAD, p, d, Acts()) } }
        }
    }

    /** Vortage, alle Trainings und alle Nächte; lange Startseiten zusätzlich in voller Länge. */
    @Test fun vortage() = AppDesign.entries.drop(1).forEach { design -> pages(design, listOf("day:2026-12-27", "day:2026-12-28", "day@FOOD:2026-12-28", "trainings", "nights").map { it to full }) }

    /** Erster Tag ohne Daten, Modus ohne Zahlen und viele Hinweise dürfen nichts zerlegen. */
    @Test fun randfaelle() = AppDesign.entries.drop(1).forEach { design ->
        AppTheme.design = design
        listOf("", "food", "weight", "sleep", "sport", "coach", "week", "day", "trainings", "nights").forEach { p -> shot("rand_${design.name.lowercase()}_leer_${p.ifEmpty { "start" }}") { DesignPage(design, p, dash(false), Acts()) } }
        shot("rand_${design.name.lowercase()}_ohnezahlen") { DesignPage(design, "", full.copy(simple = true, notices = listOf(Notice("Neue Version ist da") {}, Notice("2 Schätzungen prüfen") {})), Acts()) }
        shot("rand_${design.name.lowercase()}_ueberplan") { DesignPage(design, "", full.copy(eaten = 2600.0, plan = WeekPlan()), Acts()) }
        shot("rand_${design.name.lowercase()}_menue") { MenuCard(false, {}, {}, {}) }
    }
}

/** Jede Kachel in allen Größen: klein und hoch nebeneinander, darunter breit und groß. */
class TileShotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 1133, screenHeight = 3300), maxPercentDifference = 100.0)

    private fun all(name: String, d: Dash, kinds: List<Brick> = Brick.entries.filter { it.fits(d) }) = kinds.chunked(2).forEachIndexed { i, two -> paparazzi.snapshot("kachel_${name}_$i") { HealthBuddyTheme { DesignText(Outfit, RAD_STYLE.ink) { CompositionLocalProvider(LocalRad provides RAD_STYLE) {
        Column(Modifier.fillMaxSize().background(Area.ALL.tint).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { two.forEach { k -> listOf(listOf(Tile(k), Tile(k, 1, 2)), listOf(Tile(k, 2, 1)), listOf(Tile(k, 2, 2))).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { row.forEach { t -> Box(Modifier.weight(1f).height((cell() * t.h + 10 * (t.h - 1)).dp)) { BrickBody(t, Area.ALL, d, Acts()) {} } } }
        } } }
    } } } } }

    @Test fun voll() = all("voll", DesignSamples().full)
    @Test fun leer() = all("leer", DesignSamples().dash(false))
    @Test fun ohne_zahlen() = all("ohnezahlen", DesignSamples().full.copy(simple = true), listOf(Brick.FREE, Brick.MEALS, Brick.PROTEIN, Brick.WEEK, Brick.ACTIVE, Brick.SPORT, Brick.IDEAS, Brick.DAYS))
    @Test fun bausteine() { AppTheme.design = AppDesign.BAUSTEINE
        listOf(1 to 2, 2 to 1, 2 to 2).forEach { (w, h) -> TileKind.entries.chunked(if (w * h == 4) 5 else 10).forEachIndexed { i, l -> paparazzi.snapshot("bausteine_${w}x${h}_$i") { HealthBuddyTheme { DesignPage(AppDesign.BAUSTEINE, "", DesignSamples().full.copy(board = Board(l.map { Tile(it, w, h) }).toText()), Acts()) } } } }
        AppTheme.design = AppDesign.CLASSIC
    }
}

/** Startseiten in voller Länge, damit auch zu sehen ist, was erst beim Schieben kommt. */
class DesignLongShotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 1133, screenHeight = 5600), maxPercentDifference = 100.0)

    @Test fun stimmung_lang() = AppDesign.entries.forEach { design ->
        AppTheme.design = design; val d = DesignSamples().mind()
        listOf("mood", "cycle", "cyclecal", "good", "moodadd", "stretch:AFTER", "stretchrun:AFTER", "stretchown", "gym:A", "gymedit:A").forEach { p -> paparazzi.snapshot("mindlang_${design.name.lowercase()}_${p.replace(":", "_")}") { HealthBuddyTheme { DesignPage(design, p, d, Acts()) } } }
        AppTheme.design = AppDesign.CLASSIC
    }

    @Test fun lang() = AppDesign.entries.drop(1).forEach { design ->
        AppTheme.design = design
        (listOf("" to "start", "sport" to "sport", "sleep" to "schlaf") + (if (design == AppDesign.KACHELRAD) listOf("eat" to "essen", "body" to "koerper", "coach" to "coach", "stats" to "statistik", "forecast" to "vorhersage") else if (design == AppDesign.DREHRAD) listOf("eat" to "essen", "weight" to "koerper") else emptyList())).forEach { (p, n) -> paparazzi.snapshot("lang_${design.name.lowercase()}_$n") { HealthBuddyTheme { DesignPage(design, p, DesignSamples().full, Acts()) } } }
        AppTheme.design = AppDesign.CLASSIC
    }
}

/** Große Systemschrift: nichts darf abgeschnitten werden. */
class DesignBigFontShotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 1133, screenHeight = 2516, fontScale = 1.3f), maxPercentDifference = 100.0)

    @Test fun start() = AppDesign.entries.drop(1).forEach { design ->
        AppTheme.design = design
        paparazzi.snapshot("gross_${design.name.lowercase()}") { HealthBuddyTheme { DesignPage(design, "", Dash(eaten = 1240.0, protein = 48.0, steps = 8432, sleepMin = 410), Acts()) } }
        AppTheme.design = AppDesign.CLASSIC
    }

    @Test fun suche() = AppDesign.entries.drop(1).forEach { x ->
        AppTheme.design = x
        de.healthbuddy.app.ai.Bls.load(java.io.File("src/main/assets/bls.tsv").readLines().asSequence()); de.healthbuddy.app.food.Bakery.load(java.io.File("src/main/assets/baecker.tsv").readLines().asSequence())
        val walnut = de.healthbuddy.app.food.FoodTemplate("Walnusskerne, 30 g", 214.0, 4.7)
        paparazzi.snapshot("gross_mass_${x.name.lowercase()}") { HealthBuddyTheme { DesignPage(x, "food", DesignSamples().full.copy(basket = Basket(3, 0, listOf(BasketItem(walnut)))), Acts()) } }
        paparazzi.snapshot("gross_suche_${x.name.lowercase()}") { HealthBuddyTheme { DesignPage(x, "food", DesignSamples().full.copy(typed = "skyr", market = de.healthbuddy.app.ui.Market(ProductSamples.products)), Acts()) } }
        AppTheme.design = AppDesign.CLASSIC
    }

    /** Das Fenster nach dem Sagen; hier war „Skyr“ abgeschnitten. */
    @Test fun fenster_nach_dem_sagen() = listOf(150.0, 75.0).forEach { g ->
        val item = de.healthbuddy.app.ai.FoodItem("Skyr", g, g * .6, g * .11, ref = "Open Food Facts: Skyr Natural, Milbona (Lidl)")
        paparazzi.snapshot("gross_fenster_${g.toInt()}") { HealthBuddyTheme(dark = false, dynamic = false) { androidx.compose.foundation.layout.Box(Modifier.padding(top = 24.dp)) {
            de.healthbuddy.app.ui.AnalysisCard(de.healthbuddy.app.Analysis.Result(de.healthbuddy.app.ai.FoodAnalysis(true, "Skyr", listOf(item, de.healthbuddy.app.ai.FoodItem("Banane", 120.0, 107.0, 1.0)), "Groq"), fromVoice = true, photo = null))
        } } }
    }

    @Test fun kacheln() = listOf("", "sleep", "sport", "day@SLEEP:2026-12-28", "day@FOOD:2026-12-28").forEach { p ->
        AppTheme.design = AppDesign.KACHELRAD
        val big = Boards().with(Area.ALL, Board(listOf(Brick.SLEEP, Brick.PROTEIN, Brick.STEPS, Brick.WATER).map { Tile(it, 2, 1) } + Tile(Brick.RECOVERY, 1, 2) + Tile(Brick.WEIGHT, 1, 2))).toText()
        if (p.isEmpty()) listOf(1.5f, 1.3f).forEach { font -> paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 1133, screenHeight = 2516, fontScale = font)); listOf(1 to 1, 1 to 2, 2 to 1, 2 to 2).forEach { (w, h) ->
            val b = Boards().with(Area.ALL, Board(listOf(Brick.MEALS, Brick.FREE, Brick.SPORT, Brick.PROTEIN).map { Tile(it, w, h) })).toText()
            paparazzi.snapshot("gross_immer_${(font * 100).toInt()}_${w}x$h") { HealthBuddyTheme { DesignPage(AppDesign.KACHELRAD, p, DesignSamples().full.copy(boards = b), Acts()) } }
        } }
        paparazzi.snapshot("gross_kacheln_${p.ifEmpty { "start" }.replace(":", "_")}") { HealthBuddyTheme { DesignPage(AppDesign.KACHELRAD, p, DesignSamples().full.copy(boards = big), Acts()) } }
        AppTheme.design = AppDesign.CLASSIC
    }
}
