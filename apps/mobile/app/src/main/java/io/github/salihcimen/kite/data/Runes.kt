package io.github.salihcimen.kite.data

import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

@Serializable
data class PerkPage(
    val id: Long = 0,
    val name: String = "",
    val primaryStyleId: Int = 0,
    val subStyleId: Int = 0,
    val selectedPerkIds: List<Int> = emptyList(),
    val isEditable: Boolean = true,
    val isDeletable: Boolean = true,
    val isActive: Boolean = false,
    val current: Boolean = false,
    val isValid: Boolean = true,
)

@Serializable
data class PerkSlot(val type: String = "", val slotLabel: String = "", val perks: List<Int> = emptyList())

@Serializable
data class PerkStyle(
    val id: Int = 0,
    val name: String = "",
    val iconPath: String = "",
    val slots: List<PerkSlot> = emptyList(),
    val allowedSubStyles: List<Int> = emptyList(),
) {
    val mainSlots get() = slots.filter { it.type != "kStatMod" }
    val statSlots get() = slots.filter { it.type == "kStatMod" }
    val subSlots get() = slots.filter { it.type != "kStatMod" && it.type != "kKeyStone" }
}

@Serializable
data class Perk(val id: Int = 0, val name: String = "", val iconPath: String = "", val shortDesc: String = "", val longDesc: String = "")

@Serializable
data class RecPerk(val id: Int = 0)

@Serializable
data class RecommendedPage(
    val perks: List<RecPerk> = emptyList(),
    val primaryPerkStyleId: Int = 0,
    val secondaryPerkStyleId: Int = 0,
    val position: String = "",
    val isDefaultPosition: Boolean = false,
    val isRecommendationOverride: Boolean = false,
)

/** Rune pages (LCU lol-perks API) */
object Runes {
    private val _pages = MutableStateFlow<List<PerkPage>>(emptyList())
    val pages: StateFlow<List<PerkPage>> = _pages
    private val _canAdd = MutableStateFlow(true)
    /** Whether the account can create a new custom page (/lol-perks/v1/inventory). */
    val canAddPage: StateFlow<Boolean> = _canAdd
    private val _current = MutableStateFlow<PerkPage?>(null)
    val current: StateFlow<PerkPage?> = _current
    private val _styles = MutableStateFlow<List<PerkStyle>>(emptyList())
    val styles: StateFlow<List<PerkStyle>> = _styles
    private val _perks = MutableStateFlow<Map<Int, Perk>>(emptyMap())
    val perks: StateFlow<Map<Int, Perk>> = _perks

    private const val AUTO_PREFIX = "Kite: "
    /** Name used before the rename; such pages are still treated as ours. */
    private const val OLD_PREFIX = "RR: "
    private val json get() = Remote.json

    fun style(id: Int) = _styles.value.firstOrNull { it.id == id }

    fun styleColor(id: Int): Color = when (id) {
        8000 -> Color(0xFFD8B65E)
        8100 -> Color(0xFFD44242)
        8200 -> Color(0xFF9FAAFC)
        8300 -> Color(0xFF49AAB9)
        8400 -> Color(0xFFA1D586)
        else -> Color(0xFFC8AA6E)
    }

    suspend fun refresh() {
        if (_styles.value.isEmpty()) {
            Remote.lcu("GET", "/lol-perks/v1/styles", quiet = true).onSuccess {
                _styles.value = json.decodeFromString(ListSerializer(PerkStyle.serializer()), it).sortedBy { s -> s.id }
            }
        }
        if (_perks.value.isEmpty()) {
            Remote.lcu("GET", "/lol-perks/v1/perks", quiet = true).onSuccess {
                _perks.value = json.decodeFromString(ListSerializer(Perk.serializer()), it).associateBy { p -> p.id }
            }
        }
        Remote.lcu("GET", "/lol-perks/v1/pages", quiet = true).onSuccess {
            val list = json.decodeFromString(ListSerializer(PerkPage.serializer()), it)
            _pages.value = list
            _current.value = list.firstOrNull { p -> p.current } ?: _current.value
        }
        Remote.lcu("GET", "/lol-perks/v1/currentpage", quiet = true).onSuccess {
            runCatching { _current.value = json.decodeFromString(PerkPage.serializer(), it) }
        }
        Remote.lcu("GET", "/lol-perks/v1/inventory", quiet = true).onSuccess {
            runCatching { _canAdd.value = json.parseToJsonElement(it).jsonObject["canAddCustomPage"]?.jsonPrimitive?.boolean ?: true }
        }
    }

    suspend fun recommended(championId: Int, position: String, mapId: Int): List<RecommendedPage> {
        if (championId <= 0) return emptyList()
        val pos = position.ifBlank { "none" }.lowercase()
        val r = Remote.lcu("GET", "/lol-perks/v1/recommended-pages/champion/$championId/position/$pos/map/$mapId", quiet = true)
        return r.mapCatching { json.decodeFromString(ListSerializer(RecommendedPage.serializer()), it) }.getOrDefault(emptyList())
            .filter { it.perks.size >= 6 }
    }

    suspend fun select(pageId: Long): Result<String> {
        val r = Remote.lcu("PUT", "/lol-perks/v1/currentpage", pageId.toString())
        refresh()
        return r
    }

    private fun body(p: PerkPage) = buildJsonObject {
        put("name", p.name.ifBlank { t("Rün Sayfası", "Rune Page") }.take(25))
        put("primaryStyleId", p.primaryStyleId)
        put("subStyleId", p.subStyleId)
        putJsonArray("selectedPerkIds") { p.selectedPerkIds.forEach { add(it) } }
        put("current", true)
        if (p.id != 0L) put("id", p.id)
    }.toString()

    /** Creates a new page if id=0, otherwise updates it; then makes the page active. */
    suspend fun save(p: PerkPage): Result<String> {
        val r = if (p.id == 0L) Remote.lcu("POST", "/lol-perks/v1/pages", body(p))
        else {
            val put = Remote.lcu("PUT", "/lol-perks/v1/pages/${p.id}", body(p), quiet = true)
            if (put.isSuccess) put else {
                // some client versions reject PUT: delete + create again
                Remote.lcu("DELETE", "/lol-perks/v1/pages/${p.id}", quiet = true)
                Remote.lcu("POST", "/lol-perks/v1/pages", body(p.copy(id = 0)))
            }
        }
        if (r.isSuccess) {
            runCatching { json.decodeFromString(PerkPage.serializer(), r.getOrThrow()) }.getOrNull()?.let { created ->
                if (created.id != 0L) Remote.lcu("PUT", "/lol-perks/v1/currentpage", created.id.toString(), quiet = true)
            }
        }
        refresh()
        return r
    }

    suspend fun delete(id: Long): Result<String> {
        val r = Remote.lcu("DELETE", "/lol-perks/v1/pages/$id")
        refresh()
        return r
    }

    /** Applies the recommended page: updates our own "Kite:" page, or creates a new one. */
    suspend fun applyRecommended(rec: RecommendedPage, championName: String): Result<String> {
        refresh()
        val page = PerkPage(
            name = AUTO_PREFIX + championName, primaryStyleId = rec.primaryPerkStyleId, subStyleId = rec.secondaryPerkStyleId,
            selectedPerkIds = rec.perks.map { it.id },
        )
        val mine = _pages.value.firstOrNull { it.isEditable && (it.name.startsWith(AUTO_PREFIX) || it.name.startsWith(OLD_PREFIX)) }
        if (mine != null) return save(page.copy(id = mine.id))
        val created = save(page)
        if (created.isSuccess) return created
        // page limit reached: overwrite the active editable page
        val cur = _current.value?.takeIf { it.isEditable } ?: _pages.value.firstOrNull { it.isEditable }
            ?: return created
        Remote.toast(t("Sayfa sınırı dolu — \"${cur.name}\" güncellendi", "Page limit reached — updated \"${cur.name}\""))
        return save(page.copy(id = cur.id))
    }
}
