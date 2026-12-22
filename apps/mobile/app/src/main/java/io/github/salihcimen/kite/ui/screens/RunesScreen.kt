package io.github.salihcimen.kite.ui.screens

import io.github.salihcimen.kite.data.t
import io.github.salihcimen.kite.data.up
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.salihcimen.kite.data.Champions
import io.github.salihcimen.kite.data.Perk
import io.github.salihcimen.kite.data.PerkPage
import io.github.salihcimen.kite.data.PerkStyle
import io.github.salihcimen.kite.data.Positions
import io.github.salihcimen.kite.data.RecommendedPage
import io.github.salihcimen.kite.data.Remote
import io.github.salihcimen.kite.data.Runes
import io.github.salihcimen.kite.ui.components.BtnStyle
import io.github.salihcimen.kite.ui.components.DotsText
import io.github.salihcimen.kite.ui.components.FrameButton
import io.github.salihcimen.kite.ui.components.GrayFilter
import io.github.salihcimen.kite.ui.components.HexButton
import io.github.salihcimen.kite.ui.components.Particles
import io.github.salihcimen.kite.ui.components.SectionLabel
import io.github.salihcimen.kite.ui.components.glowCircle
import io.github.salihcimen.kite.ui.components.goldFrame
import io.github.salihcimen.kite.ui.theme.RC
import io.github.salihcimen.kite.ui.theme.body
import io.github.salihcimen.kite.ui.theme.display
import kotlinx.coroutines.launch

@Composable
fun RunesScreen(championId: Int, position: String, mapId: Int, onClose: () -> Unit) {
    var tab by remember { mutableIntStateOf(if (championId > 0) 0 else 1) }
    var editing by remember { mutableStateOf<PerkPage?>(null) }
    LaunchedEffect(Unit) { Runes.refresh() }
    androidx.activity.compose.BackHandler { if (editing != null) editing = null else onClose() }

    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(RC.Bg2, RC.Bg)))
            .clickable(remember { MutableInteractionSource() }, null) {},
    ) {
        Particles(Modifier.fillMaxSize(), count = 20, color = RC.Blue3)
        AnimatedContent(editing, transitionSpec = {
            if (targetState != null) (slideInHorizontally { it } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut())
            else (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { it } + fadeOut())
        }, label = "runes") { ed ->
            if (ed != null) RuneEditor(ed, onDone = { editing = null })
            else Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t("RÜNLER", "RUNES"), style = display(24.sp, spacing = 4.sp))
                        val cn = Champions.name(championId)
                        if (cn.isNotBlank()) Text(cn + (Positions.name(position).takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""), style = body(12.sp, RC.Gold2))
                    }
                    Box(Modifier.size(44.dp).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Close, t("Kapat", "Close"), tint = RC.Gold2)
                    }
                }
                Tabs(tab) { tab = it }
                AnimatedContent(tab, Modifier.weight(1f), transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) }, label = "tab") { t ->
                    if (t == 0) RecommendedTab(championId, position, mapId)
                    else PagesTab(onEdit = { editing = it })
                }
            }
        }
    }
}

@Composable
private fun Tabs(tab: Int, onTab: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
        val w = maxWidth / 2
        val x by animateDpAsState(w * tab, spring(stiffness = 500f), label = "tab")
        Row(Modifier.fillMaxWidth()) {
            listOf(t("ÖNERİLEN", "RECOMMENDED"), t("SAYFALARIM", "MY PAGES")).forEachIndexed { i, s ->
                Box(Modifier.weight(1f).height(36.dp).clickable { io.github.salihcimen.kite.data.LolFx.play(io.github.salihcimen.kite.data.LolFx.S.Tab); onTab(i) }, contentAlignment = Alignment.Center) {
                    Text(s, style = display(13.sp, color = if (tab == i) RC.Gold1 else RC.Grey2, spacing = 2.sp))
                }
            }
        }
        Box(Modifier.offset(x = x, y = 36.dp).width(w).height(2.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, RC.Gold2, Color.Transparent))))
        Box(Modifier.offset(y = 38.dp).fillMaxWidth().height(1.dp).background(RC.Gold5))
    }
}

// ------------------------------------------------------------------ recommended

@Composable
private fun RecommendedTab(championId: Int, position: String, mapId: Int) {
    var recs by remember { mutableStateOf<List<RecommendedPage>?>(null) }
    var applied by remember { mutableIntStateOf(-1) }
    var busy by remember { mutableIntStateOf(-1) }
    val scope = rememberCoroutineScope()
    val perks by Runes.perks.collectAsState()
    LaunchedEffect(championId, position) { recs = null; recs = Runes.recommended(championId, position, mapId) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        when {
            championId <= 0 -> Text(t("Önerileri görmek için önce bir şampiyon seç.", "Pick a champion first to see recommendations."), style = body(13.sp), modifier = Modifier.padding(8.dp))
            recs == null -> DotsText(t("Öneriler yükleniyor", "Loading recommendations"), body(13.sp, RC.Blue2), Modifier.padding(8.dp))
            recs!!.isEmpty() -> Text(t("Bu şampiyon için öneri bulunamadı.", "No recommendations for this champion."), style = body(13.sp), modifier = Modifier.padding(8.dp))
            else -> recs!!.forEachIndexed { i, r ->
                RecCard(r, perks, applied == i, busy == i) {
                    busy = i
                    scope.launch {
                        Runes.applyRecommended(r, Champions.name(championId)).onSuccess { applied = i; Remote.toast(t("Rün sayfası uygulandı", "Rune page applied")) }
                        busy = -1
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun RecCard(r: RecommendedPage, perks: Map<Int, Perk>, applied: Boolean, busy: Boolean, onApply: () -> Unit) {
    val primary = Runes.style(r.primaryPerkStyleId)
    val sub = Runes.style(r.secondaryPerkStyleId)
    val color = Runes.styleColor(r.primaryPerkStyleId)
    val ks = perks[r.perks.firstOrNull()?.id ?: 0]
    Row(
        Modifier.fillMaxWidth().goldFrame(cut = 8.dp, border = if (applied) Brush.verticalGradient(listOf(RC.Blue1, RC.Blue3)) else RC.goldBorder, glow = if (applied) RC.Blue3 else null)
            .clickable(enabled = !busy, onClick = onApply).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(62.dp).drawBehind {
            glowCircle(color.copy(alpha = 0.35f), center, size.minDimension / 2.4f, 10.dp.toPx())
            drawCircle(color.copy(alpha = 0.8f), size.minDimension / 2 - 1.dp.toPx(), style = Stroke(1.5.dp.toPx()))
        }, contentAlignment = Alignment.Center) {
            if (ks != null) AsyncImage(Remote.assetPath(ks.iconPath), ks.name, Modifier.size(56.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(ks?.name?.uppercase() ?: "", style = display(13.sp, color = RC.Gold1, spacing = 1.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (primary != null) StyleIcon(primary, 16.dp)
                Text(" ${primary?.name ?: ""}", style = body(11.sp, color))
                Text("  +  ", style = body(11.sp, RC.Grey2))
                if (sub != null) StyleIcon(sub, 16.dp)
                Text(" ${sub?.name ?: ""}", style = body(11.sp, Runes.styleColor(r.secondaryPerkStyleId)))
            }
            if (r.position.isNotBlank()) Text(Positions.name(r.position).ifBlank { r.position }, style = body(10.sp, RC.Grey2))
            Spacer(Modifier.height(5.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                r.perks.drop(1).forEach { p -> perks[p.id]?.let { AsyncImage(Remote.assetPath(it.iconPath), it.name, Modifier.size(22.dp)) } }
            }
        }
        Spacer(Modifier.width(6.dp))
        when {
            busy -> DotsText("", body(14.sp, RC.Blue2))
            applied -> Icon(Icons.Default.Check, null, tint = RC.Blue1)
            else -> Text(t("UYGULA", "APPLY"), style = display(10.sp, color = RC.Gold2))
        }
    }
}

@Composable
private fun StyleIcon(s: PerkStyle, size: Dp) {
    AsyncImage(Remote.assetPath(s.iconPath), s.name, Modifier.size(size))
}

// ------------------------------------------------------------------ my pages

@Composable
private fun PagesTab(onEdit: (PerkPage) -> Unit) {
    val pages by Runes.pages.collectAsState()
    val current by Runes.current.collectAsState()
    val perks by Runes.perks.collectAsState()
    val styles by Runes.styles.collectAsState()
    val scope = rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf<PerkPage?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        pages.forEach { p ->
            val isCur = p.id == current?.id
            val color = Runes.styleColor(p.primaryStyleId)
            Row(
                Modifier.fillMaxWidth().goldFrame(cut = 6.dp, border = if (isCur) RC.goldBorderBright else Brush.verticalGradient(listOf(RC.Gold5, RC.Gold5)), glow = if (isCur) RC.Gold4 else null)
                    .clickable { scope.launch { Runes.select(p.id) } }.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val ks = perks[p.selectedPerkIds.firstOrNull() ?: 0]
                Box(Modifier.size(44.dp).drawBehind { drawCircle(color.copy(alpha = 0.6f), size.minDimension / 2 - 1.dp.toPx(), style = Stroke(1.dp.toPx())) }, contentAlignment = Alignment.Center) {
                    if (ks != null) AsyncImage(Remote.assetPath(ks.iconPath), null, Modifier.size(40.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.name, style = display(13.sp, color = if (isCur) RC.Gold1 else RC.Gold2, spacing = 0.5.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Runes.style(p.primaryStyleId)?.let { StyleIcon(it, 14.dp) }
                        Spacer(Modifier.width(3.dp))
                        Runes.style(p.subStyleId)?.let { StyleIcon(it, 14.dp) }
                        Spacer(Modifier.width(6.dp))
                        Text(if (isCur) t("Etkin", "Active") else if (!p.isEditable) t("Otomatik", "Auto") else "", style = body(11.sp, if (isCur) RC.Blue2 else RC.Grey2))
                    }
                }
                if (p.isEditable) Box(Modifier.size(36.dp).clickable { onEdit(p) }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Edit, t("Düzenle", "Edit"), tint = RC.Gold3, modifier = Modifier.size(18.dp))
                }
                if (p.isDeletable && p.isEditable) Box(Modifier.size(36.dp).clickable { confirmDelete = p }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Delete, t("Sil", "Delete"), tint = RC.Grey2, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(6.dp))
        val canAdd by Runes.canAddPage.collectAsState()
        Row(
            Modifier.fillMaxWidth().goldFrame(cut = 6.dp, bg = null, border = Brush.verticalGradient(listOf(RC.Gold4, RC.Gold5)))
                .alpha(if (canAdd) 1f else 0.45f)
                .clickable(enabled = styles.isNotEmpty() && canAdd) {
                    val s = styles.first()
                    onEdit(PerkPage(id = 0, name = t("Yeni Sayfa", "New Page"), primaryStyleId = s.id, subStyleId = s.allowedSubStyles.firstOrNull() ?: styles.getOrNull(1)?.id ?: 0))
                }.padding(14.dp),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            if (canAdd) {
                Icon(Icons.Default.Add, null, tint = RC.Gold2)
                Text(t(" YENİ SAYFA OLUŞTUR", " CREATE NEW PAGE"), style = display(13.sp, color = RC.Gold2, spacing = 1.5.sp))
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(t("SAYFA SINIRI DOLU", "PAGE LIMIT REACHED"), style = display(13.sp, color = RC.Grey1, spacing = 1.5.sp))
                    Text(t("Mevcut bir sayfayı düzenleyebilir ya da önerilenlerden birini uygulayabilirsin", "Edit an existing page or apply one of the recommended ones"), style = body(11.sp, RC.Grey2), textAlign = TextAlign.Center)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    confirmDelete?.let { p ->
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.7f)).clickable { confirmDelete = null }, contentAlignment = Alignment.Center) {
            Column(Modifier.padding(30.dp).goldFrame(cut = 10.dp).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(t("SAYFA SİLİNSİN Mİ?", "DELETE PAGE?"), style = display(16.sp))
                Spacer(Modifier.height(6.dp))
                Text(t("\"${p.name}\" kalıcı olarak silinecek.", "\"${p.name}\" will be deleted permanently."), style = body(13.sp), textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FrameButton(t("VAZGEÇ", "CANCEL"), { confirmDelete = null })
                    FrameButton(t("SİL", "DELETE"), { scope.launch { Runes.delete(p.id) }; confirmDelete = null }, color = RC.Red)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ editor

@Composable
private fun RuneEditor(start: PerkPage, onDone: () -> Unit) {
    val styles by Runes.styles.collectAsState()
    val perks by Runes.perks.collectAsState()
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(start.name) }
    var primaryId by remember { mutableIntStateOf(start.primaryStyleId) }
    var subId by remember { mutableIntStateOf(start.subStyleId) }
    val primary = styles.firstOrNull { it.id == primaryId }
    val sub = styles.firstOrNull { it.id == subId }

    // selections: primary tree rows, secondary (at most 2, different rows), stat shards
    val mainSel = remember { mutableStateListOf<Int>().apply { addAll(List(4) { i -> start.selectedPerkIds.getOrElse(i) { 0 } }) } }
    val subSel = remember { mutableStateListOf<Int>().apply { addAll(start.selectedPerkIds.drop(4).take(2).filter { it > 0 }) } }
    val shardSel = remember { mutableStateListOf<Int>().apply { addAll(List(3) { i -> start.selectedPerkIds.getOrElse(6 + i) { 0 } }) } }
    var info by remember { mutableStateOf<Perk?>(null) }
    var saving by remember { mutableStateOf(false) }

    // clear invalid selections when the primary tree changes
    LaunchedEffect(primaryId, styles) {
        val p = styles.firstOrNull { it.id == primaryId } ?: return@LaunchedEffect
        p.mainSlots.forEachIndexed { i, s -> if (i < 4 && mainSel[i] !in s.perks) mainSel[i] = 0 }
        p.statSlots.forEachIndexed { i, s -> if (i < 3 && shardSel[i] !in s.perks) shardSel[i] = s.perks.firstOrNull() ?: 0 }
        if (subId == primaryId || (p.allowedSubStyles.isNotEmpty() && subId !in p.allowedSubStyles)) {
            subId = p.allowedSubStyles.firstOrNull() ?: styles.firstOrNull { it.id != primaryId }?.id ?: 0
        }
    }
    LaunchedEffect(subId, styles) {
        val s = styles.firstOrNull { it.id == subId } ?: return@LaunchedEffect
        val valid = s.subSlots.flatMap { it.perks }.toSet()
        subSel.removeAll { it !in valid }
    }

    val shardCount = primary?.statSlots?.size?.coerceAtMost(3) ?: 0
    val complete = mainSel.take(primary?.mainSlots?.size?.coerceAtMost(4) ?: 4).all { it > 0 } && subSel.size == 2 && shardSel.take(shardCount).all { it > 0 }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clickable(onClick = onDone), contentAlignment = Alignment.Center) { Icon(Icons.Default.Close, t("Geri", "Back"), tint = RC.Gold2) }
            BasicTextField(
                name, { name = it.take(25) }, singleLine = true, textStyle = display(17.sp, color = RC.Gold1, spacing = 1.sp),
                cursorBrush = SolidColor(RC.Blue2),
                modifier = Modifier.weight(1f).goldFrame(cut = 4.dp, border = Brush.verticalGradient(listOf(RC.Gold4, RC.Gold5))).padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(12.dp))
            SectionLabel(t("ANA YOL", "MAIN PATH"), Modifier.fillMaxWidth(), Runes.styleColor(primaryId))
            StylePicker(styles, primaryId, exclude = null) { primaryId = it }
            primary?.mainSlots?.take(4)?.forEachIndexed { row, slot ->
                PerkRow(slot.perks, perks, selected = setOf(mainSel[row]), big = row == 0, color = Runes.styleColor(primaryId),
                    onPick = { id -> mainSel[row] = id; info = perks[id] })
            }
            Spacer(Modifier.height(14.dp))
            SectionLabel(t("İKİNCİL YOL", "SECONDARY PATH"), Modifier.fillMaxWidth(), Runes.styleColor(subId))
            StylePicker(styles.filter { primary?.allowedSubStyles?.isEmpty() != false || it.id in primary.allowedSubStyles }, subId, exclude = primaryId) { subId = it }
            sub?.subSlots?.forEach { slot ->
                PerkRow(slot.perks, perks, selected = subSel.toSet(), big = false, color = Runes.styleColor(subId), onPick = { id ->
                    if (id in subSel) subSel.remove(id)
                    else {
                        subSel.removeAll { it in slot.perks }
                        if (subSel.size >= 2) subSel.removeAt(0)
                        subSel.add(id)
                    }
                    info = perks[id]
                })
            }
            if (shardCount > 0) {
                Spacer(Modifier.height(14.dp))
                SectionLabel(t("İSTATİSTİK PARÇALARI", "STAT SHARDS"), Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                primary!!.statSlots.take(3).forEachIndexed { row, slot ->
                    PerkRow(slot.perks, perks, selected = setOf(shardSel[row]), big = false, small = true, color = RC.Gold2,
                        onPick = { id -> shardSel[row] = id; info = perks[id] })
                }
            }
            Spacer(Modifier.height(20.dp))
        }
        AnimatedVisibility(info != null) {
            info?.let { p ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).goldFrame(cut = 6.dp).padding(12.dp)) {
                    Text(p.name.uppercase(), style = display(12.sp, color = RC.Gold1))
                    Text(stripTags(p.shortDesc), style = body(12.sp), maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(16.dp)) {
            HexButton(
                if (saving) t("KAYDEDİLİYOR…", "SAVING…") else t("KAYDET VE KULLAN", "SAVE AND USE"),
                {
                    saving = true
                    val sortedSub = subSel.sortedBy { id -> sub?.subSlots?.indexOfFirst { id in it.perks } ?: 0 }
                    val ids = mainSel.take(primary?.mainSlots?.size?.coerceAtMost(4) ?: 4) + sortedSub + shardSel.take(shardCount)
                    scope.launch {
                        Runes.save(start.copy(name = name, primaryStyleId = primaryId, subStyleId = subId, selectedPerkIds = ids))
                            .onSuccess { Remote.toast(t("Rün sayfası kaydedildi", "Rune page saved")); onDone() }
                        saving = false
                    }
                },
                Modifier.fillMaxWidth(), enabled = complete && !saving, style = BtnStyle.Teal, pulse = complete,
            )
        }
    }
}

private fun stripTags(s: String) = s.replace(Regex("<[^>]+>"), "").replace("&nbsp;", " ")

@Composable
private fun StylePicker(styles: List<PerkStyle>, selected: Int, exclude: Int?, onPick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        styles.forEach { s ->
            val dis = s.id == exclude
            val on = s.id == selected
            val c = Runes.styleColor(s.id)
            val sc by animateFloatAsState(if (on) 1.15f else 1f, spring(dampingRatio = 0.5f), label = "st")
            Box(
                Modifier.size(44.dp).graphicsLayer { scaleX = sc; scaleY = sc }.drawBehind {
                    if (on) glowCircle(c.copy(alpha = 0.5f), center, size.minDimension / 2.3f, 9.dp.toPx())
                    drawCircle(Brush.radialGradient(listOf(RC.Bg2, RC.Bg)))
                    drawCircle(if (on) c else RC.Gold5, size.minDimension / 2 - 1.dp.toPx(), style = Stroke(if (on) 2.dp.toPx() else 1.dp.toPx()))
                }.clip(CircleShape).clickable(enabled = !dis) { io.github.salihcimen.kite.data.LolFx.play(io.github.salihcimen.kite.data.LolFx.S.Grid); onPick(s.id) },
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(Remote.assetPath(s.iconPath), s.name, Modifier.size(28.dp), alpha = if (dis) 0.25f else if (on) 1f else 0.6f, colorFilter = if (on) null else GrayFilter)
            }
        }
    }
}

@Composable
private fun PerkRow(ids: List<Int>, perks: Map<Int, Perk>, selected: Set<Int>, big: Boolean, color: Color, small: Boolean = false, onPick: (Int) -> Unit) {
    val anySel = ids.any { it in selected }
    Row(Modifier.fillMaxWidth().padding(vertical = if (big) 8.dp else 5.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        ids.forEach { id ->
            val p = perks[id]
            val on = id in selected
            val sz = if (big) 58.dp else if (small) 34.dp else 44.dp
            val sc by animateFloatAsState(if (on) 1.1f else 1f, spring(dampingRatio = 0.45f, stiffness = 500f), label = "pk")
            Box(
                Modifier.size(sz).graphicsLayer { scaleX = sc; scaleY = sc }.drawWithContent {
                    if (on) glowCircle(color.copy(alpha = 0.55f), center, size.minDimension / 2.4f, 10.dp.toPx())
                    drawContent()
                    if (on || !big) drawCircle(if (on) color else RC.Gold5.copy(alpha = 0.7f), size.minDimension / 2 - 1.dp.toPx(), style = Stroke(if (on) 2.dp.toPx() else 1.dp.toPx()))
                }.clip(CircleShape).clickable { io.github.salihcimen.kite.data.LolFx.play(io.github.salihcimen.kite.data.LolFx.S.Grid); onPick(id) },
                contentAlignment = Alignment.Center,
            ) {
                if (p != null) AsyncImage(
                    Remote.assetPath(p.iconPath), p.name, Modifier.size(sz - if (big) 0.dp else 8.dp),
                    alpha = if (on || !anySel) 1f else 0.45f, colorFilter = if (on || (!anySel && big)) null else GrayFilter,
                )
            }
        }
    }
}

/** Short rune summary in champ select */
@Composable
fun RunePageSummary(onClick: () -> Unit) {
    val page by Runes.current.collectAsState()
    val perks by Runes.perks.collectAsState()
    LaunchedEffect(Unit) { Runes.refresh() }
    Row(
        Modifier.fillMaxWidth().goldFrame(cut = 8.dp).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val p = page
        if (p == null) {
            DotsText(t("Rün sayfası yükleniyor", "Loading rune page"), body(13.sp, RC.Blue2))
            return@Row
        }
        val ks = perks[p.selectedPerkIds.firstOrNull() ?: 0]
        if (ks != null) AsyncImage(Remote.assetPath(ks.iconPath), null, Modifier.size(48.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(p.name.uppercase(), style = display(12.sp, color = RC.Gold1, spacing = 1.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                p.selectedPerkIds.drop(1).take(5).forEach { id -> perks[id]?.let { AsyncImage(Remote.assetPath(it.iconPath), null, Modifier.size(20.dp)) } }
            }
        }
        Icon(Icons.Default.Edit, null, tint = RC.Gold3, modifier = Modifier.size(18.dp))
    }
}
