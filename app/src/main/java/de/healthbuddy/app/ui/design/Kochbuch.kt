package de.healthbuddy.app.ui.design

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.HealthConnectManager
import de.healthbuddy.app.food.Basket
import de.healthbuddy.app.food.CookAmount
import de.healthbuddy.app.food.CookDraft
import de.healthbuddy.app.food.CookMeal
import de.healthbuddy.app.ui.AppDesign
import de.healthbuddy.app.ui.parseKcal
import java.time.Instant
import kotlin.math.abs
import kotlin.math.floor

/** Was die Bestätigung gerade zeigt: das Ergänzte und alles für die gewählte Menge umgerechnet. */
internal class CookView(val h: CookDraft) {
    private val one: CookMeal = h.meal(parseKcal(h.typedKcal))
    private val factor: Double = h.amount.factor(one) ?: 1.0
    val now: CookMeal = one.times(factor)
    val weighable: Boolean = one.weighable
    /** Ohne Namen, Kalorien oder bei zu viel auf einmal bleibt der Haken gesperrt. */
    val ready: Boolean = one.entry(h.amount, h.mealType, Instant.EPOCH) != null
    val tooMuch: Boolean = !now.fits
    private val portions: String = half(factor).let { "$it ${if (factor <= 1.0) "Portion" else "Portionen"}" }
    val number: String = if (h.amount.inGrams) n0(h.amount.count) else half(h.amount.count)
    val unit: String = if (h.amount.inGrams) "g" else portions.substringAfter(' ')
    /** „380 kcal, 150 g“ oder „507 kcal, 1,3 Portionen“ */
    val sub: String = listOfNotNull(now.kcal?.let { "${n0(it)} kcal" }, if (h.amount.inGrams) portions else if (weighable) "${n0(now.grams!!)} g" else null).joinToString(", ")
    val step: Double = if (!h.amount.inGrams) 0.5 else if (one.grams!! < 40) 1.0 else 5.0
    val max: Double = if (h.amount.inGrams) (one.grams!! * CookAmount.MAX_PORTIONS).coerceAtLeast(step) else CookAmount.MAX_PORTIONS
    fun set(n: Double): CookDraft = h.copy(amount = h.amount.copy(count = n.coerceIn(step, max)))
    fun kind(grams: Boolean): CookDraft = if (grams == h.amount.inGrams) h else h.copy(amount = h.amount.switched(one))

    companion object {
        /** „½“, „1½“, sonst mit Komma: „1,3“ */
        fun half(v: Double): String {
            val whole = floor(v)
            return if (abs(v - whole - .5) < 1e-6) (if (whole < 1) "" else n0(whole)) + "½" else kgText(v)
        }
        fun gram(v: Double?): String = v?.let { "${String.format(java.util.Locale.GERMANY, "%,.1f", it)} g" } ?: "unbekannt"
    }
}

/** Ein Rezept aus dem Kochbuch prüfen, Menge wählen und eintragen. */
@Composable
internal fun CookPage(x: AppDesign, d: Dash, acts: Acts) {
    val s = skinOf(x)
    // schon eingetragen oder abgebrochen, die Seite geht gerade zu
    val h = d.cook ?: return Box(Modifier.fillMaxSize().background(s.bg))
    val v = CookView(h); val set = acts.cook
    val at = d.copy(entryDay = h.day.takeIf { it != d.today }, basket = Basket())
    val free = if (d.simple) null else v.now.kcal?.let { at.afterLeft - it }
    val save = { if (v.ready) acts.cookSave() }
    val leave = { set(null) }
    BackHandler(onBack = leave)
    val title = HealthConnectManager.mealName(h.mealType)
    val other = { set(h.copy(mealType = h.mealType % 4 + 1)) }
    DesignText(s.font, s.ink) {
        if (x == AppDesign.KACHELRAD || x == AppDesign.DREHRAD) {
            val base = if (x == AppDesign.DREHRAD) BIG_DIAL else DialLook(Color(0xFFFF7A4D), s.ink, s.ink, 296, 282, 256, 72, 182)
            val look = if (h.amount.inGrams) base else base.copy(deg = 22f, every = 1)
            RadFrame(Area.FOOD.tint, "kochbuch", below = look.height, head = {
                MealTitle(at, title, 29, s.ink, s.mute, Modifier.weight(1f).tile(Color.Transparent, 10, "Andere Mahlzeit", other))
                Box(Modifier.alpha(if (v.ready) 1f else .4f)) { HeadPill(Icons.Rounded.Check, "Eintragen", dark = true, onClick = save) }
                HeadButton(Icons.Rounded.Close, "Schließen", leave)
            }, wheel = { Dial(h.amount.count, v.step, h.amount.inGrams, { set(v.set(it)) }, save, look, range = 1..(v.max / v.step).toInt().coerceAtLeast(1), show = { if (h.amount.inGrams) n0(it) else CookView.half(it) }) }) {
                CookBody(s, v, free, wheel = true, set)
            }
        } else Page(s.bg, pad = s.pad, gap = 10, bottom = { CookButton(s, v, save) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MealTitle(at, title, 25, s.ink, s.mute, Modifier.weight(1f).tile(Color.Transparent, 10, "Andere Mahlzeit", other).padding(start = 6.dp))
                IconBox(Icons.Rounded.Close, "Schließen", 44, 22, s.card, s.ink, 24, onClick = leave)
            }
            CookBody(s, v, free, wheel = false, set)
        }
    }
}

@Composable
internal fun CookButton(s: Skin, v: CookView, save: () -> Unit) = WideButton("Eintragen", 62, s.radius, s.accent, s.onAccent, Modifier.alpha(if (v.ready) 1f else .4f), onClick = save)

/** Name, Menge und Werte; ohne Rad mit Plus und Minus. */
@Composable
internal fun CookBody(s: Skin, v: CookView, /** kcal, die danach bleiben; null = nicht zeigen */ free: Double?, wheel: Boolean, set: (CookDraft) -> Unit) {
    val h = v.h; val keys = LocalFocusManager.current
    Column(Modifier.fillMaxWidth().tile(s.card, s.radius).padding(horizontal = 16.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            T("📖", 28, s.ink, lines = 1)
            Column(Modifier.weight(1f).padding(start = 11.dp)) {
                T(h.code.name ?: "Ohne Namen", 20, s.ink, FontWeight.Bold, lines = 2)
                T("aus dem Kochbuch-Code", 14, s.mute, FontWeight.Medium, lines = 1)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (!wheel) IconBox(Icons.Rounded.Remove, "Weniger", 54, 27, s.accent, s.onAccent) { set(v.set(h.amount.count - v.step)) }
            Row(if (wheel) Modifier else Modifier.weight(1f).padding(horizontal = 6.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.Bottom) {
                Big(v.number, if (wheel) 66 else 52, s.ink, FontWeight.Bold, Modifier.weight(1f, fill = false), tight = -0.02)
                T(v.unit, if (wheel) 25 else 20, s.ink, FontWeight.Bold, Modifier.padding(start = 7.dp, bottom = if (wheel) 10.dp else 8.dp), lines = 1)
            }
            if (!wheel) IconBox(Icons.Rounded.Add, "Mehr", 54, 27, s.accent, s.onAccent) { set(v.set(h.amount.count + v.step)) }
        }
        if (v.sub.isNotEmpty()) T(v.sub, 17, s.ink, FontWeight.Bold, align = TextAlign.Center)
    }
    if (h.code.name == null) CookField(s, "Name", h.typedName, "Wie heißt das Gericht?", false, { keys.clearFocus() }) { set(h.copy(typedName = it)) }
    if (h.code.kcal == null) {
        CookField(s, "Kalorien je Portion", h.typedKcal, "kcal", true, { keys.clearFocus() }) { set(h.copy(typedKcal = it.take(8))) }
        if (v.now.kcal == null) Note(s, "Die Kalorien fehlen im Code. Trag sie ein, dann kannst du speichern.")
    }
    Row(Modifier.fillMaxWidth().tile(s.card, 24).padding(4.dp)) {
        listOf(false to "Portionen", true to "Gramm").forEach { (g, t) ->
            val on = h.amount.inGrams == g; val can = !g || v.weighable
            Box(
                Modifier.weight(1f).heightIn(min = 42.dp).alpha(if (can) 1f else .4f).tile(if (on) s.accent else Color.Transparent, 20, t, if (can) ({ set(v.kind(g)) }) else null).semantics { selected = on },
                contentAlignment = Alignment.Center,
            ) { T(t, 16, if (on) s.onAccent else s.ink, FontWeight.Bold, lines = 1) }
        }
    }
    if (!v.weighable) Note(s, "Gramm geht nicht: Das Gewicht der Portion steht nicht im Code.")
    if (v.tooMuch) Note(s, "Das ist zu viel auf einmal. Wähle eine kleinere Menge.")
    val m = v.now
    RowOf(7) { listOf("🥚 Eiweiß" to m.proteinG, "🧈 Fett" to m.fatG, "🍞 Kohlenh." to m.carbsG).forEach { (t, g) -> CookValue(s, t, g, Modifier.weight(1f)) } }
    RowOf(7) { listOf("gesättigt" to m.satFatG, "Zucker" to m.sugarG, "Ballast" to m.fiberG, "Salz" to m.saltG).forEach { (t, g) -> CookValue(s, t, g, Modifier.weight(1f)) } }
    if (free != null) T(
        if (free >= 0) "Danach ${n0(free)} kcal frei" else "Danach ${n0(-free)} kcal über Plan", 16.5, s.ink, FontWeight.Bold, align = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().tile(s.card, 22).padding(vertical = 11.dp, horizontal = 10.dp),
    )
}

@Composable
private fun Note(s: Skin, text: String) = T(text, 15.5, s.ink, FontWeight.Medium, Modifier.fillMaxWidth().padding(horizontal = 8.dp), TextAlign.Center)

@Composable
private fun CookField(s: Skin, label: String, value: String, hint: String, number: Boolean, onDone: () -> Unit, onChange: (String) -> Unit) =
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).tile(s.card, 20).border(2.5.dp, s.accent, RoundedCornerShape(20.dp)).padding(horizontal = 15.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        T(label, 16, s.ink, FontWeight.Bold, lines = 1)
        Line(value, onChange, hint, s.ink, s.mute, 17, Modifier.weight(1f).padding(start = 12.dp).semantics { contentDescription = label }, ImeAction.Done, number, onDone)
    }

@Composable
private fun CookValue(s: Skin, label: String, grams: Double?, modifier: Modifier) = Column(
    modifier.fillMaxHeight().tile(s.card, 20).semantics(mergeDescendants = true) {}.padding(horizontal = 4.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
) {
    T(label, 14, s.ink, FontWeight.Medium, lines = 1)
    T(CookView.gram(grams), if (grams == null) 14 else 18.5, if (grams == null) s.mute else s.ink, FontWeight.Bold, lines = 1, line = 23)
}
