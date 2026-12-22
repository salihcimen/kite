package io.github.salihcimen.kite.ui.components

import io.github.salihcimen.kite.data.t
import io.github.salihcimen.kite.data.up
import android.graphics.BlurMaskFilter
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableIntStateOf
import io.github.salihcimen.kite.data.Remote
import io.github.salihcimen.kite.ui.theme.RC
import io.github.salihcimen.kite.ui.theme.display
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// ------------------------------------------------------------------ time

/** Per-frame seconds counter. Read only inside drawing, it only triggers a redraw. */
@Composable
fun frameTime(): State<Float> = produceState(0f) {
    var start = -1L
    while (true) {
        androidx.compose.runtime.withFrameNanos { n ->
            if (start < 0) start = n
            value = (n - start) / 1_000_000_000f
        }
    }
}

@Composable
fun nowMillis(): State<Long> = produceState(android.os.SystemClock.elapsedRealtime()) {
    while (true) androidx.compose.runtime.withFrameMillis { value = android.os.SystemClock.elapsedRealtime() }
}

// ------------------------------------------------------------------ glow drawing

// Drawing happens on the main thread: Paint and blur filters are not recreated every frame
private val glowPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
private val blurCache = HashMap<Int, BlurMaskFilter>()

private fun preparePaint(color: Color, blur: Float, stroke: Float?, round: Boolean = false): android.graphics.Paint {
    val key = (blur.coerceAtLeast(0.5f) * 2).toInt()
    return glowPaint.apply {
        reset()
        isAntiAlias = true
        style = if (stroke != null) android.graphics.Paint.Style.STROKE else android.graphics.Paint.Style.FILL
        if (stroke != null) strokeWidth = stroke
        strokeCap = if (round) android.graphics.Paint.Cap.ROUND else android.graphics.Paint.Cap.BUTT
        this.color = color.toArgb()
        maskFilter = blurCache.getOrPut(key) { BlurMaskFilter(key / 2f, BlurMaskFilter.Blur.NORMAL) }
    }
}

fun DrawScope.glowPath(path: Path, color: Color, width: Float, blur: Float) {
    drawIntoCanvas { c -> c.nativeCanvas.drawPath(path.asAndroidPathCompat(), preparePaint(color, blur, width)) }
}

fun DrawScope.glowArc(color: Color, rect: Rect, start: Float, sweep: Float, width: Float, blur: Float) {
    drawIntoCanvas { c -> c.nativeCanvas.drawArc(rect.left, rect.top, rect.right, rect.bottom, start, sweep, false, preparePaint(color, blur, width, true)) }
}

fun DrawScope.glowCircle(color: Color, center: Offset, radius: Float, blur: Float) {
    drawIntoCanvas { c -> c.nativeCanvas.drawCircle(center.x, center.y, radius, preparePaint(color, blur, null)) }
}

private fun Path.asAndroidPathCompat(): android.graphics.Path = this.asAndroidPath()

// ------------------------------------------------------------------ shapes

/** Rectangle with cut corners */
class BevelShape(private val cut: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(bevelPath(size, with(density) { cut.toPx() }))
}

fun bevelPath(size: Size, c: Float, inset: Float = 0f): Path = Path().apply {
    val l = inset; val t = inset; val r = size.width - inset; val b = size.height - inset
    val cc = (c - inset * 0.4f).coerceAtLeast(0f)
    moveTo(l + cc, t); lineTo(r - cc, t); lineTo(r, t + cc); lineTo(r, b - cc)
    lineTo(r - cc, b); lineTo(l + cc, b); lineTo(l, b - cc); lineTo(l, t + cc); close()
}

/** Hexagonal button shape with pointed ends */
fun hexPath(size: Size, point: Float, inset: Float = 0f): Path = Path().apply {
    val l = inset; val t = inset; val r = size.width - inset; val b = size.height - inset
    val p = point - inset * 0.5f
    val my = size.height / 2
    moveTo(l + p, t); lineTo(r - p, t); lineTo(r, my); lineTo(r - p, b); lineTo(l + p, b); lineTo(l, my); close()
}

class HexShape(private val point: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(hexPath(size, with(density) { point.toPx() }))
}

// ------------------------------------------------------------------ panel frame

fun Modifier.goldFrame(
    cut: Dp = 0.dp,
    bg: Brush? = Brush.verticalGradient(listOf(RC.Panel.copy(alpha = 0.92f), RC.Bg.copy(alpha = 0.92f))),
    border: Brush = RC.goldBorder,
    width: Dp = 1.dp,
    glow: Color? = null,
): Modifier = this.drawBehind {
    val c = cut.toPx()
    val path = bevelPath(size, c)
    if (glow != null) glowPath(path, glow, 3.dp.toPx(), 10.dp.toPx())
    if (bg != null) drawPath(path, bg)
    drawPath(path, border, style = Stroke(width.toPx()))
}

// ------------------------------------------------------------------ buttons

enum class BtnStyle { Gold, Teal, Red, Ghost }

@Composable
fun HexButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: BtnStyle = BtnStyle.Gold,
    height: Dp = 54.dp,
    textSize: TextUnit = 17.sp,
    pulse: Boolean = false,
    pointed: Boolean = true,
    sfx: io.github.salihcimen.kite.data.LolFx.S? = if (style == BtnStyle.Teal) io.github.salihcimen.kite.data.LolFx.S.Play else io.github.salihcimen.kite.data.LolFx.S.Gold,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && enabled) 0.965f else 1f, spring(stiffness = 900f), label = "s")
    val t by frameTime()
    val (fillTop, fillBot, b1, b2, glowC, txt) = when {
        !enabled -> Palette6(RC.Bg2, RC.Bg, RC.Grey3, RC.Grey3, Color.Transparent, RC.Grey2)
        style == BtnStyle.Teal -> Palette6(Color(0xFF0B3A46), Color(0xFF06141F), RC.Blue1, RC.Blue3, RC.Blue2, RC.Blue1)
        style == BtnStyle.Red -> Palette6(Color(0xFF4A0E18), Color(0xFF16050A), RC.Red1, RC.Red3, RC.Red, Color(0xFFFFE3E7))
        style == BtnStyle.Ghost -> Palette6(Color(0x00000000), Color(0x00000000), RC.Gold4, RC.Gold5, Color.Transparent, RC.Gold2)
        else -> Palette6(Color(0xFF1E2328), Color(0xFF0A1428), RC.Gold1, RC.Gold4, RC.Gold2, RC.Gold1)
    }
    Box(
        modifier
            .height(height)
            .scale(scale)
            .drawWithContent {
                val pt = if (pointed) size.height * 0.36f else 6.dp.toPx()
                val path = if (pointed) hexPath(size, pt) else bevelPath(size, pt)
                val inner = if (pointed) hexPath(size, pt, 4.dp.toPx()) else bevelPath(size, pt, 4.dp.toPx())
                if (enabled && glowC.alpha > 0f) {
                    val k = if (pulse) 0.45f + 0.4f * (0.5f + 0.5f * sin(t * 3.2f)) else 0.28f
                    glowPath(path, glowC.copy(alpha = k), 4.dp.toPx(), 14.dp.toPx())
                }
                drawPath(path, Brush.verticalGradient(listOf(if (pressed) fillTop.copy(alpha = 1f).lighten(0.08f) else fillTop, fillBot)))
                if (enabled && pulse) {
                    // light sweep
                    val w = size.width
                    val x = ((t * 0.45f) % 1.6f - 0.3f) * w
                    clipPath(path) {
                        drawRect(
                            Brush.linearGradient(
                                listOf(Color.Transparent, glowC.copy(alpha = 0.22f), Color.Transparent),
                                start = Offset(x - w * 0.18f, 0f), end = Offset(x + w * 0.18f, size.height),
                            ),
                        )
                    }
                }
                drawPath(path, Brush.verticalGradient(listOf(b1, b2)), style = Stroke(2.dp.toPx()))
                drawPath(inner, b2.copy(alpha = 0.55f), style = Stroke(1.dp.toPx()))
                drawContent()
            }
            .clickable(interactionSource = src, indication = null, enabled = enabled) { sfx?.let { io.github.salihcimen.kite.data.LolFx.play(it) }; onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = display(textSize, color = txt, spacing = 2.sp), textAlign = TextAlign.Center, maxLines = 1)
    }
}

private data class Palette6(val a: Color, val b: Color, val c: Color, val d: Color, val e: Color, val f: Color)

fun Color.lighten(f: Float) = Color(
    red = (red + (1 - red) * f).coerceIn(0f, 1f), green = (green + (1 - green) * f).coerceIn(0f, 1f),
    blue = (blue + (1 - blue) * f).coerceIn(0f, 1f), alpha = alpha,
)

/** Small, angular secondary button */
@Composable
fun FrameButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, color: Color = RC.Gold2, sfx: io.github.salihcimen.kite.data.LolFx.S? = io.github.salihcimen.kite.data.LolFx.S.Click) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    Box(
        modifier
            .height(38.dp)
            .goldFrame(
                cut = 4.dp,
                bg = Brush.verticalGradient(listOf(if (pressed) RC.PanelHi else RC.Bg2, RC.Bg)),
                border = if (enabled) Brush.verticalGradient(listOf(color, color.copy(alpha = 0.5f))) else Brush.verticalGradient(listOf(RC.Grey3, RC.Grey3)),
            )
            .clickable(src, null, enabled = enabled) { sfx?.let { io.github.salihcimen.kite.data.LolFx.play(it) }; onClick() }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = display(12.sp, color = if (enabled) color.lighten(0.3f) else RC.Grey2, spacing = 1.5.sp), maxLines = 1)
    }
}

// ------------------------------------------------------------------ switch

@Composable
fun GoldSwitch(checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val x by animateFloatAsState(if (checked) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "sw")
    Canvas(
        modifier
            .size(52.dp, 28.dp)
            .clickable(remember { MutableInteractionSource() }, null) { io.github.salihcimen.kite.data.LolFx.play(io.github.salihcimen.kite.data.LolFx.S.Check); onChange(!checked) },
    ) {
        val h = size.height
        val track = bevelPath(size, h * 0.3f)
        drawPath(track, Brush.horizontalGradient(listOf(lerpC(RC.Bg2, RC.Blue5, x), lerpC(RC.Bg, Color(0xFF0B4A55), x))))
        drawPath(track, lerpC(RC.Gold5, RC.Gold2, x), style = Stroke(1.5.dp.toPx()))
        val r = h * 0.32f
        val cx = h / 2 + (size.width - h) * x
        if (x > 0.5f) glowCircle(RC.Blue2.copy(alpha = 0.6f * x), Offset(cx, h / 2), r * 1.3f, 8.dp.toPx())
        val diamond = Path().apply {
            moveTo(cx, h / 2 - r); lineTo(cx + r, h / 2); lineTo(cx, h / 2 + r); lineTo(cx - r, h / 2); close()
        }
        drawPath(diamond, Brush.verticalGradient(listOf(RC.Gold1, lerpC(RC.Gold4, RC.Blue2, x))))
    }
}

fun lerpC(a: Color, b: Color, t: Float) = androidx.compose.ui.graphics.lerp(a, b, t.coerceIn(0f, 1f))

// ------------------------------------------------------------------ background

/** Gold sparks drifting up */
@Composable
fun Particles(modifier: Modifier = Modifier, count: Int = 38, color: Color = RC.Gold2, speed: Float = 1f) {
    val seeds = remember { List(count) { FloatArray(5) { Random.nextFloat() } } }
    val t by frameTime()
    Canvas(modifier) {
        for (s in seeds) {
            val sp = (0.02f + s[1] * 0.05f) * speed
            val prog = ((t * sp + s[2]) % 1f)
            val y = size.height * (1.05f - prog * 1.1f)
            val x = size.width * s[0] + sin(t * (0.3f + s[3]) + s[4] * 6f) * 18.dp.toPx()
            val tw = 0.35f + 0.65f * (0.5f + 0.5f * sin(t * (1.5f + s[3] * 2f) + s[4] * 10f))
            val fade = sin((prog * PI).toFloat())
            val a = (0.55f * tw * fade).coerceIn(0f, 1f)
            val r = (0.8f + s[3] * 1.8f).dp.toPx()
            drawCircle(color.copy(alpha = a * 0.25f), r * 3.2f, Offset(x, y))
            drawCircle(color.copy(alpha = a), r, Offset(x, y))
        }
    }
}

/** Ornamental rings slowly turning in the background */
@Composable
fun OrnamentRings(modifier: Modifier = Modifier, color: Color = RC.Gold4, accent: Color = RC.Blue3) {
    val t by frameTime()
    Canvas(modifier) {
        val c = center
        val base = size.minDimension / 2
        // thin outer ring
        drawCircle(color.copy(alpha = 0.35f), base * 0.98f, c, style = Stroke(1.dp.toPx()))
        // dashed turning ring
        val r2 = base * 0.88f
        val segs = 48
        for (i in 0 until segs) {
            val a = (i * 360f / segs + t * 6f) * (PI / 180).toFloat()
            val p1 = Offset(c.x + cos(a) * r2, c.y + sin(a) * r2)
            val p2 = Offset(c.x + cos(a) * (r2 - 6.dp.toPx()), c.y + sin(a) * (r2 - 6.dp.toPx()))
            drawLine(color.copy(alpha = if (i % 4 == 0) 0.7f else 0.25f), p1, p2, 1.dp.toPx())
        }
        // arcs turning the other way
        val r3 = base * 0.76f
        val rect = Rect(c.x - r3, c.y - r3, c.x + r3, c.y + r3)
        for (k in 0 until 3) {
            val st = -t * 10f + k * 120f
            drawArc(color.copy(alpha = 0.55f), st, 70f, false, rect.topLeft, rect.size, style = Stroke(1.5.dp.toPx()))
        }
        glowArc(accent.copy(alpha = 0.55f), rect, t * 22f, 40f, 2.dp.toPx(), 6.dp.toPx())
        drawArc(accent, t * 22f, 40f, false, rect.topLeft, rect.size, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** Champion splash background: soft crossfade + slow zoom */
@Composable
fun SplashBackdrop(championId: Int, modifier: Modifier = Modifier, skinId: Int = 0, dim: Float = 0.55f, tint: Color = RC.Bg, blur: Dp = 0.dp) {
    val inf = rememberInfiniteTransition(label = "kb")
    val z by inf.animateFloat(1.04f, 1.14f, infiniteRepeatable(tween(22000, easing = LinearEasing), RepeatMode.Reverse), label = "z")
    Box(modifier) {
        Crossfade(targetState = Remote.championSplash(championId, skinId), animationSpec = tween(700), label = "splash") { url ->
            if (url != null) {
                AsyncImage(
                    model = url, contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { scaleX = z; scaleY = z }
                        .then(if (blur > 0.dp) Modifier.blurCompat(blur) else Modifier),
                )
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(tint.copy(alpha = dim * 0.7f), tint.copy(alpha = dim), tint.copy(alpha = 0.97f)))),
        )
    }
}

fun Modifier.blurCompat(r: Dp) = if (android.os.Build.VERSION.SDK_INT >= 31) this.then(Modifier.blurModifier(r)) else this
private fun Modifier.blurModifier(r: Dp) = this.blur(r)

// ------------------------------------------------------------------ champion images

val GrayFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

@Composable
fun ChampIcon(id: Int, modifier: Modifier = Modifier, gray: Boolean = false, alpha: Float = 1f, shape: Shape = RectangleShape, zoom: Float = 1.12f) {
    Box(modifier.clip(shape).background(RC.Bg2)) {
        if (id > 0) {
            RetryImage(
                url = Remote.championIcon(id), contentScale = ContentScale.Crop,
                colorFilter = if (gray) GrayFilter else null, alpha = alpha,
                modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = zoom; scaleY = zoom },
            )
        }
    }
}

/** Image that retries a few times on error (the bridge can be slow on the first request) */
@Composable
fun RetryImage(
    url: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    colorFilter: androidx.compose.ui.graphics.ColorFilter? = null,
    alpha: Float = 1f,
    contentDescription: String? = null,
) {
    var attempt by remember(url) { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    AsyncImage(
        model = if (url == null || attempt == 0) url else "$url?r=$attempt",
        contentDescription = contentDescription, contentScale = contentScale, colorFilter = colorFilter, alpha = alpha, modifier = modifier,
        onError = { if (attempt < 4) scope.launch { kotlinx.coroutines.delay(700L * (attempt + 1)); attempt++ } },
    )
}

/** Round portrait with a gold ring */
@Composable
fun Portrait(
    id: Int,
    size: Dp,
    modifier: Modifier = Modifier,
    ring: Brush = RC.goldBorder,
    ringWidth: Dp = 1.5.dp,
    gray: Boolean = false,
    alpha: Float = 1f,
    glow: Color? = null,
    empty: @Composable BoxScope.() -> Unit = {},
) {
    val t by frameTime()
    Box(
        modifier
            .size(size)
            .drawWithContent {
                if (glow != null) {
                    val k = 0.5f + 0.5f * sin(t * 4f)
                    glowCircle(glow.copy(alpha = 0.35f + 0.45f * k), center, this.size.minDimension / 2 + 1.dp.toPx(), 7.dp.toPx())
                }
                drawContent()
                drawCircle(ring, this.size.minDimension / 2 - ringWidth.toPx() / 2, style = Stroke(ringWidth.toPx()))
            },
        contentAlignment = Alignment.Center,
    ) {
        if (id > 0) ChampIcon(id, Modifier.fillMaxSize().padding(ringWidth), gray = gray, alpha = alpha, shape = CircleShape, zoom = 1.18f)
        else Box(Modifier.fillMaxSize().padding(ringWidth).clip(CircleShape).background(Brush.radialGradient(listOf(RC.Bg2, RC.Bg))), contentAlignment = Alignment.Center, content = empty)
    }
}

@Composable
fun ProfileIcon(iconId: Int, size: Dp, modifier: Modifier = Modifier, ring: Brush = RC.goldBorderBright) {
    Box(modifier.size(size).drawWithContent {
        drawContent()
        drawCircle(ring, this.size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
    }) {
        AsyncImage(
            model = Remote.profileIcon(iconId), contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().padding(2.dp).clip(CircleShape).background(RC.Bg2),
        )
    }
}

// ------------------------------------------------------------------ roles

val POSITIONS = listOf("TOP", "JUNGLE", "MIDDLE", "BOTTOM", "UTILITY")

@Composable
fun PositionChip(pos: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp, 26.dp)
            .goldFrame(cut = 3.dp, bg = Brush.verticalGradient(if (on) listOf(RC.Blue5, RC.Bg) else listOf(RC.Bg2.copy(alpha = 0.8f), RC.Bg.copy(alpha = 0.8f))),
                border = if (on) Brush.verticalGradient(listOf(RC.Blue1, RC.Blue3)) else Brush.verticalGradient(listOf(RC.Gold5, RC.Gold5)))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { RoleIcon(pos.lowercase(), Modifier.size(18.dp), if (on) RC.Blue1 else RC.Gold3) }
}


@Composable
fun RoleIcon(position: String, modifier: Modifier = Modifier.size(16.dp), color: Color = RC.Gold2) {
    val shapes = remember(position) { PositionPaths.of(position) }
    Canvas(modifier) {
        val k = size.minDimension / 34f
        scale(k, k, pivot = Offset.Zero) {
            if (shapes == null) {
                // fill: four small squares like in the client
                val faint = color.copy(alpha = 0.5f)
                drawRect(color, Offset(6f, 6f), Size(9f, 9f)); drawRect(faint, Offset(19f, 6f), Size(9f, 9f))
                drawRect(faint, Offset(6f, 19f), Size(9f, 9f)); drawRect(color, Offset(19f, 19f), Size(9f, 9f))
            } else {
                shapes.second?.let { drawPath(it, color.copy(alpha = color.alpha * 0.45f)) }
                drawPath(shapes.first, color)
            }
        }
    }
}

/** The client's official role icons (rcp-fe-lol-static-assets/svg/position-*.svg), 34x34 view box */
object PositionPaths {
    private fun p(d: String): Path = androidx.compose.ui.graphics.vector.PathParser().parsePathString(d).toPath().apply { fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd }
    private fun poly(pts: String): String {
        val n = pts.trim().split(Regex("\\s+")).map { it.toFloat() }
        return buildString { for (i in n.indices step 2) append(if (i == 0) "M" else "L").append(n[i]).append(',').append(n[i + 1]).append(' '); append('Z') }
    }
    private val cache = HashMap<String, Pair<Path, Path?>?>()
    fun of(pos: String): Pair<Path, Path?>? = cache.getOrPut(pos.lowercase()) {
        when (pos.lowercase()) {
            "top" -> p(poly("4 4 4.003 28.045 9 23 9 9 23 9 28.045 4.003 4 4")) to p("M21,14H14v7h7V14Zm5-3V26L11.014,26l-4,4H30V7.016Z")
            "jungle" -> p("M25,3c-2.128,3.3-5.147,6.851-6.966,11.469A42.373,42.373,0,0,1,20,20a27.7,27.7,0,0,1,1-3C21,12.023,22.856,8.277,25,3ZM13,20c-1.488-4.487-4.76-6.966-9-9,3.868,3.136,4.422,7.52,5,12l3.743,3.312C14.215,27.917,16.527,30.451,17,31c4.555-9.445-3.366-20.8-8-28C11.670,9.573,13.717,13.342,13,20Zm8,5a15.271,15.271,0,0,1,0,2l4-4c0.578-4.480,1.132-8.864,5-12C24.712,13.537,22.134,18.854,21,25Z") to null
            "middle", "mid" -> p(poly("25 4 4 25 4 30 9 30 30 9 30 4 25 4")) to p("M30,12.968l-4.008,4L26,26H17l-4,4H30ZM16.979,8L21,4H4V20.977L8,17,8,8h8.981Z")
            "bottom" -> p(poly("29.997 5.955 25 11 25 25 11 25 5.955 29.997 30 30 29.997 5.955")) to p("M13,20h7V13H13v7ZM4,4V26.984l3.955-4L8,8,22.986,8l4-4H4Z")
            "utility", "support" -> p("M26,13c3.535,0,8-4,8-4H23l-3,3,2,7,5-2-3-4h2ZM22,5L20.827,3H13.062L12,5l5,6Zm-5,9-1-1L13,28l4,3,4-3L18,13ZM11,9H0s4.465,4,8,4h2L7,17l5,2,2-7Z") to null
            else -> null
        }
    }
}

// ------------------------------------------------------------------ small pieces

@Composable
fun DotsText(text: String, style: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier) {
    val t by frameTime()
    val n = ((t * 2.5f).toInt() % 4)
    Row(modifier) {
        Text(text, style = style, maxLines = 1, softWrap = false)
        Text(".".repeat(n).padEnd(3, ' '), style = style, maxLines = 1, softWrap = false)
    }
}

/** Time bar shrinking from the middle to both sides */
@Composable
fun TimerBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.height(6.dp)) {
        val y = size.height / 2
        val half = size.width / 2
        drawLine(RC.Line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        val f = fraction.coerceIn(0f, 1f)
        val l = Offset(half - half * f, y)
        val r = Offset(half + half * f, y)
        val path = Path().apply { moveTo(l.x, l.y); lineTo(r.x, r.y) }
        glowPath(path, color.copy(alpha = 0.8f), 3.dp.toPx(), 5.dp.toPx())
        drawLine(Brush.horizontalGradient(listOf(color.copy(alpha = 0.6f), color.lighten(0.4f), color.copy(alpha = 0.6f)), l.x, r.x), l, r, 2.dp.toPx())
    }
}

/** Ornament line on both sides of a heading */
@Composable
fun Divider(modifier: Modifier = Modifier, color: Color = RC.Gold4) {
    Canvas(modifier.height(8.dp)) {
        val y = size.height / 2
        drawLine(Brush.horizontalGradient(listOf(Color.Transparent, color, Color.Transparent)), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        val c = size.width / 2
        val d = 3.5.dp.toPx()
        drawPath(Path().apply { moveTo(c, y - d); lineTo(c + d, y); lineTo(c, y + d); lineTo(c - d, y); close() }, color)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, color: Color = RC.Gold2) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = display(11.sp, color = color, spacing = 2.sp))
        Spacer(Modifier.width(10.dp))
        Canvas(Modifier.weight(1f).height(1.dp)) {
            drawLine(Brush.horizontalGradient(listOf(color.copy(alpha = 0.6f), Color.Transparent)), Offset.Zero, Offset(size.width, 0f), 1.dp.toPx())
        }
    }
}

fun fmtTime(sec: Int): String = "%d:%02d".format(sec.coerceAtLeast(0) / 60, sec.coerceAtLeast(0) % 60)

val EaseOutBack = androidx.compose.animation.core.CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)
val EaseOut = FastOutSlowInEasing
