package io.github.salihcimen.kite.ui.components

import io.github.salihcimen.kite.data.t
import io.github.salihcimen.kite.data.up
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.salihcimen.kite.data.LolFx
import io.github.salihcimen.kite.ui.theme.RC
import io.github.salihcimen.kite.ui.theme.body
import io.github.salihcimen.kite.ui.theme.display
import kotlin.math.sin

/** The client's inactive tab color */
val NavGold = Color(0xFFCDBE91)
val LolLine = Color(0xFF1E2328)

/** The PLAY button in the client's top bar: arrow-tipped on the right, turquoise frame */
@Composable
fun PlayButton(text: String, active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, width: Dp = 112.dp, height: Dp = 34.dp) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val t by frameTime()
    val glow by animateFloatAsState(if (pressed) 1f else if (active) 0.22f + 0.12f * (0.5f + 0.5f * sin(t * 1.75f)) else 0f, tween(200), label = "pg")
    Box(
        modifier.size(width, height)
            .drawWithContent {
                val tip = 12.dp.toPx()
                val outer = Path().apply { moveTo(0f, 0f); lineTo(size.width - tip, 0f); lineTo(size.width, size.height / 2); lineTo(size.width - tip, size.height); lineTo(0f, size.height); close() }
                val b = 2.dp.toPx()
                val inner = Path().apply { moveTo(b, b); lineTo(size.width - tip - b * 0.4f, b); lineTo(size.width - b * 1.6f, size.height / 2); lineTo(size.width - tip - b * 0.4f, size.height - b); lineTo(b, size.height - b); close() }
                drawPath(outer, Brush.verticalGradient(listOf(Color(0xFF0AC8B9), Color(0xFF0397AB), Color(0xFF005A82))))
                drawPath(inner, Brush.verticalGradient(listOf(Color(0xFF0B1A23), Color(0xFF0D2229), Color(0xFF0E2B31))))
                if (glow > 0f) drawPath(inner, Brush.verticalGradient(listOf(Color(0x000AC8B9), Color(0xFF0AC8B9).copy(alpha = 0.55f * glow))))
                // thin inner line
                val i2 = 5.dp.toPx()
                val line = Path().apply { moveTo(i2 + 6.dp.toPx(), i2); lineTo(size.width - tip - i2 * 0.3f, i2); lineTo(size.width - i2 * 1.7f, size.height / 2); lineTo(size.width - tip - i2 * 0.3f, size.height - i2); lineTo(i2 + 6.dp.toPx(), size.height - i2) }
                drawPath(line, Color(0xFF0AC8B9).copy(alpha = 0.28f), style = Stroke(1.dp.toPx()))
                // light sweep
                val w = size.width
                val x = ((t * 0.32f) % 2.2f - 0.3f) * w
                if (active) clipPath(inner) {
                    drawRect(Brush.linearGradient(listOf(Color.Transparent, Color(0x33CDFAFA), Color.Transparent), start = Offset(x - 30.dp.toPx(), 0f), end = Offset(x, size.height)))
                }
                drawContent()
            }
            .clickable(src, null) { LolFx.play(LolFx.S.Play); onClick() }
            .padding(start = 10.dp, end = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = display(13.sp, color = if (pressed) Color.White else RC.Gold1, spacing = 1.2.sp), maxLines = 1)
    }
}

/** Small gold-ringed medallion with the Kite mark (same as the desktop app's logo button) */
@Composable
fun Medallion(modifier: Modifier = Modifier.size(42.dp)) {
    Canvas(modifier) {
        val c = center
        val r = size.minDimension / 2
        drawCircle(Brush.radialGradient(listOf(Color(0xFF0A1E28), RC.Bg), c, r), r, c)
        drawCircle(Brush.verticalGradient(listOf(RC.Gold2, RC.Gold4)), r - 1.dp.toPx(), c, style = Stroke(2.dp.toPx()))
        drawCircle(RC.Gold5, r - 4.dp.toPx(), c, style = Stroke(1.dp.toPx()))
        // mark-simple.svg faces (512 box, mark centered near 300,208), scaled into the ring
        val s = r * 1.15f / 512f * 2f
        fun P(x: Float, y: Float) = Offset(c.x + (x - 300f) * s, c.y + (y - 208f) * s)
        fun tri(a: Offset, b: Offset, d: Offset) = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(d.x, d.y); close() }
        drawPath(tri(P(325.73f, 70.35f), P(298.91f, 170.42f), P(198.84f, 143.61f)), Color(0xFFF3E6C4))
        drawPath(tri(P(407.1f, 199.41f), P(307.03f, 172.6f), P(333.84f, 72.53f)), Color(0xFFD9BE85))
        drawPath(tri(P(195.12f, 151.31f), P(296.74f, 178.54f), P(252.68f, 342.96f)), Brush.linearGradient(listOf(Color(0xFFC29E5E), Color(0xFF6E5222)), P(193.7f, 146.58f), P(254.98f, 350.61f)))
        drawPath(tri(P(260.8f, 345.13f), P(304.85f, 180.71f), P(406.47f, 207.94f)), Brush.linearGradient(listOf(Color(0xFF7DF9EE), Color(0xFF0AC8B9), Color(0xFF05706B)), P(301.88f, 175.57f), P(254.98f, 350.61f)))
    }
}

/**
 * Tabs like the client's top menu: bold uppercase Beaufort, a sliding gold arrowhead over the
 * active tab and a soft highlight underneath.
 */
@Composable
fun NavTabs(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, textSize: TextUnit = 13.sp) {
    val pos = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
    val d = LocalDensity.current
    val sel = pos[selected]
    val px by animateFloatAsState(sel?.let { it.first + it.second / 2 } ?: 0f, tween(350, easing = FastOutSlowInEasing), label = "np")
    Box(modifier.wrapContentWidth()) {
        Row(Modifier.height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            tabs.forEachIndexed { i, s ->
                val on = i == selected
                val a by animateFloatAsState(if (on) 1f else 0f, tween(250), label = "na")
                Box(
                    Modifier.fillMaxHeightCompat()
                        .onGloballyPositioned { pos[i] = it.positionInParent().x to it.size.width.toFloat() }
                        .drawBehind {
                            if (a > 0f) drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF1E2328).copy(alpha = 0.9f * a))))
                        }
                        .clickable(remember { MutableInteractionSource() }, null) { if (!on) { LolFx.play(LolFx.S.Tab); onSelect(i) } }
                        .padding(horizontal = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(s, style = display(textSize, color = lerpC(NavGold, RC.Gold1, a), spacing = 1.sp), maxLines = 1)
                }
            }
        }
        if (sel != null) Canvas(Modifier.offset(x = with(d) { px.toDp() } - 9.dp, y = (-1).dp).size(18.dp, 9.dp)) {
            val p = Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2, size.height); close() }
            drawPath(p, RC.Bg)
            drawPath(p, Brush.verticalGradient(listOf(RC.Gold2, RC.Gold4)), style = Stroke(1.2.dp.toPx()))
        }
    }
}

private fun Modifier.fillMaxHeightCompat() = this.then(Modifier.height(48.dp))

/** Secondary tabs (OVERVIEW / MATCH HISTORY ...): a sliding gold line underneath */
@Composable
fun SubTabs(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val pos = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
    val d = LocalDensity.current
    val sel = pos[selected]
    val x by animateFloatAsState(sel?.first ?: 0f, tween(320, easing = FastOutSlowInEasing), label = "sx")
    val w by animateFloatAsState(sel?.second ?: 0f, tween(320, easing = FastOutSlowInEasing), label = "sw")
    Box(modifier) {
        Row(Modifier.height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            tabs.forEachIndexed { i, s ->
                val on = i == selected
                Box(
                    Modifier.height(40.dp)
                        .onGloballyPositioned { pos[i] = it.positionInParent().x to it.size.width.toFloat() }
                        .clickable(remember { MutableInteractionSource() }, null) { if (!on) { LolFx.play(LolFx.S.Tab); onSelect(i) } }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(s, style = display(11.5.sp, color = if (on) RC.Gold1 else NavGold, spacing = 1.sp), maxLines = 1)
                }
            }
        }
        if (sel != null) Canvas(Modifier.offset(x = with(d) { x.toDp() }, y = 33.dp).size(with(d) { w.toDp() }, 4.dp)) {
            val mid = size.height / 2
            drawLine(Brush.horizontalGradient(listOf(RC.Gold4.copy(alpha = 0f), RC.Gold2, RC.Gold1, RC.Gold2, RC.Gold4.copy(alpha = 0f))), Offset(4.dp.toPx(), mid), Offset(size.width - 4.dp.toPx(), mid), 2.dp.toPx(), StrokeCap.Round)
        }
    }
}

/** The client's square checkbox */
@Composable
fun LolCheck(checked: Boolean, label: String, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, note: String? = null, enabled: Boolean = true) {
    val k by animateFloatAsState(if (checked) 1f else 0f, tween(180), label = "ck")
    Row(
        modifier.fillMaxWidth()
            .clickable(remember { MutableInteractionSource() }, null, enabled = enabled) { LolFx.play(LolFx.S.Check); onChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Canvas(Modifier.padding(top = 1.dp).size(16.dp)) {
            val s = size.minDimension
            drawRect(Brush.verticalGradient(listOf(Color(0xFF1E2328), RC.Bg)))
            drawRect(if (enabled) Brush.verticalGradient(listOf(RC.Gold2, RC.Gold4)) else Brush.verticalGradient(listOf(RC.Grey3, RC.Grey3)), style = Stroke(1.dp.toPx()))
            if (k > 0f) {
                val p = Path().apply { moveTo(s * 0.2f, s * 0.52f); lineTo(s * 0.42f, s * 0.74f); lineTo(s * 0.84f, s * 0.22f) }
                drawPath(p, RC.Gold1.copy(alpha = k), style = Stroke(2.dp.toPx(), cap = StrokeCap.Square))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = body(14.sp, if (enabled) RC.Gold1 else RC.Grey2, androidx.compose.ui.text.font.FontWeight.SemiBold))
            if (note != null) Text(note, style = body(12.sp, if (enabled) RC.Gold3 else RC.Grey3), modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/** The client's diamond selection mark (game mode list) */
@Composable
fun DiamondMark(selected: Boolean, modifier: Modifier = Modifier.size(14.dp)) {
    val k by animateFloatAsState(if (selected) 1f else 0f, tween(200), label = "dm")
    Canvas(modifier) {
        val c = center; val r = size.minDimension / 2 - 1.dp.toPx()
        val p = Path().apply { moveTo(c.x, c.y - r); lineTo(c.x + r, c.y); lineTo(c.x, c.y + r); lineTo(c.x - r, c.y); close() }
        drawPath(p, lerpC(RC.Gold4, RC.Gold2, k), style = Stroke(1.5.dp.toPx()))
        if (k > 0f) {
            val r2 = r * 0.5f * k
            val p2 = Path().apply { moveTo(c.x, c.y - r2); lineTo(c.x + r2, c.y); lineTo(c.x, c.y + r2); lineTo(c.x - r2, c.y); close() }
            drawPath(p2, RC.Gold1)
        }
    }
}

/** The client's "CONFIRM" bar: round X on the left, arrow-tipped turquoise button on the right */
@Composable
fun ConfirmBar(text: String, onConfirm: () -> Unit, modifier: Modifier = Modifier, onCancel: (() -> Unit)? = null, enabled: Boolean = true, sfx: LolFx.S = LolFx.S.FindMatch) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val t by frameTime()
    Row(modifier.height(52.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onCancel != null) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).drawBehind {
                    drawCircle(Brush.verticalGradient(listOf(Color(0xFF1E2328), RC.Bg)))
                    drawCircle(Brush.verticalGradient(listOf(RC.Gold2, RC.Gold4)), size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
                }.clickable { LolFx.play(LolFx.S.Close); onCancel() },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.size(12.dp)) {
                    drawLine(RC.Gold1, Offset.Zero, Offset(size.width, size.height), 2.dp.toPx())
                    drawLine(RC.Gold1, Offset(size.width, 0f), Offset(0f, size.height), 2.dp.toPx())
                }
            }
            Spacer(Modifier.width(6.dp))
        }
        Box(
            Modifier.weight(1f).height(42.dp).drawWithContent {
                val tip = 16.dp.toPx()
                val b = 2.dp.toPx()
                val outer = Path().apply { moveTo(0f, 0f); lineTo(size.width - tip, 0f); lineTo(size.width, size.height / 2); lineTo(size.width - tip, size.height); lineTo(0f, size.height); close() }
                val inner = Path().apply { moveTo(b, b); lineTo(size.width - tip - b * 0.4f, b); lineTo(size.width - b * 1.6f, size.height / 2); lineTo(size.width - tip - b * 0.4f, size.height - b); lineTo(b, size.height - b); close() }
                if (enabled) {
                    glowPath(outer, Color(0xFF0AC8B9).copy(alpha = 0.18f + 0.14f * (0.5f + 0.5f * sin(t * 2.2f))), 3.dp.toPx(), 12.dp.toPx())
                    drawPath(outer, Brush.verticalGradient(listOf(Color(0xFFCDFAFA), Color(0xFF0AC8B9), Color(0xFF005A82))))
                    drawPath(inner, Brush.verticalGradient(listOf(if (pressed) Color(0xFF13404A) else Color(0xFF0B2C35), Color(0xFF06141C))))
                } else {
                    drawPath(outer, RC.Grey3)
                    drawPath(inner, Brush.verticalGradient(listOf(Color(0xFF1E2328), RC.Bg)))
                }
                drawContent()
            }.clickable(src, null, enabled = enabled) { LolFx.play(sfx); onConfirm() },
            contentAlignment = Alignment.Center,
        ) {
            Text(text, style = display(15.sp, color = if (enabled) RC.Blue1 else RC.Grey2, spacing = 1.5.sp), maxLines = 1, textAlign = TextAlign.Center)
        }
    }
}

/** Section heading: Beaufort, light gold, like the client settings */
@Composable
fun LolHeading(text: String, modifier: Modifier = Modifier, color: Color = RC.Gold1, size: TextUnit = 14.sp) {
    Text(text, style = display(size, color = color, spacing = 1.2.sp), modifier = modifier)
}

/** Thin horizontal divider (the client's #1E2328 line, slightly gold in the middle) */
@Composable
fun LolRule(modifier: Modifier = Modifier.fillMaxWidth()) {
    Canvas(modifier.height(1.dp)) {
        drawRect(Brush.horizontalGradient(listOf(LolLine, RC.Gold5, LolLine)))
    }
}

/** Profile icon with the level percentage drawn as a ring */
@Composable
fun XpIcon(iconId: Int, level: Int, pct: Float, size: Dp, modifier: Modifier = Modifier) {
    val p by animateFloatAsState(pct.coerceIn(0f, 1f), tween(900, easing = FastOutSlowInEasing), label = "xp")
    Box(modifier.size(size + 10.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size + 8.dp)) {
            val st = 2.5.dp.toPx()
            val r = this.size.minDimension / 2 - st / 2
            drawCircle(Brush.verticalGradient(listOf(RC.Gold3, RC.Gold4)), r + st / 2 - 0.5.dp.toPx(), style = Stroke(1.dp.toPx()))
            drawCircle(Color(0xFF1E2328), r - 1.dp.toPx(), style = Stroke(st))
            drawArc(Brush.sweepGradient(listOf(Color(0xFF0AC8B9), Color(0xFFCDFAFA), Color(0xFF0AC8B9))), -90f, 360f * p, false,
                topLeft = Offset(st / 2 + 1.dp.toPx(), st / 2 + 1.dp.toPx()), size = Size(this.size.width - st - 2.dp.toPx(), this.size.height - st - 2.dp.toPx()), style = Stroke(st))
        }
        ProfileIcon(iconId, size - 2.dp, ring = Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent)))
        if (level > 0) Box(
            Modifier.align(Alignment.BottomCenter).offset(y = 2.dp)
                .background(Brush.verticalGradient(listOf(Color(0xFF1E2328), RC.Bg)))
                .drawBehind { drawRect(Brush.verticalGradient(listOf(RC.Gold3, RC.Gold4)), style = Stroke(1.dp.toPx())) }
                .padding(horizontal = 5.dp),
        ) { Text("$level", style = display(9.sp, color = RC.Grey1, spacing = 0.5.sp)) }
    }
}

/** Loading indicator: the client's spinning gold arc */
@Composable
fun LolSpinner(modifier: Modifier = Modifier.size(34.dp)) {
    val t by frameTime()
    Canvas(modifier) {
        val st = 2.dp.toPx()
        drawCircle(RC.Gold5, size.minDimension / 2 - st, style = Stroke(st))
        drawArc(Brush.sweepGradient(listOf(Color.Transparent, RC.Gold2, RC.Gold1)), t * 300f, 110f, false,
            topLeft = Offset(st, st), size = Size(size.width - st * 2, size.height - st * 2), style = Stroke(st, cap = StrokeCap.Round))
    }
}

/** Empty/waiting state text */
@Composable
fun EmptyNote(text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(text, style = body(13.sp, RC.Grey1), textAlign = TextAlign.Center)
    }
}
