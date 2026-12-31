package de.healthbuddy.app.ui.design

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.HealthConnectManager
import de.healthbuddy.app.ai.NutritionTable
import de.healthbuddy.app.food.Amounts
import de.healthbuddy.app.food.FoodTemplate
import de.healthbuddy.app.food.LabelReading
import de.healthbuddy.app.food.LabelScan
import de.healthbuddy.app.food.OwnFood
import de.healthbuddy.app.food.OwnFoods
import de.healthbuddy.app.food.QuickLine
import de.healthbuddy.app.food.Units
import de.healthbuddy.app.ui.AppDesign
import de.healthbuddy.app.ui.AppTheme
import de.healthbuddy.app.ui.LabelValues
import de.healthbuddy.app.ui.dishEmoji
import de.healthbuddy.app.ui.ownFood
import de.healthbuddy.app.ui.parseGrams
import de.healthbuddy.app.ui.parseKcal

/**
 * Essen von Hand auf der Essensseite, ohne Fenster: erst der Name, dann die Werte auf den Zifferntasten an der
 * Stelle des Rads, danach stellt dort das Rad die Menge ein. „Gesamte Menge“ wird ohne Rad eingetragen.
 */
data class HandDraft(
    val name: String = "",
    /** Der Name wird gerade getippt. */
    val naming: Boolean = name.isBlank(),
    /** Werte fürs ganze Essen statt je 100 g. */
    val whole: Boolean = false,
    val per: LabelValues = LabelValues(),
    val sum: LabelValues = LabelValues(),
    /** Feld, in das die Ziffern gehen: 0 Kalorien, 1 Eiweiß, 2 Fett, 3 Kohlenhydrate, 4 Zucker. */
    val field: Int = 0,
    /** Feld gerade erst gewählt: Die erste Ziffer ersetzt den alten Wert. */
    val fresh: Boolean = true,
    val keep: Boolean = true,
    val code: String = "",
    /** Gemerktes Lebensmittel, dessen Werte geändert werden. */
    val id: Long? = null,
    /** Schon gesammelt: dessen Werte ändern, die Menge bleibt. */
    val at: Int = -1,
) {
    val values: LabelValues get() = if (whole) sum else per
    fun value(i: Int): String = with(values) { listOf(kcal, protein, fat, carbs, sugar)[i] }
    private fun with(i: Int, t: String): HandDraft {
        val v = when (i) { 0 -> values.copy(kcal = t); 1 -> values.copy(protein = t); 2 -> values.copy(fat = t); 3 -> values.copy(carbs = t); else -> values.copy(sugar = t) }
        return (if (whole) copy(sum = v) else copy(per = v)).copy(fresh = false)
    }
    fun select(i: Int) = copy(field = i, fresh = true)

    /** Eine Taste: Ziffer, „,“ oder „<“ zum Löschen. */
    fun key(k: Char): HandDraft {
        val old = value(field)
        if (k == '<') return with(field, old.dropLast(1))
        if (k == ',') return if (',' in old) copy(fresh = false) else with(field, old.ifEmpty { "0" } + ",")
        val t = if (fresh || old == "0") "$k" else old + k
        return if (t.substringBefore(',').length > 4 || t.substringAfter(',', "").length > 2) this else with(field, t)
    }

    /** Was am Feld [i] nicht stimmen kann; null = in Ordnung. */
    fun wrong(i: Int): String? {
        val t = value(i)
        if (i == 0) return when {
            t.isBlank() -> "Trag die Kalorien ein"
            whole -> if (parseKcal(t) == null) "Das sind zu viele Kalorien" else null
            !per.kcalOk -> "Mehr als 950 kcal je 100 g gibt es nicht. Ist das die kJ-Zahl?"
            else -> null
        }
        if (whole) return if (parseGrams(t) == null) "Das ist zu viel" else null
        if (LabelValues.share(t) == null) return "Mehr als 100 g in 100 g geht nicht"
        return if (i == 4 && !per.sugarOk) "Zucker zählt zu den Kohlenhydraten und kann nicht höher sein" else null
    }
    val firstWrong: Int? get() = (0..4).firstOrNull { wrong(it) != null }
    val done: Boolean get() = name.isNotBlank() && firstWrong == null

    /** Werte je 100 g, sobald alles stimmt. */
    internal val per100: NutritionTable.Per100? get() = if (whole || !done) null else per.parsed()
    /** Das ganze Essen, sobald alles stimmt. */
    val meal: FoodTemplate? get() {
        if (!whole || !done) return null
        fun g(t: String) = parseGrams(t) ?: 0.0
        return FoodTemplate(name.trim(), parseKcal(sum.kcal) ?: return null, g(sum.protein), g(sum.carbs), g(sum.fat), sugarG = g(sum.sugar))
    }

    /** Werte vom Foto der Packung übernehmen. */
    fun read(r: LabelReading): HandDraft {
        fun t(v: Double?) = v?.let { LabelValues.show(it) } ?: ""
        val n = name.ifBlank { r.name }
        return copy(name = n, naming = n.isBlank(), whole = false, per = LabelValues(t(r.kcal), t(r.proteinG), t(r.fatG), t(r.carbsG), t(r.sugarG)), field = 0, fresh = true)
    }

    companion object {
        /** Selbst eintragen; Gemerktes mit diesem Namen bringt seine Werte mit. */
        fun of(name: String, own: List<OwnFood>, code: String = ""): HandDraft {
            val n = name.trim().replaceFirstChar { it.uppercase() }
            val f = OwnFoods.find(own, n) ?: return HandDraft(n, code = code)
            return HandDraft(f.name, per = LabelValues.of(f.per100), code = code.ifBlank { f.code }, id = f.id)
        }

        /** Werte von etwas Gesammeltem ändern, das [grams] wiegt. */
        internal fun edit(at: Int, a: Amounts, grams: Double, own: List<OwnFood>, code: String = ""): HandDraft {
            val f = 100 / grams; val x = a.food; val mine = OwnFoods.find(own, a.base)
            val per = NutritionTable.Per100(x.kcal * f, x.proteinG * f, x.carbsG * f, x.fatG * f, x.sugarG * f)
            return HandDraft(a.base, per = LabelValues.of(per), code = mine?.code ?: code, id = mine?.id, at = at)
        }

        /** Sicher genug gelesen, um die Felder zu füllen? Sonst zeigt die App das Foto zum Vergleichen. */
        fun trust(r: LabelReading): Boolean = r.per100 && r.kcal != null && r.missing.isEmpty() &&
            LabelScan.check(NutritionTable.Per100(r.kcal, r.proteinG ?: 0.0, r.carbsG ?: 0.0, r.fatG ?: 0.0, r.sugarG ?: 0.0), r.kj) == null
    }
}

/** Geänderte Werte bei gleicher Menge. */
internal fun sameAmount(a: Amounts, grams: Double, name: String, per: NutritionTable.Per100): FoodTemplate {
    val f = grams / 100
    return FoodTemplate(
        de.healthbuddy.app.food.AmountEdit.label(name.trim(), a.count, a.unit), per.kcal * f, per.protein * f, per.carbs * f, per.fat * f, sugarG = per.sugar * f,
    )
}

private val NAMES = listOf("🔥 Kalorien", "🥚 Eiweiß", "🧈 Fett", "🍞 Kohlenh.", "🍬 Zucker")
private val NEXT = listOf("Kalorien", "Eiweiß", "Fett", "Kohlenhydrate", "Zucker")

/** Farben des Zifferntellers; mit [arc] ist er oben rund wie das Rad. */
private class PadLook(val ground: Color, val key: Color, val text: Color, val go: Color, val onGo: Color, val arc: Boolean)
private fun lookOf(s: Skin, x: AppDesign) = when (x) {
    AppDesign.KACHELRAD -> PadLook(Color(0xFFFF7A4D), Color.White.copy(alpha = .34f), s.ink, s.ink, Color.White, true)
    AppDesign.DREHRAD -> PadLook(BIG_DIAL.color, s.ink.copy(alpha = .16f), Color.White, s.ink, Color.White, true)
    else -> PadLook(Color.Transparent, s.card, s.ink, s.accent, s.onAccent, false)
}
private const val KEY = 56
private const val GO = 60
/** So hoch ist der Ziffernteller über dem Rand des Handys. */
private const val PAD = 28 + 4 * KEY + 3 * 7 + 9 + GO + 24
private val ARC = GenericShape { z, _ -> val h = z.width * .068f; moveTo(0f, h); quadraticTo(z.width / 2, -h, z.width, h); lineTo(z.width, z.height); lineTo(0f, z.height); close() }

@Composable
internal fun HandPage(h: HandDraft, d: Dash, acts: Acts) {
    val x = AppTheme.design; val s = skinOf(x)
    val set = acts.hand
    val finish = {
        val per = h.per100; val meal = h.meal
        when {
            meal != null -> acts.handEat(meal)
            per != null -> {
                if (h.keep) acts.saveOwn(ownFood(h.name, per, h.id).copy(code = h.code))
                val old = d.basket.items.getOrNull(h.at)?.let { Amounts(it.food) }; val g = old?.let { de.healthbuddy.app.food.Measures.grams(it) }
                if (old != null && g != null) { acts.basket(d.basket.replace(h.at, sameAmount(old, g, h.name, per))); set(null) }
                else acts.toAmount(QuickLine.start(h.name, per, d.often + d.dishes))
            }
            h.name.isBlank() -> set(h.copy(naming = true))
            else -> h.firstWrong?.let { set(h.select(it)) }
        }
        Unit
    }
    // Zurück: von den Werten zum Namen, von dort zur Auswahl; beim Ändern gleich wieder zur Menge
    val leave = { set(null) }
    val title = HealthConnectManager.mealName(d.meal)
    val body = @Composable { if (h.naming) HandName(s, h, d, acts) else HandValues(s, h, d, acts, finish) }
    BackHandler { if (h.naming || h.at >= 0) leave() else set(h.copy(naming = true)) }
    val pad = @Composable { HandPad(lookOf(s, x), h, set, finish) }
    if (x == AppDesign.KACHELRAD || x == AppDesign.DREHRAD) RadFrame(
        Area.FOOD.tint, if (h.naming) "name" else "werte", below = PAD,
        head = { MealTitle(d, title, 29, s.ink, s.mute, Modifier.weight(1f)); HeadButton(Icons.Rounded.Close, "Schließen", leave) }, wheel = if (h.naming) null else ({ pad() }),
    ) { body() }
    else Page(s.bg, pad = s.pad, gap = 10, bottom = if (h.naming) null else pad) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MealTitle(d, title, 25, s.ink, s.mute, Modifier.weight(1f).padding(start = 6.dp))
            IconBox(Icons.Rounded.Close, "Schließen", 44, 22, s.card, s.ink, 24, onClick = leave)
        }
        body()
    }
}

/** Schritt 1: der Name; Bekanntes darunter führt direkt zur Menge. */
@Composable
private fun HandName(s: Skin, h: HandDraft, d: Dash, acts: Acts) {
    val focus = remember { FocusRequester() }; val keys = LocalFocusManager.current
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val go = { if (h.name.isNotBlank()) { keys.clearFocus(); acts.hand(if (h.at < 0 && h.per == LabelValues() && !h.whole) HandDraft.of(h.name, d.ownFoods, h.code) else h.copy(name = h.name.trim(), naming = false)) } }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 62.dp).tile(s.card, s.radius).border(2.5.dp, s.accent, RoundedCornerShape(s.radius.dp)).padding(start = 18.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Line(h.name, { acts.hand(h.copy(name = it)) }, "Was hast du gegessen?", s.ink, s.mute, 19, Modifier.weight(1f).focusRequester(focus), ImeAction.Next, onDone = go)
            if (h.name.isNotBlank()) IconBox(Icons.AutoMirrored.Rounded.ArrowForward, "Weiter zu den Werten", 46, 23, s.accent, s.onAccent, 24, onClick = go)
        }
        // beim Ändern der Werte nur umbenennen
        if (h.at >= 0) return@Column
        if (h.name.isBlank()) {
            T("Tippe den Namen. Kennt die App das Essen schon, geht es gleich zur Menge.", 16, s.mute, FontWeight.Medium, Modifier.padding(horizontal = 6.dp))
            LabelPhoto(s, acts)
        } else FindHits(s, h.name, d, acts, { acts.hand(h.copy(name = "")) }, { acts.search(h.name) }, pick = { acts.toAmount(it) }, own = go)
    }
}

@Composable
private fun LabelPhoto(s: Skin, acts: Acts) = Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).tile(s.card, s.radius, "Nährwerttabelle fotografieren", acts.labelPhoto).padding(horizontal = 16.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
    Ic(Icons.Rounded.PhotoCamera, 27, s.ink)
    Column(Modifier.padding(start = 13.dp)) { T("Nährwerttabelle fotografieren", 16.5, s.ink, lines = 2); T("füllt die Felder von allein aus", 14, s.mute, FontWeight.Medium, lines = 1) }
}

/** Schritt 2: Name, Umschalter und fünf Felder; getippt wird unten auf den Ziffern. */
@Composable
private fun HandValues(s: Skin, h: HandDraft, d: Dash, acts: Acts, finish: () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
    val set = acts.hand
    Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).tile(s.card, s.radius).padding(start = 14.dp, end = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).tile(Color.Transparent, 10, "Name ändern") { set(h.copy(naming = true)) }.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            T(remember(h.name) { if (BOWL.containsMatchIn(h.name)) "🥣" else dishEmoji(h.name) }, 25, lines = 1); T(h.name, 20, s.ink, FontWeight.Bold, Modifier.padding(start = 11.dp), lines = 2)
        }
        IconBox(Icons.Rounded.PhotoCamera, "Nährwerttabelle fotografieren", 46, 23, Color.Transparent, s.ink, 26, onClick = acts.labelPhoto)
    }
    if (h.at < 0) Row(Modifier.fillMaxWidth().tile(s.card, 24).padding(4.dp)) {
        listOf(false to "Pro 100 ${Units.short(h.name)}", true to "Gesamte Menge").forEach { (w, t) ->
            val on = h.whole == w
            Box(Modifier.weight(1f).heightIn(min = 42.dp).tile(if (on) s.accent else Color.Transparent, 20, t) { set(h.copy(whole = w, field = 0, fresh = true)) }.semantics { selected = on }, contentAlignment = Alignment.Center) { T(t, 16, if (on) s.onAccent else s.ink, FontWeight.Bold, lines = 1) }
        }
    }
    listOf(0..1, 2..4).forEach { r -> RowOf(8) { r.forEach { i -> ValueTile(s, h, i, Modifier.weight(1f)) { set(h.select(i)) } } } }
    val wrong = h.wrong(h.field).takeIf { h.value(h.field).isNotBlank() }
    if (wrong != null) T(wrong, 15.5, s.ink, FontWeight.Medium, Modifier.padding(horizontal = 6.dp))
    else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val chip = @Composable { t: String, m: Modifier, go: () -> Unit -> Box(m.heightIn(min = 46.dp).tile(if (s.dark) s.soft else s.card, 23, t, go).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) { T(t, 15.5, s.ink, lines = 1, align = TextAlign.Center) } }
        if (!h.whole) chip(if (h.keep) "✓ Merken" else "Nicht merken", Modifier.weight(1f)) { set(h.copy(keep = !h.keep)) }
        if (h.done && !h.whole && h.field < 4) chip(if (h.at >= 0) "Fertig ›" else "Gleich zur Menge ›", Modifier.weight(1.4f), finish)
        if (h.whole && h.done && d.basket.isEmpty) chip("Noch etwas dazu", Modifier.weight(1f)) { h.meal?.let(acts.handMore) }
    }
}

@Composable
private fun ValueTile(s: Skin, h: HandDraft, i: Int, modifier: Modifier, onClick: () -> Unit) {
    val on = h.field == i; val ink = if (on) s.onAccent else s.ink; val v = h.value(i); val unit = if (i == 0) "kcal" else "g"; val big = i < 2
    val view = remember { BringIntoViewRequester() }
    // bei großer Schrift läge das gewählte Feld sonst hinter den Ziffern
    LaunchedEffect(on) { if (on) view.bringIntoView() }
    Column(
        modifier.bringIntoViewRequester(view).heightIn(min = if (big) 86.dp else 72.dp).tile(if (on) s.accent else s.card, if (s.dark) 16 else 24, NEXT[i], onClick)
            .then(if (h.wrong(i) != null && v.isNotBlank()) Modifier.border(3.dp, Color(0xFFE5484D), RoundedCornerShape((if (s.dark) 16 else 24).dp)) else Modifier)
            .semantics(mergeDescendants = true) { selected = on; contentDescription = "${NEXT[i]} ${v.ifEmpty { "leer" }} $unit" }.padding(horizontal = 13.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        T(NAMES[i], 14.5, ink, lines = 1)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Big(v.ifEmpty { "–" }, if (big) 36 else 25, ink, FontWeight.Bold, Modifier.weight(1f, fill = false), tight = -0.02)
            if (on) Box(Modifier.padding(start = 2.dp).size(3.dp, if (big) 30.dp else 21.dp).background(ink))
            T(unit, 14.5, ink, modifier = Modifier.padding(start = 5.dp), lines = 1)
        }
    }
}

/** Ziffern an der Stelle des Rads; die große Taste springt ins nächste Feld und zuletzt zur Menge. */
@Composable
private fun HandPad(p: PadLook, h: HandDraft, set: (HandDraft?) -> Unit, finish: () -> Unit) {
    val ok = h.wrong(h.field) == null
    val last = h.whole || h.field == 4
    val text = when {
        !ok && h.value(h.field).isBlank() -> "Trag die Kalorien ein"
        !ok -> "Bitte noch einmal ansehen"
        !last -> "Weiter: ${NEXT[h.field + 1]}"
        h.at >= 0 -> "Fertig"
        h.whole -> "Eintragen"
        else -> "Weiter: Menge"
    }
    Column(
        (if (p.arc) Modifier.fillMaxWidth().height(PAD.dp).clip(ARC).background(p.ground).padding(start = 14.dp, end = 14.dp, top = 28.dp) else Modifier.fillMaxWidth()),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        listOf("123", "456", "789", ",0<").forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { r.forEach { k ->
            Box(Modifier.weight(1f).height(KEY.dp).tile(p.key, 24, if (k == '<') "Löschen" else "$k") { set(h.key(k)) }, contentAlignment = Alignment.Center) {
                if (k == '<') Ic(Icons.AutoMirrored.Rounded.Backspace, 27, p.text, label = "Löschen") else T("$k", if (LocalDensity.current.fontScale > 1.3f) 23 else 27, p.text, FontWeight.Bold)
            }
        } } }
        WideButton(text, GO, 30, p.go, p.onGo, Modifier.padding(top = 2.dp).alpha(if (ok) 1f else .55f), size = 19, weight = FontWeight.Bold) { if (ok) { if (last) finish() else set(h.select(h.field + 1)) } }
    }
}

/** Öffnet die Werte je 100 g von etwas Gesammeltem; null, wenn sein Gewicht nicht bekannt ist. */
internal fun editValues(d: Dash, acts: Acts, i: Int, a: Amounts, m: MeasureState): (() -> Unit)? = m.grams?.takeIf { it > 0 && !d.simple }?.let { g ->
    { acts.hand(HandDraft.edit(i, a, g, d.ownFoods, d.picked.lastOrNull { OwnFoods.key(it.title) == OwnFoods.key(a.base) }?.code.orEmpty())) }
}

/** Auf der Mengenseite: die Werte je 100 g zeigen und ändern. */
@Composable
internal fun EditValues(s: Skin, d: Dash, acts: Acts, i: Int, a: Amounts, m: MeasureState, modifier: Modifier = Modifier) {
    val go = editValues(d, acts, i, a, m) ?: return
    val x = a.food; val f = 100 / (m.grams ?: return)
    Row(modifier.heightIn(min = 44.dp).tile(if (s.dark) s.soft else s.card, 22, "Werte ändern", go).padding(horizontal = 15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Ic(Icons.Rounded.Edit, 19, s.ink); T("${n0(x.kcal * f)} kcal, ${kgText(x.proteinG * f)} g Eiweiß je 100 ${m.unit}", 15, s.ink, FontWeight.Medium, Modifier.padding(start = 8.dp), lines = 1)
    }
}
