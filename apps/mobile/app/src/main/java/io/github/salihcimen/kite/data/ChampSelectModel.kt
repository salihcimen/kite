package io.github.salihcimen.kite.data

enum class CsStage { Planning, Banning, Picking, Finalization, Starting, Unknown }

data class OfferView(val kind: SwapKind, val offer: SwapOffer)

/** Derives everything the screen needs from the raw champ select session. */
class ChampSelectModel(val s: ChampSelectSession) {
    val localCell = s.localPlayerCellId
    val actions: List<CsAction> = s.actions.flatten()
    val me: TeamMember? = s.myTeam.firstOrNull { it.cellId == localCell }

    // During planning the client shows the ban action as "isInProgress"; nobody counts as on turn
    private val currentGroup: List<CsAction> = if (s.timer.phase == "PLANNING") emptyList()
        else s.actions.firstOrNull { g -> g.any { it.isInProgress && !it.completed } } ?: emptyList()
    val currentType: String = currentGroup.firstOrNull()?.type ?: ""
    val actingCells: Set<Int> = currentGroup.filter { it.isInProgress && !it.completed }.map { it.actorCellId }.toSet()

    val stage: CsStage = when (s.timer.phase) {
        "PLANNING" -> CsStage.Planning
        "BAN_PICK" -> if (currentType == "ban") CsStage.Banning else CsStage.Picking
        "FINALIZATION" -> CsStage.Finalization
        "GAME_STARTING" -> CsStage.Starting
        else -> CsStage.Unknown
    }

    /** The action I have to do right now (ban or pick) */
    // During planning the ban action looks "isInProgress" but can't be done yet, so it isn't a turn.
    val myActive: CsAction? = if (s.timer.phase == "PLANNING") null
        else actions.firstOrNull { it.actorCellId == localCell && it.isInProgress && !it.completed }
    val myPick: CsAction? = actions.lastOrNull { it.actorCellId == localCell && it.type == "pick" }
    val myBan: CsAction? = actions.firstOrNull { it.actorCellId == localCell && it.type == "ban" }
    val isMyTurn get() = myActive != null
    val myTurnIsBan get() = myActive?.type == "ban"
    val pickedAndLocked get() = myPick?.completed == true

    /** Whether an intent can be declared now */
    // As in the client: an intent can be shown until your own pick turn (planning, bans, others picking).
    val canDeclareIntent get() = myPick != null && !myPick.completed && !myPick.isInProgress &&
        stage in setOf(CsStage.Planning, CsStage.Banning, CsStage.Picking)

    val myTeamBans: List<Int> = s.bans.myTeamBans.ifEmpty {
        actions.filter { it.type == "ban" && it.completed && it.isAllyAction && it.championId > 0 }.map { it.championId }
    }
    val theirTeamBans: List<Int> = s.bans.theirTeamBans.ifEmpty {
        actions.filter { it.type == "ban" && it.completed && !it.isAllyAction && it.championId > 0 }.map { it.championId }
    }
    val banSlots: Int = actions.count { it.type == "ban" }.let { if (it == 0) 0 else (it / 2).coerceAtLeast(1) }

    val bannedIds: Set<Int> = (myTeamBans + theirTeamBans + actions.filter { it.type == "ban" && it.completed && it.championId > 0 }.map { it.championId }).toSet()

    /** Champions locked by others or hovered by allies */
    val takenIds: Set<Int> = buildSet {
        for (a in actions) if (a.type == "pick" && a.championId > 0 && a.actorCellId != localCell && (a.completed || a.isAllyAction)) add(a.championId)
        for (m in s.myTeam + s.theirTeam) if (m.cellId != localCell && m.championId > 0) add(m.championId)
    }

    fun unavailableForPick(id: Int) = id in bannedIds || id in takenIds
    fun unavailableForBan(id: Int) = id in bannedIds || (s.myTeam.any { it.cellId != localCell && it.championId == id })

    /** Ban choice for a cell (including an ally hovering a ban) */
    fun banOf(cell: Int): CsAction? = actions.firstOrNull { it.type == "ban" && it.actorCellId == cell && it.championId > 0 }

    fun pickActionOf(cell: Int): CsAction? = actions.lastOrNull { it.type == "pick" && it.actorCellId == cell }

    /** Champion and lock state to show in the row */
    /** A player with no actions, a visible name but no name: a computer (bot). */
    fun isBot(m: TeamMember): Boolean =
        m.gameName.isBlank() && m.nameVisibilityType != "HIDDEN" && m.championId > 0 && pickActionOf(m.cellId) == null

    fun displayChampion(m: TeamMember): Pair<Int, Boolean> {
        val pa = pickActionOf(m.cellId)
        // In bot/practice games bots have no pick action; their champions are assigned directly.
        val locked = pa?.completed == true || (pa == null && m.championId > 0)
        val id = when {
            m.championId > 0 -> m.championId
            pa != null && pa.championId > 0 -> pa.championId
            m.championPickIntent > 0 -> m.championPickIntent
            else -> 0
        }
        return id to (locked || stage == CsStage.Finalization && m.championId > 0)
    }

    val incoming: OfferView? = sequenceOf(
        s.trades.map { OfferView(SwapKind.Trade, it) },
        s.pickOrderSwaps.map { OfferView(SwapKind.PickOrder, it) },
        s.positionSwaps.map { OfferView(SwapKind.Position, it) },
    ).flatten().firstOrNull { it.offer.state == "RECEIVED" }

    /** Swap buttons on an ally's row (separate per kind: role, order, champion) */
    fun offersFor(cell: Int): List<OfferView> = sequenceOf(
        s.positionSwaps.map { OfferView(SwapKind.Position, it) },
        s.pickOrderSwaps.map { OfferView(SwapKind.PickOrder, it) },
        s.trades.map { OfferView(SwapKind.Trade, it) },
    ).flatten().filter { it.offer.cellId == cell && it.offer.state in setOf("AVAILABLE", "SENT") }.toList()

    /** An offer I sent that is waiting for an answer */
    val outgoing: OfferView? = sequenceOf(
        s.trades.map { OfferView(SwapKind.Trade, it) },
        s.pickOrderSwaps.map { OfferView(SwapKind.PickOrder, it) },
        s.positionSwaps.map { OfferView(SwapKind.Position, it) },
    ).flatten().firstOrNull { it.offer.state == "SENT" }

    fun member(cell: Int) = (s.myTeam + s.theirTeam).firstOrNull { it.cellId == cell }
    val isAlly: (Int) -> Boolean = { c -> s.myTeam.any { it.cellId == c } }
}
