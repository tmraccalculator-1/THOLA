package com.example.engine

import kotlin.random.Random

/**
 * Pure Kotlin Bot AI for Thulla (Easy, Medium, Hard).
 * Strictly operates on [PlayerObservation] so bots never cheat or peek at opponents' hands.
 */
class ThullaBot(private val random: Random = Random.Default) {

    fun chooseCard(
        observation: PlayerObservation,
        legalMoves: List<Card>,
        difficulty: BotDifficulty
    ): Card {
        require(legalMoves.isNotEmpty()) { "Bot has no legal moves" }
        if (legalMoves.size == 1) return legalMoves.first()

        return when (difficulty) {
            BotDifficulty.EASY -> legalMoves[random.nextInt(legalMoves.size)]
            BotDifficulty.MEDIUM -> chooseMedium(observation, legalMoves)
            BotDifficulty.HARD -> chooseHard(observation, legalMoves)
        }
    }

    private fun chooseMedium(obs: PlayerObservation, legal: List<Card>): Card {
        val ledSuit = obs.ledSuit
        // Leading
        if (ledSuit == null) {
            val bySuit = legal.groupBy { it.suit }
            // Prefer leading low card from our longest suit to reduce risk
            val safestSuit = bySuit.maxByOrNull { (_, cards) -> cards.size }?.value ?: legal
            return safestSuit.minBy { it.rank.value }
        }

        val isThullaPlay = legal.first().suit != ledSuit
        if (isThullaPlay) {
            // Dump the highest dangerous card from our shortest suit (creating voids!)
            val bySuit = legal.groupBy { it.suit }
            return legal.maxBy { card ->
                val suitCount = bySuit[card.suit]?.size ?: 1
                card.rank.value * 10 + (14 - suitCount)
            }
        }

        // First trick has no pickup — shed our highest legal card safely!
        if (obs.trickNumber == 1) {
            return legal.maxBy { it.rank.value }
        }

        // Following suit in trick 2+: try to duck under current highest if possible
        val currentHigh = obs.currentTrick.filter { it.card.suit == ledSuit }.maxOfOrNull { it.card.rank.value } ?: 0
        val duckers = legal.filter { it.rank.value < currentHigh }
        return if (duckers.isNotEmpty()) {
            // Play highest card that still ducks under current winner
            duckers.maxBy { it.rank.value }
        } else {
            // Forced to take lead/risk: play lowest winning card to conserve control or minimize exposure
            legal.minBy { it.rank.value }
        }
    }

    private fun chooseHard(obs: PlayerObservation, legal: List<Card>): Card {
        val ledSuit = obs.ledSuit
        val seenCards = (obs.discardPile + obs.currentTrick.map { it.card } + obs.myHand).toSet()
        val activeOpponents = obs.seats
            .map { it.seatIndex }
            .filter { it != obs.seatIndex && it !in obs.safeOrder && (obs.cardCounts[it] ?: 0) > 0 }

        // Leading
        if (ledSuit == null) {
            val bySuit = legal.groupBy { it.suit }
            // Score each card for safety: avoid suits where an opponent is known void!
            return legal.minBy { card ->
                val suit = card.suit
                val knownVoidOpponents = activeOpponents.count { opp ->
                    suit in obs.voidSuitsBySeat[opp].orEmpty()
                }
                val higherUnseen = Rank.entries.count { rank ->
                    rank.value > card.rank.value && Card(suit, rank) !in seenCards
                }
                val suitLength = bySuit[suit]?.size ?: 1
                // Penalize heavily if opponents are void and we have high card
                val voidRisk = knownVoidOpponents * (card.rank.value * 8 + if (higherUnseen == 0) 80 else 0)
                val highLeadRisk = if (higherUnseen == 0) 55 else 0
                val lowSuitBonus = -suitLength * 6
                val lowCardPreference = card.rank.value * 3
                voidRisk + highLeadRisk + lowCardPreference + lowSuitBonus
            }
        }

        val isThullaPlay = legal.first().suit != ledSuit
        if (isThullaPlay) {
            // Strategic Thulla: shed the highest single/high card from a suit with fewest unseen higher cards
            val bySuit = legal.groupBy { it.suit }
            return legal.maxBy { card ->
                val higherUnseen = Rank.entries.count { rank ->
                    rank.value > card.rank.value && Card(card.suit, rank) !in seenCards
                }
                val suitCount = bySuit[card.suit]?.size ?: 1
                val bossPenalty = if (higherUnseen == 0) 60 else 0
                val shortSuitBonus = if (suitCount == 1) 35 else (6 - suitCount).coerceAtLeast(0) * 8
                card.rank.value * 10 + bossPenalty + shortSuitBonus
            }
        }

        // First trick: zero pickup penalty — shed highest card immediately!
        if (obs.trickNumber == 1) {
            return legal.maxBy { it.rank.value }
        }

        // Following suit in trick 2+
        val currentHigh = obs.currentTrick.filter { it.card.suit == ledSuit }.maxOfOrNull { it.card.rank.value } ?: 0
        val alreadyPlayedSeats = obs.currentTrick.map { it.seatIndex }.toSet()
        val remainingOpponents = activeOpponents.filter { it !in alreadyPlayedSeats }
        val remainingHasKnownVoid = remainingOpponents.any { opp ->
            ledSuit in obs.voidSuitsBySeat[opp].orEmpty()
        }

        val duckers = legal.filter { it.rank.value < currentHigh }
        if (duckers.isNotEmpty()) {
            // Shed highest card safely below the current highest
            return duckers.maxBy { it.rank.value }
        }

        // We would currently be highest in this trick.
        // If someone left is already known void in this suit, dump our lowest card (can't avoid pickup unless someone overtakes)
        return if (remainingHasKnownVoid) {
            legal.minBy { it.rank.value }
        } else if (remainingOpponents.isEmpty()) {
            // Last to act with no Thulla! Safe to shed our HIGHEST card so we get rid of it cleanly!
            legal.maxBy { it.rank.value }
        } else {
            // Others still to play: play lowest card to stay low and invite someone else to take lead
            legal.minBy { it.rank.value }
        }
    }
}
