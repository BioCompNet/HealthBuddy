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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.records.MealType
import de.healthbuddy.app.FoodEntry
import de.healthbuddy.app.food.Protein
import de.healthbuddy.app.food.ProteinLevel
import de.healthbuddy.app.food.Suggestion
import kotlin.math.roundToInt

/** Farben der Eiweiß-Ampel: grün, bernstein, grau. Nie rot, und immer mit Punkten und Wort (auch bei Farbschwäche lesbar). */
private fun levelColors(level: ProteinLevel, dark: Boolean): Pair<Color, Color> = when (level) {
    ProteinLevel.HIGH -> if (dark) Color(0xFF1E4A38) to Color(0xFF8CE5B8) else Color(0xFFDDF4E8) to Color(0xFF1C6B46)
    ProteinLevel.SOME -> if (dark) Color(0xFF4A3A14) to Color(0xFFFFD57A) else Color(0xFFFFF0CC) to Color(0xFF805600)
    ProteinLevel.LOW -> if (dark) Color(0xFF343248) to Color(0xFFC4C0D8) else Color(0xFFEEECF3) to Color(0xFF625C78)
}

@Composable
private fun LevelDots(level: ProteinLevel, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(3) { i -> Box(Modifier.size(5.dp).clip(CircleShape).background(if (i < level.dots) color else color.copy(alpha = 0.25f))) }
    }
}

/** „●●● viel“; ohne Eiweißangabe erscheint nichts. [dark] nur dort false setzen, wo der Hintergrund immer hell ist. */
@Composable
internal fun ProteinPill(
    kcal: Double, proteinG: Double, modifier: Modifier = Modifier,
    dark: Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.4f,
    /** Kurztext statt „viel/etwas/wenig“, wo wenig Platz ist (z. B. „8 g“). */
    text: String? = null,
) {
    val level = Protein.level(kcal, proteinG) ?: return
    val (bg, fg) = levelColors(level, dark)
    Row(
        modifier.clip(RoundedCornerShape(9.dp)).background(bg).padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LevelDots(level, fg)
        Text(text ?: level.label, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, color = fg, maxLines = 1, modifier = Modifier.padding(start = 5.dp))
    }
}

/** Eiweiß der Mahlzeit mit Balken zum Richtwert; ohne Richtwert (Snacks) nur die Menge. */
@Composable
internal fun MealProtein(proteinG: Double, target: Double?) {
    val color = AppTheme.colors.protein
    val done = target != null && proteinG.roundToInt() >= target.roundToInt()
    Column(Modifier.padding(top = 4.dp)) {
        Text(
            "🥚 ${proteinG.roundToInt()}" + (if (target != null) " / ${target.roundToInt()}" else "") + " g Eiweiß" + if (done) " ✓" else "",
            fontSize = 11.sp, fontWeight = if (done) FontWeight.Bold else FontWeight.Normal, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (target != null && target > 0) Box(
            Modifier.padding(top = 3.dp).fillMaxWidth(0.9f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(color.copy(alpha = 0.18f)),
        ) {
            Box(Modifier.fillMaxWidth((proteinG / target).coerceIn(0.0, 1.0).toFloat()).height(5.dp).clip(RoundedCornerShape(3.dp)).background(color))
        }
    }
}


private data class PageMeal(val icon: String, val label: String, val color: Color, val types: Set<Int>)

/** Seite hinter der Eiweiß-Kachel: Tagesstand, woher das Eiweiß kam, passende Ideen, kurze Erklärung. */
@Composable
internal fun ProteinContent(foods: List<FoodEntry>, totalG: Double, goalG: Int, ideas: List<Suggestion>, onBack: () -> Unit,
    onFood: (FoodEntry) -> Unit = {}, onIdea: (de.healthbuddy.app.food.FoodTemplate) -> Unit = {},
) {
    val bars = AppTheme.colors.mealBars
    val meals = listOf(
        PageMeal("🥐", "Frühstück", bars[0], setOf(MealType.MEAL_TYPE_BREAKFAST)),
        PageMeal("🍝", "Mittag", bars[1], setOf(MealType.MEAL_TYPE_LUNCH)),
        PageMeal("🍲", "Abendessen", bars[2], setOf(MealType.MEAL_TYPE_DINNER)),
        PageMeal("🍎", "Snacks", bars[3], setOf(MealType.MEAL_TYPE_SNACK, MealType.MEAL_TYPE_UNKNOWN)),
    )
    val left = goalG - totalG.roundToInt()
    FeaturePage("Eiweiß heute", null, Color(0xFFB87400), Color(0xFFE09A1A), onBack) {
        PageCard(null) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${totalG.roundToInt()}", fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = PageInk)
                Text(" von $goalG g", fontSize = 14.sp, color = PageSoft, modifier = Modifier.padding(bottom = 6.dp).weight(1f))
                Text(
                    if (left > 0) "noch $left g" else "Ziel erreicht ✓", fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    color = if (left > 0) Color(0xFF805600) else Color(0xFF1C6B46), modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            // Balken aus den Mahlzeiten; über dem Ziel füllt er sich ganz
            val sums = meals.map { m -> foods.filter { it.mealType in m.types }.sumOf { it.proteinG } }
            val scale = maxOf(goalG.toDouble(), sums.sum(), 1.0)
            Row(Modifier.padding(top = 6.dp).fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(Color(0xFFFFF0CC))) {
                meals.forEachIndexed { i, m -> if (sums[i] > 0) Box(Modifier.weight((sums[i] / scale).toFloat()).height(14.dp).background(m.color)) }
                val rest = 1.0 - sums.sum() / scale
                if (rest > 0.001) Spacer(Modifier.weight(rest.toFloat()))
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                meals.forEachIndexed { i, m ->
                    if (sums[i] > 0) Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(m.color))
                        Text(" ${m.icon} ${sums[i].roundToInt()} g", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = PageInk)
                    }
                }
            }
        }
        val known = foods.filter { it.proteinG > 0 }.sortedByDescending { it.proteinG }
        PageCard("Woher kam dein Eiweiß?", "🔎") {
            if (known.isEmpty()) Text("Trag etwas ein, dann siehst du hier, was wie viel Eiweiß gebracht hat.", fontSize = 13.sp, color = PageSoft)
            known.forEach { f ->
                ProteinRow(meals.firstOrNull { f.mealType in it.types }?.icon ?: "🍎", f.name, null, f.kcal, f.proteinG, if (f.ownEntry) ({ onFood(f) }) else null)
            }
            val unknown = foods.size - known.size
            if (unknown > 0) Text(
                (if (unknown == 1) "Bei 1 Eintrag" else "Bei $unknown Einträgen") + " fehlt die Eiweißangabe. Eigene Einträge kannst du in der Mahlzeitenliste antippen und ergänzen.",
                fontSize = 12.sp, lineHeight = 16.sp, color = PageSoft, modifier = Modifier.padding(top = 6.dp),
            )
        }
        if (left > 0 && ideas.isNotEmpty()) PageCard("Das würde gut passen", "💡") {
            ideas.forEach { s -> ProteinRow(s.emoji, s.template.name, "${s.template.kcal.roundToInt()} kcal", s.template.kcal, s.template.proteinG) { onIdea(s.template) } }
        }
        PageCard("So liest du die Ampel", "🚦") {
            LegendRow(ProteinLevel.HIGH, "Mindestens 20 % der Kalorien aus Eiweiß und 10 g je Portion")
            LegendRow(ProteinLevel.SOME, "Mindestens 12 % der Kalorien und 5 g je Portion")
            LegendRow(ProteinLevel.LOW, "Darunter. Nicht schlecht, liefert nur anderes, zum Beispiel Ballaststoffe oder Energie")
            Text(
                "Am meisten zählt die Menge über den ganzen Tag. Drei eiweißreiche Mahlzeiten mit je etwa " +
                    "${Protein.mealTarget(goalG).roundToInt()} g machen es leicht, dein Ziel zu erreichen.",
                fontSize = 12.5.sp, lineHeight = 17.sp, color = PageInk, modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun ProteinRow(icon: String, name: String, sub: String?, kcal: Double, proteinG: Double, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable(onClickLabel = if (sub == null) "Eintrag ändern" else "Eintragen", onClick = onClick) else Modifier)
            .padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(icon, fontSize = 15.sp, modifier = Modifier.width(26.dp))
        Column(Modifier.weight(1f)) {
            Text(name, fontSize = 13.sp, lineHeight = 17.sp, color = PageInk, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, fontSize = 11.sp, color = PageSoft)
        }
        ProteinPill(kcal, proteinG, Modifier.padding(start = 8.dp), dark = false)
        Text(
            "${proteinG.roundToInt()} g", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PageInk,
            textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.width(42.dp),
        )
    }
}

@Composable
private fun LegendRow(level: ProteinLevel, text: String) {
    val (bg, fg) = levelColors(level, dark = false)
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.width(76.dp).clip(RoundedCornerShape(9.dp)).background(bg).padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LevelDots(level, fg)
            Text(level.label, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, color = fg, maxLines = 1, modifier = Modifier.padding(start = 5.dp))
        }
        Text(text, fontSize = 12.sp, lineHeight = 16.sp, color = PageSoft, modifier = Modifier.padding(start = 10.dp))
    }
}
