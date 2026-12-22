package io.github.salihcimen.kite.data

import java.util.Base64
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.booleanOrNull
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.Buffer
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Pairing info from the QR code */
data class Pairing(
    val name: String,
    val room: String,
    val key: String,
    val relayHost: String,
    val lan: List<String>,
    val port: Int,
    val pin: String,
) {
    companion object {
        /** kite://pair?d=<base64url(json)> */
        fun parse(text: String): Pairing? = runCatching {
            val d = text.trim().substringAfter("d=", "").substringBefore('&')
            require(d.isNotBlank())
            val raw = String(Base64.getUrlDecoder().decode(d), Charsets.UTF_8)
            val o = Remote.json.parseToJsonElement(raw).jsonObject
            Pairing(
                name = o["n"]?.jsonPrimitive?.contentOrNull ?: t("Bilgisayar", "Computer"),
                room = o["r"]!!.jsonPrimitive.content,
                key = o["k"]!!.jsonPrimitive.content,
                relayHost = o["w"]?.jsonPrimitive?.contentOrNull ?: "kite-relay.kiteapp.workers.dev",
                lan = (o["l"] as? kotlinx.serialization.json.JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList(),
                port = o["p"]?.jsonPrimitive?.intOrNull ?: 28770,
                pin = o["pin"]?.jsonPrimitive?.contentOrNull ?: "",
            )
        }.onFailure { Log.w("Pairing", "could not decode", it) }.getOrNull()
    }
}

/**
 * Internet connection. Speaks the same protocol as the bridge; content is AES-256-GCM encrypted.
 * The rest of the app doesn't know the difference: HTTP requests to "relay.kite" are
 * turned into encrypted RPC by the [interceptor].
 */
object Relay {
    const val HOST = "relay.kite"
    private const val TAG = "Relay"
    private const val CDRAGON = "https://raw.communitydragon.org/latest/plugins/rcp-be-lol-game-data/global/default"

    @Volatile var pairing: Pairing? = null
    private var key: SecretKeySpec? = null
    @Volatile private var ws: WebSocket? = null
    @Volatile var pcOnline = false
        private set
    private val pending = ConcurrentHashMap<String, CompletableDeferred<Triple<Int, String, ByteArray>>>()
    private val rnd = SecureRandom()

    interface Listener {
        fun onOpen()
        fun onPc(online: Boolean)
        fun onMessage(text: String)
        fun onFailure(msg: String?)
    }

    fun use(p: Pairing) {
        pairing = p
        key = SecretKeySpec(Base64.getUrlDecoder().decode(p.key), "AES")
    }

    fun seal(obj: JsonObject): String {
        val iv = ByteArray(12).also { rnd.nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val ct = c.doFinal(obj.toString().toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(iv + ct)
    }

    fun open(text: String): String {
        val raw = Base64.getMimeDecoder().decode(text)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, raw, 0, 12))
        return String(c.doFinal(raw, 12, raw.size - 12), Charsets.UTF_8)
    }

    /** Opens the encrypted channel: directly to the computer when [lan] ("ip:port") is set, otherwise through the relay. */
    fun connect(client: OkHttpClient, lan: String, l: Listener): WebSocket? {
        val p = pairing ?: return null
        close()
        pcOnline = false
        val url = if (lan.isNotEmpty()) "ws://$lan/e2e" else "wss://${p.relayHost}/ws/${p.room}?role=phone"
        val req = Request.Builder().url(url).build()
        val sock = client.newBuilder().pingInterval(20, TimeUnit.SECONDS).readTimeout(0, TimeUnit.SECONDS).build()
            .newWebSocket(req, object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    if (webSocket != ws) return
                    if (lan.isNotEmpty()) pcOnline = true // direct socket: the computer is the other end
                    l.onOpen()
                    send(buildJsonObject { put("t", "hello") })
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    if (webSocket != ws || text == "pong") return
                    if (text.startsWith("{")) {
                        val o = runCatching { Remote.json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return
                        if (o["_"]?.jsonPrimitive?.contentOrNull == "peer") {
                            val on = o["pc"]?.jsonPrimitive?.booleanOrNull ?: false
                            val was = pcOnline
                            pcOnline = on
                            if (on && !was) send(buildJsonObject { put("t", "hello") }) // the bridge restarted: ask for a snapshot
                            l.onPc(on)
                        }
                        return
                    }
                    val plain = runCatching { open(text) }.getOrElse { Log.w(TAG, "could not decrypt"); return }
                    val o = runCatching { Remote.json.parseToJsonElement(plain).jsonObject }.getOrNull() ?: return
                    if (o["t"]?.jsonPrimitive?.contentOrNull == "res") {
                        val id = o["id"]?.jsonPrimitive?.contentOrNull ?: return
                        val body = o["b"]?.jsonPrimitive?.contentOrNull?.let { Base64.getMimeDecoder().decode(it) } ?: ByteArray(0)
                        pending.remove(id)?.complete(Triple(o["s"]?.jsonPrimitive?.intOrNull ?: 500, o["ct"]?.jsonPrimitive?.contentOrNull ?: "application/json", body))
                    } else l.onMessage(plain)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    if (webSocket != ws) return
                    failAll()
                    l.onFailure(t.message)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    if (webSocket != ws) return
                    failAll()
                    l.onFailure(null)
                }
            })
        ws = sock
        return sock
    }

    fun close() {
        ws?.cancel()
        ws = null
        failAll()
    }

    private fun failAll() {
        pending.values.forEach { it.complete(Triple(503, "application/json", msgJson(t("İnternet bağlantısı koptu", "Internet connection lost")))) }
        pending.clear()
    }

    fun send(obj: JsonObject): Boolean = ws?.send(seal(obj)) ?: false

    /** OkHttp interceptor that turns the app's HTTP requests into encrypted RPC */
    val interceptor = Interceptor { chain ->
        val req = chain.request()
        if (req.url.host != HOST) return@Interceptor chain.proceed(req)
        val path = req.url.encodedPath
        // images come straight from CommunityDragon (spares the relay)
        if (req.method == "GET" && path.startsWith("/asset/lol-game-data/assets/") && !path.endsWith(".json")) {
            val cd = CDRAGON + path.removePrefix("/asset/lol-game-data/assets").lowercase()
            val r = runCatching { chain.proceed(req.newBuilder().url(cd).removeHeader("X-Auth").build()) }.getOrNull()
            if (r != null && r.isSuccessful) return@Interceptor r
            r?.close()
        }
        val body = req.body?.let { b -> Buffer().also { b.writeTo(it) }.readByteArray() }
        val id = UUID.randomUUID().toString().take(12)
        val d = CompletableDeferred<Triple<Int, String, ByteArray>>()
        pending[id] = d
        val sent = send(buildJsonObject {
            put("t", "req"); put("id", id); put("ts", System.currentTimeMillis()); put("m", req.method)
            put("u", path + (req.url.encodedQuery?.let { "?$it" } ?: ""))
            if (body != null && body.isNotEmpty()) put("b", Base64.getEncoder().encodeToString(body))
        })
        val (code, ct, bytes) = if (!sent) {
            pending.remove(id)
            Triple(503, "application/json", msgJson(t("Bilgisayara ulaşılamıyor", "Can\'t reach the computer")))
        } else runBlocking { withTimeoutOrNull(20_000) { d.await() } } ?: run {
            pending.remove(id)
            Triple(504, "application/json", msgJson(t("Bilgisayar yanıt vermedi", "The computer didn\'t respond")))
        }
        Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(code).message(if (code < 400) "OK" else "Error")
            .body(bytes.toResponseBody(ct.toMediaTypeOrNull()))
            .apply { if (code < 400 && !path.endsWith(".json") && path.startsWith("/asset/")) header("Cache-Control", "public, max-age=2592000") }
            .build()
    }
}

private fun msgJson(text: String): ByteArray = buildJsonObject { put("message", text) }.toString().toByteArray()
