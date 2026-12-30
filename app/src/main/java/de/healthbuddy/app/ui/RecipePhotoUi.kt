package de.healthbuddy.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.HealthConnectManager
import de.healthbuddy.app.MainViewModel
import de.healthbuddy.app.food.Ingredient
import de.healthbuddy.app.food.Recipe
import de.healthbuddy.app.food.RecipeDraft
import de.healthbuddy.app.food.RecipeScan
import de.healthbuddy.app.food.Recipes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val Leaf = Color(0xFF43A047)
private val LeafLight = Color(0xFF9CCC65)
private val Pale = Color(0xFFF1F8EC)
private val Ink = Color(0xFF2E2850)
private val Soft = Color(0xFF6E6890)

private fun n0(v: Double) = String.format(Locale.GERMANY, "%,.0f", v)

@Composable
internal fun RecipeButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, food: Boolean = false, onClick: () -> Unit) = Box(
    modifier.fillMaxWidth().heightIn(min = 54.dp).clip(RoundedCornerShape(18.dp))
        .background(Brush.linearGradient(if (!enabled) listOf(Color(0xFF9096A3), Color(0xFF9096A3)) else if (food) listOf(Color(0xFFFF7043), Color(0xFFFF9E73)) else listOf(Leaf, Color(0xFF7CB342))))
        .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 12.dp),
    contentAlignment = Alignment.Center,
) { Text(text, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp, textAlign = TextAlign.Center) }

@Composable
internal fun RecipeSideButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) = Box(
    modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(18.dp))
        .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp),
    contentAlignment = Alignment.Center,
) { Text(text, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center) }

@Composable
private fun Hint(text: String, modifier: Modifier = Modifier) = Text(
    text, fontSize = 12.5.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = modifier.fillMaxWidth().padding(top = 9.dp),
)

@Composable
private fun Head(text: String) = Text(text, fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))

/** Alle Fenster vom Rezeptfoto bis zum Eintragen. */
@Composable
internal fun RecipePhotoFlow(vm: MainViewModel, meal: Int?, actions: ScreenActions, onEaten: () -> Unit) {
    if (vm.recipeReading) { RunningDialog("Ich lese das Rezept …"); return }
    val close = { vm.recipeShot = MainViewModel.RecipeShot.Idle }
    when (val s = vm.recipeShot) {
        MainViewModel.RecipeShot.Idle -> Unit
        is MainViewModel.RecipeShot.Check -> RecipeCheck(s, vm, actions, close)
        is MainViewModel.RecipeShot.Saved -> SheetDialog(close) {
            RecipeSavedCard(
                s.recipe, meal ?: HealthConnectManager.guessMealType(), vm.entryDay, collect = !vm.basket.isEmpty,
                onEat = { n, m, day -> vm.eatRecipe(s.recipe, n, m, day); onEaten() }, onClose = close,
            )
        }
        is MainViewModel.RecipeShot.Failed -> AlertDialog(
            onDismissRequest = { vm.recipeShot = s.before },
            title = { Text("Das hat nicht geklappt") }, text = { Text(s.message) },
            confirmButton = {
                if (s.retry != null) TextButton(onClick = { vm.recipeShot = s.before; s.retry.invoke() }) { Text("Trotzdem senden") }
                else TextButton(onClick = { vm.recipeShot = s.before; actions.recipeCamera() }) { Text("Nochmal fotografieren") }
            },
            dismissButton = { TextButton(onClick = { vm.recipeShot = s.before }) { Text("Abbrechen") } },
        )
    }
}

@Composable
private fun RecipeCheck(s: MainViewModel.RecipeShot.Check, vm: MainViewModel, actions: ScreenActions, close: () -> Unit) {
    var portions by remember { mutableStateOf(false) }
    var discard by remember { mutableStateOf(false) }
    // Danebentippen soll die gelesenen Zutaten nicht wegwerfen
    val leave: () -> Unit = { if (portions) portions = false else discard = true }
    SheetDialog(leave) {
        if (portions) RecipePortionsCard(s.draft, onSave = { n, f -> vm.saveRecipeDraft(s.draft, n, f) }, onBack = { portions = false }, onClose = { discard = true })
        else RecipeCheckCard(
            s.draft, s.photos, onChange = vm::changeRecipeDraft, find = vm::ingredientByHand,
            onNext = { portions = true }, onPage = actions.recipeCamera, onClose = { discard = true },
        )
    }
    if (discard) AlertDialog(
        onDismissRequest = { discard = false },
        title = { Text("Rezept verwerfen?") }, text = { Text("Es ist noch nicht gespeichert.") },
        confirmButton = { TextButton(onClick = { discard = false; close() }) { Text("Verwerfen") } },
        dismissButton = { TextButton(onClick = { discard = false }) { Text("Weitermachen") } },
    )
}

/** Schritt 1: gelesene Zutaten neben dem Foto prüfen. */
@Composable
internal fun RecipeCheckCard(
    draft: RecipeDraft, photos: List<Bitmap>, onChange: (RecipeDraft) -> Unit, find: suspend (String, Double) -> Ingredient?,
    onNext: () -> Unit, onPage: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier,
) {
    var zoom by remember { mutableStateOf<Bitmap?>(null) }
    // Stelle der Zutat, die gerade geändert wird; -1 = neue
    var edit by remember { mutableStateOf<Int?>(null) }
    val scheme = MaterialTheme.colorScheme
    fun put(i: Int, z: Ingredient) = onChange(draft.copy(items = draft.items.mapIndexed { j, x -> if (j == i) z else x }))
    SheetSurface(modifier) {
        SheetHead("🔎", "Stimmen die Zutaten?", if (draft.items.size == 1) "1 Zutat gelesen" else "${draft.items.size} Zutaten gelesen", Leaf, LeafLight, onClose)
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            if (photos.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                photos.forEachIndexed { n, p ->
                    Box(
                        Modifier.weight(1f).height(96.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFFDFE9EF))
                            .clickable(onClickLabel = "Foto größer ansehen") { zoom = p },
                    ) {
                        Image(remember(p) { p.asImageBitmap() }, "Foto vom Rezept, Seite ${n + 1}", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(34.dp).clip(CircleShape).background(Color(0xCC2E2850)), contentAlignment = Alignment.Center) { Text("🔍", fontSize = 15.sp) }
                    }
                }
            }
            OutlinedTextField(
                draft.name, { onChange(draft.copy(name = it)) }, label = { Text("Name des Rezepts") }, singleLine = true,
                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
            )
            val ask = RecipeScan.toAsk(draft)
            draft.items.forEachIndexed { i, z ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(onClickLabel = "${z.food.name} ändern") { edit = i }.padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(z.emoji, fontSize = 18.sp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        val g = "${z.food.grams.roundToInt()} "
                        Text(
                            buildAnnotatedString {
                                append(z.text)
                                if (z.food.grams >= 1 && !z.text.startsWith(g)) withStyle(SpanStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, color = scheme.onSurfaceVariant)) {
                                    append("  etwa $g${de.healthbuddy.app.food.Units.short(z.food.name)}")
                                }
                            },
                            fontWeight = FontWeight.Bold, fontSize = 14.5.sp, lineHeight = 19.sp, color = scheme.onSurface,
                        )
                        if (!z.sure) Text("unsicher gelesen, bitte prüfen", fontSize = 12.sp, lineHeight = 15.sp, color = warnColor(), fontWeight = FontWeight.SemiBold)
                    }
                    Text((if (z.known) "" else "≈ ") + n0(z.food.kcal) + " kcal", fontSize = 13.5.sp, color = scheme.onSurfaceVariant)
                }
                if (i in ask) AskAmount(z, { g -> put(i, z.withGrams(g, z.text)) }) { edit = i }
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
            }
            Row(Modifier.fillMaxWidth()) {
                TextButton(onClick = { edit = -1 }) { Text("＋ Zutat") }
                Spacer(Modifier.weight(1f))
                if (photos.size in 1..2) TextButton(onClick = onPage) { Text("📷 Nächste Seite") }
            }
            val ready = draft.name.isNotBlank() && draft.items.isNotEmpty()
            RecipeButton(if (draft.items.isEmpty()) "Bitte eine Zutat eintragen" else if (ready) "Weiter" else "Bitte noch den Namen eintragen", Modifier.padding(top = 2.dp), ready, onClick = onNext)
            Hint(if (draft.items.all { it.known }) "Antippen ändert Zutat oder Menge." else "Antippen ändert Zutat oder Menge. ≈ ist geschätzt.")
        }
    }
    zoom?.let { p -> PhotoZoom(p, "Foto vom Rezept") { zoom = null } }
    edit?.let { i ->
        IngredientDialog(
            draft.items.getOrNull(i), find,
            onDone = { z -> if (i < 0) onChange(draft.copy(items = draft.items + z)) else put(i, z); edit = null },
            onDelete = { onChange(draft.copy(items = draft.items.filterIndexed { j, _ -> j != i })); edit = null },
            onClose = { edit = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AskAmount(z: Ingredient, onGrams: (Double) -> Unit, onOther: () -> Unit) {
    val dark = Color(0xFF6B4700)
    Column(Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFFFFF0CF)).padding(10.dp)) {
        Text(if (z.food.grams <= 0 && z.text.first().isDigit()) "Wie viel wiegt das ungefähr?" else "Ohne Menge im Rezept. Wie viel nimmst du?", fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, color = dark)
        FlowRow(Modifier.padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val c = RecipeScan.choices(z)
            (c.map { (t, g) -> Triple(t, abs(g - z.food.grams) < 0.5) { onGrams(g) } } + Triple("Andere", c.none { abs(it.second - z.food.grams) < 0.5 } && z.food.grams > 0, onOther)).forEach { (t, on, tap) ->
                Box(Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(if (on) Color(0xFFA86A00) else Color.White).clickable(onClick = tap).padding(horizontal = 15.dp), contentAlignment = Alignment.Center) {
                    Text(t, color = if (on) Color.White else dark, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                }
            }
        }
    }
}

/** Zutat ändern oder ergänzen. Bei gleichem Namen wird nur umgerechnet, sonst neu gesucht. */
@Composable
private fun IngredientDialog(z: Ingredient?, find: suspend (String, Double) -> Ingredient?, onDone: (Ingredient) -> Unit, onDelete: () -> Unit, onClose: () -> Unit) {
    var name by remember { mutableStateOf(z?.food?.name.orEmpty()) }
    var grams by remember { mutableStateOf(z?.food?.grams?.takeIf { it > 0 }?.let { "${it.roundToInt()}" }.orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val g = grams.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.5..20_000.0 }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (z == null) "Zutat ergänzen" else "Zutat ändern") },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text("Zutat") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    grams, { grams = it }, label = { Text("Menge im ganzen Rezept") }, suffix = { Text(de.healthbuddy.app.food.Units.short(name)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                err?.let { Text(it, color = warnColor(), fontSize = 12.5.sp, modifier = Modifier.padding(top = 6.dp)) }
                if (z != null) TextButton(onClick = onDelete, enabled = !busy) { Text("Zutat entfernen") }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && g != null && !busy,
                onClick = {
                    val n = name.trim()
                    if (z != null && n == z.food.name && z.food.grams > 0 && z.food.kcal > 0) onDone(z.withGrams(g!!).copy(hasAmount = true))
                    else {
                        busy = true; err = null
                        scope.launch {
                            try {
                                val new = find(n, g!!)
                                if (new == null) err = "Dazu habe ich keine Werte gefunden."
                                else onDone(new.copy(emoji = dishEmoji(n)))
                            } catch (e: CancellationException) { throw e } catch (e: Exception) { err = e.message ?: e.toString() } finally { busy = false }
                        }
                    }
                },
            ) { Text(if (busy) "Ich suche …" else "Übernehmen") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Abbrechen") } },
    )
}

private val AMOUNTS = listOf("½×" to 0.5, "1×" to 1.0, "1½×" to 1.5, "2×" to 2.0, "3×" to 3.0)

/** Schritt 2: Wie viel wurde gemacht, und wie viele Portionen sind daraus geworden? */
@Composable
internal fun RecipePortionsCard(
    draft: RecipeDraft, onSave: (Double, Double) -> Unit, onBack: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier, startTimes: Double = 1.0, startPortions: Int? = null,
) {
    val base = draft.portions
    fun expected(f: Double) = base?.let { (it * f).roundToInt().coerceIn(1, RecipeScan.MAX_PORTIONS.toInt()) } ?: 0
    var times by remember { mutableDoubleStateOf(startTimes) }
    // ohne Angabe im Rezept keine Zahl vorgeben, die ungeprüft durchrutscht
    var n by remember { mutableIntStateOf(startPortions ?: expected(startTimes)) }
    // selbst eingestellte Portionen bleiben, wenn man danach die Menge ändert
    var chosen by remember { mutableStateOf(startPortions != null) }
    val made = remember(draft, times) { draft.times(times) }
    val r = made.recipe(n.coerceAtLeast(1).toDouble(), 0)
    val scheme = MaterialTheme.colorScheme
    SheetSurface(modifier) {
        SheetHead("🍽️", "Menge und Portionen", draft.name, Leaf, LeafLight, onClose)
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text("Wie viel hast du gemacht?", fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp, color = scheme.onSurface, modifier = Modifier.padding(bottom = 7.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AMOUNTS.forEach { (t, f) ->
                    val on = f == times
                    Box(
                        Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(15.dp)).background(if (on) Leaf else Pale)
                            .clickable(onClickLabel = "$t so viel wie im Rezept") { times = f; if (!chosen) n = expected(f) },
                        contentAlignment = Alignment.Center,
                    ) { Text(t, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = if (on) Color.White else Ink) }
                }
            }
            val how = when (times) { 0.5 -> "Halbe Menge"; 1.5 -> "Anderthalbfache Menge"; 2.0 -> "Doppelte Menge"; 3.0 -> "Dreifache Menge"; else -> "" }
            if (times != 1.0) Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = scheme.onSurface)) { append("$how: ") }
                    append(made.items.joinToString(", ") { it.text })
                },
                fontSize = 12.5.sp, lineHeight = 17.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, color = scheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(14.dp)).background(scheme.surfaceVariant.copy(alpha = 0.55f)).padding(horizontal = 11.dp, vertical = 8.dp),
            )
            Text("Wie viele Portionen sind es geworden?", fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp, color = scheme.onSurface, modifier = Modifier.padding(top = 12.dp, bottom = 7.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Pale).padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Step("−", "Eine Portion weniger") { n = (n - 1).coerceAtLeast(1); chosen = true }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (n == 0) "?" else "$n", fontSize = 38.sp, lineHeight = 42.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
                    Text(if (n == 1) "Portion" else "Portionen", fontSize = 13.sp, color = Soft, fontWeight = FontWeight.SemiBold)
                }
                Step("+", "Eine Portion mehr") { n = if (n == 0) 1 else (n + 1).coerceAtMost(RecipeScan.MAX_PORTIONS.toInt()); chosen = true }
            }
            if (n == 0) Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1, 2, 3, 4, 6).forEach { x -> RecipeSideButton("$x", Modifier.weight(1f)) { n = x; chosen = true } }
            }
            Hint(
                when {
                    base == null -> "Im Rezept steht keine Zahl. Wie viele Portionen werden es bei dir?"
                    n != expected(times) -> "Laut Rezept wären es ${expected(times)}, bei dir $n."
                    times != 1.0 -> "$how: aus ${base.roundToInt()} werden $n. Stell es um, wenn es bei dir mehr oder weniger waren."
                    draft.portionsText.isNotBlank() -> "Im Rezept steht „${draft.portionsText}“."
                    else -> "Die Zahl steht im Rezept."
                },
            )
            if (n > 0) {
                Text("Eine Portion", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = scheme.onSurface, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                Text("${n0(r.kcalPerPortion)} kcal", fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold, color = if (scheme.surface.red < 0.5f) LeafLight else Color(0xFF2E7D32), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Nutrients(r)
            }
            RecipeButton(if (n == 0) "Bitte Portionen wählen" else "In meine Rezepte speichern", Modifier.padding(top = 12.dp), enabled = n > 0) { onSave(n.toDouble(), times) }
            val guessed = draft.items.count { !it.known }
            Hint(if (guessed == 0) "Werte aus der Nährwerttabelle und von deinen Lebensmitteln." else if (guessed == 1) "1 Zutat ist geschätzt, der Rest kommt aus der Nährwerttabelle." else "$guessed von ${draft.items.size} Zutaten sind geschätzt.")
            TextButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Zurück zu den Zutaten") }
        }
    }
}

@Composable
private fun Step(t: String, label: String, onClick: () -> Unit) = Box(
    Modifier.size(50.dp).clip(RoundedCornerShape(16.dp)).background(Leaf).clickable(onClick = onClick).semantics { contentDescription = label }, contentAlignment = Alignment.Center,
) { Text(t, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold) }

/** Alle Nährwerte einer Portion; Zucker und Ballaststoffe nur, wenn sie für jede Zutat bekannt sind. */
@Composable
private fun Nutrients(r: Recipe) {
    val p = r.portions
    val list = listOfNotNull(
        "🥚 Eiweiß" to "${n0(r.proteinG / p)} g", "🧈 Fett" to "${n0(r.fatG / p)} g", "🍞 Kohlenhydrate" to "${n0(r.carbsG / p)} g",
        r.sugarG?.let { "🍬 Zucker" to "${n0(it / p)} g" }, r.fiberG?.let { "🌾 Ballaststoffe" to "${n0(it / p)} g" }, "🍲 Alles" to "${n0(r.kcal)} kcal",
    )
    list.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            row.forEach { (t, v) ->
                // Name über dem Wert: nebeneinander fehlte „Kohlenhydrate“ bei großer Schrift
                Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)).padding(horizontal = 10.dp, vertical = 7.dp)) {
                    FitText(t, fontSize = 12.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurface)
                    FitText(v, fontSize = 14.sp, maxLines = 1, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

/** Schritt 3: gespeichert, auf Wunsch gleich eine Portion eintragen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecipeSavedCard(
    r: Recipe, startMeal: Int, startDay: LocalDate, collect: Boolean, onEat: (Double, Int, LocalDate) -> Unit, onClose: () -> Unit,
    modifier: Modifier = Modifier, today: LocalDate = LocalDate.now(),
) {
    var n by remember { mutableDoubleStateOf(1.0) }
    var meal by remember { mutableIntStateOf(startMeal) }
    var day by remember { mutableStateOf(startDay) }
    SheetSurface(modifier) {
        SheetHead("✅", "Rezept gespeichert", "${r.name} steht jetzt in „Meine Rezepte“", Leaf, LeafLight, onClose)
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                "🎙️ Ab jetzt reicht „eine Portion ${r.name}“, oder ein Tipp unter Rezepte.", fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, color = Color(0xFF1C6B46),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFFDDF4E8)).padding(horizontal = 12.dp, vertical = 10.dp),
            )
            Head("Gleich etwas davon eintragen?")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0.5, 1.0, 1.5, 2.0).forEach { x ->
                    val on = x == n
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(15.dp)).background(if (on) Leaf else Pale).clickable(onClickLabel = Recipes.portionText(x)) { n = x }.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(Recipes.portionText(x).substringBefore(" "), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = if (on) Color.White else Ink)
                        Text("${n0(r.kcalPerPortion * x)} kcal", fontSize = 11.sp, color = if (on) Color.White else Soft)
                    }
                }
            }
            // liegt schon Essen bereit, gelten dessen Tag und Mahlzeit
            if (!collect) {
                Head("Wann?")
                DayPills(day, Palette.Food, today = today) { day = it }
                FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1 to "Früh", 2 to "Mittag", 3 to "Abend", 4 to "Snack").forEach { (m, t) -> Pill(t, selected = m == meal, color = Palette.Food) { meal = m } }
                }
            }
            val kcal = "${n0(r.kcalPerPortion * n)} kcal"
            RecipeButton(if (collect) "Dazulegen · $kcal" else forDay(day, "Eintragen · $kcal", today), Modifier.padding(top = 14.dp), food = true) { onEat(n, meal, day) }
            RecipeSideButton("Nein, nur speichern", Modifier.fillMaxWidth().padding(top = 8.dp), onClose)
        }
    }
}
