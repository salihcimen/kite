package io.github.salihcimen.kite.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.salihcimen.kite.data.AutoConfig
import io.github.salihcimen.kite.data.Champions
import io.github.salihcimen.kite.data.LolFx
import io.github.salihcimen.kite.data.Remote
import io.github.salihcimen.kite.data.t
import io.github.salihcimen.kite.ui.components.ChampIcon
import io.github.salihcimen.kite.ui.components.POSITIONS
import io.github.salihcimen.kite.ui.components.PositionChip
import androidx.compose.material.icons.filled.Star
import io.github.salihcimen.kite.ui.components.LolCheck
import io.github.salihcimen.kite.ui.components.LolHeading
import io.github.salihcimen.kite.ui.components.LolLine
import io.github.salihcimen.kite.ui.components.LolRule
import io.github.salihcimen.kite.ui.components.SubTabs
import io.github.salihcimen.kite.ui.theme.RC
import io.github.salihcimen.kite.ui.theme.body
import io.github.salihcimen.kite.ui.theme.display
import java.text.Normalizer

private val ROLE_KEYS = listOf("TOP", "JUNGLE", "MIDDLE", "BOTTOM", "UTILITY", "ANY")
private val ROLE_NAMES get() = listOf(t("ÜST", "TOP"), t("ORMAN", "JUNGLE"), t("ORTA", "MID"), t("ALT", "BOT"), t("DESTEK", "SUPPORT"), t("HER ROL", "ALL ROLES"))

/** Automation tab: auto accept / ban / pick / rune settings that run on the computer (in the bridge) */
@Composable
fun AutomationScreen() {
    val settings by Remote.settings.collectAsState()
    val cfg = settings.auto
    var role by remember { mutableIntStateOf(0) }
    var banRole by remember { mutableIntStateOf(5) } // 5 = All roles
    var picker by remember { mutableStateOf<String?>(null) } // "ban" | "pick"
    val champs by Champions.byId.collectAsState()
    LaunchedEffect(Unit) { Champions.ensureLoaded() }
    fun save(c: AutoConfig) = Remote.setAuto(c)
    fun pickList() = cfg.pick.roles[ROLE_KEYS[role]].orEmpty()
    fun setPickList(l: List<Int>) = save(cfg.copy(pick = cfg.pick.copy(roles = cfg.pick.roles + (ROLE_KEYS[role] to l))))
    val banTab = banRole
    fun banList() = if (banTab == 5) cfg.ban.champs else cfg.ban.roles[ROLE_KEYS[banTab]].orEmpty()
    fun setBanList(l: List<Int>) = save(cfg.copy(ban = if (banTab == 5) cfg.ban.copy(champs = l) else cfg.ban.copy(roles = cfg.ban.roles + (ROLE_KEYS[banTab] to l))))

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(18.dp))

            LolHeading(t("OTOMATİK KABUL", "AUTO ACCEPT"))
            LolCheck(settings.autoAccept, t("Maç bulununca kabul et", "Accept when a match is found"), { Remote.setAutoAccept(it) },
                note = t("Telefonun kapalıyken de çalışır.", "Works even when your phone is off."))
            Spacer(Modifier.height(16.dp)); LolRule(); Spacer(Modifier.height(16.dp))

            LolHeading(t("OTOMATİK YASAKLAMA", "AUTO BAN"))
            LolCheck(cfg.ban.on, t("Sıram gelince yasakla", "Ban when it's my turn"), { save(cfg.copy(ban = cfg.ban.copy(on = it))) },
                note = t("Listendeki ilk uygun şampiyonu yasaklar. Takım arkadaşının oynamak istediği atlanır.", "Bans the first available champion on your list, skipping any a teammate wants to play."))
            // "All roles" (four squares) is the list for every role; role chips are tried first in that role
            Row(Modifier.padding(start = 28.dp, top = 6.dp).fillMaxWidth().alpha(if (cfg.ban.on) 1f else 0.45f), verticalAlignment = Alignment.CenterVertically) {
                Text(if (banTab == 5) t("TÜM ROLLER", "ALL ROLES") else ROLE_NAMES[banTab], style = display(10.5.sp, color = RC.Gold4, spacing = 1.2.sp), modifier = Modifier.weight(1f))
                PositionChip("FILL", banTab == 5) { LolFx.play(LolFx.S.Tab); banRole = 5 }
                Box(Modifier.padding(horizontal = 6.dp).size(1.dp, 18.dp).background(RC.Grey3))
                POSITIONS.forEachIndexed { i, r ->
                    if (i > 0) Spacer(Modifier.width(4.dp))
                    PositionChip(r, banTab == i) {
                        LolFx.play(LolFx.S.Tab); banRole = i
                        if (!cfg.ban.byRole) save(cfg.copy(ban = cfg.ban.copy(byRole = true)))
                    }
                }
            }
            ChampRows(banList(), champs, enabled = cfg.ban.on, onChange = { setBanList(it) }, onAdd = { picker = "ban" })
            Spacer(Modifier.height(16.dp)); LolRule(); Spacer(Modifier.height(16.dp))

            LolHeading(t("OTOMATİK SEÇİM", "AUTO PICK"))
            LolCheck(cfg.pick.on, t("Rolüme göre şampiyon seç", "Pick a champion for my role"), { save(cfg.copy(pick = cfg.pick.copy(on = it))) },
                note = t("Listendeki ilk uygun şampiyonu gösterir. Kilitlemeden önce ${cfg.graceMs / 1000} sn bekler; bu sürede kendin seçersen karışmaz.",
                    "Hovers the first available champion on your list. Waits ${cfg.graceMs / 1000}s before locking, so you can still pick yourself."))
            Spacer(Modifier.height(6.dp))
            SubTabs(ROLE_NAMES.take(5).mapIndexed { i, n -> val c = cfg.pick.roles[ROLE_KEYS[i]].orEmpty().size; if (c > 0) "$n $c" else n }, role, { LolFx.play(LolFx.S.Tab); role = it })
            ChampRows(pickList(), champs, enabled = cfg.pick.on, onChange = { setPickList(it) }, onAdd = { picker = "pick" })
            Spacer(Modifier.height(16.dp)); LolRule(); Spacer(Modifier.height(16.dp))

            LolHeading(t("RÜN VE BÜYÜLER", "RUNES AND SPELLS"))
            if (cfg.runeMode == "custom") LolCheck(cfg.runes, t("Şampiyona özel rün sayfalarımı kur", "Set my rune page for each champion"), { save(cfg.copy(runes = it)) },
                note = t("Sayfası olmayan şampiyonlarda önerilen sayfa kurulur.", "Champions without one get the recommended page."))
            else LolCheck(cfg.runes, t("Önerilen rünleri kur", "Set recommended runes"), { save(cfg.copy(runes = it)) },
                note = t("Kendi sayfalarına dokunmaz; bunun için ayrı bir sayfa kullanır.", "Uses a separate page and never touches your own pages."))
            if (cfg.spellMode == "custom") LolCheck(cfg.spells, t("Kendi büyü seçimimi kur", "Set my summoner spells"), { save(cfg.copy(spells = it)) },
                note = t("Her rol ve ARAM için seçtiğin ikili.", "The pair you chose for each role and for ARAM."))
            else LolCheck(cfg.spells, t("Önerilen büyüleri seç", "Set recommended spells"), { save(cfg.copy(spells = it)) },
                note = t("Sihirdar Atılışı her zamanki tuşunda kalır.", "Flash stays on your usual key."))
            Spacer(Modifier.height(36.dp))
        }
        AnimatedVisibility(picker != null, enter = fadeIn(tween(200)), exit = fadeOut(tween(150))) {
            val kind = picker ?: "ban"
            val used = (if (kind == "ban") banList() else pickList()).toSet()
            ChampPicker(
                title = if (kind == "ban") (if (banTab == 5) t("YASAKLANACAK ŞAMPİYON", "CHAMPION TO BAN") else "${ROLE_NAMES[banTab]} · ${t("YASAK", "BAN")}") else "${ROLE_NAMES[role]} · ${t("ŞAMPİYON EKLE", "ADD CHAMPION")}",
                used = used,
                initialRole = if (kind == "ban") ROLE_KEYS.getOrNull(banTab)?.takeIf { it != "ANY" } else ROLE_KEYS[role],
                onClose = { LolFx.play(LolFx.S.Close); picker = null },
                onPick = { id ->
                    when (kind) {
                        "ban" -> if (banList().size < 10) setBanList(banList() + id)
                        else -> if (pickList().size < 10) setPickList(pickList() + id)
                    }
                    picker = null
                },
            )
        }
    }
}

private fun Modifier.alphaIf(dim: Boolean) = if (dim) this.graphicsLayer { alpha = 0.4f } else this

@Composable
fun Header(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clickable { LolFx.play(LolFx.S.Close); onBack() }, contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, t("Geri", "Back"), tint = RC.Gold2, modifier = Modifier.size(22.dp))
        }
        Text(title, style = display(17.sp, spacing = 2.sp))
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(LolLine))
}

/** Ordered champion list: move up/down, remove, add */
@Composable
private fun ChampRows(ids: List<Int>, champs: Map<Int, io.github.salihcimen.kite.data.Champion>, enabled: Boolean, onChange: (List<Int>) -> Unit, onAdd: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 28.dp, top = 6.dp).alphaIf(!enabled)) {
        ids.forEachIndexed { i, id ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 3.dp).height(44.dp).background(RC.Panel).border(1.dp, RC.Grey3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${i + 1}", style = display(12.sp, color = RC.Gold3), modifier = Modifier.width(26.dp).padding(start = 10.dp))
                ChampIcon(id, Modifier.size(32.dp).border(1.dp, RC.Gold5))
                Text(champs[id]?.name ?: "…", style = body(14.sp, RC.Gold1), modifier = Modifier.weight(1f).padding(start = 10.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                RowIcon(Icons.Default.KeyboardArrowUp, t("Yukarı", "Up"), enabled && i > 0) { onChange(ids.toMutableList().apply { add(i - 1, removeAt(i)) }) }
                RowIcon(Icons.Default.KeyboardArrowDown, t("Aşağı", "Down"), enabled && i < ids.size - 1) { onChange(ids.toMutableList().apply { add(i + 1, removeAt(i)) }) }
                RowIcon(Icons.Default.Close, t("Kaldır", "Remove"), enabled) { onChange(ids.filterIndexed { j, _ -> j != i }) }
            }
        }
        if (ids.size < 10) {
            Row(
                Modifier.padding(top = 6.dp).height(40.dp).border(1.dp, RC.Gold4).clickable(enabled = enabled) { LolFx.play(LolFx.S.Click); onAdd() }.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Add, null, tint = RC.Gold2, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(t("ŞAMPİYON EKLE", "ADD CHAMPION"), style = display(12.sp, color = io.github.salihcimen.kite.ui.components.NavGold, spacing = 1.sp))
            }
        }
    }
}

@Composable
private fun RowIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clickable(enabled = enabled) { LolFx.play(LolFx.S.Click); onClick() }, contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = if (enabled) RC.Gold2 else RC.Grey3, modifier = Modifier.size(20.dp))
    }
}

private fun norm(s: String) = Normalizer.normalize(s.lowercase(java.util.Locale.forLanguageTag("tr")).replace('ı', 'i'), Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"), "").replace(Regex("[^a-z0-9]"), "")

/** Full-screen champion picker (search + grid) */
@Composable
fun ChampPicker(title: String, used: Set<Int>, initialRole: String? = null, onClose: () -> Unit, onPick: (Int) -> Unit) {
    val all by Champions.list.collectAsState()
    val positions by Champions.positions.collectAsState()
    val lolFavs by Champions.lolFavs.collectAsState()
    var q by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(initialRole) }
    var favOnly by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    BackHandler { onClose() }
    LaunchedEffect(Unit) { Champions.loadPickerData() }
    val favs = remember(lolFavs, role) { (role?.let { lolFavs[it] } ?: lolFavs.values.flatten()).toSet() }
    val list = remember(all, q, role, favOnly, favs, positions) {
        val n = norm(q)
        all.filter { c ->
            (if (n.isBlank()) (role == null || positions.isEmpty() || role in positions[c.id].orEmpty() || c.id in favs) else norm(c.name).contains(n) || norm(c.alias).contains(n)) &&
                (!favOnly || c.id in favs)
        }.sortedByDescending { it.id in favs }
    }
    Column(Modifier.fillMaxSize().background(RC.Bg).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Header(title, onClose)
        Row(
            Modifier.padding(16.dp, 12.dp).fillMaxWidth().height(42.dp).border(1.dp, RC.Grey3).background(RC.Bg2)
                .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) { runCatching { focus.requestFocus() } }.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.Search, null, tint = RC.Grey1, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) {
                if (q.isEmpty()) Text(t("Şampiyon ara", "Search champions"), style = body(14.sp, RC.Grey2))
                BasicTextField(q, { q = it }, singleLine = true, textStyle = body(14.sp, RC.Gold1), cursorBrush = SolidColor(RC.Blue2), modifier = Modifier.fillMaxWidth().focusRequester(focus))
            }
        }
        Row(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.height(26.dp).border(1.dp, if (role == null) RC.Blue2 else RC.Gold5).background(if (role == null) RC.Blue5 else RC.Bg2)
                    .clickable { LolFx.play(LolFx.S.Tab); role = null }.padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) { Text(t("TÜMÜ", "ALL"), style = display(10.sp, color = if (role == null) RC.Blue1 else RC.Gold3, spacing = 1.sp)) }
            POSITIONS.forEach { r -> PositionChip(r, role == r) { LolFx.play(LolFx.S.Tab); role = if (role == r) null else r } }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.size(30.dp, 26.dp).border(1.dp, if (favOnly) RC.Gold2 else RC.Gold5).clickable { LolFx.play(LolFx.S.Tab); favOnly = !favOnly },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.Star, t("Favoriler", "Favorites"), tint = if (favOnly) RC.Gold1 else RC.Gold4, modifier = Modifier.size(16.dp)) }
        }
        if (all.isEmpty()) Text(t("Şampiyon listesi yükleniyor…", "Loading champions…"), style = body(13.sp), modifier = Modifier.padding(20.dp))
        else if (list.isEmpty()) Text(t("Sonuç yok", "No results"), style = body(13.sp), modifier = Modifier.padding(20.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(72.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(list, key = { it.id }) { c ->
                val off = c.id in used
                Column(
                    Modifier.clickable(enabled = !off) { LolFx.play(LolFx.S.Thumb); onPick(c.id) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box {
                        ChampIcon(c.id, Modifier.size(58.dp).border(1.dp, if (off) RC.Grey3 else RC.Gold5), gray = off, alpha = if (off) 0.45f else 1f)
                        if (c.id in favs) Icon(Icons.Default.Star, null, tint = RC.Gold1, modifier = Modifier.align(Alignment.TopEnd).padding(2.dp).size(12.dp))
                    }
                    Text(c.name, style = body(11.sp, if (off) RC.Grey2 else RC.Grey1), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}
