package de.healthbuddy.app.ui

import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.Analysis
import de.healthbuddy.app.MainViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Hier legt man bei Groq den Schlüssel an (ohne Anmeldung kommt zuerst die Anmeldeseite). */
internal const val GROQ_KEYS_URL = "https://console.groq.com/keys"

/** Schritte der Anleitung für die kostenlose KI. */
enum class GuideStep { START, KEY, DONE }

/** Wann die Anleitung von selbst kommt: bei jedem Start, bis ein nutzbarer Schlüssel da ist oder das Häkchen sitzt. */
internal fun guideWanted(hidden: Boolean, groqKey: String, groqAllowed: Boolean, geminiKey: String): Boolean =
    !hidden && geminiKey.isBlank() && (groqKey.isBlank() || !groqAllowed)

/** Beim Kopieren rutschen leicht Leerzeichen und Zeilenumbrüche mit hinein. */
internal fun cleanKey(text: String): String = text.filterNot { it.isWhitespace() }

/** Öffnet die Anleitung nach dem Start, sobald nichts anderes mehr offen ist (Fragebogen, Update, Kamera). */
@Composable
internal fun OfferGuide(vm: MainViewModel, ready: Boolean) {
    val focused = LocalWindowInfo.current.isWindowFocused
    val free = ready && focused && vm.guideDue && vm.updater.ask == null && vm.window == null && vm.foodForm == null && vm.detail == null &&
        vm.tab != 3 && vm.analysis == Analysis.Idle && vm.error == null && !vm.planWizardOpen
    LaunchedEffect(free) {
        if (!free) return@LaunchedEffect
        delay(600)
        vm.showGuide()
    }
}

@Composable
internal fun GuideHost(vm: MainViewModel, step: GuideStep, onClose: () -> Unit) {
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val minor = vm.prefs.age in 1..17
    var parent by remember { mutableStateOf(vm.prefs.groqParentKey) }
    var hidden by remember { mutableStateOf(vm.prefs.guideHidden) }
    var key by remember { mutableStateOf("") }
    var note by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    GuideWindow(
        step, minor, parent, hidden, key, note, busy, onClose,
        onParent = { parent = it; vm.parentKey(it) },
        onHidden = { hidden = it; vm.prefs.guideHidden = it },
        onKey = { key = cleanKey(it); note = null },
        onOpenGroq = {
            if (runCatching { uri.openUri(GROQ_KEYS_URL) }.isSuccess) note = null
            else note = "Ich konnte keinen Browser öffnen. Die Adresse ist console.groq.com/keys."
            vm.window = InfoWindow.Guide(GuideStep.KEY)
        },
        onHaveKey = { vm.window = InfoWindow.Guide(GuideStep.KEY) },
        onPaste = {
            val clip = runCatching {
                context.getSystemService(ClipboardManager::class.java).primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
            }.getOrNull().orEmpty()
            key = cleanKey(clip)
            note = if (key.isEmpty()) "Es ist noch nichts kopiert. Tippe bei Groq neben dem Schlüssel auf „Copy“." else null
        },
        onSave = {
            busy = true
            note = null
            scope.launch {
                try {
                    vm.ai.groq.listModels(key)
                    vm.useGroq(key)
                    vm.window = InfoWindow.Guide(GuideStep.DONE)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    note = keyProblem(e)
                }
                busy = false
            }
        },
    )
}

/** Was beim Prüfen schiefging, in einfachen Worten. */
internal fun keyProblem(e: Exception): String = when {
    e is java.io.IOException -> "Ich erreiche Groq gerade nicht. Hast du Internet?"
    e.message.orEmpty().contains("ungültig") || e is IllegalArgumentException ->
        "Groq kennt diesen Schlüssel nicht. Kopiere ihn noch einmal oder leg einen neuen an."
    else -> "Das hat nicht geklappt. Versuch es bitte gleich noch einmal."
}

@Composable
private fun Body(text: AnnotatedString, top: Int = 8) =
    Text(text, Modifier.padding(top = top.dp), fontSize = 15.sp, lineHeight = 21.sp)

@Composable
private fun Body(text: String, top: Int = 8) = Body(AnnotatedString(text), top)

private fun bold(before: String, word: String, after: String) = buildAnnotatedString {
    append(before); withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(word) }; append(after)
}

@Composable
private fun Tick(text: String, on: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().padding(top = 6.dp).toggleable(value = on, role = Role.Checkbox, onValueChange = onChange).heightIn(min = 48.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Checkbox(on, null, Modifier.padding(end = 12.dp))
    Text(text, fontSize = 15.sp)
}

/** Anleitung für neue Nutzer: kostenlosen Schlüssel bei Groq holen, einfügen, fertig. */
@Composable
internal fun GuideWindow(
    step: GuideStep, minor: Boolean, parent: Boolean, hidden: Boolean, key: String, note: String?, busy: Boolean, onClose: () -> Unit,
    onParent: (Boolean) -> Unit = {}, onHidden: (Boolean) -> Unit = {}, onKey: (String) -> Unit = {}, onOpenGroq: () -> Unit = {},
    onHaveKey: () -> Unit = {}, onPaste: () -> Unit = {}, onSave: () -> Unit = {},
) {
    val title = when (step) {
        GuideStep.START -> "👋 KI einrichten"
        GuideStep.KEY -> "🔑 Schlüssel einfügen"
        GuideStep.DONE -> "🎉 Fertig"
    }
    @Composable
    fun Second(text: String, enabled: Boolean = true, onClick: () -> Unit) =
        TextButton(onClick, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = enabled) { Text(text, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }

    val footer: (@Composable () -> Unit)? = if (step == GuideStep.DONE) null else {
        {
            HorizontalDivider(Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Tick("Beim Start nicht mehr zeigen", hidden, onHidden)
        }
    }
    WindowFrame(title, onClose, footer = footer) {
        when (step) {
            GuideStep.START -> {
                Body(
                    if (minor) "Groq erlaubt Konten erst ab 18. Bitte deshalb Mama oder Papa, das mit dir zu machen."
                    else "Dann sagst du einfach „2 Brötchen mit Salami“ und die App rechnet die Kalorien aus. Am besten klappt das mit einem Schlüssel von Groq.",
                    top = 0,
                )
                Column(
                    Modifier.fillMaxWidth().padding(top = 12.dp)
                        .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 5.dp),
                ) {
                    listOf(
                        AnnotatedString(if (minor) "Ein Elternteil meldet sich bei Groq an" else "Bei Groq anmelden, zum Beispiel mit Google"),
                        bold("Auf ", "Create API Key", " tippen und einen Namen eingeben"),
                        AnnotatedString("Schlüssel kopieren und hier einfügen"),
                    ).forEachIndexed { i, t ->
                        Row(Modifier.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(28.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) { Text("${i + 1}", fontSize = 14.sp, lineHeight = 14.sp, maxLines = 1, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary) }
                            Text(t, Modifier.padding(start = 11.dp), fontSize = 15.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                    }
                }
                if (minor) Tick("Der Schlüssel gehört einem Elternteil", parent, onParent)
                MainButton("Groq öffnen", enabled = !minor || parent, onClick = onOpenGroq)
                Second("Ich habe schon einen Schlüssel", enabled = !minor || parent, onClick = onHaveKey)
                Hint((if (minor) "" else "Kostenlos, ohne Kreditkarte, ab 18 Jahren. ") + "Ohne Groq kannst du Essen suchen oder den Barcode scannen.")
            }
            GuideStep.KEY -> {
                Body("Du hast den Schlüssel bei Groq kopiert? Dann tippe auf „Einfügen“.", top = 0)
                OutlinedTextField(
                    key, onKey, Modifier.fillMaxWidth().padding(top = 8.dp),
                    label = { Text("Groq-Schlüssel") }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    trailingIcon = { TextButton(onPaste, Modifier.padding(end = 4.dp)) { Text("Einfügen", fontWeight = FontWeight.Bold) } },
                )
                note?.let { Text(it, Modifier.padding(top = 8.dp), fontSize = 14.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.error) }
                MainButton(if (busy) "Ich prüfe …" else "Prüfen und speichern", enabled = key.isNotBlank() && !busy, onClick = onSave)
                Second("Groq noch einmal öffnen", onClick = onOpenGroq)
                Hint("Groq zeigt den Schlüssel nur einmal. Ist er weg, leg dort einfach einen neuen an.")
                Hint("Was du sagst oder den Coach fragst, geht zum Auswerten an Groq.", Modifier.padding(top = 8.dp))
            }
            GuideStep.DONE -> {
                Column(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(16.dp)).padding(14.dp),
                ) {
                    val ink = MaterialTheme.colorScheme.onSecondaryContainer
                    Text("✓ Der Schlüssel funktioniert.", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ink)
                    Text("Die App nutzt jetzt Groq für alles, was du sagst oder schreibst.", Modifier.padding(top = 3.dp), fontSize = 15.sp, lineHeight = 21.sp, color = ink)
                }
                Body(bold("Probier es gleich aus: Tippe auf ", "Sagen", " und erzähl, was du gegessen hast."), top = 12)
                Hint("Essensfotos kann Groq nicht auswerten. Das macht die KI in deinem Handy, wenn es eine hat, oder Gemini mit eigenem Schlüssel.", Modifier.padding(top = 10.dp))
                MainButton("Los geht’s", onClick = onClose)
            }
        }
    }
}
