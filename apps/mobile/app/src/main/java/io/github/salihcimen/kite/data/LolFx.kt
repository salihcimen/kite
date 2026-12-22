package io.github.salihcimen.kite.data

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File

/**
 * The client's own sound effects and fonts. Not bundled with the app: downloaded once from the
 * user's own League install through the bridge's /fe/ path and kept on the phone.
 */
object LolFx {
    enum class S(val path: String, val vol: Float = 1f) {
        Click("lol-uikit/sfx-uikit-generic-click-small.ogg"),
        Tab("lol-uikit/sfx-nav-button-text-click.ogg"),
        Gold("lol-uikit/sfx-uikit-button-gold-click.ogg"),
        Play("lol-postgame/sfx-nav-button-play-click.ogg"),
        FindMatch("lol-parties/sfx-lobby-button-find-match-click.ogg"),
        Grid("lol-static-assets/sounds/sfx-uikit-grid-click.ogg"),
        Check("lol-uikit/sfx-uikit-checkbox-click.ogg"),
        Open("lol-navigation/sfx-soc-ui-chatwindow-open.ogg"),
        Close("lol-navigation/sfx-soc-ui-chatwindow-close.ogg"),
        Slide("lol-uikit/sfx-uikit-click-and-slide.ogg"),
        Accept("lol-static-assets/sounds/sfx-readycheck-accept-button-click.ogg"),
        LockIn("lol-champ-select/sounds/sfx-cs-lockin-button-click.ogg"),
        Thumb("lol-champ-select/sounds/sfx-cs-button-thumbnail-click.ogg"),
        Ban("lol-champ-select/sounds/sfx-cs-draft-ban-button-click.ogg"),
        YourPick("lol-champ-select/sounds/sfx-cs-draft-notif-yourpick.ogg", 0.8f),
        YourBan("lol-champ-select/sounds/sfx-cs-draft-notif-yourban.ogg", 0.8f),
        Spells("lol-champ-select/sounds/sfx-cs-spells-open.ogg"),
        Swap("lol-champ-select/sounds/sfx-cs-button-swap-click.ogg"),
        GridOpen("lol-champ-select/sounds/sfx-cs-champgrid-button-open.ogg"),
    }

    private val FONTS = listOf(
        "lol-typekit/fonts/beaufort/BeaufortForLoL-Medium.otf",
        "lol-typekit/fonts/beaufort/BeaufortForLoL-Bold.otf",
        "lol-typekit/fonts/beaufort/BeaufortForLoL-Heavy.otf",
        "lol-typekit/fonts/spiegel/Spiegel-Regular.otf",
        "lol-typekit/fonts/spiegel/Spiegel-SemiBold.otf",
        "lol-typekit/fonts/spiegel/Spiegel-Bold.otf",
    )

    /** Heading font (Beaufort); null if missing and the theme falls back */
    var display by mutableStateOf<FontFamily?>(null)
        private set
    /** Body font (Spiegel) */
    var body by mutableStateOf<FontFamily?>(null)
        private set
    var enabled by mutableStateOf(true)
        private set

    private lateinit var dir: File
    private lateinit var sp: android.content.SharedPreferences
    private var pool: SoundPool? = null
    private val ids = HashMap<S, Int>()
    private val ready = HashSet<Int>()
    private var last = 0L
    private var lastS: S? = null
    private val lock = Mutex()

    fun init(c: Context) {
        dir = File(c.filesDir, "lolfx").apply { mkdirs() }
        sp = c.getSharedPreferences("kite", Context.MODE_PRIVATE)
        enabled = sp.getBoolean("sound", true)
        pool = SoundPool.Builder().setMaxStreams(4)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .build().apply { setOnLoadCompleteListener { _, id, status -> if (status == 0) synchronized(ready) { ready += id } } }
        loadLocal()
    }

    fun toggle(on: Boolean) {
        enabled = on
        sp.edit().putBoolean("sound", on).apply()
        if (on) play(S.Check)
    }

    fun play(s: S) {
        if (!enabled) return
        val id = ids[s] ?: return
        val now = SystemClock.elapsedRealtime()
        if (now - last < 60 && lastS == s) return
        if (!synchronized(ready) { id in ready }) return
        last = now; lastS = s
        pool?.play(id, 0.55f * s.vol, 0.55f * s.vol, 1, 0, 1f)
    }

    private fun file(path: String) = File(dir, path.replace('/', '_'))

    private fun loadLocal() {
        val p = pool ?: return
        S.entries.forEach { s -> if (s !in ids) file(s.path).takeIf { it.length() > 0 }?.let { ids[s] = p.load(it.absolutePath, 1) } }
        if (display == null || body == null) runCatching {
            val f = FONTS.map { file(it) }
            if (f.take(3).all { it.length() > 0 }) display = FontFamily(
                Font(f[0], FontWeight.Medium), Font(f[0], FontWeight.Normal), Font(f[1], FontWeight.SemiBold),
                Font(f[1], FontWeight.Bold), Font(f[2], FontWeight.Black), Font(f[2], FontWeight.ExtraBold),
            )
            if (f.drop(3).all { it.length() > 0 }) body = FontFamily(
                Font(f[3], FontWeight.Normal), Font(f[3], FontWeight.Light), Font(f[4], FontWeight.Medium),
                Font(f[4], FontWeight.SemiBold), Font(f[5], FontWeight.Bold), Font(f[5], FontWeight.Black),
            )
        }
    }

    /** Download missing files from the connected bridge (once only) */
    fun sync(base: String) {
        Remote.scope.launch {
            lock.withLock {
                val need = (S.entries.map { it.path } + FONTS).filter { file(it).length() == 0L }
                if (need.isEmpty()) return@withLock
                withContext(Dispatchers.IO) {
                    need.forEach { path ->
                        runCatching {
                            Remote.http.newCall(Request.Builder().url("$base/fe/$path").build()).execute().use { r ->
                                if (!r.isSuccessful) return@use
                                val bytes = r.body?.bytes() ?: return@use
                                if (bytes.size < 64) return@use
                                val tmp = File(dir, file(path).name + ".tmp")
                                tmp.writeBytes(bytes)
                                tmp.renameTo(file(path))
                            }
                        }
                    }
                }
                withContext(Dispatchers.Main) { loadLocal() }
            }
        }
    }

    /** Bridge URL for a client UI asset (/fe/...) */
    fun fe(path: String): String? = Remote.feUrl(path)
}
