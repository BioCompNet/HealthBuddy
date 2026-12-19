package de.healthbuddy.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.health.connect.client.PermissionController
import de.healthbuddy.app.ui.HealthBuddyTheme
import de.healthbuddy.app.ui.TodayScreen

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    /** Wird hochgezählt, wenn die App sofort zuhören soll. */
    private var listenRequest by mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null && (isVoiceIntent(intent) || vm.prefs.listenOnOpen)) {
            listenRequest++
        }

        setContent {
            HealthBuddyTheme {
                var recognized by remember { mutableStateOf<String?>(null) }

                val permissionLauncher = rememberLauncherForActivityResult(
                    PermissionController.createRequestPermissionResultContract()
                ) { vm.refresh() }

                val speechLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    val text = result.data
                        ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                        ?.firstOrNull()
                    if (!text.isNullOrBlank()) recognized = text
                }

                fun startListening() {
                    val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-DE")
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Was hast du gegessen?")
                    }
                    runCatching { speechLauncher.launch(i) }
                }

                LaunchedEffect(Unit) { vm.refresh() }

                // "Hey Google, öffne HealthBuddy" -> direkt zuhören
                LaunchedEffect(listenRequest, vm.hasPermissions) {
                    if (listenRequest > 0 && vm.hasPermissions) {
                        listenRequest = 0
                        startListening()
                    }
                }

                TodayScreen(
                    vm = vm,
                    healthConnectStatus = vm.health.availability,
                    onRequestPermissions = { permissionLauncher.launch(HealthConnectManager.PERMISSIONS) },
                    onInstallHealthConnect = { openHealthConnectInStore() },
                    onSpeak = { startListening() },
                    recognizedFood = recognized,
                    onRecognizedHandled = { recognized = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (isVoiceIntent(intent)) listenRequest++
    }

    override fun onResume() {
        super.onResume()
        vm.refresh()
    }

    private fun isVoiceIntent(intent: Intent?) = intent?.action == ACTION_VOICE_FOOD

    private fun openHealthConnectInStore() {
        val uri = Uri.parse("market://details?id=$HEALTH_CONNECT_PACKAGE&url=healthconnect%3A%2F%2Fonboarding")
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage("com.android.vending"))
        }
    }

    companion object {
        const val ACTION_VOICE_FOOD = "de.healthbuddy.app.VOICE_FOOD"
        const val HEALTH_CONNECT_PACKAGE = "com.google.android.apps.healthdata"
    }
}
