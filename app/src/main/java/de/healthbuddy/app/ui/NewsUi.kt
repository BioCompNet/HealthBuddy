package de.healthbuddy.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.MainViewModel
import de.healthbuddy.app.update.Changelog
import de.healthbuddy.app.update.NewsItem
import de.healthbuddy.app.update.NewsTarget
import java.time.format.DateTimeFormatter
import java.util.Locale

private val newsDay = DateTimeFormatter.ofPattern("d. MMMM", Locale.GERMAN)
private val NewTint = Color(0xFFDDF4E8)
private val NewInk = Color(0xFF1C6B46)

/** So viele Punkte zeigt das Fenster höchstens, der Rest steht in der Liste. */
private const val WINDOW_ITEMS = 3

@Composable
private fun NewsImage(res: Int, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Image(
        painterResource(res), contentDescription = null, contentScale = ContentScale.Crop, alignment = Alignment.TopCenter,
        modifier = modifier.fillMaxWidth().aspectRatio(1.7f).clip(shape).border(BorderStroke(1.dp, Color(0xFFE3DDEF)), shape),
    )
}

@Composable
private fun NewsRow(item: NewsItem, arrow: String, color: Color, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = label, onClick = onClick).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(item.emoji, Modifier.width(32.dp), fontSize = 19.sp)
        Text(item.title, Modifier.weight(1f).padding(vertical = 6.dp), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = color)
        Text(arrow, Modifier.width(22.dp), fontSize = 18.sp, color = color.copy(alpha = 0.55f), textAlign = TextAlign.End)
    }
}

/** Einmal nach einem Update: ein Bild und höchstens drei Punkte. */
@Composable
internal fun NewsWindow(items: List<NewsItem>, onClose: () -> Unit, onItem: (NewsItem) -> Unit, onAll: () -> Unit) {
    WindowFrame("✨ Das ist neu", onClose, "Seit deinem letzten Update") {
        // Neuerungen mit Bild zuerst, das Bild gehört zum obersten Punkt
        val shown = items.sortedBy { it.image == null }.take(WINDOW_ITEMS)
        shown.firstOrNull()?.image?.let {
            NewsImage(it, Modifier.padding(top = 12.dp).clickable(onClickLabel = "Mehr dazu") { onItem(shown.first()) })
        }
        Column(Modifier.padding(top = 6.dp)) {
            shown.forEachIndexed { i, n ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                NewsRow(n, "›", MaterialTheme.colorScheme.onSurface, "Mehr dazu") { onItem(n) }
            }
        }
        MainButton("Alles klar", onClick = onClose)
        TextButton(onAll, Modifier.fillMaxWidth()) { Text("Alle Neuerungen ansehen", fontWeight = FontWeight.Bold) }
    }
}

/** Alles, was dazugekommen ist, nach Datum. Ein Tipp klappt Erklärung und Bild auf. */
@Composable
internal fun NewsPage(items: List<NewsItem>, fresh: Set<String>, initialOpen: String?, onBack: () -> Unit, onTry: (NewsTarget) -> Unit) {
    var open by rememberSaveable { mutableStateOf(initialOpen) }
    var scrolled by rememberSaveable { mutableStateOf(initialOpen == null) }
    val bring = remember { BringIntoViewRequester() }
    LaunchedEffect(Unit) { if (!scrolled) { androidx.compose.runtime.withFrameNanos { }; bring.bringIntoView(); scrolled = true } }
    FeaturePage("Was ist neu?", "Alles, was dazugekommen ist", Color(0xFF26807A), Color(0xFF2E8A5E), onBack) {
        items.groupBy { it.date }.forEach { (date, news) ->
            Row(Modifier.padding(start = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(date.format(newsDay), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PageSoft)
                if (news.any { it.id in fresh }) Text(
                    "neu", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = NewInk,
                    modifier = Modifier.padding(start = 8.dp).background(NewTint, RoundedCornerShape(9.dp)).padding(horizontal = 8.dp),
                )
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).padding(horizontal = 14.dp, vertical = 2.dp)) {
                news.forEachIndexed { i, n ->
                    if (i > 0) HorizontalDivider(color = Color(0xFFECE6F5))
                    val isOpen = open == n.id
                    Column(if (n.id == initialOpen) Modifier.bringIntoViewRequester(bring) else Modifier) {
                        NewsRow(n, if (isOpen) "⌄" else "›", PageInk, if (isOpen) "Zuklappen" else "Aufklappen") { open = if (isOpen) null else n.id }
                        if (isOpen) {
                            Text(n.text, fontSize = 14.sp, lineHeight = 20.sp, color = PageInk)
                            n.target?.let { t ->
                                TextButton(
                                    { onTry(t) }, Modifier.padding(top = 6.dp),
                                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(containerColor = NewTint, contentColor = NewInk),
                                ) { Text("Ausprobieren", fontWeight = FontWeight.Bold) }
                            }
                            n.image?.let { NewsImage(it, Modifier.padding(top = 8.dp)) }
                            androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 12.dp))
                        }
                    }
                }
            }
        }
    }
}

/** „Ausprobieren“: dorthin springen, wo es die Funktion gibt. Zurück führt wieder zur Liste. */
internal fun tryNews(vm: MainViewModel, context: android.content.Context, target: NewsTarget) {
    when (target) {
        NewsTarget.FRIDGE, NewsTarget.SUGGEST -> { vm.jumpTo(0); vm.suggestOpen = true }
        NewsTarget.SCAN -> { vm.jumpTo(0); vm.forgetMeal(); startBarcodeScan(context) { vm.scanned(it) } }
        NewsTarget.RECIPES -> { vm.jumpTo(0); vm.recipesOpen = true }
        NewsTarget.COACH -> vm.openDetail("coach")
        NewsTarget.SPORT_CREDIT -> vm.jumpTo(3, "sport")
        NewsTarget.DESIGN -> vm.jumpTo(3, "design")
        NewsTarget.GROQ -> vm.window = InfoWindow.Guide()
        NewsTarget.UPDATE -> vm.jumpTo(3, "update")
        NewsTarget.BACKUP -> vm.jumpTo(3, "backup")
        NewsTarget.WEIGHT -> vm.window = InfoWindow.Weight
        NewsTarget.PROTEIN -> vm.openDetail("protein")
        NewsTarget.TREND -> vm.openDetail("trend")
        NewsTarget.FASTING -> vm.openDetail("fasting")
        NewsTarget.PHOTOS, NewsTarget.BODY -> vm.jumpTo(2)
        NewsTarget.RECOVERY -> vm.openDetail("recovery")
        NewsTarget.WEEK -> vm.openDetail("week")
        NewsTarget.GYM -> vm.openDetail("gym")
        NewsTarget.START -> vm.openDetail(pageFor("start"))
        NewsTarget.STRETCH -> vm.openDetail("stretch")
        NewsTarget.TRAINER -> vm.openDetail("run")
        NewsTarget.MOOD -> vm.openDetail("mood")
        NewsTarget.CYCLE -> vm.openDetail(if (vm.cycle() != null) "cycle" else "mindata")
        NewsTarget.WATER -> vm.window = InfoWindow.Water
    }
}

/** Seite „Was ist neu?“; [which] ist "news" oder "news:<id>" mit schon aufgeklapptem Punkt. */
@Composable
internal fun NewsDetail(vm: MainViewModel, which: String) {
    val context = androidx.compose.ui.platform.LocalContext.current
    NewsPage(
        Changelog.items, vm.news.fresh.map { it.id }.toSet(), which.substringAfter("news:", "").ifEmpty { null },
        onBack = vm::back, onTry = { tryNews(vm, context, it) },
    )
}
