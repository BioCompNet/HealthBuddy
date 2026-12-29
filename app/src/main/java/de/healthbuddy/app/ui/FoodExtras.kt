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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.healthbuddy.app.coach.MenuDish
import de.healthbuddy.app.coach.MenuResult
import de.healthbuddy.app.food.FoodTemplate
import de.healthbuddy.app.food.Recipe
import de.healthbuddy.app.food.RecipeItem
import de.healthbuddy.app.food.Recipes
import de.healthbuddy.app.food.Suggestion
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

private val Ink = Color(0xFF2E2850)
private val Soft = Color(0xFF6E6890)

private fun k(v: Double) = String.format(Locale.GERMANY, "%,.0f kcal", v)
private fun p(v: Double) = String.format(Locale.GERMANY, "%.0f g Eiweiß", v)

/** Kopf eines Dialogs in einem Farbverlauf. */
@Composable
internal fun SheetHead(emoji: String, title: String, subtitle: String, from: Color, to: Color, onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(from, to))).padding(start = 18.dp, end = 6.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(50.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f)), contentAlignment = Alignment.Center) { Text(emoji, fontSize = 26.sp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text(subtitle, fontSize = 12.5.sp, color = Color.White.copy(alpha = 0.92f))
        }
        Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClickLabel = "Schließen", onClick = onClose), contentAlignment = Alignment.Center) {
            Text("✕", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun SheetSurface(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.heightIn(max = 740.dp).verticalScroll(rememberScrollState())) { content() }
    }
}

@Composable
internal fun SheetDialog(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.padding(horizontal = 14.dp)) { content() }
    }
}

/** Eine Zeile mit Emoji, Name, Werten und rundem Plus. */
@Composable
internal fun AddRow(emoji: String, title: String, sub: String, badge: String? = null, badgeColor: Color = Color(0xFF2EB67D), tint: Color = Color(0xFFF7F6FB), onTap: (() -> Unit)? = null, onAdd: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(18.dp)).background(tint)
            .then(if (onTap != null) Modifier.clickable(onClick = onTap) else Modifier)
            .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { Text(emoji, fontSize = 20.sp) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
            Text(sub, fontSize = 11.5.sp, color = Soft, maxLines = 2)
        }
        badge?.let {
            Text(it, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = badgeColor,
                modifier = Modifier.padding(horizontal = 4.dp).clip(RoundedCornerShape(10.dp)).background(badgeColor.copy(alpha = 0.13f)).padding(horizontal = 7.dp, vertical = 3.dp))
        }
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFFFF8A70), Color(0xFFFFB38A))))
                .clickable(onClickLabel = "$title eintragen", onClick = onAdd),
            contentAlignment = Alignment.Center,
        ) { Text("+", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold) }
    }
}

// ============ 6) Was esse ich noch? ============

/** Kurzer Hinweis auf der Startseite (ab 16 Uhr, wenn noch Platz ist). */
@Composable
internal fun SuggestBanner(kcalLeft: Double, proteinLeft: Double, simple: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Brush.horizontalGradient(listOf(Color(0xFFFFF0E6), Color(0xFFFFF7DE))))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("🍽️", fontSize = 18.sp)
        Spacer(Modifier.width(10.dp))
        Text(
            if (simple) "Was passt heute noch? Ideen ansehen"
            else String.format(Locale.GERMANY, "Noch %,.0f kcal", kcalLeft) + (if (proteinLeft >= 10) String.format(Locale.GERMANY, " · %.0f g Eiweiß offen", proteinLeft) else "") + " · Ideen",
            fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = Color(0xFF8A3B12), modifier = Modifier.weight(1f),
        )
        Text("›", fontSize = 20.sp, color = Color(0xFF8A3B12))
    }
}

@Composable
internal fun SuggestCard(
    kcalLeft: Double, proteinLeft: Double, gain: Boolean,
    local: List<Suggestion>, ai: List<Suggestion>, aiBusy: Boolean, aiError: String?,
    onAdd: (FoodTemplate) -> Unit, onPick: (FoodTemplate) -> Unit, onAskAi: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier, onFridge: (() -> Unit)? = null,
) {
    SheetSurface(modifier) {
        SheetHead(
            "🍽️", "Was esse ich noch?",
            if (kcalLeft <= 50 && !gain) "Heute ist das Budget fast voll. Leichte Ideen:" else
                String.format(Locale.GERMANY, "%,.0f kcal %s · %.0f g Eiweiß fehlen", kcalLeft.coerceAtLeast(0.0), if (gain) "offen" else "frei", proteinLeft),
            Color(0xFFFF8A65), Color(0xFFFFB74D), onClose,
        )
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            onFridge?.let { FridgeButton(it) }
            val own = local.filter { it.from == "deine" }
            val ideas = local.filter { it.from != "deine" }
            if (own.isNotEmpty()) {
                SubHeader("Aus deinen Essen")
                own.forEach { s -> AddRow(s.emoji, s.template.name, "${k(s.template.kcal)} · ${p(s.template.proteinG)}", s.why.ifBlank { null }, onTap = { onPick(s.template) }) { onAdd(s.template) } }
            }
            if (ideas.isNotEmpty()) {
                SubHeader("Gute Ideen")
                ideas.forEach { s -> AddRow(s.emoji, s.template.name, "${k(s.template.kcal)} · ${p(s.template.proteinG)}", s.why.ifBlank { null }, onTap = { onPick(s.template) }) { onAdd(s.template) } }
            }
            if (local.isEmpty() && ai.isEmpty()) Text("Für den Rest passt am besten etwas Kleines: Gemüse, Obst, Tee.", color = Soft, fontSize = 13.sp)
            if (ai.isNotEmpty()) {
                SubHeader("✨ Ideen der KI")
                ai.forEach { s -> AddRow(s.emoji, s.template.name, "${k(s.template.kcal)} · ${p(s.template.proteinG)}" + (if (s.why.isNotBlank()) " · ${s.why}" else ""), tint = Color(0xFFF3EEFF), onTap = { onPick(s.template) }) { onAdd(s.template) } }
            }
            aiError?.let { Text(it, color = Color(0xFFB7791F), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onAskAi, enabled = !aiBusy, modifier = Modifier.fillMaxWidth()) {
                if (aiBusy) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Spacer(Modifier.width(8.dp)); Text("KI denkt nach …") }
                else Text(if (ai.isEmpty()) "✨ Passende Gerichte von der KI" else "✨ Neue KI-Ideen")
            }
            Text("Antippen: Menge ändern · ＋ trägt sofort ein", fontSize = 11.5.sp, color = Soft, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        }
    }
}

@Composable
internal fun SuggestDialog(
    kcalLeft: Double, proteinLeft: Double, gain: Boolean,
    local: List<Suggestion>, ai: List<Suggestion>, aiBusy: Boolean, aiError: String?,
    onAdd: (FoodTemplate) -> Unit, onPick: (FoodTemplate) -> Unit, onAskAi: () -> Unit, onClose: () -> Unit, onFridge: () -> Unit,
) = SheetDialog(onClose) { SuggestCard(kcalLeft, proteinLeft, gain, local, ai, aiBusy, aiError, onAdd, onPick, onAskAi, onClose, onFridge = onFridge) }

@Composable
private fun SubHeader(t: String) = Text(t, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Ink, modifier = Modifier.padding(top = 10.dp, bottom = 8.dp))

// ============ 4) Speisekarte ============

private fun fitLook(fit: Int) = when (fit) {
    2 -> Triple("passt gut", Color(0xFF2EB67D), Color(0xFFEAF8F1))
    1 -> Triple("geht", Color(0xFFD08A00), Color(0xFFFFF6E0))
    else -> Triple("lieber selten", Color(0xFF8A84A3), Color(0xFFF3F2F7))
}

@Composable
internal fun MenuCard(r: MenuResult, gain: Boolean, onPick: (MenuDish) -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    SheetSurface(modifier) {
        SheetHead(
            "📋", "Speisekarte",
            String.format(Locale.GERMANY, "Noch %,d kcal %s · %d g Eiweiß fehlen", r.kcalLeft, if (gain) "offen" else "frei", r.proteinLeft),
            Color(0xFF7F53AC), Color(0xFF647DEE), onClose,
        )
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            r.dishes.forEach { d ->
                val (label, color, bg) = fitLook(d.fit)
                Column(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(18.dp)).background(bg)
                        .clickable(onClickLabel = "${d.name} eintragen") { onPick(d) }.padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                        Spacer(Modifier.width(8.dp))
                        Text(d.name, fontWeight = FontWeight.Bold, color = Ink, fontSize = 14.5.sp, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = color)
                    }
                    Text("≈ ${k(d.kcal)} · ${p(d.proteinG)}", fontSize = 12.sp, color = Soft, modifier = Modifier.padding(start = 18.dp, top = 2.dp))
                    if (d.tip.isNotBlank()) Text("💡 ${d.tip}", fontSize = 12.sp, color = Ink, modifier = Modifier.padding(start = 18.dp, top = 2.dp))
                }
            }
            Text(
                "Schätzung für eine übliche Restaurant-Portion (${r.source}" + (if (r.costUsd > 0) String.format(Locale.US, ", %.4f $", r.costUsd) else "") + "). Antippen trägt das Gericht ein, du kannst die Menge noch ändern.",
                fontSize = 11.5.sp, color = Soft, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            )
        }
    }
}

@Composable
internal fun MenuDialog(r: MenuResult, gain: Boolean, onPick: (MenuDish) -> Unit, onClose: () -> Unit) =
    SheetDialog(onClose) { MenuCard(r, gain, onPick, onClose) }

// ============ 5) Rezepte ============

/** Liste der eigenen Rezepte mit Portionswahl. */
@Composable
internal fun RecipesCard(
    recipes: List<Recipe>, onAdd: (Recipe, Double) -> Unit, onEdit: (Recipe) -> Unit, onNew: () -> Unit, onClose: () -> Unit,
    modifier: Modifier = Modifier, initialOpen: Long? = null, onPhoto: () -> Unit = {}, onGallery: () -> Unit = {},
) {
    var open by remember { mutableStateOf(initialOpen) }
    SheetSurface(modifier) {
        SheetHead("📖", "Meine Rezepte", "Einmal aufnehmen, dann nur noch Portionen", Color(0xFF43A047), Color(0xFF9CCC65), onClose)
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            RecipeButton("📷 Rezept fotografieren", onClick = onPhoto)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RecipeSideButton("🖼️ Aus Galerie", Modifier.weight(1f), onGallery)
                RecipeSideButton("✍️ Eintippen", Modifier.weight(1f), onNew)
            }
            Text(
                "Kochbuch, Zeitschrift oder handgeschrieben. " + if (recipes.isEmpty()) "Danach reicht „eine Portion Chili“ per Sprache oder ein Tipp hier." else "",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.5.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            )
            recipes.forEach { r ->
                val isOpen = open == r.id
                Column(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFFF1F8EC))) {
                    Row(
                        Modifier.fillMaxWidth().clickable { open = if (isOpen) null else r.id }.padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { Text(r.emoji, fontSize = 20.sp) }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(r.name, fontWeight = FontWeight.Bold, color = Ink)
                            Text("1 Portion: ${k(r.kcalPerPortion)} · ${p(r.proteinPerPortion)} · ${r.items.size} Zutaten", fontSize = 11.5.sp, color = Soft)
                        }
                        TextButton(onClick = { onEdit(r) }) { Text("Ändern", fontSize = 12.sp) }
                    }
                    if (isOpen) {
                        Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0.5, 1.0, 1.5, 2.0).forEach { n ->
                                Column(
                                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(Color(0xFF43A047), Color(0xFF7CB342))))
                                        .clickable(onClickLabel = "${Recipes.portionText(n)} eintragen") { onAdd(r, n) }.padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(Recipes.portionText(n).substringBefore(" "), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                                    Text("${(r.kcalPerPortion * n).roundToInt()} kcal", color = Color.White.copy(alpha = 0.92f), fontSize = 10.5.sp)
                                }
                            }
                        }
                    }
                }
            }
            if (recipes.isNotEmpty()) Text("Antippen: Portion wählen · per Sprache: „eine Portion ${recipes.first().name}“", fontSize = 11.5.sp, color = Soft, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        }
    }
}

@Composable
internal fun RecipesDialog(recipes: List<Recipe>, onAdd: (Recipe, Double) -> Unit, onEdit: (Recipe) -> Unit, onNew: () -> Unit, onClose: () -> Unit, onPhoto: () -> Unit, onGallery: () -> Unit) =
    SheetDialog(onClose) { RecipesCard(recipes, onAdd, onEdit, onNew, onClose, onPhoto = onPhoto, onGallery = onGallery) }

/** Rezept anlegen oder ändern: Name, Portionen, Zutaten als Text, KI rechnet. */
@Composable
internal fun RecipeEditorCard(
    initial: Recipe?,
    calc: suspend (String) -> List<RecipeItem>,
    onSave: (Recipe) -> Unit,
    onDelete: ((Recipe) -> Unit)?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var portions by remember { mutableDoubleStateOf(initial?.portions ?: 4.0) }
    var text by remember { mutableStateOf(initial?.items?.joinToString(", ") { if (it.grams >= 1) "${it.grams.roundToInt()} g ${it.name}" else it.name } ?: "") }
    var items by remember { mutableStateOf(initial?.items ?: emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var calcedFor by remember { mutableStateOf(if (initial != null) text else "") }
    val scope = rememberCoroutineScope()
    SheetSurface(modifier) {
        SheetHead("📝", if (initial == null) "Neues Rezept" else "Rezept ändern", "Zutaten für den ganzen Topf", Color(0xFF43A047), Color(0xFF9CCC65), onClose)
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Name, z. B. Chili con Carne") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Reicht für", color = Ink, modifier = Modifier.weight(1f))
                RoundButton("−") { portions = (portions - 1).coerceAtLeast(1.0) }
                Text("${portions.roundToInt()} Portionen", fontWeight = FontWeight.Bold, color = Ink, modifier = Modifier.padding(horizontal = 10.dp))
                RoundButton("+") { portions = (portions + 1).coerceAtMost(de.healthbuddy.app.food.RecipeScan.MAX_PORTIONS) }
            }
            OutlinedTextField(
                text, { text = it }, label = { Text("Zutaten mit Mengen") },
                placeholder = { Text("500 g Rinderhack, 1 Dose Kidneybohnen, 1 Dose Mais, 400 g passierte Tomaten, 2 Zwiebeln, 1 EL Öl") },
                minLines = 3, maxLines = 6, modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            )
            OutlinedButton(
                onClick = {
                    busy = true; err = null
                    val submitted = text
                    scope.launch {
                        try { items = calc(submitted); calcedFor = submitted; if (items.isEmpty()) err = "Keine Zutaten erkannt." }
                        catch (e: Exception) { err = e.message ?: e.toString() }
                        finally { busy = false }
                    }
                },
                enabled = text.isNotBlank() && !busy, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                if (busy) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Spacer(Modifier.width(8.dp)); Text("Ich rechne …") }
                else Text(if (items.isEmpty()) "🧮 Nährwerte berechnen" else "🧮 Neu berechnen")
            }
            err?.let { Text(it, color = Color(0xFFB7791F), fontSize = 12.sp) }
            if (items.isNotEmpty()) {
                Column(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFFF7F6FB)).padding(12.dp)) {
                    items.forEach { i ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                            Text((if (i.grams >= 1) "${i.grams.roundToInt()} g " else "") + i.name, fontSize = 12.5.sp, color = Ink, modifier = Modifier.weight(1f))
                            Text("${i.kcal.roundToInt()} kcal", fontSize = 12.5.sp, color = Soft)
                        }
                    }
                    val r = Recipe(0, name, portions, items)
                    Spacer(Modifier.height(6.dp))
                    Text("Ganzer Topf: ${k(r.kcal)} · ${p(r.proteinG)}", fontSize = 12.5.sp, color = Soft)
                    Text("1 Portion: ${k(r.kcalPerPortion)} · ${p(r.proteinPerPortion)}", fontWeight = FontWeight.ExtraBold, color = Color(0xFF2E7D32), fontSize = 16.sp)
                }
                if (calcedFor != text) Text("Zutaten geändert: bitte neu berechnen.", color = Color(0xFFB7791F), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (initial != null && onDelete != null) OutlinedButton(onClick = { onDelete(initial) }, modifier = Modifier.weight(1f)) { Text("Löschen") }
                Button(
                    onClick = { onSave(Recipe(initial?.id ?: System.currentTimeMillis(), name.trim(), portions, items, Recipes.emojiFor(name))) },
                    enabled = name.isNotBlank() && items.isNotEmpty() && calcedFor == text && !busy, modifier = Modifier.weight(1f),
                ) { Text("Speichern") }
            }
        }
    }
}

@Composable
internal fun RecipeEditorDialog(initial: Recipe?, calc: suspend (String) -> List<RecipeItem>, onSave: (Recipe) -> Unit, onDelete: ((Recipe) -> Unit)?, onClose: () -> Unit) =
    SheetDialog(onClose) { RecipeEditorCard(initial, calc, onSave, onDelete, onClose) }

@Composable
private fun RoundButton(t: String, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0xFFE8F5E1)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(t, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32))
    }
}
