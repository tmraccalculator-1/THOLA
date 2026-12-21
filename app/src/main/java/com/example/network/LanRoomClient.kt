package com.example.network

import com.example.engine.Card
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket

sealed interface LanConnectionState {
    data object Disconnected : LanConnectionState
    data object Connecting : LanConnectionState
    data class Connected(val hostIp: String, val port: Int, val roomCode: String, val seatIndex: Int) : LanConnectionState
    data class Error(val message: String) : LanConnectionState
}

/**
 * Pure Kotlin TCP client for joining a [LanHostServer] over Wi-Fi or hotspot.
 * Zero Android imports — supports automatic token-based reconnect within 60 seconds.
 */
class LanRoomClient {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var socket: Socket? = null
    private var writer: BufferedWriter? = null
    private var readJob: Job? = null

    private var lastHostIp: String? = null
    private var lastPort: Int = ProtocolVersion.DEFAULT_LAN_PORT
    private var lastRoomCode: String = ""
    private var lastName: String = "Player"
    private var lastAvatar: Int = 0
    private var savedReconnectToken: String? = null

    private val _connectionState = MutableStateFlow<LanConnectionState>(LanConnectionState.Disconnected)
    val connectionState: StateFlow<LanConnectionState> = _connectionState.asStateFlow()

    private val _lobbyState = MutableStateFlow<LanServerPacket.LobbyUpdate?>(null)
    val lobbyState: StateFlow<LanServerPacket.LobbyUpdate?> = _lobbyState.asStateFlow()

    private val _gameSnapshot = MutableStateFlow<LanGameSnapshot?>(null)
    val gameSnapshot: StateFlow<LanGameSnapshot?> = _gameSnapshot.asStateFlow()

    private val _chatFeed = MutableSharedFlow<LanServerPacket.ChatBroadcast>(extraBufferCapacity = 32)
    val chatFeed: SharedFlow<LanServerPacket.ChatBroadcast> = _chatFeed.asSharedFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    val mySeatIndex: Int?
        get() = (_connectionState.value as? LanConnectionState.Connected)?.seatIndex

    fun connect(
        hostIp: String,
        port: Int = ProtocolVersion.DEFAULT_LAN_PORT,
        roomCode: String,
        displayName: String,
        avatarIndex: Int,
        useSavedToken: Boolean = false
    ) {
        disconnect(sendLeave = false)
        lastHostIp = hostIp.trim()
        lastPort = port
        lastRoomCode = RoomCodeGenerator.normalize(roomCode)
        lastName = displayName
        lastAvatar = avatarIndex
        val tokenToSend = if (useSavedToken) savedReconnectToken else null
        _connectionState.value = LanConnectionState.Connecting

        readJob = scope.launch {
            try {
                val sock = Socket()
                sock.tcpNoDelay = true
                sock.connect(InetSocketAddress(lastHostIp, lastPort), 6_000)
                val out = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))
                val inp = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
                socket = sock
                writer = out

                sendRaw(
                    LanWireCodec.encodeClient(
                        LanClientPacket.Join(
                            roomCode = lastRoomCode,
                            displayName = lastName,
                            avatarIndex = lastAvatar,
                            reconnectToken = tokenToSend
                        )
                    )
                )

                while (!sock.isClosed) {
                    val line = inp.readLine() ?: break
                    when (val pkt = LanWireCodec.decodeServer(line)) {
                        is LanServerPacket.Welcome -> {
                            savedReconnectToken = pkt.reconnectToken
                            _connectionState.value = LanConnectionState.Connected(
                                hostIp = lastHostIp.orEmpty(),
                                port = lastPort,
                                roomCode = pkt.roomCode,
                                seatIndex = pkt.assignedSeat
                            )
                        }
                        is LanServerPacket.LobbyUpdate -> _lobbyState.value = pkt
                        is LanServerPacket.GameUpdate -> _gameSnapshot.value = pkt.snapshot
                        is LanServerPacket.ChatBroadcast -> _chatFeed.tryEmit(pkt)
                        is LanServerPacket.HostClosed -> {
                            _lastError.value = pkt.reason
                            _connectionState.value = LanConnectionState.Error(pkt.reason)
                            break
                        }
                        is LanServerPacket.ErrorNotice -> {
                            _lastError.value = pkt.message
                            if (_connectionState.value is LanConnectionState.Connecting) {
                                _connectionState.value = LanConnectionState.Error(pkt.message)
                            }
                        }
                        is LanServerPacket.Pong, null -> Unit
                    }
                }
            } catch (ex: Exception) {
                val msg = ex.message ?: "Could not connect to LAN host"
                _lastError.value = msg
                _connectionState.value = LanConnectionState.Error(msg)
            } finally {
                runCatching { socket?.close() }
                socket = null
                writer = null
            }
        }
    }

    fun reconnect(): Boolean {
        val ip = lastHostIp ?: return false
        if (savedReconnectToken.isNullOrEmpty()) return false
        connect(ip, lastPort, lastRoomCode, lastName, lastAvatar, useSavedToken = true)
        return true
    }

    fun sendReady(ready: Boolean) = send(LanClientPacket.SetReady(ready))
    fun sendPlayCard(card: Card) = send(LanClientPacket.PlayCard(card.id))
    fun sendTakeLeftHand() = send(LanClientPacket.TakeLeftHand())
    fun sendChat(text: String) = send(LanClientPacket.Chat(text))
    fun clearError() { _lastError.value = null }

    fun disconnect(sendLeave: Boolean = true) {
        if (sendLeave) {
            runCatching { sendRaw(LanWireCodec.encodeClient(LanClientPacket.Leave())) }
        }
        readJob?.cancel()
        runCatching { socket?.close() }
        socket = null
        writer = null
        _lobbyState.value = null
        _gameSnapshot.value = null
        _connectionState.value = LanConnectionState.Disconnected
    }

    fun release() {
        disconnect(sendLeave = true)
        scope.cancel()
    }

    private fun send(packet: LanClientPacket) {
        scope.launch {
            runCatching { sendRaw(LanWireCodec.encodeClient(packet)) }
        }
    }

    private fun sendRaw(line: String) {
        val w = writer ?: return
        synchronized(w) {
            w.write(line)
            w.newLine()
            w.flush()
        }
    }
}
