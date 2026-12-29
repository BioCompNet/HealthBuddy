package de.healthbuddy.app.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import de.healthbuddy.app.MainViewModel

/** Frage an den Coach sprechen: Sie geht direkt los, ohne Nachfrage und ohne Vorlesen. */
@Composable
internal fun rememberCoachVoice(vm: MainViewModel): () -> Unit {
    val context = LocalContext.current
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull { it.isNotBlank() }?.let { vm.askCoach(it) }
    }
    return {
        // Solange eine Antwort unterwegs ist, ginge die neue Frage verloren
        if (!vm.coachBusy) runCatching {
            speech.launch(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-DE").putExtra(RecognizerIntent.EXTRA_PROMPT, "Was willst du wissen?"),
            )
        }.onFailure { Toast.makeText(context, "Die Spracheingabe geht auf diesem Handy gerade nicht.", Toast.LENGTH_LONG).show() }
    }
}
