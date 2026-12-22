package io.github.salihcimen.kite.ui.screens

import io.github.salihcimen.kite.data.t
import io.github.salihcimen.kite.data.up
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.salihcimen.kite.data.ConnStatus
import io.github.salihcimen.kite.data.DiscoveredPc
import io.github.salihcimen.kite.data.Discovery
import io.github.salihcimen.kite.data.Endpoint
import io.github.salihcimen.kite.data.Remote
import io.github.salihcimen.kite.data.BRAND
import io.github.salihcimen.kite.ui.components.BtnStyle
import io.github.salihcimen.kite.ui.components.DotsText
import io.github.salihcimen.kite.ui.components.FrameButton
import io.github.salihcimen.kite.ui.components.HexButton
import io.github.salihcimen.kite.ui.components.OrnamentRings
import io.github.salihcimen.kite.ui.components.Particles
import io.github.salihcimen.kite.ui.components.SectionLabel
import io.github.salihcimen.kite.ui.components.frameTime
import io.github.salihcimen.kite.ui.components.glowCircle
import io.github.salihcimen.kite.ui.components.glowPath
import io.github.salihcimen.kite.ui.components.goldFrame
import io.github.salihcimen.kite.ui.theme.RC
import io.github.salihcimen.kite.ui.theme.body
import io.github.salihcimen.kite.ui.theme.display
import kotlinx.coroutines.launch
import kotlin.math.sin

@Composable
fun ConnectScreen() {
    val ctx = LocalContext.current
    val conn by Remote.conn.collectAsState()
    var pinFor by remember { mutableStateOf<Endpoint?>(null) }
    var manual by remember { mutableStateOf(false) }
    var lan by remember { mutableStateOf(false) }
    val saved = remember(conn) { Remote.savedEndpoint() }
    val busy = conn.status == ConnStatus.Connecting || conn.status == ConnStatus.Reconnecting

    fun scanQr() {
        com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(
            ctx,
            com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(com.google.mlkit.vision.barcode.common.Barcode.FORMAT_QR_CODE).build(),
        ).startScan()
            .addOnSuccessListener { bc ->
                val p = io.github.salihcimen.kite.data.Pairing.parse(bc.rawValue.orEmpty())
                if (p != null) Remote.connectPairing(p) else Remote.toast(t("Bu QR kodu $BRAND'e ait değil", "This QR code isn't from $BRAND"))
            }
            .addOnFailureListener { Remote.toast(t("Kamera açılamadı", "Couldn't open the camera")) }
    }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(RC.Bg2, RC.Bg)))) {
        Particles(Modifier.fillMaxSize(), count = 26)
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Spacer(Modifier.height(20.dp))
            Box(Modifier.size(190.dp), contentAlignment = Alignment.Center) {
                OrnamentRings(Modifier.fillMaxSize())
                Emblem(Modifier.size(92.dp))
            }
            Text(up(BRAND), style = display(30.sp, spacing = 4.sp))
            Spacer(Modifier.height(4.dp))
            Text(t("Bilgisayarınla eşleş", "Pair with your computer"), style = body(14.sp, RC.Grey1))
            Spacer(Modifier.height(26.dp))

            // steps
            Column(Modifier.fillMaxWidth().goldFrame(cut = 8.dp, bg = Brush.verticalGradient(listOf(RC.Panel.copy(alpha = 0.85f), RC.Bg.copy(alpha = 0.85f)))).padding(18.dp)) {
                Step(1, t("Bilgisayarında $BRAND'i aç", "Open $BRAND on your computer"), t("Masaüstü uygulaması ekranda bir QR kodu gösterir.", "The desktop app shows a QR code."))
                Spacer(Modifier.height(14.dp))
                Step(2, t("QR kodu okut", "Scan the QR code"), t("Bir kez yeter; sonra kendiliğinden bağlanır, farklı ağlarda da.", "Only once. After that it connects on its own, even on other networks."))
            }
            Spacer(Modifier.height(22.dp))

            if (busy) {
                DotsText(conn.message ?: t("${conn.endpoint?.name ?: "Bilgisayar"} bağlanıyor", "Connecting to ${conn.endpoint?.name ?: "computer"}"), body(14.sp, RC.Blue2))
                Spacer(Modifier.height(12.dp))
                FrameButton(t("VAZGEÇ", "CANCEL"), { Remote.disconnect() })
            } else {
                io.github.salihcimen.kite.ui.components.HexButton(t("QR KODU OKUT", "SCAN QR CODE"), { scanQr() }, Modifier.fillMaxWidth(), style = io.github.salihcimen.kite.ui.components.BtnStyle.Teal)
                if (saved != null) {
                    Spacer(Modifier.height(12.dp))
                    FrameButton(t("YENİDEN BAĞLAN · ${saved.name}", "RECONNECT · ${saved.name}"), { if (saved.viaRelay) Remote.resume() else Remote.connect(saved) }, Modifier.fillMaxWidth())
                }
            }
            if (conn.status == ConnStatus.AuthFailed) {
                Spacer(Modifier.height(12.dp))
                Text(t("Eşleşme kodu hatalı. Bilgisayardaki kodu tekrar gir.", "Wrong pairing code. Enter the code shown on your computer again."), style = body(13.sp, RC.Red), textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(28.dp))

            // optional: search the same network / connect with a code
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                TextLink(if (lan) t("Aramayı gizle", "Hide search") else t("Aynı Wi-Fi'de ara", "Search this Wi-Fi")) { lan = !lan }
                Text("   ◆   ", style = body(9.sp, RC.Gold4))
                TextLink(t("Kodla bağlan", "Connect with a code")) { manual = true }
            }
            AnimatedVisibility(lan, enter = fadeIn() + androidx.compose.animation.expandVertically(), exit = fadeOut() + androidx.compose.animation.shrinkVertically()) {
                val pcs by remember { Discovery.scan(ctx) }.collectAsState(initial = emptyList())
                Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                    if (pcs.isEmpty()) Scanning()
                    pcs.forEach { pc ->
                        PcCard(pc.name, "${pc.host}:${pc.port}", if (pc.lcu) t("İstemci açık", "Client open") else t("İstemci kapalı", "Client closed"), pc.lcu) {
                            val ep = if (saved != null && saved.host == pc.host && saved.port == pc.port) saved else null
                            if (ep != null && ep.pin.isNotBlank()) Remote.connect(ep) else pinFor = Endpoint(pc.host, pc.port, "", pc.name)
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
            Spacer(Modifier.height(30.dp))
        }
        }

        pinFor?.let { ep -> PinDialog(ep, onDismiss = { pinFor = null }) }
        if (manual) ManualDialog(onDismiss = { manual = false })
    }
}

@Composable
private fun Step(n: Int, title: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(Modifier.size(28.dp).goldFrame(cut = 14.dp, bg = Brush.radialGradient(listOf(RC.Bg2, RC.Bg))), contentAlignment = Alignment.Center) {
            Text("$n", style = display(13.sp, color = RC.Gold1, spacing = 0.sp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = body(14.5.sp, RC.Gold1, androidx.compose.ui.text.font.FontWeight.SemiBold))
            Text(text, style = body(12.5.sp, RC.Grey1), modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun TextLink(text: String, onClick: () -> Unit) {
    Text(text, style = body(13.sp, RC.Gold2, androidx.compose.ui.text.font.FontWeight.SemiBold),
        modifier = Modifier.clickable { io.github.salihcimen.kite.data.LolFx.play(io.github.salihcimen.kite.data.LolFx.S.Click); onClick() }.padding(vertical = 8.dp))
}

/** App mark: the Kite logo (assets/brand/mark.svg) with a soft pulsing glow */
@Composable
fun Emblem(modifier: Modifier = Modifier) {
    val tt by frameTime()
    Canvas(modifier) {
        // mark.svg coordinates (512 box, the mark spans about x 105..407, y 70..447) -> drawing area
        val s = size.minDimension / 400f
        val ox = size.width / 2 - 256f * s
        val oy = size.height / 2 - 258f * s
        fun P(x: Float, y: Float) = Offset(ox + x * s, oy + y * s)
        fun tri(a: Offset, b: Offset, d: Offset) = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(d.x, d.y); close() }
        val k = 0.5f + 0.5f * sin(tt * 1.8f)
        glowCircle(RC.Blue2.copy(alpha = 0.16f + 0.12f * k), P(300f, 200f), 130f * s, 20.dp.toPx())
        // kite string with two bows
        val string = Path().apply {
            moveTo(P(254.98f, 350.61f).x, P(254.98f, 350.61f).y)
            cubicTo(P(252.74f, 397.65f).x, P(252.74f, 397.65f).y, P(207.94f, 388.69f).x, P(207.94f, 388.69f).y, P(185.54f, 408.85f).x, P(185.54f, 408.85f).y)
            cubicTo(P(163.14f, 429.01f).x, P(163.14f, 429.01f).y, P(134.02f, 446.93f).x, P(134.02f, 446.93f).y, P(104.9f, 440.21f).x, P(104.9f, 440.21f).y)
        }
        drawPath(string, Color(0xFFC8AA6E), style = Stroke(5.82f * s, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        val bow = Color(0xFFE2C98E)
        listOf(
            listOf(P(198.78f, 388.45f), P(196.43f, 401.41f), P(206.99f, 409.29f), P(209.35f, 396.32f)),
            listOf(P(134.9f, 429.34f), P(132.09f, 440.18f), P(140.56f, 447.52f), P(143.36f, 436.67f)),
        ).forEach { q -> drawPath(Path().apply { moveTo(q[0].x, q[0].y); q.drop(1).forEach { lineTo(it.x, it.y) }; close() }, bow) }
        // four faces; the gaps between them are the kite's spine and cross spar
        val tl = tri(P(325.73f, 70.35f), P(298.91f, 170.42f), P(198.84f, 143.61f))
        val tr = tri(P(407.1f, 199.41f), P(307.03f, 172.6f), P(333.84f, 72.53f))
        val bl = tri(P(195.12f, 151.31f), P(296.74f, 178.54f), P(252.68f, 342.96f))
        val br = tri(P(260.8f, 345.13f), P(304.85f, 180.71f), P(406.47f, 207.94f))
        drawPath(tl, Brush.linearGradient(listOf(Color(0xFFFBF4E4), Color(0xFFEAD7A9)), P(330.87f, 67.38f), P(247.79f, 161.07f)))
        drawPath(tr, Brush.linearGradient(listOf(Color(0xFFE9D29C), Color(0xFFC8AA6E)), P(330.87f, 67.38f), P(410.07f, 204.55f)))
        drawPath(bl, Brush.linearGradient(listOf(Color(0xFFC29E5E), Color(0xFF6E5222)), P(193.7f, 146.58f), P(254.98f, 350.61f)))
        drawPath(br, Brush.linearGradient(0f to Color(0xFF7DF9EE), 0.42f to Color(0xFF0AC8B9), 1f to Color(0xFF05706B), start = P(301.88f, 175.57f), end = P(254.98f, 350.61f)))
        // light on the upper-left edges
        drawLine(Color.White.copy(alpha = 0.55f), P(325.73f, 70.35f), P(198.84f, 143.61f), 2.46f * s, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(Color.White.copy(alpha = 0.28f), P(407.1f, 199.41f), P(333.84f, 72.53f), 2.46f * s, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    }
}

@Composable
private fun Scanning() {
    val inf = rememberInfiniteTransition(label = "scan")
    val p by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1800)), label = "p")
    Row(Modifier.fillMaxWidth().goldFrame(cut = 6.dp).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(34.dp)) {
            for (i in 0..2) {
                val f = (p + i / 3f) % 1f
                drawCircle(RC.Blue2.copy(alpha = (1f - f) * 0.8f), size.minDimension / 2 * f, style = Stroke(1.5.dp.toPx()))
            }
            drawCircle(RC.Blue2, 3.dp.toPx())
        }
        Spacer(Modifier.width(14.dp))
        Column {
            DotsText(t("Ağ taranıyor", "Scanning the network"), display(13.sp, color = RC.Gold1))
            Text(t("Kite açık bilgisayarlar burada görünür", "Computers running Kite show up here"), style = body(12.sp))
        }
    }
}

@Composable
private fun PcCard(name: String, addr: String, status: String, lcu: Boolean?, onClick: () -> Unit) {
    val t by frameTime()
    Row(
        Modifier.fillMaxWidth().goldFrame(cut = 6.dp).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(42.dp).background(RC.Blue5, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Computer, null, tint = RC.Gold2, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = display(15.sp, color = RC.Gold1, spacing = 1.sp))
            Text(addr, style = body(12.sp, RC.Grey2))
            if (lcu != null) Row(verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(8.dp)) {
                    val k = if (lcu) 0.6f + 0.4f * sin(t * 3f) else 1f
                    drawCircle((if (lcu) RC.Blue2 else RC.Grey2).copy(alpha = k))
                }
                Spacer(Modifier.width(6.dp))
                Text(status, style = body(12.sp, if (lcu) RC.Blue2 else RC.Grey1))
            } else Text(status, style = body(12.sp, RC.Grey1))
        }
        Icon(Icons.Default.ChevronRight, null, tint = RC.Gold4)
    }
}

@Composable
private fun DialogFrame(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.75f)).clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, onClick = onDismiss).imePadding(),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(true, enter = fadeIn() + slideInVertically { it / 6 }, exit = fadeOut()) {
            Column(
                Modifier.padding(24.dp).fillMaxWidth().goldFrame(cut = 10.dp, glow = RC.Gold4, bg = Brush.verticalGradient(listOf(RC.Panel, RC.Bg)))
                    .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) {}
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) { content() }
        }
    }
}

@Composable
private fun PinDialog(ep: Endpoint, onDismiss: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { fr.requestFocus() }
    fun submit() {
        if (pin.length < 6 || busy) return
        busy = true; err = null
        scope.launch {
            val e = ep.copy(pin = pin)
            Remote.probe(e).onSuccess { name -> Remote.connect(e.copy(name = name)); onDismiss() }
                .onFailure { err = it.message; busy = false }
        }
    }
    DialogFrame(onDismiss) {
        Text(t("EŞLEŞTİR", "PAIR"), style = display(20.sp, spacing = 3.sp))
        Spacer(Modifier.height(6.dp))
        Text(t("${ep.name} · Kite penceresindeki 6 haneli PIN", "${ep.name} · the 6-digit PIN in the Kite window"), style = body(13.sp), textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        Box(contentAlignment = Alignment.Center) {
            BasicTextField(
                value = pin, onValueChange = { v -> pin = v.filter { it.isDigit() }.take(6); if (pin.length == 6) submit() },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.focusRequester(fr).alpha(0f).size(1.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.clickable { fr.requestFocus() }) {
                repeat(6) { i ->
                    val ch = pin.getOrNull(i)
                    val active = i == pin.length
                    Box(
                        Modifier.size(40.dp, 50.dp).goldFrame(
                            cut = 4.dp,
                            border = if (active) Brush.verticalGradient(listOf(RC.Blue1, RC.Blue3)) else RC.goldBorder,
                            glow = if (active) RC.Blue3 else null,
                        ),
                        contentAlignment = Alignment.Center,
                    ) { Text(ch?.toString() ?: "", style = display(22.sp, color = RC.Gold1)) }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        err?.let { Text(it, style = body(13.sp, RC.Red)) }
        if (busy) DotsText(t("Doğrulanıyor", "Verifying"), body(13.sp, RC.Blue2))
        Spacer(Modifier.height(14.dp))
        HexButton(t("BAĞLAN", "CONNECT"), { submit() }, Modifier.fillMaxWidth(0.8f), enabled = pin.length == 6 && !busy, style = BtnStyle.Teal, height = 48.dp)
    }
}

@Composable
private fun ManualDialog(onDismiss: () -> Unit) {
    val saved = remember { Remote.savedEndpoint() }
    var host by remember { mutableStateOf(saved?.host ?: "192.168.1.") }
    var port by remember { mutableStateOf((saved?.port ?: 28770).toString()) }
    var pin by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    DialogFrame(onDismiss) {
        Text(t("ELLE BAĞLAN", "CONNECT MANUALLY"), style = display(20.sp, spacing = 3.sp))
        Spacer(Modifier.height(18.dp))
        Field(t("IP ADRESİ", "IP ADDRESS"), host, KeyboardType.Uri) { host = it.trim() }
        Spacer(Modifier.height(12.dp))
        Field("PORT", port, KeyboardType.Number) { port = it.filter(Char::isDigit).take(5) }
        Spacer(Modifier.height(12.dp))
        Field("PIN", pin, KeyboardType.NumberPassword) { pin = it.filter(Char::isDigit).take(6) }
        Spacer(Modifier.height(12.dp))
        err?.let { Text(it, style = body(13.sp, RC.Red)) }
        Spacer(Modifier.height(12.dp))
        HexButton(t("BAĞLAN", "CONNECT"), {
            busy = true; err = null
            scope.launch {
                val e = Endpoint(host, port.toIntOrNull() ?: 28770, pin)
                Remote.probe(e).onSuccess { name -> Remote.connect(e.copy(name = name)); onDismiss() }
                    .onFailure { err = it.message ?: t("Bağlanılamadı", "Couldn't connect"); busy = false }
            }
        }, Modifier.fillMaxWidth(0.8f), enabled = host.isNotBlank() && pin.length == 6 && !busy, style = BtnStyle.Teal, height = 48.dp)
    }
}

@Composable
private fun Field(label: String, value: String, type: KeyboardType, onChange: (String) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = display(10.sp, color = RC.Gold4, spacing = 2.sp))
        Spacer(Modifier.height(4.dp))
        BasicTextField(
            value, onChange, singleLine = true, textStyle = body(16.sp, RC.Gold1),
            cursorBrush = SolidColor(RC.Blue2),
            keyboardOptions = KeyboardOptions(keyboardType = type),
            modifier = Modifier.fillMaxWidth().goldFrame(cut = 4.dp).padding(horizontal = 12.dp, vertical = 12.dp),
        )
    }
}
