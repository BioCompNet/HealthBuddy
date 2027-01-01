package de.healthbuddy.app.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import de.healthbuddy.app.HealthConnectManager
import de.healthbuddy.app.MainViewModel
import de.healthbuddy.app.Speaker
import de.healthbuddy.app.ui.design.Acts
import de.healthbuddy.app.ui.design.Dash
import de.healthbuddy.app.ui.design.GymActs
import de.healthbuddy.app.ui.design.MindActs
import de.healthbuddy.app.ui.design.MindPage
import de.healthbuddy.app.trainer.RunGoal
import de.healthbuddy.app.trainer.RunLive
import de.healthbuddy.app.trainer.RunPlan
import de.healthbuddy.app.ui.design.TrainerActs
import de.healthbuddy.app.ui.design.TrainingPage
import de.healthbuddy.app.ui.design.noted
import de.healthbuddy.app.ui.design.trainingPage
import de.healthbuddy.app.ui.design.StretchActs
import java.time.LocalDate

/** Verbindet Stimmung und Zyklus mit dem Handy: speichern, diktieren, anrufen, Recht für Health Connect holen. */
@Composable
internal fun rememberMindActs(vm: MainViewModel): MindActs {
    val context = LocalContext.current
    var into by remember { mutableStateOf<((String) -> Unit)?>(null) }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.takeIf { it.isNotBlank() }?.let { into?.invoke(it) }
        into = null
    }
    // Erst mit dem Recht wird der Schalter wirklich an
    val permission = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted -> if (HealthConnectManager.CYCLE_PERMISSION in granted) vm.changeMind(vm.mindSettings.copy(healthConnect = true)) }
    return MindActs(
        save = vm::saveMind,
        check = vm::saveCheck,
        settings = { s -> if (s.healthConnect && !vm.mindSettings.healthConnect) runCatching { permission.launch(setOf(HealthConnectManager.CYCLE_PERMISSION)) } else vm.changeMind(s) },
        listen = { back ->
            into = back
            runCatching {
                speech.launch(
                    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        // Privates möglichst gleich auf dem Handy erkennen
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-DE").putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true).putExtra(RecognizerIntent.EXTRA_PROMPT, "Erzähl einfach"),
                )
            }
        },
        // Nur wählen, nicht anrufen: Den grünen Hörer drückt man selbst
        call = { nr -> runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$nr"))) } },
    )
}

/** Ansage, Erinnerung und Eintrag fürs Dehnen. Die Sprachausgabe lebt nur, solange eine Dehnseite offen ist. */
@Composable
internal fun rememberStretchActs(vm: MainViewModel, page: String): StretchActs {
    val context = LocalContext.current
    val speaker = if (page.startsWith("stretch")) remember { Speaker(context) }.also { s -> DisposableEffect(s) { onDispose { s.shutdown() } } } else null
    var wanted by rememberSaveable { mutableIntStateOf(-1) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok && wanted >= 0) vm.changeStretchReminder(true, wanted) }
    return StretchActs(
        change = vm::changeStretch, done = vm::stretched, speak = { speaker?.speak(it) },
        remind = { on, min ->
            if (on && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) { wanted = min; ask.launch(Manifest.permission.POST_NOTIFICATIONS) }
            else vm.changeStretchReminder(on, min)
        },
    )
}

/** Ton, Vibration und Speichern fürs Gym. */
@Composable
internal fun rememberGymActs(vm: MainViewModel, page: String): GymActs {
    val context = LocalContext.current
    val speaker = if (page.startsWith("gymrun")) remember { Speaker(context) }.also { s -> DisposableEffect(s) { onDispose { s.shutdown() } } } else null
    val shots = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) vm.readEgym(uri) }
    return GymActs(change = vm::changeGym, finish = vm::finishGym, pick = { runCatching { shots.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly)) } },
        scan = { vm.egym = vm.egym.copy(scan = it, error = null) }, save = vm::saveEgym, signal = { text ->
        runCatching { context.getSystemService(android.os.Vibrator::class.java).vibrate(android.os.VibrationEffect.createWaveform(longArrayOf(0, 250, 150, 250, 150, 400), -1)) }
        if (vm.gym.sound) speaker?.speak(text)
    })
}

/** Seite im gewählten Design: Die neuen Designs erkennen ihre Seiten am „d:“. */
internal fun pageFor(page: String) = if (AppTheme.design == AppDesign.CLASSIC) page else "d:$page"

internal fun shareText(context: android.content.Context, text: String) {
    runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Teilen")) }
}

/** Lauf- und Schwimmtrainer: starten, eintragen, drucken. */
@Composable
internal fun rememberTrainerActs(vm: MainViewModel): TrainerActs {
    val context = LocalContext.current
    val start = {
        val s = vm.trainer; val today = LocalDate.now(); val place = s.runPlace(today); val goal = s.run
        if (goal != null) RunLive.start(context, goal, place.step.coerceAtMost(goal.steps.size - 1), goal == RunGoal.FASTER && place.done == 1, RunPlan(s.nextRun(today)), s.voice)
    }
    // Ohne das Recht läuft alles genauso, nur die Anzeige oben in der Statusleiste fehlt
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { start() }
    return TrainerActs(
        change = { s, again -> vm.changeTrainer(s, again) }, refill = { vm.fillTrainerWeek() },
        start = {
            if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            else start()
        },
        ran = vm::ran, swam = vm::swamByHand, print = { title, html -> printHtml(context, title, html) },
    )
}

/** Hält die Seite fest, bis der nächste Druck kommt: Sonst räumt Android sie weg, während die Vorschau noch entsteht. */
@android.annotation.SuppressLint("StaticFieldLeak")
private var printing: android.webkit.WebView? = null

/** Android druckt eine kleine Seite über seinen eigenen Dialog, dort geht auch „Als PDF speichern“. */
private fun printHtml(context: android.content.Context, title: String, html: String) {
    runCatching {
        val web = android.webkit.WebView(context)
        printing = web
        web.webViewClient = object : android.webkit.WebViewClient() {
            override fun onPageFinished(view: android.webkit.WebView, url: String?) {
                runCatching { context.getSystemService(android.print.PrintManager::class.java).print(title, view.createPrintDocumentAdapter(title), android.print.PrintAttributes.Builder().setMediaSize(android.print.PrintAttributes.MediaSize.ISO_A5).build()) }
            }
        }
        web.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
    }
}

/** Stimmung und Zyklus für das bisherige Design und für Sprünge aus „Was ist neu?“. */
@Composable
internal fun MindDetail(vm: MainViewModel, page: String) {
    @Suppress("UNUSED_VARIABLE") val v = vm.settingsVersion
    val p = vm.prefs
    val context = LocalContext.current
    val d = Dash(
        today = LocalDate.now(), simple = p.simpleMode, teen = p.age in 1..17, plan = vm.weekPlan, sex = p.sex,
        mind = vm.mindLog, cycle = vm.cycle(), mindSet = vm.mindSettings, mindData = vm.mindData,
        workouts = vm.summary.workouts, trainings = vm.trainings.noted(vm.trainingNotes), stretch = vm.stretch, gym = vm.gym, egym = vm.egym, strengthDone = vm.strengthWeek, strengthGoal = p.strengthPerWeek, stretchReminder = p.stretchReminder, stretchReminderMin = p.stretchReminderMin,
        trainer = vm.trainer, stars = vm.startStars, recentSports = de.healthbuddy.app.sport.SportCatalog.quick(p.recentSports, 4), notes = vm.trainingNotes, readiness = vm.readiness, illness = vm.illness, sport = vm.sportReport,
    )
    val acts = Acts(
        open = { vm.openDetail(it) }, back = { vm.back() }, classic = { vm.openDetail(it) },
        explain = { e, t, x -> vm.window = InfoWindow.Explain(e, t, x) }, mind = rememberMindActs(vm), stretch = rememberStretchActs(vm, page), gym = rememberGymActs(vm, page),
        star = vm::toggleStar, addSport = { s, min -> if (s == null) vm.sportDay = LocalDate.now() else vm.spokenSport = de.healthbuddy.app.sport.SpokenSport(s, min?.toLong(), null) },
        trainer = rememberTrainerActs(vm), plan = { vm.changePlan(it) }, session = { vm.openDetail(trainingPage(it)) }, noteTraining = vm::noteTraining, ask = { vm.askCoach(it) },
        share = { shareText(context, it) },
    )
    MindPage(AppTheme.design, page, d, acts)
}

/** Seite eines Trainings für das bisherige Design und für Wege aus den alten Sportseiten. */
@Composable
internal fun TrainingDetail(vm: MainViewModel, page: String) {
    val p = vm.prefs
    val d = Dash(
        today = LocalDate.now(), simple = p.simpleMode, teen = p.age in 1..17, plan = vm.weekPlan, sport = vm.sportReport, readiness = vm.readiness, illness = vm.illness,
        trainings = vm.trainings.noted(vm.trainingNotes), notes = vm.trainingNotes, workouts = vm.summary.workouts, strengthDone = vm.strengthWeek, strengthGoal = p.strengthPerWeek, syncing = vm.detailLoading,
    )
    val acts = Acts(
        open = { vm.openDetail(it) }, back = { vm.back() }, classic = { vm.openDetail(it) }, session = { vm.openDetail(trainingPage(it)) }, plan = { vm.changePlan(it) }, ask = { vm.askCoach(it) },
        explain = { e, t, x -> vm.window = InfoWindow.Explain(e, t, x) }, noteTraining = vm::noteTraining, deleteTraining = { vm.deleteWorkout(it) },
    )
    TrainingPage(AppTheme.design, page, d, acts)
}
