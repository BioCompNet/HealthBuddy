package de.healthbuddy.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import de.healthbuddy.app.FoodEntry
import de.healthbuddy.app.food.FoodTemplate
import de.healthbuddy.app.food.toTemplate
import kotlin.math.roundToInt

/** Schnell eintragen: Favoriten, zuletzt gegessen, wie gestern, oder Sagen/Foto/Von Hand. */
@Composable
fun QuickAddDialog(
    mealLabel: String,
    favorites: List<FoodTemplate>,
    recent: List<FoodTemplate>,
    yesterday: List<FoodEntry>,
    onTemplate: (FoodTemplate) -> Unit,
    onToggleFavorite: (FoodTemplate) -> Unit,
    onCopyYesterday: () -> Unit,
    onSpeak: () -> Unit,
    onPhoto: () -> Unit,
    onManual: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        QuickAddCard(mealLabel, favorites, recent, yesterday, onTemplate, onToggleFavorite, onCopyYesterday, onSpeak, onPhoto, onManual, onDismiss)
    }
}

@Composable
internal fun QuickAddCard(
    mealLabel: String,
    favorites: List<FoodTemplate>,
    recent: List<FoodTemplate>,
    yesterday: List<FoodEntry>,
    onTemplate: (FoodTemplate) -> Unit,
    onToggleFavorite: (FoodTemplate) -> Unit,
    onCopyYesterday: () -> Unit,
    onSpeak: () -> Unit,
    onPhoto: () -> Unit,
    onManual: () -> Unit,
    onDismiss: () -> Unit,
) {
    val favKeys = favorites.map { it.key }.toSet()
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(18.dp).heightIn(max = 640.dp).verticalScroll(rememberScrollState())) {
            Text("$mealLabel eintragen", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BigAction("🎙️", "Sagen", Brush.linearGradient(listOf(Color(0xFF4FC6B3), Color(0xFF86A8F0))), Modifier.weight(1f), onSpeak)
                BigAction("📷", "Foto", Brush.linearGradient(listOf(Color(0xFFFFB38A), Color(0xFFFF8A70))), Modifier.weight(1f), onPhoto)
                BigAction("✍️", "Von Hand", Brush.linearGradient(listOf(Color(0xFFB48CF0), Color(0xFF8E7BEF))), Modifier.weight(1f), onManual)
            }
            if (yesterday.isNotEmpty()) {
                val kcal = yesterday.sumOf { it.kcal }.roundToInt()
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFFEEF9F5)).clickable(onClick = onCopyYesterday).padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("🔁", fontSize = 18.sp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Wie gestern", fontWeight = FontWeight.Bold, color = Color(0xFF1F5E45))
                        Text(yesterday.joinToString(", ") { it.name }, fontSize = 12.sp, color = Color(0xFF3C7A61), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text("$kcal kcal", fontWeight = FontWeight.Bold, color = Color(0xFF1F5E45))
                }
            }
            if (favorites.isNotEmpty()) {
                Header("★ Favoriten")
                favorites.forEach { TemplateRow(it, true, onTemplate, onToggleFavorite) }
            }
            val rest = recent.filter { it.key !in favKeys }
            if (rest.isNotEmpty()) {
                Header("🕘 Zuletzt gegessen")
                rest.forEach { TemplateRow(it, false, onTemplate, onToggleFavorite) }
            }
            if (favorites.isEmpty() && rest.isEmpty()) {
                Text(
                    "Hier erscheinen bald deine häufigsten Essen. Mit ☆ machst du eins zum Favoriten, ein Tipp trägt es ohne KI-Kosten ein.",
                    fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp),
                )
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Schließen") }
        }
    }
}

@Composable
private fun Header(t: String) =
    Text(t, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 14.dp, bottom = 2.dp))

@Composable
private fun BigAction(icon: String, label: String, bg: Brush, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(bg).clickable(onClick = onClick).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(icon, fontSize = 22.sp)
        Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
private fun TemplateRow(t: FoodTemplate, fav: Boolean, onTemplate: (FoodTemplate) -> Unit, onToggle: (FoodTemplate) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onTemplate(t) }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (fav) "★" else "☆", fontSize = 18.sp, color = if (fav) Color(0xFFF4B400) else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))
                .clickable(onClickLabel = if (fav) "Kein Favorit mehr" else "Als Favorit merken") { onToggle(t) }
                .wrapContentSize(Alignment.Center),
        )
        Column(Modifier.weight(1f)) {
            Text(t.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (t.proteinG > 0) Text("🥚 ${t.proteinG.roundToInt()} g Eiweiß" + if (t.count > 1) " · ${t.count}× gegessen" else "", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("${t.kcal.roundToInt()} kcal", fontWeight = FontWeight.Bold)
        Box(
            Modifier.padding(start = 8.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 10.dp, vertical = 4.dp),
        ) { Text("+", fontWeight = FontWeight.ExtraBold) }
    }
}

/** Freundlicher Hinweis-Kasten (Wiedereinstieg, Nachjustieren, Schlaf). */
@Composable
internal fun InfoCard(icon: String, title: String, text: String, tint: Color, onClose: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(tint).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(icon, fontSize = 22.sp, modifier = Modifier.padding(end = 10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF2E2850))
            Text(text, fontSize = 12.5.sp, lineHeight = 17.sp, color = Color(0xFF4A4468))
        }
        if (onClose != null) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Schließen", onClick = onClose),
                contentAlignment = Alignment.Center,
            ) { Text("✕", color = Color(0xFF7A7399)) }
        }
    }
}

/** Hilfsfunktion für Favoriten aus Tageseinträgen. */
internal fun FoodEntry.asTemplate(): FoodTemplate = toTemplate()
