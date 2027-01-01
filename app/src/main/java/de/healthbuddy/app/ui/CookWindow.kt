package de.healthbuddy.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.HealthConnectManager
import de.healthbuddy.app.MainViewModel
import de.healthbuddy.app.food.CookDraft
import de.healthbuddy.app.ui.design.CookBody
import de.healthbuddy.app.ui.design.CookButton
import de.healthbuddy.app.ui.design.CookView
import de.healthbuddy.app.ui.design.DesignText
import de.healthbuddy.app.ui.design.IconBox
import de.healthbuddy.app.ui.design.Skin
import de.healthbuddy.app.ui.design.T

/** Bestätigung für ein Rezept aus dem Kochbuch im bisherigen Design; die anderen haben eine eigene Seite. */
@Composable
internal fun CookWindow(vm: MainViewModel) {
    val h = vm.cook?.takeIf { AppTheme.design == AppDesign.CLASSIC } ?: return
    val free = if (h.day == java.time.LocalDate.now() && !vm.prefs.simpleMode) CookView(h).now.kcal?.let { vm.kcalLeft - it } else null
    SheetDialog(vm::closeCook) { CookCard(h, free, { vm.cook = it }, vm::saveCook, vm::closeCook) }
}

@Composable
internal fun CookCard(h: CookDraft, free: Double?, set: (CookDraft) -> Unit, save: () -> Unit, close: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val s = Skin(
        FontFamily.Default, false, c.surface, c.surfaceVariant, c.surfaceVariant, c.onSurface, c.onSurfaceVariant, c.primary, c.onPrimary,
        c.primary, c.primary, c.primary, c.primary, c.primary, c.primary, 22, 14,
    )
    val v = CookView(h)
    DesignText(s.font, s.ink) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(s.bg).padding(14.dp).heightIn(max = 760.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(HealthConnectManager.mealName(h.mealType), 22, s.ink, FontWeight.Bold, Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = "Andere Mahlzeit") { set(h.copy(mealType = h.mealType % 4 + 1)) }.padding(6.dp), lines = 1)
                IconBox(Icons.Rounded.Close, "Schließen", 44, 22, s.card, s.ink, 24, onClick = close)
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) { CookBody(s, v, free, wheel = false, set) }
            CookButton(s, v, save)
        }
    }
}
