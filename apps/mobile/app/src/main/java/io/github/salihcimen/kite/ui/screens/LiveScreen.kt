package io.github.salihcimen.kite.ui.screens

import io.github.salihcimen.kite.data.t
import io.github.salihcimen.kite.data.up
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.salihcimen.kite.data.Champions
import io.github.salihcimen.kite.data.LcuState
import io.github.salihcimen.kite.data.LiveGame
import io.github.salihcimen.kite.data.LivePlayer
import io.github.salihcimen.kite.data.LolFx
import io.github.salihcimen.kite.data.Remote
import io.github.salihcimen.kite.ui.components.ChampIcon
import io.github.salihcimen.kite.ui.components.GrayFilter
import io.github.salihcimen.kite.ui.components.LolLine
import io.github.salihcimen.kite.ui.components.fmtTime
import io.github.salihcimen.kite.ui.theme.RC
import io.github.salihcimen.kite.ui.theme.body
import io.github.salihcimen.kite.ui.theme.display
import kotlinx.coroutines.delay

private val ALLY = Color(0xFF0ACBE6)
private val ENEMY = Color(0xFFE84057)

/** Summoner spell key -> (id, base cooldown in s) */
private fun spellInfo(key: String): Pair<Int, Int> = when {
    key.startsWith("SummonerFlash") -> 4 to 300
    key.startsWith("SummonerDot") -> 14 to 180
    key.startsWith("SummonerTeleport") -> 12 to 360
    key.startsWith("SummonerHeal") -> 7 to 240
    key.startsWith("SummonerBarrier") -> 21 to 180
    key.startsWith("SummonerExhaust") -> 3 to 240
    key.startsWith("SummonerBoost") -> 1 to 240
    key.startsWith("SummonerHaste") -> 6 to 240
    key.startsWith("SummonerSmite") -> 11 to 90
    key.startsWith("SummonerMana") -> 13 to 240
    key.startsWith("SummonerSnowball") -> 32 to 80
    else -> 0 to 0
}

@Composable
private fun ticker(): State<Long> = produceState(SystemClock.elapsedRealtime()) {
    while (true) { value = SystemClock.elapsedRealtime(); delay(250) }
}

/** Second screen during a game: scoreboard, items, dragon/baron timers, enemy spell timers (manual) */
@Composable
fun LiveGameView(st: LcuState) {
    val live = st.live ?: return
    val now by ticker()
    val gameTime = live.time + ((now - st.liveAt).coerceIn(0, 6000) / 1000).toInt()
    var icons by remember { mutableStateOf(GameIcons.cached) }
    LaunchedEffect(Unit) { if (icons == null) icons = GameIcons.load() }
    val champs by Champions.list.collectAsState()
    val byAlias = remember(champs) { champs.associateBy { it.alias.lowercase() } }
    // enemy spell timers: "player|slot" -> end (game clock, s)
    val timers = remember { mutableStateMapOf<String, Int>() }

    val mine = live.players.filter { it.team == live.myTeam }
    val theirs = live.players.filter { it.team != live.myTeam }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
        // top: clock + score
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${mine.sumOf { it.k }}", style = display(24.sp, color = ALLY), modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            Column(Modifier.padding(horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(fmtTime(gameTime), style = display(20.sp, spacing = 1.sp))
                Text(t("CANLI", "LIVE"), style = display(9.sp, color = ENEMY, spacing = 2.sp))
            }
            Text("${theirs.sumOf { it.k }}", style = display(24.sp, color = ENEMY), modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Objectives(live, gameTime)
        Spacer(Modifier.height(12.dp))
        TeamBlock(t("TAKIMIN", "YOUR TEAM"), ALLY, mine, icons, byAlias, gameTime, null)
        Spacer(Modifier.height(12.dp))
        TeamBlock(t("RAKİP TAKIM", "ENEMY TEAM"), ENEMY, theirs, icons, byAlias, gameTime, timers)
        Text(
            t("Rakibin bir büyüsünü kullandığını gördüğünde simgesine dokun; bekleme süresi sayılır. Tekrar dokunursan sıfırlanır. Süreler temel değerlerdir; büyü hızlandırması hesaba katılmaz.", "Tap an enemy spell when you see it used to start its cooldown. Tap again to reset. Timers use base cooldowns and ignore haste."),
            style = body(11.sp, RC.Grey2), modifier = Modifier.padding(top = 10.dp, bottom = 24.dp),
        )
    }
}

@Composable
private fun Objectives(live: LiveGame, t: Int) {
    val lastDragon = live.events.lastOrNull { it.n == "DragonKill" }
    val dragons = live.events.count { it.n == "DragonKill" }
    val dragonAt = lastDragon?.let { it.t + 300 } ?: 300
    val lastBaron = live.events.lastOrNull { it.n == "BaronKill" }
    val baronAt = lastBaron?.let { it.t + 360 } ?: 1200
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ObjCell(t("EJDER", "DRAGON"), dragonAt - t, if (dragons > 0) t("$dragons alındı", "$dragons taken") else "", Modifier.weight(1f))
        ObjCell("BARON", baronAt - t, if (lastBaron != null) t("alındı ${fmtTime(lastBaron.t)}", "taken ${fmtTime(lastBaron.t)}") else "", Modifier.weight(1f))
    }
}

@Composable
private fun ObjCell(name: String, left: Int, note: String, modifier: Modifier) {
    val up = left <= 0
    Row(
        modifier.height(44.dp).border(1.dp, if (up) RC.Blue3 else RC.Grey3).background(if (up) RC.Blue5.copy(alpha = 0.5f) else RC.Panel).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, style = display(11.sp, color = RC.Gold2, spacing = 1.5.sp))
            if (note.isNotEmpty()) Text(note, style = body(10.sp, RC.Grey2))
        }
        Text(if (up) t("HAZIR", "READY") else fmtTime(left), style = display(15.sp, color = if (up) RC.Blue1 else RC.Gold1))
    }
}

@Composable
private fun TeamBlock(
    title: String, color: Color, players: List<LivePlayer>, icons: Pair<Map<Int, String>, Map<Int, String>>?,
    byAlias: Map<String, io.github.salihcimen.kite.data.Champion>, t: Int, timers: MutableMap<String, Int>?,
) {
    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(3.dp, 12.dp).background(color))
        Spacer(Modifier.width(6.dp))
        Text(title, style = display(12.sp, color = color, spacing = 1.5.sp), modifier = Modifier.weight(1f))
        Text("${players.sumOf { it.k }} / ${players.sumOf { it.d }} / ${players.sumOf { it.a }}", style = body(11.sp, RC.Grey1))
    }
    players.forEach { p -> PlayerRow(p, color, icons, byAlias, t, timers) }
}

@Composable
private fun PlayerRow(
    p: LivePlayer, color: Color, icons: Pair<Map<Int, String>, Map<Int, String>>?,
    byAlias: Map<String, io.github.salihcimen.kite.data.Champion>, t: Int, timers: MutableMap<String, Int>?,
) {
    val champ = byAlias[p.c.lowercase()]?.id ?: 0
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp)
            .background(if (p.me) Brush.horizontalGradient(listOf(RC.Gold5.copy(alpha = 0.5f), Color.Transparent)) else Brush.horizontalGradient(listOf(RC.Panel, RC.Panel.copy(alpha = 0.4f))))
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SpellIcon(p, "s1", p.s1, icons, t, timers)
            SpellIcon(p, "s2", p.s2, icons, t, timers)
        }
        Spacer(Modifier.width(4.dp))
        Box(Modifier.size(44.dp)) {
            ChampIcon(champ, Modifier.fillMaxSize().border(1.dp, if (p.me) RC.Gold2 else color.copy(alpha = 0.5f)), gray = p.dead)
            if (p.dead) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)))
                Text("${p.respawn}", style = display(15.sp, color = Color.White), modifier = Modifier.align(Alignment.Center))
            }
            Box(Modifier.align(Alignment.BottomEnd).background(RC.Bg).border(1.dp, RC.Gold4).padding(horizontal = 3.dp)) {
                Text("${p.lvl}", style = body(9.sp, RC.Gold1))
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    p.n.ifBlank { p.cn }, style = body(12.sp, if (p.me) RC.Gold1 else RC.Grey1, androidx.compose.ui.text.font.FontWeight.SemiBold),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                Text("${p.k}/${p.d}/${p.a}", style = body(12.sp, RC.Gold1, androidx.compose.ui.text.font.FontWeight.SemiBold))
                Text("${p.cs}", style = body(11.sp, RC.Grey1), modifier = Modifier.width(34.dp), textAlign = TextAlign.End)
            }
            Spacer(Modifier.height(3.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (slot in 0..6) {
                    val id = p.items.firstOrNull { it.slot == slot }?.id ?: 0
                    val path = icons?.first?.get(id)
                    Box(Modifier.size(22.dp).background(RC.Bg).border(1.dp, if (slot == 6) RC.Gold5 else LolLine)) {
                        if (id > 0 && path != null) AsyncImage(Remote.assetPath(path), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                }
            }
        }
    }
}

@Composable
private fun SpellIcon(p: LivePlayer, slot: String, key: String, icons: Pair<Map<Int, String>, Map<Int, String>>?, t: Int, timers: MutableMap<String, Int>?) {
    val (id, cd) = spellInfo(key)
    val k = "${p.n}|$slot"
    val end = timers?.get(k)
    val left = if (end != null) end - t else 0
    if (end != null && left <= 0) LaunchedEffect(end) { timers.remove(k) }
    val box = if (timers != null) 26.dp else 21.dp
    Box(
        Modifier.size(box).background(RC.Bg).border(1.dp, if (left > 0) RC.Red else RC.Gold5)
            .then(if (timers != null && cd > 0) Modifier.clickable {
                LolFx.play(LolFx.S.Click)
                if (left > 0) timers.remove(k) else timers[k] = t + cd
            } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        val path = icons?.second?.get(id)
        if (path != null) AsyncImage(Remote.assetPath(path), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, colorFilter = if (left > 0) GrayFilter else null, alpha = if (left > 0) 0.5f else 1f)
        if (left > 0) {
            val f = left / cd.toFloat()
            Canvas(Modifier.fillMaxSize()) { drawRect(Color.Black.copy(alpha = 0.45f), size = size.copy(height = size.height * f)) }
            Text(if (left >= 60) fmtTime(left) else "$left", style = body(9.sp, Color.White, androidx.compose.ui.text.font.FontWeight.Bold))
        }
    }
}
