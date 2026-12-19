package de.healthbuddy.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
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
import de.healthbuddy.app.ai.FoodAnalysis
import de.healthbuddy.app.ai.FoodItem
import de.healthbuddy.app.ui.AnalysisCard
import de.healthbuddy.app.ui.DayContent
import de.healthbuddy.app.ui.HealthBuddyTheme
import de.healthbuddy.app.ui.HistoryContent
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

    private val summary = DaySummary(
        steps = 8432,
        eatenKcal = 1240.0,
        totalBurnedKcal = 2380.0,
        activeBurnedKcal = 410.0,
        foods = listOf(
            FoodEntry("1", "2 Brötchen mit Salami", 520.0, today(7, 45), MealType.MEAL_TYPE_BREAKFAST, true),
            FoodEntry("2", "Apfel", 80.0, today(10, 15), MealType.MEAL_TYPE_SNACK, true),
            FoodEntry("3", "Spaghetti Bolognese", 640.0, today(12, 30), MealType.MEAL_TYPE_LUNCH, true),
        ),
        workouts = listOf(
            WorkoutEntry("w1", "Laufen", ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, today(6, 30), today(7, 5), false),
            WorkoutEntry("w2", "Krafttraining", ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING, today(18, 0), today(18, 40), true),
        ),
    )

    private val weights = (0..12).map { i ->
        WeightPoint(Instant.now().minus(Duration.ofDays((84 - i * 7).toLong())), 92.4 - i * 0.45 + (if (i % 3 == 0) 0.3 else 0.0))
    }

    private val history = (0 until 28).map { i ->
        val d = LocalDate.now().minusDays((27 - i).toLong())
        val eaten = if (i % 9 == 4) 0.0 else 1650.0 + (i * 137 % 700)
        DayTotals(d, eaten, 250.0 + (i * 53 % 400), 6000L + i * 210)
    }

    private val noActions = ScreenActions({}, {}, {}, {}, {})

    @Composable
    private fun Frame(tab: Int, content: @Composable () -> Unit) {
        Scaffold(
            bottomBar = {
                NavigationBar {
                    listOf("Heute" to Icons.Default.Today, "Verlauf" to Icons.Default.Insights, "Einstellungen" to Icons.Default.Settings)
                        .forEachIndexed { i, (label, icon) ->
                            NavigationBarItem(selected = i == tab, onClick = {}, icon = { Icon(icon, null) }, label = { Text(label) })
                        }
                }
            },
        ) { p -> Box(Modifier.padding(p)) { content() } }
    }

    @Test
    fun heute_hell() = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            Frame(0) { DayContent(summary, 2000, weights, 85f, noActions, {}, {}, {}) }
        }
    }

    @Test
    fun heute_dunkel() = paparazzi.snapshot {
        HealthBuddyTheme(dark = true, dynamic = false) {
            Frame(0) { DayContent(summary, 2000, weights, 85f, noActions, {}, {}, {}) }
        }
    }

    @Test
    fun verlauf() = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            Frame(1) { HistoryContent(2000, history, weights, 85.0) }
        }
    }

    @Test
    fun bestaetigung() = paparazzi.snapshot {
        HealthBuddyTheme(dark = false, dynamic = false) {
            androidx.compose.material3.Surface(color = androidx.compose.ui.graphics.Color(0x99000000)) {
                Box(Modifier.padding(top = 120.dp)) {
                    AnalysisCard(
                        Analysis.Result(
                            FoodAnalysis(
                                isFood = true,
                                title = "2 Brötchen mit Salami",
                                items = listOf(
                                    FoodItem("Brötchen", 120.0, 324.0, 10.8, 63.6, 1.8),
                                    FoodItem("Salami", 40.0, 152.0, 8.4, 0.4, 13.2),
                                    FoodItem("Butter", 10.0, 74.0, 0.1, 0.1, 8.3),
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
}
