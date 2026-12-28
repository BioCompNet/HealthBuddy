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
import java.time.LocalDate
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.clipToBounds
import org.junit.Rule
import org.junit.Test
import de.healthbuddy.app.ui.HistoryContent
import de.healthbuddy.app.ui.HomeData

/** Ganze Startseite von oben bis unten, mit allen neuen Karten (die echte App zeigt sie nur, wenn sie zutreffen). */
class HomeFullTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(screenHeight = 3000))

    @Test fun startseite_1() = part(0)
    @Test fun startseite_2() = part(1)
    @Test fun startseite_3() = part(2)
    @Test fun startseite_4() = part(3)
    @Test fun variante_a_1() = part(0, 1)
    @Test fun variante_a_2() = part(1, 1)
    @Test fun variante_b_1() = part(0, 2)
    @Test fun variante_b_2() = part(1, 2)

    @Test fun neu_startseite_unten() = part(1, extra = true)
    @Test fun neu_startseite_ende() = part(2, extra = true)

    /** Handy im Dunkelmodus: alle Kacheln müssen hell und lesbar bleiben. */
    @Test fun dunkel_kacheln() = part(0, dark = true, sick = false)

    private fun part(k: Int, layout: Int = 2, extra: Boolean = false, dark: Boolean = false, sick: Boolean = true) {
        val s = ScreenshotTest()
        val today = LocalDate.now()
        val nights = (0..20).map { b ->
            val d = today.minusDays(b.toLong()); val wake = d.atTime(6, 45)
            de.healthbuddy.app.analysis.SleepNight(d, wake.minusMinutes(330), wake,
                restingHr = if (b == 0) 63 else 55 + b % 3,
                hrvMs = if (b == 0) 33.0 else 50.0 + (b % 5) * 2,
                breathsPerMin = 14.0 + (b % 3) * 0.2)
        }
        val ill = de.healthbuddy.app.analysis.IllnessAnalysis.check(nights, emptyList(), emptyList(), emptyList(), today)
        val hunger = de.healthbuddy.app.analysis.SleepHungerAnalysis.todayHint(5 * 60L + 30, null, true)
        val home = s.home.copy(hungerHint = hunger)
        paparazzi.snapshot {
            HealthBuddyTheme(dark = dark, dynamic = false) {
                androidx.compose.material3.Surface(Modifier.fillMaxSize().clipToBounds()) {
                  Box(Modifier.fillMaxWidth().wrapContentHeight(androidx.compose.ui.Alignment.Top, unbounded = true).requiredHeight(4200.dp).offset(y = (-1000 * k).dp)) {
                    de.healthbuddy.app.ui.DayContent(
                        home, s.summary, 2000, s.noActions, {}, {}, {}, {}, {}, hour = 19, proteinGoal = 150, onResync = {},
                        readiness = s.demoReadiness(36.0, 61, 5.5), illness = if (sick) ill else null,
                        waterMl = 1250, waterGoalMl = 2000, onWater = {}, week = s.demoWeek(), layout = layout,
                        suggest = if (extra) 640.0 to 42.0 else null,
                        onOpenCoach = if (extra) ({}) else null,
                        fasting = if (extra) de.healthbuddy.app.analysis.FastingState(java.time.Instant.now().minusSeconds(48000), java.time.Duration.ofMinutes(800), 16) else null,
                        trendTile = if (extra) "5. März" else null,
                        yesterdayFoods = if (extra) s.summary.foods else emptyList(),
                    )
                  }
                }
            }
        }
    }
}
