package de.healthbuddy.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.food.Bakery
import de.healthbuddy.app.food.OwnFood
import de.healthbuddy.app.food.Portions
import de.healthbuddy.app.food.Product
import de.healthbuddy.app.food.ProductStore
import de.healthbuddy.app.food.Products
import de.healthbuddy.app.food.Protein
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Was die Suche beim Tippen für Supermarkt-Produkte braucht. */
class Market(
    val products: Products?,
    /** Open Food Facts im Netz fragen, nur auf Antippen; null = nicht erreichbar. Läuft im Hintergrund. */
    val online: (suspend (String) -> List<Product>?)? = null,
    val onScan: (() -> Unit)? = null,
)

private val Brown = Color(0xFF8A5A3C)
private val BrownDark = Color(0xFF6B3A1E)
private const val SHORT = 3
private const val LONG = 40

/** Treffer und gewählter Händler, gemeinsam für das Eintragen-Fenster und die Essensseiten der Designs. */
@androidx.compose.runtime.Stable
internal class MarketFinder(typed: String?, private val few: Int, val ready: Boolean, before: List<Product>?) {
    /** Selbst gewählter Händler; „lidl skyr“ wählt ihn schon beim Tippen. */
    var chosen by mutableStateOf(typed)
    var all by mutableStateOf(false)
    /** Treffer aus dem Netz, null = noch nicht gesucht. */
    var web by mutableStateOf<List<Product>?>(null)
    /** null = sucht noch; bis dahin stehen die vorigen Treffer da, damit nichts flackert. Einer mehr als gezeigt wird: daran sieht man, ob „mehr zeigen“ etwas bringt. */
    var hits by mutableStateOf(before)
    val max: Int get() = if (all) LONG else few
    val shown: List<Product> get() = hits.orEmpty().take(max)
    val more: Boolean get() = hits.orEmpty().size > max
    val filtering: Boolean get() = chosen != null && ready
}

@Composable
internal fun rememberMarketFinder(q: String, market: Market, own: List<OwnFood>, others: Int, preview: Boolean = false): MarketFinder {
    val typed = remember(q) { Products.shopIn(q) ?: Bakery.SHOP.takeIf { Bakery.asked(q) } }
    val products = market.products
    val few = if (others == 0) SHORT + 2 else SHORT
    // Händler bleibt beim Weitertippen gewählt, alles andere beginnt mit jedem Text neu
    val last = remember { arrayOf<List<Product>?>(null) }
    var keep by remember(typed) { mutableStateOf(typed) }
    val f = remember(q, typed, few, products) { MarketFinder(keep, few, products != null, last[0]) }
    val known = remember(own) { own.map { it.code.trimStart('0') }.filter { it.isNotEmpty() }.toSet() }
    // Loses vom Bäcker steht nicht in der Produktliste, das zeigen die Seiten selbst
    fun find() = if (f.chosen == Bakery.SHOP) emptyList() else products?.search(q, f.max + 1 + known.size.coerceAtMost(10), f.chosen).orEmpty().filter { it.code !in known }.take(f.max + 1)
    if (preview && f.hits == null) f.hits = find()
    LaunchedEffect(f, f.chosen, f.all, known) {
        keep = f.chosen
        if (!preview) {
            delay(120)
            f.hits = withContext(Dispatchers.Default) { find() }
            last[0] = f.hits
        }
    }
    return f
}

/**
 * Abschnitt „Aus dem Supermarkt“ unter den allgemeinen Treffern. Die stehen immer darüber, deshalb
 * bleiben „Milch“ und „Gouda“ auch neben hunderten Markenprodukten sichtbar.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MarketSection(q: String, market: Market, own: List<OwnFood>, others: Int, preview: Boolean = false, onPick: (Product) -> Unit) {
    val f = rememberMarketFinder(q, market, own, others, preview)
    val baked = remember(q, f.chosen, own) { bakedFor(q, f.chosen, own) }
    val list = f.hits ?: return
    val bakery = f.chosen == Bakery.SHOP
    if (baked.isNotEmpty() && !bakery) {
        if (others > 0) Line()
        Text("🥐 Vom Bäcker", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = BrownDark, modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 4.dp))
        baked.forEach { ProductRow(it) { onPick(it) } }
    }
    if (list.isNotEmpty() || f.filtering || bakery) {
        if (others > 0 || baked.isNotEmpty()) Line()
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (bakery) "🥐 Vom Bäcker" else "🛒 Aus dem Supermarkt", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = BrownDark, modifier = Modifier.weight(1f))
            if (f.all || f.more) Text(
                if (f.all) "weniger" else "mehr zeigen", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = BrownDark,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { f.all = !f.all }.padding(horizontal = 10.dp, vertical = 14.dp),
            ) else Spacer(Modifier.heightIn(min = 40.dp))
        }
        FlowRow(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            (listOf<String?>(null) + Products.SHOPS + Bakery.SHOP).forEach { s ->
                val on = f.chosen == s
                Box(
                    Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(14.dp)).background(if (on) Palette.Food else Color.White)
                        .clickable(onClickLabel = "Nur ${s ?: "alle Händler"} zeigen") { f.chosen = s }.padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(s ?: "Alle", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (on) Color.White else BrownDark) }
            }
        }
        if (bakery) baked.forEach { ProductRow(it) { onPick(it) } }
        f.shown.forEach { ProductRow(it) { onPick(it) } }
        if (list.isEmpty() && baked.isEmpty()) Text(if (bakery) "Beim Bäcker nichts gefunden" else "Bei ${f.chosen} nichts gefunden", fontSize = 13.sp, color = Brown, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
    }
    if (list.isEmpty() && !bakery && q.length >= 3) {
        if (others == 0 && baked.isEmpty() && f.chosen == null) Text(
            "Auf dem Handy nichts gefunden", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = BrownDark, modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 2.dp),
        )
        market.online?.let { OnlineRow(q, it, f.web, { r -> f.web = r }) }
        f.web?.forEach { ProductRow(it) { onPick(it) } }
        market.onScan?.let { ActionRow("🏷️", "Barcode scannen", "oder die Nährwerttabelle fotografieren", onClick = it) }
    }
    if (list.isNotEmpty()) Line()
}

/** Treffer vom Bäcker: bei „Alle“ wenige, bei einem Laden keine, bei „Bäcker“ alle. Schon Gemerktes steht weiter oben. */
internal fun bakedFor(q: String, chosen: String?, own: List<OwnFood>): List<Product> {
    if (chosen != null && chosen != Bakery.SHOP) return emptyList()
    val have = own.map { it.key }.toSet()
    return Bakery.search(q, 200).filter { chosen != null || de.healthbuddy.app.food.OwnFoods.key(it.name) !in have }.take(if (chosen != null) 200 else if (Bakery.meant(q)) 3 else 2)
}

/** Fragt Open Food Facts erst nach dem Antippen: Suchen bei jedem Buchstaben verbieten deren Regeln. */
@Composable
internal fun OnlineRow(
    q: String, search: suspend (String) -> List<Product>?, result: List<Product>?, onResult: (List<Product>) -> Unit,
    row: @Composable (icon: String, title: String, sub: String, enabled: Boolean, onClick: () -> Unit) -> Unit = { i, t, s, e, c -> ActionRow(i, t, s, e, c) },
) {
    val scope = rememberCoroutineScope()
    var busy by remember(q) { mutableStateOf(false) }
    var offline by remember(q) { mutableStateOf(false) }
    if (result?.isNotEmpty() == true) return
    row(
        "🌐", if (busy) "Ich suche …" else "Im Internet suchen",
        when {
            result != null -> "Auch dort nichts gefunden"
            offline -> "Gerade nicht erreichbar, tippe für einen neuen Versuch"
            else -> "bei Open Food Facts"
        },
        !busy && result == null,
    ) {
        busy = true; offline = false
        scope.launch {
            val r = search(q)
            busy = false
            if (r == null) offline = true else onResult(r)
        }
    }
}

@Composable
private fun Line() = HorizontalDivider(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), color = Color(0xFFF0DCCF))

@Composable
private fun ActionRow(icon: String, title: String, sub: String, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(Color(0xFFFFE6D6)), contentAlignment = Alignment.Center) { Text(icon, fontSize = 17.sp) }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
            Text(sub, fontSize = 11.5.sp, color = Brown)
        }
    }
}

@Composable
private fun ProductRow(p: Product, onClick: () -> Unit) {
    val g = remember(p) { p.usualG ?: Protein.usualGrams(p.name) }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(Color(0xFFFFE6D6)), contentAlignment = Alignment.Center) {
            Text(remember(p.name) { Portions.unitsFor(p.name).firstOrNull()?.emoji?.takeIf { it.isNotBlank() } ?: dishEmoji(p.name).takeIf { it != dishEmoji("") } ?: "🛒" }, fontSize = 17.sp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            FitText(p.name, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, maxLines = 2, lineHeight = 18.sp)
            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                p.shops.forEach { ShopTag(it) }
                FitText(
                    listOfNotNull(
                        // je 100 g wie bei den allgemeinen Treffern darüber; vorne, damit es nie abgeschnitten wird
                        "${p.kcal.roundToInt()} kcal",
                        p.brand.takeIf { b -> b.isNotBlank() && b !in p.shops },
                        p.packG.takeIf { it > 0 }?.let { "${it.roundToInt()} ${p.unit}" },
                    ).joinToString(" · "),
                    fontSize = 11.5.sp, color = Brown, maxLines = 1,
                )
            }
        }
        if (p.proteinG * g / 100 >= 0.5) Column(Modifier.padding(start = 8.dp), horizontalAlignment = Alignment.End) {
            ProteinPill(p.kcal * g / 100, p.proteinG * g / 100, dark = false)
            FitText("🥚 ${(p.proteinG * g / 100).roundToInt()} g je ${g.roundToInt()} ${p.unit}", fontSize = 11.sp, color = Brown, maxLines = 1)
        }
    }
}

@Composable
internal fun ShopTag(shop: String) = Text(
    shop, color = when (shop) { "Netto" -> Color(0xFF1A1A1A); "Edeka" -> Color(0xFFFFE600); else -> Color.White }, fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.ExtraBold,
    modifier = Modifier.clip(RoundedCornerShape(6.dp))
        .background(when (shop) { "Lidl" -> Color(0xFF0B57A4); "Aldi" -> Color(0xFF1C3F72); "Penny" -> Color(0xFFD5121E); "Netto" -> Color(0xFFFFDD00); "Edeka" -> Color(0xFF1B5FAA); Bakery.SHOP -> Color(0xFF8A5A3C); else -> Color(0xFF8E1024) }).padding(horizontal = 6.dp, vertical = 1.dp),
)

/** Einstellungen: was auf dem Handy liegt, Quelle und Lizenz. */
@Composable
internal fun ProductsCard(state: ProductStore.State, count: Int, date: String?, sizeMb: Double, onRefresh: () -> Unit, onSource: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("🛒  Supermarkt-Produkte", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text(
                if (count > 0) "%,d Produkte auf dem Handy, Stand %s, %.1f MB".format(java.util.Locale.GERMANY, count, date?.let(::germanDate).orEmpty(), sizeMb)
                else "Noch nicht auf dem Handy. Damit findest du beim Tippen auch Marken und Produkte von Lidl, Aldi, Rewe, Penny, Netto und Edeka.",
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp),
            )
            when (state) {
                is ProductStore.State.Loading -> LinearProgressIndicator({ state.part.coerceIn(0f, 1f) }, Modifier.fillMaxWidth().padding(top = 12.dp))
                is ProductStore.State.Failed -> Text(state.message, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
                else -> Unit
            }
            OutlinedButton(onRefresh, Modifier.fillMaxWidth().padding(top = 8.dp), enabled = state !is ProductStore.State.Loading) {
                Text(if (state is ProductStore.State.Loading) "Wird geladen …" else if (count > 0) "Jetzt aktualisieren" else "Jetzt laden")
            }
            Text(
                "Quelle: Open Food Facts, Lizenz ODbL. Freiwillige pflegen die Daten, einzelne Werte können falsch oder alt sein. Antippen für Quelle und Lizenz.",
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onSource).padding(vertical = 8.dp),
            )
        }
    }
}

private fun germanDate(iso: String): String = runCatching {
    java.time.LocalDate.parse(iso).format(java.time.format.DateTimeFormatter.ofPattern("d.M.yyyy"))
}.getOrDefault(iso)
