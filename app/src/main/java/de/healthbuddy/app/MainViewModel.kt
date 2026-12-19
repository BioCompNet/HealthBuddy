package de.healthbuddy.app

import android.app.Application
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.healthbuddy.app.ai.CostLimitException
import de.healthbuddy.app.ai.CostSummary
import de.healthbuddy.app.ai.FoodAi
import de.healthbuddy.app.ai.FoodAnalysis
import de.healthbuddy.app.ai.NanoState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Was gerade mit der KI-Erkennung passiert. */
sealed interface Analysis {
    data object Idle : Analysis
    data class Running(val label: String) : Analysis
    data class Result(val analysis: FoodAnalysis, val fromVoice: Boolean, val photo: Bitmap?) : Analysis
    data class Failed(val message: String, val limitReached: Boolean, val retry: (() -> Unit)?) : Analysis
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val health = HealthConnectManager(app)
    val prefs = Prefs(app)
    val ai = FoodAi(app, prefs)
    private val bodyStore = de.healthbuddy.app.body.BodyStore(app)

    var body by mutableStateOf(bodyStore.all())
        private set

    var hasPermissions by mutableStateOf(false)
        private set
    var summary by mutableStateOf(DaySummary())
        private set
    var weights by mutableStateOf<List<WeightPoint>>(emptyList())
        private set
    var history by mutableStateOf<List<DayTotals>>(emptyList())
        private set
    var strengthWeek by mutableStateOf(0)
        private set
    var costs by mutableStateOf(ai.costs.summary(prefs.monthlyLimitUsd.toDouble()))
        private set
    var nanoState by mutableStateOf(NanoState.UNKNOWN)
        private set
    var nanoProgress by mutableStateOf<String?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var analysis by mutableStateOf<Analysis>(Analysis.Idle)
        private set
    /** Wird erhöht, wenn Einstellungen geändert wurden, damit die Oberfläche neu liest. */
    var settingsVersion by mutableStateOf(0)
        private set

    fun refresh() {
        refreshCosts()
        viewModelScope.launch { nanoState = ai.nano.state() }
        if (!health.isAvailable) return
        viewModelScope.launch {
            loading = true
            try {
                hasPermissions = health.hasAllPermissions()
                if (hasPermissions) {
                    summary = health.readDay()
                    weights = health.readWeights()
                    // Startgewicht für Meilensteine merken, sobald es den ersten Wert gibt
                    if (prefs.startWeightKg <= 0f) weights.firstOrNull()?.let { prefs.startWeightKg = it.kg.toFloat() }
                    history = health.readDailyTotals(28)
                    strengthWeek = runCatching { health.countStrengthThisWeek() }.getOrDefault(0)
                }
            } catch (e: Exception) {
                error = e.message ?: e.toString()
            } finally {
                loading = false
            }
        }
    }

    fun refreshCosts() {
        costs = ai.costs.summary(prefs.monthlyLimitUsd.toDouble())
    }

    fun settingsChanged() {
        settingsVersion++
        refresh()
    }

    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                refresh()
            } catch (e: Exception) {
                // Fehler bleibt sichtbar, bis man ihn bestätigt
                error = "Speichern fehlgeschlagen: " + (e.message ?: e.toString())
            }
        }
    }

    fun addFood(name: String, kcal: Double) = write { health.addFood(name, kcal) }
    fun addWorkout(type: Int, minutes: Long, kcal: Double?) = write { health.addWorkout(type, minutes, kcal) }
    fun addWeight(kg: Double) = write { health.addWeight(kg) }
    fun deleteFood(id: String) = write { health.deleteFood(id) }
    fun deleteWorkout(w: WorkoutEntry) = write { health.deleteWorkout(w.id, w.clientRecordId) }
    fun clearError() { error = null }

    /** Kleiner Schritt des Tages und Meilensteine (ändern nur Einstellungen). */
    fun stepDone() { prefs.stepDoneDate = java.time.LocalDate.now().toString(); settingsVersion++ }
    fun otherStep() { prefs.stepShift = prefs.stepShift + 1; prefs.stepDoneDate = ""; settingsVersion++ }
    fun celebrated(kg: Int) { prefs.celebratedKg = kg; settingsVersion++ }

    fun addBody(values: Map<de.healthbuddy.app.body.BodyPart, Double>) {
        bodyStore.add(java.time.LocalDate.now(), values)
        body = bodyStore.all()
    }

    fun deleteBody(id: Long) {
        bodyStore.delete(id)
        body = bodyStore.all()
    }

    /** Speichert eine (ggf. bearbeitete) KI-Erkennung als eine Mahlzeit. */
    fun saveAnalysis(a: FoodAnalysis) {
        analysis = Analysis.Idle
        write {
            health.addFood(
                name = a.title,
                kcal = a.totalKcal,
                proteinG = a.totalProtein,
                carbsG = a.totalCarbs,
                fatG = a.totalFat,
            )
        }
    }

    fun dismissAnalysis() { analysis = Analysis.Idle }

    fun analyzeText(text: String, fromVoice: Boolean, ignoreLimit: Boolean = false) {
        analysis = Analysis.Running("Ich schätze „$text“ …")
        viewModelScope.launch {
            analysis = try {
                Analysis.Result(ai.analyzeText(text, ignoreLimit), fromVoice, null)
            } catch (e: Exception) {
                failure(e) { analyzeText(text, fromVoice, ignoreLimit = true) }
            }
            refreshCosts()
        }
    }

    fun analyzePhoto(bitmap: Bitmap, ignoreLimit: Boolean = false) {
        analysis = Analysis.Running("Ich schaue mir das Foto an …")
        viewModelScope.launch {
            analysis = try {
                Analysis.Result(ai.analyzePhoto(bitmap, null, ignoreLimit), false, bitmap)
            } catch (e: Exception) {
                failure(e) { analyzePhoto(bitmap, ignoreLimit = true) }
            }
            refreshCosts()
        }
    }

    fun analyzePhoto(uri: Uri) {
        analysis = Analysis.Running("Foto wird geladen …")
        viewModelScope.launch {
            val bmp = runCatching { loadBitmap(uri) }.getOrNull()
            if (bmp == null) {
                analysis = Analysis.Failed("Das Foto konnte nicht geladen werden.", false, null)
            } else {
                analyzePhoto(bmp)
            }
        }
    }

    private suspend fun loadBitmap(uri: Uri): Bitmap = withContext(Dispatchers.IO) {
        val src = ImageDecoder.createSource(getApplication<Application>().contentResolver, uri)
        ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
            val longest = maxOf(info.size.width, info.size.height)
            if (longest > 1536) {
                val f = 1536f / longest
                decoder.setTargetSize((info.size.width * f).toInt(), (info.size.height * f).toInt())
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }

    private fun failure(e: Exception, retryIgnoringLimit: () -> Unit): Analysis.Failed =
        if (e is CostLimitException) {
            Analysis.Failed(e.message ?: "Monatslimit erreicht.", true, retryIgnoringLimit)
        } else {
            Analysis.Failed(e.message ?: e.toString(), false, null)
        }

    fun downloadNano() {
        viewModelScope.launch {
            try {
                ai.nano.download { nanoProgress = it }
            } catch (e: Exception) {
                nanoProgress = "Fehlgeschlagen: ${e.message}"
            }
            nanoState = ai.nano.state()
        }
    }

    fun costSummary(): CostSummary = costs
}
