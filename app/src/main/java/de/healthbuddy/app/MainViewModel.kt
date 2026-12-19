package de.healthbuddy.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val health = HealthConnectManager(app)
    val prefs = Prefs(app)

    var hasPermissions by mutableStateOf(false)
        private set
    var summary by mutableStateOf(DaySummary())
        private set
    var weights by mutableStateOf<List<WeightPoint>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun refresh() {
        if (!health.isAvailable) return
        viewModelScope.launch {
            loading = true
            try {
                hasPermissions = health.hasAllPermissions()
                if (hasPermissions) {
                    summary = health.readDay()
                    weights = health.readWeights()
                }
                error = null
            } catch (e: Exception) {
                error = e.message ?: e.toString()
            } finally {
                loading = false
            }
        }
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
}
