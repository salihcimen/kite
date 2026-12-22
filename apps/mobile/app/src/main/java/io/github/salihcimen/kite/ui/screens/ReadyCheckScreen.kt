package io.github.salihcimen.kite.ui.screens

import io.github.salihcimen.kite.data.t
import io.github.salihcimen.kite.data.up
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import io.github.salihcimen.kite.data.LcuState
import io.github.salihcimen.kite.data.Queues
import io.github.salihcimen.kite.data.Remote
import io.github.salihcimen.kite.ui.components.BtnStyle
import io.github.salihcimen.kite.ui.components.EaseOutBack
import io.github.salihcimen.kite.ui.components.FrameButton
import io.github.salihcimen.kite.ui.components.HexButton
import io.github.salihcimen.kite.ui.components.Particles
import io.github.salihcimen.kite.ui.components.frameTime
import io.github.salihcimen.kite.ui.components.glowArc
import io.github.salihcimen.kite.ui.components.glowCircle
import io.github.salihcimen.kite.ui.components.lerpC
import io.github.salihcimen.kite.ui.components.nowMillis
import io.github.salihcimen.kite.ui.theme.RC
import io.github.salihcimen.kite.ui.theme.body
import io.github.salihcimen.kite.ui.theme.display
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

private const val READY_SECONDS = 12.0

@Composable
fun ReadyCheckScreen(st: LcuState) {
    val rc = st.readyCheck
    val ctx = LocalContext.current
    val t by frameTime()
    val now by nowMillis()
    val response = rc?.playerResponse ?: "None"
    val everyone = rc?.state == "EveryoneReady"
    val accepted = response == "Accepted"
    val declined = response == "Declined" || rc?.state == "StrangerNotReady" || rc?.state == "PartyNotReady"

    val enter = remember { Animatable(0f) }
    val flash = remember { Animatable(0f) }
    val acceptPulse = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        vibrate(ctx, longArrayOf(0, 350, 120, 350, 120, 600))
        launch { flash.snapTo(1f); flash.animateTo(0f, tween(900)) }
        enter.animateTo(1f, tween(650, easing = EaseOutBack))
    }
    LaunchedEffect(accepted) {
        if (accepted) { vibrate(ctx, longArrayOf(0, 60)); acceptPulse.snapTo(0f); acceptPulse.animateTo(1f, tween(900)) }
    }

    val remaining = rc?.let { (READY_SECONDS - (it.timer + (now - st.readyCheckAt) / 1000.0)).coerceIn(0.0, READY_SECONDS) } ?: READY_SECONDS
    val frac = (remaining / READY_SECONDS).toFloat()
    val queue = Queues.name(st.gameflow?.gameData?.queue?.id ?: st.lobby?.gameConfig?.queueId ?: 0, st.gameflow?.gameData?.queue?.description ?: "")
    val ringColor = when {
        declined -> RC.Red
        everyone -> RC.Gold2
        accepted -> lerpC(RC.Blue2, RC.Gold2, 0.35f)
        else -> RC.Blue2
    }

    Box(
        Modifier.fillMaxSize()
            .background(Brush.radialGradient(listOf(Color(0xFF0B2A36), RC.Bg), radius = 1400f))
            .clickable(remember { MutableInteractionSource() }, null) {},
        contentAlignment = Alignment.Center,
    ) {
        Particles(Modifier.fillMaxSize(), count = 46, color = RC.Blue2, speed = 1.6f)
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val d = min(maxWidth * 0.86f, 360.dp)
            Box(
                Modifier.size(d + 60.dp, d + 120.dp).graphicsLayer {
                    val e = enter.value
                    scaleX = 0.6f + 0.4f * e; scaleY = 0.6f + 0.4f * e; alpha = e.coerceIn(0f, 1f)
                },
                contentAlignment = Alignment.TopCenter,
            ) {
                // rings
                Canvas(Modifier.size(d + 60.dp)) {
                    val c = center
                    val R = size.minDimension / 2
                    // outer gold ring + ornaments
                    drawCircle(RC.Gold4, R * 0.985f, c, style = Stroke(1.5.dp.toPx()))
                    drawCircle(RC.Gold5, R * 0.95f, c, style = Stroke(1.dp.toPx()))
                    for (i in 0 until 4) {
                        val a = Math.toRadians(45.0 + i * 90 + t * 3)
                        val p = Offset(c.x + (cos(a) * R * 0.985f).toFloat(), c.y + (sin(a) * R * 0.985f).toFloat())
                        drawCircle(RC.Gold2, 3.dp.toPx(), p)
                    }
                    // inner disc
                    val r = R * 0.84f
                    drawCircle(Brush.radialGradient(listOf(Color(0xFF123B48), Color(0xFF071820), RC.Bg), c, r), r, c)
                    drawCircle(Brush.verticalGradient(listOf(RC.Gold2, RC.Gold4)), r, c, style = Stroke(2.dp.toPx()))
                    // time ring
                    val rr = R * 0.90f
                    val rect = Rect(c.x - rr, c.y - rr, c.x + rr, c.y + rr)
                    drawCircle(RC.Blue5, rr, c, style = Stroke(6.dp.toPx()))
                    val sweep = if (accepted || everyone) 360f else 360f * frac
                    val start = if (accepted && !everyone) t * 120f else -90f
                    val shownSweep = if (accepted && !everyone) 300f else sweep
                    glowArc(ringColor.copy(alpha = 0.9f), rect, start, shownSweep, 8.dp.toPx(), 14.dp.toPx())
                    drawArc(
                        Brush.sweepGradient(listOf(ringColor.copy(alpha = 0.7f), RC.Blue1, ringColor.copy(alpha = 0.7f)), c),
                        start, shownSweep, false, rect.topLeft, rect.size, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round),
                    )
                    // bright dot at the end of the ring
                    val endA = Math.toRadians((start + shownSweep).toDouble())
                    val tip = Offset(c.x + (cos(endA) * rr).toFloat(), c.y + (sin(endA) * rr).toFloat())
                    glowCircle(RC.Blue1, tip, 6.dp.toPx(), 10.dp.toPx())
                    drawCircle(Color.White, 3.dp.toPx(), tip)
                    // accept wave
                    val ap = acceptPulse.value
                    if (ap in 0.001f..0.999f) drawCircle(RC.Gold1.copy(alpha = (1 - ap) * 0.8f), r * (0.6f + 0.6f * ap), c, style = Stroke(3.dp.toPx() * (1 - ap) + 1))
                    // entry flash
                    if (flash.value > 0f) glowCircle(RC.Blue1.copy(alpha = flash.value * 0.6f), c, R * (1.2f - flash.value * 0.4f), 40.dp.toPx())
                }
                // content
                Column(
                    Modifier.size(d + 60.dp).padding(horizontal = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                ) {
                    Emblem(Modifier.size(76.dp))
                    Spacer(Modifier.height(14.dp))
                    AnimatedContent(
                        targetState = when { declined -> 3; everyone -> 2; accepted -> 1; else -> 0 },
                        transitionSpec = { (fadeIn(tween(300)) + slideInVertically { it / 3 }) togetherWith fadeOut(tween(150)) },
                        label = "rcTitle",
                    ) { s ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                when (s) { 3 -> t("MAÇ REDDEDİLDİ", "MATCH DECLINED"); 2 -> t("HERKES HAZIR!", "EVERYONE READY!"); 1 -> t("MAÇ KABUL EDİLDİ", "MATCH ACCEPTED"); else -> t("MAÇ BULUNDU", "MATCH FOUND") },
                                style = display(if (s == 0) 30.sp else 24.sp, color = if (s == 3) RC.Red1 else RC.Gold1, spacing = 2.sp),
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                when (s) {
                                    3 -> t("Kuyruğa geri dönülüyor", "Returning to queue")
                                    2 -> t("Şampiyon seçimine geçiliyor", "Moving to champ select")
                                    1 -> t("Diğer oyuncular bekleniyor", "Waiting for other players")
                                    else -> queue + " · " + (st.gameflow?.map?.name?.ifBlank { null } ?: "5v5")
                                },
                                style = body(13.sp, RC.Grey1, spacing = 1.sp), textAlign = TextAlign.Center,
                            )
                        }
                    }
                    if (!accepted && !declined && !everyone) {
                        Spacer(Modifier.height(10.dp))
                        Text("${kotlin.math.ceil(remaining).toInt()}", style = display(16.sp, color = if (remaining < 4) RC.Red1 else RC.Blue1))
                    }
                }
                // buttons: ACCEPT sits on the bottom edge of the circle
                Column(
                    Modifier.offset(y = d + 60.dp - (d + 60.dp) * 0.1f - 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    HexButton(
                        if (accepted || everyone) t("KABUL EDİLDİ", "ACCEPTED") else t("KABUL ET!", "ACCEPT!"),
                        { Remote.acceptMatch() },
                        Modifier.width(d * 0.66f),
                        enabled = !accepted && !declined && !everyone,
                        style = BtnStyle.Teal, height = 58.dp, textSize = 20.sp, pulse = true,
                        sfx = io.github.salihcimen.kite.data.LolFx.S.Accept,
                    )
                    Spacer(Modifier.height(14.dp))
                    if (!accepted && !everyone && !declined) FrameButton(t("REDDET", "DECLINE"), { Remote.declineMatch() })
                }
            }
        }
    }
}

fun vibrate(ctx: Context, pattern: LongArray) {
    runCatching {
        val v = if (Build.VERSION.SDK_INT >= 31) (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        else @Suppress("DEPRECATION") (ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)
        v.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }
}
