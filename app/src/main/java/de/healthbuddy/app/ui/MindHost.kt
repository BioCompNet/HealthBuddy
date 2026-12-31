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
    return GymActs(change = vm::changeGym, finish = vm::finishGym, signal = { text ->
        runCatching { context.getSystemService(android.os.Vibrator::class.java).vibrate(android.os.VibrationEffect.createWaveform(longArrayOf(0, 250, 150, 250, 150, 400), -1)) }
        if (vm.gym.sound) speaker?.speak(text)
    })
}

/** Stimmung und Zyklus für das bisherige Design und für Sprünge aus „Was ist neu?“. */
@Composable
internal fun MindDetail(vm: MainViewModel, page: String) {
    @Suppress("UNUSED_VARIABLE") val v = vm.settingsVersion
    val p = vm.prefs
    val d = Dash(
        today = LocalDate.now(), simple = p.simpleMode, teen = p.age in 1..17, plan = vm.weekPlan, sex = p.sex,
        mind = vm.mindLog, cycle = vm.cycle(), mindSet = vm.mindSettings, mindData = vm.mindData,
        workouts = vm.summary.workouts, trainings = vm.trainings, stretch = vm.stretch, gym = vm.gym, strengthDone = vm.strengthWeek, strengthGoal = p.strengthPerWeek, readiness = vm.readiness, sport = vm.sportReport, stretchReminder = p.stretchReminder, stretchReminderMin = p.stretchReminderMin,
    )
    val acts = Acts(
        open = { vm.openDetail(it) }, back = { vm.back() }, classic = { vm.openDetail(it) },
        explain = { e, t, x -> vm.window = InfoWindow.Explain(e, t, x) }, mind = rememberMindActs(vm), stretch = rememberStretchActs(vm, page), gym = rememberGymActs(vm, page),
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
