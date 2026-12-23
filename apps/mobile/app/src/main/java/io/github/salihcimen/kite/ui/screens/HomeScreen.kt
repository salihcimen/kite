package io.github.salihcimen.kite.ui.screens

import io.github.salihcimen.kite.data.t
import io.github.salihcimen.kite.data.up
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.drawBehind
import io.github.salihcimen.kite.data.LolFx
import io.github.salihcimen.kite.ui.components.ConfirmBar
import io.github.salihcimen.kite.ui.components.DiamondMark
import io.github.salihcimen.kite.ui.components.LolCheck
import io.github.salihcimen.kite.ui.components.Medallion
import io.github.salihcimen.kite.ui.components.NavGold
import io.github.salihcimen.kite.ui.components.NavTabs
import io.github.salihcimen.kite.ui.components.PlayButton
import io.github.salihcimen.kite.ui.components.XpIcon
import io.github.salihcimen.kite.ui.components.lerpC
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.salihcimen.kite.data.ConnStatus
import io.github.salihcimen.kite.data.LcuState
import io.github.salihcimen.kite.data.Queues
import io.github.salihcimen.kite.data.Remote
import io.github.salihcimen.kite.ui.components.BtnStyle
import io.github.salihcimen.kite.ui.components.DotsText
import io.github.salihcimen.kite.ui.components.Divider
import io.github.salihcimen.kite.ui.components.FrameButton
import io.github.salihcimen.kite.ui.components.GoldSwitch
import io.github.salihcimen.kite.ui.components.HexButton
import io.github.salihcimen.kite.ui.components.OrnamentRings
import io.github.salihcimen.kite.ui.components.Particles
import io.github.salihcimen.kite.ui.components.ProfileIcon
import io.github.salihcimen.kite.ui.components.SectionLabel
import io.github.salihcimen.kite.ui.components.SplashBackdrop
import io.github.salihcimen.kite.ui.components.fmtTime
import io.github.salihcimen.kite.ui.components.frameTime
import io.github.salihcimen.kite.ui.components.glowArc
import io.github.salihcimen.kite.ui.components.glowCircle
import io.github.salihcimen.kite.ui.components.goldFrame
import io.github.salihcimen.kite.ui.components.nowMillis
import io.github.salihcimen.kite.ui.theme.RC
import io.github.salihcimen.kite.ui.theme.body
import io.github.salihcimen.kite.ui.theme.display
import kotlin.math.cos
import kotlin.math.sin

private enum class HomeKind { NoClient, NoLobby, Lobby, Queue, InGame, PostGame }

/** Main tabs: PLAY (lobby/queue), AUTOMATION, SETTINGS; the profile opens from the icon at the top right */
private enum class Tab { Play, Automation, Settings, Profile }

@Composable
fun HomeScreen(st: LcuState) {
    var lobbySettings by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(Tab.Play) }
    var profSub by rememberSaveable { mutableIntStateOf(0) }
    var detail by remember { mutableStateOf<Long?>(null) }
    val kind = when {
        !st.lcu -> HomeKind.NoClient
        st.phase == "Matchmaking" || st.phase == "ReadyCheck" -> HomeKind.Queue
        st.phase == "Lobby" -> HomeKind.Lobby
        st.phase in setOf("GameStart", "InProgress", "Reconnect") -> HomeKind.InGame
        st.phase in setOf("WaitingForStats", "PreEndOfGame", "EndOfGame") -> HomeKind.PostGame
        else -> HomeKind.NoLobby
    }
    // go back to the play tab when the queue / game starts
    LaunchedEffect(kind) { if (kind == HomeKind.Queue || kind == HomeKind.InGame) tab = Tab.Play }
    androidx.activity.compose.BackHandler(enabled = tab != Tab.Play && detail == null) { LolFx.play(LolFx.S.Tab); tab = Tab.Play }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(RC.Bg2, RC.Bg)))) {
        if (tab == Tab.Play && (kind == HomeKind.InGame || kind == HomeKind.PostGame)) {
            SplashBackdrop(myChampion(st), Modifier.fillMaxSize(), dim = 0.5f)
        }
        if (tab == Tab.Play && kind != HomeKind.NoLobby) Particles(Modifier.fillMaxSize(), count = 22)
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            TopBar(st, tab, kind) { t, sub -> if (sub != null) profSub = sub; tab = t }
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val dir = if (targetState.ordinal > initialState.ordinal) 1 else -1
                    (fadeIn(tween(300, 80)) + slideInHorizontally(tween(380, easing = FastOutSlowInEasing)) { it / 5 * dir }) togetherWith
                        (fadeOut(tween(180)) + slideOutHorizontally(tween(300)) { -it / 7 * dir })
                },
                label = "tab", modifier = Modifier.weight(1f),
            ) { t ->
                when (t) {
                    Tab.Profile -> ProfileScreen(st, profSub, onSub = { profSub = it }, onGame = { detail = it })
                    Tab.Automation -> AutomationScreen()
                    Tab.Settings -> SettingsScreen()
                    Tab.Play -> AnimatedContent(
                        targetState = kind,
                        transitionSpec = { (fadeIn(tween(400)) + scaleIn(tween(400), 0.94f)) togetherWith (fadeOut(tween(250)) + scaleOut(tween(250), 1.04f)) },
                        label = "home", modifier = Modifier.fillMaxSize(),
                    ) { k ->
                        when (k) {
                            HomeKind.NoClient -> NoClient()
                            HomeKind.NoLobby -> NoLobby()
                            HomeKind.Lobby, HomeKind.Queue -> if (st.lobby != null) ClientLobby(st, k == HomeKind.Queue) { LolFx.play(LolFx.S.Open); lobbySettings = true } else LobbyView(st, k == HomeKind.Queue)
                            HomeKind.InGame -> InGame(st)
                            HomeKind.PostGame -> PostGame(st)
                        }
                    }
                }
            }
        }
        if (lobbySettings) LobbySettingsSheet(st, onClose = { LolFx.play(LolFx.S.Close); lobbySettings = false },
            queueList = { QueueList(st.lobby?.gameConfig?.queueId ?: 0) { Remote.createLobby(it); lobbySettings = false } })
        androidx.compose.animation.AnimatedVisibility(
            detail != null,
            enter = androidx.compose.animation.slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(200)),
            exit = androidx.compose.animation.slideOutHorizontally(tween(260)) { it } + fadeOut(tween(200)),
        ) { val id = detail; if (id != null) MatchDetailScreen(id, st.summoner?.puuid.orEmpty(), onBack = { detail = null }) }
    }
}

fun myChampion(st: LcuState): Int {
    val puuid = st.summoner?.puuid
    return st.gameflow?.gameData?.playerChampionSelections?.firstOrNull { it.puuid == puuid && puuid?.isNotBlank() == true }?.championId
        ?: lastChampion
}

/** Last champion locked in champ select (fallback for the game screen) */
var lastChampion = 0

/** The client's top bar: PLAY button, tabs, profile icon with level ring on the right and the name below */
@Composable
private fun TopBar(st: LcuState, tab: Tab, kind: HomeKind, onTab: (Tab, Int?) -> Unit) {
    val s = st.summoner
    val inLobby = kind == HomeKind.Lobby || kind == HomeKind.Queue
    val onLobbyPage = inLobby && tab == Tab.Play
    val playLabel = when {
        onLobbyPage -> t("ANA SAYFA", "HOME")
        inLobby -> t("LOBİ", "LOBBY")
        kind == HomeKind.InGame -> t("OYUNDA", "IN GAME")
        else -> t("OYNA", "PLAY")
    }
    Box(
        Modifier.fillMaxWidth().height(64.dp).drawBehind {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF010A13), Color(0xFF02101A))))
            drawLine(Brush.horizontalGradient(listOf(RC.Gold4, RC.Gold3, RC.Gold4)), Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
            drawLine(io.github.salihcimen.kite.ui.components.LolLine, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx())
        },
    ) {
        Row(Modifier.fillMaxSize().padding(start = 8.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.CenterStart) {
                PlayButton(playLabel, active = tab == Tab.Play, onClick = {
                    when {
                        // "HOME" while in a lobby: leaves the lobby and goes back to game selection
                        onLobbyPage && kind == HomeKind.Queue -> Remote.toast(t("Önce aramayı iptal et", "Cancel the search first"))
                        onLobbyPage -> Remote.leaveLobby()
                        else -> onTab(Tab.Play, null)
                    }
                }, modifier = Modifier.padding(start = 24.dp), width = 104.dp, height = 32.dp)
                Medallion(Modifier.size(38.dp))
            }
            Spacer(Modifier.width(2.dp))
            NavTabs(listOf(t("OTOMASYON", "AUTOMATION"), t("AYARLAR", "SETTINGS")), selected = when (tab) { Tab.Automation -> 0; Tab.Settings -> 1; else -> -1 },
                onSelect = { onTab(if (it == 0) Tab.Automation else Tab.Settings, null) }, textSize = 12.sp)
            Spacer(Modifier.weight(1f))
            if (s != null && st.lcu) {
                Column(
                    Modifier.width(76.dp).clickable(remember { MutableInteractionSource() }, null) { if (tab != Tab.Profile) LolFx.play(LolFx.S.Tab); onTab(Tab.Profile, 0) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    XpIcon(s.profileIconId, s.summonerLevel, s.percentCompleteForNextLevel / 100f, 28.dp)
                    Text(s.name, style = display(9.5.sp, color = if (tab == Tab.Profile) RC.Gold1 else NavGold, spacing = 0.3.sp),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 1.dp))
                }
            } else {
                // client closed: account without an icon
                Column(Modifier.width(76.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) { EmptyAvatar(Modifier.size(34.dp)) }
                }
            }
        }
    }
    // today's session: only on the play tab and if there were games
    val today = Remote.settings.collectAsState().value.today
    if (tab == Tab.Play && s != null && st.lcu && today != null && today.wins + today.losses > 0) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
            Text(t("BUGÜN ", "TODAY "), style = display(10.sp, color = RC.Grey2, spacing = 1.sp))
            Text(t("${today.wins}G", "${today.wins}W"), style = body(12.sp, Color(0xFF0ACBE6), androidx.compose.ui.text.font.FontWeight.Bold))
            Text(t(" ${today.losses}M", " ${today.losses}L"), style = body(12.sp, RC.Red, androidx.compose.ui.text.font.FontWeight.Bold))
            if (today.ranked) Text("  ${if (today.lp > 0) "+" else ""}${today.lp} LP", style = body(12.sp, if (today.lp >= 0) Color(0xFF0ACBE6) else RC.Red, androidx.compose.ui.text.font.FontWeight.SemiBold))
        }
        io.github.salihcimen.kite.ui.components.LolRule()
    }
}

/** Account without an icon: the client's empty profile slot */
@Composable
fun EmptyAvatar(modifier: Modifier) {
    Canvas(modifier) {
        val r = size.minDimension / 2
        drawCircle(Brush.verticalGradient(listOf(Color(0xFF1E2328), Color(0xFF0A0E13))), r)
        // head and shoulders silhouette
        drawCircle(Color(0xFF3C3C41), r * 0.32f, Offset(center.x, center.y - r * 0.18f))
        drawArc(Color(0xFF3C3C41), 180f, 180f, true, topLeft = Offset(center.x - r * 0.62f, center.y + r * 0.22f), size = androidx.compose.ui.geometry.Size(r * 1.24f, r * 1.1f))
        drawCircle(Brush.verticalGradient(listOf(RC.Gold3, RC.Gold5)), r - 1.dp.toPx(), style = Stroke(1.5.dp.toPx()))
    }
}

fun phaseLabel(p: String) = when (p) {
    "Lobby" -> t("Lobide", "In lobby")
    "Matchmaking" -> t("Sırada", "In queue")
    "ReadyCheck" -> t("Maç bulundu", "Match found")
    "ChampSelect" -> t("Şampiyon seçiminde", "In champ select")
    "GameStart", "InProgress" -> t("Oyunda", "In game")
    "WaitingForStats", "PreEndOfGame", "EndOfGame" -> t("Maç sonu", "Post-game")
    "Reconnect" -> t("Yeniden bağlan", "Reconnect")
    else -> t("Çevrimiçi", "Online")
}

// ------------------------------------------------------------------ states

@Composable
private fun CenterMessage(title: String, text: String, content: @Composable () -> Unit = {}) {
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
            OrnamentRings(Modifier.fillMaxSize(), accent = RC.Gold3)
            Emblem(Modifier.size(70.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(title, style = display(22.sp, spacing = 3.sp), textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(text, style = body(14.sp), textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        content()
    }
}

@Composable
private fun NoClient() {
    val scope = rememberCoroutineScope()
    var launching by remember { mutableStateOf(false) }
    CenterMessage(
        t("İSTEMCİ KAPALI", "CLIENT CLOSED"),
        t("League of Legends bilgisayarında kapalı. Buradan başlatabilirsin; açıldığında otomatik olarak bağlanırım.", "League of Legends is closed on your computer. Launch it from here and I'll connect as soon as it opens."),
    ) {
        if (launching) DotsText(t("İstemci açılıyor", "Opening the client"), body(13.sp, RC.Blue2))
        else HexButton(t("LOL'Ü BAŞLAT", "LAUNCH LOL"), {
            launching = true
            scope.launch {
                Remote.launchClient().onFailure { Remote.toast(it.message ?: t("Başlatılamadı", "Couldn't start")); launching = false }
                if (launching) { kotlinx.coroutines.delay(90_000); launching = false }
            }
        }, Modifier.fillMaxWidth(0.75f), style = BtnStyle.Teal)
    }
}

private data class Mode(val key: String, val name: String, val top: String, val icon: String, val desc: String, val queues: List<Int>)

private val MODES = listOf(
    Mode("sr", t("SİHİRDAR VADİSİ", "SUMMONER'S RIFT"), "5v5", "Classic_SRU", t("Klasik Sihirdar Vadisi deneyimi. Arkadaşlarınla takım kur, koridorları ele geçir ve rakip Nexus'u yık.", "The classic Summoner's Rift experience. Team up with friends, take the lanes and destroy the enemy Nexus."), listOf(400, 420, 440, 480)),
    Mode("aram", "ARAM", "5v5", "ARAM", t("Tek koridorlu, rastgele şampiyonlu, durmaksızın savaş. Sonsuz Uçurum'da hızlı ve eğlenceli maçlar.", "One lane, random champions, nonstop fighting. Fast and fun games on the Howling Abyss."), listOf(450, 2400)),
    Mode("practice", t("ANTRENMAN", "PRACTICE"), t("ARAÇ", "TOOL"), "Classic_SRU", t("Tek başına, süre ve kaynak sınırı olmadan şampiyonlarını ve kombolarını dene.", "Practice your champions and combos alone, with no time or resource limits."), listOf(Queues.PRACTICE)),
)

private fun modeIcon(m: Mode, active: Boolean) =
    Remote.assetPath("/lol-game-data/assets/content/src/LeagueClient/GameModeAssets/${m.icon}/img/game-select-icon-${if (active) "active" else "default"}.png")

/** The client's game selection screen: mode icons, diamond-marked queue list, CONFIRM bar */
@Composable
private fun NoLobby() {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var queue by rememberSaveable { mutableIntStateOf(400) }
    val m = MODES[mode]
    Box(Modifier.fillMaxSize()) {
    androidx.compose.animation.Crossfade(if (m.key == "aram") "ARAM" else "Classic_SRU", animationSpec = tween(600), label = "bg") { k ->
        coil3.compose.AsyncImage(
            Remote.assetPath("/lol-game-data/assets/content/src/LeagueClient/GameModeAssets/$k/img/parties-background.jpg"), null,
            Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        )
    }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(RC.Bg.copy(alpha = 0.55f), RC.Bg.copy(alpha = 0.35f), RC.Bg.copy(alpha = 0.75f)))))
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
                MODES.forEachIndexed { i, md ->
                    val on = i == mode
                    val k by animateFloatAsState(if (on) 1f else 0f, tween(300), label = "md")
                    Column(
                        Modifier.weight(1f).clickable(remember { MutableInteractionSource() }, null) {
                            if (!on) { LolFx.play(LolFx.S.Grid); mode = i; queue = md.queues.first() }
                        }.drawBehind {
                            // light under the selected mode
                            if (k > 0f) drawOval(
                                Brush.radialGradient(listOf(RC.Gold1.copy(alpha = 0.22f * k), Color.Transparent), Offset(size.width / 2, size.height), size.width / 2),
                                topLeft = Offset(0f, size.height - 40.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width, 80.dp.toPx()),
                            )
                        }.padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.size(70.dp).scale(0.92f + 0.08f * k), contentAlignment = Alignment.Center) {
                            coil3.compose.AsyncImage(modeIcon(md, on), null, Modifier.fillMaxSize())
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(md.top, style = display(11.sp, color = lerpC(NavGold, RC.Gold1, k), spacing = 0.5.sp))
                        Text(md.name, style = display(14.sp, color = lerpC(NavGold, RC.Gold1, k), spacing = 0.8.sp), textAlign = TextAlign.Center, maxLines = 2)
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
            io.github.salihcimen.kite.ui.components.LolRule(Modifier.fillMaxWidth().padding(horizontal = 12.dp))
            AnimatedContent(m, transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(120)) }, label = "mode") { md ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                    Spacer(Modifier.height(14.dp))
                    Text(md.desc, style = body(13.5.sp, RC.Gold1.copy(alpha = 0.92f)))
                    Spacer(Modifier.height(14.dp))
                    io.github.salihcimen.kite.ui.components.LolRule()
                    Spacer(Modifier.height(6.dp))
                    md.queues.forEach { id ->
                        val opt = Queues.options.firstOrNull { it.id == id }
                        val on = id == queue
                        Row(
                            Modifier.fillMaxWidth().clickable(remember { MutableInteractionSource() }, null) { if (!on) { LolFx.play(LolFx.S.Click); queue = id } }.padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DiamondMark(on)
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text((opt?.name ?: Queues.name(id)).uppercase(io.github.salihcimen.kite.data.I18n.locale), style = display(14.sp, color = if (on) RC.Gold1 else NavGold, spacing = 1.sp))
                                if (opt != null) Text(opt.sub, style = body(12.sp, RC.Grey1))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        ConfirmBar(t("ONAYLA", "CONFIRM"), { Remote.createLobby(queue) }, Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 10.dp), sfx = LolFx.S.Play)
    }
    }
}

@Composable
private fun QueueList(current: Int, onPick: (Int) -> Unit) {
    Column {
        Queues.options.forEach { q ->
            val sel = q.id == current || (q.id == Queues.PRACTICE && current == 3140)
            Row(
                Modifier.fillMaxWidth().clickable { if (!sel) { LolFx.play(LolFx.S.Click); onPick(q.id) } }.padding(vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DiamondMark(sel)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(q.name.uppercase(io.github.salihcimen.kite.data.I18n.locale), style = display(14.sp, color = if (sel) RC.Gold1 else NavGold, spacing = 1.sp))
                    Text(q.sub, style = body(12.sp, RC.Grey1))
                }
            }
        }
    }
}


@Composable
private fun LobbyView(st: LcuState, searching: Boolean) {
    val lobby = st.lobby
    val qid = lobby?.gameConfig?.queueId ?: 0
    var pickQueue by remember { mutableStateOf(false) }
    val isLeader = lobby?.localMember?.isLeader != false
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(16.dp))
        Text(Queues.name(qid, st.gameflow?.gameData?.queue?.description ?: "").uppercase(), style = display(22.sp, spacing = 3.sp), textAlign = TextAlign.Center)
        Text(st.gameflow?.mapName?.takeIf { it.isNotBlank() } ?: t("Sihirdar Vadisi", "Summoner's Rift"), style = body(13.sp, RC.Grey1))
        Spacer(Modifier.height(10.dp))
        // lobby members
        if (lobby != null && lobby.members.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                lobby.members.forEach { m ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(58.dp)) {
                        ProfileIcon(m.summonerIconId, 46.dp, ring = if (m.isLeader) RC.goldBorderBright else RC.goldBorder)
                        Text(m.name, style = body(10.sp, RC.Gold1), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        PlayOrb(st, searching, isLeader)
        Spacer(Modifier.height(8.dp))
        if (!searching) {
            if (!isLeader) Text(t("Kuyruğu sadece lobi lideri başlatabilir", "Only the party leader can start the queue"), style = body(12.sp, RC.Gold3))
            FrameButton(if (pickQueue) t("KAPAT", "CLOSE") else t("KUYRUĞU DEĞİŞTİR", "CHANGE QUEUE"), { pickQueue = !pickQueue })
            if (pickQueue) {
                Spacer(Modifier.height(12.dp))
                QueueList(qid) { Remote.createLobby(it); pickQueue = false }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

/** Big circle in the middle: "FIND MATCH" in a lobby, a timer in queue */
@Composable
private fun PlayOrb(st: LcuState, searching: Boolean, enabled: Boolean) {
    val custom = st.lobby?.gameConfig?.isCustom == true
    val t by frameTime()
    val now by nowMillis()
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val elapsed = st.search?.let { (it.timeInQueue + (now - st.searchAt) / 1000.0).toInt() } ?: 0
    val est = st.search?.estimatedQueueTime?.toInt() ?: 0
    Box(Modifier.size(270.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = center
            val R = size.minDimension / 2
            drawCircle(RC.Gold5, R * 0.97f, c, style = Stroke(1.dp.toPx()))
            // turning marks
            for (i in 0 until 60) {
                val a = Math.toRadians((i * 6f + t * (if (searching) 30f else 4f)).toDouble())
                val r1 = R * 0.93f
                val r2 = r1 - (if (i % 5 == 0) 7.dp.toPx() else 3.dp.toPx())
                drawLine(RC.Gold4.copy(alpha = if (i % 5 == 0) 0.8f else 0.35f),
                    Offset(c.x + (cos(a) * r1).toFloat(), c.y + (sin(a) * r1).toFloat()),
                    Offset(c.x + (cos(a) * r2).toFloat(), c.y + (sin(a) * r2).toFloat()), 1.dp.toPx())
            }
            val r = R * 0.78f
            val rect = Rect(c.x - r, c.y - r, c.x + r, c.y + r)
            drawCircle(Brush.radialGradient(listOf(Color(0xFF0C2833), RC.Bg), c, r), r, c)
            drawCircle(Brush.verticalGradient(listOf(RC.Gold2, RC.Gold4)), r, c, style = Stroke(2.5.dp.toPx()))
            if (searching) {
                val sweep = 90f
                val start = t * 140f
                glowArc(RC.Blue2, rect, start, sweep, 5.dp.toPx(), 10.dp.toPx())
                drawArc(Brush.sweepGradient(listOf(Color.Transparent, RC.Blue1), c), start, sweep, false, rect.topLeft, rect.size, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                if (est > 0) {
                    val p = (elapsed.toFloat() / est).coerceIn(0f, 1f)
                    val r3 = r - 10.dp.toPx()
                    drawArc(RC.Gold3.copy(alpha = 0.7f), -90f, 360f * p, false, Offset(c.x - r3, c.y - r3), androidx.compose.ui.geometry.Size(r3 * 2, r3 * 2), style = Stroke(1.5.dp.toPx()))
                }
            } else if (enabled) {
                val k = 0.5f + 0.5f * sin(t * 2.4f)
                glowCircle(RC.Blue2.copy(alpha = 0.10f + 0.12f * k), c, r * 0.95f, 20.dp.toPx())
                glowArc(RC.Gold2.copy(alpha = 0.5f + 0.3f * k), rect, -90f + t * 20f, 50f, 3.dp.toPx(), 8.dp.toPx())
                glowArc(RC.Gold2.copy(alpha = 0.5f + 0.3f * k), rect, 90f + t * 20f, 50f, 3.dp.toPx(), 8.dp.toPx())
            }
        }
        Box(
            Modifier.size(200.dp).scale(if (pressed) 0.96f else 1f)
                .clickable(src, null, enabled = enabled || searching) {
                    io.github.salihcimen.kite.data.LolFx.play(if (searching) io.github.salihcimen.kite.data.LolFx.S.Close else io.github.salihcimen.kite.data.LolFx.S.FindMatch)
                    when {
                        searching -> Remote.cancelQueue()
                        custom -> Remote.startCustom()
                        else -> Remote.startQueue()
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(searching, transitionSpec = { (fadeIn(tween(350)) + scaleIn(initialScale = 0.8f)) togetherWith fadeOut(tween(200)) }, label = "orb") { s ->
                if (s) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(t("SIRADA", "IN QUEUE"), style = display(13.sp, color = RC.Blue2, spacing = 3.sp))
                        Text(fmtTime(elapsed), style = display(46.sp, color = RC.Gold1, spacing = 1.sp))
                        if (est > 0) Text("Tahmini ${fmtTime(est)}", style = body(12.sp, RC.Grey1))
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Close, null, tint = RC.Gold2, modifier = Modifier.size(14.dp))
                            Text(t(" İPTAL", " CANCEL"), style = display(11.sp, color = RC.Gold2))
                        }
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (custom) t("OYUNU", "START") else t("MAÇ", "FIND"), style = display(30.sp, color = if (enabled) RC.Gold1 else RC.Grey2, weight = androidx.compose.ui.text.font.FontWeight.Black, spacing = 6.sp))
                        Text(if (custom) t("BAŞLAT", "START") else t("BUL", "FIND"), style = display(30.sp, color = if (enabled) RC.Gold1 else RC.Grey2, weight = androidx.compose.ui.text.font.FontWeight.Black, spacing = 6.sp))
                    }
                }
            }
        }
    }
}

@Composable
private fun InGame(st: LcuState) {
    if (st.phase == "InProgress" && st.live != null) { LiveGameView(st); return }
    val t by frameTime()
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(10.dp)) { glowCircle(RC.Red.copy(alpha = 0.5f + 0.5f * sin(t * 4f)), center, size.minDimension / 2, 4f); drawCircle(RC.Red) }
            Spacer(Modifier.width(8.dp))
            Text(when (st.phase) { "GameStart" -> t("OYUN BAŞLIYOR", "GAME STARTING"); "Reconnect" -> t("BAĞLANTI KOPTU", "DISCONNECTED"); else -> t("CANLI", "LIVE") }, style = display(13.sp, color = RC.Red1, spacing = 3.sp))
        }
        Spacer(Modifier.height(8.dp))
        val champ = myChampion(st)
        Text(io.github.salihcimen.kite.data.Champions.name(champ).uppercase().ifBlank { t("OYUNDASIN", "YOU'RE IN GAME") }, style = display(40.sp, spacing = 4.sp), textAlign = TextAlign.Center)
        Text(Queues.name(st.gameflow?.gameData?.queue?.id ?: 0, st.gameflow?.gameData?.queue?.description ?: "") + " · " + (st.gameflow?.mapName ?: ""), style = body(14.sp, RC.Gold2))
        Spacer(Modifier.height(16.dp))
        if (st.phase == "Reconnect") {
            Text(t("Oyunla bağlantın koptu.", "You were disconnected from the game."), style = body(13.sp), textAlign = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            HexButton(t("YENİDEN BAĞLAN", "RECONNECT"), { Remote.reconnect() }, Modifier.fillMaxWidth(0.85f), style = BtnStyle.Teal, pulse = true)
        } else {
            Text(t("İyi oyunlar! Maç bitince buradan tekrar sıraya girebilirsin.", "Good luck! When the game ends you can queue again from here."), style = body(13.sp), textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun PostGame(st: LcuState) {
    val settings by Remote.settings.collectAsState()
    val today = settings.today
    val pending by Remote.resultPending.collectAsState()
    val last = if (pending || today == null) null else today.games.firstOrNull()?.takeIf { System.currentTimeMillis() - it.t < 20 * 60_000 }
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
        if (last != null && today != null) {
            Text(if (last.remake) t("YENİDEN OYNANACAK", "REMAKE") else if (last.win) t("ZAFER", "VICTORY") else t("BOZGUN", "DEFEAT"),
                style = display(44.sp, color = if (last.remake) RC.Grey1 else if (last.win) Color(0xFF0ACBE6) else RC.Red, spacing = 6.sp))
            Spacer(Modifier.height(6.dp))
            Text(io.github.salihcimen.kite.data.Champions.name(last.champ) + " · ${last.k} / ${last.d} / ${last.a} · ${last.cs} CS", style = body(15.sp, RC.Gold1))
            val lp = last.lpDelta
            if (lp != null) Text("${if (lp > 0) "+" else ""}$lp LP", style = display(18.sp, color = if (lp >= 0) Color(0xFF0ACBE6) else RC.Red), modifier = Modifier.padding(top = 6.dp))
            else if (last.promo != null) Text(t("YENİ KÜME: ", "NEW TIER: ") + last.promo, style = display(14.sp, color = RC.Gold2), modifier = Modifier.padding(top = 6.dp))
            if (today.wins + today.losses > 1) {
                Text(t("Bugün ${today.wins}G ${today.losses}M", "Today ${today.wins}W ${today.losses}L") + (if (today.ranked) " · ${if (today.lp > 0) "+" else ""}${today.lp} LP" else ""), style = body(13.sp, RC.Grey1), modifier = Modifier.padding(top = 10.dp))
            }
        } else Text(t("MAÇ SONA ERDİ", "GAME OVER"), style = display(30.sp, spacing = 4.sp))
        Spacer(Modifier.height(8.dp))
        if (st.phase != "EndOfGame") DotsText(t("İstatistikler bekleniyor", "Waiting for stats"), body(13.sp, RC.Blue2))
        Spacer(Modifier.height(24.dp))
        HexButton(t("TEKRAR OYNA", "PLAY AGAIN"), { Remote.playAgain() }, Modifier.fillMaxWidth(0.85f), style = BtnStyle.Teal, pulse = true)
        Spacer(Modifier.height(50.dp))
    }
}
