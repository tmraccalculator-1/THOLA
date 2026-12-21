package com.example.network

import com.example.engine.BotDifficulty
import com.example.engine.Card
import com.example.engine.HouseRules
import com.example.engine.Rank
import com.example.engine.RoundPhase
import com.example.engine.Suit

/**
 * Versioned pure Kotlin protocol contracts shared by LAN Wi-Fi host, LAN clients,
 * and future Ktor WebSocket server. Zero Android imports.
 */
object ProtocolVersion {
    const val CURRENT = 1
    const val DEFAULT_LAN_PORT = 45454
    const val NSD_SERVICE_TYPE = "_thullamaster._tcp."
    const val MAX_LINE_BYTES = 64 * 1024
    const val RECONNECT_WINDOW_MS = 60_000L
}

data class LanLobbySeat(
    val seatIndex: Int,
    val name: String,
    val avatarIndex: Int,
    val isBot: Boolean,
    val difficulty: BotDifficulty,
    val isHost: Boolean,
    val isReady: Boolean,
    val isConnected: Boolean
)

data class LanTrickCard(
    val seatIndex: Int,
    val cardId: String,
    val isThulla: Boolean
)

data class LanGameSnapshot(
    val sequence: Long,
    val roundInSeries: Int,
    val totalRoundsInSeries: Int,
    val trickNumber: Int,
    val phase: RoundPhase,
    val currentTurnSeat: Int,
    val ledSuit: Suit?,
    val mySeatIndex: Int,
    val myHand: List<Card>,
    val legalCardIds: List<String>,
    val takeLeftTargetSeat: Int?,
    val cardCountsBySeat: Map<Int, Int>,
    val discardCount: Int,
    val currentTrick: List<LanTrickCard>,
    val safeOrder: List<Int>,
    val bhabhiSeat: Int?,
    val thullaCountBySeat: Map<Int, Int>,
    val pickupCountBySeat: Map<Int, Int>,
    val turnSecondsTotal: Int,
    val bannerText: String?,
    val thullaBySeat: Int?,
    val thullaVictimSeat: Int?,
    val thullaCardId: String?,
    val thullaPickupCount: Int,
    val lastDiscardedWasFirst: Boolean
)

sealed interface LanClientPacket {
    val version: Int

    data class Join(
        val roomCode: String,
        val displayName: String,
        val avatarIndex: Int,
        val reconnectToken: String? = null,
        override val version: Int = ProtocolVersion.CURRENT
    ) : LanClientPacket

    data class SetReady(
        val ready: Boolean,
        override val version: Int = ProtocolVersion.CURRENT
    ) : LanClientPacket

    data class PlayCard(
        val cardId: String,
        override val version: Int = ProtocolVersion.CURRENT
    ) : LanClientPacket

    data class TakeLeftHand(
        override val version: Int = ProtocolVersion.CURRENT
    ) : LanClientPacket

    data class Chat(
        val text: String,
        override val version: Int = ProtocolVersion.CURRENT
    ) : LanClientPacket

    data class Ping(
        val sentAtMs: Long,
        override val version: Int = ProtocolVersion.CURRENT
    ) : LanClientPacket

    data class Leave(
        override val version: Int = ProtocolVersion.CURRENT
    ) : LanClientPacket
}

sealed interface LanServerPacket {
    val version: Int

    data class Welcome(
        val roomCode: String,
        val assignedSeat: Int,
        val hostSeat: Int,
        val reconnectToken: String,
        val houseRules: HouseRules,
        val reconnected: Boolean,
        override val version: Int = ProtocolVersion.CURRENT
    ) : LanServerPacket

    data class LobbyUpdate(
        val roomCode: String,
        val hostSeat: Int,
        val houseRules: HouseRules,
        val seats: List<LanLobbySeat>,
        val canStart: Boolean,
        override val version: Int = ProtocolVersion.CURRENT
    ) : LanServerPacket

    data class GameUpdate(
        val snapshot: LanGameSnapshot,
        override val version: Int = ProtocolVersion.CURRENT
    ) : LanServerPacket

    data class ChatBroadcast(
        val seatIndex: Int,
        val senderName: String,
        val text: String,
        override val version: Int = ProtocolVersion.CURRENT
    ) : LanServerPacket

    data class Pong(
        val sentAtMs: Long,
        override val version: Int = ProtocolVersion.CURRENT
    ) : LanServerPacket

    data class HostClosed(
        val reason: String,
        override val version: Int = ProtocolVersion.CURRENT
    ) : LanServerPacket

    data class ErrorNotice(
        val code: String,
        val message: String,
        override val version: Int = ProtocolVersion.CURRENT
    ) : LanServerPacket
}

/** Room code generator using unambiguous uppercase alphanumeric characters. */
object RoomCodeGenerator {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val rng = java.security.SecureRandom()

    fun generate(length: Int = 6): String = buildString(length) {
        repeat(length) {
            append(ALPHABET[rng.nextInt(ALPHABET.length)])
        }
    }

    fun normalize(raw: String): String =
        raw.trim().uppercase().filter { it.isLetterOrDigit() }.take(6)
}

/** Card ID lookup helpers (e.g. "A♠", "10♥", or ASCII aliases "AS", "10H"). */
object CardIdCodec {
    fun parse(id: String): Card? {
        val trimmed = id.trim()
        if (trimmed.length < 2) return null
        val suitChar = trimmed.last()
        val rankStr = trimmed.dropLast(1)
        val suit = when (suitChar) {
            '♠', 'S', 's' -> Suit.SPADES
            '♥', 'H', 'h' -> Suit.HEARTS
            '♣', 'C', 'c' -> Suit.CLUBS
            '♦', 'D', 'd' -> Suit.DIAMONDS
            else -> return null
        }
        val rank = Rank.entries.firstOrNull { it.label.equals(rankStr, ignoreCase = true) } ?: return null
        return Card(suit, rank)
    }
}
