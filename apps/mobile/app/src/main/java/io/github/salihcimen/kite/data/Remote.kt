package io.github.salihcimen.kite.data

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import io.github.salihcimen.kite.service.RemoteService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

/**
 * [host] == [Relay.HOST] means the encrypted channel (QR pairing). It runs either over the local
 * network ([lan] = "ip:port") or over the internet relay ([lan] empty). Otherwise it's a plain
 * PIN connection on the local network.
 */
data class Endpoint(val host: String, val port: Int, val pin: String, val name: String = host, val lan: String = "") {
    val base get() = "http://$host:$port"
    /** Encrypted channel (local or internet) */
    val viaRelay get() = host == Relay.HOST
    /** Encrypted channel over the internet relay */
    val viaInternet get() = viaRelay && lan.isEmpty()
}

enum class ConnStatus { Idle, Connecting, Connected, Reconnecting, AuthFailed }

data class ConnState(val status: ConnStatus = ConnStatus.Idle, val endpoint: Endpoint? = null, val message: String? = null)

/** All communication with the bridge: live state over WebSocket, LCU commands over HTTP. */
object Remote {
    private const val TAG = "Remote"
    lateinit var app: Context
        private set

    val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false; isLenient = true }
    private val jsonFull = Json(json) { encodeDefaults = true }
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _conn = MutableStateFlow(ConnState())
    val conn: StateFlow<ConnState> = _conn
    private val _state = MutableStateFlow(LcuState())
    val state: StateFlow<LcuState> = _state
    private val _settings = MutableStateFlow(BridgeSettings())
    val settings: StateFlow<BridgeSettings> = _settings
    private val _toasts = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toasts: SharedFlow<String> = _toasts
    /** Result of the finished game (for the notification) */
    private val _results = MutableSharedFlow<GameRecord>(extraBufferCapacity = 4)
    val results: SharedFlow<GameRecord> = _results

    /** True from the start of a game until its result arrives, so the post-game screen never shows the previous game */
    private val _resultPending = MutableStateFlow(false)
    val resultPending: StateFlow<Boolean> = _resultPending

    @Volatile private var endpoint: Endpoint? = null
    private var socket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var wantConnected = false
    private var attempt = 0

    val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .pingInterval(10, TimeUnit.SECONDS)
            .addInterceptor(Relay.interceptor)
            .addInterceptor { chain ->
                val req = chain.request()
                val ep = endpoint
                if (ep != null && req.url.host == ep.host && req.url.port == ep.port) {
                    chain.proceed(req.newBuilder().header("X-Auth", ep.pin).build())
                } else chain.proceed(req)
            }
            .build()
    }

    fun init(context: Context) {
        app = context.applicationContext
        Prefs.init(app)
        Champions.init(app)
        LolFx.init(app)
        Prefs.pairing()?.let { Relay.use(it) }
        Prefs.endpoint()?.let { ep ->
            endpoint = ep
            _conn.value = ConnState(ConnStatus.Idle, ep)
        }
    }

    /** QR pairing: tries addresses on the same network first, then connects over the internet. */
    fun connectPairing(p: Pairing) {
        Prefs.savePairing(p)
        Relay.use(p)
        wantConnected = true
        _conn.value = ConnState(ConnStatus.Connecting, Endpoint(Relay.HOST, 80, p.pin, p.name))
        scope.launch {
            val lan = findLan(p)
            connect(lan ?: Endpoint(Relay.HOST, 80, p.pin, p.name))
        }
    }

    /** Finds the paired computer on the local network. The connection itself is encrypted (/e2e); no PIN is sent. */
    private suspend fun findLan(p: Pairing): Endpoint? = withContext(Dispatchers.IO) {
        val quick = OkHttpClient.Builder().connectTimeout(1200, TimeUnit.MILLISECONDS).readTimeout(1500, TimeUnit.MILLISECONDS).build()
        p.lan.firstNotNullOfOrNull { ip ->
            runCatching {
                quick.newCall(Request.Builder().url("http://$ip:${p.port}/").build()).execute().use { r ->
                    if (r.isSuccessful) Endpoint(Relay.HOST, 80, p.pin, p.name, lan = "$ip:${p.port}") else null
                }
            }.getOrNull()
        }
    }

    fun savedEndpoint(): Endpoint? = Prefs.endpoint()

    fun asset(path: String): String? = endpoint?.let { "${it.base}/asset/lol-game-data/assets/v1/$path" }
    fun championIcon(id: Int) = if (id > 0) asset("champion-icons/$id.png") else null
    fun championSplash(id: Int, skinId: Int = 0): String? {
        if (id <= 0) return null
        val skin = if (skinId > 0 && skinId / 1000 == id) skinId else id * 1000
        return asset("champion-splashes/$id/$skin.jpg")
    }
    fun championTile(id: Int, skinId: Int = 0): String? {
        if (id <= 0) return null
        val skin = if (skinId > 0 && skinId / 1000 == id) skinId else id * 1000
        return asset("champion-tiles/$id/$skin.jpg")
    }
    fun url(path: String): String? = endpoint?.let { "${it.base}$path" }
    fun feUrl(path: String): String? = endpoint?.let { "${it.base}/fe/$path" }
    fun profileIcon(id: Int) = asset("profile-icons/$id.jpg")
    /** Bridge URL for a full path from the LCU (/lol-game-data/assets/...) */
    fun assetPath(p: String): String? = if (p.isBlank()) null else endpoint?.let { "${it.base}/asset$p" }

    // ------------------------------------------------------------------ connection

    /** Checks the PIN; returns the computer name on success. */
    suspend fun probe(ep: Endpoint): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url("${ep.base}/api/hello").header("X-Auth", ep.pin).build()
            OkHttpClient.Builder().connectTimeout(4, TimeUnit.SECONDS).readTimeout(4, TimeUnit.SECONDS).build()
                .newCall(req).execute().use { r ->
                    if (r.code == 401) error(t("PIN hatalı", "Wrong PIN"))
                    if (!r.isSuccessful) error(t("Köprü yanıt vermedi (${r.code})", "The desktop app didn't respond (${r.code})"))
                    val o = json.parseToJsonElement(r.body!!.string()).jsonObject
                    o["name"]?.jsonPrimitive?.contentOrNull ?: ep.host
                }
        }
    }

    fun connect(ep: Endpoint) {
        endpoint = ep
        Prefs.saveEndpoint(ep)
        wantConnected = true
        attempt = 0
        openSocket()
        ContextCompat.startForegroundService(app, Intent(app, RemoteService::class.java))
    }

    fun disconnect(forget: Boolean = false) {
        wantConnected = false
        reconnectJob?.cancel()
        socket?.close(1000, "bye")
        socket = null
        Relay.close()
        _state.value = LcuState()
        if (forget) { Prefs.clearEndpoint(); Prefs.clearPairing(); Relay.pairing = null }
        _conn.value = ConnState(ConnStatus.Idle, if (forget) null else endpoint)
        app.stopService(Intent(app, RemoteService::class.java))
    }

    /** Connect to the saved computer when the app opens. */
    fun resume() {
        if (wantConnected) return
        val p = Prefs.pairing()
        if (p != null) { connectPairing(p); return }
        val ep = Prefs.endpoint() ?: return
        connect(ep)
    }

    private fun openSocket() {
        val ep = endpoint ?: return
        socket?.cancel()
        Relay.close()
        _conn.update { it.copy(status = if (attempt == 0) ConnStatus.Connecting else ConnStatus.Reconnecting, endpoint = ep, message = null) }
        if (ep.viaRelay) { openRelay(ep); return }
        val req = Request.Builder().url("ws://${ep.host}:${ep.port}/ws?t=${ep.pin}").build()
        socket = http.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (webSocket != socket) return
                attempt = 0
                _conn.value = ConnState(ConnStatus.Connected, ep)
                LolFx.sync(ep.base)
                scope.launch { Champions.ensureLoaded() }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (webSocket != socket) return
                runCatching { handleMessage(text) }.onFailure { Log.w(TAG, t("mesaj işlenemedi", "couldn't process message"), it) }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (webSocket != socket) return
                if (response?.code == 401) {
                    wantConnected = false
                    _conn.value = ConnState(ConnStatus.AuthFailed, ep, t("PIN hatalı", "Wrong PIN"))
                    return
                }
                scheduleReconnect(t.message)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (webSocket != socket) return
                scheduleReconnect(null)
            }
        })
    }

    private fun openRelay(ep: Endpoint) {
        socket = Relay.connect(http, ep.lan, object : Relay.Listener {
            override fun onOpen() {
                _conn.value = ConnState(if (Relay.pcOnline) ConnStatus.Connected else ConnStatus.Reconnecting, ep, if (Relay.pcOnline) null else t("Bilgisayar çevrimdışı — köprü açık mı?", "Computer is offline. Is the desktop app running?"))
            }
            override fun onPc(online: Boolean) {
                if (online) {
                    attempt = 0
                    _conn.value = ConnState(ConnStatus.Connected, ep)
                    LolFx.sync(ep.base)
                    scope.launch { Champions.ensureLoaded() }
                } else {
                    _conn.value = ConnState(ConnStatus.Reconnecting, ep, t("Bilgisayar çevrimdışı — köprü açık mı?", "Computer is offline. Is the desktop app running?"))
                    _state.update { it.copy(lcu = false) }
                }
            }
            override fun onMessage(text: String) {
                runCatching { handleMessage(text) }.onFailure { Log.w(TAG, t("mesaj işlenemedi", "couldn't process message"), it) }
            }
            override fun onFailure(msg: String?) { scheduleReconnect(msg) }
        })
    }

    private fun scheduleReconnect(msg: String?) {
        if (!wantConnected) return
        attempt++
        // lost the local connection and paired: continue over the internet
        val p = Relay.pairing
        val ep = endpoint
        if (p != null && ep != null && !ep.viaInternet && attempt >= 2) {
            endpoint = Endpoint(Relay.HOST, 80, p.pin, p.name)
        } else if (p != null && ep != null && ep.viaInternet && attempt % 4 == 0) {
            // try the local network again now and then (faster if we're back on the same network)
            scope.launch { findLan(p)?.let { if (wantConnected && endpoint?.viaInternet == true) { endpoint = it; attempt = 0; openSocket() } } }
        }
        _conn.update { it.copy(status = ConnStatus.Reconnecting, message = msg) }
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(minOf(8000L, 600L * attempt))
            if (wantConnected) openSocket()
        }
    }

    private fun handleMessage(text: String) {
        val o = json.parseToJsonElement(text).jsonObject
        when (o["t"]?.jsonPrimitive?.contentOrNull) {
            "snapshot" -> {
                val st = o["state"]!!.jsonObject
                var s = LcuState(mock = o["mock"]?.jsonPrimitive?.booleanOrNull ?: false)
                for ((k, v) in st) s = apply(s, k, v)
                _state.value = s
                o["settings"]?.let { _settings.value = json.decodeFromJsonElement(BridgeSettings.serializer(), it) }
            }
            "update" -> {
                val key = o["key"]?.jsonPrimitive?.contentOrNull ?: return
                val v = o["value"] ?: JsonNull
                _state.update { apply(it, key, v) }
            }
            "settings" -> o["value"]?.let { _settings.value = json.decodeFromJsonElement(BridgeSettings.serializer(), it) }
            "notice" -> (o[if (I18n.en) "en" else "text"] ?: o["text"])?.jsonPrimitive?.contentOrNull?.let { _toasts.tryEmit(it) }
            "gameResult" -> {
                val rec = o["value"]?.let { runCatching { json.decodeFromJsonElement(GameRecord.serializer(), it) }.getOrNull() }
                val today = o["today"]?.let { runCatching { json.decodeFromJsonElement(Today.serializer(), it) }.getOrNull() }
                if (today != null) _settings.update { it.copy(today = today) }
                if (rec != null) { _resultPending.value = false; _results.tryEmit(rec) }
            }
        }
    }

    private inline fun <reified T> dec(v: JsonElement): T? =
        if (v is JsonNull || (v !is JsonObject && T::class != String::class)) null
        else runCatching { json.decodeFromJsonElement<T>(v) }.onFailure { Log.w(TAG, "decode ${T::class.simpleName}", it) }.getOrNull()

    private fun apply(s: LcuState, key: String, v: JsonElement): LcuState {
        val now = SystemClock.elapsedRealtime()
        return when (key) {
            "lcu" -> s.copy(lcu = (v as? kotlinx.serialization.json.JsonPrimitive)?.booleanOrNull ?: false)
            "phase" -> {
                val p = (v as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull ?: "None"
                if (p == "GameStart" || p == "InProgress") _resultPending.value = true
                s.copy(phase = p)
            }
            "readyCheck" -> s.copy(readyCheck = dec(v), readyCheckAt = now)
            "search" -> s.copy(search = dec(v), searchAt = now)
            "session" -> s.copy(session = dec(v), sessionAt = now)
            "lobby" -> s.copy(lobby = dec(v))
            "summoner" -> s.copy(summoner = dec(v))
            "gameflow" -> s.copy(gameflow = dec(v))
            "chat" -> s.copy(chat = dec(v))
            "live" -> s.copy(live = dec(v), liveAt = now)
            "autoPlan" -> s.copy(autoPlan = dec(v), autoPlanAt = now)
            else -> s
        }
    }

    // ------------------------------------------------------------------ commands

    private val JSON_TYPE = "application/json".toMediaType()

    suspend fun lcu(method: String, path: String, body: String? = null, quiet: Boolean = false): Result<String> =
        withContext(Dispatchers.IO) {
            val ep = endpoint ?: return@withContext Result.failure(IllegalStateException(t("Bağlı değil", "Not connected")))
            runCatching {
                val rb = body?.toRequestBody(JSON_TYPE) ?: if (method == "POST" || method == "PUT" || method == "PATCH") ByteArray(0).toRequestBody(null) else null
                val req = Request.Builder().url("${ep.base}/lcu$path").method(method, rb).build()
                http.newCall(req).execute().use { r ->
                    val txt = r.body?.string().orEmpty()
                    if (!r.isSuccessful) error(extractError(txt) ?: t("İstemci hatası (${r.code})", "Client error (${r.code})"))
                    txt
                }
            }.onFailure { if (!quiet) _toasts.tryEmit(it.message ?: t("Hata", "Error")) }
        }

    private fun extractError(txt: String): String? = runCatching {
        json.parseToJsonElement(txt).jsonObject["message"]?.jsonPrimitive?.contentOrNull
    }.getOrNull()

    fun fire(block: suspend () -> Unit) = scope.launch { block() }

    fun acceptMatch() = fire { lcu("POST", "/lol-matchmaking/v1/ready-check/accept") }
    fun declineMatch() = fire { lcu("POST", "/lol-matchmaking/v1/ready-check/decline") }
    fun startQueue() = fire { lcu("POST", "/lol-lobby/v2/lobby/matchmaking/search") }
    /** Custom game / practice tool lobby: starts champ select directly. */
    fun startCustom() = fire { lcu("POST", "/lol-lobby/v1/lobby/custom/start-champ-select") }
    fun cancelQueue() = fire { lcu("DELETE", "/lol-lobby/v2/lobby/matchmaking/search") }
    fun createLobby(queueId: Int) = fire {
        val body = if (queueId == Queues.PRACTICE)
            """{"queueId":3140,"isCustom":true,"customGameLobby":{"lobbyName":"Kite Antrenman","lobbyPassword":"","configuration":{"gameMode":"PRACTICETOOL","mapId":11,"mutators":{"id":1},"spectatorPolicy":"AllAllowed","teamSize":5}}}"""
        else """{"queueId":$queueId}"""
        lcu("POST", "/lol-lobby/v2/lobby", body)
    }
    fun addBot(team: Int, championId: Int, position: String, difficulty: String = "RSINTERMEDIATE") =
        fire { lcu("POST", "/lol-lobby/v1/lobby/custom/bots", """{"championId":$championId,"botDifficulty":"$difficulty","teamId":"$team","position":"$position"}""") }
    fun removeBot(m: LobbyMember, team: Int) =
        fire { lcu("DELETE", "/lol-lobby/v1/lobby/custom/bots/${m.summonerInternalName.ifBlank { "bot" }}/${m.botUuid}/$team") }
    fun joinTeam(team: Int) = fire { lcu("POST", "/lol-lobby/v2/lobby/team/TEAM$team") }
    fun leaveLobby() = fire { lcu("DELETE", "/lol-lobby/v2/lobby") }
    fun playAgain() = fire { lcu("POST", "/lol-lobby/v2/play-again") }
    fun reconnect() = fire { lcu("POST", "/lol-gameflow/v1/reconnect") }

    suspend fun hover(actionId: Int, championId: Int, quiet: Boolean = false) =
        lcu("PATCH", "/lol-champ-select/v1/session/actions/$actionId", """{"championId":$championId}""", quiet)

    /**
     * Lock in / ban. On the current client POST .../complete may return 204 and do nothing;
     * sending the champion and the "completed" flag in one PATCH is the reliable way.
     */
    suspend fun lockIn(actionId: Int, championId: Int): Result<String> =
        lcu("PATCH", "/lol-champ-select/v1/session/actions/$actionId", """{"championId":$championId,"completed":true}""")

    /** Summoner spells (and skin) selection */
    suspend fun setSpells(spell1: Long, spell2: Long) =
        lcu("PATCH", "/lol-champ-select/v1/session/my-selection", """{"spell1Id":$spell1,"spell2Id":$spell2}""")

    suspend fun setSkin(skinId: Int) =
        lcu("PATCH", "/lol-champ-select/v1/session/my-selection", """{"selectedSkinId":$skinId}""")

    /** Role preferences in the lobby */
    fun setPositions(first: String, second: String) = fire {
        lcu("PUT", "/lol-lobby/v2/lobby/members/localMember/position-preferences", """{"firstPreference":"$first","secondPreference":"$second"}""")
    }

    /** Send a chat message */
    suspend fun sendChat(conversationId: String, text: String): Result<String> {
        val body = buildJsonObject { put("body", text); put("type", "groupchat") }.toString()
        return lcu("POST", "/lol-chat/v1/conversations/${java.net.URLEncoder.encode(conversationId, "UTF-8").replace("+", "%20")}/messages", body)
    }

    fun swap(kind: SwapKind, id: Int, verb: String) = fire {
        lcu("POST", "/lol-champ-select/v1/session/${kind.path}/$id/$verb")
    }

    fun setAutoAccept(on: Boolean) = fire {
        val ep = endpoint ?: return@fire
        _settings.update { it.copy(autoAccept = on) }
        withContext(Dispatchers.IO) {
            runCatching {
                http.newCall(
                    Request.Builder().url("${ep.base}/api/settings")
                        .post("""{"autoAccept":$on}""".toRequestBody(JSON_TYPE)).build()
                ).execute().close()
            }.onFailure { _toasts.tryEmit(t("Ayar kaydedilemedi", "Could not save the setting")) }
        }
    }

    /** Saves the automation settings to the bridge (optimistic update) */
    fun setAuto(cfg: AutoConfig) = fire {
        val ep = endpoint ?: return@fire
        _settings.update { it.copy(auto = cfg) }
        withContext(Dispatchers.IO) {
            runCatching {
                val body = buildJsonObject { put("auto", jsonFull.encodeToJsonElement(AutoConfig.serializer(), cfg)) }.toString()
                http.newCall(Request.Builder().url("${ep.base}/api/settings").post(body.toRequestBody(JSON_TYPE)).build()).execute().use { r ->
                    if (r.isSuccessful) r.body?.string()?.let { txt -> _settings.value = json.decodeFromString(BridgeSettings.serializer(), txt) }
                }
            }.onFailure { _toasts.tryEmit(t("Ayar kaydedilemedi", "Could not save the setting")) }
        }
    }

    /** Cancel the planned automatic ban/pick this time */
    fun cancelAuto(actionId: Int) = fire {
        val ep = endpoint ?: return@fire
        withContext(Dispatchers.IO) {
            runCatching {
                val body = buildJsonObject { put("actionId", actionId) }.toString()
                http.newCall(Request.Builder().url("${ep.base}/api/auto/cancel").post(body.toRequestBody(JSON_TYPE)).build()).execute().close()
            }
        }
    }

    /** GET for the bridge's own endpoints (/api/...) */
    suspend fun api(path: String): Result<String> = withContext(Dispatchers.IO) {
        val ep = endpoint ?: return@withContext Result.failure(IllegalStateException(t("Bağlı değil", "Not connected")))
        runCatching {
            http.newCall(Request.Builder().url("${ep.base}$path").build()).execute().use { r ->
                if (!r.isSuccessful) error("HTTP ${r.code}")
                r.body?.string().orEmpty()
            }
        }
    }

    /** Start the League client on the computer */
    suspend fun launchClient(): Result<Unit> = withContext(Dispatchers.IO) {
        val ep = endpoint ?: return@withContext Result.failure(IllegalStateException(t("Bağlı değil", "Not connected")))
        runCatching {
            http.newCall(Request.Builder().url("${ep.base}/api/launch").post(ByteArray(0).toRequestBody(null)).build()).execute().use { r ->
                if (!r.isSuccessful) error(extractError(r.body?.string().orEmpty()) ?: t("Başlatılamadı", "Couldn't start"))
            }
        }
    }

    fun toast(msg: String) { _toasts.tryEmit(msg) }
}

enum class SwapKind(val path: String, val title: String, val verbNoun: String) {
    Trade("champion-swaps", t("Şampiyon Takası", "Champion Swap"), t("şampiyon takası", "champion swap")),
    PickOrder("pick-order-swaps", t("Sıra Değişimi", "Pick Order Swap"), t("seçim sırası değişimi", "pick order swap")),
    Position("position-swaps", t("Rol Değişimi", "Role Swap"), t("rol değişimi", "role swap")),
}
