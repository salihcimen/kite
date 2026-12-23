package io.github.salihcimen.kite

import io.github.salihcimen.kite.data.t
import io.github.salihcimen.kite.data.up
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import io.github.salihcimen.kite.data.ConnStatus
import io.github.salihcimen.kite.data.Remote
import io.github.salihcimen.kite.ui.components.goldFrame
import io.github.salihcimen.kite.ui.screens.ChampSelectScreen
import io.github.salihcimen.kite.ui.screens.ConnectScreen
import io.github.salihcimen.kite.ui.screens.HomeScreen
import io.github.salihcimen.kite.ui.screens.ReadyCheckScreen
import io.github.salihcimen.kite.ui.theme.RC
import io.github.salihcimen.kite.ui.theme.RiftTheme
import io.github.salihcimen.kite.ui.theme.body
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)

        if (!handlePairing(intent)) Remote.resume()
        setContent { RiftTheme { Root(this) } }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handlePairing(intent)
    }

    /** opened through a kite://pair?d=... link: pair */
    private fun handlePairing(intent: android.content.Intent?): Boolean {
        val data = intent?.data?.toString() ?: return false
        val p = io.github.salihcimen.kite.data.Pairing.parse(data) ?: return false
        Remote.disconnect()
        Remote.connectPairing(p)
        return true
    }

    /** When a match is found, show over the lock screen and wake the screen */
    fun setWakeForMatch(on: Boolean) {
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(on); setTurnScreenOn(on) }
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}

private enum class Screen { Intro, Connect, Home, ChampSelect }

@Composable
private fun Root(act: MainActivity) {
    val conn by Remote.conn.collectAsState()
    val st by Remote.state.collectAsState()
    val connected = conn.status == ConnStatus.Connected || (conn.status == ConnStatus.Reconnecting && st.lcu)
    var onboarded by remember { mutableStateOf(io.github.salihcimen.kite.data.NotifPrefs.onboarded) }
    val screen = when {
        !connected && !onboarded -> Screen.Intro
        !connected -> Screen.Connect
        st.phase == "ChampSelect" && st.session != null -> Screen.ChampSelect
        else -> Screen.Home
    }
    val rc = st.readyCheck
    val readyVisible = connected && rc != null && (rc.state == "InProgress" || rc.state == "EveryoneReady") && st.phase == "ReadyCheck"
    LaunchedEffect(readyVisible, screen) { act.setWakeForMatch(readyVisible || screen == Screen.ChampSelect) }

    Box(Modifier.fillMaxSize().background(RC.Bg)) {
        AnimatedContent(
            targetState = screen,
            transitionSpec = {
                if (targetState == Screen.ChampSelect) (fadeIn(tween(500)) + scaleIn(tween(600), initialScale = 1.08f)) togetherWith fadeOut(tween(300))
                else (fadeIn(tween(400)) + scaleIn(tween(400), initialScale = 0.96f)) togetherWith (fadeOut(tween(250)) + scaleOut(tween(250), targetScale = 1.03f))
            },
            label = "root",
        ) { s ->
            when (s) {
                Screen.Intro -> io.github.salihcimen.kite.ui.screens.OnboardingScreen { io.github.salihcimen.kite.data.NotifPrefs.onboarded = true; onboarded = true }
                Screen.Connect -> ConnectScreen()
                Screen.Home -> HomeScreen(st)
                Screen.ChampSelect -> ChampSelectScreen(st)
            }
        }
        AnimatedVisibility(readyVisible, enter = fadeIn(tween(200)), exit = fadeOut(tween(450)) + scaleOut(targetScale = 1.1f)) {
            ReadyCheckScreen(st)
        }
        if (conn.status == ConnStatus.Reconnecting && connected) {
            Text(t("Bağlantı yeniden kuruluyor…", "Reconnecting…"), style = body(12.sp, RC.Gold3),
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 4.dp).goldFrame(cut = 3.dp).padding(horizontal = 10.dp, vertical = 4.dp))
        }
        Toasts(Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun Toasts(modifier: Modifier) {
    var msg by remember { mutableStateOf<String?>(null) }
    var stamp by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { Remote.toasts.collect { msg = it; stamp++ } }
    LaunchedEffect(stamp) { if (msg != null) { delay(2600); msg = null } }
    AnimatedVisibility(msg != null, modifier.padding(bottom = 96.dp), enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
        Text(msg ?: "", style = body(13.sp, RC.Gold1), modifier = Modifier.padding(horizontal = 24.dp).goldFrame(cut = 5.dp, glow = RC.Gold5).padding(horizontal = 16.dp, vertical = 10.dp))
    }
}
