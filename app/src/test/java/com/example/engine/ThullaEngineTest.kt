package com.example.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ThullaEngineTest {

    private fun makeSeats(count: Int, difficulty: BotDifficulty = BotDifficulty.MEDIUM): List<PlayerSeat> =
        List(count) { i ->
            PlayerSeat(
                seatIndex = i,
                id = "p$i",
                name = "Player $i",
                isBot = true,
                difficulty = difficulty,
                avatarIndex = i
            )
        }

    @Test
    fun `deal counts match specification for 3 4 5 and 6 players`() {
        val engine = ThullaEngine(Random(42))
        val expected = mapOf(
            3 to listOf(18, 17, 17),
            4 to listOf(13, 13, 13, 13),
            5 to listOf(11, 11, 10, 10, 10),
            6 to listOf(9, 9, 9, 9, 8, 8)
        )
        for ((count, counts) in expected) {
            val outcome = engine.startNewRound(makeSeats(count))
            val actual = outcome.state.seats.map { outcome.state.handOf(it.seatIndex).size }.sortedDescending()
            assertEquals("Deal count mismatch for $count players", counts, actual)
            assertEquals(52, outcome.state.totalCardCount())
        }
    }

    @Test
    fun `holder of ace of spades must lead ace of spades first`() {
        val engine = ThullaEngine(Random(7))
        val state = engine.startNewRound(makeSeats(4)).state
        val starter = state.currentTurnSeat
        assertTrue(Card.ACE_OF_SPADES in state.handOf(starter))
        assertEquals(listOf(Card.ACE_OF_SPADES), engine.getLegalMoves(state, starter))
    }

    @Test
    fun `counter clockwise turn order moves seat 0 to 1 to 2`() {
        val engine = ThullaEngine(Random(1))
        val seats = makeSeats(4)
        // Put Ace of Spades at seat 0
        val deck = Card.standardDeck().toMutableList().apply {
            remove(Card.ACE_OF_SPADES)
            add(0, Card.ACE_OF_SPADES)
        }
        val s0 = engine.startNewRound(seats, deckOverride = deck).state
        assertEquals(0, s0.currentTurnSeat)
        val s1 = engine.playCard(s0, 0, Card.ACE_OF_SPADES).state
        assertEquals(1, s1.currentTurnSeat)
        val move1 = engine.getLegalMoves(s1, 1).first()
        val s2 = engine.playCard(s1, 1, move1).state
        assertEquals(2, s2.currentTurnSeat)
    }

    @Test
    fun `first trick has no pickup penalty even when off suit is played`() {
        val engine = ThullaEngine(Random(11))
        val seats = makeSeats(3)
        // Seat 0 leads Ace of Spades. Seat 1 has NO spades. Seat 2 has 2 of Spades.
        val hand0 = listOf(Card.ACE_OF_SPADES, Card(Suit.HEARTS, Rank.THREE))
        val hand1 = listOf(Card(Suit.HEARTS, Rank.KING), Card(Suit.CLUBS, Rank.FOUR))
        val hand2 = listOf(Card(Suit.SPADES, Rank.TWO), Card(Suit.DIAMONDS, Rank.FIVE))
        val baseState = GameState(
            seats = seats,
            hands = mapOf(0 to hand0, 1 to hand1, 2 to hand2),
            currentTurnSeat = 0,
            trickNumber = 1,
            phase = RoundPhase.IN_PROGRESS
        )

        val o1 = engine.playCard(baseState, 0, Card.ACE_OF_SPADES)
        val o2 = engine.playCard(o1.state, 1, Card(Suit.HEARTS, Rank.KING))
        // Off-suit on trick 1 must NOT end the trick early and must NOT trigger Thulla
        assertFalse(o2.events.any { it is GameEvent.ThullaTriggered })
        assertEquals(2, o2.state.currentTurnSeat)
        assertEquals(2, o2.state.currentTrick.size)

        val o3 = engine.playCard(o2.state, 2, Card(Suit.SPADES, Rank.TWO))
        assertTrue(o3.events.any { it is GameEvent.TrickDiscarded && it.wasFirstTrick })
        assertEquals(3, o3.state.discardPile.size)
        assertEquals(0, o3.state.currentTurnSeat) // Ace of Spades winner leads trick 2
        assertEquals(2, o3.state.trickNumber)
    }

    @Test
    fun `thulla on trick 2 ends trick immediately and highest led suit picks up all cards`() {
        val engine = ThullaEngine(Random(9))
        val seats = makeSeats(4)
        val baseState = GameState(
            seats = seats,
            hands = mapOf(
                0 to listOf(Card(Suit.HEARTS, Rank.FIVE), Card(Suit.CLUBS, Rank.TWO)),
                1 to listOf(Card(Suit.HEARTS, Rank.QUEEN), Card(Suit.CLUBS, Rank.THREE)),
                2 to listOf(Card(Suit.DIAMONDS, Rank.ACE), Card(Suit.CLUBS, Rank.FOUR)), // void in hearts!
                3 to listOf(Card(Suit.HEARTS, Rank.KING), Card(Suit.CLUBS, Rank.FIVE))
            ),
            currentTurnSeat = 0,
            trickNumber = 2,
            phase = RoundPhase.IN_PROGRESS
        )

        val o1 = engine.playCard(baseState, 0, Card(Suit.HEARTS, Rank.FIVE))
        val o2 = engine.playCard(o1.state, 1, Card(Suit.HEARTS, Rank.QUEEN))
        val o3 = engine.playCard(o2.state, 2, Card(Suit.DIAMONDS, Rank.ACE)) // THULLA!

        val thullaEvent = o3.events.filterIsInstance<GameEvent.ThullaTriggered>().firstOrNull()
        assertNotNull(thullaEvent)
        assertEquals(2, thullaEvent!!.bySeat)
        assertEquals(1, thullaEvent.victimSeat) // Seat 1 played Q♥ > 5♥; Seat 3 never got to play!
        assertEquals(3, thullaEvent.pickedUpCards.size)
        assertEquals(4, o3.state.handOf(1).size) // 1 remaining + 3 picked up
        assertEquals(1, o3.state.currentTurnSeat) // Victim leads next
        assertTrue(o3.state.currentTrick.isEmpty())
    }

    @Test
    fun `player shedding last card on winning discard draws random card from discard to lead`() {
        val engine = ThullaEngine(Random(3))
        val seats = makeSeats(3)
        val baseState = GameState(
            seats = seats,
            hands = mapOf(
                0 to listOf(Card(Suit.SPADES, Rank.KING)), // last card & will win trick!
                1 to listOf(Card(Suit.SPADES, Rank.FOUR), Card(Suit.HEARTS, Rank.SIX)),
                2 to listOf(Card(Suit.SPADES, Rank.NINE), Card(Suit.CLUBS, Rank.SEVEN))
            ),
            discardPile = listOf(Card(Suit.DIAMONDS, Rank.TWO)),
            currentTurnSeat = 0,
            trickNumber = 2,
            phase = RoundPhase.IN_PROGRESS
        )

        val o1 = engine.playCard(baseState, 0, Card(Suit.SPADES, Rank.KING))
        val o2 = engine.playCard(o1.state, 1, Card(Suit.SPADES, Rank.FOUR))
        val o3 = engine.playCard(o2.state, 2, Card(Suit.SPADES, Rank.NINE))

        assertTrue(o3.events.any { it is GameEvent.DrewFromDiscard && it.seatIndex == 0 })
        assertEquals(1, o3.state.handOf(0).size)
        assertEquals(0, o3.state.currentTurnSeat)
        assertFalse(o3.state.isSafe(0))
        // Must lead that exact drawn card
        assertEquals(listOf(o3.state.handOf(0).first()), engine.getLegalMoves(o3.state, 0))
    }

    @Test
    fun `take left player hand house rule transfers cards safely and preserves 52 cards`() {
        val engine = ThullaEngine(Random(5))
        val seats = makeSeats(4)
        val rules = HouseRules(takeLeftHandEnabled = true)
        val initial = engine.startNewRound(seats, houseRules = rules).state
        // Play first card so trick 1 is in progress
        val s1 = engine.playCard(initial, initial.currentTurnSeat, Card.ACE_OF_SPADES).state
        val actor = s1.currentTurnSeat
        val target = engine.getTakeLeftHandTarget(s1, actor)
        assertNotNull(target)
        val beforeCombined = s1.handOf(actor).size + s1.handOf(target!!).size

        val outcome = engine.takeLeftPlayerHand(s1, actor)
        assertEquals(beforeCombined, outcome.state.handOf(actor).size)
        assertEquals(0, outcome.state.handOf(target).size)
        assertTrue(outcome.state.isSafe(target))
        assertEquals(52, outcome.state.totalCardCount())
    }

    @Test
    fun `simulate 10000 bot games across 3 to 6 players with zero crashes stuck states or card errors`() {
        val rng = Random(2026)
        val engine = ThullaEngine(rng)
        val bot = ThullaBot(rng)
        val difficulties = BotDifficulty.entries
        var totalTricks = 0L
        var totalThullas = 0L

        for (gameIdx in 0 until 10_000) {
            val playerCount = 3 + (gameIdx % 4) // cycles 3, 4, 5, 6
            val takeLeftEnabled = gameIdx % 10 == 0 // stress-test house rule in 1,000 games!
            val seats = List(playerCount) { s ->
                PlayerSeat(
                    seatIndex = s,
                    id = "bot_$s",
                    name = "Bot $s",
                    isBot = true,
                    difficulty = difficulties[(gameIdx + s) % difficulties.size]
                )
            }
            var state = engine.startNewRound(seats, HouseRules(takeLeftHandEnabled = takeLeftEnabled)).state
            var moves = 0

            while (state.phase == RoundPhase.IN_PROGRESS) {
                moves++
                assertTrue("Stuck game detected at game $gameIdx after $moves moves", moves < 2000)
                assertEquals("Card conservation failed at game $gameIdx", 52, state.totalCardCount())

                val turn = state.currentTurnSeat
                // Check uniqueness of all 52 cards every 25 moves for speed
                if (moves % 25 == 0) {
                    val allCards = state.hands.values.flatten() +
                        state.currentTrick.map { it.card } +
                        state.discardPile
                    assertEquals("Duplicate or missing card in game $gameIdx", 52, allCards.toSet().size)
                }

                // Occasionally test takeLeftHand house rule
                val takeTarget = engine.getTakeLeftHandTarget(state, turn)
                if (takeTarget != null && rng.nextInt(30) == 0) {
                    val outcome = engine.takeLeftPlayerHand(state, turn)
                    state = outcome.state
                    if (state.phase == RoundPhase.ROUND_OVER) break
                }

                val legal = engine.getLegalMoves(state, turn)
                assertTrue("No legal moves in game $gameIdx for seat $turn", legal.isNotEmpty())
                val chosen = bot.chooseCard(state.observationFor(turn), legal, seats[turn].difficulty)
                val outcome = engine.playCard(state, turn, chosen)
                state = outcome.state
                if (outcome.events.any { it is GameEvent.ThullaTriggered }) totalThullas++
            }

            assertEquals(RoundPhase.ROUND_OVER, state.phase)
            assertNotNull("Bhabhi must be determined at game $gameIdx", state.bhabhiSeat)
            assertEquals("Card conservation failed at end of game $gameIdx", 52, state.totalCardCount())
            totalTricks += state.trickNumber
        }

        assertTrue("Expected positive tricks played", totalTricks > 50_000)
        assertTrue("Expected Thullas triggered across 10,000 games", totalThullas > 10_000)
    }
}
