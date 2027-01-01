package de.healthbuddy.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.health.connect.client.PermissionController
import de.healthbuddy.app.photos.PhotoWatchWorker
import de.healthbuddy.app.ui.HealthBuddyTheme
import de.healthbuddy.app.ui.MainScreen
import de.healthbuddy.app.ui.ScreenActions

/** Was die App nach dem Start sofort tun soll. */
private sealed interface StartAction {
    data object Listen : StartAction
    data object Camera : StartAction
    data class Photo(val uri: Uri) : StartAction
    /** Rezept-Link aus dem Kochbuch. */
    data class Cook(val link: String) : StartAction
}

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    private var startAction by mutableStateOf<StartAction?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        de.healthbuddy.app.trainer.RunLive.restore(this)

        // Android hat die App beendet, während man bei Groq den Schlüssel kopiert hat: dort weitermachen
        if (savedInstanceState?.getBoolean(GUIDE_OPEN) == true && vm.window == null) vm.showGuide(de.healthbuddy.app.ui.GuideStep.KEY)
        if (savedInstanceState == null) {
            val asked = actionFor(intent)
            if (asked == null) vm.offerGuide()
            // nach einem Update zuerst das Fenster „Das ist neu“, das Zuhören kommt beim nächsten Öffnen wieder; die Anleitung geht ebenso vor
            startAction = asked ?: if (vm.prefs.listenOnOpen && vm.prefs.planDone && !vm.news.pending && !vm.guideDue) StartAction.Listen else null
            // wer über Widget oder Teilen kommt, will erst eintragen: dann erscheint es beim nächsten normalen Öffnen
            if (asked == null) vm.offerNews()
        }
        if (savedInstanceState == null) openRun(intent)
        if (vm.prefs.watchPhotos) PhotoWatchWorker.schedule(this)

        de.healthbuddy.app.ui.AppTheme.choice =
            runCatching { de.healthbuddy.app.ui.ThemeChoice.valueOf(vm.prefs.themeChoice) }.getOrDefault(de.healthbuddy.app.ui.ThemeChoice.AUTO)
        de.healthbuddy.app.ui.AppTheme.design = de.healthbuddy.app.ui.AppDesign.of(vm.prefs.designChoice)
        if (vm.prefs.bedReminder) de.healthbuddy.app.plan.BedReminder.schedule(this)
        if (vm.prefs.stretchReminder) de.healthbuddy.app.stretch.StretchReminder.schedule(this)
        setContent {
            // „Mitternacht“ und „Cockpit“ sind immer dunkel, die anderen Designs immer hell: Statusleiste anpassen
            val design = de.healthbuddy.app.ui.AppTheme.design
            val night = design.dark ?: (de.healthbuddy.app.ui.AppTheme.choice == de.healthbuddy.app.ui.ThemeChoice.NIGHT)
            LaunchedEffect(night, design) {
                val t = android.graphics.Color.TRANSPARENT
                if (design.dark == false) enableEdgeToEdge(androidx.activity.SystemBarStyle.light(t, t), androidx.activity.SystemBarStyle.light(t, t))
                else if (night) enableEdgeToEdge(androidx.activity.SystemBarStyle.dark(t), androidx.activity.SystemBarStyle.dark(t))
                else enableEdgeToEdge()
            }
            HealthBuddyTheme {
                val permissionLauncher = rememberLauncherForActivityResult(
                    PermissionController.createRequestPermissionResultContract()
                ) { vm.refresh() }

                val speechLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
                    if (!text.isNullOrBlank()) vm.analyzeText(text, fromVoice = true) else vm.pendingMealType = null
                }

                val cameraLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.TakePicturePreview()
                ) { bmp -> if (bmp != null) vm.analyzePhoto(bmp) else vm.pendingMealType = null }

                val galleryLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.PickVisualMedia()
                ) { uri -> if (uri != null) vm.analyzePhoto(uri) else vm.pendingMealType = null }

                // Speisekarte und Fortschrittsfotos: volle Auflösung über eine Datei im Cache
                // Pfad und Zweck überstehen, wenn Android die App hinter der Kamera beendet
                var shotPath by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
                var shotFor by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
                val fullCameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
                    val f = shotPath.takeIf { it.isNotEmpty() }?.let { java.io.File(it) }
                    if (ok && f != null && f.exists()) {
                        val uri = androidx.core.content.FileProvider.getUriForFile(this@MainActivity, "$packageName.files", f)
                        if (shotFor == "menu") vm.analyzeMenu(uri)
                        else if (shotFor == "fridge") vm.analyzeFridge(uri, f)
                        else if (shotFor == "recipe") vm.readRecipe(uri, f)
                        else if (shotFor.startsWith("label:")) vm.readLabel(uri, shotFor.removePrefix("label:"), f)
                        else vm.addProgressPhoto(uri, deleteAfter = f)
                    } else {
                        f?.delete()
                        if (shotFor.startsWith("label:")) vm.labelCancelled()
                    }
                    shotPath = ""
                }
                val menuGalleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) vm.analyzeMenu(uri) }
                val recipeGalleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) vm.readRecipe(uri) }
                val photoGalleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) vm.addProgressPhoto(uri) }
                fun fullCamera(forWhat: String) = runCatching {
                    val target = vm.progressPhotos.cameraTarget()
                    shotPath = target.first.absolutePath
                    shotFor = forWhat
                    fullCameraLauncher.launch(target.second)
                }

                fun recognizerIntent(prompt: String) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-DE")
                    putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
                }

                fun listen() = runCatching { speechLauncher.launch(recognizerIntent("Was hast du gegessen?")) }
                fun camera() = runCatching { cameraLauncher.launch(null) }

                LaunchedEffect(Unit) { vm.refresh() }

                // Start-Aktion (Sprachbefehl, Widget, Benachrichtigung, Teilen) ausführen
                LaunchedEffect(startAction, vm.hasPermissions, vm.planWizardOpen) {
                    val action = startAction ?: return@LaunchedEffect
                    if (!vm.hasPermissions) return@LaunchedEffect
                    // erst den Fragebogen fertig machen oder wegtippen lassen (Widget/Kachel beim ersten Start)
                    if (vm.planWizardOpen) return@LaunchedEffect
                    startAction = null
                    when (action) {
                        StartAction.Listen -> listen()
                        StartAction.Camera -> camera()
                        is StartAction.Photo -> vm.analyzePhoto(action.uri)
                        is StartAction.Cook -> vm.openCook(action.link)
                    }
                }

                // Widget aktuell halten
                LaunchedEffect(vm.summary, vm.settingsVersion) {
                    // erst nach dem ersten echten Lesen (sonst stünde kurz das volle Budget im Widget)
                    if (!vm.summaryLoaded) return@LaunchedEffect
                    val s = vm.summary
                    val remaining = de.healthbuddy.app.goal.dayBudget(vm.prefs.dailyKcalGoal, s.workoutKcal, vm.prefs.sportCreditPct) - s.eatenKcal
                    de.healthbuddy.app.widget.QuickAddWidget.update(this@MainActivity, remaining.toInt())
                }

                // Avatar: Geschlecht und BMI aus dem Profil
                val kg = vm.weights.lastOrNull()?.kg ?: vm.prefs.startWeightKg.toDouble().takeIf { it > 0 }
                val hm = vm.prefs.heightCm / 100.0
                val avatar = de.healthbuddy.app.ui.AvatarProfile(vm.prefs.sex, kg?.takeIf { hm > 1.0 }?.let { it / (hm * hm) })
                androidx.compose.runtime.CompositionLocalProvider(de.healthbuddy.app.ui.LocalAvatarProfile provides avatar) {
                // erst zuhören, Foto oder geteiltes Bild, dann die Frage nach dem Update
                de.healthbuddy.app.ui.AskForUpdate(vm, ready = startAction == null)
                de.healthbuddy.app.ui.OfferGuide(vm, ready = startAction == null)
                val days = de.healthbuddy.app.ui.EntryDays(
                    food = vm.loggedDays + vm.history.filter { it.eatenKcal > 0 }.map { it.date },
                    sport = vm.creditByDay.filter { it.value > 0 }.keys + vm.trainings.map { it.start.toLocalDate() },
                    workouts = { vm.dayCache[it]?.workouts.orEmpty() }, need = vm::needDay,
                )
                androidx.compose.runtime.CompositionLocalProvider(de.healthbuddy.app.ui.LocalEntryDays provides days) {
                MainScreen(
                    vm = vm,
                    actions = ScreenActions(
                        requestHealthPermissions = { permissionLauncher.launch(HealthConnectManager.PERMISSIONS + HealthConnectManager.OPTIONAL_PERMISSIONS) },
                        installHealthConnect = { openHealthConnectInStore() },
                        speak = { listen() },
                        camera = { camera() },
                        gallery = {
                            galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        // Barcode reist im Zweck mit, falls Android die App hinter der Kamera beendet
                        labelCamera = { code -> fullCamera("label:$code") },
                        menuCamera = { fullCamera("menu") },
                        menuGallery = { menuGalleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        fridgeCamera = { fullCamera("fridge") },
                        recipeCamera = { fullCamera("recipe") },
                        recipeGallery = { recipeGalleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        photoCamera = { fullCamera("progress") },
                        photoGallery = { photoGalleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    ),
                )
                }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(GUIDE_OPEN, (vm.window as? de.healthbuddy.app.ui.InfoWindow.Guide)?.step == de.healthbuddy.app.ui.GuideStep.KEY)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openRun(intent)
        actionFor(intent)?.let { startAction = it }
    }

    /** Aus der Anzeige des laufenden Laufs direkt auf seine Seite. */
    private fun openRun(intent: Intent?) {
        if (intent?.action == ACTION_RUN && de.healthbuddy.app.trainer.RunLive.run != null) vm.openDetail(de.healthbuddy.app.ui.pageFor("runlive"))
    }

    override fun onResume() {
        super.onResume()
        vm.refresh()
        vm.updater.resume()
        vm.updater.checkOnOpen()
        vm.market.onOpen()
    }

    private fun actionFor(intent: Intent?): StartAction? = when (intent?.action) {
        ACTION_VOICE_FOOD -> StartAction.Listen
        ACTION_PHOTO_FOOD -> StartAction.Camera
        ACTION_ANALYZE_PHOTO -> intent.data?.let { StartAction.Photo(it) }
        Intent.ACTION_SEND -> sharedImage(intent)?.let { StartAction.Photo(it) }
        // aus der Liste der letzten Apps geöffnet: der alte Link zählt nicht noch einmal
        Intent.ACTION_VIEW -> intent.dataString?.takeIf { intent.data?.scheme == "healthbuddy" && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0 }?.let { StartAction.Cook(it) }
        else -> null
    }

    private fun sharedImage(intent: Intent): Uri? =
        if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        else @Suppress("DEPRECATION") (intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri)

    private fun openHealthConnectInStore() {
        val uri = Uri.parse("market://details?id=$HEALTH_CONNECT_PACKAGE&url=healthconnect%3A%2F%2Fonboarding")
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage("com.android.vending"))
        }
    }

    companion object {
        private const val GUIDE_OPEN = "guide_open"
        const val ACTION_VOICE_FOOD = "de.healthbuddy.app.VOICE_FOOD"
        const val ACTION_RUN = "de.healthbuddy.app.RUN"
        const val ACTION_PHOTO_FOOD = "de.healthbuddy.app.PHOTO_FOOD"
        const val ACTION_ANALYZE_PHOTO = "de.healthbuddy.app.ANALYZE_PHOTO"
        const val HEALTH_CONNECT_PACKAGE = "com.google.android.apps.healthdata"
    }
}
