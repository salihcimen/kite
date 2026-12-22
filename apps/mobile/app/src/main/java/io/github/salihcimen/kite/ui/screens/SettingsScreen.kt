package io.github.salihcimen.kite.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.salihcimen.kite.data.LolFx
import io.github.salihcimen.kite.data.Remote
import io.github.salihcimen.kite.data.t
import io.github.salihcimen.kite.data.I18n
import io.github.salihcimen.kite.data.NotifPrefs
import io.github.salihcimen.kite.data.BRAND
import io.github.salihcimen.kite.ui.components.FrameButton
import io.github.salihcimen.kite.ui.components.LolCheck
import io.github.salihcimen.kite.ui.components.LolHeading
import io.github.salihcimen.kite.ui.components.LolRule
import io.github.salihcimen.kite.ui.theme.RC
import io.github.salihcimen.kite.ui.theme.body

@Composable
fun SettingsScreen() {
    val conn by Remote.conn.collectAsState()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val ep = conn.endpoint
    var confirm by remember { mutableStateOf(false) }
    var nMatch by remember { mutableStateOf(NotifPrefs.match) }
    var nTurn by remember { mutableStateOf(NotifPrefs.turn) }
    var nResult by remember { mutableStateOf(NotifPrefs.result) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(18.dp))
        LolHeading(t("DİL", "LANGUAGE"))
        Spacer(Modifier.height(4.dp))
        LolRadio(!I18n.en, "Türkçe") { I18n.set(ctx, false) }
        LolRadio(I18n.en, "English") { I18n.set(ctx, true) }
        Spacer(Modifier.height(14.dp)); LolRule(); Spacer(Modifier.height(14.dp))

        LolHeading(t("SES", "SOUND"))
        Spacer(Modifier.height(4.dp))
        LolCheck(LolFx.enabled, t("Arayüz sesleri", "Interface sounds"), { LolFx.toggle(it) },
            note = t("Düğme ve seçim sesleri, League of Legends'ın kendi sesleridir.", "Button and selection sounds come from League of Legends itself."))
        Spacer(Modifier.height(14.dp)); LolRule(); Spacer(Modifier.height(14.dp))

        LolHeading(t("BİLDİRİMLER", "NOTIFICATIONS"))
        Spacer(Modifier.height(4.dp))
        LolCheck(nMatch, t("Maç bulununca", "When a match is found"), { NotifPrefs.match = it; nMatch = it })
        LolCheck(nTurn, t("Seçim sırası bana gelince", "When it's my turn in champ select"), { NotifPrefs.turn = it; nTurn = it })
        LolCheck(nResult, t("Maç bitince sonucu göster", "Show the result after a game"), { NotifPrefs.result = it; nResult = it })
        Text(t("Uygulama açıkken bildirim gösterilmez.", "No notifications are shown while the app is open."), style = body(11.5.sp, RC.Grey1), modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(14.dp)); LolRule(); Spacer(Modifier.height(14.dp))

        LolHeading(t("BAĞLANTI", "CONNECTION"))
        Spacer(Modifier.height(10.dp))
        Kv(t("Bilgisayar", "Computer"), ep?.name ?: "—")
        Kv(t("Bağlantı", "Network"), when {
            ep?.viaInternet == true -> t("İnternet üzerinden, şifreli", "Over the internet, encrypted")
            ep?.viaRelay == true -> t("Aynı Wi-Fi ağı, şifreli", "Same Wi-Fi network, encrypted")
            else -> t("Aynı Wi-Fi ağı (kodla)", "Same Wi-Fi network (code)")
        })
        Kv(t("Durum", "Status"), if (conn.status == io.github.salihcimen.kite.data.ConnStatus.Connected) t("Bağlı", "Connected") else t("Yeniden bağlanıyor…", "Reconnecting…"))
        Spacer(Modifier.height(12.dp))
        if (!confirm) FrameButton(t("BAĞLANTIYI KES", "DISCONNECT"), { confirm = true }, sfx = LolFx.S.Open)
        else {
            Text(t("Eşleştirme silinir. Yeniden bağlanmak için QR kodu tekrar okutman gerekir.", "Pairing will be removed. You'll need to scan the QR code again to reconnect."), style = body(12.sp, RC.Gold3))
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                FrameButton(t("VAZGEÇ", "CANCEL"), { confirm = false }, sfx = LolFx.S.Close)
                Spacer(Modifier.width(10.dp))
                FrameButton(t("BAĞLANTIYI KES", "DISCONNECT"), { Remote.disconnect(forget = true) }, color = RC.Red)
            }
        }
        Spacer(Modifier.height(14.dp)); LolRule(); Spacer(Modifier.height(14.dp))

        LolHeading(t("HAKKINDA", "ABOUT"))
        Spacer(Modifier.height(10.dp))
        Kv(t("Sürüm", "Version"), io.github.salihcimen.kite.BuildConfigCompat.version)
        Spacer(Modifier.height(10.dp))
        Text(
            t("$BRAND, Riot Games tarafından onaylanmamıştır ve Riot Games'in ya da League of Legends'ın yapımında veya yönetiminde " +
                "resmî olarak yer alan herhangi birinin görüşlerini yansıtmaz. League of Legends ve Riot Games, Riot Games, Inc.'in ticari markalarıdır.",
                "$BRAND isn't endorsed by Riot Games and doesn't reflect the views or opinions of Riot Games or anyone officially involved in producing " +
                "or managing Riot Games properties. Riot Games and all associated properties are trademarks or registered trademarks of Riot Games, Inc."),
            style = body(11.sp, RC.Grey2),
        )
        Spacer(Modifier.height(30.dp))
    }
}

/** League-style single choice row (diamond mark) */
@Composable
private fun LolRadio(on: Boolean, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = !on) { LolFx.play(LolFx.S.Click); onClick() }.padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        io.github.salihcimen.kite.ui.components.DiamondMark(on)
        Spacer(Modifier.width(14.dp))
        Text(label, style = body(14.sp, if (on) RC.Gold1 else RC.Grey1))
    }
}

@Composable
private fun Kv(k: String, v: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(k, style = body(13.sp, RC.Grey1), modifier = Modifier.width(110.dp))
        Text(v, style = body(13.sp, RC.Gold1), modifier = Modifier.weight(1f))
    }
}
