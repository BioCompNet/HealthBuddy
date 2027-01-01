package de.healthbuddy.app.ui

import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.heightIn
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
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
import androidx.compose.material.icons.filled.Favorite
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
fun SettingsScreen(vm: MainViewModel, onRequestPermissions: () -> Unit = {}) {
    val p = vm.prefs
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf(p.userName) }
    // Plan-Felder neu laden, wenn Fragebogen oder Vorschlag sie geändert haben (sonst überschreibt "Speichern" den Plan)
    val pv = vm.planVersion
    var start by remember(pv) { mutableStateOf(if (p.startWeightKg > 0) p.startWeightKg.show() else "") }
    var goal by remember(pv) { mutableStateOf(p.dailyKcalGoal.toString()) }
    var stepGoal by remember { mutableStateOf(p.stepGoal.toString()) }
    var activeGoal by remember { mutableStateOf(p.activeGoalKcal.toString()) }
    var sleepGoal by remember { mutableStateOf(p.sleepGoalHours.show()) }
    var proteinGoal by remember(pv) { mutableStateOf(if (p.proteinGoalG > 0) p.proteinGoalG.toString() else "") }
    var strengthGoal by remember(pv) { mutableStateOf(p.strengthPerWeek.toString()) }
    var target by remember(pv) { mutableStateOf(if (p.targetWeightKg > 0) p.targetWeightKg.show() else "") }
    var listen by remember { mutableStateOf(p.listenOnOpen) }
    var watch by remember { mutableStateOf(p.watchPhotos) }
    var provider by remember { mutableStateOf(p.aiProvider) }
    var apiKey by remember { mutableStateOf(p.geminiApiKey) }
    var groqKey by remember { mutableStateOf(p.groqApiKey) }
    var groqModel by remember { mutableStateOf(p.groqModel) }
    var groqParent by remember { mutableStateOf(p.groqParentKey) }
    var groqModels by remember { mutableStateOf<List<String>>(emptyList()) }
    var groqInfo by remember { mutableStateOf<String?>(null) }
    // Die Anleitung hat einen Schlüssel übernommen: sonst überschreibt „Speichern“ ihn mit dem alten Stand
    androidx.compose.runtime.LaunchedEffect(vm.groqSaved) {
        if (vm.groqSaved > 0) { groqKey = p.groqApiKey; groqParent = p.groqParentKey; provider = p.aiProvider }
    }
    var textModel by remember { mutableStateOf(p.textModel) }
    var photoModel by remember { mutableStateOf(p.photoModel) }
    var limit by remember { mutableStateOf(p.monthlyLimitUsd.show()) }
    var tIn by remember { mutableStateOf(p.textPriceIn.show()) }
    var tOut by remember { mutableStateOf(p.textPriceOut.show()) }
    var fIn by remember { mutableStateOf(p.photoPriceIn.show()) }
    var fOut by remember { mutableStateOf(p.photoPriceOut.show()) }
    var credit by remember { mutableStateOf(p.sportCreditPct) }
    // gilt ohne „Speichern“: kurz nach dem Loslassen oder Tippen, spätestens beim Verlassen der Seite
    fun applyCredit() { if (credit != p.sportCreditPct) { p.sportCreditPct = credit; vm.settingsChanged() } }
    androidx.compose.runtime.LaunchedEffect(credit) { kotlinx.coroutines.delay(900); applyCredit() }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { applyCredit() } }
    var simple by remember { mutableStateOf(p.simpleMode) }
    var showPrev by remember { mutableStateOf(p.showPreviousOutline) }
    var stepAuto by remember { mutableStateOf(p.stepGoalAuto) }
    var endurance by remember { mutableStateOf(p.enduranceMinutesGoal.toString()) }
    var models by remember { mutableStateOf<List<String>>(emptyList()) }
    var modelInfo by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf(false) }
    var saveNote by remember { mutableStateOf<String?>(null) }
    var photoNote by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) vm.exportBackup(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importBackup(uri)
    }
    androidx.compose.runtime.LaunchedEffect(vm.restartUi, vm.askHealthAccess) {
        if (vm.restartUi) {
            vm.restartUi = false
            (context as? android.app.Activity)?.recreate()
        } else if (vm.askHealthAccess) {
            vm.askHealthAccess = false
            onRequestPermissions()
        }
    }

    val photoPerms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        val ok = PhotoWatchWorker.hasReadPermission(context)
        val notify = androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
        photoNote = when {
            !ok && Build.VERSION.SDK_INT >= 34 -> "Für die automatische Prüfung bitte „Alle Fotos erlauben“ wählen, „Fotos auswählen“ reicht dafür nicht."
            !ok -> "Ohne Zugriff auf Fotos kann ich neue Essensfotos nicht erkennen."
            !notify -> "Benachrichtigungen sind aus: Ich erkenne Essensfotos, kann aber nicht nachfragen. Bitte in den App-Einstellungen erlauben."
            else -> null
        }
        watch = ok
        p.watchPhotos = ok
        if (ok) {
            p.lastPhotoCheckMs = System.currentTimeMillis()
            PhotoWatchWorker.schedule(context)
        }
    }

    fun save() {
        val notes = mutableListOf<String>()
        // nie unter die Untergrenze (Grundumsatz, mind. 1.200 kcal)
        val floor = if (p.planDone && p.direction == de.healthbuddy.app.goal.GoalDirection.LOSE) p.planFloorKcal else 1200
        val g = goal.trim().replace(".", "").toIntOrNull()
        when {
            g == null || g !in 1000..6000 -> notes += "Tagesziel nicht gespeichert: bitte zwischen 1.200 und 6.000 kcal."
            else -> {
                val newGoal = maxOf(g, floor)
                if (newGoal != g) notes += "Tagesziel auf deine Untergrenze von $floor kcal angehoben."
                if (newGoal != p.dailyKcalGoal) {
                    p.dailyKcalGoal = newGoal
                    // eigenes Ziel gewählt: offener Vorschlag passt nicht mehr
                    p.pendingAdjustKcal = 0
                    p.adjustSeen = true
                }
                goal = newGoal.toString()
            }
        }
        p.sportCreditPct = credit
        p.simpleMode = simple
        p.showPreviousOutline = showPrev
        p.stepGoalAuto = stepAuto
        endurance.trim().toIntOrNull()?.takeIf { it in 0..1500 }?.let { p.enduranceMinutesGoal = it }
        val t = target.toNumber()
        val nowKg = vm.weights.lastOrNull()?.kg
        val h = p.heightCm.toDouble()
        // nur prüfen, wenn das Ziel geändert wurde (sonst warnt jedes Speichern, sobald das Ziel erreicht ist)
        val targetChanged = t == null || kotlin.math.abs(t - p.targetWeightKg) > 0.05
        val targetProblem = if (!targetChanged) null else when {
            t == null -> if (target.isBlank()) null else "Zielgewicht nicht lesbar."
            t !in 30.0..350.0 -> "Zielgewicht bitte zwischen 30 und 350 kg."
            p.direction == de.healthbuddy.app.goal.GoalDirection.LOSE && nowKg != null && t >= nowKg -> "Beim Abnehmen muss das Ziel unter deinem Gewicht liegen."
            p.direction == de.healthbuddy.app.goal.GoalDirection.LOSE && h > 0 && t / ((h / 100) * (h / 100)) < 18.5 -> "Dieses Ziel läge unter BMI 18,5."
            p.direction == de.healthbuddy.app.goal.GoalDirection.GAIN && nowKg != null && t <= nowKg -> "Beim Zunehmen muss das Ziel über deinem Gewicht liegen."
            else -> null
        }
        if (targetProblem != null) notes += "$targetProblem Nicht gespeichert."
        else if (t == null && target.isBlank() && p.targetWeightKg > 0f) {
            // Feld geleert: kein Zielgewicht mehr
            p.targetWeightKg = 0f
            if (p.celebratedKg >= de.healthbuddy.app.motivation.GOAL_CELEBRATED) {
                p.celebratedKg = de.healthbuddy.app.motivation.reachedMilestone(p.startWeightKg.toDouble(), nowKg, p.direction)
            }
        } else if (t != null && targetChanged) {
            p.targetWeightKg = t.toFloat()
            if (p.celebratedKg >= de.healthbuddy.app.motivation.GOAL_CELEBRATED) {
                p.celebratedKg = de.healthbuddy.app.motivation.reachedMilestone(p.startWeightKg.toDouble(), nowKg, p.direction)
            }
        }
        p.userName = name
        stepGoal.trim().toIntOrNull()?.takeIf { it in 1000..50000 }?.let { p.stepGoal = it }
        activeGoal.trim().toIntOrNull()?.takeIf { it in 50..3000 }?.let { p.activeGoalKcal = it }
        p.proteinGoalG = proteinGoal.trim().toIntOrNull()?.takeIf { it in 30..400 } ?: 0
        strengthGoal.trim().toIntOrNull()?.takeIf { it in 0..7 }?.let { p.strengthPerWeek = it }
        sleepGoal.toNumber()?.takeIf { it in 4.0..12.0 }?.let { p.sleepGoalHours = it.toFloat() }
        start.toNumber()?.takeIf { it in 30.0..350.0 }?.let {
            if (kotlin.math.abs(it.toFloat() - p.startWeightKg) > 0.05f) {
                p.startWeightKg = it.toFloat()
                // ab dem neuen Start nur neue Etappen feiern, nicht die schon geschafften noch einmal
                p.celebratedKg = de.healthbuddy.app.motivation.reachedMilestone(it, vm.weights.lastOrNull()?.kg, p.direction)
            }
        }
        p.listenOnOpen = listen
        p.aiProvider = provider
        p.geminiApiKey = apiKey
        p.groqApiKey = groqKey
        if (groqModel.isNotBlank()) p.groqModel = groqModel
        p.groqParentKey = groqParent
        if (textModel.isNotBlank()) p.textModel = textModel
        if (photoModel.isNotBlank()) p.photoModel = photoModel
        limit.toNumber()?.let { p.monthlyLimitUsd = it.toFloat() }
        tIn.toNumber()?.let { p.textPriceIn = it.toFloat() }
        tOut.toNumber()?.let { p.textPriceOut = it.toFloat() }
        fIn.toNumber()?.let { p.photoPriceIn = it.toFloat() }
        fOut.toNumber()?.let { p.photoPriceOut = it.toFloat() }
        vm.settingsChanged()
        saveNote = notes.joinToString(" ").ifBlank { null }
        saved = true
    }

    // Sprung von „Bedarf & Prognose“: gleich zum Zielgewicht
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    val targetFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(vm.scrollTo) {
        if (vm.scrollTo == "target") {
            list.scrollToItem(2)
            androidx.compose.runtime.withFrameNanos { }
            runCatching { targetFocus.requestFocus() }
            vm.scrollTo = null
        }
        // Reihenfolge der Karten unten: App-Version und Sicherung
        val card = when (vm.scrollTo) { "sport" -> 1; "design" -> 3; "ai" -> 6; "costs" -> 8; "update" -> 9; "backup" -> 11; else -> null }
        if (card != null) {
            list.scrollToItem(card)
            vm.scrollTo = null
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        state = list,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(16.dp),
    ) {
        item { Text("Einstellungen", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }

        item {
            SectionCard("Bedarf", Icons.Default.Flag, Palette.Food) {
                if (p.planDone) {
                    Text(
                        "${p.direction.icon} ${p.direction.label} · ${p.dailyKcalGoal} kcal pro Tag · ${p.effectiveProteinG} g Eiweiß",
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (p.lastAdjustText.isNotBlank()) Text("Zuletzt angepasst: " + p.lastAdjustText, style = MaterialTheme.typography.bodySmall)
                    else Text("Alle 2 Wochen passe ich das Ziel an deine echten Daten an.", style = MaterialTheme.typography.bodySmall)
                } else {
                    Text("Beantworte ein paar Fragen, dann rechne ich deinen Bedarf aus.")
                }
                Spacer(Modifier.height(8.dp))
                Button(onClick = { vm.planWizardOpen = true }) { Text(if (p.planDone) "Bedarf neu berechnen" else "Fragebogen starten") }
                Spacer(Modifier.height(10.dp))
                SportCreditSetting(credit, vm.summary.workoutKcal) { credit = it }
            }
        }

        item {
            SectionCard("Ziele", Icons.Default.Flag, Palette.Steps) {
                OutlinedTextField(name, { name = it; saved = false }, label = { Text("Dein Vorname (für die Begrüßung)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    goal, { goal = it; saved = false }, label = { Text("Tagesziel (kcal)") }, keyboardOptions = numberKeyboard, modifier = Modifier.fillMaxWidth(),
                    supportingText = { Text("Mindestens 1.200 kcal. Wird vom Fragebogen und beim Nachjustieren gesetzt.") },
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(target, { target = it; saved = false }, label = { Text("Zielgewicht (kg)") }, keyboardOptions = numberKeyboard, modifier = Modifier.fillMaxWidth().focusRequester(targetFocus))
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(stepGoal, { stepGoal = it; saved = false }, label = { FitText("Schritte", fontSize = 13.sp) }, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f))
                    OutlinedTextField(activeGoal, { activeGoal = it; saved = false }, label = { FitText("Aktiv kcal", fontSize = 13.sp) }, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f))
                    OutlinedTextField(sleepGoal, { sleepGoal = it; saved = false }, label = { FitText("Schlaf h", fontSize = 13.sp) }, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                    OutlinedTextField(proteinGoal, { proteinGoal = it; saved = false }, label = { FitText("Eiweiß g", fontSize = 13.sp) }, placeholder = { Text("auto") }, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f))
                    OutlinedTextField(strengthGoal, { strengthGoal = it; saved = false }, label = { FitText("Kraft-Tage", fontSize = 13.sp) }, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f))
                    OutlinedTextField(endurance, { endurance = it; saved = false }, label = { FitText("Ausdauer", fontSize = 13.sp) }, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f))
                }
                Text(
                    "Eiweiß gilt pro Tag, Kraft-Tage und Ausdauer (Minuten) pro Woche. " + if (p.direction == de.healthbuddy.app.goal.GoalDirection.GAIN) "Eiweiß leer lassen = Wert aus dem Fragebogen. Krafttraining sorgt dafür, dass du Muskeln statt Fett aufbaust."
                    else "Eiweiß leer lassen = Wert aus dem Fragebogen. Viel Eiweiß und Krafttraining schützen im Defizit die Muskeln.",
                    style = MaterialTheme.typography.bodySmall,
                )
                SwitchRow("Schrittziel automatisch (dein Schnitt + 1.000)", stepAuto) { stepAuto = it; saved = false }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(start, { start = it; saved = false }, label = { Text("Startgewicht für Meilensteine (kg)") }, supportingText = { Text("Wird sonst automatisch aus deinem ersten Wert genommen.") }, keyboardOptions = numberKeyboard, modifier = Modifier.fillMaxWidth())
            }
        }

        item {
            HealthDataCard(vm.inventory, vm.inventoryLoading, vm.missingReads, onLoad = vm::loadInventory, onAllow = onRequestPermissions)
            SectionCard("Darstellung", Icons.Default.AutoAwesome, Palette.Weight) {
                SwitchRow("Einfach-Modus (nur Kalorien, Mahlzeiten, kleiner Schritt)", simple) { simple = it; saved = false }
                SwitchRow("Vorher-Umriss am Avatar zeigen", showPrev) { showPrev = it; saved = false }
                Spacer(Modifier.height(10.dp))
                Text("Design", fontWeight = FontWeight.SemiBold)
                Text("Wechselt sofort, deine Daten bleiben gleich.", style = MaterialTheme.typography.bodySmall)
                de.healthbuddy.app.ui.design.DesignPicker(AppTheme.design) { vm.chooseDesign(it) }
                if (AppTheme.design == AppDesign.CLASSIC) {
                    Spacer(Modifier.height(10.dp))
                    Text("Farbschema", fontWeight = FontWeight.SemiBold)
                    ThemePicker(AppTheme.choice) { AppTheme.choice = it; p.themeChoice = it.name }
                }
                if (vm.prefs.age !in 1..17) androidx.compose.material3.TextButton(onClick = { vm.openDetail("fasting") }) {
                    Text("⏳ Fastenfenster-Timer: " + (if (vm.prefs.fastingEnabled) "an, ${vm.prefs.fastingHours} h" else "aus") + "  ›")
                }
            }
        }

        item {
            SectionCard("Sprache", Icons.Default.Mic, Palette.Voice) {
                SwitchRow("Beim Öffnen sofort zuhören", listen) { listen = it; saved = false }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Freihändig: „Hey Google, öffne HealthBuddy“, dann sagen, was du gegessen hast, prüfen und auf „Eintragen“ tippen.\n" +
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
                photoNote?.let { Text(it, color = warnColor(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp)) }
            }
        }

        item {
            SectionCard("KI für die Kalorien-Schätzung", Icons.Default.AutoAwesome, Palette.Sport) {
                AiProvider.entries.forEach { ap ->
                    // die ganze Zeile wählt aus, nicht nur der Punkt
                    Row(
                        Modifier.fillMaxWidth().selectable(selected = provider == ap, role = Role.RadioButton) { provider = ap; saved = false }.heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = provider == ap, onClick = null, modifier = Modifier.padding(end = 12.dp, start = 4.dp))
                        Text(ap.label)
                    }
                }
                // Aus Korrekturen gelernt: anzeigen und bei Bedarf vergessen
                var learned by remember { mutableStateOf(de.healthbuddy.app.food.Learned.size) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (learned == 0) "🧠 Noch nichts gelernt. Änderst du Sorte, Gramm oder kcal, merke ich es mir."
                        else "🧠 Aus deinen Korrekturen gelernt: $learned Lebensmittel",
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f),
                    )
                    if (learned > 0) TextButton(onClick = { de.healthbuddy.app.food.Learned.forgetAll(); learned = 0 }) { Text("Vergessen") }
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
                AiTestRow(vm.aiTest) { vm.testAi() }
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
                Spacer(Modifier.height(12.dp))
                Text("Groq (nur Text, kostenlos)", fontWeight = FontWeight.SemiBold)
                Text(
                    "Sehr schnell und schlauer als die lokale KI. Fotos kann Groq kostenlos nicht, die bleiben lokal oder bei Gemini. " +
                        "Ist das Tageslimit erreicht, nimmt die App automatisch die lokale KI. Schlüssel: console.groq.com → API Keys.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedButton(onClick = { vm.window = InfoWindow.Guide() }) { Text("Anleitung Schritt für Schritt") }
                val minor = p.age in 1..17
                if (minor) {
                    Row(
                        Modifier.fillMaxWidth().toggleable(value = groqParent, role = Role.Checkbox) { groqParent = it; saved = false }.heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.Checkbox(groqParent, null, Modifier.padding(end = 12.dp))
                        Text("Der Schlüssel gehört einem Elternteil (Groq erlaubt Konten erst ab 18)", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (!minor || groqParent) {
                    OutlinedTextField(
                        groqKey, { groqKey = it; saved = false },
                        label = { Text("Groq-API-Schlüssel") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(groqModel, { groqModel = it; saved = false }, label = { Text("Groq-Modell") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(
                        enabled = groqKey.isNotBlank(),
                        onClick = {
                            p.groqApiKey = groqKey
                            groqInfo = "Teste Groq …"
                            scope.launch {
                                runCatching { vm.ai.groq.listModels() }
                                    .onSuccess { groqModels = it; groqInfo = "✓ Schlüssel funktioniert. Modell antippen, dann Speichern." }
                                    .onFailure { groqInfo = "✗ ${it.message}" }
                            }
                        },
                    ) { Text("Groq-Schlüssel testen") }
                    groqInfo?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    if (groqModels.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            groqModels.forEach { m -> FilterChip(selected = m == groqModel, onClick = { groqModel = m; saved = false }, label = { Text(m) }) }
                        }
                    }
                }
                if (provider == AiProvider.GROQ && minor && !groqParent) {
                    Text("Unter 18 nutzt die App Groq nur mit dem Schlüssel eines Elternteils. Bis dahin rechnet die lokale KI.", color = warnColor(), style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        item { UsageCard(vm.costs.usage, groqActive = provider == AiProvider.GROQ) }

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
                OutlinedTextField(limit, { limit = it; saved = false }, label = { Text("Monatslimit in US-Dollar (0 = keine Cloud)") }, keyboardOptions = numberKeyboard, modifier = Modifier.fillMaxWidth())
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
            UpdateCard(
                appVersionText(context), vm.updater.state, vm.updater.auto, vm.updater::changeAuto,
                onCheck = { vm.updater.check() }, onOpen = { vm.window = InfoWindow.Update },
                onNews = { vm.openDetail("news") }, lastCheck = vm.updater.lastCheck,
            )
        }

        item {
            val m = vm.market
            ProductsCard(m.state, m.products?.size ?: 0, m.products?.date, m.sizeMb, m::refresh) {
                runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://world.openfoodfacts.org/terms-of-use"))) }
            }
        }

        item {
            BackupCard(
                note = vm.backupNote,
                onExport = { exportLauncher.launch("HealthBuddy-Sicherung-${java.time.LocalDate.now()}.zip") },
                // json: Sicherungen älterer Versionen
                onImport = { importLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/json", "text/plain", "application/octet-stream")) },
                busy = vm.backupBusy,
            )
        }

        item {
            Button(onClick = { save() }, modifier = Modifier.fillMaxWidth()) {
                Text(if (saved) "Gespeichert ✓" else "Speichern")
            }
            saveNote?.let { Text(it, color = warnColor(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp)) }
            Spacer(Modifier.height(16.dp))
            Text(
                "Nährwerte: Max Rubner-Institut (2025), Bundeslebensmittelschlüssel (BLS) 4.0, Lizenz CC BY 4.0. " +
                    "Sport: Compendium of Physical Activities 2024 und ACSM-Formeln.",
                style = MaterialTheme.typography.bodySmall, fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 4.dp, start = 12.dp, end = 12.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Wie viel Prozent der gemessenen Sport-kcal zum Tagesbudget kommen: Regler, Zahl oder Schnellwahl. */
@Composable
internal fun SportCreditSetting(pct: Int, todayKcal: Double, onChange: (Int) -> Unit) {
    var text by remember { mutableStateOf(pct.toString()) }
    fun set(v: Int) { text = v.toString(); onChange(v) }
    val wrong = de.healthbuddy.app.goal.parseCreditPct(text) == null
    Text("Sport-Kalorien, die dazukommen", fontWeight = FontWeight.SemiBold)
    Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.Slider(
            value = pct.toFloat(), onValueChange = { set(kotlin.math.round(it).toInt()) }, valueRange = 0f..100f,
            modifier = Modifier.weight(1f).semantics { contentDescription = "Anteil der Sport-Kalorien in Prozent" },
        )
        Spacer(Modifier.width(12.dp))
        OutlinedTextField(
            text, { t -> text = t.filter(Char::isDigit).take(3); de.healthbuddy.app.goal.parseCreditPct(text)?.let(onChange) },
            suffix = { Text("%") }, singleLine = true, isError = wrong,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
            modifier = Modifier.width(96.dp),
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(0, 25, 50, 75, 100).forEach { v ->
            FilterChip(selected = pct == v, onClick = { set(v) }, label = { Text("$v") })
        }
    }
    val base = if (todayKcal >= 1) todayKcal else 400.0
    Text(
        if (wrong) "Bitte eine Zahl von 0 bis 100. Bis dahin gelten $pct %."
        else (if (todayKcal >= 1) "Heute" else "Beispiel") + ": %,.0f kcal Sport, davon kommen %,.0f kcal dazu.".format(java.util.Locale.GERMANY, base, base * pct / 100.0),
        fontWeight = FontWeight.SemiBold, color = if (wrong) warnColor() else MaterialTheme.colorScheme.onSurface,
        style = MaterialTheme.typography.bodyMedium,
    )
    Text(
        "Gilt sofort. Uhren schätzen den Verbrauch oft zu hoch. 50 % ist ein guter Mittelweg, das Nachjustieren gleicht den Rest aus.",
        style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
internal fun BackupCard(note: String?, onExport: () -> Unit, onImport: () -> Unit, busy: Boolean = false) {
    androidx.compose.material3.Card(
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("💾  Meine Daten sichern", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "Speichert alles, was du eingetragen hast, in einer Datei, zum Beispiel für ein neues Handy: " +
                    "Essen, Sport, Gewicht, Körpermaße, Fortschrittsfotos, Rezepte, Ziele und Plan. " +
                    "Beim Einlesen wird nichts doppelt.\n\n" +
                    "Nicht dabei: deine KI-Schlüssel und die Messwerte deiner Uhr (Schlaf, Puls, Schritte).",
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(10.dp))
            Row {
                Button(onClick = onExport, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Sichern") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = onImport, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Einlesen") }
            }
            (if (busy) "Einen Moment …" else note)?.let { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp)) }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    // die ganze Zeile schaltet um, nicht nur der Schalter
    Row(
        Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Switch, onValueChange = onChange).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null, modifier = Modifier.padding(start = 8.dp))
    }
}

/** "HealthBuddy 0.3.0 · Build 57 · installiert 19.12. 22:41", damit man sieht, welche APK läuft. */
internal fun appVersionText(context: android.content.Context): String = runCatching {
    val pi = context.packageManager.getPackageInfo(context.packageName, 0)
    val code = if (android.os.Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
    val installed = java.time.Instant.ofEpochMilli(pi.lastUpdateTime).atZone(java.time.ZoneId.systemDefault())
    "HealthBuddy ${pi.versionName} · Build $code · installiert " +
        java.time.format.DateTimeFormatter.ofPattern("dd.MM. HH:mm").format(installed)
}.getOrDefault("HealthBuddy")

/** Knopf "KI testen" mit gut sichtbarem Ergebnis (grün = läuft, orange = Problem). */
@Composable
internal fun AiTestRow(result: String?, onTest: () -> Unit) {
    OutlinedButton(onClick = onTest, modifier = Modifier.padding(top = 6.dp)) { Text("🧪 KI testen") }
    result?.let {
        Text(
            it, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
            color = if (it.startsWith("✓")) Palette.StepsDark else if (it.startsWith("✗")) warnColor() else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Welche Gesundheitsdaten kommen in Health Connect an? (letzte 30 Tage) */
@Composable
internal fun HealthDataCard(
    stats: List<de.healthbuddy.app.DataStat>?,
    loading: Boolean,
    missing: Int,
    onLoad: () -> Unit,
    onAllow: () -> Unit,
) {
    SectionCard("Deine Gesundheitsdaten", Icons.Default.Favorite, Palette.Over) {
        Text(
            "Was deine Uhr, Waage und andere Apps in Health Connect speichern (letzte 30 Tage). Je mehr ankommt, desto besser kann ich auswerten.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (missing > 0) {
            Spacer(Modifier.height(8.dp))
            androidx.compose.material3.Button(onClick = onAllow, modifier = Modifier.fillMaxWidth()) {
                Text("Zugriff auf $missing weitere Datenarten erlauben")
            }
        }
        Spacer(Modifier.height(8.dp))
        if (stats == null) {
            androidx.compose.material3.OutlinedButton(onClick = onLoad, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                Text(if (loading) "Lese Daten …" else "📊 Übersicht anzeigen")
            }
            return@SectionCard
        }
        stats.groupBy { it.group }.forEach { (group, list) ->
            Text(group, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
            list.forEach { s ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(s.emoji, fontSize = 16.sp, modifier = Modifier.width(28.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        if (s.latest != null && (s.count ?: 0) > 0) FitText("zuletzt ${s.latest}", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    val (txt, col) = when {
                        s.count == null -> "kein Zugriff" to Color(0xFFB0A8C0)
                        s.count == 0 -> "keine Daten" to Color(0xFFB0A8C0)
                        else -> String.format(java.util.Locale.GERMANY, "%,d Werte", s.count) to Color(0xFF2E9E6E)
                    }
                    Text(txt, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = col)
                }
            }
        }
        androidx.compose.material3.TextButton(onClick = onLoad, enabled = !loading) { Text(if (loading) "Lese Daten …" else "🔄 Neu einlesen") }
    }
}

/** Vier Farbschemas als Kacheln mit Farbtupfern; wirkt sofort. */
@Composable
internal fun ThemePicker(selected: ThemeChoice, onPick: (ThemeChoice) -> Unit) {
    val swatches = mapOf(
        ThemeChoice.AUTO to listOf(Color(0xFF2E7D5B), Color(0xFFFF8A70), Color(0xFFF4B400)),
        ThemeChoice.OCEAN to listOf(Color(0xFF1C64C8), Color(0xFF14B8C4), Color(0xFF5B6CF0)),
        ThemeChoice.SUNSET to listOf(Color(0xFFD12E55), Color(0xFFFF8A3D), Color(0xFFFFB020)),
        ThemeChoice.NIGHT to listOf(Color(0xFF0B0C1A), Color(0xFFB6F24A), Color(0xFFFF4FD8)),
    )
    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ThemeChoice.entries.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { t ->
                    val sel = t == selected
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (sel) 0.9f else 0.45f))
                            .then(if (sel) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp)) else Modifier)
                            .clickable(onClickLabel = "Farbschema ${t.label}") { onPick(t) }
                            .padding(10.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                            swatches.getValue(t).forEach { c ->
                                Box(Modifier.size(22.dp).clip(CircleShape).background(c).border(2.dp, Color.White, CircleShape))
                            }
                        }
                        FitText(t.label + if (sel) " ✓" else "", fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
                        Text(t.hint, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 14.sp)
                    }
                }
            }
        }
    }
}
