package io.github.salihcimen.kite.ui.screens

import io.github.salihcimen.kite.data.t
import io.github.salihcimen.kite.data.up
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.salihcimen.kite.data.ChatMsg
import io.github.salihcimen.kite.data.ChatState
import io.github.salihcimen.kite.data.LcuState
import io.github.salihcimen.kite.data.Remote
import io.github.salihcimen.kite.ui.components.goldFrame
import io.github.salihcimen.kite.ui.theme.RC
import io.github.salihcimen.kite.ui.theme.body
import io.github.salihcimen.kite.ui.theme.display
import kotlinx.coroutines.launch

/** Unread message count (chat id → messages seen) */
object ChatSeen {
    val seen = mutableStateMapOf<String, Int>()
    fun unread(c: ChatState?): Int {
        if (c == null) return 0
        val n = c.messages.count { it.type != "system" }
        return (n - (seen[c.id] ?: 0)).coerceAtLeast(0)
    }
    fun markRead(c: ChatState?) { if (c != null) seen[c.id] = c.messages.count { it.type != "system" } }
}

fun chatTitle(type: String) = when (type) {
    "championSelect" -> t("Şampiyon Seçimi", "Champ Select")
    "postGame" -> t("Maç Sonu", "Post-Game")
    "customGame" -> t("Özel Oyun Lobisi", "Custom Game Lobby")
    else -> t("Lobi", "Lobby")
}

/** One line like in the client: "Name: message" or a grey system message */
@Composable
fun ChatLine(m: ChatMsg, myPuuid: String?, size: Int = 13) {
    val mine = myPuuid != null && m.fromPuuid == myPuuid
    if (m.type == "system" || m.type == "celebration") {
        Text(m.body, style = body(size.sp, RC.Grey2).copy(fontStyle = FontStyle.Italic), modifier = Modifier.padding(vertical = 1.dp))
        return
    }
    val name = m.fromName.ifBlank { if (mine) t("Sen", "You") else t("Takım arkadaşı", "Teammate") }
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = if (mine) RC.Blue1 else RC.Gold2, fontWeight = FontWeight.SemiBold)) { append(name); append(": ") }
            withStyle(SpanStyle(color = RC.Gold1)) { append(m.body) }
        },
        style = body(size.sp), modifier = Modifier.padding(vertical = 1.dp),
    )
}

/** Message input row (the client's "Type here..." box) */
@Composable
fun ChatInput(chat: ChatState?, modifier: Modifier = Modifier, height: Dp = 40.dp) {
    var text by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val enabled = chat != null
    val send = {
        val t = text.trim()
        if (t.isNotEmpty() && chat != null && !sending) {
            sending = true
            scope.launch {
                Remote.sendChat(chat.id, t).onSuccess { text = "" }
                sending = false
            }
        }
    }
    Row(
        modifier.height(height).background(Color(0xCC010A13)).goldFrame(cut = 0.dp, bg = null, border = Brush.verticalGradient(listOf(RC.Gold5, RC.Gold5)))
            .padding(start = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (text.isEmpty()) Text(if (enabled) t("Buraya yaz...", "Type here...") else t("Sohbet henüz yok", "No chat yet"), style = body(13.sp, RC.Grey2))
            BasicTextField(
                value = text, onValueChange = { if (it.length <= 200) text = it }, enabled = enabled, singleLine = true,
                textStyle = body(13.sp, RC.Gold1), cursorBrush = SolidColor(RC.Gold2),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { send() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Box(Modifier.size(36.dp).clickable(enabled = enabled && text.isNotBlank()) { send() }, contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Filled.Send, t("Gönder", "Send"), tint = if (text.isNotBlank()) RC.Gold2 else RC.Grey2, modifier = Modifier.size(18.dp))
        }
    }
}

/** Embedded chat box: recent messages + input row (like the bottom left of the lobby screen) */
@Composable
fun InlineChat(st: LcuState, modifier: Modifier = Modifier, lines: Int = 4, fill: Boolean = false) {
    val chat = st.chat
    LaunchedEffect(chat?.messages?.size) { ChatSeen.markRead(chat) }
    if (fill) {
        // chat filling the empty space in the lobby: all messages, newest at the bottom
        val msgs = chat?.messages.orEmpty()
        val list = rememberLazyListState()
        LaunchedEffect(msgs.size) { if (msgs.isNotEmpty()) list.animateScrollToItem(msgs.size - 1) }
        Column(modifier) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, RC.Gold5, Color.Transparent))))
            androidx.compose.foundation.lazy.LazyColumn(
                state = list, modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.Bottom,
            ) {
                items(msgs.size) { i -> ChatLine(msgs[i], st.summoner?.puuid, 12) }
            }
            ChatInput(chat, Modifier.fillMaxWidth())
        }
        return
    }
    Column(modifier) {
        val msgs = chat?.messages?.takeLast(lines).orEmpty()
        Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalArrangement = Arrangement.Bottom) {
            msgs.forEach { ChatLine(it, st.summoner?.puuid, 12) }
        }
        ChatInput(chat, Modifier.fillMaxWidth())
    }
}

/** Floating chat button with the unread count */
@Composable
fun ChatButton(st: LcuState, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val unread = ChatSeen.unread(st.chat)
    Box(modifier.size(44.dp)) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Color(0xFF0E2A35), RC.Bg)))
                .goldFrame(cut = 22.dp, bg = null).clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Default.ChatBubbleOutline, t("Sohbet", "Chat"), tint = RC.Gold2, modifier = Modifier.size(20.dp)) }
        if (unread > 0) Box(
            Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-2).dp).size(18.dp).clip(CircleShape).background(RC.Red),
            contentAlignment = Alignment.Center,
        ) { Text(if (unread > 9) "9+" else "$unread", style = body(10.sp, Color.White, FontWeight.Bold)) }
    }
}

/** Full chat panel (opens from the bottom) */
@Composable
fun ChatSheet(st: LcuState, onClose: () -> Unit) {
    val chat = st.chat
    val list = rememberLazyListState()
    LaunchedEffect(chat?.messages?.size) {
        ChatSeen.markRead(chat)
        val n = chat?.messages?.size ?: 0
        if (n > 0) list.animateScrollToItem(n - 1)
    }
    androidx.activity.compose.BackHandler(onBack = onClose)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable(remember { MutableInteractionSource() }, null, onClick = onClose).imePadding()) {
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = 440.dp).fillMaxHeight(0.6f)
                .goldFrame(cut = 0.dp, bg = Brush.verticalGradient(listOf(Color(0xF7091820), Color(0xFA010A13))))
                .clickable(remember { MutableInteractionSource() }, null) {}
                .navigationBarsPadding(),
        ) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t("SOHBET", "CHAT"), style = display(15.sp, spacing = 2.sp))
                    Text(chat?.let { chatTitle(it.type) } ?: t("Grup sohbeti yok", "No group chat"), style = body(11.sp, RC.Gold3))
                }
                Box(Modifier.size(40.dp).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Close, t("Kapat", "Close"), tint = RC.Gold2)
                }
            }
            Canvas(Modifier.fillMaxWidth().height(1.dp)) { drawRect(Brush.horizontalGradient(listOf(Color.Transparent, RC.Gold4, Color.Transparent))) }
            if (chat == null || chat.messages.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(if (chat == null) t("Lobi, şampiyon seçimi ve maç sonu\nsohbetleri burada görünür.", "Lobby, champ select and post-game\nchats show up here.") else t("Henüz mesaj yok.", "No messages yet."),
                        style = body(13.sp, RC.Grey2), textAlign = TextAlign.Center)
                }
            } else {
                LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp), state = list) {
                    item { Spacer(Modifier.height(6.dp)) }
                    items(chat.messages, key = { it.id.ifBlank { it.ts.toString() + it.body } }) { ChatLine(it, st.summoner?.puuid, 14) }
                    item { Spacer(Modifier.height(6.dp)) }
                }
            }
            ChatInput(chat, Modifier.fillMaxWidth().padding(10.dp), height = 44.dp)
        }
    }
}
