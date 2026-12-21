package com.example.network

import com.example.engine.BotDifficulty
import com.example.engine.HouseRules
import com.example.engine.RoundPhase
import com.example.engine.Suit

/**
 * Pure Kotlin, zero-reflection line-delimited wire codec for [LanClientPacket] and [LanServerPacket].
 * Uses URL-safe Base64 encoding for arbitrary text fields (display names, chat, card symbols)
 * so delimiter injection is impossible and UTF-8 emojis survive intact.
 */
object LanWireCodec {
    private const val FIELD_SEP = '|'
    private const val ITEM_SEP = ','
    private const val KV_SEP = ':'

    private fun enc(value: String): String =
        java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(Charsets.UTF_8))

    private fun dec(value: String): String {
        if (value.isEmpty()) return ""
        return String(java.util.Base64.getUrlDecoder().decode(value), Charsets.UTF_8)
    }

    private fun encodeIntMap(map: Map<Int, Int>): String =
        map.entries.joinToString(ITEM_SEP.toString()) { "${it.key}$KV_SEP${it.value}" }

    private fun decodeIntMap(raw: String): Map<Int, Int> {
        if (raw.isEmpty()) return emptyMap()
        return raw.split(ITEM_SEP).mapNotNull { entry ->
            val parts = entry.split(KV_SEP)
            if (parts.size != 2) null else parts[0].toIntOrNull()?.let { k ->
                parts[1].toIntOrNull()?.let { v -> k to v }
            }
        }.toMap()
    }

    private fun encodeRules(rules: HouseRules): String =
        "${if (rules.takeLeftHandEnabled) 1 else 0};${rules.turnTimerSeconds};${rules.totalRounds}"

    private fun decodeRules(raw: String): HouseRules {
        val parts = raw.split(';')
        val takeLeft = parts.getOrNull(0) == "1"
        val timer = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in listOf(15, 30, 45) } ?: 30
        val rounds = parts.getOrNull(2)?.toIntOrNull()?.coerceIn(1, 15) ?: 1
        return HouseRules(takeLeftHandEnabled = takeLeft, turnTimerSeconds = timer, totalRounds = rounds)
    }

    fun encodeClient(packet: LanClientPacket): String = when (packet) {
        is LanClientPacket.Join -> listOf(
            "C_JOIN",
            packet.version.toString(),
            enc(packet.roomCode),
            enc(packet.displayName),
            packet.avatarIndex.toString(),
            enc(packet.reconnectToken.orEmpty())
        ).joinToString(FIELD_SEP.toString())

        is LanClientPacket.SetReady -> listOf(
            "C_READY",
            packet.version.toString(),
            if (packet.ready) "1" else "0"
        ).joinToString(FIELD_SEP.toString())

        is LanClientPacket.PlayCard -> listOf(
            "C_PLAY",
            packet.version.toString(),
            enc(packet.cardId)
        ).joinToString(FIELD_SEP.toString())

        is LanClientPacket.TakeLeftHand -> listOf(
            "C_TAKE",
            packet.version.toString()
        ).joinToString(FIELD_SEP.toString())

        is LanClientPacket.Chat -> listOf(
            "C_CHAT",
            packet.version.toString(),
            enc(packet.text)
        ).joinToString(FIELD_SEP.toString())

        is LanClientPacket.Ping -> listOf(
            "C_PING",
            packet.version.toString(),
            packet.sentAtMs.toString()
        ).joinToString(FIELD_SEP.toString())

        is LanClientPacket.Leave -> listOf(
            "C_LEAVE",
            packet.version.toString()
        ).joinToString(FIELD_SEP.toString())
    }

    fun decodeClient(line: String): LanClientPacket? = runCatching {
        if (line.length > ProtocolVersion.MAX_LINE_BYTES) return null
        val p = line.split(FIELD_SEP)
        if (p.size < 2) return null
        val version = p[1].toIntOrNull() ?: return null
        when (p[0]) {
            "C_JOIN" -> if (p.size >= 6) {
                LanClientPacket.Join(
                    roomCode = dec(p[2]),
                    displayName = dec(p[3]),
                    avatarIndex = p[4].toIntOrNull()?.coerceIn(0, 5) ?: 0,
                    reconnectToken = dec(p[5]).ifEmpty { null },
                    version = version
                )
            } else null

            "C_READY" -> if (p.size >= 3) {
                LanClientPacket.SetReady(ready = p[2] == "1", version = version)
            } else null

            "C_PLAY" -> if (p.size >= 3) {
                LanClientPacket.PlayCard(cardId = dec(p[2]), version = version)
            } else null

            "C_TAKE" -> LanClientPacket.TakeLeftHand(version = version)

            "C_CHAT" -> if (p.size >= 3) {
                LanClientPacket.Chat(text = dec(p[2]), version = version)
            } else null

            "C_PING" -> if (p.size >= 3) {
                LanClientPacket.Ping(sentAtMs = p[2].toLongOrNull() ?: 0L, version = version)
            } else null

            "C_LEAVE" -> LanClientPacket.Leave(version = version)
            else -> null
        }
    }.getOrNull()

    fun encodeServer(packet: LanServerPacket): String = when (packet) {
        is LanServerPacket.Welcome -> listOf(
            "S_WELCOME",
            packet.version.toString(),
            enc(packet.roomCode),
            packet.assignedSeat.toString(),
            packet.hostSeat.toString(),
            enc(packet.reconnectToken),
            encodeRules(packet.houseRules),
            if (packet.reconnected) "1" else "0"
        ).joinToString(FIELD_SEP.toString())

        is LanServerPacket.LobbyUpdate -> {
            val encodedSeats = packet.seats.joinToString(";") { s ->
                listOf(
                    s.seatIndex,
                    enc(s.name),
                    s.avatarIndex,
                    if (s.isBot) 1 else 0,
                    s.difficulty.name,
                    if (s.isHost) 1 else 0,
                    if (s.isReady) 1 else 0,
                    if (s.isConnected) 1 else 0
                ).joinToString(ITEM_SEP.toString())
            }
            listOf(
                "S_LOBBY",
                packet.version.toString(),
                enc(packet.roomCode),
                packet.hostSeat.toString(),
                encodeRules(packet.houseRules),
                if (packet.canStart) "1" else "0",
                encodedSeats
            ).joinToString(FIELD_SEP.toString())
        }

        is LanServerPacket.GameUpdate -> {
            val s = packet.snapshot
            val trickRaw = s.currentTrick.joinToString(";") { t ->
                "${t.seatIndex},${enc(t.cardId)},${if (t.isThulla) 1 else 0}"
            }
            listOf(
                "S_GAME",
                packet.version.toString(),
                s.sequence.toString(),
                s.roundInSeries.toString(),
                s.totalRoundsInSeries.toString(),
                s.trickNumber.toString(),
                s.phase.name,
                s.currentTurnSeat.toString(),
                s.ledSuit?.name.orEmpty(),
                s.mySeatIndex.toString(),
                s.myHand.joinToString(ITEM_SEP.toString()) { enc(it.id) },
                s.legalCardIds.joinToString(ITEM_SEP.toString()) { enc(it) },
                s.takeLeftTargetSeat?.toString().orEmpty(),
                encodeIntMap(s.cardCountsBySeat),
                s.discardCount.toString(),
                trickRaw,
                s.safeOrder.joinToString(ITEM_SEP.toString()),
                s.bhabhiSeat?.toString().orEmpty(),
                encodeIntMap(s.thullaCountBySeat),
                encodeIntMap(s.pickupCountBySeat),
                s.turnSecondsTotal.toString(),
                enc(s.bannerText.orEmpty()),
                s.thullaBySeat?.toString().orEmpty(),
                s.thullaVictimSeat?.toString().orEmpty(),
                enc(s.thullaCardId.orEmpty()),
                s.thullaPickupCount.toString(),
                if (s.lastDiscardedWasFirst) "1" else "0"
            ).joinToString(FIELD_SEP.toString())
        }

        is LanServerPacket.ChatBroadcast -> listOf(
            "S_CHAT",
            packet.version.toString(),
            packet.seatIndex.toString(),
            enc(packet.senderName),
            enc(packet.text)
        ).joinToString(FIELD_SEP.toString())

        is LanServerPacket.Pong -> listOf(
            "S_PONG",
            packet.version.toString(),
            packet.sentAtMs.toString()
        ).joinToString(FIELD_SEP.toString())

        is LanServerPacket.HostClosed -> listOf(
            "S_CLOSED",
            packet.version.toString(),
            enc(packet.reason)
        ).joinToString(FIELD_SEP.toString())

        is LanServerPacket.ErrorNotice -> listOf(
            "S_ERR",
            packet.version.toString(),
            enc(packet.code),
            enc(packet.message)
        ).joinToString(FIELD_SEP.toString())
    }

    fun decodeServer(line: String): LanServerPacket? = runCatching {
        if (line.length > ProtocolVersion.MAX_LINE_BYTES) return null
        val p = line.split(FIELD_SEP)
        if (p.size < 2) return null
        val version = p[1].toIntOrNull() ?: return null
        when (p[0]) {
            "S_WELCOME" -> if (p.size >= 8) {
                LanServerPacket.Welcome(
                    roomCode = dec(p[2]),
                    assignedSeat = p[3].toInt(),
                    hostSeat = p[4].toInt(),
                    reconnectToken = dec(p[5]),
                    houseRules = decodeRules(p[6]),
                    reconnected = p[7] == "1",
                    version = version
                )
            } else null

            "S_LOBBY" -> if (p.size >= 7) {
                val seats = if (p[6].isEmpty()) emptyList() else p[6].split(';').mapNotNull { raw ->
                    val sp = raw.split(ITEM_SEP)
                    if (sp.size < 8) null else {
                        LanLobbySeat(
                            seatIndex = sp[0].toInt(),
                            name = dec(sp[1]),
                            avatarIndex = sp[2].toInt(),
                            isBot = sp[3] == "1",
                            difficulty = BotDifficulty.entries.firstOrNull { it.name == sp[4] } ?: BotDifficulty.MEDIUM,
                            isHost = sp[5] == "1",
                            isReady = sp[6] == "1",
                            isConnected = sp[7] == "1"
                        )
                    }
                }
                LanServerPacket.LobbyUpdate(
                    roomCode = dec(p[2]),
                    hostSeat = p[3].toInt(),
                    houseRules = decodeRules(p[4]),
                    canStart = p[5] == "1",
                    seats = seats,
                    version = version
                )
            } else null

            "S_GAME" -> if (p.size >= 27) {
                val myHand = if (p[10].isEmpty()) emptyList() else p[10].split(ITEM_SEP).mapNotNull { CardIdCodec.parse(dec(it)) }
                val legalIds = if (p[11].isEmpty()) emptyList() else p[11].split(ITEM_SEP).map { dec(it) }
                val trick = if (p[15].isEmpty()) emptyList() else p[15].split(';').mapNotNull { raw ->
                    val tp = raw.split(ITEM_SEP)
                    if (tp.size < 3) null else LanTrickCard(tp[0].toInt(), dec(tp[1]), tp[2] == "1")
                }
                val safeOrder = if (p[16].isEmpty()) emptyList() else p[16].split(ITEM_SEP).mapNotNull { it.toIntOrNull() }
                LanServerPacket.GameUpdate(
                    snapshot = LanGameSnapshot(
                        sequence = p[2].toLong(),
                        roundInSeries = p[3].toInt(),
                        totalRoundsInSeries = p[4].toInt(),
                        trickNumber = p[5].toInt(),
                        phase = RoundPhase.entries.firstOrNull { it.name == p[6] } ?: RoundPhase.IN_PROGRESS,
                        currentTurnSeat = p[7].toInt(),
                        ledSuit = Suit.entries.firstOrNull { it.name == p[8] },
                        mySeatIndex = p[9].toInt(),
                        myHand = myHand,
                        legalCardIds = legalIds,
                        takeLeftTargetSeat = p[12].toIntOrNull(),
                        cardCountsBySeat = decodeIntMap(p[13]),
                        discardCount = p[14].toInt(),
                        currentTrick = trick,
                        safeOrder = safeOrder,
                        bhabhiSeat = p[17].toIntOrNull(),
                        thullaCountBySeat = decodeIntMap(p[18]),
                        pickupCountBySeat = decodeIntMap(p[19]),
                        turnSecondsTotal = p[20].toInt(),
                        bannerText = dec(p[21]).ifEmpty { null },
                        thullaBySeat = p[22].toIntOrNull(),
                        thullaVictimSeat = p[23].toIntOrNull(),
                        thullaCardId = dec(p[24]).ifEmpty { null },
                        thullaPickupCount = p[25].toInt(),
                        lastDiscardedWasFirst = p[26] == "1"
                    ),
                    version = version
                )
            } else null

            "S_CHAT" -> if (p.size >= 5) {
                LanServerPacket.ChatBroadcast(
                    seatIndex = p[2].toInt(),
                    senderName = dec(p[3]),
                    text = dec(p[4]),
                    version = version
                )
            } else null

            "S_PONG" -> if (p.size >= 3) LanServerPacket.Pong(p[2].toLongOrNull() ?: 0L, version) else null
            "S_CLOSED" -> if (p.size >= 3) LanServerPacket.HostClosed(dec(p[2]), version) else null
            "S_ERR" -> if (p.size >= 4) LanServerPacket.ErrorNotice(dec(p[2]), dec(p[3]), version) else null
            else -> null
        }
    }.getOrNull()
}
