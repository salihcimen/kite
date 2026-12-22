package io.github.salihcimen.kite.service

import io.github.salihcimen.kite.data.t
import io.github.salihcimen.kite.data.up
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import io.github.salihcimen.kite.MainActivity
import io.github.salihcimen.kite.R
import io.github.salihcimen.kite.data.ChampSelectModel
import io.github.salihcimen.kite.data.Champions
import io.github.salihcimen.kite.data.ConnStatus
import io.github.salihcimen.kite.data.LcuState
import io.github.salihcimen.kite.data.Queues
import io.github.salihcimen.kite.data.Remote
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Keeps the connection alive while the phone is in your pocket; notifies when a match is found / it's your turn. */
class RemoteService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Notifs.ensureChannels(this)
        ServiceCompat.startForeground(
            this, Notifs.ID_STATUS, Notifs.status(this, t("Bağlanıyor…", "Connecting…"), null),
            if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE else 0,
        )

        // ongoing status notification
        scope.launch {
            combine(Remote.conn, Remote.state) { c, s -> statusText(c.status, s) to c.endpoint?.name }
                .distinctUntilChanged()
                .collect { (text, pc) -> Notifs.nm(this@RemoteService).notify(Notifs.ID_STATUS, Notifs.status(this@RemoteService, text, pc)) }
        }
        // match found
        scope.launch {
            Remote.state.map { it.readyCheck?.takeIf { rc -> rc.state == "InProgress" }?.playerResponse }
                .distinctUntilChanged()
                .collect { resp ->
                    val nm = Notifs.nm(this@RemoteService)
                    if (resp == "None" && !isForeground() && io.github.salihcimen.kite.data.NotifPrefs.match) nm.notify(Notifs.ID_MATCH, Notifs.matchFound(this@RemoteService, Remote.state.value))
                    else nm.cancel(Notifs.ID_MATCH)
                }
        }
        // game result (the same notification is refreshed when LP updates)
        scope.launch {
            Remote.results.collect { r ->
                if (!isForeground() && io.github.salihcimen.kite.data.NotifPrefs.result) Notifs.nm(this@RemoteService).notify(Notifs.ID_RESULT, Notifs.result(this@RemoteService, r, Remote.settings.value.today))
            }
        }
        // your turn
        scope.launch {
            Remote.state.map { st -> st.session?.let { ChampSelectModel(it).myActive }?.let { it.id to it.type } }
                .distinctUntilChanged()
                .collect { turn ->
                    val nm = Notifs.nm(this@RemoteService)
                    if (turn != null && !isForeground() && io.github.salihcimen.kite.data.NotifPrefs.turn) nm.notify(Notifs.ID_TURN, Notifs.yourTurn(this@RemoteService, turn.second == "ban"))
                    else nm.cancel(Notifs.ID_TURN)
                }
        }
    }

    private fun isForeground() = io.github.salihcimen.kite.App.foreground

    private fun statusText(c: ConnStatus, s: LcuState): String = when {
        c == ConnStatus.Connecting -> t("Bağlanıyor…", "Connecting…")
        c == ConnStatus.Reconnecting -> t("Bağlantı yeniden kuruluyor…", "Reconnecting…")
        c == ConnStatus.AuthFailed -> t("PIN hatalı", "Wrong PIN")
        c != ConnStatus.Connected -> t("Bağlı değil", "Not connected")
        !s.lcu -> t("League istemcisi kapalı", "League client is closed")
        else -> when (s.phase) {
            "Lobby" -> t("Lobide · ", "In lobby · ") + Queues.name(s.lobby?.gameConfig?.queueId ?: 0)
            "Matchmaking" -> t("Maç aranıyor…", "Finding a match…")
            "ReadyCheck" -> t("Maç bulundu!", "Match found!")
            "ChampSelect" -> t("Şampiyon seçimi", "Champ select")
            "GameStart", "InProgress" -> t("Oyunda", "In game")
            "EndOfGame", "WaitingForStats", "PreEndOfGame" -> t("Maç sona erdi", "Game over")
            else -> t("İstemci hazır", "Client ready")
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        scope.cancel()
        Notifs.nm(this).cancel(Notifs.ID_MATCH)
        Notifs.nm(this).cancel(Notifs.ID_TURN)
        super.onDestroy()
    }
}

class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Notifs.ACTION_ACCEPT -> Remote.acceptMatch()
            Notifs.ACTION_DECLINE -> Remote.declineMatch()
        }
        Notifs.nm(context).cancel(Notifs.ID_MATCH)
    }
}

object Notifs {
    const val CH_STATUS = "status"
    const val CH_MATCH = "match2"
    const val ID_STATUS = 1
    const val ID_MATCH = 2
    const val ID_TURN = 3
    const val ID_RESULT = 4
    const val CH_RESULT = "results"
    const val ACTION_ACCEPT = "io.github.salihcimen.kite.ACCEPT"
    const val ACTION_DECLINE = "io.github.salihcimen.kite.DECLINE"

    fun nm(c: Context) = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun ensureChannels(c: Context) {
        val nm = nm(c)
        nm.createNotificationChannel(NotificationChannel(CH_STATUS, t("Bağlantı durumu", "Connection status"), NotificationManager.IMPORTANCE_LOW).apply {
            setShowBadge(false)
        })
        nm.createNotificationChannel(NotificationChannel(CH_RESULT, t("Maç sonuçları", "Match results"), NotificationManager.IMPORTANCE_DEFAULT).apply {
            setShowBadge(false)
        })
        nm.createNotificationChannel(NotificationChannel(CH_MATCH, t("Maç bulundu ve sıra uyarıları", "Match found and turn alerts"), NotificationManager.IMPORTANCE_HIGH).apply {
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 400, 150, 400, 150, 700)
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT).build(),
            )
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        })
    }

    private fun openApp(c: Context, req: Int = 0) = PendingIntent.getActivity(
        c, req, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun broadcast(c: Context, action: String, req: Int) = PendingIntent.getBroadcast(
        c, req, Intent(c, ActionReceiver::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun status(c: Context, text: String, pc: String?): Notification =
        NotificationCompat.Builder(c, CH_STATUS)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(text)
            .setContentText(pc?.let { t("Bilgisayar: $it", "Computer: $it") } ?: "Kite")
            .setColor(0xFFC8AA6E.toInt())
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openApp(c))
            .build()

    fun matchFound(c: Context, s: LcuState): Notification {
        val q = Queues.name(s.gameflow?.gameData?.queue?.id ?: s.lobby?.gameConfig?.queueId ?: 0, s.gameflow?.gameData?.queue?.description ?: "")
        return NotificationCompat.Builder(c, CH_MATCH)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(t("MAÇ BULUNDU!", "MATCH FOUND!"))
            .setContentText("$q · " + t("Kabul etmek için dokun", "Tap to accept"))
            .setColor(0xFF0AC8B9.toInt())
            .setColorized(true)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setTimeoutAfter(13000)
            .setContentIntent(openApp(c, 1))
            .setFullScreenIntent(openApp(c, 2), true)
            .addAction(0, t("KABUL ET", "ACCEPT"), broadcast(c, ACTION_ACCEPT, 3))
            .addAction(0, t("REDDET", "DECLINE"), broadcast(c, ACTION_DECLINE, 4))
            .build()
    }

    fun result(c: Context, r: io.github.salihcimen.kite.data.GameRecord, today: io.github.salihcimen.kite.data.Today?): Notification {
        val title = (if (r.remake) t("Yeniden oynanacak", "Remake") else if (r.win) t("ZAFER", "VICTORY") else t("BOZGUN", "DEFEAT")) + " · " + Champions.name(r.champ)
        val lp = r.lpDelta?.let { " · ${if (it > 0) "+" else ""}$it LP" } ?: ""
        val day = today?.takeIf { it.wins + it.losses > 0 }?.let { t(" · Bugün ${it.wins}G ${it.losses}M", " · Today ${it.wins}W ${it.losses}L") } ?: ""
        return NotificationCompat.Builder(c, CH_RESULT)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(title)
            .setContentText("${r.k}/${r.d}/${r.a} · ${r.cs} CS$lp$day")
            .setColor(if (r.win) 0xFF0ACBE6.toInt() else 0xFFE84057.toInt())
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setContentIntent(openApp(c, 6))
            .build()
    }

    fun yourTurn(c: Context, ban: Boolean): Notification =
        NotificationCompat.Builder(c, CH_MATCH)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(if (ban) t("Yasaklama sırası sende!", "Your turn to ban!") else t("Seçim sırası sende!", "Your turn to pick!"))
            .setContentText(if (ban) t("Bir şampiyon yasakla", "Ban a champion") else t("Şampiyonunu seç ve kilitle", "Pick your champion and lock in"))
            .setColor(if (ban) 0xFFE84057.toInt() else 0xFFC8AA6E.toInt())
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setTimeoutAfter(30000)
            .setContentIntent(openApp(c, 5))
            .build()
}

@Suppress("unused")
private fun champName(id: Int) = Champions.name(id)
