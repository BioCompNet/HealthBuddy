package de.healthbuddy.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.HealthConnectManager
import de.healthbuddy.app.food.AmountEdit
import de.healthbuddy.app.food.Basket
import de.healthbuddy.app.food.Dish
import de.healthbuddy.app.food.Dishes
import de.healthbuddy.app.food.FoodTemplate
import de.healthbuddy.app.food.Portions
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val Ink = Color(0xFF2E2850)
private val Soft = Color(0xFF6E6890)
private val RowBg = Color(0xFFF7F6FB)
private val Go = Brush.linearGradient(listOf(Palette.Food, Color(0xFFFFB38A)))
private val hm = DateTimeFormatter.ofPattern("HH:mm")

internal fun dishEmoji(name: String, fallback: String): String =
    Portions.unitsFor(AmountEdit.split(name).base).firstOrNull()?.emoji?.takeIf { it.isNotBlank() } ?: fallback

/** Farbiger Kopf wie beim Eintragen. */
@Composable
internal fun MealHead(look: MealLook, icon: String, title: String, sub: String, onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(look.from, look.to)))
            .padding(start = 18.dp, end = 6.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(50.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.32f)), contentAlignment = Alignment.Center) { Text(icon, fontSize = 26.sp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text(sub, fontSize = 12.5.sp, color = Color.White.copy(alpha = 0.92f))
        }
        Box(
            Modifier.size(48.dp).clip(CircleShape).clickable(onClickLabel = "Schließen", onClick = onClose),
            contentAlignment = Alignment.Center,
        ) { Text("✕", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
    }
}

/** Leiste unten: was schon gesammelt ist, und weiter zur Prüfseite. */
@Composable
internal fun BasketBar(basket: Basket, onNext: () -> Unit) {
    if (basket.isEmpty) return
    Row(
        Modifier.fillMaxWidth().background(Color(0xFFFFF1E8)).clickable(onClickLabel = "Gesammeltes prüfen", onClick = onNext)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("${basket.countText} · ${basket.kcal.roundToInt()} kcal", fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp, color = Ink)
            Text("noch nicht eingetragen", fontSize = 12.sp, color = Soft)
        }
        Box(
            Modifier.heightIn(min = 46.dp).clip(RoundedCornerShape(16.dp)).background(Go).padding(horizontal = 20.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) { Text("Weiter", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp) }
    }
}

/** Hinweis auf der Startseite, solange Gesammeltes noch nicht eingetragen ist. */
@Composable
internal fun BasketBanner(basket: Basket, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFFFFE9DC)).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("🧺", fontSize = 18.sp)
        Spacer(Modifier.width(10.dp))
        Text(
            "${basket.countText} gesammelt, noch nicht eingetragen", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp,
            color = Color(0xFF8A3E1B), modifier = Modifier.weight(1f),
        )
        Text("›", fontSize = 20.sp, color = Color(0xFF8A3E1B))
    }
}

/** Prüfseite: alles Gesammelte ansehen, ändern und auf einmal eintragen. */
@Composable
internal fun BasketCard(
    basket: Basket,
    onEdit: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onMore: () -> Unit,
    onWhen: (Int, Instant) -> Unit,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
    onClose: () -> Unit,
) {
    val look = mealLook(basket.meal)
    val at = Instant.ofEpochMilli(basket.at).atZone(ZoneId.systemDefault())
    val today = LocalDate.now()
    val day = at.toLocalDate()
    var whenOpen by remember { mutableStateOf(false) }
    var past by remember { mutableStateOf(day.isBefore(today)) }
    var time by remember { mutableStateOf(at.format(hm)) }
    val pastLabel = if (day.isBefore(today.minusDays(1))) "${day.dayOfMonth}.${day.monthValue}." else "Gestern"
    val timeOk = !whenOpen || parseTime(time) != null
    fun moved(meal: Int, yesterday: Boolean, text: String) {
        past = yesterday
        time = text
        val t = parseTime(text) ?: return
        val instant = if (yesterday && day.isBefore(today)) day.atTime(t).atZone(ZoneId.systemDefault()).toInstant() else mealInstant(yesterday, t, today)
        onWhen(meal, instant)
    }
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.heightIn(max = 720.dp)) {
            MealHead(look, look.icon, "Passt alles so?", "Erst der Knopf unten trägt es ein.", onClose)
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 14.dp)) {
                basket.items.forEachIndexed { i, b ->
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(18.dp)).background(RowBg)
                            .clickable(onClickLabel = "Menge ändern") { onEdit(i) }.padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(look.soft), contentAlignment = Alignment.Center) { Text(dishEmoji(b.food.name, look.icon), fontSize = 20.sp) }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(b.food.name, fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${b.food.kcal.roundToInt()} kcal" + if (b.food.proteinG >= 1) " · ${b.food.proteinG.roundToInt()} g Eiweiß" else "",
                                fontSize = 11.5.sp, color = Soft,
                            )
                        }
                        Box(
                            Modifier.size(48.dp).clip(CircleShape).clickable(onClickLabel = "${b.food.name} herausnehmen") { onRemove(i) },
                            contentAlignment = Alignment.Center,
                        ) { Text("✕", fontSize = 15.sp, color = Soft) }
                    }
                }
                Box(
                    Modifier.fillMaxWidth().padding(top = 2.dp).heightIn(min = 48.dp).clip(RoundedCornerShape(17.dp))
                        .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(17.dp)).clickable(onClick = onMore),
                    contentAlignment = Alignment.Center,
                ) { Text("＋ Noch etwas dazu", fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                if (whenOpen) MealTimePicker(
                    basket.meal, { moved(it, past, time) }, past, { moved(basket.meal, it, time) }, time, { moved(basket.meal, past, it) }, pastLabel,
                ) else Row(
                    Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(12.dp))
                        .clickable(onClickLabel = "Mahlzeit und Zeit ändern") { whenOpen = true }.heightIn(min = 44.dp).padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${look.icon} ${HealthConnectManager.mealName(basket.meal)} · ${if (day.isBefore(today)) pastLabel else "Heute"} · ${at.format(hm)}",
                        fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, modifier = Modifier.weight(1f),
                    )
                    Text("Ändern", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                }
            }
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp)) {
                if (basket.proteinG >= 1) Text(
                    "Zusammen ${basket.proteinG.roundToInt()} g Eiweiß", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                )
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(RoundedCornerShape(18.dp))
                        .background(if (timeOk) Go else Brush.linearGradient(listOf(Color(0xFFC9CDD6), Color(0xFFC9CDD6))))
                        .clickable(enabled = timeOk, onClick = onSave),
                    contentAlignment = Alignment.Center,
                ) { Text("${if (basket.items.size == 1) "Eintragen" else "Alles eintragen"} · ${basket.kcal.roundToInt()} kcal", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp) }
                TextButton(onClick = onDiscard, modifier = Modifier.align(Alignment.End)) { Text("Verwerfen") }
            }
        }
    }
}

/** Alle gemerkten Gerichte auf einer eigenen Seite: suchen, sortieren, aufräumen. */
@Composable
internal fun DishesCard(
    mealType: Int,
    dishes: List<Dish>,
    favorites: List<FoodTemplate>,
    basket: Basket,
    onPick: (FoodTemplate) -> Unit,
    onAdd: (FoodTemplate) -> Unit,
    onToggleFavorite: (FoodTemplate) -> Unit,
    onForget: (FoodTemplate) -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    val look = mealLook(mealType)
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf(Dishes.Sort.OFTEN) }
    var tidy by remember { mutableStateOf(false) }
    val stars = favorites.map { it.key }.toSet()
    val shown = remember(dishes, query, sort) { Dishes.find(dishes, query, sort) }
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.heightIn(max = 720.dp)) {
            MealHead(look, "🍽️", "Meine Gerichte", "${Dishes.visible(dishes).size} gemerkt, ohne Ablaufdatum", onClose)
            Column(Modifier.padding(horizontal = 16.dp).padding(top = 10.dp)) {
                OutlinedTextField(
                    query, { query = it }, placeholder = { Text("🔍 Suchen") }, singleLine = true,
                    shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Dishes.Sort.entries.forEach { s -> Pill(s.label, selected = sort == s, color = Palette.Food) { sort = s } }
                }
            }
            LazyColumn(Modifier.weight(1f, fill = false).padding(horizontal = 16.dp)) {
                items(shown, key = { it.key }) { d ->
                    if (tidy) TidyRow(d, look) { onForget(d.food) }
                    else TemplateRow(d.food, d.key in stars, look, onPick, onAdd, onToggleFavorite, picked = d.key in basket.keys, note = Dishes.ago(d.last))
                }
                item {
                    if (shown.isEmpty()) Text(
                        if (query.isBlank()) "Alles, was du einträgst, erscheint hier." else "Nichts gefunden.",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(16.dp),
                    ) else TextButton(onClick = { tidy = !tidy }, modifier = Modifier.fillMaxWidth()) { Text(if (tidy) "Fertig" else "Liste aufräumen") }
                }
            }
            BasketBar(basket, onNext)
        }
    }
}

@Composable
private fun TidyRow(d: Dish, look: MealLook, onForget: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(18.dp)).background(RowBg).padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(dishEmoji(d.food.name, look.icon), fontSize = 20.sp)
        Text(d.food.name, fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
        TextButton(onClick = onForget) { Text("Entfernen", color = Color(0xFFB3412E)) }
    }
}
