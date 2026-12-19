package de.healthbuddy.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.AiProvider
import de.healthbuddy.app.MainViewModel
import de.healthbuddy.app.ai.NanoState
import de.healthbuddy.app.photos.PhotoWatchWorker
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val costTimeFmt = DateTimeFormatter.ofPattern("dd.MM. HH:mm").withZone(ZoneId.systemDefault())

private fun Float.show() = toString().replace('.', ',').removeSuffix(",0")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: MainViewModel) {
    val p = vm.prefs
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf(p.userName) }
    var start by remember { mutableStateOf(if (p.startWeightKg > 0) p.startWeightKg.show() else "") }
    var goal by remember { mutableStateOf(p.dailyKcalGoal.toString()) }
    var stepGoal by remember { mutableStateOf(p.stepGoal.toString()) }
    var activeGoal by remember { mutableStateOf(p.activeGoalKcal.toString()) }
    var sleepGoal by remember { mutableStateOf(p.sleepGoalHours.show()) }
    var proteinGoal by remember { mutableStateOf(if (p.proteinGoalG > 0) p.proteinGoalG.toString() else "") }
    var strengthGoal by remember { mutableStateOf(p.strengthPerWeek.toString()) }
    var target by remember { mutableStateOf(if (p.targetWeightKg > 0) p.targetWeightKg.show() else "") }
    var listen by remember { mutableStateOf(p.listenOnOpen) }
    var confirm by remember { mutableStateOf(p.voiceConfirm) }
    var watch by remember { mutableStateOf(p.watchPhotos) }
    var provider by remember { mutableStateOf(p.aiProvider) }
    var apiKey by remember { mutableStateOf(p.geminiApiKey) }
    var textModel by remember { mutableStateOf(p.textModel) }
    var photoModel by remember { mutableStateOf(p.photoModel) }
    var limit by remember { mutableStateOf(p.monthlyLimitUsd.show()) }
    var tIn by remember { mutableStateOf(p.textPriceIn.show()) }
    var tOut by remember { mutableStateOf(p.textPriceOut.show()) }
    var fIn by remember { mutableStateOf(p.photoPriceIn.show()) }
    var fOut by remember { mutableStateOf(p.photoPriceOut.show()) }
    var models by remember { mutableStateOf<List<String>>(emptyList()) }
    var modelInfo by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf(false) }

    val photoPerms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        val ok = PhotoWatchWorker.hasReadPermission(context)
        watch = ok
        p.watchPhotos = ok
        if (ok) {
            p.lastPhotoCheckMs = System.currentTimeMillis()
            PhotoWatchWorker.schedule(context)
        }
    }

    fun save() {
        goal.trim().toIntOrNull()?.takeIf { it in 800..6000 }?.let { p.dailyKcalGoal = it }
        p.targetWeightKg = target.toNumber()?.toFloat() ?: 0f
        p.userName = name
        stepGoal.trim().toIntOrNull()?.takeIf { it in 1000..50000 }?.let { p.stepGoal = it }
        activeGoal.trim().toIntOrNull()?.takeIf { it in 50..3000 }?.let { p.activeGoalKcal = it }
        p.proteinGoalG = proteinGoal.trim().toIntOrNull()?.takeIf { it in 30..400 } ?: 0
        strengthGoal.trim().toIntOrNull()?.takeIf { it in 0..7 }?.let { p.strengthPerWeek = it }
        sleepGoal.toNumber()?.takeIf { it in 4.0..12.0 }?.let { p.sleepGoalHours = it.toFloat() }
        start.toNumber()?.takeIf { it in 30.0..300.0 }?.let { p.startWeightKg = it.toFloat() }
        p.listenOnOpen = listen
        p.voiceConfirm = confirm
        p.aiProvider = provider
        p.geminiApiKey = apiKey
        if (textModel.isNotBlank()) p.textModel = textModel
        if (photoModel.isNotBlank()) p.photoModel = photoModel
        limit.toNumber()?.let { p.monthlyLimitUsd = it.toFloat() }
        tIn.toNumber()?.let { p.textPriceIn = it.toFloat() }
        tOut.toNumber()?.let { p.textPriceOut = it.toFloat() }
        fIn.toNumber()?.let { p.photoPriceIn = it.toFloat() }
        fOut.toNumber()?.let { p.photoPriceOut = it.toFloat() }
        vm.settingsChanged()
        saved = true
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(16.dp),
    ) {
        item { Text("Einstellungen", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }

        item {
            SectionCard("Ziele", Icons.Default.Flag, Palette.Steps) {
                OutlinedTextField(name, { name = it; saved = false }, label = { Text("Dein Vorname (für die Begrüßung)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(goal, { goal = it; saved = false }, label = { Text("Kalorienbudget pro Tag (kcal)") }, keyboardOptions = numberKeyboard, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(target, { target = it; saved = false }, label = { Text("Zielgewicht (kg)") }, keyboardOptions = numberKeyboard, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(stepGoal, { stepGoal = it; saved = false }, label = { Text("Schritte") }, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f))
                    OutlinedTextField(activeGoal, { activeGoal = it; saved = false }, label = { Text("Aktiv kcal") }, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f))
                    OutlinedTextField(sleepGoal, { sleepGoal = it; saved = false }, label = { Text("Schlaf h") }, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                    OutlinedTextField(proteinGoal, { proteinGoal = it; saved = false }, label = { Text("Eiweiß g/Tag") }, placeholder = { Text("auto") }, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f))
                    OutlinedTextField(strengthGoal, { strengthGoal = it; saved = false }, label = { Text("Kraft pro Woche") }, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f))
                }
                Text("Eiweiß leer lassen = 1,8 g je kg Zielgewicht. Viel Eiweiß und Krafttraining schützen im Defizit die Muskeln.", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(start, { start = it; saved = false }, label = { Text("Startgewicht für Meilensteine (kg)") }, supportingText = { Text("Wird sonst automatisch aus deinem ersten Wert genommen.") }, keyboardOptions = numberKeyboard, modifier = Modifier.fillMaxWidth())
            }
        }

        item {
            SectionCard("Sprache", Icons.Default.Mic, Palette.Voice) {
                SwitchRow("Beim Öffnen sofort zuhören", listen) { listen = it; saved = false }
                SwitchRow("Ergebnis vorlesen und mit Ja/Nein bestätigen", confirm) { confirm = it; saved = false }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Freihändig: „Hey Google, öffne HealthBuddy“, dann sagen, was du gegessen hast, dann „Ja“.\n" +
                        "Schneller Zugriff: Widget auf dem Startbildschirm (lange drücken → Widgets → HealthBuddy) oder " +
                        "Schnellkachel „Essen eintragen“ (Schnelleinstellungen → Bearbeiten).",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        item {
            SectionCard("Essensfotos", Icons.Default.CameraAlt, Palette.Food) {
                SwitchRow("Neue Kamerafotos automatisch prüfen", watch) { on ->
                    if (on) {
                        val perms = buildList {
                            add(if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE)
                            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        photoPerms.launch(perms.toTypedArray())
                    } else {
                        watch = false
                        p.watchPhotos = false
                        PhotoWatchWorker.cancel(context)
                    }
                }
                Text(
                    "Neue Fotos werden direkt auf dem Handy auf Essen geprüft (ohne Internet). Nur wenn Essen drauf ist, " +
                        "kommt eine Benachrichtigung; erst beim Antippen schätzt die KI die Kalorien. " +
                        "Ältere Bilder: in Google Fotos auf „Teilen → HealthBuddy“.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        item {
            SectionCard("KI für die Kalorien-Schätzung", Icons.Default.AutoAwesome, Palette.Sport) {
                AiProvider.entries.forEach { ap ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = provider == ap, onClick = { provider = ap; saved = false })
                        Text(ap.label)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Gemini Nano (lokal, kostenlos): ${vm.nanoState.label}", fontWeight = FontWeight.SemiBold)
                vm.nanoProgress?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                if (vm.nanoState == NanoState.DOWNLOADABLE) {
                    OutlinedButton(onClick = { vm.downloadNano() }) { Text("Gemini Nano herunterladen") }
                }
                if (vm.nanoState == NanoState.UNAVAILABLE) {
                    Text(
                        "Tipp: Im Play Store „AICore“ und „Private Compute Services“ aktualisieren, Handy neu starten.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text("Gemini Cloud", fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    apiKey, { apiKey = it; saved = false },
                    label = { Text("API-Schlüssel (aistudio.google.com)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(textModel, { textModel = it; saved = false }, label = { Text("Modell für Text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(photoModel, { photoModel = it; saved = false }, label = { Text("Modell für Fotos") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    enabled = apiKey.isNotBlank(),
                    onClick = {
                        p.geminiApiKey = apiKey
                        modelInfo = "Lade Modelle …"
                        scope.launch {
                            runCatching { vm.ai.cloud.listModels() }
                                .onSuccess { models = it; modelInfo = if (it.isEmpty()) "Keine Modelle gefunden." else "Modell antippen, um es auszuwählen, dann Speichern." }
                                .onFailure { modelInfo = it.message }
                        }
                    },
                ) { Text("Schlüssel testen und Modelle laden") }
                modelInfo?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                if (models.isNotEmpty()) {
                    Text("Für Text:", style = MaterialTheme.typography.bodySmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        models.forEach { m -> FilterChip(selected = m == textModel, onClick = { textModel = m; saved = false }, label = { Text(m) }) }
                    }
                    Text("Für Fotos:", style = MaterialTheme.typography.bodySmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        models.forEach { m -> FilterChip(selected = m == photoModel, onClick = { photoModel = m; saved = false }, label = { Text(m) }) }
                    }
                }
            }
        }

        item {
            val c = vm.costs
            SectionCard("Gemini-Kosten", Icons.Default.Savings, Palette.MoneyDark) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Stat("heute", "%.3f $".format(c.todayUsd), Palette.Money)
                    Stat("diesen Monat", "%.3f $".format(c.monthUsd), Palette.MoneyDark)
                    Stat("Anfragen", "${c.monthRequests}", Palette.Sport)
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { c.monthShare.toFloat().coerceIn(0f, 1f) },
                    color = if (c.monthShare >= 0.8) Palette.Over else Palette.MoneyDark,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("%.0f %% vom Monatslimit (%.2f $)".format(c.monthShare * 100, c.limitUsd), style = MaterialTheme.typography.bodySmall)
                if (c.monthShare >= 0.8) {
                    Text("⚠️ Über 80 % des Limits verbraucht.", color = Palette.Over)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(limit, { limit = it; saved = false }, label = { Text("Monatslimit in US-Dollar") }, keyboardOptions = numberKeyboard, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text("Preise je 1 Mio. Tokens in $ (bei Google prüfen, Stand Dez. 2026):", style = MaterialTheme.typography.bodySmall)
                Row {
                    OutlinedTextField(tIn, { tIn = it; saved = false }, label = { Text("Text ein") }, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(6.dp))
                    OutlinedTextField(tOut, { tOut = it; saved = false }, label = { Text("Text aus") }, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f))
                }
                Row {
                    OutlinedTextField(fIn, { fIn = it; saved = false }, label = { Text("Foto ein") }, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(6.dp))
                    OutlinedTextField(fOut, { fOut = it; saved = false }, label = { Text("Foto aus") }, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f))
                }
                Text(
                    "Die App rechnet mit den genauen Tokenzahlen jeder Antwort. Die verbindliche Abrechnung " +
                        "siehst du in Google AI Studio; dort zusätzlich ein Ausgabenlimit setzen. " +
                        "In der kostenlosen Stufe zahlst du nichts, die Anzeige zeigt dann, was es kosten würde.",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (c.recent.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Letzte Anfragen", fontWeight = FontWeight.SemiBold)
                    c.recent.take(10).forEach { e ->
                        Text(
                            "${costTimeFmt.format(e.time)} · ${e.kind} · ${e.inputTokens}+${e.outputTokens} Tokens · %.4f $".format(e.costUsd),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }

        item {
            Button(onClick = { save() }, modifier = Modifier.fillMaxWidth()) {
                Text(if (saved) "Gespeichert ✓" else "Speichern")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
