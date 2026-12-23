package de.healthbuddy.app.ui

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.food.FoodTemplate
import de.healthbuddy.app.food.Fridge
import de.healthbuddy.app.food.FridgeItem
import de.healthbuddy.app.food.FridgePick
import de.healthbuddy.app.food.FridgeVerdict
import de.healthbuddy.app.food.OwnFoods
import de.healthbuddy.app.food.Units
import java.util.Locale

private val Ink = Color(0xFF2E2850)
private val Soft = Color(0xFF6E6890)
private val Green = Color(0xFF17573A)

private fun n0(v: Double) = String.format(Locale.GERMANY, "%,.0f", v)

/** Knopf oben in „Was esse ich noch?“. */
@Composable
internal fun FridgeButton(onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp)).background(Brush.linearGradient(listOf(Color(0xFF2F78B5), Color(0xFF2F8F8D))))
            .clickable(onClick = onClick).padding(horizontal = 13.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(46.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.27f)), contentAlignment = Alignment.Center) { Text("📸", fontSize = 22.sp) }
        Spacer(Modifier.width(12.dp))
        Column {
            Text("Was habe ich da?", color = Color.White, fontSize = 16.5.sp, fontWeight = FontWeight.ExtraBold)
            Text("Kühlschrank oder Vorrat fotografieren", color = Color.White, fontSize = 12.5.sp)
        }
    }
}

private fun effect(p: FridgePick, proteinLeft: Double): String {
    val rest = proteinLeft - p.proteinG
    return when {
        proteinLeft < Fridge.PROTEIN_GAP -> "Dein Eiweiß hast du für heute schon geschafft, das hier passt noch gut dazu."
        rest < 1 -> "Damit hast du dein Eiweiß für heute geschafft."
        p.proteinG >= proteinLeft * 0.8 -> "Damit hast du dein Eiweiß für heute fast geschafft."
        else -> "Danach fehlen dir noch etwa ${n0(rest)} g Eiweiß."
    }
}

private fun amount(p: FridgePick): String {
    val g = "${n0(p.item.food.grams)} ${if (Units.isLiquid(p.item.name)) "ml" else "g"}"
    return p.item.name + ", " + (if (p.n > 1) "${p.n} × $g" else g) + "." + if (p.item.use == FridgeItem.Use.COOK) " Muss noch zubereitet werden." else ""
}

@Composable
internal fun FridgeCard(
    items: List<FridgeItem>, verdict: FridgeVerdict, photo: ImageBitmap?, kcalLeft: Double, proteinLeft: Double, gain: Boolean, source: String,
    onAdd: (FoodTemplate) -> Unit, onPick: (FoodTemplate) -> Unit, onAnswer: (FridgeItem, Boolean) -> Unit, onRetake: () -> Unit, onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SheetSurface(modifier) {
        SheetHead(
            "📸", "Was habe ich da?",
            "${n0(kcalLeft.coerceAtLeast(0.0))} kcal ${if (gain) "offen" else "frei"} · " + if (proteinLeft >= 1) "${n0(proteinLeft)} g Eiweiß fehlen" else "Eiweiß geschafft",
            Color(0xFFFF8A65), Color(0xFFFFB74D), onClose,
        )
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            photo?.let { Image(it, "Dein Foto", Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop) }
            val best = verdict.best
            if (best != null) BestPick(best, kcalLeft, proteinLeft, gain, onAdd, onPick) else NothingFits(verdict, kcalLeft)
            if (verdict.also.isNotEmpty()) Column {
                Title("Passt auch")
                verdict.also.forEach { p ->
                    val t = p.template()
                    AddRow(p.item.emoji, t.name, "${approx(p)}${n0(p.kcal)} kcal · ${n0(p.proteinG)} g Eiweiß", onTap = { onPick(t) }) { onAdd(t) }
                }
            }
            verdict.ask?.let { Question(it, onAnswer) }
            val shown = setOfNotNull(best?.item, verdict.ask) + verdict.also.map { it.item }
            val rest = items.filter { it !in shown }
            if (rest.isNotEmpty()) Column {
                Title(if (best == null) "Das habe ich gesehen" else "Auch gesehen")
                Text(rest.joinToString(", ") { if (it.sure) it.name else "${it.name} (unsicher)" }, fontSize = 13.sp, color = Soft)
            }
            OutlinedButton(onClick = onRetake, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("📸 Anderes Foto, z. B. vom Vorrat") }
            Text(
                "Erkannt von $source. Werte mit ≈ sind geschätzt.",
                fontSize = 11.5.sp, color = Soft, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Eigene Lebensmittel haben genaue Packungswerte, alles andere ist eine Schätzung. */
private fun approx(p: FridgePick) = if (OwnFoods.isOwn(p.item.food.ref)) "" else "≈ "

@Composable
private fun Title(t: String) = Text(t, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Ink, modifier = Modifier.padding(bottom = 5.dp))

@Composable
private fun BestPick(p: FridgePick, kcalLeft: Double, proteinLeft: Double, gain: Boolean, onAdd: (FoodTemplate) -> Unit, onPick: (FoodTemplate) -> Unit) {
    val t = p.template()
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp)).background(Color(0xFFE4F6EC)).padding(14.dp)) {
        Text(p.sentence, fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.ExtraBold, color = Green)
        Text(amount(p) + " " + effect(p, proteinLeft), fontSize = 13.5.sp, lineHeight = 19.sp, color = Color(0xFF25503C), modifier = Modifier.padding(top = 5.dp))
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Number(approx(p) + n0(p.kcal), "kcal", Modifier.weight(1f))
            Number(approx(p) + n0(p.proteinG) + " g", "Eiweiß", Modifier.weight(1f))
            if (!gain) Number(n0((kcalLeft - p.kcal).coerceAtLeast(0.0)), "kcal übrig", Modifier.weight(1f))
        }
        Box(
            Modifier.fillMaxWidth().padding(top = 11.dp).clip(RoundedCornerShape(17.dp)).background(Color(0xFF2E7D5B))
                .clickable(onClickLabel = "${t.name} eintragen") { onAdd(t) }.padding(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(if (p.n > 1 && p.item.many.isNotBlank()) "${p.n} ${p.item.many} eintragen" else "Eintragen", color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
        }
        Box(Modifier.fillMaxWidth().heightIn(min = 40.dp).clip(RoundedCornerShape(12.dp)).clickable { onPick(t) }, contentAlignment = Alignment.Center) {
            Text("Menge ändern", color = Green, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun Number(value: String, label: String, modifier: Modifier) =
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(Color.White).padding(vertical = 7.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
        Text(label, fontSize = 11.5.sp, color = Soft)
    }

@Composable
private fun NothingFits(v: FridgeVerdict, kcalLeft: Double) {
    val free = n0(kcalLeft.coerceAtLeast(0.0))
    val (title, text) = when {
        v.why == FridgeVerdict.Why.PROTEIN_DONE -> "Dein Eiweiß hast du schon geschafft." to "Du musst heute nichts Bestimmtes mehr essen. Wenn du Hunger hast, sind noch $free kcal frei."
        v.ask != null -> "Auf den ersten Blick passt nichts." to "Eine Sache könnte passen, da bin ich mir aber nicht sicher:"
        else -> "Leider ist nichts da, was passen würde." to when (v.why) {
            FridgeVerdict.Why.BUDGET -> "Deine Kalorien für heute sind so gut wie aufgebraucht. Das ist kein Problem, morgen geht es weiter."
            FridgeVerdict.Why.TOO_MUCH -> "Eiweiß wäre da, aber schon eine Portion hat mehr als deine $free freien Kalorien."
            else -> "Nichts davon bringt genug Eiweiß. Das ist kein Problem, du musst nichts erzwingen."
        }
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp)).background(Color(0xFFF0EDF8)).padding(horizontal = 15.dp, vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.ExtraBold, color = Ink, textAlign = TextAlign.Center)
        Text(text, fontSize = 13.5.sp, lineHeight = 19.sp, color = Soft, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun Question(item: FridgeItem, onAnswer: (FridgeItem, Boolean) -> Unit) = Column {
    Title("Nicht sicher erkannt")
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(Color(0xFFFFF6E0)).padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(item.emoji, fontSize = 20.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Ist das ${item.name}?", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
            Text("Dann würde es passen", fontSize = 12.sp, color = Soft)
        }
        listOf("Ja" to true, "Nein" to false).forEach { (label, yes) ->
            Box(
                Modifier.padding(start = 6.dp).heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).background(Color.White)
                    .clickable { onAnswer(item, yes) }.padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) { Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Ink) }
        }
    }
}
