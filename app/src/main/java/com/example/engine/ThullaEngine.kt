package com.example.engine

import kotlin.random.Random

/**
 * Authoritative, deterministic-when-seeded pure Kotlin rules engine for Pakistani Thulla (Bhabhi).
 * Zero Android imports — reusable by Android client, LAN Wi-Fi host, and Ktor server.
 */
class ThullaEngine(private val random: Random = Random.Default) {

    fun startNewRound(
        seats: List<PlayerSeat>,
        houseRules: HouseRules = HouseRules(),
        deckOverride: List<Card>? = null
    ): MoveOutcome {
        require(seats.size in 3..6) { "Thulla requires 3 to 6 players, got ${seats.size}" }
        val deck = deckOverride ?: Card.standardDeck().shuffled(random)
        require(deck.size == 52 && deck.toSet().size == 52) { "Deck must contain 52 unique cards" }

        val hands = mutableMapOf<Int, MutableList<Card>>()
        seats.forEach { hands[it.seatIndex] = mutableListOf() }

        // Deal one card at a time counter-clockwise
        deck.forEachIndexed { index, card ->
            val seat = seats[index % seats.size].seatIndex
            hands.getValue(seat).add(card)
        }

        val sortedHands = hands.mapValues { (_, cards) -> cards.sorted() }
        val starterSeat = sortedHands.entries.first { (_, cards) -> Card.ACE_OF_SPADES in cards }.key

        val events = listOf(GameEvent.RoundStarted(starterSeat = starterSeat, playerCount = seats.size))
        val state = GameState(
            seats = seats,
            hands = sortedHands,
            currentTurnSeat = starterSeat,
            trickNumber = 1,
            phase = RoundPhase.IN_PROGRESS,
            houseRules = houseRules,
            lastEvents = events,
            voidSuitsBySeat = seats.associate { it.seatIndex to emptySet() },
            thullaCountBySeat = seats.associate { it.seatIndex to 0 },
            pickupCountBySeat = seats.associate { it.seatIndex to 0 }
        )
        return MoveOutcome(state, events)
    }

    /** Returns the list of cards [seatIndex] may legally play right now. */
    fun getLegalMoves(state: GameState, seatIndex: Int): List<Card> {
        if (state.phase != RoundPhase.IN_PROGRESS || state.currentTurnSeat != seatIndex) {
            return emptyList()
        }
        val hand = state.handOf(seatIndex)
        if (hand.isEmpty()) return emptyList()

        // Rule: must lead the card drawn from discard pile
        if (state.mustPlayDrawnCardSeat == seatIndex && state.drawnCardToLead != null && state.drawnCardToLead in hand) {
            return listOf(state.drawnCardToLead)
        }

        // Rule: Ace of Spades holder must start trick 1 with Ace of Spades
        if (state.trickNumber == 1 && state.currentTrick.isEmpty()) {
            return if (Card.ACE_OF_SPADES in hand) listOf(Card.ACE_OF_SPADES) else hand
        }

        val ledSuit = state.ledSuit ?: return hand
        val matchingSuit = hand.filter { it.suit == ledSuit }
        return if (matchingSuit.isNotEmpty()) matchingSuit else hand
    }

    /** Returns the seat index of the player visually to the left of [seatIndex], if eligible for house rule. */
    fun getTakeLeftHandTarget(state: GameState, seatIndex: Int): Int? {
        if (!state.houseRules.takeLeftHandEnabled) return null
        if (state.phase != RoundPhase.IN_PROGRESS) return null
        if (state.currentTurnSeat != seatIndex) return null
        if (state.trickNumber == 1 && state.currentTrick.isEmpty()) return null
        if (seatIndex in state.takeHandUsedSeats) return null
        if (state.mustPlayDrawnCardSeat == seatIndex) return null

        val count = state.playerCount
        // Visually left when sitting at seat 0 facing inward with counter-clockwise order (0->1 right->...->N-1 left)
        for (step in 1 until count) {
            val candidate = (seatIndex - step + count) % count
            if (candidate != seatIndex && candidate !in state.safeOrder && state.handOf(candidate).isNotEmpty()) {
                return candidate
            }
        }
        return null
    }

    /** Optional house rule: take the left player's entire hand on your turn (once per round). */
    fun takeLeftPlayerHand(state: GameState, seatIndex: Int): MoveOutcome {
        val targetSeat = getTakeLeftHandTarget(state, seatIndex)
            ?: throw IllegalStateException("Cannot take left player's hand right now")

        val stolen = state.handOf(targetSeat)
        val newHands = state.hands.toMutableMap()
        newHands[seatIndex] = (state.handOf(seatIndex) + stolen).sorted()
        newHands[targetSeat] = emptyList()

        val events = mutableListOf<GameEvent>(
            GameEvent.LeftHandTaken(bySeat = seatIndex, fromSeat = targetSeat, cardCount = stolen.size)
        )
        val newSafe = state.safeOrder.toMutableList()
        if (targetSeat !in newSafe) {
            newSafe.add(targetSeat)
            events.add(GameEvent.PlayerSafe(seatIndex = targetSeat, safeRank = newSafe.size))
        }

        // Check if taking the hand leaves only one player holding cards
        val stillHolding = state.seats.map { it.seatIndex }.filter { it !in newSafe && newHands[it].orEmpty().isNotEmpty() }
        if (stillHolding.size <= 1) {
            val bhabhi = stillHolding.firstOrNull() ?: seatIndex
            events.add(GameEvent.RoundFinished(bhabhiSeat = bhabhi, safeOrder = newSafe, trickCount = state.trickNumber))
            val finishedState = state.copy(
                hands = newHands,
                safeOrder = newSafe,
                bhabhiSeat = bhabhi,
                phase = RoundPhase.ROUND_OVER,
                takeHandUsedSeats = state.takeHandUsedSeats + seatIndex,
                lastEvents = events
            )
            return MoveOutcome(finishedState, events)
        }

        val updated = state.copy(
            hands = newHands,
            safeOrder = newSafe,
            takeHandUsedSeats = state.takeHandUsedSeats + seatIndex,
            lastEvents = events
        )
        return MoveOutcome(updated, events)
    }

    /** Plays [card] for [seatIndex], enforcing all Thulla rules and returning updated state + emitted events. */
    fun playCard(state: GameState, seatIndex: Int, card: Card): MoveOutcome {
        require(state.phase == RoundPhase.IN_PROGRESS) { "Round is not in progress" }
        require(state.currentTurnSeat == seatIndex) { "It is seat ${state.currentTurnSeat}'s turn, not $seatIndex" }
        val legalMoves = getLegalMoves(state, seatIndex)
        require(card in legalMoves) { "Illegal card $card for seat $seatIndex. Legal: $legalMoves" }

        val events = mutableListOf<GameEvent>()
        val newHands = state.hands.toMutableMap()
        newHands[seatIndex] = state.handOf(seatIndex) - card

        val isLeading = state.currentTrick.isEmpty()
        val ledSuit = state.ledSuit ?: card.suit
        val isOffSuit = !isLeading && card.suit != ledSuit
        val isFirstTrick = state.trickNumber == 1
        val isThulla = isOffSuit && !isFirstTrick

        val newVoidSuits = state.voidSuitsBySeat.toMutableMap()
        if (isOffSuit) {
            newVoidSuits[seatIndex] = (newVoidSuits[seatIndex].orEmpty()) + ledSuit
        }

        val play = TrickPlay(seatIndex = seatIndex, card = card, isThulla = isThulla)
        val newTrick = state.currentTrick + play
        events.add(GameEvent.CardPlayed(seatIndex = seatIndex, card = card, isThulla = isThulla))

        val newThullaCounts = state.thullaCountBySeat.toMutableMap()
        if (isThulla) {
            newThullaCounts[seatIndex] = (newThullaCounts[seatIndex] ?: 0) + 1
        }

        val clearDrawnSeat = if (state.mustPlayDrawnCardSeat == seatIndex) null else state.mustPlayDrawnCardSeat
        val clearDrawnCard = if (state.mustPlayDrawnCardSeat == seatIndex) null else state.drawnCardToLead

        // Case 1: THULLA on trick 2+ -> trick ends immediately!
        if (isThulla) {
            val highestLed = newTrick.filter { it.card.suit == ledSuit }.maxBy { it.card.rank.value }
            val victimSeat = highestLed.seatIndex
            val trickCards = newTrick.map { it.card }
            newHands[victimSeat] = (newHands[victimSeat].orEmpty() + trickCards).sorted()

            val newPickups = state.pickupCountBySeat.toMutableMap()
            newPickups[victimSeat] = (newPickups[victimSeat] ?: 0) + trickCards.size

            events.add(
                GameEvent.ThullaTriggered(
                    bySeat = seatIndex,
                    card = card,
                    victimSeat = victimSeat,
                    pickedUpCards = trickCards
                )
            )

            return resolvePostTrick(
                baseState = state.copy(
                    hands = newHands,
                    currentTrick = emptyList(),
                    ledSuit = null,
                    trickNumber = state.trickNumber + 1,
                    voidSuitsBySeat = newVoidSuits,
                    thullaCountBySeat = newThullaCounts,
                    pickupCountBySeat = newPickups,
                    mustPlayDrawnCardSeat = null,
                    drawnCardToLead = null
                ),
                nextLeaderCandidate = victimSeat,
                events = events
            )
        }

        // Case 2: Determine who still needs to play in the current trick (all seats active at trick start)
        val playersAlreadyPlayed = newTrick.map { it.seatIndex }.toSet()
        val nextSeatInTrick = findNextUnplayedActiveSeat(state, seatIndex, playersAlreadyPlayed)

        if (nextSeatInTrick != null) {
            val midTrickState = state.copy(
                hands = newHands,
                currentTrick = newTrick,
                ledSuit = ledSuit,
                currentTurnSeat = nextSeatInTrick,
                voidSuitsBySeat = newVoidSuits,
                thullaCountBySeat = newThullaCounts,
                mustPlayDrawnCardSeat = clearDrawnSeat,
                drawnCardToLead = clearDrawnCard,
                lastEvents = events
            )
            return MoveOutcome(midTrickState, events)
        }

        // Case 3: Everyone active has played in this trick -> discard trick!
        val trickCards = newTrick.map { it.card }
        val newDiscard = state.discardPile + trickCards
        val highestLed = newTrick.filter { it.card.suit == ledSuit }.maxBy { it.card.rank.value }
        val winnerSeat = highestLed.seatIndex

        events.add(
            GameEvent.TrickDiscarded(
                winnerSeat = winnerSeat,
                cards = trickCards,
                wasFirstTrick = isFirstTrick
            )
        )

        return resolvePostTrick(
            baseState = state.copy(
                hands = newHands,
                currentTrick = emptyList(),
                ledSuit = null,
                discardPile = newDiscard,
                trickNumber = state.trickNumber + 1,
                voidSuitsBySeat = newVoidSuits,
                thullaCountBySeat = newThullaCounts,
                mustPlayDrawnCardSeat = null,
                drawnCardToLead = null
            ),
            nextLeaderCandidate = winnerSeat,
            events = events
        )
    }

    private fun resolvePostTrick(
        baseState: GameState,
        nextLeaderCandidate: Int,
        events: MutableList<GameEvent>
    ): MoveOutcome {
        val newHands = baseState.hands.toMutableMap()
        var newDiscard = baseState.discardPile
        val newSafe = baseState.safeOrder.toMutableList()
        var mustPlaySeat: Int? = null
        var drawnCard: Card? = null

        // Check players who now hold 0 cards — EXCEPT if nextLeaderCandidate must lead and has 0 cards,
        // they must draw 1 random card from discard pile first and stay active!
        val emptySeats = baseState.seats.map { it.seatIndex }
            .filter { it !in newSafe && newHands[it].orEmpty().isEmpty() }

        // First mark all non-leader empty seats as safe
        for (seat in emptySeats) {
            if (seat != nextLeaderCandidate) {
                newSafe.add(seat)
                events.add(GameEvent.PlayerSafe(seatIndex = seat, safeRank = newSafe.size))
            }
        }

        // Now check if round is already over (only 1 or 0 players remain besides nextLeaderCandidate)
        val remainingActive = baseState.seats.map { it.seatIndex }.filter { it !in newSafe }
        if (remainingActive.size <= 1) {
            val bhabhi = remainingActive.firstOrNull() ?: nextLeaderCandidate
            events.add(
                GameEvent.RoundFinished(
                    bhabhiSeat = bhabhi,
                    safeOrder = newSafe,
                    trickCount = baseState.trickNumber - 1
                )
            )
            return MoveOutcome(
                baseState.copy(
                    hands = newHands,
                    discardPile = newDiscard,
                    safeOrder = newSafe,
                    bhabhiSeat = bhabhi,
                    phase = RoundPhase.ROUND_OVER,
                    lastEvents = events
                ),
                events
            )
        }

        // Rule: "If a player sheds their last card but must lead the next trick,
        // they draw one random card from the discard pile and lead it."
        var finalLeader = nextLeaderCandidate
        if (newHands[nextLeaderCandidate].orEmpty().isEmpty()) {
            if (newDiscard.isNotEmpty()) {
                val pickIdx = random.nextInt(newDiscard.size)
                val drawn = newDiscard[pickIdx]
                newDiscard = newDiscard.toMutableList().also { it.removeAt(pickIdx) }
                newHands[nextLeaderCandidate] = listOf(drawn)
                mustPlaySeat = nextLeaderCandidate
                drawnCard = drawn
                events.add(GameEvent.DrewFromDiscard(seatIndex = nextLeaderCandidate, card = drawn))
            } else {
                // Defensive fallback if discard pile were somehow empty
                newSafe.add(nextLeaderCandidate)
                events.add(GameEvent.PlayerSafe(seatIndex = nextLeaderCandidate, safeRank = newSafe.size))
                val nextActive = baseState.seats.map { it.seatIndex }.filter { it !in newSafe && newHands[it].orEmpty().isNotEmpty() }
                if (nextActive.size <= 1) {
                    val bhabhi = nextActive.firstOrNull() ?: nextLeaderCandidate
                    events.add(GameEvent.RoundFinished(bhabhi, newSafe, baseState.trickNumber - 1))
                    return MoveOutcome(
                        baseState.copy(
                            hands = newHands,
                            discardPile = newDiscard,
                            safeOrder = newSafe,
                            bhabhiSeat = bhabhi,
                            phase = RoundPhase.ROUND_OVER,
                            lastEvents = events
                        ),
                        events
                    )
                }
                finalLeader = findNextActiveSeatFrom(baseState, nextLeaderCandidate, newSafe)
            }
        }

        // Double-check round end after draw
        val finalRemaining = baseState.seats.map { it.seatIndex }.filter { it !in newSafe && newHands[it].orEmpty().isNotEmpty() }
        if (finalRemaining.size <= 1) {
            val bhabhi = finalRemaining.firstOrNull() ?: finalLeader
            events.add(GameEvent.RoundFinished(bhabhi, newSafe, baseState.trickNumber - 1))
            return MoveOutcome(
                baseState.copy(
                    hands = newHands,
                    discardPile = newDiscard,
                    safeOrder = newSafe,
                    bhabhiSeat = bhabhi,
                    phase = RoundPhase.ROUND_OVER,
                    lastEvents = events
                ),
                events
            )
        }

        return MoveOutcome(
            baseState.copy(
                hands = newHands,
                discardPile = newDiscard,
                safeOrder = newSafe,
                currentTurnSeat = finalLeader,
                mustPlayDrawnCardSeat = mustPlaySeat,
                drawnCardToLead = drawnCard,
                lastEvents = events
            ),
            events
        )
    }

    /** Counter-clockwise traversal for the next active seat that hasn't played in the current trick. */
    private fun findNextUnplayedActiveSeat(
        state: GameState,
        fromSeat: Int,
        alreadyPlayed: Set<Int>
    ): Int? {
        val count = state.playerCount
        for (step in 1 until count) {
            val next = (fromSeat + step) % count
            if (next !in state.safeOrder && next !in alreadyPlayed && state.handOf(next).isNotEmpty()) {
                return next
            }
        }
        return null
    }

    private fun findNextActiveSeatFrom(state: GameState, fromSeat: Int, safeSet: List<Int>): Int {
        val count = state.playerCount
        for (step in 1 until count) {
            val next = (fromSeat + step) % count
            if (next !in safeSet) return next
        }
        return fromSeat
    }
}
