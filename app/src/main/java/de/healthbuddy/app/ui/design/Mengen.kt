package de.healthbuddy.app.ui.design

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.food.Amounts
import de.healthbuddy.app.food.Bakery
import de.healthbuddy.app.food.FoodTemplate
import de.healthbuddy.app.food.Measure
import de.healthbuddy.app.food.Measures
import de.healthbuddy.app.food.OwnFoods
import de.healthbuddy.app.food.Units
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Aus einem Fenster kam etwas dazu: [go] zeigt dessen Menge, oder mit true die Auswahl für das Nächste. */
@Composable
internal fun OnFoodStep(d: Dash, /** Seite, die dafür nach oben rollt: „Von Hand“ steht ganz unten, die Menge oben. */ port: Port? = null, go: (Boolean) -> Unit) {
    var seen by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(d.foodStep) { if (d.foodStep != seen) { seen = d.foodStep; if (!d.basket.isEmpty) { go(d.foodMore); port?.scroll?.scrollTo(0) } } }
}

/** Maße für das gewählte Lebensmittel; leer, wenn sein Gewicht nicht bekannt ist. */
internal class MeasureState(private val a: Amounts, val grams: Double?, val list: List<Measure>, private val tapped: Measure?, /** Woraus die Werte geschätzt sind. */ val note: String = "", private val onTapped: (Measure?) -> Unit) {
    val now: Pair<Measure, Int>? = grams?.let { Measures.active(list, it, tapped) }
    /** Unter der Zahl: „2 Handvoll“ bei Gramm, „50 g“ bei Gezähltem. */
    val hint: String get() = when {
        grams == null -> ""
        a.grams -> now?.let { (m, n) -> m.text(n) }.orEmpty()
        else -> "${n0(grams)} ${Units.short(a.base)}"
    }
    val counted: Boolean get() = !a.grams
    fun tap(m: Measure): FoodTemplate = Measures.tap(a, m, now).also { onTapped(m) }
    fun inGrams(): FoodTemplate = Measures.inGrams(a).also { onTapped(null) }
    val unit: String get() = Units.short(a.base)
}

@Composable
internal fun rememberMeasures(d: Dash, i: Int, a: Amounts): MeasureState {
    var tapped by remember(i, a.base) { mutableStateOf<Measure?>(null) }
    val picked = d.picked.lastOrNull { OwnFoods.key(it.title) == OwnFoods.key(a.base) }
    // schon einmal gegessen oder gescannt: Portion und Packung stehen in der Produktliste
    val product by produceState(picked, a.base, picked, d.market?.products) {
        value = picked ?: (if (a.grams) Bakery.named(a.base) else null) ?: d.ownFoods.firstOrNull { it.key == OwnFoods.key(a.base) }?.code?.takeIf { it.isNotBlank() }?.let { c -> withContext(Dispatchers.Default) { d.market?.products?.byCode(c) } }
    }
    val grams = remember(a) { Measures.grams(a) }
    val list = remember(a.base, product, grams == null) { if (grams == null) emptyList() else Measures.of(a.base, product) }
    return MeasureState(a, grams, list, tapped, product?.note.orEmpty()) { tapped = it }
}

/** Alltagsmaße zum Antippen, noch einmal tippen legt eins drauf; genauer geht es daneben mit Rad, Plus oder Zahlen. */
@Composable
internal fun MeasureRow(s: Skin, m: MeasureState, /** kein Platz für den ganzen Hinweis, „geschätzt“ steht dann woanders */ brief: Boolean = false, onFood: (FoodTemplate) -> Unit) {
    if (m.list.isEmpty()) return
    val count = m.list.size + if (m.counted) 1 else 0
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = (maxWidth - 7.dp * (count - 1)) / count
        // bei großer Schrift werden die Felder breiter und lassen sich schieben
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            m.list.forEach { x ->
                val n = m.now?.takeIf { it.first == x }?.second
                MeasureTile(s, x.emoji, x.label(n ?: 1), "${n0(x.grams * (n ?: 1))} ${m.unit}", n != null, Modifier.widthIn(min = wide)) { onFood(m.tap(x)) }
            }
            if (m.counted) MeasureTile(s, "⚖️", if (m.unit == "ml") "Milliliter" else "Gramm", "genau", false, Modifier.widthIn(min = wide)) { onFood(m.inGrams()) }
        }
    }
    if (m.note.isNotEmpty() && !brief) T("Geschätzt: ${m.note}. Jeder Bäcker backt etwas anders.", 14, s.mute, FontWeight.Medium, Modifier.fillMaxWidth().padding(horizontal = 6.dp), line = 18)
}

@Composable
private fun MeasureTile(s: Skin, icon: String, title: String, sub: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val ink = if (on) s.onAccent else s.ink
    Column(
        modifier.heightIn(min = 70.dp).tile(if (on) s.accent else if (s.dark) s.soft else s.card, if (s.dark) 16 else 24, "$title, $sub", onClick).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) { T(icon, 20, ink, lines = 1); T(title, 15, ink, FontWeight.Bold, lines = 1); T(sub, 13.5, ink, FontWeight.Medium, lines = 1) }
}
