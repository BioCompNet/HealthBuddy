package de.healthbuddy.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.healthbuddy.app.LabelState
import de.healthbuddy.app.food.LabelReading
import de.healthbuddy.app.food.LabelScan
import de.healthbuddy.app.food.OwnFood
import de.healthbuddy.app.food.OwnFoods
import de.healthbuddy.app.food.Units

private val Green = Color(0xFF3FA6A0)
private val GreenLight = Color(0xFF6CC48A)

@Composable
private fun MainButton(text: String, enabled: Boolean = true, onClick: () -> Unit) = Box(
    Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 54.dp).clip(RoundedCornerShape(18.dp))
        .background(Brush.linearGradient(if (enabled) listOf(Green, GreenLight) else listOf(Color(0xFFC9CDD6), Color(0xFFC9CDD6))))
        .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 12.dp),
    contentAlignment = Alignment.Center,
) { Text(text, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp, textAlign = TextAlign.Center) }

@Composable
private fun SideButton(text: String, onClick: () -> Unit) = Box(
    Modifier.fillMaxWidth().padding(top = 9.dp).heightIn(min = 48.dp).clip(RoundedCornerShape(18.dp))
        .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp),
    contentAlignment = Alignment.Center,
) { Text(text, fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center) }

/** Barcode ohne (vollständige) Werte oder Foto nicht lesbar: weiter mit Foto, Abtippen oder Sagen. */
@Composable
internal fun LabelMissingCard(
    s: LabelState.Missing, onPhoto: () -> Unit, onType: () -> Unit, onSpeak: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier,
    onRetry: () -> Unit = {}, onTake: () -> Unit = {},
) {
    val (title, sub) = when (s.why) {
        LabelState.Why.UNKNOWN -> "Noch nicht bekannt" to "Der Barcode ist nicht in der Datenbank"
        LabelState.Why.INCOMPLETE -> "Werte unvollständig" to (s.item?.name ?: "In der Datenbank fehlen Angaben")
        LabelState.Why.OFFLINE -> "Datenbank nicht erreichbar" to "Vielleicht gerade kein Netz"
        LabelState.Why.UNREADABLE -> "Nicht gut lesbar" to "Am besten nah, gerade und hell"
        LabelState.Why.ERROR -> "Das hat nicht geklappt" to "Das Foto wurde nicht ausgewertet"
    }
    SheetSurface(modifier) {
        SheetHead(if (s.why == LabelState.Why.UNREADABLE || s.why == LabelState.Why.ERROR) "📸" else "🏷️", title, sub, Green, GreenLight, onClose)
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                s.message ?: "Fotografiere die Nährwerttabelle auf der Packung. Das musst du nur einmal machen, danach kennt die App dieses Produkt.",
                fontSize = 14.5.sp, lineHeight = 21.sp,
            )
            Text("🥫 📸", fontSize = 44.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
            MainButton(if (s.why == LabelState.Why.UNREADABLE) "📷 Nochmal fotografieren" else "📷 Nährwerte fotografieren", onClick = onPhoto)
            SideButton("✍️ Werte abtippen", onType)
            when {
                s.why == LabelState.Why.INCOMPLETE -> SideButton("Trotzdem übernehmen", onTake)
                s.why == LabelState.Why.OFFLINE -> SideButton("🔄 Nochmal suchen", onRetry)
                s.retry != null -> SideButton("Trotzdem senden", onRetry)
                else -> SideButton("🎙️ Lieber sagen, was es ist", onSpeak)
            }
        }
    }
}

/** Gelesene Werte neben dem Foto prüfen und ändern, dann als eigenes Lebensmittel speichern. */
@Composable
internal fun LabelCheckCard(
    reading: LabelReading, photo: Bitmap?, code: String, foods: List<OwnFood>,
    onSave: (OwnFood) -> Unit, onRetake: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier,
) {
    var name by remember(reading) { mutableStateOf(reading.name) }
    var values by remember(reading) {
        fun t(v: Double?) = v?.let(::shortNumber) ?: ""
        mutableStateOf(LabelValues(t(reading.kcal), t(reading.proteinG), t(reading.fatG), t(reading.carbsG), t(reading.sugarG)))
    }
    var zoom by remember { mutableStateOf(false) }
    val per = values.parsed()
    val complete = values.protein.isNotBlank() && values.fat.isNotBlank() && values.carbs.isNotBlank()
    // Die kJ zählen nur, solange die gelesenen kcal dastehen; wer sie ändert, weiß es besser
    val kj = reading.kj.takeIf { per != null && reading.kcal != null && per.kcal == shortNumber(reading.kcal).toNumber() }
    val issue = if (per != null && complete) LabelScan.check(per, kj) else null
    val other = OwnFoods.find(foods, name)?.takeIf { code.isBlank() || it.code != code }
    SheetSurface(modifier) {
        SheetHead("📸", "Stimmen die Werte?", if (issue != null) "Bitte kurz prüfen" else "Vergleiche kurz mit dem Foto", Green, GreenLight, onClose)
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            if (photo != null) {
                val shown = remember(photo, reading) { crop(photo, reading.box).asImageBitmap() }
                Box(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp).height(170.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFFDFE9EF))
                        .clickable(onClickLabel = "Foto größer ansehen") { zoom = true },
                ) {
                    Image(shown, "Foto der Nährwerttabelle", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(8.dp).size(34.dp).clip(CircleShape).background(Color(0xCC2E2850)),
                        contentAlignment = Alignment.Center,
                    ) { Text("🔍", fontSize = 15.sp) }
                }
            }
            OutlinedTextField(
                name, { name = it }, label = { Text("Name des Produkts") }, placeholder = { Text("z. B. Skyr Vanille Milbona") },
                singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
            )
            LabelFields(values, { values = it }, Modifier.padding(top = 6.dp), mark = issue?.field, hint = "Jede Zahl kannst du ändern")
            when {
                issue != null -> Note("⚠️ ${issue.text}", good = false)
                !reading.per100 -> Note("⚠️ Ich habe keine Angabe je 100 ${Units.short(name)} gefunden. Bitte prüfe, ob das die Werte pro Portion sind.", good = false)
                reading.missing.isNotEmpty() && !(complete && values.sugar.isNotBlank()) ->
                    Note("Nicht gelesen: ${reading.missing.joinToString(", ")}. Trag es bitte nach, wenn es auf der Packung steht.", good = false)
                per != null && complete -> Note("✓ Kalorien und Nährwerte passen rechnerisch zusammen.", good = true)
            }
            if (other != null) Text("Ersetzt dein gespeichertes „${other.name}“.", color = warnColor(), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            val save = { if (per != null && name.isNotBlank()) onSave(ownFood(name, per).copy(code = code)) }
            when {
                name.isBlank() -> MainButton("Bitte noch den Namen eintragen", enabled = false) {}
                per == null -> MainButton("Speichern und Menge wählen", enabled = false) {}
                issue != null -> { Spacer(Modifier.height(4.dp)); SideButton("Stimmt so, trotzdem speichern") { save() } }
                else -> MainButton("Speichern und Menge wählen") { save() }
            }
            TextButton(onClick = onRetake, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("📷 Neues Foto machen") }
        }
    }
    if (zoom && photo != null) PhotoZoom(photo) { zoom = false }
}

@Composable
private fun Note(text: String, good: Boolean) = Text(
    text, fontSize = 12.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium, color = if (good) Color(0xFF1C6B46) else Color(0xFF6B4700),
    modifier = Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(14.dp))
        .background(if (good) Color(0xFFDDF4E8) else Color(0xFFFFF0CF)).padding(horizontal = 12.dp, vertical = 9.dp),
)

private fun crop(b: Bitmap, box: List<Float>?): Bitmap {
    val (l, t, r, u) = box ?: return b
    val x = (l * b.width).toInt()
    val y = (t * b.height).toInt()
    val w = ((r - l) * b.width).toInt().coerceIn(1, b.width - x)
    val h = ((u - t) * b.height).toInt().coerceIn(1, b.height - y)
    return runCatching { Bitmap.createBitmap(b, x, y, w, h) }.getOrDefault(b)
}

/** Ganzes Foto, mit zwei Fingern vergrößern. */
@Composable
internal fun PhotoZoom(photo: Bitmap, label: String = "Foto der Nährwerttabelle", onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        var scale by remember { mutableFloatStateOf(1f) }
        var move by remember { mutableStateOf(Offset.Zero) }
        Box(
            Modifier.fillMaxSize().background(Color.Black)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, z, _ ->
                        scale = (scale * z).coerceIn(1f, 6f)
                        move = if (scale == 1f) Offset.Zero else move + pan
                    }
                },
        ) {
            Image(
                photo.asImageBitmap(), label,
                Modifier.fillMaxSize().graphicsLayer { scaleX = scale; scaleY = scale; translationX = move.x; translationY = move.y },
                contentScale = ContentScale.Fit,
            )
            Box(
                Modifier.align(Alignment.TopEnd).padding(20.dp).size(48.dp).clip(CircleShape).background(Color(0xCC2E2850))
                    .clickable(onClickLabel = "Schließen", onClick = onClose),
                contentAlignment = Alignment.Center,
            ) { Text("✕", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        }
    }
}
