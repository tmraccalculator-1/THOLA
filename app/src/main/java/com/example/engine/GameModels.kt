package com.example.engine

/**
 * Configuration, player descriptors, events, and immutable game state snapshots.
 * Zero Android imports.
 */
enum class BotDifficulty(val label: String, val subtitle: String) {
    EASY("Easy", "Casual random plays"),
    MEDIUM("Medium", "Sheds high cards safely"),
    HARD("Hard", "Counts cards & plans thullas")
}

enum class RoundPhase {
    WAITING,
    DEALING,
    IN_PROGRESS,
    ROUND_OVER
}

data class HouseRules(
    val takeLeftHandEnabled: Boolean = false,
    val turnTimerSeconds: Int = 30,
    val totalRounds: Int = 1
) {
    init {
        require(turnTimerSeconds in listOf(15, 30, 45)) { "Turn timer must be 15, 30, or 45s" }
        require(totalRounds in 1..15) { "Rounds must be 1..15" }
    }
}

data class PlayerSeat(
    val seatIndex: Int,
    val id: String,
    val name: String,
    val isBot: Boolean,
    val difficulty: BotDifficulty = BotDifficulty.MEDIUM,
    val avatarIndex: Int = 0
)

data class TrickPlay(
    val seatIndex: Int,
    val card: Card,
    val isThulla: Boolean = false
)

sealed interface GameEvent {
    data class RoundStarted(val starterSeat: Int, val playerCount: Int) : GameEvent
    data class CardPlayed(val seatIndex: Int, val card: Card, val isThulla: Boolean) : GameEvent
    data class ThullaTriggered(
        val bySeat: Int,
        val card: Card,
        val victimSeat: Int,
        val pickedUpCards: List<Card>
    ) : GameEvent
    data class TrickDiscarded(val winnerSeat: Int, val cards: List<Card>, val wasFirstTrick: Boolean) : GameEvent
    data class DrewFromDiscard(val seatIndex: Int, val card: Card) : GameEvent
    data class PlayerSafe(val seatIndex: Int, val safeRank: Int) : GameEvent
    data class LeftHandTaken(val bySeat: Int, val fromSeat: Int, val cardCount: Int) : GameEvent
    data class RoundFinished(val bhabhiSeat: Int, val safeOrder: List<Int>, val trickCount: Int) : GameEvent
}

data class MoveOutcome(
    val state: GameState,
    val events: List<GameEvent>
)

data class GameState(
    val seats: List<PlayerSeat>,
    val hands: Map<Int, List<Card>>,
    val currentTrick: List<TrickPlay> = emptyList(),
    val ledSuit: Suit? = null,
    val discardPile: List<Card> = emptyList(),
    val currentTurnSeat: Int = 0,
    val trickNumber: Int = 1,
    val phase: RoundPhase = RoundPhase.IN_PROGRESS,
    val safeOrder: List<Int> = emptyList(),
    val bhabhiSeat: Int? = null,
    val houseRules: HouseRules = HouseRules(),
    val lastEvents: List<GameEvent> = emptyList(),
    val voidSuitsBySeat: Map<Int, Set<Suit>> = emptyMap(),
    val thullaCountBySeat: Map<Int, Int> = emptyMap(),
    val pickupCountBySeat: Map<Int, Int> = emptyMap(),
    val takeHandUsedSeats: Set<Int> = emptySet(),
    val mustPlayDrawnCardSeat: Int? = null,
    val drawnCardToLead: Card? = null
) {
    val playerCount: Int get() = seats.size

    fun isSafe(seatIndex: Int): Boolean = seatIndex in safeOrder

    fun handOf(seatIndex: Int): List<Card> = hands[seatIndex].orEmpty()

    fun activeSeatsWithCards(): List<Int> =
        seats.map { it.seatIndex }.filter { it !in safeOrder && handOf(it).isNotEmpty() }

    /** Total cards across all zones — must always equal 52 in a valid game. */
    fun totalCardCount(): Int =
        hands.values.sumOf { it.size } + currentTrick.size + discardPile.size

    /** Scoped observation given to bots or sent to a single client over network. */
    fun observationFor(seatIndex: Int): PlayerObservation = PlayerObservation(
        seatIndex = seatIndex,
        seats = seats,
        myHand = handOf(seatIndex),
        cardCounts = seats.associate { it.seatIndex to handOf(it.seatIndex).size },
        currentTrick = currentTrick,
        ledSuit = ledSuit,
        discardPile = discardPile,
        trickNumber = trickNumber,
        safeOrder = safeOrder,
        voidSuitsBySeat = voidSuitsBySeat,
        forcedCard = if (mustPlayDrawnCardSeat == seatIndex) drawnCardToLead else null
    )
}

/**
 * Hidden-information view: contains only what a real player sitting at [seatIndex] can know.
 */
data class PlayerObservation(
    val seatIndex: Int,
    val seats: List<PlayerSeat>,
    val myHand: List<Card>,
    val cardCounts: Map<Int, Int>,
    val currentTrick: List<TrickPlay>,
    val ledSuit: Suit?,
    val discardPile: List<Card>,
    val trickNumber: Int,
    val safeOrder: List<Int>,
    val voidSuitsBySeat: Map<Int, Set<Suit>>,
    val forcedCard: Card? = null
)
