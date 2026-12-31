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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.ai.NutritionTable
import de.healthbuddy.app.food.LabelScan
import de.healthbuddy.app.food.OwnFood
import de.healthbuddy.app.food.OwnFoods
import de.healthbuddy.app.food.Portions
import de.healthbuddy.app.food.Units
import java.util.Locale
import kotlin.math.roundToInt

private val Ink = Color(0xFF2E2850)
private val Soft = Color(0xFF6E6890)
private val Green = Color(0xFF3FA6A0)
private val GreenLight = Color(0xFF6CC48A)

/** Kurze Zahl mit höchstens einer Nachkommastelle und deutschem Komma: „9,4“, „78“. */
internal fun shortNumber(v: Double): String {
    val r = Math.round(v * 10) / 10.0
    return if (r % 1.0 == 0.0) r.toLong().toString() else String.format(Locale.GERMANY, "%.1f", r)
}

/** Eingetippte Packungswerte je 100 g. Nur die Kalorien sind Pflicht. */
data class LabelValues(
    val kcal: String = "", val protein: String = "", val fat: String = "", val carbs: String = "", val sugar: String = "",
) {
    val kcalOk get() = kcal.toNumber()?.let { it.isFinite() && it in 0.0..950.0 } == true
    val sugarOk: Boolean
        get() {
            val s = share(sugar) ?: return false
            // Zucker ist ein Teil der Kohlenhydrate
            return carbs.isBlank() || s <= (share(carbs) ?: return true) + 0.05
        }

    /** null, solange etwas fehlt oder nicht stimmen kann. */
    internal fun parsed(): NutritionTable.Per100? {
        if (!kcalOk || !sugarOk) return null
        return NutritionTable.Per100(
            kcal.toNumber() ?: return null, share(protein) ?: return null, share(carbs) ?: return null,
            share(fat) ?: return null, share(sugar) ?: return null,
        )
    }

    companion object {
        /** Gramm je 100 g: leer = 0, sonst 0..100. */
        fun share(t: String): Double? = parseGrams(t)?.takeIf { it <= 100.0 }

        fun show(v: Double) = shortNumber(v)

        internal fun of(p: NutritionTable.Per100): LabelValues {
            fun g(v: Double) = if (v > 0) shortNumber(v) else ""
            return LabelValues(shortNumber(p.kcal), g(p.protein), g(p.fat), g(p.carbs), g(p.sugar))
        }
    }
}

/** Fünf kompakte Felder für die Werte von der Packung. */
@Composable
internal fun LabelFields(
    v: LabelValues, onChange: (LabelValues) -> Unit, modifier: Modifier = Modifier,
    /** Auffälliger Wert, gelb hervorgehoben. */
    mark: LabelScan.Field? = null, hint: String = "Nur die Kalorien sind Pflicht",
) {
    val marked = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Color(0xFFFFF9EA), unfocusedContainerColor = Color(0xFFFFF9EA),
        focusedBorderColor = Color(0xFFE39A00), unfocusedBorderColor = Color(0xFFE39A00),
        focusedTextColor = Ink, unfocusedTextColor = Ink, focusedSuffixColor = Soft, unfocusedSuffixColor = Soft,
        focusedLabelColor = Color(0xFFB87700), unfocusedLabelColor = Color(0xFFB87700),
    )
    @Composable
    fun field(label: String, text: String, error: Boolean, unit: String, m: Modifier, f: LabelScan.Field?, set: (String) -> Unit) = OutlinedTextField(
        text, set, label = { FitText(label, maxLines = 1, fontSize = 12.sp) }, isError = error, suffix = { Text(unit, fontSize = 12.sp) },
        keyboardOptions = numberKeyboard, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = m,
        colors = if (f != null && f == mark) marked else OutlinedTextFieldDefaults.colors(),
    )
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            field("🔥 Kalorien", v.kcal, v.kcal.isNotBlank() && !v.kcalOk, "kcal", Modifier.weight(1f), LabelScan.Field.KCAL) { onChange(v.copy(kcal = it)) }
            field("🥚 Eiweiß", v.protein, LabelValues.share(v.protein) == null, "g", Modifier.weight(1f), LabelScan.Field.PROTEIN) { onChange(v.copy(protein = it)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            field("🧈 Fett", v.fat, LabelValues.share(v.fat) == null, "g", Modifier.weight(1f), LabelScan.Field.FAT) { onChange(v.copy(fat = it)) }
            field("🍞 Kohlenhydrate", v.carbs, LabelValues.share(v.carbs) == null, "g", Modifier.weight(1f), LabelScan.Field.CARBS) { onChange(v.copy(carbs = it)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            field("🍬 davon Zucker", v.sugar, !v.sugarOk, "g", Modifier.weight(1f), null) { onChange(v.copy(sugar = it)) }
            val (note, warn) = when {
                v.kcal.isNotBlank() && !v.kcalOk -> "Bitte die kcal nehmen, nicht die kJ" to true
                !v.sugarOk -> "Zucker kann nicht mehr sein als die Kohlenhydrate" to true
                else -> hint to false
            }
            Text(note, fontSize = 12.sp, lineHeight = 16.sp, color = if (warn) warnColor() else Palette.Food, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 4.dp))
        }
    }
}

private fun emojiOf(name: String): String = Portions.unitsFor(name).firstOrNull()?.emoji?.takeIf { it.isNotBlank() } ?: "🥫"

/** Liste der selbst angelegten Lebensmittel. Antippen: Menge wählen. */
@Composable
internal fun OwnFoodsCard(
    foods: List<OwnFood>, onPick: (OwnFood) -> Unit, onEdit: (OwnFood) -> Unit, onNew: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier,
    onPhoto: () -> Unit = {},
) {
    SheetSurface(modifier) {
        SheetHead("🥫", "Meine Lebensmittel", "Einmal anlegen, nur Menge wählen", Green, GreenLight, onClose)
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            if (foods.isEmpty()) Text(
                "Noch nichts angelegt. Fotografiere einmal die Nährwerttabelle oder tippe die Werte ab, danach reicht die Menge.",
                color = Soft, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp),
            )
            foods.forEach { f ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFFEFF8F4))
                        .clickable(onClickLabel = "Menge wählen") { onPick(f) }.padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { Text(emojiOf(f.name), fontSize = 20.sp) }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        FitText(f.name, fontWeight = FontWeight.Bold, color = Ink, fontSize = 14.sp, maxLines = 1)
                        Text("${f.kcal.roundToInt()} kcal je 100 ${Units.short(f.name)}", fontSize = 11.5.sp, color = Soft)
                        val more = listOfNotNull(
                            f.proteinG.takeIf { it > 0 }?.let { "${shortNumber(it)} g Eiweiß" },
                            f.sugarG.takeIf { it > 0 }?.let { "${shortNumber(it)} g Zucker" },
                        )
                        if (more.isNotEmpty()) FitText(more.joinToString(" · "), fontSize = 11.5.sp, color = Soft, maxLines = 1)
                    }
                    TextButton(onClick = { onEdit(f) }) { Text("Ändern", fontSize = 12.sp) }
                }
            }
            OutlinedButton(onClick = onPhoto, modifier = Modifier.fillMaxWidth()) { Text("📷 Nährwerte fotografieren") }
            OutlinedButton(onClick = onNew, modifier = Modifier.fillMaxWidth()) { Text("＋ Neues Lebensmittel") }
            if (foods.isNotEmpty()) Text(
                "Antippen: Menge wählen und eintragen", fontSize = 11.5.sp, color = Soft, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
    }
}

@Composable
internal fun OwnFoodsDialog(foods: List<OwnFood>, onPick: (OwnFood) -> Unit, onEdit: (OwnFood) -> Unit, onNew: () -> Unit, onClose: () -> Unit, onPhoto: () -> Unit) =
    SheetDialog(onClose) { OwnFoodsCard(foods, onPick, onEdit, onNew, onClose, onPhoto = onPhoto) }

/** Lebensmittel anlegen oder ändern, ohne etwas einzutragen. */
@Composable
internal fun OwnFoodEditorCard(
    initial: OwnFood?, foods: List<OwnFood>, onSave: (OwnFood) -> Unit, onDelete: (OwnFood) -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var values by remember { mutableStateOf(initial?.let { LabelValues.of(it.per100) } ?: LabelValues()) }
    val per = values.parsed()
    val other = OwnFoods.find(foods, name)?.takeIf { it.id != initial?.id }
    SheetSurface(modifier) {
        SheetHead("🥫", if (initial == null) "Neues Lebensmittel" else "Lebensmittel ändern", "Werte pro 100 ${Units.short(name)} von der Packung", Green, GreenLight, onClose)
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Name, z. B. Skyr Vanille") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            LabelFields(values, { values = it }, Modifier.padding(top = 6.dp))
            if (other != null) Text("Ersetzt dein gespeichertes „${other.name}“.", color = warnColor(), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (initial != null) OutlinedButton(onClick = { onDelete(initial) }, modifier = Modifier.weight(1f)) { Text("Löschen") }
                Button(
                    onClick = { per?.let { onSave(ownFood(name, it, initial?.id)) } },
                    enabled = name.isNotBlank() && per != null, modifier = Modifier.weight(1f),
                ) { Text("Speichern") }
            }
        }
    }
}

@Composable
internal fun OwnFoodEditorDialog(initial: OwnFood?, foods: List<OwnFood>, onSave: (OwnFood) -> Unit, onDelete: (OwnFood) -> Unit, onClose: () -> Unit) =
    SheetDialog(onClose) { OwnFoodEditorCard(initial, foods, onSave, onDelete, onClose) }

internal fun ownFood(name: String, p: NutritionTable.Per100, id: Long? = null) =
    OwnFood(id ?: System.currentTimeMillis(), name.trim(), p.kcal, p.protein, p.carbs, p.sugar, p.fat)
