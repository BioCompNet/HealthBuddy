package de.healthbuddy.app.ui.design

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.healthbuddy.app.ai.Bls
import de.healthbuddy.app.food.Bakery
import de.healthbuddy.app.food.FoodTemplate
import de.healthbuddy.app.food.OwnFoods
import de.healthbuddy.app.food.Product
import de.healthbuddy.app.food.Products
import de.healthbuddy.app.food.QuickLine
import de.healthbuddy.app.ui.Market
import de.healthbuddy.app.ui.MarketFinder
import de.healthbuddy.app.ui.OnlineRow
import de.healthbuddy.app.ui.ShopTag
import de.healthbuddy.app.ui.bakedFor
import de.healthbuddy.app.ui.dishEmoji
import de.healthbuddy.app.ui.rememberMarketFinder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Suchfeld oben auf der Essensseite; steht immer da, damit niemand erst „Tippen“ suchen muss. */
@Composable
internal fun FindField(s: Skin, q: String, onQ: (String) -> Unit, focus: FocusRequester, send: () -> Unit) =
    Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).tile(s.card, s.radius).padding(start = 16.dp, end = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Ic(Icons.Rounded.Search, 24, s.ink)
        Line(q, onQ, FIND_HINT, s.ink, s.mute, 18, Modifier.weight(1f).padding(horizontal = 10.dp).focusRequester(focus), onDone = send)
        if (q.isNotBlank()) IconBox(Icons.AutoMirrored.Rounded.Send, "Dazulegen", 44, 22, s.accent, s.onAccent, 23, onClick = send)
    }

internal const val FIND_HINT = "Suchen, z. B. Skyr Lidl"

/**
 * Vorschläge schon beim Tippen: erst was man selbst angelegt oder gegessen hat, dann allgemeine Lebensmittel,
 * darunter der Supermarkt. [pick] legt den Treffer dazu, die Menge stellt danach jedes Design selbst ein.
 */
@Composable
internal fun FindHits(s: Skin, q: String, d: Dash, acts: Acts, onClear: () -> Unit, send: () -> Unit, pick: (FoodTemplate) -> Unit, own: () -> Unit = { acts.hand(HandDraft.of(QuickLine.ask(q)?.name ?: q, d.ownFoods)) }) {
    BackHandler(onBack = onClear)
    val preview = d.typed != null
    val ctx = LocalContext.current
    var ready by remember { mutableStateOf(Bls.isLoaded) }
    LaunchedEffect(Unit) {
        if (!ready) { withContext(Dispatchers.IO) { runCatching { Bls.load(ctx) } }; ready = Bls.isLoaded }
    }
    val ask = remember(q) { QuickLine.ask(q) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (ask != null) {
            val mine = remember(ask, d.ownFoods, d.often, d.dishes) { QuickLine.mine(ask, d.ownFoods, d.often + d.dishes) }
            val room = (4 - mine.size).coerceIn(2, 3)
            // was unten schon vom Bäcker kommt, steht nicht noch einmal bei den Lebensmitteln
            fun general() = Bakery.covered(ask.name).let { skip -> Bls.suggest(ask.name, room + skip.size.coerceAtMost(8)).filter { it.code !in skip }.take(room) }
            val found by produceState(if (preview) general() else emptyList(), ask, ready, room) {
                if (!preview) {
                    delay(120)
                    value = if (!ready) emptyList() else withContext(Dispatchers.Default) { general() }
                }
            }
            val market = d.market ?: NO_MARKET
            val finder = rememberMarketFinder(ask.name, market, d.ownFoods, mine.size + found.size, preview)
            val shop = finder.chosen
            ShopChips(s, shop) { finder.chosen = it }
            val baked = remember(ask, shop, ready, d.ownFoods) { bakedFor(ask.name, shop, d.ownFoods) }
            val product = { p: Product ->
                acts.product(p)
                pick(QuickLine.portion(p.title, p.per100, ask.grams ?: QuickLine.usual(p)))
            }
            val bakery = @Composable {
                if (baked.isNotEmpty()) {
                    Label(s, "🥐 Vom Bäcker")
                    Hits(s, baked) { p ->
                        val size = p.sizes.first()
                        val sure = if (p.note.isEmpty()) "Durchschnitt" else "geschätzt"
                        HitRow(s, p.name, size.emoji, { Small(s, if (d.simple) "${size.singular} · $sure" else "${n0(p.kcal * size.grams / 100)} kcal je ${size.singular} · $sure") }) { product(p) }
                    }
                }
            }
            // ein gewählter Laden zeigt nur seine Sachen
            if (shop == null) {
                if (mine.isNotEmpty()) {
                    Label(s, "Von dir")
                    Hits(s, mine) { t -> HitRow(s, t.name, sub = { Small(s, d.kcal(t.kcal)) }) { pick(t) } }
                }
                val first = found.isEmpty() || Bakery.meant(ask.name)
                if (first) bakery()
                if (found.isNotEmpty()) {
                    Label(s, "Lebensmittel")
                    Hits(s, found) { f -> HitRow(s, f.name, sub = { if (!d.simple) Small(s, "${n0(f.kcal)} kcal, ${n0(f.protein)} g Eiweiß je 100 g") }) { pick(QuickLine.portion(f.name, f.per100, ask.grams)) } }
                }
                if (!first) bakery()
            } else if (shop == Bakery.SHOP) {
                bakery()
                if (baked.isEmpty() && ready) Nothing(s, "Beim Bäcker nichts gefunden")
            } else Shops(s, finder, d, ask.name, acts.scan, market.online, product)
            Label(s, "Neu")
            Hits(s, listOf(ask.name)) { HitRow(s, "„$it“ selbst eintragen", "✍️", { Small(s, "Werte tippen, dann die Menge") }, plus = false, onClick = own) }
            if (shop == null && d.market != null) Shops(s, finder, d, ask.name, acts.scan, market.online, product)
        }
        if (q.isNotBlank()) Hits(s, listOf(q.trim())) { HitRow(s, "„$it“ dazulegen", "✨", { Small(s, "Auch mehrere Sachen auf einmal. Unbekanntes schätzt die KI.", 3) }, onClick = send) }
    }
}

private val NO_MARKET = Market(null)

@Composable
private fun Nothing(s: Skin, text: String) = T(text, 15.5, s.mute, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp))

/** Wo gekauft? Zwei feste Reihen, damit kein Laden versteckt ist. */
@Composable
private fun ShopChips(s: Skin, chosen: String?, onPick: (String?) -> Unit) = Column(Modifier.fillMaxWidth().padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val roomy = LocalDensity.current.fontScale <= 1.1f
    (listOf<String?>(null) + Products.SHOPS + Bakery.SHOP).chunked(4).forEach { four ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            four.forEach { shop ->
                val on = chosen == shop
                Box(
                    Modifier.weight(1f).heightIn(min = 44.dp).tile(if (on) s.accent else if (s.dark) s.soft else s.card, 22, "Nur ${shop ?: "alle Händler"} zeigen") { onPick(shop) },
                    contentAlignment = Alignment.Center,
                ) { T(if (shop == Bakery.SHOP && roomy) "🥐 $shop" else shop ?: "Alle", 15.5, if (on) s.onAccent else s.ink, FontWeight.Bold, lines = 1) }
            }
        }
    }
}

@Composable
private fun Shops(s: Skin, f: MarketFinder, d: Dash, q: String, scan: () -> Unit, online: (suspend (String) -> List<Product>?)?, pick: (Product) -> Unit) {
    val list = f.hits ?: return
    val row = @Composable { p: Product ->
        HitRow(s, p.name, sub = {
            p.shops.forEach { ShopTag(it) }
            Small(s, listOfNotNull(
                if (d.simple) null else "${n0(p.kcal)} kcal", if (d.simple) null else "${n0(p.proteinG)} g Eiweiß",
                p.brand.takeIf { b -> b.isNotBlank() && b !in p.shops }, p.packG.takeIf { it > 0 }?.let { "${n0(it)} ${p.unit}" },
            ).joinToString(" · "))
        }) { pick(p) }
    }
    if (list.isNotEmpty() || f.filtering) {
        Row(Modifier.fillMaxWidth().padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            T("🛒 Aus dem Supermarkt", 16, s.ink, FontWeight.Bold, Modifier.weight(1f), lines = 1)
            if (f.all || f.more) T(if (f.all) "weniger" else "mehr zeigen", 15, s.ink, modifier = Modifier.tile(androidx.compose.ui.graphics.Color.Transparent, 10, "Mehr oder weniger Produkte") { f.all = !f.all }.padding(horizontal = 8.dp, vertical = 11.dp))
        }
        if (list.isEmpty()) Nothing(s, "Bei ${f.chosen} nichts gefunden")
        else Hits(s, f.shown) { row(it) }
    }
    // nichts dabei: online nachsehen oder den Strichcode scannen
    if (list.isEmpty() && q.length >= 3) {
        f.web?.takeIf { it.isNotEmpty() }?.let { l -> Hits(s, l) { row(it) } }
        Column(Modifier.fillMaxWidth().tile(s.card, s.radius).padding(horizontal = 12.dp, vertical = 3.dp)) {
            online?.let { OnlineRow(q, it, f.web, { r -> f.web = r }) { icon, title, sub, on, go -> HitRow(s, title, icon, { Small(s, sub) }, plus = false, onClick = if (on) go else ({})) } }
            HitRow(s, "Barcode scannen", "🏷️", { Small(s, "oder die Nährwerttabelle fotografieren") }, plus = false, onClick = scan)
        }
    }
}

@Composable
private fun Label(s: Skin, text: String) = T(text, 16, s.ink, FontWeight.Bold, Modifier.padding(start = 6.dp, top = 2.dp), lines = 1)

@Composable
private fun Small(s: Skin, text: String, lines: Int = 1) { if (text.isNotEmpty()) T(text, 14, s.mute, FontWeight.Medium, lines = lines) }

@Composable
private fun <A> Hits(s: Skin, list: List<A>, row: @Composable (A) -> Unit) = Column(Modifier.fillMaxWidth().tile(s.card, s.radius).padding(horizontal = 12.dp, vertical = 3.dp)) {
    list.forEachIndexed { i, r -> if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(s.line)); row(r) }
}

/** Sonst stünde bei Skyr ein Stück Käse und bei „Skyr Heidelbeere“ ein Apfel. */
internal val BOWL = Regex("skyr|joghurt|quark(?!bäll)", RegexOption.IGNORE_CASE)

@Composable
private fun HitRow(s: Skin, title: String, icon: String? = null, sub: @Composable () -> Unit, plus: Boolean = true, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().tile(androidx.compose.ui.graphics.Color.Transparent, 8, title, onClick).heightIn(min = 54.dp).padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        val bowl = remember(title) { BOWL.containsMatchIn(title) }
        if (icon == null && !bowl && dishArt(title) != null) Dish(title, 38)
        else Box(Modifier.size(38.dp).tile(s.ink.copy(alpha = .09f), 19), contentAlignment = Alignment.Center) {
            T(icon ?: if (bowl) "🥣" else remember(title) { dishEmoji(title).takeIf { it != dishEmoji("") } ?: "🛒" }, 18)
        }
        Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
            T(title, 16.5, s.ink, lines = 2, line = 19)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) { sub() }
        }
        if (plus) Box(Modifier.size(32.dp).tile(s.accent, 16), contentAlignment = Alignment.Center) { Ic(Icons.Rounded.Add, 22, s.onAccent) }
    }
