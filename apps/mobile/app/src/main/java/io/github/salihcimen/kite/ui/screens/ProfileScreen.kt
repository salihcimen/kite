package io.github.salihcimen.kite.ui.screens

import io.github.salihcimen.kite.data.t
import io.github.salihcimen.kite.data.up
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import io.github.salihcimen.kite.data.LcuState
import io.github.salihcimen.kite.data.LolFx
import io.github.salihcimen.kite.data.Remote
import io.github.salihcimen.kite.ui.components.ChampIcon
import io.github.salihcimen.kite.ui.components.EmptyNote
import io.github.salihcimen.kite.ui.components.LolLine
import io.github.salihcimen.kite.ui.components.LolRule
import io.github.salihcimen.kite.ui.components.LolSpinner
import io.github.salihcimen.kite.ui.components.NavGold
import io.github.salihcimen.kite.ui.components.ProfileIcon
import io.github.salihcimen.kite.ui.components.SplashBackdrop
import io.github.salihcimen.kite.ui.components.SubTabs
import io.github.salihcimen.kite.ui.theme.RC
import io.github.salihcimen.kite.ui.theme.body
import io.github.salihcimen.kite.ui.theme.display
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ------------------------------------------------------------------ data

private fun JsonElement?.o(k: String): JsonElement? = (this as? JsonObject)?.get(k)
private fun JsonElement?.s(k: String): String = runCatching { o(k)?.jsonPrimitive?.contentOrNull }.getOrNull() ?: ""
private fun JsonElement?.i(k: String): Int = runCatching { o(k)?.jsonPrimitive?.intOrNull }.getOrNull() ?: 0
private fun JsonElement?.l(k: String): Long = runCatching { o(k)?.jsonPrimitive?.longOrNull }.getOrNull() ?: 0L
private fun JsonElement?.b(k: String): Boolean = runCatching { o(k)?.jsonPrimitive?.booleanOrNull }.getOrNull() ?: false
private fun JsonElement?.arr(): List<JsonElement> = (this as? JsonArray)?.toList() ?: emptyList()

private val TIER_TR = mapOf(
    "IRON" to t("Demir", "Iron"), "BRONZE" to t("Bronz", "Bronze"), "SILVER" to t("Gümüş", "Silver"), "GOLD" to t("Altın", "Gold"), "PLATINUM" to t("Platin", "Platinum"), "EMERALD" to t("Zümrüt", "Emerald"),
    "DIAMOND" to t("Elmas", "Diamond"), "MASTER" to t("Usta", "Master"), "GRANDMASTER" to t("Büyükusta", "Grandmaster"), "CHALLENGER" to t("Şampiyon", "Challenger"),
)
private val RQ = mapOf("RANKED_SOLO_5x5" to t("Tek/Çift", "Solo/Duo"), "RANKED_FLEX_SR" to t("Esnek 5v5", "Flex 5v5"))
private fun trUp(s: String) = s.uppercase(io.github.salihcimen.kite.data.I18n.locale)
private fun tierText(tier: String, div: String): String {
    if (tier.isBlank() || tier == "NONE") return t("Derecesiz", "Unranked")
    val n = TIER_TR[tier] ?: tier
    return if (tier in setOf("MASTER", "GRANDMASTER", "CHALLENGER") || div.isBlank() || div == "NA") n else "$n $div"
}
private fun wingImg(tier: String) = LolFx.fe("lol-shared-components/images/${if (tier.isBlank() || tier == "NONE") "unranked" else tier.lowercase()}.png")
internal fun queueName(id: Int, type: String) = when (id) {
    420 -> t("Dereceli Tek/Çift", "Ranked Solo/Duo"); 440 -> t("Dereceli Esnek", "Ranked Flex"); 400 -> t("Seçmeli Normal", "Normal Draft"); 430 -> t("Kör Seçim", "Blind Pick"); 450 -> "ARAM"; 2400 -> t("ARAM: Şamata", "ARAM: Mayhem"); 480 -> t("Tam Gaz", "Swiftplay"); 490 -> t("Hızlı Oyun", "Quickplay")
    700 -> "Clash"; 1700 -> "Arena"; 1900 -> "URF"; 900 -> "ARURF"
    830, 840, 850, 870, 880, 890 -> t("Yapay Zekâya Karşı", "Co-op vs. AI"); 0 -> if (type == "CUSTOM_GAME") t("Özel Oyun", "Custom Game") else t("Antrenman", "Practice")
    else -> if (type == "CUSTOM_GAME") t("Özel Oyun", "Custom Game") else t("Kuyruk $id", "Queue $id")
}
internal fun mapName(id: Int) = when (id) { 11 -> t("Sihirdar Vadisi", "Summoner's Rift"); 12 -> t("Sonsuz Uçurum", "Howling Abyss"); 30 -> "Arena"; 21 -> t("Nexus Saldırısı", "Nexus Blitz"); else -> "" }

private class Overview(
    val theme: Int, val title: String, val honor: Int, val score: Int, val topChamp: Int, val topLevel: Int,
    val hiTier: String, val hiDiv: String, val hiQueue: String, val chal: String, val flagIcon: String?, val flagName: String, val bgSkin: Int,
    val ranks: List<RankQ> = emptyList(),
)
private class Game(
    val id: Long, val champ: Int, val win: Boolean, val remake: Boolean, val queue: String, val k: Int, val d: Int, val a: Int, val cs: Int, val gold: Int,
    val items: List<Int>, val spells: List<Int>, val level: Int, val duration: Int, val created: Long, val map: Int,
)
private class RankQ(val type: String, val tier: String, val div: String, val lp: Int, val wins: Int, val losses: Int) {
    val ranked get() = tier.isNotBlank() && tier != "NONE"
}

/** Item / spell icons (also used by the live game screen) */
internal object GameIcons {
    val cached: Pair<Map<Int, String>, Map<Int, String>>? get() = ProfileData.icons
    suspend fun load(): Pair<Map<Int, String>, Map<Int, String>> = ProfileData.loadIcons()
}

private object ProfileData {
    var overview: Overview? = null
    var games: List<Game>? = null
    var ranked: List<RankQ>? = null
    var icons: Pair<Map<Int, String>, Map<Int, String>>? = null
    var stamp = 0L

    fun fresh() { if (System.currentTimeMillis() - stamp > 60_000) { overview = null; games = null; ranked = null } }

    suspend fun get(path: String): JsonElement? =
        Remote.lcu("GET", path, quiet = true).getOrNull()?.let { runCatching { Remote.json.parseToJsonElement(it) }.getOrNull() }

    suspend fun loadOverview(level: Int): Overview = coroutineScope {
        val reg = async { get("/lol-regalia/v2/current-summoner/regalia") }
        val hon = async { get("/lol-honor-v2/v1/profile") }
        val sc = async { get("/lol-champion-mastery/v1/local-player/champion-mastery-score") }
        val ms = async { get("/lol-champion-mastery/v1/local-player/champion-mastery") }
        val ch = async { get("/lol-challenges/v1/summary-player-data/local-player") }
        val sp = async { get("/lol-summoner/v1/current-summoner/summoner-profile") }
        val rk = async { runCatching { loadRanked() }.getOrDefault(emptyList()) }
        val r = reg.await()
        val hi = r.o("highestRankedEntry")
        val top = ms.await().arr().maxByOrNull { it.i("championPoints") }
        val prof = sp.await()
        var flagIcon: String? = null
        var flagName = ""
        runCatching {
            val eq = prof.s("equippedBannerFlag").takeIf { it.isNotBlank() }?.let { Remote.json.parseToJsonElement(it) }
            if (eq != null) {
                flagName = trUp(eq.s("theme").replace('_', ' ').replace(Regex("\\d{4}$"), "").trim())
                val banners = get("/lol-game-data/assets/v1/summoner-banners.json")
                flagIcon = banners.o("BannerFlags").arr().firstOrNull { it.s("theme") == eq.s("theme") && it.s("level") == eq.s("level") }?.s("profileIcon")
            }
        }
        val scoreEl = sc.await()
        Overview(
            theme = r.i("selectedPrestigeCrest").takeIf { it > 0 } ?: (level / 25 + 1).coerceIn(1, 20),
            title = ch.await().o("title").s("name"),
            honor = hon.await().i("honorLevel"),
            score = runCatching { scoreEl?.jsonPrimitive?.intOrNull }.getOrNull() ?: 0,
            topChamp = top.i("championId"), topLevel = top.i("championLevel"),
            hiTier = hi.s("tier"), hiDiv = hi.s("division"), hiQueue = hi.s("queueType"),
            chal = ch.await().s("overallChallengeLevel"),
            flagIcon = flagIcon, flagName = flagName,
            bgSkin = prof.i("backgroundSkinId"),
            ranks = rk.await().also { ranked = it },
        )
    }

    suspend fun loadIcons(): Pair<Map<Int, String>, Map<Int, String>> {
        icons?.let { return it }
        val url = Remote.url("/api/icons") ?: return emptyMap<Int, String>() to emptyMap()
        val txt = withContext(Dispatchers.IO) {
            runCatching { Remote.http.newCall(Request.Builder().url(url).build()).execute().use { if (it.isSuccessful) it.body?.string() else null } }.getOrNull()
        } ?: return emptyMap<Int, String>() to emptyMap()
        val j = runCatching { Remote.json.parseToJsonElement(txt) }.getOrNull()
        fun m(k: String) = (j.o(k) as? JsonObject)?.mapNotNull { (id, v) -> id.toIntOrNull()?.let { it to v.jsonPrimitive.content } }?.toMap() ?: emptyMap()
        return (m("items") to m("spells")).also { if (it.first.isNotEmpty()) icons = it }
    }

    suspend fun loadGames(): List<Game> {
        val h = get("/lol-match-history/v1/products/lol/current-summoner/matches?begIndex=0&endIndex=19")
        return h.o("games").o("games").arr().map { g ->
            val p = g.o("participants").arr().firstOrNull()
            val st = p.o("stats")
            Game(
                id = g.l("gameId"), champ = p.i("championId"), win = st.b("win"), remake = st.b("gameEndedInEarlySurrender"),
                queue = if (g.s("gameMode") == "PRACTICETOOL") t("Antrenman Aracı", "Practice Tool") else queueName(g.i("queueId"), g.s("gameType")),
                k = st.i("kills"), d = st.i("deaths"), a = st.i("assists"),
                cs = st.i("totalMinionsKilled") + st.i("neutralMinionsKilled"), gold = st.i("goldEarned"),
                items = (0..6).map { st.i("item$it") }, spells = listOf(p.i("spell1Id"), p.i("spell2Id")),
                level = st.i("champLevel"), duration = g.i("gameDuration"), created = g.l("gameCreation"), map = g.i("mapId"),
            )
        }
    }

    suspend fun loadRanked(): List<RankQ> =
        get("/lol-ranked/v1/current-ranked-stats").o("queues").arr()
            .filter { it.s("queueType") in RQ }
            .map { RankQ(it.s("queueType"), it.s("tier"), it.s("division"), it.i("leaguePoints"), it.i("wins"), it.i("losses")) }
            .sortedBy { if (it.type == "RANKED_SOLO_5x5") 0 else 1 }
}

// ------------------------------------------------------------------ screen

@Composable
fun ProfileScreen(st: LcuState, sub: Int, onSub: (Int) -> Unit, onGame: (Long) -> Unit = {}) {
    LaunchedEffect(Unit) { ProfileData.fresh() }
    if (!st.lcu || st.summoner == null) {
        EmptyNote(t("İstemci kapalı. Profilini görmek için bilgisayarında League of Legends'ı başlat.", "The client is closed. Launch League of Legends on your computer to see your profile."), Modifier.padding(28.dp))
        return
    }
    Column(Modifier.fillMaxSize()) {
        SubTabs(listOf(t("GENEL BAKIŞ", "OVERVIEW"), t("MAÇ GEÇMİŞİ", "MATCH HISTORY"), t("DERECELİ", "RANKED")), sub, onSub, Modifier.padding(start = 8.dp))
        LolRule()
        AnimatedContent(
            sub,
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (fadeIn(tween(260, 60)) + slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 6 * dir }) togetherWith
                    (fadeOut(tween(160)) + slideOutHorizontally(tween(260)) { -it / 8 * dir })
            },
            label = "psub", modifier = Modifier.weight(1f),
        ) { s ->
            when (s) {
                0 -> OverviewTab(st) { onSub(2) }
                1 -> HistoryTab(onGame)
                else -> RankedTab()
            }
        }
    }
}

// ------------------------------------------------------------------ overview

@Composable
private fun OverviewTab(st: LcuState, onRanked: () -> Unit) {
    val sum = st.summoner ?: return
    var ov by remember { mutableStateOf(ProfileData.overview) }
    LaunchedEffect(Unit) {
        if (ov == null) runCatching { ProfileData.loadOverview(sum.summonerLevel) }.getOrNull()?.let { ProfileData.overview = it; ProfileData.stamp = System.currentTimeMillis(); ov = it }
    }
    val o = ov
    Box(Modifier.fillMaxSize().clipToBounds()) {
        if (o != null && o.bgSkin > 0) SplashBackdrop(o.bgSkin / 1000, Modifier.fillMaxSize(), skinId = o.bgSkin, dim = 0.62f)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            ProfileBanner(sum.name, sum.summonerLevel, sum.profileIconId, o)
            if (o == null) { Spacer(Modifier.height(30.dp)); LolSpinner() }
            else {
                val cells = buildList<@Composable () -> Unit> {
                    for (type in listOf("RANKED_SOLO_5x5", "RANKED_FLEX_SR")) {
                        val q = o.ranks.firstOrNull { it.type == type }
                        add { Stat(trUp(RQ[type] ?: ""), trUp(tierText(q?.tier ?: "", q?.div ?: "")), wingImg(q?.tier ?: ""), dim = q?.ranked != true, onClick = onRanked) }
                    }
                    add { Stat(t("ŞEREF", "HONOR"), if (o.honor > 0) t("SEVİYE ${o.honor}", "LEVEL ${o.honor}") else "", LolFx.fe("lol-shared-components/badge-honor-${o.honor.coerceIn(0, 5)}.svg"), imgScale = 0.8f) }
                    add { MasteryStat(o) }
                    if (o.flagIcon != null) add { Stat("SANCAK", o.flagName, Remote.assetPath(o.flagIcon), imgScale = 0.9f) }
                }
                Spacer(Modifier.height(8.dp))
                cells.chunked(2).forEachIndexed { r, row ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEachIndexed { c, cell -> Rise(r * 2 + c) { Box(Modifier.width(150.dp)) { cell() } } }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** Item that appears by drifting up, one after another */
@Composable
private fun Rise(index: Int, content: @Composable () -> Unit) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(90L * index); a.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
    Box(Modifier.graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 24.dp.toPx() }) { content() }
}

/** The tall banner at the top left of the profile: crest + icon + name + title */
@Composable
private fun ProfileBanner(name: String, level: Int, icon: Int, o: Overview?) {
    val ctx = LocalContext.current
    var tint by remember { mutableStateOf(Color(0xFF5A1424)) }
    val crest = o?.let { LolFx.fe("lol-static-assets/images/uikit/themed-borders/theme-${it.theme}-border.png") }
    LaunchedEffect(crest) {
        if (crest == null) return@LaunchedEffect
        runCatching {
            val res = coil3.SingletonImageLoader.get(ctx).execute(ImageRequest.Builder(ctx).data(crest).allowHardware(false).size(48).build())
            val bmp = (res as? SuccessResult)?.image?.toBitmap() ?: return@runCatching
            var r = 0L; var g = 0L; var b = 0L; var n = 0L
            for (y in 0 until bmp.height) for (x in 0 until bmp.width) {
                val p = bmp.getPixel(x, y)
                val al = p ushr 24; val rr = (p shr 16) and 255; val gg = (p shr 8) and 255; val bb = p and 255
                if (al < 200) continue
                val mx = maxOf(rr, gg, bb); val mn = minOf(rr, gg, bb)
                if (mx < 60 || mx - mn < 50) continue
                if (rr > bb && gg > bb && kotlin.math.abs(rr - gg) < 60) continue // gold tones
                r += rr; g += gg; b += bb; n++
            }
            if (n > 20) tint = Color((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
        }
    }
    val unfurl = remember { Animatable(0f) }
    LaunchedEffect(Unit) { unfurl.animateTo(1f, tween(650, easing = FastOutSlowInEasing)) }
    Box(Modifier.fillMaxWidth().height(350.dp), contentAlignment = Alignment.TopCenter) {
        // cloth
        Canvas(Modifier.width(168.dp).height(334.dp).graphicsLayer { scaleY = unfurl.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f) }) {
            val w = size.width; val h = size.height; val foot = 34.dp.toPx()
            val body = Path().apply { moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, h - foot); lineTo(w / 2, h); lineTo(0f, h - foot); close() }
            fun mix(c: Color, k: Float, base: Color = Color(0xFF0A0A12)) = androidx.compose.ui.graphics.lerp(base, c, k)
            drawPath(body, Brush.verticalGradient(listOf(mix(tint, 0.25f, RC.Bg), mix(tint, 0.45f), mix(tint, 0.56f), mix(tint, 0.38f, RC.Bg))))
            drawPath(body, Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent, Color.Transparent, Color.Black.copy(alpha = 0.45f))))
            drawPath(body, mix(tint, 0.8f, RC.Gold1).copy(alpha = 0.55f), style = Stroke(1.2.dp.toPx()))
            // gold tip ornament
            val y0 = h - foot - 10.dp.toPx()
            val trim = Path().apply {
                moveTo(-10.dp.toPx(), y0 - 6.dp.toPx()); lineTo(w * 0.18f, y0 + 6.dp.toPx()); lineTo(w * 0.28f, y0 - 2.dp.toPx()); lineTo(w / 2, h - 4.dp.toPx())
                lineTo(w * 0.72f, y0 - 2.dp.toPx()); lineTo(w * 0.82f, y0 + 6.dp.toPx()); lineTo(w + 10.dp.toPx(), y0 - 6.dp.toPx())
            }
            drawPath(trim, Brush.verticalGradient(listOf(RC.Gold1, RC.Gold3)), style = Stroke(1.6.dp.toPx()))
            val d = 6.dp.toPx(); val cy = h - 2.dp.toPx()
            drawPath(Path().apply { moveTo(w / 2, cy - d); lineTo(w / 2 + d * 0.6f, cy); lineTo(w / 2, cy + d); lineTo(w / 2 - d * 0.6f, cy); close() }, RC.Gold1)
        }
        Column(Modifier.graphicsLayer { alpha = unfurl.value }, horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(22.dp))
            Row(
                Modifier.background(RC.Bg.copy(alpha = 0.85f), CircleShape).drawBehind { drawRoundRect(RC.Gold5, cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2), style = Stroke(1.dp.toPx())) }
                    .padding(horizontal = 9.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Canvas(Modifier.size(8.dp)) { drawCircle(RC.Blue2, style = Stroke(1.5.dp.toPx())) }
                Spacer(Modifier.width(5.dp))
                Text("$level", style = display(11.sp, color = RC.Gold1, spacing = 0.5.sp))
            }
            Box(Modifier.size(190.dp), contentAlignment = Alignment.Center) {
                ProfileIcon(icon, 84.dp, ring = Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent)))
                if (crest != null) AsyncImage(crest, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
            Text(trUp(name), style = display(17.sp, color = RC.Gold1, spacing = 1.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(160.dp), textAlign = TextAlign.Center)
            if (!o?.title.isNullOrBlank()) Text(o!!.title, style = body(12.sp, RC.Grey1), maxLines = 1, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun Stat(label: String, value: String, img: String?, dim: Boolean = false, imgScale: Float = 1f, onClick: (() -> Unit)? = null) {
    Column(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable { LolFx.play(LolFx.S.Grid); onClick() } else Modifier).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = display(11.sp, color = NavGold, spacing = 1.sp), maxLines = 1)
        Text(value, style = display(11.sp, color = RC.Gold1, spacing = 0.8.sp), maxLines = 1, modifier = Modifier.height(16.dp))
        Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
            if (img != null) AsyncImage(img, null, Modifier.squareFraction(imgScale).graphicsLayer { alpha = if (dim) 0.45f else 1f }, contentScale = ContentScale.Fit)
        }
    }
}

private fun Modifier.squareFraction(f: Float) = this.then(Modifier.fillMaxWidth(f).aspectRatio(1f))

@Composable
private fun MasteryStat(o: Overview) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(t("USTALIK PUANI", "MASTERY POINTS"), style = display(11.sp, color = NavGold, spacing = 1.sp), maxLines = 1)
        Text(if (o.score > 0) "%,d".format(io.github.salihcimen.kite.data.I18n.locale, o.score) else "—", style = display(11.sp, color = RC.Gold1, spacing = 0.8.sp), modifier = Modifier.height(16.dp))
        Box(Modifier.size(96.dp), contentAlignment = Alignment.TopCenter) {
            if (o.topChamp > 0) {
                Box(
                    Modifier.padding(top = 4.dp).size(58.dp).clip(CircleShape).drawBehind { }.background(RC.Bg2),
                ) { ChampIcon(o.topChamp, Modifier.fillMaxSize(), shape = CircleShape, zoom = 1.15f) }
                Canvas(Modifier.padding(top = 4.dp).size(58.dp)) { drawCircle(Brush.verticalGradient(listOf(RC.Gold2, RC.Gold4)), size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx())) }
                AsyncImage(
                    LolFx.fe("lol-collections/images/item-element/crest-and-banner-mastery-${o.topLevel.coerceIn(0, 10)}.png"), null,
                    Modifier.align(Alignment.BottomCenter).size(46.dp), contentScale = ContentScale.Fit,
                )
            }
        }
    }
}

// ------------------------------------------------------------------ match history

@Composable
private fun HistoryTab(onGame: (Long) -> Unit) {
    var games by remember { mutableStateOf(ProfileData.games) }
    var icons by remember { mutableStateOf(ProfileData.icons) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (games == null) {
            val g = runCatching { ProfileData.loadGames() }.getOrNull()
            if (g == null) failed = true else { ProfileData.games = g; ProfileData.stamp = System.currentTimeMillis(); games = g }
        }
        if (icons == null) icons = ProfileData.loadIcons()
    }
    val list = games
    when {
        list == null && !failed -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LolSpinner() }
        list.isNullOrEmpty() -> EmptyNote(t("Son maç bulunamadı.", "No recent games found."))
        else -> LazyColumn(Modifier.fillMaxSize()) {
            item { HistorySummary(list) }
            itemsIndexed(list) { i, g -> Rise(minOf(i, 8)) { GameRow(g, icons) { LolFx.play(LolFx.S.Open); onGame(g.id) } } }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun HistorySummary(games: List<Game>) {
    val counted = games.filter { !it.remake }
    val wins = counted.count { it.win }
    val k = counted.sumOf { it.k }; val d = counted.sumOf { it.d }; val a = counted.sumOf { it.a }
    val n = counted.size.coerceAtLeast(1)
    fun f1(v: Double) = "%.1f".format(io.github.salihcimen.kite.data.I18n.locale, v)
    val top = games.groupingBy { it.champ }.eachCount().entries.sortedByDescending { it.value }.take(3)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(t("SON ${games.size} MAÇ", "LAST ${games.size} GAMES"), style = display(13.sp, color = RC.Gold1, spacing = 1.2.sp))
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row {
                    SummaryNum(if (counted.isNotEmpty()) "%${wins * 100 / counted.size}" else "—", t("kazanma oranı", "win rate"), Modifier.weight(1f))
                    SummaryNum(t("${wins}G ${counted.size - wins}M", "${wins}W ${counted.size - wins}L"), t("son maçlar", "recent games"), Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row {
                    SummaryNum(if (counted.isNotEmpty()) "%.2f".format(io.github.salihcimen.kite.data.I18n.locale, (k + a).toDouble() / d.coerceAtLeast(1)) else "—", "KDA", Modifier.weight(1f))
                    SummaryNum("${f1(k.toDouble() / n)} / ${f1(d.toDouble() / n)} / ${f1(a.toDouble() / n)}", "ortalama", Modifier.weight(1f))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                top.forEach { (id, c) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(38.dp).drawBehind { drawRect(Brush.verticalGradient(listOf(RC.Gold2, RC.Gold4)), style = Stroke(2.dp.toPx())) }.padding(1.5.dp)) {
                            ChampIcon(id, Modifier.fillMaxSize())
                        }
                        Text("%${c * 100 / games.size}", style = display(10.sp, color = RC.Gold1, spacing = 0.sp), modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
    }
    LolRule()
}

@Composable
private fun SummaryNum(v: String, l: String, modifier: Modifier) {
    Column(modifier) {
        Text(v, style = display(15.sp, color = RC.Gold1, spacing = 0.5.sp), maxLines = 1)
        Text(l, style = body(10.5.sp, RC.Grey1), maxLines = 1)
    }
}

private val VICTORY = Color(0xFF0ACBE6)
private val DEFEAT = Color(0xFFE84057)

@Composable
private fun GameRow(g: Game, icons: Pair<Map<Int, String>, Map<Int, String>>?, onClick: () -> Unit) {
    val c = when { g.remake -> RC.Grey1; g.win -> VICTORY; else -> DEFEAT }
    val date = remember(g.created) { SimpleDateFormat("dd.MM.yyyy", Locale.forLanguageTag("tr")).format(Date(g.created)) }
    Row(
        Modifier.fillMaxWidth()
            .drawBehind {
                drawRect(Brush.horizontalGradient(listOf(c.copy(alpha = 0.16f), c.copy(alpha = 0.03f), Color.Transparent)))
                drawRect(c.copy(alpha = 0.8f), size = androidx.compose.ui.geometry.Size(2.dp.toPx(), size.height))
                drawLine(LolLine, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            }
            .clickable(enabled = g.id > 0, onClick = onClick)
            .padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(50.dp)) {
            ChampIcon(g.champ, Modifier.fillMaxSize().padding(2.dp), shape = CircleShape, zoom = 1.16f)
            Canvas(Modifier.fillMaxSize()) { drawCircle(Brush.verticalGradient(listOf(RC.Gold2, RC.Gold4)), size.minDimension / 2 - 1.dp.toPx(), style = Stroke(1.5.dp.toPx())) }
            if (g.level > 0) Box(
                Modifier.align(Alignment.BottomEnd).offset(x = 2.dp, y = 2.dp).size(18.dp).background(RC.Bg, CircleShape)
                    .drawBehind { drawCircle(RC.Gold4, style = Stroke(1.dp.toPx())) },
                contentAlignment = Alignment.Center,
            ) { Text("${g.level}", style = body(9.sp, RC.Gold1, FontWeight.Bold)) }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.width(92.dp)) {
            Text(when { g.remake -> t("YENİDEN", "REMAKE"); g.win -> t("ZAFER", "VICTORY"); else -> t("BOZGUN", "DEFEAT") }, style = display(13.sp, color = c, spacing = 1.sp))
            Text(g.queue, style = body(11.sp, RC.Grey1), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                g.spells.forEach { id ->
                    val path = icons?.second?.get(id)
                    Box(Modifier.size(17.dp).background(RC.Bg2)) { if (path != null) AsyncImage(Remote.assetPath(path), null, Modifier.fillMaxSize()) }
                }
            }
        }
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                g.items.forEachIndexed { i, id ->
                    val path = if (id > 0) icons?.first?.get(id) else null
                    Box(
                        Modifier.size(21.dp).then(if (i == 6) Modifier.clip(CircleShape) else Modifier).background(Color(0xFF0A1015))
                            .drawBehind { if (i < 6) drawRect(LolLine, style = Stroke(1.dp.toPx())) },
                    ) { if (path != null) AsyncImage(Remote.assetPath(path), null, Modifier.fillMaxSize()) }
                }
            }
            Row(Modifier.padding(top = 5.dp), verticalAlignment = Alignment.Bottom) {
                Text("${g.k} / ${g.d} / ${g.a}", style = display(12.5.sp, color = RC.Gold1, spacing = 0.3.sp), maxLines = 1)
                Spacer(Modifier.width(8.dp))
                Text("${g.cs}", style = display(11.sp, color = RC.Gold1, spacing = 0.sp))
                Text(" CS", style = display(8.5.sp, color = RC.Grey1, spacing = 0.5.sp), modifier = Modifier.padding(bottom = 1.dp))
                Spacer(Modifier.width(6.dp))
                Text("%,d".format(io.github.salihcimen.kite.data.I18n.locale, g.gold), style = display(11.sp, color = RC.Gold1, spacing = 0.sp), maxLines = 1)
            }
            Text("${mapName(g.map).ifBlank { "—" }} · ${g.duration / 60}:${"%02d".format(g.duration % 60)} · $date", style = body(10.sp, RC.Grey2), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ------------------------------------------------------------------ ranked

@Composable
private fun RankedTab() {
    var qs by remember { mutableStateOf(ProfileData.ranked) }
    var sel by rememberSaveable { mutableIntStateOf(-1) }
    LaunchedEffect(Unit) {
        if (qs == null) runCatching { ProfileData.loadRanked() }.getOrNull()?.let { ProfileData.ranked = it; ProfileData.stamp = System.currentTimeMillis(); qs = it }
    }
    val list = qs
    if (list == null) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LolSpinner() }; return }
    if (list.isEmpty()) { EmptyNote(t("Dereceli bilgisi bulunamadı.", "No ranked data found.")); return }
    if (sel < 0) sel = list.indexOfFirst { it.ranked }.coerceAtLeast(0)
    val q = list.getOrNull(sel) ?: list.first()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AnimatedContent(q, transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(150)) }, label = "rk") { cur ->
            Column(
                Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF1E2328).copy(alpha = 0.55f), Color.Transparent))).padding(vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(trUp(RQ[cur.type] ?: ""), style = display(12.sp, color = NavGold, spacing = 1.2.sp))
                val sc = remember { Animatable(0.85f) }
                LaunchedEffect(cur) { sc.snapTo(0.85f); sc.animateTo(1f, tween(500, easing = FastOutSlowInEasing)) }
                AsyncImage(wingImg(cur.tier), null, Modifier.size(200.dp).graphicsLayer { scaleX = sc.value; scaleY = sc.value; alpha = if (cur.ranked) 1f else 0.5f })
                Text(trUp(tierText(cur.tier, cur.div)), style = display(20.sp, color = RC.Gold1, spacing = 1.5.sp))
                Text(if (cur.ranked) "${cur.lp} LP" else t("Henüz yerleştirilmedi", "Not placed yet"), style = display(13.sp, color = RC.Grey1, spacing = 0.5.sp))
                val tot = cur.wins + cur.losses
                if (tot > 0) Text(t("${cur.wins} galibiyet · ${cur.losses} mağlubiyet · %${cur.wins * 100 / tot}", "${cur.wins} wins · ${cur.losses} losses · ${cur.wins * 100 / tot}%"), style = body(12.sp, RC.Gold1), modifier = Modifier.padding(top = 6.dp))
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            listOf(t("KUYRUK", "QUEUE") to 1.4f, t("KADEME", "TIER") to 1.2f, t("PUAN", "LP") to 0.7f, "G/M" to 0.8f).forEach { (h, w) ->
                Text(h, style = display(10.sp, color = RC.Grey1, spacing = 1.sp), modifier = Modifier.weight(w))
            }
        }
        LolRule()
        list.forEachIndexed { i, r ->
            val on = i == sel
            Row(
                Modifier.fillMaxWidth().height(48.dp)
                    .drawBehind {
                        if (on) { drawRect(Brush.horizontalGradient(listOf(Color(0xFF0A323C), Color(0xFF0A1E28).copy(alpha = 0.4f)))); drawRect(RC.Gold3, size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height)) }
                        drawLine(LolLine, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                    }
                    .clickable { if (!on) { LolFx.play(LolFx.S.Grid); sel = i } }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.weight(1.4f), verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(LolFx.fe("lol-static-assets/images/ranked-mini-crests/${if (r.ranked) r.tier.lowercase() else "unranked"}.png"), null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(trUp(RQ[r.type] ?: ""), style = display(11.5.sp, color = RC.Gold1, spacing = 0.8.sp), maxLines = 1)
                }
                val dc = if (r.ranked) RC.Gold1 else RC.Grey2
                Text(trUp(tierText(r.tier, r.div)), style = display(11.5.sp, color = dc, spacing = 0.5.sp), modifier = Modifier.weight(1.2f), maxLines = 1)
                Text(if (r.ranked) "${r.lp} LP" else "—", style = display(11.5.sp, color = dc, spacing = 0.5.sp), modifier = Modifier.weight(0.7f))
                Text("${r.wins}/${r.losses}", style = display(11.5.sp, color = dc, spacing = 0.5.sp), modifier = Modifier.weight(0.8f))
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}
