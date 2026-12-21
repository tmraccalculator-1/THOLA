package com.example.network

import com.example.engine.BotDifficulty
import com.example.engine.Card
import com.example.engine.GameEvent
import com.example.engine.GameState
import com.example.engine.HouseRules
import com.example.engine.PlayerSeat
import com.example.engine.RoundPhase
import com.example.engine.ThullaBot
import com.example.engine.ThullaEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import kotlin.random.Random

/**
 * Authoritative pure Kotlin LAN host server for 3–6 players over Wi-Fi or phone hotspot.
 * Zero Android imports — runs the exact same [ThullaEngine] and sends strictly scoped hands.
 */
class LanHostServer(
    private val hostName: String,
    private val hostAvatarIndex: Int,
    initialRules: HouseRules = HouseRules(),
    private val port: Int = ProtocolVersion.DEFAULT_LAN_PORT,
    private val botDelayMs: Long = 650L
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val secureRandom = SecureRandom()
    private val engine = ThullaEngine(kotlin.random.Random(secureRandom.nextLong()))
    private val bot = ThullaBot(kotlin.random.Random(secureRandom.nextLong()))

    private val botNames = listOf("Hamza", "Zainab", "Bilal", "Ayesha", "Usman", "Hina")
    private val blockedWords = listOf("stupid", "idiot", "cheater", "loser")

    val roomCode: String = RoomCodeGenerator.generate(6)
    var boundPort: Int = port
        private set

    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var botTurnJob: Job? = null
    private var sequence: Long = 0L
    private var roundInSeries: Int = 1
    private var houseRules: HouseRules = initialRules
    private var currentGame: GameState? = null
    private var lastBanner: String? = null
    private var lastThulla: Triple<Int, Int, String>? = null
    private var lastThullaPickup: Int = 0
    private var lastDiscardedFirst: Boolean = false

    private class ManagedSeat(
        val seatIndex: Int,
        var name: String,
        var avatarIndex: Int,
        var isBot: Boolean,
        var difficulty: BotDifficulty,
        var isHost: Boolean,
        var isReady: Boolean,
        var isConnected: Boolean,
        var reconnectToken: String,
        var disconnectedAtMs: Long? = null,
        var writer: BufferedWriter? = null,
        var socket: Socket? = null
    ) {
        fun toLobbySeat() = LanLobbySeat(
            seatIndex = seatIndex,
            name = name,
            avatarIndex = avatarIndex,
            isBot = isBot,
            difficulty = difficulty,
            isHost = isHost,
            isReady = isReady,
            isConnected = isConnected
        )

        fun toPlayerSeat() = PlayerSeat(
            seatIndex = seatIndex,
            id = if (isBot) "bot_$seatIndex" else "lan_$seatIndex",
            name = name,
            isBot = isBot,
            difficulty = difficulty,
            avatarIndex = avatarIndex
        )
    }

    private val seats = mutableListOf(
        ManagedSeat(
            seatIndex = 0,
            name = sanitizeName(hostName),
            avatarIndex = hostAvatarIndex,
            isBot = false,
            difficulty = BotDifficulty.MEDIUM,
            isHost = true,
            isReady = true,
            isConnected = true,
            reconnectToken = generateToken()
        )
    )

    private val _lobbyState = MutableStateFlow(buildLobbyPacket())
    val lobbyState: StateFlow<LanServerPacket.LobbyUpdate> = _lobbyState.asStateFlow()

    private val _hostGameSnapshot = MutableStateFlow<LanGameSnapshot?>(null)
    val hostGameSnapshot: StateFlow<LanGameSnapshot?> = _hostGameSnapshot.asStateFlow()

    private val _chatFeed = MutableSharedFlow<LanServerPacket.ChatBroadcast>(extraBufferCapacity = 32)
    val chatFeed: SharedFlow<LanServerPacket.ChatBroadcast> = _chatFeed.asSharedFlow()

    private val _serverError = MutableStateFlow<String?>(null)
    val serverError: StateFlow<String?> = _serverError.asStateFlow()

    fun start(): Result<Int> = runCatching {
        val ss = ServerSocket(port)
        ss.reuseAddress = true
        serverSocket = ss
        boundPort = ss.localPort
        acceptJob = scope.launch { acceptLoop(ss) }
        publishLobbyLocked()
        boundPort
    }.onFailure { err ->
        _serverError.value = err.message ?: "Failed to open LAN host socket"
    }

    private suspend fun acceptLoop(ss: ServerSocket) {
        while (!ss.isClosed) {
            val client = runCatching { ss.accept() }.getOrNull() ?: break
            client.tcpNoDelay = true
            scope.launch { handleClientSocket(client) }
        }
    }

    private suspend fun handleClientSocket(socket: Socket) {
        var assignedSeatIndex: Int? = null
        val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
        val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))

        try {
            // First packet must be a valid Join packet
            val firstLine = readBoundedLine(reader) ?: return
            val join = LanWireCodec.decodeClient(firstLine) as? LanClientPacket.Join ?: run {
                sendLine(writer, LanWireCodec.encodeServer(LanServerPacket.ErrorNotice("BAD_HELLO", "Expected join packet")))
                return
            }
            if (join.version != ProtocolVersion.CURRENT) {
                sendLine(writer, LanWireCodec.encodeServer(LanServerPacket.ErrorNotice("VERSION", "Protocol mismatch")))
                return
            }
            val normalizedCode = RoomCodeGenerator.normalize(join.roomCode)
            if (normalizedCode != roomCode) {
                sendLine(writer, LanWireCodec.encodeServer(LanServerPacket.ErrorNotice("BAD_CODE", "Room code does not match")))
                return
            }

            val welcome = mutex.withLock {
                // Reconnect path within 60-second window
                val now = System.currentTimeMillis()
                val existing = if (!join.reconnectToken.isNullOrEmpty()) {
                    seats.firstOrNull {
                        !it.isBot && !it.isHost && it.reconnectToken == join.reconnectToken &&
                            (it.disconnectedAtMs == null || (now - it.disconnectedAtMs!!) <= ProtocolVersion.RECONNECT_WINDOW_MS)
                    }
                } else null

                if (existing != null) {
                    existing.isConnected = true
                    existing.disconnectedAtMs = null
                    existing.writer = writer
                    existing.socket = socket
                    assignedSeatIndex = existing.seatIndex
                    LanServerPacket.Welcome(
                        roomCode = roomCode,
                        assignedSeat = existing.seatIndex,
                        hostSeat = 0,
                        reconnectToken = existing.reconnectToken,
                        houseRules = houseRules,
                        reconnected = true
                    )
                } else {
                    if (currentGame != null && currentGame?.phase == RoundPhase.IN_PROGRESS) {
                        sendLine(
                            writer,
                            LanWireCodec.encodeServer(LanServerPacket.ErrorNotice("IN_PROGRESS", "Match already started"))
                        )
                        return
                    }
                    if (seats.size >= 6) {
                        sendLine(writer, LanWireCodec.encodeServer(LanServerPacket.ErrorNotice("FULL", "Room is full (max 6)")))
                        return
                    }
                    val newIdx = seats.size
                    val token = generateToken()
                    val seat = ManagedSeat(
                        seatIndex = newIdx,
                        name = sanitizeName(join.displayName),
                        avatarIndex = join.avatarIndex.coerceIn(0, 5),
                        isBot = false,
                        difficulty = BotDifficulty.MEDIUM,
                        isHost = false,
                        isReady = true,
                        isConnected = true,
                        reconnectToken = token,
                        writer = writer,
                        socket = socket
                    )
                    seats.add(seat)
                    assignedSeatIndex = newIdx
                    LanServerPacket.Welcome(
                        roomCode = roomCode,
                        assignedSeat = newIdx,
                        hostSeat = 0,
                        reconnectToken = token,
                        houseRules = houseRules,
                        reconnected = false
                    )
                }
            }

            sendLine(writer, LanWireCodec.encodeServer(welcome))
            mutex.withLock {
                publishLobbyLocked()
                currentGame?.let { gs ->
                    sendSnapshotToSeatLocked(welcome.assignedSeat, gs)
                }
            }

            val seatIdx = assignedSeatIndex ?: return
            while (!socket.isClosed) {
                val line = readBoundedLine(reader) ?: break
                val packet = LanWireCodec.decodeClient(line) ?: continue
                if (packet.version != ProtocolVersion.CURRENT) continue
                when (packet) {
                    is LanClientPacket.SetReady -> mutex.withLock {
                        seats.getOrNull(seatIdx)?.isReady = packet.ready
                        publishLobbyLocked()
                    }
                    is LanClientPacket.PlayCard -> handlePlayRequest(seatIdx, packet.cardId)
                    is LanClientPacket.TakeLeftHand -> handleTakeLeftRequest(seatIdx)
                    is LanClientPacket.Chat -> broadcastChat(seatIdx, packet.text)
                    is LanClientPacket.Ping -> sendLine(writer, LanWireCodec.encodeServer(LanServerPacket.Pong(packet.sentAtMs)))
                    is LanClientPacket.Leave -> break
                    is LanClientPacket.Join -> Unit
                }
            }
        } catch (_: Exception) {
            // Handled in finally block
        } finally {
            runCatching { socket.close() }
            assignedSeatIndex?.let { seatIdx ->
                mutex.withLock {
                    val s = seats.getOrNull(seatIdx)
                    if (s != null && s.socket === socket) {
                        s.isConnected = false
                        s.writer = null
                        s.socket = null
                        s.disconnectedAtMs = System.currentTimeMillis()
                        if (currentGame == null) {
                            // In lobby, remove disconnected client cleanly and re-index seats
                            seats.removeAt(seatIdx)
                            reindexLobbySeatsLocked()
                        } else {
                            // In match, keep seat reserved for 60s; bot covers turns automatically
                            scheduleBotIfNeededLocked()
                        }
                        publishLobbyLocked()
                    }
                }
            }
        }
    }

    // Host UI Actions (no loopback overhead)
    fun hostUpdateRules(rules: HouseRules) {
        scope.launch {
            mutex.withLock {
                houseRules = rules
                publishLobbyLocked()
            }
        }
    }

    fun hostAddBot(difficulty: BotDifficulty = BotDifficulty.MEDIUM) {
        scope.launch {
            mutex.withLock {
                if (currentGame != null || seats.size >= 6) return@withLock
                val idx = seats.size
                seats.add(
                    ManagedSeat(
                        seatIndex = idx,
                        name = botNames[(idx - 1).coerceAtLeast(0) % botNames.size],
                        avatarIndex = idx % 6,
                        isBot = true,
                        difficulty = difficulty,
                        isHost = false,
                        isReady = true,
                        isConnected = true,
                        reconnectToken = "bot_$idx"
                    )
                )
                publishLobbyLocked()
            }
        }
    }

    fun hostRemoveLastBot() {
        scope.launch {
            mutex.withLock {
                if (currentGame != null) return@withLock
                val idx = seats.indexOfLast { it.isBot }
                if (idx >= 0) {
                    seats.removeAt(idx)
                    reindexLobbySeatsLocked()
                    publishLobbyLocked()
                }
            }
        }
    }

    fun hostStartRound(resetSeries: Boolean = true): Boolean {
        val canRun = seats.size in 3..6 && seats.all { it.isReady || it.isBot }
        if (!canRun) return false
        scope.launch {
            mutex.withLock {
                if (seats.size !in 3..6) return@withLock
                roundInSeries = if (resetSeries) 1 else roundInSeries + 1
                // Shuffle with cryptographically secure randomness
                val secureDeck = Card.standardDeck().toMutableList().apply {
                    for (i in lastIndex downTo 1) {
                        val j = secureRandom.nextInt(i + 1)
                        val tmp = this[i]
                        this[i] = this[j]
                        this[j] = tmp
                    }
                }
                val playerSeats = seats.map { it.toPlayerSeat() }
                val outcome = engine.startNewRound(playerSeats, houseRules, deckOverride = secureDeck)
                currentGame = outcome.state
                lastThulla = null
                lastThullaPickup = 0
                lastDiscardedFirst = false
                val starterName = outcome.state.seats[outcome.state.currentTurnSeat].name
                lastBanner = "$starterName starts with A♠ — 1st Trick Safe!"
                broadcastGameStateLocked()
                scheduleBotIfNeededLocked()
            }
        }
        return true
    }

    fun hostPlayCard(card: Card) {
        scope.launch { handlePlayRequest(0, card.id) }
    }

    fun hostTakeLeftHand() {
        scope.launch { handleTakeLeftRequest(0) }
    }

    fun hostSendChat(text: String) {
        scope.launch { broadcastChat(0, text) }
    }

    fun stop() {
        botTurnJob?.cancel()
        scope.launch {
            val closedLine = LanWireCodec.encodeServer(LanServerPacket.HostClosed("Host closed the room"))
            mutex.withLock {
                seats.forEach { seat ->
                    seat.writer?.let { w -> runCatching { sendLine(w, closedLine) } }
                    runCatching { seat.socket?.close() }
                }
            }
            runCatching { serverSocket?.close() }
            scope.cancel()
        }
    }

    private suspend fun handlePlayRequest(seatIndex: Int, cardId: String) {
        val parsed = CardIdCodec.parse(cardId) ?: run {
            sendErrorToSeat(seatIndex, "BAD_CARD", "Invalid card")
            return
        }
        mutex.withLock {
            val gs = currentGame ?: return@withLock
            if (gs.phase != RoundPhase.IN_PROGRESS || gs.currentTurnSeat != seatIndex) {
                sendErrorToSeat(seatIndex, "NOT_YOUR_TURN", "Wait for your turn")
                return@withLock
            }
            val legal = engine.getLegalMoves(gs, seatIndex)
            if (parsed !in legal) {
                sendErrorToSeat(seatIndex, "ILLEGAL_MOVE", "Card cannot be played now")
                return@withLock
            }
            applyPlayLocked(seatIndex, parsed)
        }
    }

    private suspend fun handleTakeLeftRequest(seatIndex: Int) {
        mutex.withLock {
            val gs = currentGame ?: return@withLock
            val target = engine.getTakeLeftHandTarget(gs, seatIndex) ?: return@withLock
            val outcome = engine.takeLeftPlayerHand(gs, seatIndex)
            currentGame = outcome.state
            lastThulla = null
            lastThullaPickup = 0
            lastBanner = "${gs.seats[seatIndex].name} took ${gs.seats[target].name}'s hand!"
            broadcastGameStateLocked()
            scheduleBotIfNeededLocked()
        }
    }

    private fun applyPlayLocked(seatIndex: Int, card: Card) {
        val gs = currentGame ?: return
        val outcome = engine.playCard(gs, seatIndex, card)
        currentGame = outcome.state

        val thullaEvent = outcome.events.filterIsInstance<GameEvent.ThullaTriggered>().firstOrNull()
        val discardEvent = outcome.events.filterIsInstance<GameEvent.TrickDiscarded>().firstOrNull()
        val drewEvent = outcome.events.filterIsInstance<GameEvent.DrewFromDiscard>().firstOrNull()
        val finished = outcome.events.filterIsInstance<GameEvent.RoundFinished>().firstOrNull()

        when {
            thullaEvent != null -> {
                lastThulla = Triple(thullaEvent.bySeat, thullaEvent.victimSeat, thullaEvent.card.id)
                lastThullaPickup = thullaEvent.pickedUpCards.size
                lastDiscardedFirst = false
                lastBanner = "THULLA! ${outcome.state.seats[thullaEvent.victimSeat].name} picked up ${thullaEvent.pickedUpCards.size} cards"
            }
            drewEvent != null -> {
                lastThulla = null
                lastThullaPickup = 0
                lastDiscardedFirst = false
                lastBanner = "${outcome.state.seats[drewEvent.seatIndex].name} drew from discard to lead!"
            }
            discardEvent != null -> {
                lastThulla = null
                lastThullaPickup = 0
                lastDiscardedFirst = discardEvent.wasFirstTrick
                lastBanner = if (discardEvent.wasFirstTrick) {
                    "1st trick safe — discarded!"
                } else {
                    "${outcome.state.seats[discardEvent.winnerSeat].name} leads next."
                }
            }
            finished != null -> {
                lastThulla = null
                lastThullaPickup = 0
                lastBanner = "${outcome.state.seats[finished.bhabhiSeat].name} is BHABHI!"
            }
            else -> {
                lastThulla = null
                lastThullaPickup = 0
                lastDiscardedFirst = false
            }
        }

        broadcastGameStateLocked()
        scheduleBotIfNeededLocked()
    }

    private fun scheduleBotIfNeededLocked() {
        botTurnJob?.cancel()
        val gs = currentGame ?: return
        if (gs.phase != RoundPhase.IN_PROGRESS) return
        val seat = seats.getOrNull(gs.currentTurnSeat) ?: return
        val shouldBotPlay = seat.isBot || !seat.isConnected
        if (!shouldBotPlay) return

        botTurnJob = scope.launch {
            delay(botDelayMs)
            mutex.withLock {
                val cur = currentGame ?: return@withLock
                if (cur.phase != RoundPhase.IN_PROGRESS || cur.currentTurnSeat != seat.seatIndex) return@withLock
                val managed = seats.getOrNull(seat.seatIndex) ?: return@withLock
                if (!managed.isBot && managed.isConnected) return@withLock
                val legal = engine.getLegalMoves(cur, seat.seatIndex)
                if (legal.isEmpty()) return@withLock
                val chosen = bot.chooseCard(cur.observationFor(seat.seatIndex), legal, managed.difficulty)
                applyPlayLocked(seat.seatIndex, chosen)
            }
        }
    }

    private suspend fun broadcastChat(seatIndex: Int, rawText: String) {
        val cleaned = filterProfanity(rawText.trim().take(80))
        if (cleaned.isEmpty()) return
        val msg = mutex.withLock {
            val sender = seats.getOrNull(seatIndex)?.name ?: "Player"
            LanServerPacket.ChatBroadcast(seatIndex = seatIndex, senderName = sender, text = cleaned)
        }
        _chatFeed.tryEmit(msg)
        val line = LanWireCodec.encodeServer(msg)
        mutex.withLock {
            seats.forEach { s -> s.writer?.let { w -> runCatching { sendLine(w, line) } } }
        }
    }

    private fun broadcastGameStateLocked() {
        val gs = currentGame ?: return
        sequence++
        seats.forEach { seat ->
            sendSnapshotToSeatLocked(seat.seatIndex, gs)
        }
    }

    private fun sendSnapshotToSeatLocked(seatIndex: Int, gs: GameState) {
        val snapshot = LanGameSnapshot(
            sequence = sequence,
            roundInSeries = roundInSeries,
            totalRoundsInSeries = houseRules.totalRounds,
            trickNumber = gs.trickNumber,
            phase = gs.phase,
            currentTurnSeat = gs.currentTurnSeat,
            ledSuit = gs.ledSuit,
            mySeatIndex = seatIndex,
            myHand = gs.handOf(seatIndex), // strictly scoped: client NEVER sees opponents' hands!
            legalCardIds = engine.getLegalMoves(gs, seatIndex).map { it.id },
            takeLeftTargetSeat = engine.getTakeLeftHandTarget(gs, seatIndex),
            cardCountsBySeat = gs.seats.associate { it.seatIndex to gs.handOf(it.seatIndex).size },
            discardCount = gs.discardPile.size,
            currentTrick = gs.currentTrick.map { LanTrickCard(it.seatIndex, it.card.id, it.isThulla) },
            safeOrder = gs.safeOrder,
            bhabhiSeat = gs.bhabhiSeat,
            thullaCountBySeat = gs.thullaCountBySeat,
            pickupCountBySeat = gs.pickupCountBySeat,
            turnSecondsTotal = houseRules.turnTimerSeconds,
            bannerText = lastBanner,
            thullaBySeat = lastThulla?.first,
            thullaVictimSeat = lastThulla?.second,
            thullaCardId = lastThulla?.third,
            thullaPickupCount = lastThullaPickup,
            lastDiscardedWasFirst = lastDiscardedFirst
        )
        if (seatIndex == 0) {
            _hostGameSnapshot.value = snapshot
        } else {
            val w = seats.getOrNull(seatIndex)?.writer ?: return
            val line = LanWireCodec.encodeServer(LanServerPacket.GameUpdate(snapshot))
            runCatching { sendLine(w, line) }
        }
    }

    private fun sendErrorToSeat(seatIndex: Int, code: String, message: String) {
        if (seatIndex == 0) {
            _serverError.value = message
            return
        }
        val w = seats.getOrNull(seatIndex)?.writer ?: return
        runCatching { sendLine(w, LanWireCodec.encodeServer(LanServerPacket.ErrorNotice(code, message))) }
    }

    private fun publishLobbyLocked() {
        val packet = buildLobbyPacket()
        _lobbyState.value = packet
        val line = LanWireCodec.encodeServer(packet)
        seats.forEach { s ->
            if (!s.isHost) {
                s.writer?.let { w -> runCatching { sendLine(w, line) } }
            }
        }
    }

    private fun buildLobbyPacket(): LanServerPacket.LobbyUpdate = LanServerPacket.LobbyUpdate(
        roomCode = roomCode,
        hostSeat = 0,
        houseRules = houseRules,
        seats = seats.map { it.toLobbySeat() },
        canStart = seats.size in 3..6 && seats.all { it.isReady || it.isBot }
    )

    private fun reindexLobbySeatsLocked() {
        val rebuilt = seats.mapIndexed { idx, old ->
            ManagedSeat(
                seatIndex = idx,
                name = old.name,
                avatarIndex = old.avatarIndex,
                isBot = old.isBot,
                difficulty = old.difficulty,
                isHost = old.isHost,
                isReady = old.isReady,
                isConnected = old.isConnected,
                reconnectToken = old.reconnectToken,
                disconnectedAtMs = old.disconnectedAtMs,
                writer = old.writer,
                socket = old.socket
            )
        }
        seats.clear()
        seats.addAll(rebuilt)
    }

    private fun filterProfanity(text: String): String {
        var out = text
        blockedWords.forEach { w -> out = out.replace(Regex("(?i)\\b$w\\b"), "***") }
        return out
    }

    private fun sanitizeName(raw: String): String =
        raw.trim().replace("|", "").replace(";", "").take(16).ifEmpty { "Player" }

    private fun generateToken(): String {
        val bytes = ByteArray(16)
        secureRandom.nextBytes(bytes)
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    private fun sendLine(writer: BufferedWriter, line: String) {
        synchronized(writer) {
            writer.write(line)
            writer.newLine()
            writer.flush()
        }
    }

    private fun readBoundedLine(reader: BufferedReader): String? {
        val sb = StringBuilder()
        while (true) {
            val ch = reader.read()
            if (ch == -1) return if (sb.isEmpty()) null else sb.toString()
            if (ch == '\n'.code) return sb.toString().trimEnd('\r')
            if (sb.length >= ProtocolVersion.MAX_LINE_BYTES) {
                throw IllegalStateException("Incoming LAN packet exceeded size limit")
            }
            sb.append(ch.toChar())
        }
    }
}
