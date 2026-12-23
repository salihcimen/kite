package io.github.salihcimen.kite.data

import kotlinx.serialization.Serializable

@Serializable
data class Summoner(
    val gameName: String = "",
    val tagLine: String = "",
    val displayName: String = "",
    val summonerLevel: Int = 0,
    val profileIconId: Int = 0,
    val puuid: String = "",
    val percentCompleteForNextLevel: Int = 0,
) {
    val name get() = gameName.ifBlank { displayName }
}

@Serializable
data class ReadyCheck(
    val state: String = "",
    val playerResponse: String = "",
    val timer: Double = 0.0,
    val declinerIds: List<Long> = emptyList(),
    val dodgeWarning: String = "",
)

@Serializable
data class SearchState(
    val searchState: String = "",
    val timeInQueue: Double = 0.0,
    val estimatedQueueTime: Double = 0.0,
    val isCurrentlyInQueue: Boolean = false,
)

@Serializable
data class GameConfig(
    val queueId: Int = 0,
    val gameMode: String = "",
    val showPositionSelector: Boolean = false,
    val isCustom: Boolean = false,
    val customLobbyName: String = "",
    val mapId: Int = 11,
    val maxTeamSize: Int = 5,
    val pickType: String = "",
    val customMutatorName: String = "",
    val customTeam100: List<LobbyMember> = emptyList(),
    val customTeam200: List<LobbyMember> = emptyList(),
)

@Serializable
data class LobbyMember(
    val puuid: String = "",
    val gameName: String = "",
    val tagLine: String = "",
    val summonerName: String = "",
    val summonerIconId: Int = 0,
    val summonerLevel: Int = 0,
    val isLeader: Boolean = false,
    val isBot: Boolean = false,
    val firstPositionPreference: String = "",
    val secondPositionPreference: String = "",
    val summonerId: Long = 0,
    val botChampionId: Int = 0,
    val botDifficulty: String = "",
    val botUuid: String = "",
    val botPosition: String = "",
    val summonerInternalName: String = "",
) {
    val name get() = gameName.ifBlank { summonerName }
}

@Serializable
data class Lobby(
    val gameConfig: GameConfig = GameConfig(),
    val localMember: LobbyMember? = null,
    val members: List<LobbyMember> = emptyList(),
    val canStartActivity: Boolean = false,
)

@Serializable
data class QueueInfo(val id: Int = 0, val description: String = "", val gameMode: String = "")

@Serializable
data class ChampionSelection(val championId: Int = 0, val puuid: String = "")

@Serializable
data class GameData(
    val queue: QueueInfo = QueueInfo(),
    val playerChampionSelections: List<ChampionSelection> = emptyList(),
)

@Serializable
data class MapInfo(val id: Int = 0, val name: String = "", val gameMode: String = "")

@Serializable
data class GameflowSession(val gameData: GameData = GameData(), val map: MapInfo? = null) {
    /** Map name in the app's language for the common maps, otherwise the client's own name */
    val mapName: String get() {
        val id = map?.id ?: 0
        val mode = gameData.queue.gameMode.ifBlank { map?.gameMode.orEmpty() }
        return when {
            id == 11 || id == 0 && mode in setOf("CLASSIC", "SWIFTPLAY", "URF") -> t("Sihirdar Vadisi", "Summoner's Rift")
            id == 12 || id == 0 && mode in setOf("ARAM", "KIWI") -> t("Sonsuz Uçurum", "Howling Abyss")
            id == 30 || mode == "CHERRY" -> "Arena"
            else -> map?.name.orEmpty()
        }
    }
}

// ------------------------------------------------------------------ champ select

@Serializable
data class TeamMember(
    val cellId: Int = -1,
    val championId: Int = 0,
    val championPickIntent: Int = 0,
    val assignedPosition: String = "",
    val puuid: String = "",
    val gameName: String = "",
    val tagLine: String = "",
    val team: Int = 0,
    // the LCU sometimes returns uint64 max for an empty spell; Long overflows, Double is safe
    val spell1Id: Double = 0.0,
    val spell2Id: Double = 0.0,
    val selectedSkinId: Int = 0,
    val nameVisibilityType: String = "",
)

@Serializable
data class CsAction(
    val id: Int = 0,
    val actorCellId: Int = -1,
    val championId: Int = 0,
    val completed: Boolean = false,
    val isAllyAction: Boolean = false,
    val isInProgress: Boolean = false,
    val type: String = "",
)

@Serializable
data class CsBans(val myTeamBans: List<Int> = emptyList(), val theirTeamBans: List<Int> = emptyList())

@Serializable
data class CsTimer(
    val phase: String = "",
    val adjustedTimeLeftInPhase: Long = 0,
    val totalTimeInPhase: Long = 0,
    val isInfinite: Boolean = false,
)

@Serializable
data class SwapOffer(val id: Int = 0, val cellId: Int = -1, val state: String = "")

@Serializable
data class BenchChampion(val championId: Int = 0)

@Serializable
data class ChampSelectSession(
    val gameId: Long = 0,
    val localPlayerCellId: Int = -1,
    val isSpectating: Boolean = false,
    val myTeam: List<TeamMember> = emptyList(),
    val theirTeam: List<TeamMember> = emptyList(),
    val actions: List<List<CsAction>> = emptyList(),
    val bans: CsBans = CsBans(),
    val timer: CsTimer = CsTimer(),
    val trades: List<SwapOffer> = emptyList(),
    val pickOrderSwaps: List<SwapOffer> = emptyList(),
    val positionSwaps: List<SwapOffer> = emptyList(),
    val benchEnabled: Boolean = false,
    val benchChampions: List<BenchChampion> = emptyList(),
)

@Serializable
data class BridgeSettings(
    val autoAccept: Boolean = false,
    val auto: AutoConfig = AutoConfig(),
    val today: Today? = null,
)

// ------------------------------------------------------------------ automation (runs in the bridge)
/** byRole off: champs for every role. On: roles[my role], then champs ("All roles") */
@Serializable data class AutoBan(val on: Boolean = false, val byRole: Boolean = false, val champs: List<Int> = emptyList(), val roles: Map<String, List<Int>> = emptyMap())
@Serializable data class AutoPick(val on: Boolean = false, val lock: Boolean = true, val roles: Map<String, List<Int>> = emptyMap()) {
    fun list(role: String) = roles[role].orEmpty()
}
@Serializable data class CustomRune(val primaryStyleId: Int = 0, val subStyleId: Int = 0, val selectedPerkIds: List<Int> = emptyList())
@Serializable data class AutoConfig(
    val ban: AutoBan = AutoBan(),
    val pick: AutoPick = AutoPick(),
    val runes: Boolean = false,
    val runeMode: String = "recommended", // "custom": the page made for the champion
    val customRunes: Map<String, CustomRune> = emptyMap(),
    val spells: Boolean = false,
    val spellMode: String = "recommended", // "custom": spells chosen per role
    val customSpells: Map<String, List<Int>> = emptyMap(),
    val graceMs: Int = 4000,
)

@Serializable data class AutoPlan(val actionId: Int = 0, val type: String = "", val champ: Int = 0, val ms: Int = 0)

// ------------------------------------------------------------------ today's session
@Serializable data class GameRecord(
    val t: Long = 0, val gameId: Long = 0, val queueId: Int = 0, val champ: Int = 0, val win: Boolean = false, val remake: Boolean = false,
    val k: Int = 0, val d: Int = 0, val a: Int = 0, val cs: Int = 0, val len: Int = 0,
    val lpDelta: Int? = null, val tier: String? = null, val division: String? = null, val promo: String? = null,
)
@Serializable data class Today(val wins: Int = 0, val losses: Int = 0, val lp: Int = 0, val ranked: Boolean = false, val games: List<GameRecord> = emptyList())

// ------------------------------------------------------------------ live in-game data (Live Client Data API)
@Serializable data class LiveItem(val id: Int = 0, val slot: Int = 0)
@Serializable data class LivePlayer(
    val n: String = "", val c: String = "", val cn: String = "", val team: Int = 100, val me: Boolean = false, val bot: Boolean = false,
    val pos: String = "", val lvl: Int = 1, val k: Int = 0, val d: Int = 0, val a: Int = 0, val cs: Int = 0, val ward: Int = 0,
    val items: List<LiveItem> = emptyList(), val s1: String = "", val s2: String = "", val dead: Boolean = false, val respawn: Int = 0,
)
@Serializable data class LiveEvent(val n: String = "", val t: Int = 0, val k: String = "", val dt: String = "", val st: Boolean = false, val r: String = "")
@Serializable data class LiveGame(
    val time: Int = 0, val mode: String = "", val map: Int = 0, val myTeam: Int = 100, val gold: Int = 0,
    val players: List<LivePlayer> = emptyList(), val events: List<LiveEvent> = emptyList(),
)

@Serializable
data class Champion(
    val id: Int = 0,
    val name: String = "",
    val alias: String = "",
    val roles: List<String> = emptyList(),
)

/** The combined client state the phone sees. *At fields are SystemClock.elapsedRealtime() stamps. */
data class LcuState(
    val lcu: Boolean = false,
    val phase: String = "None",
    val readyCheck: ReadyCheck? = null,
    val readyCheckAt: Long = 0,
    val search: SearchState? = null,
    val searchAt: Long = 0,
    val session: ChampSelectSession? = null,
    val sessionAt: Long = 0,
    val lobby: Lobby? = null,
    val summoner: Summoner? = null,
    val gameflow: GameflowSession? = null,
    val chat: ChatState? = null,
    val mock: Boolean = false,
    val live: LiveGame? = null,
    /** Automatic ban/pick planned by the bridge (countdown banner) */
    val autoPlan: AutoPlan? = null,
    val autoPlanAt: Long = 0,
    /** when the live data arrived (elapsedRealtime), to advance the game clock in between */
    val liveAt: Long = 0,
)

@Serializable
data class ChatMsg(
    val id: String = "",
    val body: String = "",
    val type: String = "groupchat",
    val fromPuuid: String = "",
    val fromName: String = "",
    val ts: Long = 0,
)

@Serializable
data class ChatState(val id: String = "", val type: String = "", val messages: List<ChatMsg> = emptyList())

@Serializable
data class SummonerSpell(
    val id: Long = 0,
    val name: String = "",
    val description: String = "",
    val summonerLevel: Int = 0,
    val cooldown: Int = 0,
    val gameModes: List<String> = emptyList(),
    val iconPath: String = "",
)

object Queues {
    fun name(id: Int, fallback: String = ""): String = when (id) {
        400 -> t("Seçmeli Normal", "Normal Draft")
        420 -> t("Dereceli Tek/Çift", "Ranked Solo/Duo")
        440 -> t("Dereceli Esnek", "Ranked Flex")
        430 -> t("Kör Seçim", "Blind Pick")
        450 -> "ARAM"
        2400 -> t("ARAM: Şamata", "ARAM: Mayhem")
        480 -> t("Tam Gaz", "Swiftplay")
        490 -> t("Hızlı Oyun", "Quickplay")
        700 -> "Clash"
        830, 840, 850, 870, 880, 890 -> t("Yapay Zekâya Karşı", "Co-op vs. AI")
        1700 -> "Arena"
        3140, PRACTICE -> t("Antrenman Aracı", "Practice Tool")
        1900 -> "URF"
        else -> fallback.ifBlank { if (id > 0) t("Kuyruk $id", "Queue $id") else t("Özel Oyun", "Custom Game") }
    }

    data class Option(val id: Int, val name: String, val sub: String)

    /** Not a queue: the single-player Practice Tool custom lobby. */
    const val PRACTICE = -3140

    val options = listOf(
        Option(420, t("Dereceli Tek/Çift", "Ranked Solo/Duo"), t("Sihirdar Vadisi · Seçmeli", "Summoner's Rift · Draft")),
        Option(440, t("Dereceli Esnek", "Ranked Flex"), t("Sihirdar Vadisi · Seçmeli", "Summoner's Rift · Draft")),
        Option(400, t("Seçmeli Normal", "Normal Draft"), t("Sihirdar Vadisi · Seçmeli", "Summoner's Rift · Draft")),
        Option(480, t("Tam Gaz", "Swiftplay"), t("Sihirdar Vadisi · Hızlı", "Summoner's Rift · Fast")),
        Option(450, "ARAM", t("Sonsuz Uçurum", "Howling Abyss")),
        Option(2400, t("ARAM: Şamata", "ARAM: Mayhem"), t("Sonsuz Uçurum · Güçlendirmeli", "Howling Abyss · Augments")),
        Option(PRACTICE, t("Antrenman Aracı", "Practice Tool"), t("Sihirdar Vadisi · Özel oyun", "Summoner's Rift · Custom")),
    )
}

object Positions {
    fun short(p: String) = when (p.lowercase()) {
        "top" -> t("ÜST", "TOP"); "jungle" -> t("ORMAN", "JUNGLE"); "middle", "mid" -> t("ORTA", "MID"); "bottom" -> t("ALT", "BOT"); "utility", "support" -> t("DESTEK", "SUPPORT"); else -> ""
    }

    fun name(p: String) = when (p.lowercase()) {
        "top" -> t("Üst Koridor", "Top Lane")
        "jungle" -> t("Orman", "Jungle")
        "middle", "mid" -> t("Orta Koridor", "Middle Lane")
        "bottom" -> t("Alt Koridor", "Bottom Lane")
        "utility", "support" -> t("Destek", "Support")
        else -> ""
    }
}

object Roles {
    val all = listOf("assassin", "fighter", "mage", "marksman", "support", "tank")
    fun name(r: String) = when (r) {
        "assassin" -> t("Suikastçı", "Assassin")
        "fighter" -> t("Dövüşçü", "Fighter")
        "mage" -> t("Büyücü", "Mage")
        "marksman" -> t("Nişancı", "Marksman")
        "support" -> t("Destek", "Support")
        "tank" -> "Tank"
        else -> r
    }
}
