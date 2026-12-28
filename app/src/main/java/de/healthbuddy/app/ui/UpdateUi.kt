package de.healthbuddy.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.Analysis
import de.healthbuddy.app.MainViewModel
import de.healthbuddy.app.update.UpdateInfo
import de.healthbuddy.app.update.UpdateState
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val StripGreen = Brush.horizontalGradient(listOf(Color(0xFF26807A), Color(0xFF2E8A5E)))

private fun mb(bytes: Long) = (bytes + 500_000) / 1_000_000

private fun builtText(ms: Long): String {
    val t = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
    val time = t.format(DateTimeFormatter.ofPattern("HH:mm"))
    return if (t.toLocalDate() == LocalDate.now()) "heute $time" else t.format(DateTimeFormatter.ofPattern("dd.MM. ")) + time
}

/** Schmaler Streifen auf der Startseite: „Neue Version da“. */
@Composable
internal fun UpdateStrip(info: UpdateInfo, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(StripGreen)
            .clickable(onClickLabel = "Neue Version ansehen", onClick = onOpen)
            .padding(start = 14.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("✨", fontSize = 18.sp)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text("Neue Version da", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
            if (info.title.isNotBlank()) Text(info.title, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            "Ansehen", color = Color(0xFF1F6F5A), fontWeight = FontWeight.Bold, fontSize = 13.sp,
            modifier = Modifier.background(Color.White, RoundedCornerShape(13.dp)).padding(horizontal = 13.dp, vertical = 9.dp),
        )
    }
}

/**
 * Fragt beim Öffnen von selbst, wenn es eine neue Version gibt. Wartet, bis nichts anderes offen ist:
 * Fenster, Spracheingabe und Kamera nehmen der App den Fokus, und auf Unterseiten wird vielleicht getippt.
 */
@Composable
internal fun AskForUpdate(vm: MainViewModel, ready: Boolean) {
    val focused = LocalWindowInfo.current.isWindowFocused
    val free = ready && focused && vm.window == null && vm.foodForm == null && vm.detail == null && vm.tab != 3 &&
        vm.analysis == Analysis.Idle && vm.error == null && !vm.planWizardOpen
    LaunchedEffect(vm.updater.ask, free) {
        if (vm.updater.ask == null || !free) return@LaunchedEffect
        // kurz abwarten, ob gleich noch etwas anderes aufgeht
        delay(600)
        vm.window = InfoWindow.Update
        vm.updater.asked()
    }
}

/** Fenster vom „Was ist neu?“ bis zur Installation. */
@Composable
internal fun UpdateWindow(
    state: UpdateState, onClose: () -> Unit, onStart: (UpdateInfo) -> Unit, onLater: () -> Unit,
    onCancel: () -> Unit, onPermission: () -> Unit, onCheck: () -> Unit,
) {
    @Composable
    fun Second(text: String, onClick: () -> Unit) =
        TextButton(onClick, Modifier.fillMaxWidth()) { Text(text, fontWeight = FontWeight.Bold) }

    when (state) {
        is UpdateState.Available -> WindowFrame(
            "✨ Neues Update", onClose, "Build ${state.info.code} · ${builtText(state.info.builtAt)} · ${mb(state.info.size)} MB",
        ) {
            if (state.info.notes.isNotEmpty()) Column(
                Modifier.fillMaxWidth().padding(top = 12.dp)
                    .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                state.info.notes.forEach { Text(it, Modifier.padding(vertical = 6.dp), fontSize = 14.5.sp, color = MaterialTheme.colorScheme.onSecondaryContainer) }
            }
            Text("Jetzt aktualisieren?", Modifier.fillMaxWidth().padding(top = 16.dp), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onLater, Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Nein, später", fontWeight = FontWeight.Bold) }
                Button({ onStart(state.info) }, Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Ja, jetzt", fontWeight = FontWeight.Bold) }
            }
            Hint("Deine Daten bleiben erhalten.", Modifier.fillMaxWidth().padding(top = 10.dp), TextAlign.Center)
        }
        is UpdateState.NeedsPermission -> WindowFrame("🔓 Einmal erlauben", onClose) {
            Hint("Damit HealthBuddy sich selbst aktualisieren darf, schalte auf der nächsten Seite den Schalter ein und geh dann zurück. Das ist nur einmal nötig.")
            MainButton("Erlaubnis öffnen", onClick = onPermission)
        }
        is UpdateState.Loading -> WindowFrame("⬇️ Wird geladen", onClose, "${mb(state.done)} von ${mb(state.info.size)} MB") {
            LinearProgressIndicator(
                progress = { (state.done.toFloat() / state.info.size).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp).height(10.dp).clip(RoundedCornerShape(5.dp)),
            )
            Hint("Zum Installieren schließt sich die App kurz. Deine Daten bleiben erhalten.", Modifier.fillMaxWidth().padding(top = 12.dp), TextAlign.Center)
            Second("Abbrechen", onCancel)
        }
        is UpdateState.Installing -> WindowFrame("📦 Wird installiert", onClose) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp).height(10.dp).clip(RoundedCornerShape(5.dp)))
            Hint("Falls Android fragt, tippe auf „Aktualisieren“. Danach öffnest du HealthBuddy einfach wieder.", Modifier.fillMaxWidth().padding(top = 12.dp), TextAlign.Center)
        }
        is UpdateState.Failed -> WindowFrame("😕 Das hat nicht geklappt", onClose) {
            Hint(state.message)
            MainButton("Noch einmal versuchen") { state.info?.let(onStart) ?: onCheck() }
        }
        UpdateState.Checking -> WindowFrame("✨ Ich sehe nach …", onClose) { LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 10.dp)) }
        UpdateState.Idle, UpdateState.UpToDate -> WindowFrame("✓ Alles aktuell", onClose) { Hint("Du hast die neueste Version.") }
    }
}

/** Einstellungen: installierte Version, von Hand suchen, beim Öffnen fragen. */
@Composable
internal fun UpdateCard(version: String, state: UpdateState, auto: Boolean, onAuto: (Boolean) -> Unit, onCheck: () -> Unit, onOpen: () -> Unit, onNews: () -> Unit = {}, lastCheck: String? = null) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("✨  App-Version", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text(version, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
            when (state) {
                UpdateState.UpToDate -> "✓ Du hast die neueste Version"
                is UpdateState.Failed -> state.message
                is UpdateState.Available -> "Neue Version da: Build ${state.info.code}"
                else -> null
            }?.let { Text(it, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp)) }
            lastCheck?.let { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp)) }
            val open = state is UpdateState.Available || state is UpdateState.Loading || state is UpdateState.Installing || state is UpdateState.NeedsPermission
            OutlinedButton(if (open) onOpen else onCheck, Modifier.fillMaxWidth().padding(top = 8.dp), enabled = state != UpdateState.Checking) {
                Text(
                    when {
                        state == UpdateState.Checking -> "Ich sehe nach …"
                        state is UpdateState.Available -> "Neue Version ansehen"
                        open -> "Fortschritt ansehen"
                        else -> "Nach Updates suchen"
                    },
                )
            }
            MainButton("Was ist neu?", onClick = onNews)
            Row(
                Modifier.fillMaxWidth().toggleable(value = auto, role = Role.Switch, onValueChange = onAuto).heightIn(min = 48.dp).padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Beim Öffnen nach Updates schauen", fontSize = 14.5.sp)
                    Text("Fragt einmal je Version, ob du aktualisieren möchtest", style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = auto, onCheckedChange = null, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}
