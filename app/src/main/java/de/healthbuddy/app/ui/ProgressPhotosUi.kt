package de.healthbuddy.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val PhotoTop = Color(0xFFF2709C)
private val PhotoBottom = Color(0xFFFF9472)
private val pFmt = DateTimeFormatter.ofPattern("d. MMM yyyy", Locale.GERMAN)

/** Ein Foto für die Oberfläche: Datum, Gewicht an dem Tag (falls bekannt) und Bild (lazy geladen). */
internal class PhotoItem(val id: String, val date: LocalDate, val weightKg: Double?, val image: () -> ImageBitmap?)

/** Karte auf der Körper-Seite: letzte zwei Fotos, „fällig“-Hinweis, neues Foto, vergleichen. */
@Composable
internal fun ProgressPhotoCard(photos: List<PhotoItem>, today: LocalDate, onCamera: () -> Unit, onGallery: () -> Unit, onCompare: () -> Unit) {
    val last = photos.lastOrNull()
    val due = last == null || ChronoUnit.DAYS.between(last.date, today) >= 28
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("📸", fontSize = 20.sp)
            Spacer(Modifier.width(8.dp))
            Text("Fortschrittsfotos", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = PageInk, modifier = Modifier.weight(1f))
            if (due && last != null) Text(
                "Neues fällig", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFD9467A),
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFFFFE6EF)).padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        if (photos.isEmpty()) {
            Text(
                "Einmal im Monat ein Foto: gleiche Stelle, gleiches Licht, morgens. Nebeneinander siehst du Veränderungen, die die Waage nicht zeigt.",
                fontSize = 12.5.sp, color = PageSoft, modifier = Modifier.padding(top = 4.dp),
            )
        } else {
            val shown = if (photos.size >= 2) listOf(photos.first(), photos.last()) else listOf(photos.last())
            Row(Modifier.fillMaxWidth().padding(top = 10.dp).clickable(onClick = onCompare), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                shown.forEach { p -> PhotoTile(p, Modifier.weight(1f)) }
            }
            if (photos.size >= 2) {
                val a = photos.first(); val b = photos.last()
                val months = ChronoUnit.DAYS.between(a.date, b.date) / 30.0
                val diff = if (a.weightKg != null && b.weightKg != null) b.weightKg - a.weightKg else null
                Text(
                    (diff?.let { String.format(Locale.GERMANY, "%+.1f kg in ", it) } ?: "") +
                        if (months >= 1) String.format(Locale.GERMANY, "%.0f %s", months, if (months < 1.5) "Monat" else "Monaten") else "${ChronoUnit.DAYS.between(a.date, b.date)} Tagen",
                    fontWeight = FontWeight.Bold, color = PageInk, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        Text("🔒 Bleibt nur in der App (nicht in Google Fotos)", fontSize = 11.sp, color = PageSoft, modifier = Modifier.padding(top = 6.dp))
        AddPhoto(onCamera, onGallery)
        if (photos.isNotEmpty()) TextButton(onClick = onCompare, modifier = Modifier.fillMaxWidth()) {
            Text(if (photos.size >= 2) "Alle Fotos vergleichen ›" else "Foto ansehen oder löschen ›")
        }
    }
}

/** Foto machen oder auswählen; bei großer Schrift untereinander, damit nichts abgeschnitten ist. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun AddPhoto(onCamera: () -> Unit, onGallery: () -> Unit) =
    androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onCamera, modifier = Modifier.weight(1f)) { FitText("📷 Foto machen", maxLines = 1) }
        OutlinedButton(onClick = onGallery, modifier = Modifier.weight(1f)) { FitText("🖼️ Aus Galerie", maxLines = 1) }
    }

@Composable
private fun PhotoTile(p: PhotoItem, modifier: Modifier, selected: Boolean = false, onClick: (() -> Unit)? = null) {
    val img = remember(p.id) { p.image() }
    Column(modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.75f).clip(RoundedCornerShape(16.dp))
                .background(if (selected) Brush.linearGradient(listOf(PhotoTop, PhotoBottom)) else Brush.linearGradient(listOf(Color(0xFFF3EEF6), Color(0xFFEDE7F3))))
                .padding(if (selected) 3.dp else 0.dp),
        ) {
            if (img != null) Image(img, contentDescription = "Foto vom ${p.date.format(pFmt)}", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)))
            else Text("🧍", fontSize = 48.sp, modifier = Modifier.align(Alignment.Center))
        }
        Text(p.date.format(pFmt), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PageInk, modifier = Modifier.padding(top = 4.dp))
        p.weightKg?.let { Text(String.format(Locale.GERMANY, "%.1f kg", it), fontSize = 11.5.sp, color = PageSoft) }
    }
}

/** Vergleich nebeneinander; unten alle Fotos zum Auswählen (links / rechts). */
@Composable
internal fun PhotoCompareContent(photos: List<PhotoItem>, onDelete: (String) -> Unit, onBack: () -> Unit, onCamera: () -> Unit = {}, onGallery: () -> Unit = {}) {
    var left by remember(photos.size) { mutableStateOf(photos.firstOrNull()?.id) }
    var right by remember(photos.size) { mutableStateOf(photos.lastOrNull()?.id) }
    var pickLeft by remember { mutableStateOf(false) }
    val a = photos.firstOrNull { it.id == left }
    val b = photos.firstOrNull { it.id == right }
    FeaturePage("Vorher · Nachher", if (photos.isEmpty()) "Noch keine Fotos" else if (photos.size == 1) "1 Foto" else "${photos.size} Fotos", PhotoTop, PhotoBottom, onBack) {
        if (a == null || b == null) {
            PageCard("Dein erstes Foto", "📸") {
                Text(
                    "Einmal im Monat ein Foto: gleiche Stelle, gleiches Licht, morgens. Nebeneinander siehst du Veränderungen, die die Waage nicht zeigt.",
                    fontSize = 14.sp, lineHeight = 19.sp, color = PageInk,
                )
                AddPhoto(onCamera, onGallery)
                Text("🔒 Bleibt nur in der App (nicht in Google Fotos)", fontSize = 12.sp, color = PageSoft, modifier = Modifier.padding(top = 8.dp))
            }
            return@FeaturePage
        }
        // mit einem einzigen Foto gibt es nichts zu vergleichen, nur ansehen und löschen
        if (photos.size >= 2) PageCard {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PhotoTile(a, Modifier.weight(1f), selected = pickLeft) { pickLeft = true }
                PhotoTile(b, Modifier.weight(1f), selected = !pickLeft) { pickLeft = false }
            }
            val days = ChronoUnit.DAYS.between(a.date, b.date)
            val diff = if (a.weightKg != null && b.weightKg != null) b.weightKg - a.weightKg else null
            Text(
                listOfNotNull("$days Tage dazwischen", diff?.let { String.format(Locale.GERMANY, "%+.1f kg", it) }).joinToString(" · "),
                fontWeight = FontWeight.ExtraBold, color = PageInk, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            )
            Text(
                "Tippe links oder rechts an und wähle unten ein anderes Foto dafür.",
                fontSize = 11.5.sp, color = PageSoft, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            )
        }
        PageCard("Alle Fotos", "🗂️") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                photos.forEach { p ->
                    PhotoTile(p, Modifier.width(92.dp), selected = p.id == (if (pickLeft) left else right)) {
                        if (pickLeft) left = p.id else right = p.id
                    }
                }
            }
            TextButton(onClick = { onDelete(if (pickLeft) a.id else b.id) }) {
                Text("Markiertes Foto löschen", color = Color(0xFFB0475E), fontSize = 12.sp)
            }
        }
        PageCard("Neues Foto", "📸") { AddPhoto(onCamera, onGallery) }
        PageCard(tint = Color(0xFFFFF1F5)) {
            Text(
                "Tipp: Gleiche Stelle, gleiches Licht, morgens vor dem Frühstück, entspannte Haltung. Dann zeigt der Vergleich echte Veränderung.",
                fontSize = 12.sp, color = Color(0xFF7A2E4A),
            )
        }
        Spacer(Modifier.height(4.dp))
    }
}
