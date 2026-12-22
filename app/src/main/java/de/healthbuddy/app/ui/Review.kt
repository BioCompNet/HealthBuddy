package de.healthbuddy.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.healthbuddy.app.FoodEntry
import kotlin.math.roundToInt

/** Eine Zeile über den Mahlzeiten (abends): „3 Schätzungen von heute kurz prüfen“. */
@Composable
internal fun ReviewBanner(count: Int, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFFFFF4D6))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("🤖", fontSize = 18.sp)
        Spacer(Modifier.width(10.dp))
        Text(
            if (count == 1) "1 Schätzung von heute kurz prüfen" else "$count Schätzungen von heute kurz prüfen",
            fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = Color(0xFF7A5A00), modifier = Modifier.weight(1f),
        )
        Text("›", fontSize = 20.sp, color = Color(0xFF7A5A00))
    }
}

/** Tagesrückblick: alle reinen KI-Schätzungen auf einen Blick, mit „passt“ oder Antippen zum Ändern. */
@Composable
internal fun ReviewDialog(items: List<FoodEntry>, onOk: (FoodEntry) -> Unit, onEdit: (FoodEntry) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ReviewCard(items, onOk, onEdit, onDismiss, Modifier.padding(horizontal = 14.dp))
    }
}

@Composable
internal fun ReviewCard(items: List<FoodEntry>, onOk: (FoodEntry) -> Unit, onEdit: (FoodEntry) -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp).heightIn(max = 640.dp)) {
            Text("Kurzer Blick auf heute", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
            Text("Diese Werte hat die KI geschätzt. Passt es, tipp ✓. Sonst antippen und ändern.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items.forEach { f ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .clickable { onEdit(f) }.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(f.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${de.healthbuddy.app.HealthConnectManager.mealName(f.mealType)} · ${f.kcal.roundToInt()} kcal",
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Box(
                            Modifier.size(44.dp).clip(CircleShape).background(Color(0xFF2E7D4F)).clickable(onClickLabel = "Passt") { onOk(f) },
                            contentAlignment = Alignment.Center,
                        ) { Text("✓", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Später") }
        }
    }
}
