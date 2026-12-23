package io.github.salihcimen.kite.ui.screens

import io.github.salihcimen.kite.data.t
import io.github.salihcimen.kite.data.up
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.salihcimen.kite.data.ChampSelectModel
import io.github.salihcimen.kite.data.Champions
import io.github.salihcimen.kite.data.CsStage
import io.github.salihcimen.kite.data.LcuState
import io.github.salihcimen.kite.data.OfferView
import io.github.salihcimen.kite.data.Positions
import io.github.salihcimen.kite.data.Prefs
import io.github.salihcimen.kite.data.Queues
import io.github.salihcimen.kite.data.Remote
import io.github.salihcimen.kite.data.Roles
import io.github.salihcimen.kite.data.SwapKind
import io.github.salihcimen.kite.data.TeamMember
import io.github.salihcimen.kite.ui.components.BevelShape
import io.github.salihcimen.kite.ui.components.BtnStyle
import io.github.salihcimen.kite.ui.components.ChampIcon
import io.github.salihcimen.kite.ui.components.POSITIONS
import io.github.salihcimen.kite.ui.components.PositionChip
import androidx.compose.material.icons.filled.Star
import io.github.salihcimen.kite.ui.components.DotsText
import io.github.salihcimen.kite.ui.components.EaseOutBack
import io.github.salihcimen.kite.ui.components.FrameButton
import io.github.salihcimen.kite.ui.components.GrayFilter
import io.github.salihcimen.kite.ui.components.HexButton
import io.github.salihcimen.kite.ui.components.Portrait
import io.github.salihcimen.kite.ui.components.RoleIcon
import io.github.salihcimen.kite.ui.components.SplashBackdrop
import io.github.salihcimen.kite.ui.components.TimerBar
import io.github.salihcimen.kite.ui.components.frameTime
import io.github.salihcimen.kite.ui.components.glowCircle
import io.github.salihcimen.kite.ui.components.glowPath
import io.github.salihcimen.kite.ui.components.goldFrame
import io.github.salihcimen.kite.ui.components.bevelPath
import io.github.salihcimen.kite.ui.components.nowMillis
import io.github.salihcimen.kite.ui.theme.RC
import io.github.salihcimen.kite.ui.theme.body
import io.github.salihcimen.kite.ui.theme.display
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.sin

@Composable
fun ChampSelectScreen(st: LcuState) {
    val session = st.session ?: return
    val m = remember(session) { ChampSelectModel(session) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val byId by Champions.byId.collectAsState()

    LaunchedEffect(session.gameId) {
        Champions.ensureLoaded()
        Champions.loadPickable(session.gameId)
    }

    var selPick by remember(session.gameId) { mutableIntStateOf(0) }
    var selBan by remember(session.gameId) { mutableIntStateOf(0) }
    var showRunes by remember(session.gameId) { mutableStateOf(false) }
    var spellSlot by remember(session.gameId) { mutableIntStateOf(0) }
    var showChat by remember(session.gameId) { mutableStateOf(false) }

    val banMode = m.myTurnIsBan || (m.stage == CsStage.Banning && m.myBan?.completed == false)
    val selected = if (banMode) selBan else selPick

    // When your turn comes: vibrate + hover the champion chosen earlier
    LaunchedEffect(m.myActive?.id) {
        val a = m.myActive ?: return@LaunchedEffect
        vibrate(ctx, longArrayOf(0, 120, 80, 120))
        io.github.salihcimen.kite.data.LolFx.play(if (a.type == "ban") io.github.salihcimen.kite.data.LolFx.S.YourBan else io.github.salihcimen.kite.data.LolFx.S.YourPick)
        if (a.type == "ban" && selBan > 0 && !m.unavailableForBan(selBan) && a.championId != selBan) Remote.hover(a.id, selBan, quiet = true)
        if (a.type == "pick") {
            if (selPick > 0 && !m.unavailableForPick(selPick) && a.championId != selPick) Remote.hover(a.id, selPick, quiet = true)
            else if (a.championId > 0) selPick = a.championId
        }
    }
    // stay in sync with the hover on the server
    LaunchedEffect(m.myActive?.championId) {
        val a = m.myActive ?: return@LaunchedEffect
        if (a.championId > 0) { if (a.type == "ban") selBan = a.championId else selPick = a.championId }
    }
    // intent during planning
    LaunchedEffect(m.me?.championPickIntent) { m.me?.championPickIntent?.takeIf { it > 0 && selPick == 0 }?.let { selPick = it } }

    // lock-in animation
    val lockAnim = remember { Animatable(0f) }
    var lockText by remember { mutableStateOf("") }
    var lockBan by remember { mutableStateOf(false) }
    val pickDone = m.myPick?.completed == true
    val banDone = m.myBan?.completed == true
    var prevPick by remember(session.gameId) { mutableStateOf(pickDone) }
    var prevBan by remember(session.gameId) { mutableStateOf(banDone) }
    LaunchedEffect(pickDone, banDone) {
        val newPick = pickDone && !prevPick
        val newBan = banDone && !prevBan
        prevPick = pickDone; prevBan = banDone
        if (newPick || newBan) {
            lockBan = newBan && !newPick
            lockText = if (lockBan) t("YASAKLANDI", "BANNED") else t("KİLİTLENDİ", "LOCKED IN")
            vibrate(ctx, longArrayOf(0, 40, 60, 90))
            lockAnim.snapTo(0f)
            lockAnim.animateTo(1f, tween(1500))
        }
    }

    val myChamp = m.me?.let { m.displayChampion(it).first }?.takeIf { it > 0 } ?: selPick
    if (pickDone && myChamp > 0) lastChampion = myChamp
    val accent = when {
        banMode -> RC.Red
        m.isMyTurn -> RC.Blue2
        else -> RC.Gold2
    }

    Box(Modifier.fillMaxSize().background(RC.Bg)) {
        SplashBackdrop(
            championId = if (banMode) 0 else myChamp, skinId = m.me?.selectedSkinId ?: 0,
            modifier = Modifier.fillMaxSize(), dim = if (m.stage == CsStage.Finalization) 0.35f else 0.62f,
            tint = if (banMode) Color(0xFF12030A) else RC.Bg,
        )
        if (banMode) Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color.Transparent, RC.Red4.copy(alpha = 0.7f)), radius = 1600f)))

        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            CsHeader(st, m, accent)
            TeamPanel(m)
            BansRow(m)
            val showGrid = !(m.stage == CsStage.Finalization || m.stage == CsStage.Starting || (pickDone && !banMode))
            AnimatedContent(showGrid, Modifier.weight(1f), transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(200)) }, label = "mid") { grid ->
                if (grid) {
                    ChampionGrid(
                        m = m, banMode = banMode, selected = selected,
                        onSelect = { id ->
                            io.github.salihcimen.kite.data.LolFx.play(io.github.salihcimen.kite.data.LolFx.S.Thumb)
                            if (banMode) {
                                selBan = id
                                m.myActive?.takeIf { it.type == "ban" }?.let { a -> scope.launch { Remote.hover(a.id, id) } }
                            } else {
                                selPick = id
                                val a = m.myActive
                                if (a != null && a.type == "pick") scope.launch { Remote.hover(a.id, id) }
                                else if (m.canDeclareIntent) scope.launch { Remote.hover(m.myPick!!.id, id) }
                            }
                        },
                    )
                } else {
                    FinalPanel(m, myChamp, onRunes = { showRunes = true })
                }
            }
            AutoPlanBanner(st, byId[st.autoPlan?.champ ?: 0]?.name)
            BottomBar(m, banMode, selected, byId[selected]?.name ?: "", showGrid = !(m.stage == CsStage.Finalization || (pickDone && !banMode)),
                onLock = {
                    val a = m.myActive
                    android.util.Log.i("KiteCS", "lock in: action=${a?.id} type=${a?.type} champion=$selected")
                    if (a != null) scope.launch { Remote.lockIn(a.id, selected) }
                },
                onRunes = { showRunes = true },
                onSpell = { spellSlot = it },
            )
        }

        // lock effect
        val lp = lockAnim.value
        if (lp > 0f && lp < 1f) LockBurst(lp, lockText, lockBan)

        // incoming swap request
        AnimatedVisibility(
            visible = m.incoming != null, modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(),
        ) {
            val inc = remember(m.incoming?.offer?.id) { m.incoming }
            if (inc != null) OfferDialog(inc, m)
        }
        // sent swap waiting for an answer: can be cancelled
        AnimatedVisibility(
            visible = m.outgoing != null && m.incoming == null, modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 92.dp),
            enter = slideInVertically { it / 2 } + fadeIn(), exit = fadeOut(),
        ) {
            val out = remember(m.outgoing?.offer?.id) { m.outgoing }
            if (out != null) OutgoingOffer(out, m)
        }

        // chat button (bottom left, above the bottom bar)
        if (!showRunes && spellSlot == 0) ChatButton(st, Modifier.align(Alignment.TopStart).statusBarsPadding().padding(start = 10.dp, top = 8.dp)) { showChat = true }
        AnimatedVisibility(spellSlot != 0, enter = fadeIn(tween(180)), exit = fadeOut(tween(150))) {
            SpellPicker(m, spellSlot.coerceAtLeast(1), st.gameflow?.gameData?.queue?.gameMode ?: "CLASSIC") { spellSlot = 0 }
        }
        AnimatedVisibility(showChat, enter = fadeIn(tween(200)) + slideInVertically { it / 3 }, exit = fadeOut(tween(150))) {
            ChatSheet(st) { showChat = false }
        }
        AnimatedVisibility(showRunes, enter = fadeIn(tween(250)) + scaleIn(initialScale = 0.96f), exit = fadeOut(tween(200))) {
            Box(Modifier.fillMaxSize()) {
                RunesScreen(
                    championId = myChamp, position = m.me?.assignedPosition ?: "",
                    mapId = if ((st.gameflow?.gameData?.queue?.gameMode ?: "") in setOf("ARAM", "KIWI")) 12 else 11,
                    onClose = { showRunes = false },
                )
                RunesTimerChip(st, m, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 14.dp))
            }
        }
    }
}

// ------------------------------------------------------------------ header

/** Small timer that shows the pick time even while the rune screen is open (like the client). */
@Composable
private fun RunesTimerChip(st: LcuState, m: ChampSelectModel, modifier: Modifier = Modifier) {
    val now by nowMillis()
    val t = m.s.timer
    if (t.isInfinite) return
    val remainingMs = (t.adjustedTimeLeftInPhase - (now - st.sessionAt)).coerceAtLeast(0)
    val secs = ceil(remainingMs / 1000.0).toInt()
    val urgent = secs <= 10 && m.isMyTurn
    val c = if (urgent) RC.Red1 else RC.Gold1
    Column(modifier.width(84.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(secs.toString(), style = display(22.sp, color = c, spacing = 1.sp))
        TimerBar(remainingMs.toFloat() / t.totalTimeInPhase.coerceAtLeast(1), if (urgent) RC.Red else RC.Blue2, Modifier.fillMaxWidth())
        if (m.isMyTurn) Text(t("SIRA SENDE", "YOUR TURN"), style = display(9.sp, color = c, spacing = 1.sp), maxLines = 1)
    }
}

@Composable
private fun CsHeader(st: LcuState, m: ChampSelectModel, accent: Color) {
    val now by nowMillis()
    val t = m.s.timer
    val remainingMs = (t.adjustedTimeLeftInPhase - (now - st.sessionAt)).coerceAtLeast(0)
    val total = t.totalTimeInPhase.coerceAtLeast(1)
    val secs = ceil(remainingMs / 1000.0).toInt()
    val (title, sub) = headerText(m)
    val urgent = secs <= 5 && m.isMyTurn
    val pulse by frameTime()
    Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedContent(title, transitionSpec = { (fadeIn(tween(300)) + slideInVertically { -it / 2 }) togetherWith fadeOut(tween(150)) }, label = "title") { tt ->
            Text(tt, style = display(19.sp, color = if (m.myTurnIsBan) RC.Red1 else RC.Gold1, spacing = 2.sp), textAlign = TextAlign.Center)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            TimerBar(remainingMs.toFloat() / total, accent, Modifier.weight(1f))
            Text(
                if (t.isInfinite) "∞" else "$secs",
                style = display(34.sp, color = if (urgent) RC.Red1 else RC.Gold1, weight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 14.dp).graphicsLayer {
                    val k = if (urgent) 1f + 0.08f * sin(pulse * 10f) else 1f
                    scaleX = k; scaleY = k
                },
            )
            TimerBar(remainingMs.toFloat() / total, accent, Modifier.weight(1f))
        }
        Text(sub, style = body(12.sp, RC.Grey1, spacing = 0.5.sp))
    }
}

private fun headerText(m: ChampSelectModel): Pair<String, String> = when (m.stage) {
    CsStage.Planning -> t("NİYETİNİ BELİRT", "DECLARE YOUR PICK") to t("Oynamak istediğin şampiyonu takımına göster", "Show your team the champion you want to play")
    CsStage.Banning -> if (m.myTurnIsBan) t("BİR ŞAMPİYON YASAKLA!", "BAN A CHAMPION!") to t("Yasaklamak için seç ve onayla", "Select and confirm to ban") else t("YASAKLAMA AŞAMASI", "BAN PHASE") to t("Diğer oyuncular yasaklıyor", "Other players are banning")
    CsStage.Picking -> when {
        m.isMyTurn -> t("ŞAMPİYONUNU SEÇ!", "PICK YOUR CHAMPION!") to t("Seç ve kilitle", "Pick and lock in")
        m.actingCells.any { m.isAlly(it) } -> t("TAKIM ARKADAŞIN SEÇİYOR", "A TEAMMATE IS PICKING") to t("Sıranı bekle", "Wait your turn")
        else -> t("RAKİP TAKIM SEÇİYOR", "ENEMY TEAM IS PICKING") to t("Sıranı bekle", "Wait your turn")
    }
    CsStage.Finalization -> t("SON HAZIRLIKLAR", "FINALIZATION") to t("Rünlerini ayarla, takas yap", "Set your runes and trade")
    CsStage.Starting -> t("OYUN BAŞLIYOR", "GAME STARTING") to t("İyi şanslar, sihirdar!", "Good luck, summoner!")
    CsStage.Unknown -> t("ŞAMPİYON SEÇİMİ", "CHAMPION SELECT") to ""
}

// ------------------------------------------------------------------ teams

@Composable
private fun TeamPanel(m: ChampSelectModel) {
    var expanded by remember(m.s.gameId) { mutableStateOf(true) }
    // Shrink the teams to make room for the list when it's my turn
    LaunchedEffect(m.isMyTurn) { expanded = !m.isMyTurn }
    Column(Modifier.fillMaxWidth().animateContentSize(spring(stiffness = 400f)).padding(horizontal = 8.dp)) {
        Row(
            Modifier.fillMaxWidth().clickable(remember { MutableInteractionSource() }, null) { expanded = !expanded }.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(t("TAKIMIN", "YOUR TEAM"), style = display(10.sp, color = RC.Blue2, spacing = 2.sp), modifier = Modifier.weight(1f))
            Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null, tint = RC.Gold4, modifier = Modifier.size(18.dp))
            Text(if (m.s.theirTeam.isEmpty()) "" else t("RAKİP", "ENEMY"), style = display(10.sp, color = RC.Red1, spacing = 2.sp), modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        }
        if (expanded) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(Modifier.weight(if (m.s.theirTeam.isEmpty()) 1f else 1.45f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    m.s.myTeam.forEachIndexed { i, mem -> TeamRow(mem, m, ally = true, index = i) }
                }
                if (m.s.theirTeam.isNotEmpty()) Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    m.s.theirTeam.forEachIndexed { i, mem -> TeamRow(mem, m, ally = false, index = i) }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    m.s.myTeam.forEach { mem -> CompactPortrait(mem, m, true) }
                }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End)) {
                    m.s.theirTeam.forEach { mem -> CompactPortrait(mem, m, false) }
                }
            }
        }
    }
}

@Composable
private fun CompactPortrait(mem: TeamMember, m: ChampSelectModel, ally: Boolean) {
    val (champ, locked) = m.displayChampion(mem)
    val acting = mem.cellId in m.actingCells
    val local = mem.cellId == m.localCell
    Portrait(
        champ, 32.dp, ring = if (local) RC.goldBorderBright else if (ally) RC.goldBorder else Brush.verticalGradient(listOf(RC.Red3, RC.Red4)),
        ringWidth = if (local) 2.dp else 1.dp, alpha = if (locked) 1f else 0.55f, gray = !locked && champ > 0,
        glow = if (acting) (if (m.currentType == "ban") RC.Red else RC.Blue2) else null,
    )
}

@Composable
private fun TeamRow(mem: TeamMember, m: ChampSelectModel, ally: Boolean, index: Int) {
    val (champ, locked) = m.displayChampion(mem)
    val acting = mem.cellId in m.actingCells
    val local = mem.cellId == m.localCell
    val banAct = m.banOf(mem.cellId)
    val actingBan = acting && m.currentType == "ban"
    val champName = Champions.name(champ)
    val offers = if (ally && !local) m.offersFor(mem.cellId) else emptyList()
    val glowColor = if (actingBan) RC.Red else RC.Blue2

    // the row glows when locked in
    val lockFlash = remember(mem.cellId) { Animatable(0f) }
    LaunchedEffect(locked) { if (locked && champ > 0) { lockFlash.snapTo(1f); lockFlash.animateTo(0f, tween(900)) } }
    val t by frameTime()

    Box(
        Modifier.fillMaxWidth().height(50.dp).clip(BevelShape(4.dp))
            .drawBehind {
                drawRect(Brush.horizontalGradient(if (ally) listOf(RC.Bg2.copy(alpha = 0.85f), RC.Bg.copy(alpha = 0.6f)) else listOf(RC.Bg.copy(alpha = 0.6f), RC.Bg2.copy(alpha = 0.85f))))
            },
    ) {
        // champion tile background
        if (champ > 0) {
            io.github.salihcimen.kite.ui.components.RetryImage(
                url = Remote.championTile(champ, if (locked) mem.selectedSkinId else 0),
                contentScale = ContentScale.Crop, alpha = if (locked) 0.55f else 0.25f,
                colorFilter = if (locked) null else GrayFilter,
                modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.0f },
            )
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
                if (ally) listOf(Color.Transparent, RC.Bg.copy(alpha = 0.92f)) else listOf(RC.Bg.copy(alpha = 0.92f), Color.Transparent),
            )))
        }
        // active player glow
        if (acting || local || lockFlash.value > 0f) {
            Canvas(Modifier.fillMaxSize()) {
                val path = bevelPath(size, 4.dp.toPx(), 0.5.dp.toPx())
                if (acting) {
                    val k = 0.5f + 0.5f * sin(t * 4f)
                    drawPath(path, glowColor.copy(alpha = 0.45f + 0.4f * k), style = Stroke(1.5.dp.toPx()))
                    drawRect(Brush.horizontalGradient(
                        if (ally) listOf(glowColor.copy(alpha = 0.18f * k), Color.Transparent) else listOf(Color.Transparent, glowColor.copy(alpha = 0.18f * k)),
                    ))
                } else if (local) drawPath(path, RC.Gold3.copy(alpha = 0.8f), style = Stroke(1.dp.toPx()))
                if (lockFlash.value > 0f) drawRect(RC.Gold1.copy(alpha = lockFlash.value * 0.35f))
                if (local) {
                    val x = if (ally) 0f else size.width - 3.dp.toPx()
                    drawRect(Brush.verticalGradient(listOf(RC.Gold1, RC.Gold3)), Offset(x, 0f), androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height))
                }
            }
        }
        Row(
            Modifier.fillMaxSize().padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (ally) Arrangement.Start else Arrangement.End,
        ) {
            val portrait: @Composable () -> Unit = {
                Portrait(
                    champ, 40.dp,
                    ring = if (local) RC.goldBorderBright else if (ally) RC.goldBorder else Brush.verticalGradient(listOf(RC.Red3, RC.Gold5)),
                    ringWidth = if (local) 2.dp else 1.dp, alpha = if (locked) 1f else 0.6f, gray = !locked && champ > 0,
                    glow = if (acting) glowColor else null,
                ) { RoleIcon(mem.assignedPosition, Modifier.size(18.dp), RC.Gold4) }
            }
            val texts: @Composable () -> Unit = {
                Column(Modifier.padding(horizontal = 7.dp).weight(1f), horizontalAlignment = if (ally) Alignment.Start else Alignment.End) {
                    val top = when {
                        champName.isNotBlank() && (locked || champ > 0) -> champName.uppercase()
                        mem.assignedPosition.isNotBlank() -> Positions.short(mem.assignedPosition)
                        else -> ""
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (ally && mem.assignedPosition.isNotBlank() && champ > 0) { RoleIcon(mem.assignedPosition, Modifier.size(11.dp), RC.Gold3); Spacer(Modifier.width(4.dp)) }
                        Text(top, style = display(11.sp, color = if (locked) RC.Gold1 else RC.Gold3, spacing = 0.8.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (acting) DotsText(if (actingBan) t("Yasaklıyor", "Banning") else t("Seçiyor", "Picking"), body(11.sp, glowColor, FontWeight.Medium))
                    else Text(
                        when {
                            local -> t("Sen", "You")
                            mem.gameName.isNotBlank() -> mem.gameName
                            m.isBot(mem) -> t("Bilgisayar", "Computer")
                            ally -> t("Takım arkadaşı ${index + 1}", "Teammate ${index + 1}")
                            else -> t("Rakip ${index + 1}", "Enemy ${index + 1}")
                        },
                        style = body(11.sp, if (local) RC.Gold2 else RC.Grey1), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            val banBadge: @Composable () -> Unit = {
                if (banAct != null && banAct.championId > 0 && (ally || banAct.completed)) BanMini(banAct.championId, banAct.completed, 20)
            }
            if (ally) {
                portrait(); texts(); banBadge()
                offers.forEach { o -> Spacer(Modifier.width(4.dp)); SwapButton(o) }
            } else {
                banBadge(); texts(); portrait()
            }
        }
    }
}

@Composable
private fun BanMini(id: Int, done: Boolean, sizeDp: Int) {
    Box(Modifier.size(sizeDp.dp)) {
        ChampIcon(id, Modifier.fillMaxSize(), gray = done, alpha = if (done) 0.75f else 0.9f, shape = BevelShape(2.dp))
        Canvas(Modifier.fillMaxSize()) {
            drawRect(if (done) RC.Red else RC.Red1, style = Stroke(1.dp.toPx()))
            drawLine(RC.Red, Offset(size.width * 0.15f, size.height * 0.85f), Offset(size.width * 0.85f, size.height * 0.15f), 1.5.dp.toPx(), StrokeCap.Round)
        }
    }
}

@Composable
private fun SwapButton(ov: OfferView) {
    val t by frameTime()
    val sent = ov.offer.state == "SENT"
    Box(
        Modifier.size(30.dp)
            .goldFrame(cut = 4.dp, border = if (sent) Brush.verticalGradient(listOf(RC.Blue1, RC.Blue3)) else RC.goldBorderBright, glow = if (sent) RC.Blue3 else null)
            .clickable {
                io.github.salihcimen.kite.data.LolFx.play(io.github.salihcimen.kite.data.LolFx.S.Swap)
                if (sent) Remote.swap(ov.kind, ov.offer.id, "cancel")
                else { Remote.swap(ov.kind, ov.offer.id, "request"); Remote.toast(t("${ov.kind.title} isteği gönderildi", "${ov.kind.title} request sent")) }
            },
        contentAlignment = Alignment.Center,
    ) {
        val icon = when (ov.kind) {
            SwapKind.Trade -> Icons.Default.SwapHoriz
            SwapKind.Position -> Icons.Default.SwapVert
            SwapKind.PickOrder -> Icons.Default.FormatListNumbered
        }
        Icon(icon, ov.kind.title, tint = if (sent) RC.Blue1 else RC.Gold1,
            modifier = Modifier.size(17.dp).alpha(if (sent) 0.55f + 0.45f * kotlin.math.sin(t * 5f).let { it * it } else 1f))
    }
}

// ------------------------------------------------------------------ bans

@Composable
private fun BansRow(m: ChampSelectModel) {
    if (m.banSlots == 0) return
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(m.banSlots) { i -> BanSlot(m.myTeamBans.getOrNull(i)) }
        }
        Text(t("YASAKLAR", "BANS"), style = display(9.sp, color = RC.Grey2, spacing = 2.sp), modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(m.banSlots) { i -> BanSlot(m.theirTeamBans.getOrNull(i)) }
        }
    }
}

@Composable
private fun BanSlot(id: Int?) {
    Box(Modifier.size(24.dp)) {
        AnimatedContent(id ?: 0, transitionSpec = { (scaleIn(initialScale = 1.6f, animationSpec = tween(350, easing = EaseOutBack)) + fadeIn()) togetherWith fadeOut() }, label = "ban") { b ->
            if (b > 0) BanMini(b, true, 24)
            else Canvas(Modifier.fillMaxSize()) {
                drawRect(RC.Bg2.copy(alpha = 0.8f))
                drawRect(RC.Gold5, style = Stroke(1.dp.toPx()))
                drawLine(RC.Gold5, Offset(size.width * 0.25f, size.height * 0.75f), Offset(size.width * 0.75f, size.height * 0.25f), 1.dp.toPx())
            }
        }
    }
}

// ------------------------------------------------------------------ champion list

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChampionGrid(m: ChampSelectModel, banMode: Boolean, selected: Int, onSelect: (Int) -> Unit) {
    val champs by Champions.list.collectAsState()
    val pickable by Champions.pickable.collectAsState()
    val localFavs by Prefs.favorites.collectAsState()
    val positions by Champions.positions.collectAsState()
    val lolFavs by Champions.lolFavs.collectAsState()
    var query by remember { mutableStateOf("") }
    // default: your own lane (like the client)
    var role by remember { mutableStateOf(m.me?.assignedPosition?.uppercase()?.takeIf { it in POSITIONS }) }
    var favOnly by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { Champions.loadPickerData() }
    // favorites from the client (selected lane, or all) + ones added in the app with a long press
    val favs = remember(lolFavs, localFavs, role) { localFavs + (role?.let { lolFavs[it] } ?: lolFavs.values.flatten()) }

    val list = remember(champs, query, role, favOnly, favs, positions) {
        val q = query.trim().lowercase()
        champs.filter { c ->
            (q.isEmpty() || c.name.lowercase().contains(q) || c.alias.lowercase().contains(q)) &&
                (q.isNotEmpty() || role == null || positions.isEmpty() || role in positions[c.id].orEmpty() || c.id in favs) &&
                (!favOnly || c.id in favs)
        }.sortedByDescending { it.id in favs }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).height(36.dp).goldFrame(cut = 4.dp, border = Brush.verticalGradient(listOf(RC.Gold4, RC.Gold5))).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Search, null, tint = RC.Gold4, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text(t("Şampiyon ara", "Search champions"), style = body(13.sp, RC.Grey2))
                    BasicTextField(query, { query = it }, singleLine = true, textStyle = body(13.sp, RC.Gold1), cursorBrush = SolidColor(RC.Blue2), modifier = Modifier.fillMaxWidth())
                }
            }
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier.size(36.dp).goldFrame(cut = 4.dp, border = if (favOnly) RC.goldBorderBright else Brush.verticalGradient(listOf(RC.Gold4, RC.Gold5)), glow = if (favOnly) RC.Gold4 else null)
                    .clickable { favOnly = !favOnly },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.Star, t("Favoriler", "Favorites"), tint = if (favOnly) RC.Gold1 else RC.Gold4, modifier = Modifier.size(18.dp)) }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(t("TÜMÜ", "ALL"), role == null) { role = null }
            POSITIONS.forEach { r -> PositionChip(r, role == r) { role = if (role == r) null else r } }
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(66.dp),
            contentPadding = PaddingValues(bottom = 8.dp, top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(list, key = { it.id }) { c ->
                val notOwned = !banMode && pickable != null && c.id !in pickable!!
                val disabled = notOwned || if (banMode) m.unavailableForBan(c.id) else m.unavailableForPick(c.id)
                ChampTile(
                    id = c.id, name = c.name, selected = c.id == selected, disabled = disabled, fav = c.id in favs, ban = banMode,
                    onClick = { if (!disabled) onSelect(c.id) },
                    onLong = { Prefs.toggleFavorite(c.id) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
private fun FilterChip(text: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.height(26.dp)
            .goldFrame(cut = 3.dp, bg = Brush.verticalGradient(if (on) listOf(RC.Blue5, RC.Bg) else listOf(RC.Bg2.copy(alpha = 0.8f), RC.Bg.copy(alpha = 0.8f))),
                border = if (on) Brush.verticalGradient(listOf(RC.Blue1, RC.Blue3)) else Brush.verticalGradient(listOf(RC.Gold5, RC.Gold5)))
            .clickable(onClick = onClick).padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = display(10.sp, color = if (on) RC.Blue1 else RC.Gold3, spacing = 1.sp)) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChampTile(id: Int, name: String, selected: Boolean, disabled: Boolean, fav: Boolean, ban: Boolean, onClick: () -> Unit, onLong: () -> Unit, modifier: Modifier) {
    val sc by animateFloatAsState(if (selected) 1.06f else 1f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "tile")
    val t by frameTime()
    val selColor = if (ban) RC.Red else RC.Gold2
    Column(modifier.combinedClickable(onClick = onClick, onLongClick = onLong), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(58.dp).graphicsLayer { scaleX = sc; scaleY = sc }
                .drawWithContent {
                    if (selected) {
                        val k = 0.6f + 0.4f * sin(t * 4f)
                        glowPath(bevelPath(size, 3.dp.toPx()), selColor.copy(alpha = k), 3.dp.toPx(), 8.dp.toPx())
                    }
                    drawContent()
                    val p = bevelPath(size, 3.dp.toPx())
                    drawPath(p, if (selected) Brush.verticalGradient(if (ban) listOf(RC.Red1, RC.Red3) else listOf(RC.Gold1, RC.Gold3)) else SolidColor(if (disabled) RC.Grey3 else RC.Gold5), style = Stroke(if (selected) 2.dp.toPx() else 1.dp.toPx()))
                    if (selected && ban) drawLine(RC.Red.copy(alpha = 0.9f), Offset(size.width * 0.12f, size.height * 0.88f), Offset(size.width * 0.88f, size.height * 0.12f), 2.5.dp.toPx(), StrokeCap.Round)
                },
        ) {
            ChampIcon(id, Modifier.fillMaxSize().padding(1.dp), gray = disabled, alpha = if (disabled) 0.35f else 1f, shape = BevelShape(3.dp))
            if (fav) Icon(Icons.Default.Star, null, tint = RC.Gold1, modifier = Modifier.align(Alignment.TopEnd).padding(2.dp).size(12.dp))
        }
        Spacer(Modifier.height(3.dp))
        Text(name, style = body(10.sp, if (selected) RC.Gold1 else if (disabled) RC.Grey2 else RC.Grey1), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

// ------------------------------------------------------------------ bottom

@Composable
private fun BottomBar(m: ChampSelectModel, banMode: Boolean, selected: Int, selName: String, showGrid: Boolean, onLock: () -> Unit, onRunes: () -> Unit, onSpell: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, RC.Bg.copy(alpha = 0.95f)))).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RunesChip(onRunes)
        Spacer(Modifier.width(6.dp))
        SpellChip(m.me?.spell1Id?.toLong() ?: 0L) { onSpell(1) }
        Spacer(Modifier.width(4.dp))
        SpellChip(m.me?.spell2Id?.toLong() ?: 0L) { onSpell(2) }
        Spacer(Modifier.width(10.dp))
        if (showGrid) {
            val validSel = selected > 0 && !(if (banMode) m.unavailableForBan(selected) else m.unavailableForPick(selected))
            val text = when {
                m.isMyTurn && banMode -> t("YASAKLA", "BAN")
                m.isMyTurn -> t("KİLİTLE", "LOCK IN")
                m.canDeclareIntent && selected > 0 -> t("NİYET: ${selName.uppercase()}", "HOVER: ${selName.uppercase()}")
                selected > 0 -> t("SIRANI BEKLE", "WAIT YOUR TURN")
                else -> t("ŞAMPİYON SEÇ", "PICK A CHAMPION")
            }
            HexButton(
                text, onLock, Modifier.weight(1f),
                enabled = m.isMyTurn && validSel,
                style = if (banMode) BtnStyle.Red else BtnStyle.Teal,
                pulse = m.isMyTurn && validSel, textSize = if (text.length > 14) 14.sp else 18.sp,
                sfx = if (banMode) io.github.salihcimen.kite.data.LolFx.S.Ban else io.github.salihcimen.kite.data.LolFx.S.LockIn,
            )
        } else {
            HexButton(t("RÜNLERİ DÜZENLE", "EDIT RUNES"), onRunes, Modifier.weight(1f), style = BtnStyle.Gold, textSize = 15.sp)
        }
    }
}

@Composable
private fun SpellChip(id: Long, onClick: () -> Unit) {
    val list by io.github.salihcimen.kite.data.Spells.list.collectAsState()
    LaunchedEffect(Unit) { io.github.salihcimen.kite.data.Spells.ensureLoaded() }
    val sp = list.firstOrNull { it.id == id }
    Box(
        Modifier.size(38.dp).goldFrame(cut = 0.dp, bg = Brush.verticalGradient(listOf(RC.Bg2, RC.Bg)), border = RC.goldBorder).clickable { io.github.salihcimen.kite.data.LolFx.play(io.github.salihcimen.kite.data.LolFx.S.Spells); onClick() },
        contentAlignment = Alignment.Center,
    ) {
        if (sp != null) AsyncImage(model = Remote.assetPath(sp.iconPath), contentDescription = sp.name, modifier = Modifier.size(36.dp))
        else Icon(Icons.Default.Add, null, tint = RC.Gold4, modifier = Modifier.size(16.dp))
    }
}

/** Summoner spell picker (the client's pop-up spell grid) */
@Composable
private fun SpellPicker(m: ChampSelectModel, slot: Int, gameMode: String, onClose: () -> Unit) {
    val list by io.github.salihcimen.kite.data.Spells.list.collectAsState()
    val scope = rememberCoroutineScope()
    val s1 = m.me?.spell1Id?.toLong() ?: 0L
    val s2 = m.me?.spell2Id?.toLong() ?: 0L
    val current = if (slot == 1) s1 else s2
    val spells = remember(list, gameMode) { io.github.salihcimen.kite.data.Spells.forMode(gameMode) }
    var info by remember { mutableStateOf<io.github.salihcimen.kite.data.SummonerSpell?>(spells.firstOrNull { it.id == current }) }
    androidx.activity.compose.BackHandler(onBack = onClose)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).clickable(remember { MutableInteractionSource() }, null, onClick = onClose), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(10.dp)
                .goldFrame(cut = 8.dp, bg = Brush.verticalGradient(listOf(Color(0xF70A1A24), Color(0xFA010A13))))
                .clickable(remember { MutableInteractionSource() }, null) {}.padding(14.dp),
        ) {
            Text(t("SİHİRDAR BÜYÜSÜ", "SUMMONER SPELL") + " ${if (slot == 1) "1 (D)" else "2 (F)"}", style = display(14.sp, spacing = 2.sp))
            Spacer(Modifier.height(10.dp))
            val rows = spells.chunked(5)
            rows.forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { sp ->
                        val sel = sp.id == current
                        val other = sp.id == (if (slot == 1) s2 else s1)
                        Column(Modifier.weight(1f).clickable {
                            io.github.salihcimen.kite.data.LolFx.play(io.github.salihcimen.kite.data.LolFx.S.Grid)
                            info = sp
                            val (a, b) = when {
                                slot == 1 && other -> sp.id to s1   // picking the spell from the other slot swaps them
                                slot == 2 && other -> s2 to sp.id
                                slot == 1 -> sp.id to s2
                                else -> s1 to sp.id
                            }
                            scope.launch { Remote.setSpells(a, b) }
                            onClose()
                        }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(52.dp).goldFrame(cut = 0.dp, bg = null, border = if (sel) RC.goldBorderBright else Brush.verticalGradient(listOf(RC.Gold5, RC.Gold5)), glow = if (sel) RC.Gold3 else null)) {
                                AsyncImage(model = Remote.assetPath(sp.iconPath), contentDescription = sp.name, modifier = Modifier.fillMaxSize().padding(1.dp),
                                    alpha = if (other) 0.5f else 1f)
                            }
                            Text(sp.name, style = body(10.sp, if (sel) RC.Gold1 else RC.Grey1), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(8.dp))
            }
            info?.let {
                Text(it.name.uppercase() + t("  ·  ${it.cooldown} sn", "  ·  ${it.cooldown}s"), style = display(11.sp, color = RC.Gold2, spacing = 1.sp))
                Text(it.description.replace(Regex("<[^>]+>"), ""), style = body(11.sp, RC.Grey1), maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun RunesChip(onClick: () -> Unit) {
    val page by io.github.salihcimen.kite.data.Runes.current.collectAsState()
    val perks by io.github.salihcimen.kite.data.Runes.perks.collectAsState()
    LaunchedEffect(Unit) { io.github.salihcimen.kite.data.Runes.refresh() }
    Box(
        Modifier.size(54.dp).drawBehind {
            drawCircle(Brush.radialGradient(listOf(RC.Blue5, RC.Bg)))
            drawCircle(RC.goldBorder, size.minDimension / 2 - 1.dp.toPx(), style = Stroke(1.5.dp.toPx()))
        }.clip(androidx.compose.foundation.shape.CircleShape).clickable { io.github.salihcimen.kite.data.LolFx.play(io.github.salihcimen.kite.data.LolFx.S.Open); onClick() },
        contentAlignment = Alignment.Center,
    ) {
        val keystone = page?.selectedPerkIds?.firstOrNull()?.let { perks[it] }
        if (keystone != null) AsyncImage(model = Remote.assetPath(keystone.iconPath), contentDescription = t("Rünler", "Runes"), modifier = Modifier.size(44.dp))
        else Text(t("RÜN", "RUNES"), style = display(11.sp, color = RC.Gold2))
    }
}

@Composable
private fun FinalPanel(m: ChampSelectModel, champ: Int, onRunes: () -> Unit) {
    val name = Champions.name(champ)
    val enter = remember(champ) { Animatable(0f) }
    LaunchedEffect(champ) { enter.animateTo(1f, tween(700, easing = EaseOutBack)) }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
        Text(
            name.uppercase(), style = display(38.sp, weight = FontWeight.Black, spacing = 4.sp), textAlign = TextAlign.Center,
            modifier = Modifier.graphicsLayer { val e = enter.value; alpha = e.coerceIn(0f, 1f); translationY = (1 - e) * 40f },
        )
        m.me?.assignedPosition?.takeIf { it.isNotBlank() }?.let {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoleIcon(it, Modifier.size(14.dp), RC.Gold2); Spacer(Modifier.width(6.dp))
                Text(Positions.name(it).uppercase(), style = display(12.sp, color = RC.Gold2, spacing = 2.sp))
            }
        }
        Spacer(Modifier.height(14.dp))
        val trades = m.s.trades.count { it.state == "AVAILABLE" }
        if (m.stage == CsStage.Finalization && trades > 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.SwapHoriz, null, tint = RC.Gold2, modifier = Modifier.size(16.dp))
                Text(t(" Takas için takım arkadaşının yanındaki düğmeye dokun", " Tap the button next to a teammate to swap"), style = body(12.sp, RC.Gold2))
            }
        }
        Spacer(Modifier.height(10.dp))
        RunePageSummary(onRunes)
        Spacer(Modifier.height(10.dp))
    }
}

// ------------------------------------------------------------------ effects / dialogs

@Composable
private fun LockBurst(p: Float, text: String, ban: Boolean) {
    val color = if (ban) RC.Red else RC.Gold2
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2, size.height * 0.55f)
            val e = 1 - (1 - p) * (1 - p)
            drawRect(color.copy(alpha = (1 - p) * 0.18f))
            for (k in 0..2) {
                val q = (e - k * 0.12f).coerceIn(0f, 1f)
                if (q > 0f) drawCircle(color.copy(alpha = (1 - q) * 0.8f), size.width * 0.9f * q, c, style = Stroke((6 - k * 2).dp.toPx() * (1 - q) + 1))
            }
            glowCircle(color.copy(alpha = (1 - p) * 0.6f), c, size.width * 0.25f * e, 40.dp.toPx())
        }
        val a = when { p < 0.15f -> p / 0.15f; p > 0.75f -> (1 - p) / 0.25f; else -> 1f }
        val s = 1.5f - 0.5f * (p / 0.25f).coerceAtMost(1f)
        Text(text, style = display(32.sp, color = if (ban) RC.Red1 else RC.Gold1, weight = FontWeight.Black, spacing = 3.sp), maxLines = 1,
            modifier = Modifier.graphicsLayer { alpha = a; scaleX = s; scaleY = s; translationY = 80f })
    }
}

@Composable
private fun OutgoingOffer(ov: OfferView, m: ChampSelectModel) {
    val other = m.member(ov.offer.cellId)
    val name = other?.gameName?.ifBlank { null } ?: t("takım arkadaşın", "your teammate")
    Row(
        Modifier.padding(horizontal = 14.dp).fillMaxWidth().goldFrame(cut = 6.dp, glow = RC.Blue3,
            bg = Brush.verticalGradient(listOf(Color(0xF20A1E2A), Color(0xF2010A13))))
            .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(ov.kind.title.uppercase() + t(" İSTEĞİ", " REQUEST"), style = display(11.sp, color = RC.Blue1, spacing = 1.sp))
            DotsText(t("$name yanıtlıyor", "$name is responding"), body(12.sp, RC.Gold2))
        }
        FrameButton(t("İPTAL", "CANCEL"), { Remote.swap(ov.kind, ov.offer.id, "cancel") })
    }
}

@Composable
private fun OfferDialog(ov: OfferView, m: ChampSelectModel) {
    val other = m.member(ov.offer.cellId)
    val me = m.me
    val name = other?.gameName?.ifBlank { null } ?: t("Bir takım arkadaşın", "A teammate")
    Column(
        Modifier.fillMaxWidth().padding(12.dp).goldFrame(cut = 10.dp, glow = RC.Blue3,
            bg = Brush.verticalGradient(listOf(Color(0xF20A1E2A), Color(0xF2010A13))))
            .clickable(remember { MutableInteractionSource() }, null) {}.padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(ov.kind.title.uppercase(), style = display(18.sp, color = RC.Blue1, spacing = 2.sp))
        Spacer(Modifier.height(4.dp))
        Text(t("$name seninle ${ov.kind.verbNoun} yapmak istiyor", "$name sent you a ${ov.kind.verbNoun} request"), style = body(13.sp, RC.Gold1), textAlign = TextAlign.Center)
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            when (ov.kind) {
                SwapKind.Trade -> {
                    Portrait(me?.championId ?: 0, 52.dp, ring = RC.goldBorderBright)
                    Icon(Icons.Default.SwapHoriz, null, tint = RC.Blue2, modifier = Modifier.padding(horizontal = 18.dp).size(28.dp))
                    Portrait(other?.championId ?: 0, 52.dp, ring = RC.goldBorderBright)
                }
                SwapKind.Position -> {
                    RoleBadge(me?.assignedPosition ?: "")
                    Icon(Icons.Default.SwapHoriz, null, tint = RC.Blue2, modifier = Modifier.padding(horizontal = 18.dp).size(28.dp))
                    RoleBadge(other?.assignedPosition ?: "")
                }
                SwapKind.PickOrder -> {
                    Text(t("Senin sıran", "Your turn"), style = body(13.sp, RC.Gold2))
                    Icon(Icons.Default.SwapHoriz, null, tint = RC.Blue2, modifier = Modifier.padding(horizontal = 18.dp).size(28.dp))
                    Text(t("Onun sırası", "Their turn"), style = body(13.sp, RC.Gold2))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            FrameButton(t("REDDET", "DECLINE"), { Remote.swap(ov.kind, ov.offer.id, "decline") })
            HexButton(t("KABUL ET", "ACCEPT"), { Remote.swap(ov.kind, ov.offer.id, "accept") }, Modifier.width(170.dp), style = BtnStyle.Teal, height = 46.dp, pulse = true, textSize = 15.sp)
        }
    }
}

@Composable
private fun RoleBadge(pos: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        RoleIcon(pos, Modifier.size(34.dp), RC.Gold1)
        Text(Positions.name(pos), style = body(11.sp, RC.Gold2))
    }
}

@Suppress("unused")
private fun queueLabel(st: LcuState) = Queues.name(st.gameflow?.gameData?.queue?.id ?: 0)


/** Ban/lock-in planned by the bridge automation: countdown and CANCEL (this time only) */
@Composable
private fun AutoPlanBanner(st: LcuState, champName: String?) {
    val plan = st.autoPlan
    AnimatedVisibility(plan != null && plan.champ > 0, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        val p = plan ?: return@AnimatedVisibility
        var now by remember { mutableStateOf(android.os.SystemClock.elapsedRealtime()) }
        LaunchedEffect(p.actionId) { while (true) { now = android.os.SystemClock.elapsedRealtime(); kotlinx.coroutines.delay(100) } }
        val total = p.ms.coerceAtLeast(1)
        val left = (st.autoPlanAt + p.ms - now).coerceIn(0, total.toLong())
        val ban = p.type == "ban"
        val accent = if (ban) RC.Red1 else RC.Blue2
        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).background(RC.Bg.copy(alpha = 0.92f)).goldFrame(cut = 0.dp, bg = null)) {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                ChampIcon(p.champ, Modifier.size(34.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (ban) t("OTOMATİK YASAK", "AUTO BAN") else t("OTOMATİK KİLİT", "AUTO LOCK"), style = display(10.sp, color = accent, spacing = 1.2.sp))
                    Text("${champName ?: t("Şampiyon", "Champion")} · ${(left + 999) / 1000} ${t("sn", "s")}", style = body(13.sp, RC.Gold1, FontWeight.SemiBold), maxLines = 1)
                }
                Text(
                    t("İPTAL", "CANCEL"), style = display(12.sp, color = RC.Gold2, spacing = 1.5.sp),
                    modifier = Modifier.clickable { Remote.cancelAuto(p.actionId) }.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(left.toFloat() / total).height(2.dp).background(accent))
        }
    }
}
