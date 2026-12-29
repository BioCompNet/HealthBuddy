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
import androidx.compose.runtime.remember
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.TextAlign
import androidx.health.connect.client.records.MealType
import de.healthbuddy.app.food.Basket
import de.healthbuddy.app.FoodEntry
import de.healthbuddy.app.food.FoodTemplate
import de.healthbuddy.app.food.toTemplate
import kotlin.math.roundToInt

private val PickedGreen = Color(0xFF2EB67D)

/** Farben, Symbol und schnelle Vorschläge je Mahlzeit. */
internal data class MealLook(val icon: String, val from: Color, val to: Color, val soft: Color, val ink: Color, val quick: List<Pair<String, String>>)

internal fun mealLook(type: Int): MealLook = when (type) {
    MealType.MEAL_TYPE_BREAKFAST -> MealLook(
        "🥐", Color(0xFFFFA45B), Color(0xFFFFC77D), Color(0xFFFFF1E6), Color(0xFF7A3E12),
        listOf("🥖" to "Brötchen", "🥣" to "Müsli", "🥚" to "Ei", "🍞" to "Toast", "🥛" to "Joghurt", "🍌" to "Banane", "🥐" to "Croissant", "☕" to "Cappuccino"),
    )
    MealType.MEAL_TYPE_LUNCH -> MealLook(
        "🍝", Color(0xFFF06A86), Color(0xFFFF9E8A), Color(0xFFFDEEF0), Color(0xFF7A1F35),
        listOf("🍝" to "Nudeln", "🍚" to "Reis", "🥔" to "Kartoffeln", "🍗" to "Hähnchen", "🥗" to "Salat", "🍕" to "Pizza", "🍟" to "Pommes", "🥩" to "Schnitzel"),
    )
    MealType.MEAL_TYPE_DINNER -> MealLook(
        "🍲", Color(0xFF8C7BEA), Color(0xFFB79CF5), Color(0xFFEDEBFB), Color(0xFF3A2F7A),
        listOf("🍞" to "Brot", "🧀" to "Käse", "🥚" to "Ei", "🥗" to "Salat", "🍲" to "Gemüsesuppe", "🍗" to "Hähnchen", "🍝" to "Nudeln", "🍕" to "Pizza"),
    )
    else -> MealLook(
        "🍎", Color(0xFF3DBE9A), Color(0xFF7FD8B6), Color(0xFFEEF9F5), Color(0xFF1F5E45),
        listOf("🍎" to "Apfel", "🍌" to "Banane", "🥛" to "Joghurt", "🥜" to "Nüsse", "🍪" to "Keks", "🍫" to "Schokolade", "🧁" to "Muffin", "🥨" to "Brezel"),
    )
}

/** Schnell eintragen: nacheinander sammeln aus Vorschlägen, eigenen Gerichten, wie gestern, oder Sagen/Foto/Von Hand. */
@Composable
fun QuickAddDialog(
    mealType: Int,
    mealLabel: String,
    favorites: List<FoodTemplate>,
    /** Kurze Auswahl aus „Meine Gerichte“, Favoriten zuerst. */
    recent: List<FoodTemplate>,
    yesterday: List<FoodEntry>,
    onTemplate: (FoodTemplate) -> Unit,
    onPick: (FoodTemplate) -> Unit,
    onQuick: (String) -> Unit,
    onToggleFavorite: (FoodTemplate) -> Unit,
    onCopyYesterday: () -> Unit,
    onSpeak: () -> Unit,
    onPhoto: () -> Unit,
    onManual: () -> Unit,
    onDismiss: () -> Unit,
    onBarcode: (() -> Unit)? = null,
    onRecipes: (() -> Unit)? = null,
    onOwnFoods: (() -> Unit)? = null,
    onMenu: (() -> Unit)? = null,
    /** Gesammeltes, noch nicht eingetragen. */
    basket: Basket = Basket(),
    onNext: () -> Unit = {},
    /** Zahl aller gemerkten Gerichte und der Weg zu ihrer Seite. */
    dishCount: Int = 0,
    onDishes: () -> Unit = {},
    /** Tag, für den eingetragen wird; ohne [onDay] keine Auswahl. */
    day: java.time.LocalDate = java.time.LocalDate.now(),
    onDay: ((java.time.LocalDate) -> Unit)? = null,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        QuickAddCard(
            mealType, mealLabel, favorites, recent, yesterday, onTemplate, onPick, onQuick, onToggleFavorite,
            onCopyYesterday, onSpeak, onPhoto, onManual, onDismiss, Modifier.padding(horizontal = 14.dp), onBarcode, onRecipes, onOwnFoods, onMenu,
            basket, onNext, dishCount, onDishes, day, onDay,
        )
    }
}

@Composable
internal fun QuickAddCard(
    mealType: Int,
    mealLabel: String,
    favorites: List<FoodTemplate>,
    /** Kurze Auswahl aus „Meine Gerichte“, Favoriten zuerst. */
    recent: List<FoodTemplate>,
    yesterday: List<FoodEntry>,
    onTemplate: (FoodTemplate) -> Unit,
    onPick: (FoodTemplate) -> Unit,
    onQuick: (String) -> Unit,
    onToggleFavorite: (FoodTemplate) -> Unit,
    onCopyYesterday: () -> Unit,
    onSpeak: () -> Unit,
    onPhoto: () -> Unit,
    onManual: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onBarcode: (() -> Unit)? = null,
    onRecipes: (() -> Unit)? = null,
    onOwnFoods: (() -> Unit)? = null,
    onMenu: (() -> Unit)? = null,
    /** Gesammeltes, noch nicht eingetragen. */
    basket: Basket = Basket(),
    onNext: () -> Unit = {},
    /** Zahl aller gemerkten Gerichte und der Weg zu ihrer Seite. */
    dishCount: Int = 0,
    onDishes: () -> Unit = {},
    /** Tag, für den eingetragen wird; ohne [onDay] keine Auswahl. */
    day: java.time.LocalDate = java.time.LocalDate.now(),
    onDay: ((java.time.LocalDate) -> Unit)? = null,
) {
    val look = mealLook(mealType)
    val favKeys = favorites.map { it.key }.toSet()
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.heightIn(max = 720.dp)) {
            // die Leiste mit dem Gesammelten bleibt unten stehen, nur der Rest scrollt
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            MealHead(look, look.icon, "$mealLabel eintragen", "Tippe alles an, was es gab.", onDismiss)
            Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                onDay?.let { DayPills(day, Palette.Food, Modifier.padding(bottom = 12.dp), onDay = it) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BigAction("🎙️", "Sagen", Brush.linearGradient(listOf(Color(0xFF4FC6B3), Color(0xFF86A8F0))), Modifier.weight(1f), onSpeak)
                    BigAction("📷", "Foto", Brush.linearGradient(listOf(Color(0xFFFFB38A), Color(0xFFFF8A70))), Modifier.weight(1f), onPhoto)
                    BigAction("✍️", "Von Hand", Brush.linearGradient(listOf(Color(0xFFB48CF0), Color(0xFF8E7BEF))), Modifier.weight(1f), onManual)
                    onBarcode?.let { BigAction("🏷️", "Barcode", Brush.linearGradient(listOf(Color(0xFF6CC48A), Color(0xFF3FA6A0))), Modifier.weight(1f), it) }
                }
                if (onRecipes != null || onOwnFoods != null || onMenu != null) {
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        onOwnFoods?.let { SmallAction("🥫", "Lebensmittel", Color(0xFFE3F5F0), Color(0xFF1F6F6A), Modifier.weight(1f), it) }
                        onRecipes?.let { SmallAction("📖", "Rezepte", Color(0xFFEAF6E4), Color(0xFF2E6B1F), Modifier.weight(1f), it) }
                        onMenu?.let { SmallAction("📋", "Speisekarte", Color(0xFFEEEAFB), Color(0xFF4B3A9C), Modifier.weight(1f), it) }
                    }
                }
                if (yesterday.isNotEmpty()) {
                    val kcal = yesterday.sumOf { it.kcal }.roundToInt()
                    Row(
                        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(18.dp))
                            .background(look.soft).clickable(onClick = onCopyYesterday).padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("🔁", fontSize = 18.sp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (day == java.time.LocalDate.now()) "Wie gestern" else "Wie am Tag davor", fontWeight = FontWeight.Bold, color = look.ink)
                            Text(yesterday.joinToString(", ") { it.name }, fontSize = 12.sp, color = look.ink.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text("$kcal kcal", fontWeight = FontWeight.Bold, color = look.ink)
                    }
                }
                Header("Schnell gewählt")
                look.quick.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (emoji, name) -> QuickTile(emoji, name, look, Modifier.weight(1f), picked = name.lowercase() in basket.keys) { onQuick(name) } }
                    }
                }
                if (recent.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { Header("🍽️ Meine Gerichte") }
                        if (dishCount > recent.size) Text(
                            "Alle $dishCount ansehen", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onDishes).padding(horizontal = 8.dp, vertical = 12.dp),
                        )
                    }
                    recent.forEach { TemplateRow(it, it.key in favKeys, look, onPick, onTemplate, onToggleFavorite, picked = it.key in basket.keys) }
                }
                Text(
                    if (recent.isEmpty()) "Hier erscheinen bald deine häufigsten Essen. Mit ☆ merkst du dir eins als Favorit."
                    else "Antippen: Menge ändern · ＋ legt es dazu · ☆ hält es oben",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp), textAlign = TextAlign.Center,
                )
            }
            }
            BasketBar(basket, onNext)
        }
    }
}

@Composable
private fun Header(t: String) =
    Text(t, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))

@Composable
private fun BigAction(icon: String, label: String, bg: Brush, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(bg).clickable(onClick = onClick).padding(vertical = 13.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(icon, fontSize = 24.sp)
        Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
private fun SmallAction(icon: String, label: String, bg: Color, ink: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(bg).clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(icon, fontSize = 18.sp)
        Text(label, color = ink, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1)
    }
}

@Composable
private fun QuickTile(emoji: String, name: String, look: MealLook, modifier: Modifier, picked: Boolean, onClick: () -> Unit) {
    Box(modifier) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(look.soft).clickable(onClickLabel = "$name eintragen", onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(emoji, fontSize = 26.sp)
        Text(name, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = look.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        // Eiweiß der üblichen Portion, wenn die Tabelle das Lebensmittel sicher kennt
        val g = remember(name) { de.healthbuddy.app.food.Protein.usualGrams(name) }
        val per = remember(name) { de.healthbuddy.app.ai.NutritionTable.lookup(name) ?: de.healthbuddy.app.ai.Bls.lookup(name)?.per100 }
        if (per != null && per.protein > 0) {
            ProteinPill(per.kcal * g / 100, per.protein * g / 100, Modifier.padding(top = 3.dp), dark = false, text = "${(per.protein * g / 100).roundToInt()} g")
        }
    }
    if (picked) Box(
        Modifier.align(Alignment.TopEnd).padding(3.dp).size(20.dp).clip(CircleShape).background(PickedGreen), contentAlignment = Alignment.Center,
    ) { Text("✓", color = Color.White, fontSize = 11.sp, lineHeight = 12.sp, fontWeight = FontWeight.ExtraBold) }
    }
}

@Composable
internal fun TemplateRow(
    t: FoodTemplate, fav: Boolean, look: MealLook,
    onPick: (FoodTemplate) -> Unit, onAdd: (FoodTemplate) -> Unit, onToggle: (FoodTemplate) -> Unit,
    /** Schon gesammelt: grünes Häkchen, noch ein Tipp nimmt es wieder heraus. */
    picked: Boolean = false, note: String? = null,
) {
    val emoji = dishEmoji(t.name)
    Row(
        Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFFF7F6FB))
            .clickable(onClickLabel = "Menge anpassen") { onPick(t) }.padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(look.soft), contentAlignment = Alignment.Center) { Text(emoji, fontSize = 20.sp) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(t.name, fontWeight = FontWeight.SemiBold, color = Color(0xFF2E2850), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (t.proteinG >= 1) ProteinPill(t.kcal, t.proteinG, Modifier.padding(end = 6.dp), dark = false, text = "${t.proteinG.roundToInt()} g")
                Text(
                    "${t.kcal.roundToInt()} kcal" + (note?.let { " · $it" } ?: if (t.count > 1) " · ${t.count}×" else ""),
                    fontSize = 11.5.sp, color = Color(0xFF6E6890), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(
            Modifier.size(44.dp).clip(CircleShape)
                .clickable(onClickLabel = if (fav) "Kein Favorit mehr" else "Als Favorit merken") { onToggle(t) },
            contentAlignment = Alignment.Center,
        ) { Text(if (fav) "★" else "☆", fontSize = 20.sp, color = if (fav) Color(0xFFF4B400) else Color(0xFFB3AEC4)) }
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(if (picked) Brush.linearGradient(listOf(PickedGreen, PickedGreen)) else Brush.linearGradient(listOf(look.from, look.to)))
                .clickable(onClickLabel = if (picked) "Wieder herausnehmen" else "Dazulegen") { onAdd(t) },
            contentAlignment = Alignment.Center,
        ) { Text(if (picked) "✓" else "+", color = Color.White, fontSize = if (picked) 18.sp else 22.sp, fontWeight = FontWeight.ExtraBold) }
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
