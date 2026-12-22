package io.github.salihcimen.kite.data

import android.content.Context
import android.content.SharedPreferences
import android.net.wifi.WifiManager
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.text.Collator
import java.util.Locale

object Prefs {
    private lateinit var sp: SharedPreferences
    private val _favorites = MutableStateFlow<Set<Int>>(emptySet())
    val favorites: StateFlow<Set<Int>> = _favorites

    fun init(c: Context) {
        sp = c.getSharedPreferences("kite", Context.MODE_PRIVATE)
        _favorites.value = sp.getStringSet("fav", emptySet())!!.mapNotNull { it.toIntOrNull() }.toSet()
    }

    fun endpoint(): Endpoint? {
        val host = sp.getString("host", null) ?: return null
        return Endpoint(host, sp.getInt("port", 28770), sp.getString("pin", "")!!, sp.getString("name", host)!!, sp.getString("lan", "")!!)
    }

    fun saveEndpoint(e: Endpoint) = sp.edit().putString("host", e.host).putInt("port", e.port)
        .putString("pin", e.pin).putString("name", e.name).putString("lan", e.lan).apply()

    fun clearEndpoint() = sp.edit().remove("host").remove("pin").apply()

    fun pairing(): Pairing? = sp.getString("pairing", null)?.let { Pairing.parse(it) }
    fun savePairing(p: Pairing) {
        val o = kotlinx.serialization.json.buildJsonObject {
            put("n", kotlinx.serialization.json.JsonPrimitive(p.name)); put("r", kotlinx.serialization.json.JsonPrimitive(p.room))
            put("k", kotlinx.serialization.json.JsonPrimitive(p.key)); put("w", kotlinx.serialization.json.JsonPrimitive(p.relayHost))
            put("l", kotlinx.serialization.json.JsonArray(p.lan.map { kotlinx.serialization.json.JsonPrimitive(it) }))
            put("p", kotlinx.serialization.json.JsonPrimitive(p.port)); put("pin", kotlinx.serialization.json.JsonPrimitive(p.pin))
        }
        val d = android.util.Base64.encodeToString(o.toString().toByteArray(), android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING)
        sp.edit().putString("pairing", "kite://pair?d=$d").apply()
    }
    fun clearPairing() = sp.edit().remove("pairing").apply()

    fun toggleFavorite(id: Int) {
        val s = _favorites.value.toMutableSet()
        if (!s.add(id)) s.remove(id)
        _favorites.value = s
        sp.edit().putStringSet("fav", s.map { it.toString() }.toSet()).apply()
    }
}

/** Champion list (champion-summary.json through the bridge), cached on disk. */
object Champions {
    private lateinit var cacheFile: File
    private val _list = MutableStateFlow<List<Champion>>(emptyList())
    val list: StateFlow<List<Champion>> = _list
    private val _byId = MutableStateFlow<Map<Int, Champion>>(emptyMap())
    val byId: StateFlow<Map<Int, Champion>> = _byId
    private val lock = Mutex()

    /** Champions you can pick in this champ select (owned + free); null = unknown */
    private val _pickable = MutableStateFlow<Set<Int>?>(null)
    val pickable: StateFlow<Set<Int>?> = _pickable
    private var pickableFor = 0L

    fun init(c: Context) {
        cacheFile = File(c.filesDir, "champions.json")
        Remote.scope.launch(Dispatchers.IO) {
            runCatching { publish(parse(cacheFile.readText())) }
        }
    }

    fun name(id: Int) = _byId.value[id]?.name ?: ""

    private fun parse(txt: String): List<Champion> {
        val coll = Collator.getInstance(Locale.forLanguageTag("tr"))
        return Remote.json.decodeFromString(ListSerializer(Champion.serializer()), txt)
            .filter { it.id in 1..9999 } // 60000+ = copies for special modes
            .sortedWith { a, b -> coll.compare(a.name, b.name) }
    }

    private fun publish(l: List<Champion>) {
        if (l.isEmpty()) return
        _list.value = l
        _byId.value = l.associateBy { it.id }
    }

    suspend fun ensureLoaded(force: Boolean = false) = lock.withLock {
        if (_list.value.isNotEmpty() && !force) return@withLock
        withContext(Dispatchers.IO) {
            val url = Remote.asset("champion-summary.json") ?: return@withContext
            runCatching {
                Remote.http.newCall(Request.Builder().url(url).build()).execute().use { r ->
                    if (!r.isSuccessful) return@use
                    val txt = r.body!!.string()
                    publish(parse(txt))
                    cacheFile.writeText(txt)
                }
            }
        }
    }

    /** Champion -> lanes it's played in (TOP/JUNGLE/MIDDLE/BOTTOM/UTILITY) */
    private val _positions = MutableStateFlow<Map<Int, List<String>>>(emptyMap())
    val positions: StateFlow<Map<Int, List<String>>> = _positions
    /** Favorites from the client, per lane */
    private val _lolFavs = MutableStateFlow<Map<String, List<Int>>>(emptyMap())
    val lolFavs: StateFlow<Map<String, List<Int>>> = _lolFavs

    suspend fun loadPickerData() {
        if (_positions.value.isEmpty()) Remote.api("/api/roles").onSuccess { txt ->
            runCatching {
                _positions.value = Remote.json.parseToJsonElement(txt).jsonObject.mapNotNull { (k, v) ->
                    k.toIntOrNull()?.let { id -> id to (v as kotlinx.serialization.json.JsonArray).map { it.jsonPrimitive.content } }
                }.toMap()
            }
        }
        Remote.api("/api/favorites").onSuccess { txt ->
            runCatching {
                _lolFavs.value = Remote.json.parseToJsonElement(txt).jsonObject.mapValues { (_, v) ->
                    (v as kotlinx.serialization.json.JsonArray).mapNotNull { it.jsonPrimitive.intOrNull }
                }
            }
        }
    }

    suspend fun loadPickable(gameId: Long) {
        if (gameId == pickableFor && _pickable.value != null) return
        pickableFor = gameId
        _pickable.value = null
        Remote.lcu("GET", "/lol-champ-select/v1/pickable-champion-ids", quiet = true).onSuccess { txt ->
            _pickable.value = Remote.json.decodeFromString(ListSerializer(Int.serializer()), txt).toSet()
        }
    }
}

data class DiscoveredPc(val host: String, val port: Int, val name: String, val lcu: Boolean, val seenAt: Long)

/** Finds computers on the local network by listening to the bridge's UDP broadcasts. */
object Discovery {
    const val PORT = 28771

    fun scan(c: Context): Flow<List<DiscoveredPc>> = callbackFlow {
        val wifi = c.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val lock = wifi.createMulticastLock("rift-discovery").apply { setReferenceCounted(false); acquire() }
        val found = LinkedHashMap<String, DiscoveredPc>()
        val socket = runCatching {
            DatagramSocket(null).apply {
                reuseAddress = true
                broadcast = true
                soTimeout = 1000
                bind(InetSocketAddress(PORT))
            }
        }.getOrNull()

        val job = launch(Dispatchers.IO) {
            val buf = ByteArray(2048)
            while (isActive && socket != null) {
                try {
                    val p = DatagramPacket(buf, buf.size)
                    socket.receive(p)
                    val o = Remote.json.parseToJsonElement(String(p.data, 0, p.length)).jsonObject
                    if (o["app"]?.jsonPrimitive?.contentOrNull != "kite") continue
                    val host = p.address.hostAddress ?: continue
                    found[host] = DiscoveredPc(
                        host, o["port"]?.jsonPrimitive?.intOrNull ?: 28770,
                        o["name"]?.jsonPrimitive?.contentOrNull ?: host,
                        o["lcu"]?.jsonPrimitive?.booleanOrNull ?: false, SystemClock.elapsedRealtime(),
                    )
                } catch (_: SocketTimeoutException) {
                } catch (_: Exception) {
                }
                val now = SystemClock.elapsedRealtime()
                found.entries.removeAll { now - it.value.seenAt > 7000 }
                trySend(found.values.toList())
            }
        }
        awaitClose {
            job.cancel()
            socket?.close()
            runCatching { lock.release() }
        }
    }.flowOn(Dispatchers.IO)
}

/** Summoner spells (from the client's game data) */
object Spells {
    private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val _list = MutableStateFlow<List<SummonerSpell>>(emptyList())
    val list: StateFlow<List<SummonerSpell>> = _list
    private val lock = Mutex()

    suspend fun ensureLoaded() = lock.withLock {
        if (_list.value.isNotEmpty()) return@withLock
        Remote.lcu("GET", "/lol-game-data/assets/v1/summoner-spells.json", quiet = true).onSuccess { txt ->
            runCatching {
                _list.value = json.decodeFromString(ListSerializer(SummonerSpell.serializer()), txt)
                    .filter { it.id > 0 && it.iconPath.isNotBlank() && it.gameModes.isNotEmpty() }
            }
        }
    }

    fun byId(id: Long): SummonerSpell? = _list.value.firstOrNull { it.id == id }

    /** Spells available in this game mode (in the client's order: level, then name) */
    fun forMode(mode: String): List<SummonerSpell> {
        val m = mode.ifBlank { "CLASSIC" }
        return _list.value.filter { m in it.gameModes }.sortedWith(compareBy({ it.summonerLevel }, { it.name }))
    }
}
