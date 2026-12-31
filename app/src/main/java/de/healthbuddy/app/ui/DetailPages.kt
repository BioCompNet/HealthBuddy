package de.healthbuddy.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.MainViewModel

/** Ganze Seite für Schlaf oder Sport, mit Laden, „noch keine Daten“ und Hinweis auf fehlende Rechte. */
@Composable
fun DetailPage(vm: MainViewModel, which: String, requestPermissions: () -> Unit, photoCamera: () -> Unit = {}, photoGallery: () -> Unit = {}) {
    val close = { vm.back() }
    val window: (InfoWindow) -> Unit = { vm.window = it }
    if (which.startsWith("news")) {
        NewsDetail(vm, which)
        return
    }
    if (de.healthbuddy.app.ui.design.isMindPage(which)) {
        MindDetail(vm, which)
        return
    }
    if (de.healthbuddy.app.ui.design.isTrainingPage(which)) {
        TrainingDetail(vm, which)
        return
    }
    if (which == "week") {
        WeekPage(vm.week, vm.prefs.direction == de.healthbuddy.app.goal.GoalDirection.GAIN, close, onTile = { label ->
            when (label) {
                "Eiweiß" -> vm.openDetail("protein")
                "Schlaf" -> vm.openDetail("sleep")
                "Sport" -> vm.openDetail("sport")
                "Im Plan" -> vm.jumpTo(1, "kcal")
                "Schritte" -> window(InfoWindow.Steps)
                "Trinken" -> window(InfoWindow.Water)
            }
        }, onWeight = { window(InfoWindow.Weight) })
        return
    }
    val gain = vm.prefs.direction == de.healthbuddy.app.goal.GoalDirection.GAIN
    when (which) {
        "protein" -> {
            val ideas = vm.suggestions().filter { it.template.proteinG >= 12 }
                .sortedByDescending { it.template.proteinG / it.template.kcal.coerceAtLeast(1.0) }.take(3)
            ProteinContent(
                vm.summary.foods, vm.summary.proteinG, vm.prefs.effectiveProteinG, ideas, close,
                onFood = { vm.foodForm = it },
                onIdea = { t ->
                    vm.foodForm = de.healthbuddy.app.FoodEntry(
                        "", t.name, t.kcal, java.time.Instant.now(), de.healthbuddy.app.HealthConnectManager.guessMealType(), true, t.proteinG, t.carbsG, t.fatG, t.sugarG,
                    )
                },
            )
            return
        }
        "trend" -> {
            TrendContent(
                vm.trend, gain, close,
                onWeight = { window(InfoWindow.Weight) }, onEaten = { vm.jumpTo(1, "kcal") }, onTarget = { vm.jumpTo(3, "target") },
            )
            return
        }
        "coach" -> {
            CoachContent(
                vm.coachMessages, vm.coachBusy, coachProvider(vm), gain, vm.prefs.age in 1..17, onAsk = vm::askCoach, onClear = vm::clearCoach, onBack = close,
                onSpeak = rememberCoachVoice(vm),
            )
            return
        }
        "fasting" -> {
            @Suppress("UNUSED_VARIABLE") val v = vm.settingsVersion
            var now by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(java.time.Instant.now()) }
            androidx.compose.runtime.LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(30_000); now = java.time.Instant.now() } }
            FastingContent(
                vm.fastingState(now), vm.prefs.fastingEnabled, vm.prefs.fastingHours, vm.prefs.age in 1..17,
                onToggle = { vm.setFasting(it) }, onGoal = { vm.setFasting(true, it) }, onBack = close,
            )
            return
        }
        "photos" -> {
            PhotoCompareContent(photoItems(vm), onDelete = { id -> vm.photos.firstOrNull { it.id == id }?.let(vm::deleteProgressPhoto) }, onBack = close, onCamera = photoCamera, onGallery = photoGallery)
            return
        }
    }
    if (which == "recovery") {
        RecoveryPage(vm.readiness, close, vm.illness, onSleep = { vm.openDetail("sleep") }, onSport = { vm.openDetail("sport") })
        return
    }
    val sleep = which == "sleep"
    val page = if (sleep) SleepColors.Page else SportColors.Page
    Box(Modifier.fillMaxSize().background(page)) {
        val sr = vm.sleepReport
        val tr = vm.sportReport
        when {
            sleep && sr != null -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                SleepContent(sr, onBack = close, hunger = vm.sleepHunger)
                if (vm.analysisMissingPermissions) PermissionHint(requestPermissions)
                Spacer(Modifier.height(24.dp))
            }
            !sleep && tr != null -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                SportContent(tr, onBack = close, onStretch = { vm.openDetail("stretch") }, onGym = { vm.openDetail("gym") }, onTrainer = { vm.openDetail(it) })
                if (vm.analysisMissingPermissions) PermissionHint(requestPermissions)
                Spacer(Modifier.height(24.dp))
            }
            vm.detailLoading -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                Spacer(Modifier.height(12.dp))
                Text(if (sleep) "Ich lese deine Nächte …" else "Ich lese deine Trainings …", color = Color(0xFF6E6890))
            }
            else -> Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (sleep) "🌙" else "🏃", fontSize = 56.sp)
                Spacer(Modifier.height(12.dp))
                Text(if (sleep) "Noch keine Schlafdaten" else "Noch keine Trainingsdaten", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text(
                    if (sleep) "Trag deine Uhr nachts und erlaube HealthBuddy, Schlaf und Puls aus Health Connect zu lesen."
                    else "Sobald deine Uhr Trainings und Puls in Health Connect schreibt, siehst du hier deine Analyse.",
                    textAlign = TextAlign.Center, color = Color(0xFF6E6890), modifier = Modifier.padding(top = 6.dp),
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = requestPermissions) { Text("Daten erlauben") }
            }
        }
        if ((sleep && sr == null) || (!sleep && tr == null)) {
            IconButton(onClick = close, modifier = Modifier.padding(8.dp)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") }
        }
    }
}

@Composable
private fun PermissionHint(requestPermissions: () -> Unit) {
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFFFFF4E0)).padding(16.dp)
    ) {
        Text("Noch genauer werden", fontWeight = FontWeight.Bold)
        Text("Erlaube Puls, Ruhepuls, HRV, Atmung und VO₂max, dann rechne ich mit den echten Werten deiner Uhr.", fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        Button(onClick = requestPermissions) { Text("Mehr Daten erlauben") }
    }
}

/** Welche KI der Coach gerade nutzt (für die Kopfzeile). */
internal fun coachProvider(vm: MainViewModel): String = when {
    vm.prefs.aiProvider == de.healthbuddy.app.AiProvider.GROQ && vm.prefs.groqAllowed && vm.ai.groq.isConfigured -> "Groq"
    vm.prefs.aiProvider == de.healthbuddy.app.AiProvider.CLOUD -> "Gemini Cloud"
    else -> "Gemini Nano" + if (vm.ai.cloud.isConfigured) " / Cloud" else ""
}

/** Fortschrittsfotos mit dem Gewicht des Tages (oder dem nächstgelegenen innerhalb von 3 Tagen). */
internal fun photoItems(vm: MainViewModel): List<PhotoItem> {
    val byDay = vm.weights.map { it.time.atZone(java.time.ZoneId.systemDefault()).toLocalDate() to it.kg }
    return vm.photos.map { p ->
        val kg = byDay.filter { kotlin.math.abs(java.time.temporal.ChronoUnit.DAYS.between(it.first, p.date)) <= 3 }
            .minByOrNull { kotlin.math.abs(java.time.temporal.ChronoUnit.DAYS.between(it.first, p.date)) }?.second
        PhotoItem(p.id, p.date, kg) { vm.progressPhotos.load(p)?.asImageBitmap() }
    }
}
