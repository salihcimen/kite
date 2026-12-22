package io.github.salihcimen.kite.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.salihcimen.kite.data.I18n
import io.github.salihcimen.kite.data.LolFx
import io.github.salihcimen.kite.data.Remote
import io.github.salihcimen.kite.data.Runes
import io.github.salihcimen.kite.data.t
import io.github.salihcimen.kite.data.up
import io.github.salihcimen.kite.ui.components.ChampIcon
import io.github.salihcimen.kite.ui.components.LolLine
import io.github.salihcimen.kite.ui.components.LolRule
import io.github.salihcimen.kite.ui.components.LolSpinner
import io.github.salihcimen.kite.ui.components.EmptyNote
import io.github.salihcimen.kite.ui.components.SubTabs
import io.github.salihcimen.kite.ui.theme.RC
import io.github.salihcimen.kite.ui.theme.body
import io.github.salihcimen.kite.ui.theme.display
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.text.SimpleDateFormat
import java.util.Date

private fun JsonElement?.o(k: String): JsonElement? = (this as? JsonObject)?.get(k)
private fun JsonElement?.s(k: String): String = runCatching { o(k)?.jsonPrimitive?.contentOrNull }.getOrNull() ?: ""
private fun JsonElement?.i(k: String): Int = runCatching { o(k)?.jsonPrimitive?.intOrNull }.getOrNull() ?: 0
private fun JsonElement?.l(k: String): Long = runCatching { o(k)?.jsonPrimitive?.longOrNull }.getOrNull() ?: 0L
private fun JsonElement?.arr(): List<JsonElement> = (this as? JsonArray)?.toList() ?: emptyList()

private class MPlayer(
    val team: Int, val name: String, val puuid: String, val champ: Int, val level: Int, val spells: List<Int>, val keystone: Int, val sub: Int,
    val k: Int, val d: Int, val a: Int, val cs: Int, val gold: Int, val dmg: Int, val vision: Int, val items: List<Int>,
)
private class MTeam(val id: Int, val win: Boolean, val towers: Int, val inhibs: Int, val dragons: Int, val barons: Int, val players: List<MPlayer>) {
    val kills get() = players.sumOf { it.k }
    val deaths get() = players.sumOf { it.d }
    val assists get() = players.sumOf { it.a }
    val gold get() = players.sumOf { it.gold }
}
private class Match(val queue: String, val map: Int, val duration: Int, val created: Long, val remake: Boolean, val teams: List<MTeam>)

private suspend fun loadMatch(id: Long): Match? {
    val txt = Remote.lcu("GET", "/lol-match-history/v1/games/$id", quiet = true).getOrNull() ?: return null
    val g = runCatching { Remote.json.parseToJsonElement(txt) }.getOrNull() ?: return null
    val ids = g.o("participantIdentities").arr().associate { it.i("participantId") to it.o("player") }
    val players = g.o("participants").arr().map { p ->
        val st = p.o("stats"); val pl = ids[p.i("participantId")]
        MPlayer(
            team = p.i("teamId"),
            name = pl.s("gameName").ifBlank { pl.s("summonerName") }.ifBlank { t("Oyuncu", "Player") },
            puuid = pl.s("puuid"), champ = p.i("championId"), level = st.i("champLevel"),
            spells = listOf(p.i("spell1Id"), p.i("spell2Id")), keystone = st.i("perk0"), sub = st.i("perkSubStyle"),
            k = st.i("kills"), d = st.i("deaths"), a = st.i("assists"),
            cs = st.i("totalMinionsKilled") + st.i("neutralMinionsKilled"), gold = st.i("goldEarned"),
            dmg = st.i("totalDamageDealtToChampions"), vision = st.i("visionScore"),
            items = (0..6).map { st.i("item$it") },
        )
    }
    val remake = g.o("participants").arr().firstOrNull()?.o("stats")?.o("gameEndedInEarlySurrender")?.jsonPrimitive?.booleanOrNull == true
    val teams = g.o("teams").arr().map { tm ->
        val tid = tm.i("teamId")
        MTeam(tid, tm.s("win") == "Win", tm.i("towerKills"), tm.i("inhibitorKills"), tm.i("dragonKills"), tm.i("baronKills"), players.filter { it.team == tid })
    }.ifEmpty { listOf(100, 200).map { tid -> val ps = players.filter { it.team == tid }; MTeam(tid, false, 0, 0, 0, 0, ps) } }
    val queue = if (g.s("gameMode") == "PRACTICETOOL") t("Antrenman Aracı", "Practice Tool") else queueName(g.i("queueId"), g.s("gameType"))
    return Match(queue, g.i("mapId"), g.i("gameDuration"), g.l("gameCreation"), remake, teams)
}

private val VICTORY = Color(0xFF0ACBE6)
private val DEFEAT = Color(0xFFE84057)

/** Match details like the client: scoreboard and stats */
@Composable
fun MatchDetailScreen(gameId: Long, myPuuid: String, onBack: () -> Unit) {
    var match by remember(gameId) { mutableStateOf<Match?>(null) }
    var failed by remember(gameId) { mutableStateOf(false) }
    var icons by remember { mutableStateOf(GameIcons.cached) }
    var tab by remember { mutableIntStateOf(0) }
    val perks by Runes.perks.collectAsState()
    val styles by Runes.styles.collectAsState()
    BackHandler { LolFx.play(LolFx.S.Close); onBack() }
    LaunchedEffect(gameId) {
        val m = loadMatch(gameId)
        if (m == null) failed = true else match = m
        if (icons == null) icons = GameIcons.load()
        if (Runes.perks.value.isEmpty()) runCatching { Runes.refresh() }
    }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(RC.Bg2, RC.Bg)))) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            val m = match
            val me = m?.teams?.flatMap { it.players }?.firstOrNull { it.puuid == myPuuid && myPuuid.isNotBlank() } ?: m?.teams?.firstOrNull()?.players?.firstOrNull()
            val myWin = m?.teams?.firstOrNull { t -> t.players.any { it === me } }?.win == true
            val c = when { m == null -> RC.Gold1; m.remake -> RC.Grey1; myWin -> VICTORY; else -> DEFEAT }
            // header
            Row(
                Modifier.fillMaxWidth().height(64.dp).drawBehind {
                    drawRect(Brush.horizontalGradient(listOf(c.copy(alpha = 0.18f), Color.Transparent)))
                    drawLine(LolLine, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx())
                }.padding(end = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(48.dp).clickable { LolFx.play(LolFx.S.Close); onBack() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, t("Geri", "Back"), tint = RC.Gold2, modifier = Modifier.size(22.dp))
                }
                if (m != null && me != null) {
                    ChampIcon(me.champ, Modifier.size(38.dp).clip(CircleShape), shape = CircleShape, zoom = 1.16f)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(when { m.remake -> t("YENİDEN OYNANACAK", "REMAKE"); myWin -> t("ZAFER", "VICTORY"); else -> t("BOZGUN", "DEFEAT") },
                            style = display(18.sp, color = c, spacing = 1.5.sp))
                        val date = remember(m.created) { SimpleDateFormat("dd.MM.yyyy", I18n.locale).format(Date(m.created)) }
                        Text("${m.queue} · ${m.duration / 60}:${"%02d".format(m.duration % 60)} · $date", style = body(11.5.sp, RC.Grey1), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            when {
                m == null && !failed -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LolSpinner() }
                m == null -> EmptyNote(t("Maç ayrıntıları alınamadı.", "Couldn't load match details."), Modifier.padding(28.dp))
                else -> {
                    SubTabs(listOf(t("SKOR TABLOSU", "SCOREBOARD"), t("İSTATİSTİKLER", "STATS")), tab, { LolFx.play(LolFx.S.Tab); tab = it }, Modifier.padding(start = 8.dp))
                    LolRule()
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        val maxDmg = m.teams.flatMap { it.players }.maxOfOrNull { it.dmg }?.coerceAtLeast(1) ?: 1
                        m.teams.forEachIndexed { i, team ->
                            TeamHeader(team, i, m.map)
                            team.players.forEach { p ->
                                if (tab == 0) PlayerRow(p, p === me, icons, perks.mapValues { it.value.iconPath }, styles.associate { it.id to it.iconPath })
                                else StatRow(p, p === me, maxDmg)
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamHeader(team: MTeam, index: Int, map: Int) {
    val c = if (team.win) VICTORY else DEFEAT
    val side = if (team.id == 100) "100" else "200"
    Row(
        Modifier.fillMaxWidth().height(40.dp).drawBehind {
            drawRect(Brush.horizontalGradient(listOf(Color(0xFF1E2328).copy(alpha = 0.9f), Color(0xFF1E2328).copy(alpha = 0.3f))))
            drawLine(LolLine, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx())
        }.padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(up(t("Takım ${index + 1}", "Team ${index + 1}")), style = display(12.sp, color = RC.Gold1, spacing = 1.sp))
        Spacer(Modifier.width(6.dp))
        Text(if (team.win) t("ZAFER", "VICTORY") else t("BOZGUN", "DEFEAT"), style = display(11.sp, color = c, spacing = 1.sp))
        Spacer(Modifier.weight(1f))
        if (map == 11) {
            Objective("lol-match-history/tower-$side.png", team.towers)
            Objective("lol-match-history/dragon-$side.png", team.dragons)
            Objective("lol-match-history/baron-$side.png", team.barons)
        } else Objective("lol-match-history/tower-$side.png", team.towers)
        Spacer(Modifier.width(8.dp))
        Text("${team.kills} / ${team.deaths} / ${team.assists}", style = display(11.5.sp, color = RC.Gold1, spacing = 0.3.sp))
    }
}

@Composable
private fun Objective(path: String, n: Int) {
    Row(Modifier.padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        AsyncImage(LolFx.fe(path), null, Modifier.size(15.dp))
        Text("$n", style = display(11.sp, color = RC.Gold1, spacing = 0.sp), modifier = Modifier.padding(start = 2.dp))
    }
}

@Composable
private fun PlayerRow(p: MPlayer, me: Boolean, icons: Pair<Map<Int, String>, Map<Int, String>>?, perks: Map<Int, String>, styles: Map<Int, String>) {
    Row(
        Modifier.fillMaxWidth().drawBehind {
            if (me) drawRect(Brush.horizontalGradient(listOf(RC.Gold4.copy(alpha = 0.28f), Color.Transparent)))
            drawLine(LolLine, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx())
        }.padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp)) {
            ChampIcon(p.champ, Modifier.size(38.dp), shape = CircleShape, zoom = 1.16f)
            Canvas(Modifier.size(38.dp)) { drawCircle(Brush.verticalGradient(listOf(RC.Gold2, RC.Gold4)), size.minDimension / 2 - 0.5.dp.toPx(), style = Stroke(1.dp.toPx())) }
            Box(
                Modifier.align(Alignment.BottomEnd).offset(x = 2.dp, y = 2.dp).size(17.dp).background(RC.Bg, CircleShape).drawBehind { drawCircle(RC.Gold4, style = Stroke(1.dp.toPx())) },
                contentAlignment = Alignment.Center,
            ) { Text("${p.level}", style = body(8.5.sp, RC.Gold1, FontWeight.Bold)) }
        }
        Spacer(Modifier.width(6.dp))
        // spells and runes
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            p.spells.forEach { id -> IconBox(icons?.second?.get(id), 16.dp) }
        }
        Spacer(Modifier.width(2.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            IconBox(perks[p.keystone], 16.dp, round = true, bg = Color(0xFF010A13))
            IconBox(styles[p.sub], 16.dp, round = true, bg = Color(0xFF010A13), inset = 2.dp)
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(p.name, style = body(12.5.sp, if (me) RC.Gold1 else RC.Grey1, if (me) FontWeight.Bold else FontWeight.Normal), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text("${p.k} / ${p.d} / ${p.a}", style = display(12.sp, color = RC.Gold1, spacing = 0.3.sp))
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                    p.items.forEachIndexed { i, id -> IconBox(if (id > 0) icons?.first?.get(id) else null, 19.dp, round = i == 6, border = i < 6) }
                }
                Text("${p.cs}", style = display(11.sp, color = RC.Gold1, spacing = 0.sp))
                Text(" CS", style = display(8.5.sp, color = RC.Grey1, spacing = 0.3.sp))
                Spacer(Modifier.width(6.dp))
                Text("%.1fk".format(I18n.locale, p.gold / 1000.0), style = display(11.sp, color = RC.Gold1, spacing = 0.sp))
            }
        }
    }
}

@Composable
private fun StatRow(p: MPlayer, me: Boolean, maxDmg: Int) {
    Row(
        Modifier.fillMaxWidth().drawBehind {
            if (me) drawRect(Brush.horizontalGradient(listOf(RC.Gold4.copy(alpha = 0.28f), Color.Transparent)))
            drawLine(LolLine, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx())
        }.padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChampIcon(p.champ, Modifier.size(30.dp), shape = CircleShape, zoom = 1.16f)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row {
                Text(p.name, style = body(12.sp, if (me) RC.Gold1 else RC.Grey1), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text("%,d".format(I18n.locale, p.dmg), style = display(11.sp, color = RC.Gold1, spacing = 0.sp))
            }
            Spacer(Modifier.height(4.dp))
            // damage to champions bar
            Canvas(Modifier.fillMaxWidth().height(5.dp)) {
                drawRect(Color(0xFF1E2328))
                drawRect(Brush.horizontalGradient(listOf(Color(0xFFB4492F), Color(0xFFE84057))), size = size.copy(width = size.width * p.dmg / maxDmg))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.width(54.dp), horizontalAlignment = Alignment.End) {
            Text("${p.vision}", style = display(11.sp, color = RC.Gold1, spacing = 0.sp))
            Text(t("görüş", "vision"), style = body(9.5.sp, RC.Grey1))
        }
    }
}

@Composable
private fun IconBox(path: String?, size: androidx.compose.ui.unit.Dp, round: Boolean = false, border: Boolean = false, bg: Color = Color(0xFF0A1015), inset: androidx.compose.ui.unit.Dp = 0.dp) {
    Box(
        Modifier.size(size).then(if (round) Modifier.clip(CircleShape) else Modifier).background(bg)
            .drawBehind { if (border) drawRect(LolLine, style = Stroke(1.dp.toPx())) }.padding(inset),
    ) { if (path != null) AsyncImage(Remote.assetPath(path), null, Modifier.fillMaxSize()) }
}
