package de.healthbuddy.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.coach.ChatMessage
import de.healthbuddy.app.coach.Coach
import de.healthbuddy.app.coach.CoachTopic
import de.healthbuddy.app.coach.Source

private val CoachTop = Color(0xFF11998E)
private val CoachBottom = Color(0xFF38EF7D)
private val CoachBubble = Color(0xFFE8F8F1)
private val UserBubble = Color(0xFF6B5BE0)

/** Farben eines Fachgebiets: kräftig für Nummern, hell für Flächen. */
private data class TopicTint(val strong: Color, val soft: Color)

private fun tint(t: CoachTopic) = when (t) {
    CoachTopic.NUTRITION -> TopicTint(Color(0xFF1F8A5B), Color(0xFFE3F7EF))
    CoachTopic.FITNESS -> TopicTint(Color(0xFFA86A12), Color(0xFFFFF3C9))
    CoachTopic.SLEEP -> TopicTint(Color(0xFF4A63D0), Color(0xFFE4E9FF))
    CoachTopic.HEALTH -> TopicTint(Color(0xFFC2476B), Color(0xFFFDE6EC))
    CoachTopic.ROUTINE -> TopicTint(Color(0xFFC95F28), Color(0xFFFFEBDD))
    CoachTopic.GENERAL -> TopicTint(CoachTop, CoachBubble)
}

/** KI-Coach: Fragen zu Ernährung, Fitness, Schlaf, Gesundheit und Routine, mit geprüften Regeln und eigenen Daten. */
@Composable
internal fun CoachContent(
    messages: List<ChatMessage>,
    busy: Boolean,
    provider: String,
    gain: Boolean,
    teen: Boolean,
    onAsk: (String) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
    initialInput: String = "",
    onSpeak: () -> Unit = {},
) {
    var input by rememberSaveable { mutableStateOf(initialInput) }
    var picked by rememberSaveable { mutableStateOf<CoachTopic?>(null) }
    var sources by remember { mutableStateOf<List<Source>?>(null) }
    val list = rememberLazyListState()
    // Zur neuen Frage springen, damit eine lange Antwort von oben gelesen wird
    LaunchedEffect(messages.size, busy) {
        if (messages.isNotEmpty()) {
            val q = messages.indexOfLast { it.fromUser }
            list.animateScrollToItem(if (q >= 0) q else messages.size - 1)
        }
    }
    val last = messages.lastOrNull { !it.fromUser }?.takeIf { it.topic.isNotEmpty() }?.coachTopic
    val subtitle = if (messages.isEmpty() || last == null || last == CoachTopic.GENERAL) "Ernährung, Fitness, Schlaf, Gesundheit · $provider" else "Thema: ${last.label} · $provider"
    Column(Modifier.fillMaxSize().background(PageBg).imePadding()) {
        PageHeader(
            "Dein Coach", subtitle, CoachTop, CoachBottom, onBack,
            trailing = { if (messages.isNotEmpty()) TextButton(onClick = { picked = null; onClear() }) { Text("Neu", color = Color.White) } },
        )
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(), state = list,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (messages.isEmpty()) {
                item { CoachStart(picked, gain, teen, busy, { picked = if (picked == it) null else it }, onAsk) }
            }
            itemsIndexed(messages) { i, m ->
                if (m.answer != null) AnswerCard(m, i == messages.lastIndex && !busy, onAsk) { sources = it } else Bubble(m)
            }
            if (busy) item { Bubble(ChatMessage(false, "Ich schaue mir deine Daten an …"), thinking = true) }
        }
        Row(
            Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f),
                placeholder = { Text("Frag, was du wissen willst …") }, maxLines = 4, shape = RoundedCornerShape(22.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CoachTop),
            )
            // leeres Feld: sprechen, sonst senden
            val speak = input.isBlank()
            Box(
                Modifier.padding(start = 8.dp).size(48.dp).clip(CircleShape)
                    .background(Brush.linearGradient(if (busy) listOf(Color(0xFFCFCBE0), Color(0xFFCFCBE0)) else listOf(CoachTop, CoachBottom)))
                    .clickable(enabled = !busy, onClickLabel = if (speak) "Frage sagen" else "Senden") { if (speak) onSpeak() else { onAsk(input); input = "" } },
                contentAlignment = Alignment.Center,
            ) { if (speak) Icon(Icons.Default.Mic, "Frage sagen", Modifier.size(25.dp), tint = Color.White) else Text("➤", color = Color.White, fontSize = 20.sp) }
        }
    }
    sources?.let { s ->
        AlertDialog(
            onDismissRequest = { sources = null },
            confirmButton = { TextButton(onClick = { sources = null }) { Text("Schließen") } },
            title = { Text("Worauf sich das stützt", fontSize = 19.sp, fontWeight = FontWeight.Bold) },
            text = { SourceList(s) },
        )
    }
}

/** Startseite: Gebiete als Kacheln (antippen zeigt passende Fragen) und Beispielfragen. */
@Composable
private fun CoachStart(picked: CoachTopic?, gain: Boolean, teen: Boolean, busy: Boolean, onPick: (CoachTopic) -> Unit, onAsk: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(
            "Frag einfach los. Ich erkenne das Thema und antworte mit geprüftem Fachwissen und deinen Daten.",
            fontSize = 14.sp, lineHeight = 20.sp, color = PageInk,
        )
        listOf(
            listOf(CoachTopic.NUTRITION, CoachTopic.FITNESS), listOf(CoachTopic.SLEEP, CoachTopic.HEALTH), listOf(CoachTopic.ROUTINE),
        ).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                row.forEach { t ->
                    val c = tint(t)
                    Row(
                        Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(18.dp)).background(c.soft)
                            .then(if (picked == t) Modifier.border(2.dp, c.strong, RoundedCornerShape(18.dp)) else Modifier)
                            .clickable(onClickLabel = "Fragen zu ${t.label}") { onPick(t) }.padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(t.emoji, fontSize = 23.sp)
                        Spacer(Modifier.size(9.dp))
                        Column {
                            Text(t.label, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = PageInk)
                            Text(t.blurb, fontSize = 11.5.sp, lineHeight = 15.sp, color = PageSoft)
                        }
                    }
                }
            }
        }
        Text(if (picked == null) "Zum Antippen" else "Fragen zu ${picked.label}", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = PageSoft, modifier = Modifier.padding(top = 3.dp))
        Coach.starters(picked, gain, teen).forEach { q ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Color.White)
                    .clickable(enabled = !busy, onClickLabel = "Fragen") { onAsk(q) }.padding(horizontal = 13.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(q, fontSize = 14.sp, color = PageInk, modifier = Modifier.weight(1f))
                Text("›", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = CoachTop)
            }
        }
        Text("Tipps für den Alltag, keine Diagnose. Bei Beschwerden bitte in die Arztpraxis.", fontSize = 12.sp, lineHeight = 16.sp, color = PageSoft)
    }
}

/** Gegliederte Antwort: Kernsatz, Liste, Schritte; Arzt-Hinweis, Quellen und Rückfrage kommen aus der Wissenskarte. */
@Composable
private fun AnswerCard(m: ChatMessage, isLast: Boolean, onAsk: (String) -> Unit, onSources: (List<Source>) -> Unit) {
    val a = m.answer ?: return
    val topic = m.coachTopic
    val c = tint(topic)
    val cards = m.knowledge
    val main = cards.firstOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).padding(horizontal = 14.dp, vertical = 13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(30.dp).clip(CircleShape).background(c.soft), contentAlignment = Alignment.Center) { Text(topic.emoji, fontSize = 15.sp) }
                Spacer(Modifier.size(8.dp))
                Text(topic.expert, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = PageInk)
            }
            Spacer(Modifier.height(8.dp))
            Text(marked(a.lead, c.soft), fontWeight = FontWeight.Bold, fontSize = 15.5.sp, lineHeight = 21.sp, color = PageInk)
            if (a.box.isNotEmpty()) {
                Spacer(Modifier.height(9.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.soft).padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (a.boxTitle.isNotBlank()) Text(marked(a.boxTitle, Color.White), fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = PageInk)
                    a.box.forEach { Text(marked("• $it", Color.White), fontSize = 13.5.sp, lineHeight = 19.sp, color = PageInk) }
                }
            }
            a.steps.forEachIndexed { i, s ->
                Spacer(Modifier.height(9.dp))
                Row {
                    Box(Modifier.size(22.dp).clip(CircleShape).background(c.strong), contentAlignment = Alignment.Center) {
                        Text("${i + 1}", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, lineHeight = 14.sp)
                    }
                    Spacer(Modifier.size(9.dp))
                    Text(
                        buildAnnotatedString {
                            if (s.title.isNotBlank()) {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(marked(s.title, c.soft)) }
                                append(if (s.text.isBlank()) "" else ": ")
                            }
                            append(marked(s.text, c.soft))
                        },
                        fontSize = 14.sp, lineHeight = 19.5.sp, color = PageInk, modifier = Modifier.weight(1f),
                    )
                }
            }
            cards.mapNotNull { it.care }.firstOrNull()?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, fontSize = 12.sp, lineHeight = 16.5.sp, color = PageSoft)
            }
            Spacer(Modifier.height(10.dp))
            val src = cards.flatMap { it.sources }.distinct()
            if (src.isNotEmpty()) {
                Text(
                    if (src.size == 1) "📚 Quelle ansehen ›" else "📚 ${src.size} Quellen ansehen ›",
                    fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0B6E5F),
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFFE3F7EF)).clickable(onClickLabel = "Quellen ansehen") { onSources(src) }
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                )
            } else if (topic == CoachTopic.GENERAL) {
                Text("Aus deinen Daten und allgemeinem KI-Wissen, ohne geprüfte Quelle.", fontSize = 11.5.sp, color = PageSoft)
            }
            if (m.source.isNotBlank()) {
                Spacer(Modifier.height(5.dp))
                Text(m.source, fontSize = 10.5.sp, lineHeight = 14.sp, color = PageSoft)
            }
        }
        if (isLast && main?.followUp != null && main.chips.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text(main.followUp, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = PageInk)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    main.chips.forEach { chip ->
                        FitText(
                            chip.label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0B6E5F), maxLines = 1,
                            modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xFFE3F7EF))
                                .clickable(onClickLabel = chip.question) { onAsk(chip.question) }.padding(horizontal = 12.dp, vertical = 9.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Quellen zum Antippen, öffnen im Browser. */
@Composable
internal fun SourceList(sources: List<Source>) {
    val uri = LocalUriHandler.current
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        sources.forEach { s ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CoachBubble)
                    .clickable(onClickLabel = "Quelle öffnen") { runCatching { uri.openUri(s.url) } }.padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(s.title, fontSize = 13.5.sp, lineHeight = 18.sp, color = PageInk, modifier = Modifier.weight(1f))
                Text("↗", fontSize = 17.sp, color = CoachTop, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

/** **Zahl** aus den eigenen Daten fett und farbig hinterlegt. */
private fun marked(text: String, bg: Color): AnnotatedString = buildAnnotatedString {
    text.split("**").forEachIndexed { i, part ->
        if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.Bold, background = bg)) { append("\u00A0$part\u00A0") } else append(part)
    }
}

@Composable
private fun Bubble(m: ChatMessage, thinking: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.fromUser) Arrangement.End else Arrangement.Start) {
        if (!m.fromUser) {
            Box(Modifier.size(32.dp).clip(CircleShape).background(Brush.linearGradient(listOf(CoachTop, CoachBottom))), contentAlignment = Alignment.Center) {
                Text(if (thinking) "💭" else "🧑‍🏫", fontSize = 16.sp)
            }
            Spacer(Modifier.size(8.dp))
        }
        Column(
            Modifier.widthIn(max = 300.dp).clip(
                RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = if (m.fromUser) 20.dp else 6.dp, bottomEnd = if (m.fromUser) 6.dp else 20.dp),
            ).background(if (m.fromUser) UserBubble else CoachBubble).padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(
                m.text, color = if (m.fromUser) Color.White else PageInk, fontSize = 14.sp, lineHeight = 20.sp,
                fontWeight = if (thinking) FontWeight.Light else FontWeight.Normal,
            )
            if (!m.fromUser && m.source.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(m.source, fontSize = 10.sp, color = PageSoft)
            }
        }
    }
}

/** Kurze, antippbare Karte (Verlauf). */
@Composable
internal fun CoachLinkCard(onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFFE3F7EF), Color(0xFFEFFBE6))))
            .clickable(onClickLabel = "Coach öffnen", onClick = onOpen).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("💬", fontSize = 26.sp)
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Frag deinen Coach", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PageInk)
            Text("Ernährung, Fitness, Schlaf und Gesundheit", fontSize = 12.sp, color = PageSoft)
        }
        Text("›", fontSize = 26.sp, color = CoachTop)
    }
}
