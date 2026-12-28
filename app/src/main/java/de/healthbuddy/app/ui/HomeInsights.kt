package de.healthbuddy.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Eine kleine Kachel der Startseiten-Übersicht; Antippen öffnet die eigene Seite. */
internal data class Insight(
    val emoji: String, val value: String, val label: String, val tint: Color,
    val alert: Color? = null, val onClick: (() -> Unit)? = null, val onPlus: (() -> Unit)? = null,
)

/**
 * Zarte, aber deckende Kachelfarbe. Halb durchsichtig schiene im Dunkelmodus der Hintergrund durch,
 * und die dunkle Schrift wäre nicht mehr lesbar. „Mitternacht“ hat helle Schrift, also dunkler Grund.
 */
internal fun tileTint(color: Color, alpha: Float): Color =
    color.copy(alpha = alpha).compositeOver(if (AppTheme.choice == ThemeChoice.NIGHT) Color(0xFF0B0C1A) else Color.White)

private val Ink: Color get() = AppTheme.colors.ink
private val Soft: Color get() = AppTheme.colors.muted

@Composable
private fun InsightTile(i: Insight, modifier: Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(18.dp)).background(i.tint)
            .then(if (i.alert != null) Modifier.border(2.dp, i.alert, RoundedCornerShape(18.dp)) else Modifier)
            .then(if (i.onClick != null) Modifier.clickable(onClick = i.onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 9.dp),
    ) {
        Column {
            Text(i.emoji, fontSize = 20.sp)
            Spacer(Modifier.height(2.dp))
            Text(i.value, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = i.alert ?: Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(i.label, fontSize = 11.sp, color = Soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (i.onPlus != null) Box(
            Modifier.align(Alignment.TopEnd).size(30.dp).clip(CircleShape).background(Color(0xFF2D9CDB)).clickable(onClick = i.onPlus),
            contentAlignment = Alignment.Center,
        ) { Text("+", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
        else if (i.alert != null) Box(Modifier.align(Alignment.TopEnd).size(10.dp).clip(CircleShape).background(i.alert))
    }
}

/** Variante A: eine Zeile, seitlich wischbar. */
@Composable
internal fun InsightStrip(items: List<Insight>) {
    Column {
        Text("Für dich heute", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Ink, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { InsightTile(it, Modifier.width(104.dp)) }
        }
    }
}

/** Variante B: festes Raster, 3 pro Reihe, alles auf einen Blick. */
@Composable
internal fun InsightGrid(items: List<Insight>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { InsightTile(it, Modifier.weight(1f)) }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
