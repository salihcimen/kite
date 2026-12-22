package io.github.salihcimen.kite.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.salihcimen.kite.data.BRAND
import io.github.salihcimen.kite.data.LolFx
import io.github.salihcimen.kite.data.t
import io.github.salihcimen.kite.data.up
import io.github.salihcimen.kite.ui.components.BtnStyle
import io.github.salihcimen.kite.ui.components.DiamondMark
import io.github.salihcimen.kite.ui.components.HexButton
import io.github.salihcimen.kite.ui.components.OrnamentRings
import io.github.salihcimen.kite.ui.components.Particles
import io.github.salihcimen.kite.ui.components.RoleIcon
import io.github.salihcimen.kite.ui.components.frameTime
import io.github.salihcimen.kite.ui.components.glowCircle
import io.github.salihcimen.kite.ui.components.goldFrame
import io.github.salihcimen.kite.ui.theme.RC
import io.github.salihcimen.kite.ui.theme.body
import io.github.salihcimen.kite.ui.theme.display
import kotlinx.coroutines.launch
import kotlin.math.sin

private class Page(val title: String, val text: String, val art: @Composable () -> Unit)

/** Three pages introducing the app on first launch */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val pages = listOf(
        Page(t("Maçı telefondan kabul et", "Accept matches from your phone"),
            t("Sıra aramayı başlat, maç bulununca telefonun titreşsin. Bilgisayarın başında olman gerekmez.", "Start a queue and your phone buzzes when a match is found. No need to sit at your desk.")) { AcceptArt() },
        Page(t("Seçimi her yerden yap", "Pick from anywhere"),
            t("Şampiyon seçimi, rünler ve büyüler telefonunda; tıpkı istemcideki gibi.", "Champion select, runes and spells on your phone, just like the client.")) { PickArt() },
        Page(t("Gerisini otomatiğe bırak", "Let automation handle the rest"),
            t("Kabul, yasaklama, seçim ve rün kurulumu bilgisayarında kendiliğinden yapılır; telefonun kapalıyken bile.", "Accepting, banning, picking and rune setup happen on your computer automatically, even with your phone off.")) { AutoArt() },
    )
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == pages.lastIndex
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(RC.Bg2, RC.Bg)))) {
        Particles(Modifier.fillMaxSize(), count = 24)
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(28.dp)) { Emblem(Modifier.fillMaxSize()) }
                Spacer(Modifier.width(8.dp))
                Text(up(BRAND), style = display(14.sp, spacing = 2.sp))
                Spacer(Modifier.weight(1f))
                if (!last) Text(t("Geç", "Skip"), style = body(14.sp, RC.Grey1),
                    modifier = Modifier.clickable { LolFx.play(LolFx.S.Click); onDone() }.padding(8.dp))
            }
            HorizontalPager(pager, Modifier.weight(1f)) { i ->
                val p = pages[i]
                Column(Modifier.fillMaxSize().padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Box(Modifier.size(280.dp), contentAlignment = Alignment.Center) {
                        OrnamentRings(Modifier.fillMaxSize())
                        p.art()
                    }
                    Spacer(Modifier.height(28.dp))
                    Text(up(p.title), style = display(21.sp, spacing = 1.5.sp), textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Text(p.text, style = body(14.5.sp, RC.Grey1), textAlign = TextAlign.Center)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                repeat(pages.size) { i -> DiamondMark(i == pager.currentPage, Modifier.padding(horizontal = 6.dp).size(12.dp)) }
            }
            Spacer(Modifier.height(22.dp))
            HexButton(if (last) t("BAŞLA", "GET STARTED") else t("İLERİ", "NEXT"), {
                if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            }, Modifier.fillMaxWidth().padding(horizontal = 40.dp), style = if (last) BtnStyle.Teal else BtnStyle.Gold)
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Match found ring: countdown and ACCEPT */
@Composable
private fun AcceptArt() {
    val tt by frameTime()
    Box(contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(180.dp)) {
            val r = size.minDimension / 2 - 8.dp.toPx()
            val p = (tt * 0.12f) % 1f
            glowCircle(RC.Blue2.copy(alpha = 0.25f), center, r, 14.dp.toPx())
            drawCircle(Color(0xFF010A13), r)
            drawCircle(RC.Gold4, r, style = Stroke(2.dp.toPx()))
            drawArc(Brush.sweepGradient(listOf(RC.Blue2, RC.Blue1, RC.Blue2)), -90f, 360f * (1f - p), false,
                topLeft = Offset(center.x - r, center.y - r), size = Size(r * 2, r * 2), style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
            drawCircle(RC.Gold5, r - 12.dp.toPx(), style = Stroke(1.dp.toPx()))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(t("MAÇ BULUNDU", "MATCH FOUND"), style = display(15.sp, color = RC.Gold1, spacing = 1.5.sp))
            Spacer(Modifier.height(10.dp))
            Box(Modifier.goldFrame(cut = 3.dp, bg = Brush.verticalGradient(listOf(Color(0xFF1E5A5A), Color(0xFF0A323C))), border = Brush.verticalGradient(listOf(RC.Blue1, RC.Blue3))).padding(horizontal = 18.dp, vertical = 7.dp)) {
                Text(t("KABUL ET", "ACCEPT"), style = display(12.sp, color = Color(0xFFCDFAFA), spacing = 1.sp))
            }
        }
    }
}

/** Pick: five role slots, the middle one locked in */
@Composable
private fun PickArt() {
    val tt by frameTime()
    val roles = listOf("TOP", "JUNGLE", "MIDDLE", "BOTTOM", "UTILITY")
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            roles.forEachIndexed { i, r ->
                val on = i == 2
                val sc by animateFloatAsState(if (on) 1f else 0.82f, tween(400), label = "s")
                Box(Modifier.size(40.dp).graphicsLayer { scaleX = sc; scaleY = sc }, contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val rr = size.minDimension / 2 - 1.dp.toPx()
                        if (on) glowCircle(RC.Gold2.copy(alpha = 0.3f + 0.15f * sin(tt * 2f)), center, rr, 8.dp.toPx())
                        drawCircle(Color(0xFF010A13), rr)
                        drawCircle(if (on) RC.Gold2 else RC.Gold5, rr, style = Stroke(if (on) 2.dp.toPx() else 1.dp.toPx()))
                    }
                    RoleIcon(r, Modifier.size(22.dp), if (on) RC.Gold1 else RC.Gold4)
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Box(Modifier.goldFrame(cut = 3.dp, bg = Brush.verticalGradient(listOf(Color(0xFF1E2328), Color(0xFF010A13)))).padding(horizontal = 26.dp, vertical = 8.dp)) {
            Text(t("KİLİTLE", "LOCK IN"), style = display(13.sp, color = RC.Gold1, spacing = 2.sp))
        }
    }
}

/** Automation: checked options */
@Composable
private fun AutoArt() {
    Column(Modifier.width(200.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(t("Otomatik kabul", "Auto accept"), t("Otomatik yasaklama", "Auto ban"), t("Otomatik seçim", "Auto pick"), t("Rün ve büyüler", "Runes and spells")).forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(18.dp).goldFrame(cut = 0.dp, bg = Brush.verticalGradient(listOf(Color(0xFF1E2328), Color(0xFF010A13)))), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(12.dp)) {
                        val p = Path().apply { moveTo(size.width * 0.12f, size.height * 0.55f); lineTo(size.width * 0.42f, size.height * 0.82f); lineTo(size.width * 0.9f, size.height * 0.18f) }
                        drawPath(p, RC.Gold1, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(s, style = body(14.sp, RC.Gold1))
            }
        }
    }
}
