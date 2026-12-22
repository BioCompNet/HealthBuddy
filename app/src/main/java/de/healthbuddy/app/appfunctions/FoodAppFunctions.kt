package de.healthbuddy.app.appfunctions

import androidx.annotation.RequiresApi
import androidx.appfunctions.AppFunctionDeclaration
import androidx.appfunctions.AppFunctionInvalidArgumentException
import androidx.appfunctions.AppFunctionSerializable
import androidx.appfunctions.AppFunctionService
import androidx.appfunctions.AppFunctionServiceEntryPoint
import de.healthbuddy.app.HealthConnectManager
import de.healthbuddy.app.Prefs
import de.healthbuddy.app.ai.FoodAi
import kotlin.math.roundToInt

/** Eine Mahlzeit, die eingetragen werden soll. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class LogMealParams(
    /** Was gegessen oder getrunken wurde, in eigenen Worten, z. B. "2 Brötchen mit Salami". */
    val description: String,
)

/** Die eingetragene Mahlzeit. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class LoggedMeal(
    /** Titel der Mahlzeit. */
    val title: String,
    /** Geschätzte Kalorien in kcal. */
    val kcal: Int,
    /** Noch übrige Kalorien für heute in kcal (fehlt, wenn Health Connect im Hintergrund nicht lesbar ist). */
    val remainingKcalToday: Int?,
)

/**
 * Funktionen, die Gemini direkt aufrufen kann ("Hey Google, trag in HealthBuddy 2 Brötchen ein"),
 * sobald die App für Gemini freigeschaltet ist (AppFunctions, Android 16+).
 * Lokal testbar mit: adb shell cmd app_function list-app-functions --package de.healthbuddy.app
 */
@RequiresApi(36)
@AppFunctionServiceEntryPoint(
    serviceName = "HealthBuddyAppFunctionService",
    appFunctionXmlFileName = "healthbuddy_app_functions",
)
abstract class BaseHealthBuddyAppFunctionService : AppFunctionService() {

    /**
     * Trägt eine Mahlzeit in HealthBuddy ein. Die Kalorien werden automatisch geschätzt.
     *
     * @param params Beschreibung der Mahlzeit.
     * @return Die eingetragene Mahlzeit mit Kalorien und den heute noch übrigen Kalorien.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun logMeal(params: LogMealParams): LoggedMeal {
        if (params.description.isBlank()) {
            throw AppFunctionInvalidArgumentException("Bitte sag, was du gegessen hast.")
        }
        val prefs = Prefs(applicationContext)
        val health = HealthConnectManager(applicationContext)
        val analysis = FoodAi(applicationContext, prefs).analyzeText(params.description)
        if (!analysis.isFood || analysis.items.isEmpty()) {
            throw AppFunctionInvalidArgumentException("Daraus konnte ich keine Mahlzeit erkennen.")
        }
        health.addFood(
            name = analysis.title,
            kcal = analysis.totalKcal,
            proteinG = analysis.totalProtein,
            carbsG = analysis.totalCarbs,
            fatG = analysis.totalFat,
            sugarG = analysis.totalSugar,
        )
        // Eintrag ist gespeichert; ein Lesefehler im Hintergrund darf nicht zu "nochmal eintragen" führen
        val remaining = try {
            val day = health.readDay()
            de.healthbuddy.app.goal.dayBudget(prefs.dailyKcalGoal, day.workoutKcal, prefs.sportCreditPct) - day.eatenKcal
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        remaining?.let { de.healthbuddy.app.widget.QuickAddWidget.update(applicationContext, it.roundToInt()) }
        return LoggedMeal(analysis.title, analysis.totalKcal.roundToInt(), remaining?.roundToInt())
    }
}
