package de.healthbuddy.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val PageInk = Color(0xFF2E2850)
internal val PageSoft = Color(0xFF6E6890)
internal val PageBg = Color(0xFFF7F5FB)

/** Kopf mit Farbverlauf, Zurück-Pfeil, Titel und Untertitel; darunter der Inhalt. */
@Composable
internal fun PageHeader(
    title: String, subtitle: String?, from: Color, to: Color, onBack: () -> Unit,
    trailing: @Composable (() -> Unit)? = null,
    hero: @Composable (ColumnScope.() -> Unit)? = null,
) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
            .background(Brush.verticalGradient(listOf(from, to)))
            // die Uhrzeit des Handys nicht überdecken
            .statusBarsPadding().padding(bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück", tint = Color.White) }
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.weight(1f))
            trailing?.invoke()
        }
        subtitle?.let { Text(it, color = Color.White.copy(alpha = 0.88f), fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp)) }
        hero?.invoke(this)
    }
}

/** Ganze Seite: Kopf und scrollbarer Inhalt mit weißen Karten. */
@Composable
internal fun FeaturePage(
    title: String, subtitle: String?, from: Color, to: Color, onBack: () -> Unit,
    trailing: @Composable (() -> Unit)? = null,
    hero: @Composable (ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().background(PageBg).verticalScroll(rememberScrollState())) {
        PageHeader(title, subtitle, from, to, onBack, trailing, hero)
        Column(Modifier.padding(horizontal = 14.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            content()
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** Weiße Karte mit Titel. */
@Composable
internal fun PageCard(title: String? = null, emoji: String? = null, tint: Color = Color.White, onClick: (() -> Unit)? = null, onClickLabel: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(tint)
            .then(if (onClick != null) Modifier.clickable(onClickLabel = onClickLabel, onClick = onClick) else Modifier).padding(16.dp),
    ) {
        if (title != null) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
            emoji?.let { Text(it, fontSize = 18.sp, modifier = Modifier.padding(end = 8.dp)) }
            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = PageInk)
        }
        content()
    }
}
