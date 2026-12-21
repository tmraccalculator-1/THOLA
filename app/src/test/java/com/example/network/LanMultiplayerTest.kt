package com.example.network

import com.example.engine.BotDifficulty
import com.example.engine.Card
import com.example.engine.HouseRules
import com.example.engine.Rank
import com.example.engine.RoundPhase
import com.example.engine.Suit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LanMultiplayerTest {

    @Test
    fun `wire codec round trips client and server packets with unicode emojis and delimiters`() {
        val join = LanClientPacket.Join("AB12CD", "Ali|Khan;🔥", 3, "tok_xyz")
        assertEquals(join, LanWireCodec.decodeClient(LanWireCodec.encodeClient(join)))

        val chat = LanClientPacket.Chat("THULLA! 😂 | ; ,")
        assertEquals(chat, LanWireCodec.decodeClient(LanWireCodec.encodeClient(chat)))

        val welcome = LanServerPacket.Welcome(
            roomCode = "AB12CD",
            assignedSeat = 2,
            hostSeat = 0,
            reconnectToken = "secret_tok",
            houseRules = HouseRules(takeLeftHandEnabled = true, turnTimerSeconds = 45, totalRounds = 3),
            reconnected = true
        )
        assertEquals(welcome, LanWireCodec.decodeServer(LanWireCodec.encodeServer(welcome)))

        val snap = LanGameSnapshot(
            sequence = 7L,
            roundInSeries = 1,
            totalRoundsInSeries = 3,
            trickNumber = 2,
            phase = RoundPhase.IN_PROGRESS,
            currentTurnSeat = 1,
            ledSuit = Suit.HEARTS,
            mySeatIndex = 1,
            myHand = listOf(Card.ACE_OF_SPADES, Card(Suit.HEARTS, Rank.TEN)),
            legalCardIds = listOf("10♥"),
            takeLeftTargetSeat = 0,
            cardCountsBySeat = mapOf(0 to 12, 1 to 2, 2 to 10),
            discardCount = 28,
            currentTrick = listOf(LanTrickCard(0, "K♥", false), LanTrickCard(2, "2♠", true)),
            safeOrder = emptyList(),
            bhabhiSeat = null,
            thullaCountBySeat = mapOf(0 to 0, 1 to 1, 2 to 2),
            pickupCountBySeat = mapOf(0 to 3, 1 to 0, 2 to 0),
            turnSecondsTotal = 30,
            bannerText = "THULLA! 🔥",
            thullaBySeat = 2,
            thullaVictimSeat = 0,
            thullaCardId = "2♠",
            thullaPickupCount = 2,
            lastDiscardedWasFirst = false
        )
        val gameUpdate = LanServerPacket.GameUpdate(snap)
        assertEquals(gameUpdate, LanWireCodec.decodeServer(LanWireCodec.encodeServer(gameUpdate)))

        // Reject oversized line safely
        assertNull(LanWireCodec.decodeClient("C_CHAT|1|" + "a".repeat(ProtocolVersion.MAX_LINE_BYTES + 10)))
    }

    @Test
    fun `host server and two tcp clients join deal hidden hands play move chat and reconnect`() = runBlocking {
        val host = LanHostServer(
            hostName = "HostPlayer",
            hostAvatarIndex = 0,
            initialRules = HouseRules(turnTimerSeconds = 30, totalRounds = 1),
            port = 0, // OS-assigned ephemeral port for reliable CI testing
            botDelayMs = 150L
        )
        val port = host.start().getOrThrow()
        val client1 = LanRoomClient()
        val client2 = LanRoomClient()
        val badClient = LanRoomClient()

        try {
            // Wrong room code must be rejected
            badClient.connect("127.0.0.1", port, "ZZZZZZ", "Intruder", 1)
            val errState = withTimeout(5_000) {
                badClient.connectionState.first { it is LanConnectionState.Error }
            }
            assertTrue(errState is LanConnectionState.Error)

            // Valid clients join seats 1 and 2
            client1.connect("127.0.0.1", port, host.roomCode, "Hamza", 1)
            client2.connect("127.0.0.1", port, host.roomCode, "Ayesha", 2)

            withTimeout(5_000) {
                host.lobbyState.first { it.seats.size == 3 && it.canStart }
            }
            val conn1 = withTimeout(5_000) {
                client1.connectionState.first { it is LanConnectionState.Connected }
            } as LanConnectionState.Connected
            val conn2 = withTimeout(5_000) {
                client2.connectionState.first { it is LanConnectionState.Connected }
            } as LanConnectionState.Connected

            assertEquals(setOf(1, 2), setOf(conn1.seatIndex, conn2.seatIndex))

            // Start match -> verify hidden-information card secrecy across all 3 seats
            assertTrue(host.hostStartRound(resetSeries = true))
            val hSnap = withTimeout(5_000) { host.hostGameSnapshot.first { it != null } }!!
            val c1Snap = withTimeout(5_000) { client1.gameSnapshot.first { it != null } }!!
            val c2Snap = withTimeout(5_000) { client2.gameSnapshot.first { it != null } }!!

            val allCards = hSnap.myHand + c1Snap.myHand + c2Snap.myHand
            assertEquals("Total dealt cards must be 52", 52, allCards.size)
            assertEquals("All 52 cards must be unique (no leaks/dupes)", 52, allCards.toSet().size)
            assertEquals(listOf(18, 17, 17), listOf(hSnap.myHand.size, c1Snap.myHand.size, c2Snap.myHand.size).sortedDescending())

            // Verify profanity-filtered chat relay reaches client1
            client2.sendChat("You stupid legend!")
            val relayed = withTimeout(5_000) { client1.chatFeed.first() }
            assertEquals("You *** legend!", relayed.text)

            // Verify first legal move (A♠) advances turn on all clients
            val starter = hSnap.currentTurnSeat
            when (starter) {
                0 -> host.hostPlayCard(Card.ACE_OF_SPADES)
                conn1.seatIndex -> client1.sendPlayCard(Card.ACE_OF_SPADES)
                conn2.seatIndex -> client2.sendPlayCard(Card.ACE_OF_SPADES)
            }
            val afterPlayHost = withTimeout(5_000) {
                host.hostGameSnapshot.first { it != null && it.currentTrick.size == 1 }
            }!!
            assertEquals((starter + 1) % 3, afterPlayHost.currentTurnSeat)

            // Verify token-based reconnect restores client1's exact seat and hand
            client1.disconnect(sendLeave = false)
            delay(180L)
            assertTrue(client1.reconnect())
            val reconnected = withTimeout(5_000) {
                client1.connectionState.first { it is LanConnectionState.Connected }
            } as LanConnectionState.Connected
            assertEquals(conn1.seatIndex, reconnected.seatIndex)
            val snapAfterReconnect = withTimeout(5_000) {
                client1.gameSnapshot.first { it != null && it.currentTrick.size == 1 }
            }
            assertNotNull(snapAfterReconnect)
            assertEquals(conn1.seatIndex, snapAfterReconnect!!.mySeatIndex)
        } finally {
            badClient.release()
            client1.release()
            client2.release()
            host.stop()
        }
    }
}
