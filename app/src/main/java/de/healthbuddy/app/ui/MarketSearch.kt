package de.healthbuddy.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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

/**
 * Abschnitt „Aus dem Supermarkt“ unter den allgemeinen Treffern. Die stehen immer darüber, deshalb
 * bleiben „Milch“ und „Gouda“ auch neben hunderten Markenprodukten sichtbar.
 */
@Composable
internal fun MarketSection(q: String, market: Market, own: List<OwnFood>, others: Int, preview: Boolean = false, onPick: (Product) -> Unit) {
    val typed = remember(q) { Products.shopIn(q) }
    // selbst gewählter Händler; „lidl skyr“ wählt ihn schon beim Tippen
    var chosen by remember(typed) { mutableStateOf(typed) }
    var all by remember(q) { mutableStateOf(false) }
    var web by remember(q) { mutableStateOf<List<Product>?>(null) }
    val products = market.products
    val known = remember(own) { own.map { it.code.trimStart('0') }.filter { it.isNotEmpty() }.toSet() }
    fun find(): List<Product> {
        val max = if (all) LONG else if (others == 0) SHORT + 2 else SHORT
        // einen mehr holen: daran sieht man, ob „alle ansehen“ etwas bringt
        return products?.search(q, max + 1 + known.size.coerceAtMost(10), chosen).orEmpty().filter { it.code !in known }.take(max + 1)
    }
    val hits by produceState<List<Product>?>(if (preview) find() else null, q, chosen, all, products, known) {
        if (!preview) {
            delay(120)
            value = withContext(Dispatchers.Default) { find() }
        }
    }
    val list = hits ?: return
    val max = if (all) LONG else if (others == 0) SHORT + 2 else SHORT
    if (list.isNotEmpty() || (chosen != null && products != null)) {
        if (others > 0) Line()
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("🛒 Aus dem Supermarkt", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = BrownDark, modifier = Modifier.weight(1f))
            if (all || list.size > max) Text(
                if (all) "weniger" else "mehr zeigen", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = BrownDark,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { all = !all }.padding(horizontal = 10.dp, vertical = 14.dp),
            ) else Spacer(Modifier.heightIn(min = 40.dp))
        }
        Row(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (listOf<String?>(null) + Products.SHOPS).forEach { s ->
                val on = chosen == s
                Box(
                    Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(14.dp)).background(if (on) Palette.Food else Color.White)
                        .clickable(onClickLabel = "Nur ${s ?: "alle Händler"} zeigen") { chosen = s }.padding(horizontal = 13.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(s ?: "Alle", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (on) Color.White else BrownDark) }
            }
        }
        list.take(max).forEach { ProductRow(it) { onPick(it) } }
        if (list.isEmpty()) Text("Bei $chosen nichts gefunden", fontSize = 13.sp, color = Brown, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
    }
    if (list.isEmpty() && q.length >= 3) {
        if (others == 0 && chosen == null) Text(
            "Auf dem Handy nichts gefunden", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = BrownDark, modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 2.dp),
        )
        market.online?.let { OnlineRow(q, it, web) { r -> web = r } }
        web?.forEach { ProductRow(it) { onPick(it) } }
        market.onScan?.let { ActionRow("🏷️", "Barcode scannen", "oder die Nährwerttabelle fotografieren", onClick = it) }
    }
    if (list.isNotEmpty()) Line()
}

/** Fragt Open Food Facts erst nach dem Antippen: Suchen bei jedem Buchstaben verbieten deren Regeln. */
@Composable
private fun OnlineRow(q: String, search: suspend (String) -> List<Product>?, result: List<Product>?, onResult: (List<Product>) -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember(q) { mutableStateOf(false) }
    var offline by remember(q) { mutableStateOf(false) }
    if (result?.isNotEmpty() == true) return
    ActionRow(
        "🌐", if (busy) "Ich suche …" else "Im Internet suchen",
        when {
            result != null -> "Auch dort nichts gefunden"
            offline -> "Gerade nicht erreichbar, tippe für einen neuen Versuch"
            else -> "bei Open Food Facts"
        },
        enabled = !busy && result == null,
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
            Text(p.name, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, maxLines = 2, lineHeight = 18.sp, overflow = TextOverflow.Ellipsis)
            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                p.shops.forEach { ShopTag(it) }
                Text(
                    listOfNotNull(
                        // je 100 g wie bei den allgemeinen Treffern darüber; vorne, damit es nie abgeschnitten wird
                        "${p.kcal.roundToInt()} kcal",
                        p.brand.takeIf { b -> b.isNotBlank() && b !in p.shops },
                        p.packG.takeIf { it > 0 }?.let { "${it.roundToInt()} ${p.unit}" },
                    ).joinToString(" · "),
                    fontSize = 11.5.sp, color = Brown, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (p.proteinG * g / 100 >= 0.5) Column(Modifier.padding(start = 8.dp), horizontalAlignment = Alignment.End) {
            ProteinPill(p.kcal * g / 100, p.proteinG * g / 100, dark = false)
            Text("🥚 ${(p.proteinG * g / 100).roundToInt()} g je ${g.roundToInt()} ${p.unit}", fontSize = 11.sp, color = Brown, maxLines = 1)
        }
    }
}

@Composable
private fun ShopTag(shop: String) = Text(
    shop, color = Color.White, fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.ExtraBold,
    modifier = Modifier.clip(RoundedCornerShape(6.dp))
        .background(when (shop) { "Lidl" -> Color(0xFF0B57A4); "Aldi" -> Color(0xFF1C3F72); else -> Color(0xFFB3122A) }).padding(horizontal = 6.dp, vertical = 1.dp),
)

/** Einstellungen: was auf dem Handy liegt, Quelle und Lizenz. */
@Composable
internal fun ProductsCard(state: ProductStore.State, count: Int, date: String?, sizeMb: Double, onRefresh: () -> Unit, onSource: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("🛒  Supermarkt-Produkte", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text(
                if (count > 0) "%,d Produkte auf dem Handy, Stand %s, %.1f MB".format(java.util.Locale.GERMANY, count, date?.let(::germanDate).orEmpty(), sizeMb)
                else "Noch nicht auf dem Handy. Damit findest du beim Tippen auch Marken und Produkte von Lidl, Aldi und Rewe.",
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
