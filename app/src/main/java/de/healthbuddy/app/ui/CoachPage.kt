package de.healthbuddy.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.healthbuddy.app.coach.ChatMessage

private val CoachTop = Color(0xFF11998E)
private val CoachBottom = Color(0xFF38EF7D)
private val CoachBubble = Color(0xFFE8F8F1)
private val UserBubble = Color(0xFF6B5BE0)

/** KI-Coach: Fragen zu den eigenen Daten, Antworten mit deinen Zahlen. */
@Composable
internal fun CoachContent(
    messages: List<ChatMessage>,
    busy: Boolean,
    starters: List<String>,
    provider: String,
    onAsk: (String) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
    initialInput: String = "",
) {
    var input by rememberSaveable { mutableStateOf(initialInput) }
    val list = rememberLazyListState()
    LaunchedEffect(messages.size, busy) { if (messages.isNotEmpty()) list.animateScrollToItem(messages.size + (if (busy) 1 else 0)) }
    Column(Modifier.fillMaxSize().background(PageBg).imePadding()) {
        PageHeader(
            "Dein Coach", "Fragt mit deinen eigenen Daten · $provider", CoachTop, CoachBottom, onBack,
            trailing = { if (messages.isNotEmpty()) TextButton(onClick = onClear) { Text("Neu", color = Color.White) } },
        )
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(), state = list,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Bubble(
                    ChatMessage(false, "Hallo! Ich kenne dein Essen, Gewicht, Schlaf und Sport der letzten Wochen. Frag mich, was du wissen möchtest."),
                )
            }
            items(messages) { Bubble(it) }
            if (busy) item { Bubble(ChatMessage(false, "Ich schaue mir deine Daten an …"), thinking = true) }
        }
        Column(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().padding(top = 8.dp, bottom = 8.dp)) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                starters.forEach { s ->
                    Text(
                        s, fontSize = 12.5.sp, color = Color(0xFF0B6E5F), fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xFFE3F7EF))
                            .clickable(enabled = !busy) { onAsk(s) }.padding(horizontal = 12.dp, vertical = 9.dp),
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f),
                    placeholder = { Text("Frag deinen Coach …") }, maxLines = 4, shape = RoundedCornerShape(22.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CoachTop),
                )
                Box(
                    Modifier.padding(start = 8.dp).size(48.dp).clip(CircleShape)
                        .background(Brush.linearGradient(if (input.isBlank() || busy) listOf(Color(0xFFCFCBE0), Color(0xFFCFCBE0)) else listOf(CoachTop, CoachBottom)))
                        .clickable(enabled = input.isNotBlank() && !busy, onClickLabel = "Senden") { onAsk(input); input = "" },
                    contentAlignment = Alignment.Center,
                ) { Text("➤", color = Color.White, fontSize = 20.sp) }
            }
        }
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
            Text("„Warum nehme ich diese Woche nicht ab?“", fontSize = 12.sp, color = PageSoft)
        }
        Text("›", fontSize = 26.sp, color = CoachTop)
    }
}
