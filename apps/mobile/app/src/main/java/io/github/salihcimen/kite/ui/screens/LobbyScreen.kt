package io.github.salihcimen.kite.ui.screens

import io.github.salihcimen.kite.data.t
import io.github.salihcimen.kite.data.up
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.salihcimen.kite.data.LcuState
import io.github.salihcimen.kite.data.LobbyMember
import io.github.salihcimen.kite.data.Queues
import io.github.salihcimen.kite.data.Remote
import io.github.salihcimen.kite.ui.components.ProfileIcon
import io.github.salihcimen.kite.ui.components.RoleIcon
import io.github.salihcimen.kite.ui.components.fmtTime
import io.github.salihcimen.kite.ui.components.frameTime
import io.github.salihcimen.kite.ui.components.glowCircle
import io.github.salihcimen.kite.ui.components.glowPath
import io.github.salihcimen.kite.ui.components.goldFrame
import io.github.salihcimen.kite.ui.components.nowMillis
import io.github.salihcimen.kite.ui.theme.RC
import io.github.salihcimen.kite.ui.theme.body
import io.github.salihcimen.kite.ui.theme.display
import kotlin.math.sin
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

val ROLES = listOf("TOP", "JUNGLE", "MIDDLE", "BOTTOM", "UTILITY", "FILL")
fun roleName(r: String) = when (r.uppercase()) {
    "TOP" -> t("Üst", "Top"); "JUNGLE" -> t("Orman", "Jungle"); "MIDDLE" -> t("Orta", "Mid"); "BOTTOM" -> t("Alt", "Bot"); "UTILITY" -> t("Destek", "Support"); "FILL" -> t("Doldur", "Fill"); else -> t("Seç", "Pick")
}

/** The client's lobby screen: 5 banners, you in the middle; role selection; chat; FIND MATCH at the bottom center. */
@Composable
fun ClientLobby(st: LcuState, searching: Boolean, onSettings: () -> Unit) {
    val lobby = st.lobby ?: return
    if (lobby.gameConfig.isCustom) { CustomLobby(st, searching, onSettings); return }
    val qid = lobby.gameConfig.queueId
    val custom = lobby.gameConfig.isCustom
    val me = lobby.localMember
    val isLeader = me?.isLeader != false
    val showPos = lobby.gameConfig.showPositionSelector && !custom
    var picking by remember { mutableIntStateOf(0) } // 1: first role, 2: second role

    // banner order: local player in the middle like the client, the others alternating to the sides
    val others = lobby.members.filter { it.puuid != me?.puuid }.distinctBy { it.puuid.ifBlank { it.name } }
    val slots: List<LobbyMember?> = buildList {
        val left = others.drop(2).take(2).reversed()
        val right = others.take(2)
        repeat(2 - left.size) { add(null) }; addAll(left)
        add(me)
        addAll(right); repeat(2 - right.size) { add(null) }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            // header: back, queue name
            Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                QueueBadge()
                Spacer(Modifier.width(8.dp))
                Text(lobbyTitle(qid, st), style = display(13.sp, color = RC.Gold1, spacing = 1.5.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Box(Modifier.size(40.dp).clickable(onClick = onSettings), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Settings, t("Ayarlar", "Settings"), tint = RC.Gold3, modifier = Modifier.size(20.dp))
                }
            }
            AnimatedVisibility(searching, enter = fadeIn() + slideInVertically { -it }, exit = fadeOut() + slideOutVertically { -it }) { FindingMatchPanel(st) }

            // banners
            Row(Modifier.fillMaxWidth().height(250.dp).padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                slots.forEachIndexed { i, m ->
                    Banner(m, local = i == 2 && m != null, showPos = showPos, modifier = Modifier.weight(1f).fillMaxHeight())
                }
            }

            // role selection
            if (showPos && me != null) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RoleSelector(t("BİRİNCİ ROL", "PRIMARY ROLE"), me.firstPositionPreference, enabled = !searching, modifier = Modifier.weight(1f)) { picking = 1 }
                    RoleSelector(t("İKİNCİ ROL", "SECONDARY ROLE"), me.secondPositionPreference, enabled = !searching && me.firstPositionPreference.uppercase() != "FILL", modifier = Modifier.weight(1f)) { picking = 2 }
                }
                Spacer(Modifier.height(8.dp))
            }

            // chat: fills the remaining space
            InlineChat(st, Modifier.fillMaxWidth().weight(1f).padding(horizontal = 14.dp).padding(top = 6.dp), fill = true)
            Spacer(Modifier.height(10.dp))

            // FIND MATCH
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                AnimatedVisibility(searching) {
                    Row {
                        Box(Modifier.size(44.dp).goldFrame(cut = 22.dp, bg = Brush.radialGradient(listOf(RC.Bg2, RC.Bg))).clickable { Remote.cancelQueue() }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Close, t("Aramayı iptal et", "Cancel search"), tint = RC.Gold2, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                    }
                }
                val label = when {
                    searching -> t("SIRADA", "IN QUEUE")
                    custom -> t("OYUNU BAŞLAT", "START GAME")
                    else -> t("MAÇ BUL", "FIND MATCH")
                }
                FindMatchButton(label, enabled = isLeader && !searching && lobby.canStartActivity, active = !searching, modifier = Modifier.weight(1f)) {
                    io.github.salihcimen.kite.data.LolFx.play(io.github.salihcimen.kite.data.LolFx.S.FindMatch)
                    if (custom) Remote.startCustom() else Remote.startQueue()
                }
            }
            if (!isLeader) Text(t("Kuyruğu lobi lideri başlatır", "The party leader starts the queue"), style = body(11.sp, RC.Gold3), modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 6.dp))
        }

        // role selection drop-down
        AnimatedVisibility(picking != 0, enter = fadeIn(tween(150)), exit = fadeOut(tween(120))) {
            val first = me?.firstPositionPreference.orEmpty().uppercase()
            val second = me?.secondPositionPreference.orEmpty().uppercase()
            RolePopup(current = if (picking == 1) first else second, exclude = if (picking == 1) "" else first, onClose = { picking = 0 }) { r ->
                if (picking == 1) {
                    val sec = when {
                        r == "FILL" -> "UNSELECTED"
                        second == r -> if (first.isNotBlank() && first != "FILL" && first != "UNSELECTED") first else "UNSELECTED"
                        else -> second.ifBlank { "UNSELECTED" }
                    }
                    Remote.setPositions(r, sec)
                } else Remote.setPositions(first.ifBlank { "UNSELECTED" }, r)
                picking = 0
            }
        }
    }
}

private fun lobbyTitle(qid: Int, st: LcuState): String =
    io.github.salihcimen.kite.data.up(Queues.name(qid, st.gameflow?.gameData?.queue?.description ?: ""))

@Composable
private fun QueueBadge() {
    Canvas(Modifier.size(22.dp)) {
        drawRect(Brush.linearGradient(listOf(Color(0xFF0AC8B9), Color(0xFF005A82))), size = size)
        drawRect(RC.Gold3, style = Stroke(1.2.dp.toPx()))
        drawLine(Color(0xFFCDFAFA), Offset(size.width * 0.25f, size.height * 0.75f), Offset(size.width * 0.75f, size.height * 0.25f), 2.dp.toPx())
    }
}

/** Banner image of lobby members (the client's own BannerSkins images) */
private object Regalia {
    private val cache = mutableMapOf<Long, String>()
    private const val BASE = "/lol-game-data/assets/ASSETS/Regalia/BannerSkins/"
    fun cached(id: Long) = cache[id]
    suspend fun banner(id: Long): String {
        cache[id]?.let { return it }
        if (id <= 0) return BASE + "default.png"
        val txt = Remote.lcu("GET", "/lol-regalia/v2/summoners/$id/regalia", quiet = true).getOrNull()
        val j = txt?.let { runCatching { Remote.json.parseToJsonElement(it) as? kotlinx.serialization.json.JsonObject }.getOrNull() }
        fun str(k: String) = runCatching { j?.get(k)?.let { (it as kotlinx.serialization.json.JsonPrimitive).content } }.getOrNull().orEmpty()
        val tier = str("lastSeasonHighestRank").lowercase()
        val path = if (str("bannerType") == "lastSeasonHighestRank" && tier.isNotBlank() && tier != "unranked" && tier != "none") "$BASE$tier.png" else BASE + "default.png"
        if (txt != null) cache[id] = path
        return path
    }
}

/** Banner shape: rectangular body + a "V" tip at the bottom */
private fun bannerPath(w: Float, h: Float, tip: Float): Path = Path().apply {
    moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, h - tip); lineTo(w / 2f, h); lineTo(0f, h - tip); close()
}

private fun DrawScope.haze(color: Color, t: Float) {
    // the soft, slowly drifting mist in the client's banner
    val w = size.width; val h = size.height
    for (i in 0 until 3) {
        val cy = h * (0.25f + i * 0.22f) + h * 0.03f * sin(t * 0.35f + i * 1.7f)
        val cx = w * (0.5f + 0.25f * sin(t * 0.25f + i * 2.1f))
        drawRect(Brush.radialGradient(listOf(color.copy(alpha = 0.10f), Color.Transparent), center = Offset(cx, cy), radius = w * 0.9f), size = size)
    }
}

@Composable
private fun Banner(m: LobbyMember?, local: Boolean, showPos: Boolean, modifier: Modifier) {
    val t by frameTime()
    var art by remember(m?.summonerId) { mutableStateOf(m?.let { Regalia.cached(it.summonerId) }) }
    LaunchedEffect(m?.summonerId, m?.isBot) { if (m != null) art = Regalia.banner(if (m.isBot) 0 else m.summonerId) }
    Box(modifier) {
        val img = (if (m == null) "/lol-game-data/assets/ASSETS/Regalia/BannerSkins/default.png" else art)?.let { Remote.assetPath(it) }
        if (m == null && img != null) {
            // empty slot: faded banner and invite ring
            coil3.compose.AsyncImage(img, null, Modifier.fillMaxSize().graphicsLayer { alpha = 0.45f }, contentScale = androidx.compose.ui.layout.ContentScale.FillBounds)
            Canvas(Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2, size.height * 0.34f)
                val r = size.width * 0.3f
                glowCircle(Color(0xFF3FA2D8).copy(alpha = 0.30f + 0.12f * sin(t * 2f)), c, r, 8.dp.toPx())
                drawCircle(Color(0xFF07131D), r, c)
                drawCircle(Color(0xFF5BC0F0), r, c, style = Stroke(1.6.dp.toPx()))
            }
        } else if (m != null && img != null) {
            // the client's real banner image
            coil3.compose.AsyncImage(img, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.FillBounds)
            Canvas(Modifier.fillMaxSize()) {
                if (local) drawRect(Brush.radialGradient(listOf(RC.Gold3.copy(alpha = 0.22f + 0.06f * sin(t * 1.4f)), Color.Transparent), center = Offset(size.width / 2, size.height * 0.3f), radius = size.width * 1.1f))
                haze(if (local) RC.Gold2 else Color(0xFF3FA2D8), t)
            }
        } else Canvas(Modifier.fillMaxSize()) {
            val tip = size.width * 0.22f
            val path = bannerPath(size.width, size.height, tip)
            if (local) {
                drawPath(path, Brush.verticalGradient(listOf(Color(0xFF2A0E14), Color(0xFF3C121B), Color(0xFF1A070C))))
                drawPath(path, Brush.radialGradient(listOf(Color(0x55A01E2E), Color.Transparent), center = Offset(size.width / 2, size.height * 0.3f), radius = size.width))
                haze(Color(0xFFE0566A), t)
                drawPath(path, Brush.verticalGradient(listOf(RC.Gold3, RC.Gold5, RC.Gold3)), style = Stroke(1.5.dp.toPx()))
            } else {
                drawPath(path, Brush.verticalGradient(listOf(Color(0xFF0B1E2E), Color(0xFF0A1824), Color(0xFF07131D))))
                drawPath(path, Brush.radialGradient(listOf(Color(0x332A6A9A), Color.Transparent), center = Offset(size.width / 2, size.height * 0.36f), radius = size.width * 1.1f))
                haze(Color(0xFF3FA2D8), t)
                drawPath(path, Brush.verticalGradient(listOf(Color(0xFF24445C), Color(0xFF14283A))), style = Stroke(1.dp.toPx()))
                // thin inner line at the bottom tip, like the client
                val inset = 4.dp.toPx()
                drawPath(Path().apply { moveTo(inset, size.height - tip - inset * 0.6f); lineTo(size.width / 2, size.height - inset * 1.6f); lineTo(size.width - inset, size.height - tip - inset * 0.6f) }, Color(0xFF1E3A50), style = Stroke(1.dp.toPx()))
            }
            if (m == null) {
                // empty slot: glowing blue ring
                val c = Offset(size.width / 2, size.height * 0.34f)
                val r = size.width * 0.3f
                glowCircle(Color(0xFF3FA2D8).copy(alpha = 0.35f + 0.15f * sin(t * 2f)), c, r, 8.dp.toPx())
                drawCircle(Color(0xFF5BC0F0), r, c, style = Stroke(1.6.dp.toPx()))
                drawCircle(Color(0xFF07131D), r - 1.6.dp.toPx(), c)
            }
        }
        if (m != null) BannerContent(m, local, showPos, t)
    }
}

@Composable
private fun BoxScope.BannerContent(m: LobbyMember, local: Boolean, showPos: Boolean, t: Float) {
    // icon center at the same height as the ring in an empty slot (40%)
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
    val iconTop = maxHeight * 0.34f - 40.dp
    Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(top = iconTop.coerceAtLeast(4.dp), start = 3.dp, end = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(80.dp)) {
                val c = center; val r = 27.dp.toPx()
                if (local) {
                    glowCircle(RC.Gold3.copy(alpha = 0.30f + 0.15f * sin(t * 1.6f)), c, r, 12.dp.toPx())
                    // the client's crest: wings on both sides, a blue stone at the bottom
                    val gold = Brush.verticalGradient(listOf(RC.Gold1, RC.Gold3, RC.Gold5))
                    for (side in listOf(-1f, 1f)) {
                        val wing = Path().apply {
                            moveTo(c.x + side * r * 0.75f, c.y - r * 0.85f)
                            quadraticTo(c.x + side * r * 1.55f, c.y - r * 1.1f, c.x + side * r * 1.45f, c.y - r * 0.2f)
                            quadraticTo(c.x + side * r * 1.25f, c.y + r * 0.3f, c.x + side * r * 0.95f, c.y + r * 0.55f)
                            quadraticTo(c.x + side * r * 1.15f, c.y - r * 0.1f, c.x + side * r * 0.75f, c.y - r * 0.85f)
                            close()
                        }
                        drawPath(wing, gold)
                    }
                    val gem = Path().apply { moveTo(c.x, c.y + r * 0.85f); lineTo(c.x + r * 0.28f, c.y + r * 1.15f); lineTo(c.x, c.y + r * 1.5f); lineTo(c.x - r * 0.28f, c.y + r * 1.15f); close() }
                    glowPath(gem, Color(0xFF5BC0F0).copy(alpha = 0.6f), 2.dp.toPx(), 6.dp.toPx())
                    drawPath(gem, Brush.verticalGradient(listOf(Color(0xFFCDFAFA), Color(0xFF0397AB), Color(0xFF005A82)), startY = c.y + r * 0.85f, endY = c.y + r * 1.5f))
                    drawPath(gem, RC.Gold2, style = Stroke(1.dp.toPx()))
                }
            }
            ProfileIcon(m.summonerIconId, 50.dp, ring = if (local) RC.goldBorderBright else RC.goldBorder)
        }
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (m.isLeader) { Crown(Modifier.size(10.dp)); Spacer(Modifier.width(2.dp)) }
            Text(m.name.ifBlank { t("Oyuncu", "Player") }.uppercase(), style = display(9.sp, color = RC.Gold1, spacing = 0.3.sp, weight = FontWeight.Bold),
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
        if (m.isBot) Text(t("Bilgisayar", "Bot"), style = body(9.sp, RC.Grey2))
        // the client's three badge slots
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(3) { Canvas(Modifier.size(15.dp)) { drawCircle(Color(0x66010A13)); drawCircle(if (local) Color(0xFF5A2A30) else Color(0xFF1E3A50), style = Stroke(1.dp.toPx())) } }
        }
    }
    }
    if (showPos && !m.isBot) Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 30.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        PosSquare(m.firstPositionPreference)
        PosSquare(m.secondPositionPreference)
    }
}

@Composable
private fun Crown(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val p = Path().apply { moveTo(0f, h * 0.85f); lineTo(0f, h * 0.25f); lineTo(w * 0.3f, h * 0.55f); lineTo(w * 0.5f, h * 0.1f); lineTo(w * 0.7f, h * 0.55f); lineTo(w, h * 0.25f); lineTo(w, h * 0.85f); close() }
        drawPath(p, Brush.verticalGradient(listOf(RC.Gold1, RC.Gold3)))
    }
}

@Composable
private fun PosSquare(pos: String) {
    val set = pos.isNotBlank() && pos.uppercase() != "UNSELECTED"
    Box(Modifier.size(20.dp).goldFrame(cut = 0.dp, bg = Brush.verticalGradient(listOf(Color(0xCC0A1420), Color(0xCC010A13))), border = Brush.verticalGradient(listOf(RC.Gold4, RC.Gold5))), contentAlignment = Alignment.Center) {
        if (set) RoleIcon(pos, Modifier.size(15.dp), RC.Gold2)
    }
}

@Composable
private fun RoleSelector(label: String, pos: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val set = pos.isNotBlank() && pos.uppercase() != "UNSELECTED"
    Row(
        modifier.height(46.dp).goldFrame(cut = 4.dp, border = if (enabled) RC.goldBorder else Brush.verticalGradient(listOf(RC.Gold5, RC.Gold5)))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
            if (set) RoleIcon(pos, Modifier.size(26.dp), RC.Gold1) else Text("?", style = display(16.sp, color = RC.Gold4))
        }
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, style = display(9.sp, color = RC.Gold3, spacing = 1.sp))
            Text(if (set) roleName(pos).uppercase() else t("SEÇ", "PICK"), style = display(13.sp, color = if (set) RC.Gold1 else RC.Grey1, spacing = 1.sp))
        }
    }
}

/** The client's role picker: six role icons side by side */
@Composable
private fun RolePopup(current: String, exclude: String, onClose: () -> Unit, onPick: (String) -> Unit) {
    androidx.activity.compose.BackHandler(onBack = onClose)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable(remember { MutableInteractionSource() }, null, onClick = onClose), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(16.dp).goldFrame(cut = 6.dp, bg = Brush.verticalGradient(listOf(Color(0xF7091820), Color(0xFA010A13))))
                .clickable(remember { MutableInteractionSource() }, null) {}.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(t("ROL SEÇ", "SELECT ROLE"), style = display(14.sp, spacing = 2.sp))
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ROLES.filter { it != exclude || it == "FILL" }.forEach { r ->
                    val sel = r == current
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onPick(r) }.padding(2.dp)) {
                        Box(
                            Modifier.size(48.dp).goldFrame(cut = 0.dp, bg = Brush.verticalGradient(listOf(Color(0xFF0A1824), Color(0xFF010A13))),
                                border = if (sel) RC.goldBorderBright else Brush.verticalGradient(listOf(RC.Gold4, RC.Gold5)), glow = if (sel) RC.Gold3 else null),
                            contentAlignment = Alignment.Center,
                        ) { RoleIcon(r, Modifier.size(32.dp), if (sel) RC.Gold1 else RC.Gold3) }
                        Spacer(Modifier.height(4.dp))
                        Text(roleName(r).uppercase(), style = display(8.sp, color = if (sel) RC.Gold1 else RC.Grey1, spacing = 0.5.sp))
                    }
                }
            }
        }
    }
}

/** The client's "FINDING MATCH" panel at the top right */
@Composable
private fun FindingMatchPanel(st: LcuState) {
    val now by nowMillis()
    val t by frameTime()
    val elapsed = st.search?.let { (it.timeInQueue + (now - st.searchAt) / 1000.0).toInt() } ?: 0
    val est = st.search?.estimatedQueueTime?.toInt() ?: 0
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp)
            .background(Brush.horizontalGradient(listOf(Color(0xFF0B3A5C), Color(0xFF0A2236), Color(0xFF061420))))
            .goldFrame(cut = 0.dp, bg = null, border = Brush.verticalGradient(listOf(Color(0xFF1E5A7E), Color(0xFF0A2236))))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(30.dp)) {
            val r = size.minDimension / 2
            glowCircle(Color(0xFF0AC8B9).copy(alpha = 0.25f + 0.15f * sin(t * 3f)), center, r * 0.8f, 6.dp.toPx())
            drawArc(Color(0xFF0AC8B9), t * 220f, 80f, false, style = Stroke(2.5.dp.toPx()))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(t("MAÇ ARANIYOR", "FINDING MATCH"), style = display(10.sp, color = Color(0xFFA0D8E8), spacing = 1.5.sp))
            Text(fmtTime(elapsed), style = display(22.sp, color = Color(0xFFF0E6D2), spacing = 1.sp))
        }
        if (est > 0) Column(horizontalAlignment = Alignment.End) {
            Text(t("TAHMİNİ", "ESTIMATED"), style = display(9.sp, color = RC.Grey1, spacing = 1.sp))
            Text(fmtTime(est), style = body(13.sp, RC.Gold2))
        }
    }
}

/** The client's trapezoid "FIND MATCH" button at the bottom center */
@Composable
fun FindMatchButton(text: String, enabled: Boolean, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val t by frameTime()
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    Box(
        modifier.height(54.dp).scale(if (pressed) 0.97f else 1f).clickable(src, null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height; val sl = h * 0.32f
            val p = Path().apply { moveTo(sl, 0f); lineTo(w - sl, 0f); lineTo(w, h); lineTo(0f, h); close() }
            if (enabled) {
                val k = 0.5f + 0.5f * sin(t * 2.2f)
                glowPath(p, Color(0xFF0AC8B9).copy(alpha = 0.25f + 0.2f * k), 3.dp.toPx(), 14.dp.toPx())
                drawPath(p, Brush.verticalGradient(listOf(Color(0xFF0E3B47), Color(0xFF07202A))))
                drawPath(p, Brush.verticalGradient(listOf(Color(0xFF0AC8B9), Color(0xFF005A82))), style = Stroke(2.dp.toPx()))
                // light passing over the top
                val x = ((t * 0.35f) % 1.6f - 0.3f) * w
                drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color(0x33CDFAFA), Color.Transparent), startX = x - 60f, endX = x + 60f), Offset(0f, 0f), Size(w, h))
            } else {
                drawPath(p, Brush.verticalGradient(listOf(Color(0xFF1E2328), Color(0xFF111418))))
                drawPath(p, Brush.verticalGradient(listOf(RC.Grey2, Color(0xFF3C3C41))), style = Stroke(1.5.dp.toPx()))
            }
        }
        Text(text, style = display(17.sp, color = if (enabled) Color(0xFFCDFAFA) else if (active) RC.Grey2 else RC.Grey1, spacing = 2.sp, weight = FontWeight.Bold))
    }
}

/** Lobby settings: change queue + auto accept */
@Composable
fun LobbySettingsSheet(st: LcuState, onClose: () -> Unit, queueList: @Composable () -> Unit) {
    androidx.activity.compose.BackHandler(onBack = onClose)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).clickable(remember { MutableInteractionSource() }, null, onClick = onClose), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth().goldFrame(cut = 0.dp, bg = Brush.verticalGradient(listOf(Color(0xF7091820), Color(0xFA010A13))))
                .clickable(remember { MutableInteractionSource() }, null) {}
                .navigationBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        ) {
            Text(t("OYUN MODU", "GAME MODE"), style = display(14.sp, spacing = 2.sp))
            Spacer(Modifier.height(10.dp))
            queueList()
        }
    }
}


// ====================================================================== custom game lobby
private fun mapLabel(id: Int) = when (id) { 12 -> t("Sonsuz Uçurum", "Howling Abyss"); 11 -> t("Sihirdar Vadisi", "Summoner's Rift"); else -> t("Harita $id", "Map $id") }
private fun isDraft(gc: io.github.salihcimen.kite.data.GameConfig) = gc.customMutatorName.contains("Draft", true) || gc.pickType.contains("DRAFT", true) || gc.queueId == 3110
private fun pickLabel(gc: io.github.salihcimen.kite.data.GameConfig) = when {
    isDraft(gc) -> t("Seçmeli Mod", "Draft Mode")
    gc.customMutatorName.contains("AllRandom", true) || gc.pickType.contains("RANDOM", true) -> t("Tamamen Rastgele", "All Random")
    else -> t("Kör Seçim", "Blind Pick")
}

/** The client's custom game lobby: TEAM 1 / TEAM 2 lists, Add Bot, Join, START GAME */
@Composable
fun CustomLobby(st: LcuState, searching: Boolean, onSettings: () -> Unit) {
    val lobby = st.lobby ?: return
    val gc = lobby.gameConfig
    val me = lobby.localMember
    val isLeader = me?.isLeader != false
    val t1 = gc.customTeam100.ifEmpty { if (gc.customTeam200.isEmpty()) lobby.members else emptyList() }
    val t2 = gc.customTeam200
    val myTeam = when { t2.any { it.puuid == me?.puuid && !it.isBot } -> 2; else -> 1 }
    val size = gc.maxTeamSize.coerceIn(1, 5)
    val scope = rememberCoroutineScope()
    var picking by remember { mutableStateOf(false) }
    val addBot: (Int) -> Unit = { team ->
        scope.launch {
            val used = (t1 + t2).map { it.botChampionId }.toSet()
            val ids = Remote.lcu("GET", "/lol-lobby/v2/lobby/custom/available-bots", quiet = true).getOrNull()
                ?.let { runCatching { kotlinx.serialization.json.Json.parseToJsonElement(it).jsonArray.mapNotNull { e -> e.jsonObject["id"]?.jsonPrimitive?.intOrNull } }.getOrNull() }
                .orEmpty().filter { it !in used }
            val teamList = if (team == 100) t1 else t2
            val usedPos = teamList.map { it.botPosition.uppercase() }.toSet()
            val pos = listOf("MIDDLE", "TOP", "BOTTOM", "JUNGLE", "UTILITY").firstOrNull { it !in usedPos } ?: "MIDDLE"
            Remote.addBot(team, ids.randomOrNull() ?: 1, pos)
        }
    }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) { QueueBadge() }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(gc.customLobbyName.ifBlank { if (gc.gameMode == "PRACTICETOOL") t("Antrenman Aracı", "Practice Tool") else t("Özel Oyun", "Custom Game") }.uppercase(), style = display(19.sp, color = RC.Gold1, spacing = 1.sp, weight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${mapLabel(gc.mapId)}  ◆  ${size}v$size  ◆  ${pickLabel(gc)}" + if (gc.gameMode == "PRACTICETOOL") t("  ◆  Antrenman", "  ◆  Practice") else "", style = body(11.sp, RC.Grey1), maxLines = 1)
            }
            Box(Modifier.size(40.dp).clickable(onClick = onSettings), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Settings, t("Ayarlar", "Settings"), tint = RC.Gold3, modifier = Modifier.size(20.dp))
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
            Spacer(Modifier.height(14.dp))
            TeamList(t("TAKIM 1", "TEAM 1"), 100, t1, size, me?.puuid, draft = isDraft(gc), joinable = myTeam != 1 && t1.size < size, canBot = isLeader, onJoin = { Remote.joinTeam(1) }, onBot = { addBot(100) }, onRole = { picking = true })
            Spacer(Modifier.height(18.dp))
            TeamList(t("TAKIM 2", "TEAM 2"), 200, t2, size, me?.puuid, draft = isDraft(gc), joinable = myTeam != 2 && t2.size < size, canBot = isLeader, onJoin = { Remote.joinTeam(2) }, onBot = { addBot(200) }, onRole = { picking = true })
            Spacer(Modifier.height(10.dp))
        }
        InlineChat(st, Modifier.fillMaxWidth().padding(horizontal = 14.dp), lines = 3)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).goldFrame(cut = 22.dp, bg = Brush.radialGradient(listOf(RC.Bg2, RC.Bg))).clickable { Remote.leaveLobby() }, contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Close, t("Lobiden çık", "Leave lobby"), tint = RC.Gold2, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            StartGameButton(if (searching) t("OLUŞTURULUYOR", "CREATING") else t("OYUNU BAŞLAT", "START GAME"), enabled = isLeader && !searching, modifier = Modifier.weight(1f)) { Remote.startCustom() }
        }
        if (!isLeader) Text(t("Oyunu lobi sahibi başlatır", "The lobby owner starts the game"), style = body(11.sp, RC.Gold3), modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 6.dp))
    }
    AnimatedVisibility(picking, enter = fadeIn(tween(150)), exit = fadeOut(tween(120))) {
        val first = me?.firstPositionPreference.orEmpty().uppercase()
        RolePopup(current = first, exclude = "", onClose = { picking = false }) { r ->
            Remote.setPositions(r, me?.secondPositionPreference?.ifBlank { "UNSELECTED" }?.let { if (it.uppercase() == r) "UNSELECTED" else it } ?: "UNSELECTED")
            picking = false
        }
    }
    }
}

@Composable
private fun TeamList(title: String, team: Int, members: List<LobbyMember>, size: Int, myPuuid: String?, draft: Boolean, joinable: Boolean, canBot: Boolean, onJoin: () -> Unit, onBot: () -> Unit, onRole: () -> Unit) {
    Text(title, style = display(12.sp, color = RC.Gold1, spacing = 1.5.sp, weight = FontWeight.Bold))
    Spacer(Modifier.height(6.dp))
    for (i in 0 until size) {
        val m = members.getOrNull(i)
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            if (m != null) MemberRow(m, team, local = m.puuid == myPuuid && !m.isBot, canKick = canBot, modifier = Modifier.weight(1f), onRole = onRole, draft = draft)
            else {
                Text(t("Boş", "Empty"), style = body(13.sp, RC.Grey2), modifier = Modifier.weight(1f).padding(start = 4.dp))
                val firstEmpty = i == members.size
                if (firstEmpty && joinable) { SmallFrameButton(t("Katıl", "Join"), onJoin); Spacer(Modifier.width(6.dp)) }
                if (firstEmpty && canBot) SmallFrameButton(t("Bot Ekle", "Add Bot"), onBot)
            }
        }
        Canvas(Modifier.fillMaxWidth().height(1.dp)) { drawRect(Color(0xFF1E282D)) }
    }
}

@Composable
private fun MemberRow(m: LobbyMember, team: Int, local: Boolean, canKick: Boolean, modifier: Modifier, onRole: () -> Unit, draft: Boolean) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (m.isBot) {
            Box(Modifier.size(26.dp).clickable(enabled = canKick) { Remote.removeBot(m, team) }, contentAlignment = Alignment.Center) {
                if (canKick) Icon(Icons.Default.Close, t("Botu çıkar", "Remove bot"), tint = RC.Grey1, modifier = Modifier.size(15.dp))
            }
            io.github.salihcimen.kite.ui.components.ChampIcon(m.botChampionId, Modifier.size(30.dp), shape = androidx.compose.foundation.shape.CircleShape)
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f).height(32.dp).goldFrame(cut = 0.dp, bg = Brush.verticalGradient(listOf(Color(0xFF1E2328), Color(0xFF14181C))), border = Brush.verticalGradient(listOf(RC.Gold4, RC.Gold5))).padding(horizontal = 8.dp), contentAlignment = Alignment.CenterStart) {
                Text(io.github.salihcimen.kite.data.Champions.name(m.botChampionId).ifBlank { "Bot" }, style = body(12.sp, RC.Gold1), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(6.dp))
            PosSquare(m.botPosition)
            Spacer(Modifier.width(6.dp))
            Box(Modifier.height(32.dp).goldFrame(cut = 0.dp, bg = Brush.verticalGradient(listOf(Color(0xFF1E2328), Color(0xFF14181C))), border = Brush.verticalGradient(listOf(RC.Gold4, RC.Gold5))).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                Text(botDiff(m.botDifficulty), style = body(12.sp, RC.Gold1))
            }
        } else {
            Text("${m.summonerLevel}", style = body(12.sp, RC.Gold3), modifier = Modifier.width(30.dp))
            ProfileIcon(m.summonerIconId, 30.dp, ring = RC.goldBorder)
            Spacer(Modifier.width(8.dp))
            if (m.isLeader) { Crown(Modifier.size(14.dp, 11.dp)); Spacer(Modifier.width(6.dp)) }
            Text(m.name.ifBlank { t("Oyuncu", "Player") }.uppercase(), style = body(13.sp, RC.Gold3, FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            RankInfo(m.puuid)
            val p = m.firstPositionPreference
            if (draft && p.isNotBlank()) Box(Modifier.clickable(enabled = local, onClick = onRole)) { PosSquare(p) }
        }
    }
}

private val rankCache = mutableMapOf<String, Pair<String, String>?>()
private val TIERS = mapOf("IRON" to t("Demir", "Iron"), "BRONZE" to t("Bronz", "Bronze"), "SILVER" to t("Gümüş", "Silver"), "GOLD" to t("Altın", "Gold"), "PLATINUM" to t("Platin", "Platinum"), "EMERALD" to t("Zümrüt", "Emerald"),
    "DIAMOND" to t("Elmas", "Diamond"), "MASTER" to t("Usta", "Master"), "GRANDMASTER" to t("Büyükusta", "Grandmaster"), "CHALLENGER" to t("Şampiyon", "Challenger"))

/** Highest SR rank and win count to the right of the player row, like the client */
@Composable
private fun RankInfo(puuid: String) {
    if (puuid.isBlank()) return
    var info by remember(puuid) { mutableStateOf(rankCache[puuid]) }
    LaunchedEffect(puuid) {
        if (rankCache.containsKey(puuid)) return@LaunchedEffect
        Remote.lcu("GET", "/lol-ranked/v1/ranked-stats/$puuid", quiet = true).onSuccess { body ->
            val e = runCatching { org.json.JSONObject(body).optJSONObject("highestRankedEntrySR") }.getOrNull()
            val tier = e?.optString("tier").orEmpty()
            val v = if (tier.isBlank() || tier == "NONE" || tier == "NA") null else {
                val div = e!!.optString("division").takeIf { it.isNotBlank() && it != "NA" && tier !in listOf("MASTER", "GRANDMASTER", "CHALLENGER") }
                (TIERS[tier] ?: tier.lowercase().replaceFirstChar { it.uppercase() }) + (div?.let { " $it" } ?: "") to t("G: ${e.optInt("wins")} (Dereceli)", "W: ${e.optInt("wins")} (Ranked)")
            }
            rankCache[puuid] = v
            info = v
        }
    }
    val v = info ?: return
    Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 8.dp, end = 6.dp)) {
        Text(v.first, style = body(11.sp, RC.Gold3), maxLines = 1)
        Text(v.second, style = body(11.sp, RC.Gold3), maxLines = 1)
    }
}

private fun botDiff(d: String) = when (d.uppercase()) {
    "RSINTRO", "INTRO", "EASY" -> t("Giriş", "Intro"); "RSBEGINNER", "MEDIUM" -> t("Acemi", "Intro"); "RSINTERMEDIATE", "HARD" -> t("Orta", "Mid"); else -> d.lowercase().replaceFirstChar { it.uppercase() }
}

@Composable
private fun SmallFrameButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier.height(34.dp).background(Color(0xFF1E2328)).goldFrame(cut = 0.dp, bg = null, border = Brush.verticalGradient(listOf(RC.Gold4, RC.Gold5)))
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = body(12.sp, RC.Gold1, FontWeight.SemiBold)) }
}

/** The client's "START GAME" button: dark body, turquoise frame, arrow on the right end */
@Composable
private fun StartGameButton(text: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val t by frameTime()
    Box(
        modifier.height(46.dp).scale(if (pressed) 0.98f else 1f).clickable(src, null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height; val tip = h * 0.38f
            val p = Path().apply { moveTo(0f, 0f); lineTo(w - tip, 0f); lineTo(w, h / 2); lineTo(w - tip, h); lineTo(0f, h); close() }
            drawPath(p, Brush.verticalGradient(listOf(Color(0xFF1E2328), Color(0xFF0F1418))))
            if (enabled) {
                glowPath(p, Color(0xFF0AC8B9).copy(alpha = 0.18f + 0.12f * sin(t * 2f)), 2.dp.toPx(), 10.dp.toPx())
                drawPath(p, Brush.verticalGradient(listOf(Color(0xFF0AC8B9), Color(0xFF0397AB), Color(0xFF005A82))), style = Stroke(2.dp.toPx()))
                // thin inner line
                val i = 4.dp.toPx()
                val ip = Path().apply { moveTo(i, i); lineTo(w - tip - i * 0.4f, i); lineTo(w - i * 1.2f, h / 2); lineTo(w - tip - i * 0.4f, h - i); lineTo(i, h - i); close() }
                drawPath(ip, Color(0x330AC8B9), style = Stroke(1.dp.toPx()))
            } else drawPath(p, RC.Grey2, style = Stroke(1.5.dp.toPx()))
        }
        Text(text, style = display(15.sp, color = if (enabled) Color(0xFFCDFAFA) else RC.Grey2, spacing = 1.5.sp, weight = FontWeight.Bold))
    }
}
