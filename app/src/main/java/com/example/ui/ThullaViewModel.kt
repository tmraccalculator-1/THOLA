package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CardBackTheme
import com.example.data.GameFeedbackManager
import com.example.data.MatchRecordEntity
import com.example.data.PlayerProfile
import com.example.data.PlayerSettings
import com.example.data.TableTheme
import com.example.data.ThullaRepository
import com.example.engine.BotDifficulty
import com.example.engine.Card
import com.example.engine.GameEvent
import com.example.engine.GameState
import com.example.engine.HouseRules
import com.example.engine.PlayerSeat
import com.example.engine.RoundPhase
import com.example.engine.ThullaBot
import com.example.engine.ThullaEngine
import com.example.engine.TrickPlay
import com.example.engine.Rank
import com.example.engine.Suit
import com.example.network.CardIdCodec
import com.example.network.DiscoveredLanRoom
import com.example.network.LanConnectionState
import com.example.network.LanGameSnapshot
import com.example.network.LanHostServer
import com.example.network.LanNsdHelper
import com.example.network.LanRoomClient
import com.example.network.LanServerPacket
import com.example.network.ProtocolVersion
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AppScreen {
    data object Splash : AppScreen
    data object Home : AppScreen
    data object ModeSelect : AppScreen
    data object Lobby : AppScreen
    data object LanHub : AppScreen
    data object LanLobby : AppScreen
    data object GameTable : AppScreen
    data object RoundResult : AppScreen
    data object Leaderboard : AppScreen
    data object Profile : AppScreen
    data object Settings : AppScreen
    data object HowToPlay : AppScreen
}

data class LanUiState(
    val isActive: Boolean = false,
    val isHost: Boolean = false,
    val localIp: String = "127.0.0.1",
    val hostIp: String = "127.0.0.1",
    val hostPort: Int = ProtocolVersion.DEFAULT_LAN_PORT,
    val mySeatIndex: Int = 0,
    val lobby: LanServerPacket.LobbyUpdate? = null,
    val connectionState: LanConnectionState = LanConnectionState.Disconnected,
    val discoveredRooms: List<DiscoveredLanRoom> = emptyList(),
    val isScanning: Boolean = false
)

data class ThullaOverlayState(
    val byName: String,
    val victimName: String,
    val cardLabel: String,
    val pickedUpCount: Int
)

data class ReactionBubble(
    val seatIndex: Int,
    val text: String,
    val id: Long
)

data class LobbyConfig(
    val playerCount: Int = 4,
    val difficulty: BotDifficulty = BotDifficulty.MEDIUM,
    val takeLeftHandEnabled: Boolean = false,
    val turnTimerSeconds: Int = 30,
    val totalRounds: Int = 1
)

data class RoundSummary(
    val bhabhiSeat: Int,
    val bhabhiName: String,
    val safeOrderNames: List<String>,
    val userWasSafe: Boolean,
    val userWasBhabhi: Boolean,
    val userFinishRank: Int,
    val userThullas: Int,
    val userPickups: Int,
    val xpEarned: Int,
    val coinsEarned: Int,
    val tricksPlayed: Int,
    val roundNumberInSeries: Int,
    val totalRoundsInSeries: Int
)

data class TableUiState(
    val gameState: GameState? = null,
    val legalMoves: Set<Card> = emptySet(),
    val selectedCard: Card? = null,
    val displayTrick: List<TrickPlay> = emptyList(),
    val thullaOverlay: ThullaOverlayState? = null,
    val toastBanner: String? = null,
    val turnSecondsLeft: Int = 30,
    val turnSecondsTotal: Int = 30,
    val canTakeLeftHand: Boolean = false,
    val takeLeftTargetName: String? = null,
    val isResolvingAnimation: Boolean = false,
    val reactions: List<ReactionBubble> = emptyList(),
    val roundSummary: RoundSummary? = null,
    val currentSeriesRound: Int = 1,
    val seriesBhabhiCounts: Map<String, Int> = emptyMap(),
    val seriesSafeCounts: Map<String, Int> = emptyMap(),
    val pausedMenuOpen: Boolean = false
)

class ThullaViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ThullaRepository(application)
    private val feedback = GameFeedbackManager(application)
    private val engine = ThullaEngine()
    private val bot = ThullaBot()

    private val botNames = listOf("Hamza", "Zainab", "Bilal", "Ayesha", "Usman", "Hina", "Tariq", "Sana")
    private val botBanter = listOf("Arre wah!", "Kya chaal!", "Bach gaye!", "Oho Thulla!", "Zabardast!", "Uff!")

    val profile: StateFlow<PlayerProfile> = repository.profile
    val settings: StateFlow<PlayerSettings> = repository.settings
    val recentMatches: StateFlow<List<MatchRecordEntity>> = repository.recentMatches
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _screen = MutableStateFlow<AppScreen>(AppScreen.Splash)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _lobbyConfig = MutableStateFlow(LobbyConfig())
    val lobbyConfig: StateFlow<LobbyConfig> = _lobbyConfig.asStateFlow()

    private val _tableState = MutableStateFlow(TableUiState())
    val tableState: StateFlow<TableUiState> = _tableState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val nsdHelper = LanNsdHelper(application)
    private var lanHost: LanHostServer? = null
    private var lanClient: LanRoomClient? = null
    private var lanObserveJobs = mutableListOf<Job>()
    private var lastLanSequence = -1L
    private var lastLanFinishedRoundSeq = -1L
    private val _lanUi = MutableStateFlow(LanUiState(localIp = nsdHelper.getLocalIpAddress()))
    val lanUi: StateFlow<LanUiState> = _lanUi.asStateFlow()

    private var timerJob: Job? = null
    private var botTurnJob: Job? = null
    private var bannerJob: Job? = null
    private var reactionCounter = 0L

    init {
        viewModelScope.launch {
            nsdHelper.discoveredRooms.collect { rooms ->
                _lanUi.update { it.copy(discoveredRooms = rooms) }
            }
        }
        viewModelScope.launch {
            nsdHelper.isScanning.collect { scanning ->
                _lanUi.update { it.copy(isScanning = scanning) }
            }
        }
        viewModelScope.launch {
            delay(1300)
            if (_screen.value == AppScreen.Splash) {
                _screen.value = AppScreen.Home
            }
        }
    }

    fun navigateTo(target: AppScreen) {
        if (_screen.value == AppScreen.GameTable && target != AppScreen.GameTable && target != AppScreen.RoundResult) {
            stopGameLoops()
        }
        if (target == AppScreen.LanHub) {
            _lanUi.update { it.copy(localIp = nsdHelper.getLocalIpAddress()) }
            nsdHelper.startDiscovery()
        } else if (_screen.value == AppScreen.LanHub && target != AppScreen.LanLobby) {
            nsdHelper.stopDiscovery()
        }
        _screen.value = target
    }

    fun navigateBack() {
        when (_screen.value) {
            AppScreen.Splash -> Unit
            AppScreen.Home -> Unit
            AppScreen.ModeSelect -> _screen.value = AppScreen.Home
            AppScreen.Lobby -> _screen.value = AppScreen.ModeSelect
            AppScreen.LanHub -> {
                nsdHelper.stopDiscovery()
                _screen.value = AppScreen.ModeSelect
            }
            AppScreen.LanLobby -> leaveLanRoom()
            AppScreen.GameTable -> _tableState.update { it.copy(pausedMenuOpen = !it.pausedMenuOpen) }
            AppScreen.RoundResult -> {
                if (_lanUi.value.isActive) {
                    _screen.value = AppScreen.LanLobby
                } else {
                    _screen.value = AppScreen.Home
                }
            }
            AppScreen.Leaderboard,
            AppScreen.Profile,
            AppScreen.Settings,
            AppScreen.HowToPlay -> _screen.value = AppScreen.Home
        }
    }

    fun setPausedMenu(open: Boolean) {
        _tableState.update { it.copy(pausedMenuOpen = open) }
    }

    fun leaveMatchToHome() {
        stopGameLoops()
        if (_lanUi.value.isActive) {
            leaveLanRoom()
        }
        _tableState.update { it.copy(pausedMenuOpen = false) }
        _screen.value = AppScreen.Home
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showToast(msg: String) {
        _snackbarMessage.value = msg
    }

    // Lobby configuration
    fun updatePlayerCount(count: Int) {
        _lobbyConfig.update { it.copy(playerCount = count.coerceIn(3, 6)) }
    }

    fun updateDifficulty(diff: BotDifficulty) {
        _lobbyConfig.update { it.copy(difficulty = diff) }
    }

    fun toggleTakeLeftHand() {
        _lobbyConfig.update { it.copy(takeLeftHandEnabled = !it.takeLeftHandEnabled) }
    }

    fun updateTurnTimer(seconds: Int) {
        if (seconds in listOf(15, 30, 45)) {
            _lobbyConfig.update { it.copy(turnTimerSeconds = seconds) }
        }
    }

    fun updateTotalRounds(rounds: Int) {
        _lobbyConfig.update { it.copy(totalRounds = rounds) }
    }

    // Quick Play from Home
    fun quickPlaySolo() {
        startMatch(resetSeries = true)
    }

    fun startMatch(resetSeries: Boolean = true) {
        stopGameLoops()
        val cfg = _lobbyConfig.value
        val myName = profile.value.displayName
        val myAvatar = profile.value.avatarIndex

        val seats = buildList {
            add(
                PlayerSeat(
                    seatIndex = 0,
                    id = "human_0",
                    name = myName,
                    isBot = false,
                    difficulty = cfg.difficulty,
                    avatarIndex = myAvatar
                )
            )
            val shuffledBots = botNames.shuffled()
            for (i in 1 until cfg.playerCount) {
                add(
                    PlayerSeat(
                        seatIndex = i,
                        id = "bot_$i",
                        name = shuffledBots[(i - 1) % shuffledBots.size],
                        isBot = true,
                        difficulty = cfg.difficulty,
                        avatarIndex = (i + myAvatar) % 6
                    )
                )
            }
        }

        val rules = HouseRules(
            takeLeftHandEnabled = cfg.takeLeftHandEnabled,
            turnTimerSeconds = cfg.turnTimerSeconds,
            totalRounds = cfg.totalRounds
        )
        val outcome = engine.startNewRound(seats, rules)
        val state = outcome.state
        val starter = state.seats[state.currentTurnSeat].name

        val prevSeriesRound = if (resetSeries) 1 else _tableState.value.currentSeriesRound + 1
        val prevBhabhi = if (resetSeries) emptyMap() else _tableState.value.seriesBhabhiCounts
        val prevSafe = if (resetSeries) emptyMap() else _tableState.value.seriesSafeCounts

        _tableState.value = TableUiState(
            gameState = state,
            legalMoves = engine.getLegalMoves(state, 0).toSet(),
            selectedCard = null,
            displayTrick = emptyList(),
            turnSecondsLeft = rules.turnTimerSeconds,
            turnSecondsTotal = rules.turnTimerSeconds,
            canTakeLeftHand = engine.getTakeLeftHandTarget(state, 0) != null,
            takeLeftTargetName = engine.getTakeLeftHandTarget(state, 0)?.let { state.seats[it].name },
            currentSeriesRound = prevSeriesRound,
            seriesBhabhiCounts = prevBhabhi,
            seriesSafeCounts = prevSafe,
            toastBanner = "$starter starts with A♠ — 1st Trick Safe!"
        )
        _screen.value = AppScreen.GameTable
        scheduleBannerClear(2400L)
        scheduleNextAction()
    }

    fun onCardTapped(card: Card) {
        val tState = _tableState.value
        val gState = tState.gameState ?: return
        if (tState.isResolvingAnimation || tState.pausedMenuOpen) return
        if (gState.phase != RoundPhase.IN_PROGRESS || gState.currentTurnSeat != 0) return
        if (card !in tState.legalMoves) {
            val led = gState.ledSuit
            showBanner(
                if (gState.trickNumber == 1 && gState.currentTrick.isEmpty())
                    "Must lead Ace of Spades (A♠)"
                else if (gState.mustPlayDrawnCardSeat == 0)
                    "Must lead the card drawn from discard"
                else if (led != null)
                    "Must follow ${led.displayName} (${led.symbol})"
                else "Card cannot be played"
            )
            return
        }

        if (tState.selectedCard == card) {
            if (_lanUi.value.isActive) {
                playLanCard(card)
            } else {
                executePlay(0, card)
            }
        } else {
            _tableState.update { it.copy(selectedCard = card) }
        }
    }

    fun playCardDirectly(card: Card) {
        val tState = _tableState.value
        val gState = tState.gameState ?: return
        if (tState.isResolvingAnimation || tState.pausedMenuOpen) return
        if (gState.phase != RoundPhase.IN_PROGRESS || gState.currentTurnSeat != 0) return
        if (card !in tState.legalMoves) return
        if (_lanUi.value.isActive) {
            playLanCard(card)
        } else {
            executePlay(0, card)
        }
    }

    fun useTakeLeftHandRule() {
        if (_lanUi.value.isActive) {
            if (_lanUi.value.isHost) lanHost?.hostTakeLeftHand() else lanClient?.sendTakeLeftHand()
            return
        }
        val tState = _tableState.value
        val gState = tState.gameState ?: return
        if (tState.isResolvingAnimation || gState.currentTurnSeat != 0) return
        val target = engine.getTakeLeftHandTarget(gState, 0) ?: return
        val targetName = gState.seats[target].name

        val outcome = engine.takeLeftPlayerHand(gState, 0)
        feedback.onThulla(settings.value)
        showBanner("Took $targetName's hand! $targetName is SAFE.")
        _tableState.update {
            it.copy(
                gameState = outcome.state,
                legalMoves = engine.getLegalMoves(outcome.state, 0).toSet(),
                selectedCard = null,
                canTakeLeftHand = false,
                takeLeftTargetName = null
            )
        }
        if (outcome.state.phase == RoundPhase.ROUND_OVER) {
            finishRound(outcome.state)
        }
    }

    fun sendQuickPhrase(phrase: String) {
        if (_lanUi.value.isActive) {
            if (_lanUi.value.isHost) lanHost?.hostSendChat(phrase) else lanClient?.sendChat(phrase)
            return
        }
        val safeText = if (settings.value.chatProfanityFilter) filterSimpleWords(phrase) else phrase
        addReaction(0, safeText)
        val gState = _tableState.value.gameState ?: return
        if (gState.playerCount > 1 && Math.random() < 0.55) {
            val botSeat = (1 until gState.playerCount).random()
            viewModelScope.launch {
                delay(700L)
                addReaction(botSeat, botBanter.random())
            }
        }
    }

    private fun filterSimpleWords(text: String): String {
        val blocked = listOf("stupid", "idiot", "cheater", "loser")
        var result = text
        blocked.forEach { w -> result = result.replace(Regex("(?i)\\b$w\\b"), "***") }
        return result
    }

    private fun addReaction(seatIndex: Int, text: String) {
        val id = ++reactionCounter
        _tableState.update { state ->
            state.copy(reactions = (state.reactions + ReactionBubble(seatIndex, text, id)).takeLast(4))
        }
        viewModelScope.launch {
            delay(2400L)
            _tableState.update { state ->
                state.copy(reactions = state.reactions.filterNot { it.id == id })
            }
        }
    }

    private fun executePlay(seatIndex: Int, card: Card) {
        timerJob?.cancel()
        botTurnJob?.cancel()
        val prevState = _tableState.value.gameState ?: return
        val beforeTrick = prevState.currentTrick
        val outcome = engine.playCard(prevState, seatIndex, card)
        val nextState = outcome.state

        val thullaEvent = outcome.events.filterIsInstance<GameEvent.ThullaTriggered>().firstOrNull()
        val discardEvent = outcome.events.filterIsInstance<GameEvent.TrickDiscarded>().firstOrNull()
        val drewEvent = outcome.events.filterIsInstance<GameEvent.DrewFromDiscard>().firstOrNull()
        val safeEvents = outcome.events.filterIsInstance<GameEvent.PlayerSafe>()

        if (thullaEvent != null) {
            feedback.onThulla(settings.value)
            val byName = nextState.seats[thullaEvent.bySeat].name
            val victimName = nextState.seats[thullaEvent.victimSeat].name
            val visualTrick = beforeTrick + TrickPlay(seatIndex, card, isThulla = true)

            _tableState.update {
                it.copy(
                    gameState = nextState,
                    legalMoves = emptySet(),
                    selectedCard = null,
                    displayTrick = visualTrick,
                    isResolvingAnimation = true,
                    thullaOverlay = ThullaOverlayState(
                        byName = byName,
                        victimName = victimName,
                        cardLabel = thullaEvent.card.id,
                        pickedUpCount = thullaEvent.pickedUpCards.size
                    ),
                    canTakeLeftHand = false
                )
            }
            addReaction(thullaEvent.bySeat, "THULLA! 🔥")

            botTurnJob = viewModelScope.launch {
                delay(1500L)
                _tableState.update {
                    it.copy(
                        thullaOverlay = null,
                        displayTrick = emptyList(),
                        isResolvingAnimation = false,
                        legalMoves = engine.getLegalMoves(nextState, 0).toSet(),
                        canTakeLeftHand = engine.getTakeLeftHandTarget(nextState, 0) != null,
                        takeLeftTargetName = engine.getTakeLeftHandTarget(nextState, 0)?.let { s -> nextState.seats[s].name }
                    )
                }
                if (safeEvents.isNotEmpty()) {
                    feedback.onSafe(settings.value)
                    showBanner("${nextState.seats[safeEvents.first().seatIndex].name} is SAFE!")
                }
                if (nextState.phase == RoundPhase.ROUND_OVER) {
                    finishRound(nextState)
                } else {
                    scheduleNextAction()
                }
            }
            return
        }

        if (discardEvent != null) {
            feedback.onTrickDiscard(settings.value)
            val visualTrick = beforeTrick + TrickPlay(seatIndex, card, isThulla = false)
            _tableState.update {
                it.copy(
                    gameState = nextState,
                    legalMoves = emptySet(),
                    selectedCard = null,
                    displayTrick = visualTrick,
                    isResolvingAnimation = true,
                    canTakeLeftHand = false
                )
            }
            val banner = when {
                drewEvent != null -> "${nextState.seats[drewEvent.seatIndex].name} drew ${drewEvent.card.id} from discard to lead!"
                discardEvent.wasFirstTrick -> "1st trick discarded — ${nextState.seats[discardEvent.winnerSeat].name} leads!"
                else -> "Trick cleared! ${nextState.seats[discardEvent.winnerSeat].name} leads."
            }
            showBanner(banner, 1800L)

            botTurnJob = viewModelScope.launch {
                delay(950L)
                _tableState.update {
                    it.copy(
                        displayTrick = emptyList(),
                        isResolvingAnimation = false,
                        legalMoves = engine.getLegalMoves(nextState, 0).toSet(),
                        canTakeLeftHand = engine.getTakeLeftHandTarget(nextState, 0) != null,
                        takeLeftTargetName = engine.getTakeLeftHandTarget(nextState, 0)?.let { s -> nextState.seats[s].name }
                    )
                }
                if (safeEvents.isNotEmpty()) {
                    feedback.onSafe(settings.value)
                }
                if (nextState.phase == RoundPhase.ROUND_OVER) {
                    finishRound(nextState)
                } else {
                    scheduleNextAction()
                }
            }
            return
        }

        // Normal mid-trick card play
        feedback.onCardPlay(settings.value)
        _tableState.update {
            it.copy(
                gameState = nextState,
                legalMoves = engine.getLegalMoves(nextState, 0).toSet(),
                selectedCard = null,
                displayTrick = nextState.currentTrick,
                canTakeLeftHand = engine.getTakeLeftHandTarget(nextState, 0) != null,
                takeLeftTargetName = engine.getTakeLeftHandTarget(nextState, 0)?.let { s -> nextState.seats[s].name }
            )
        }
        scheduleNextAction()
    }

    private fun scheduleNextAction() {
        val tState = _tableState.value
        val gState = tState.gameState ?: return
        if (gState.phase != RoundPhase.IN_PROGRESS || tState.isResolvingAnimation) return

        val turnSeat = gState.currentTurnSeat
        val seat = gState.seats[turnSeat]
        startTurnTimer(gState.houseRules.turnTimerSeconds, turnSeat)

        if (seat.isBot) {
            botTurnJob?.cancel()
            botTurnJob = viewModelScope.launch {
                delay((550L..820L).random())
                val current = _tableState.value.gameState ?: return@launch
                if (current.phase != RoundPhase.IN_PROGRESS || current.currentTurnSeat != turnSeat) return@launch
                val legal = engine.getLegalMoves(current, turnSeat)
                if (legal.isEmpty()) return@launch
                val chosen = bot.chooseCard(current.observationFor(turnSeat), legal, seat.difficulty)
                executePlay(turnSeat, chosen)
            }
        }
    }

    private fun startTurnTimer(totalSeconds: Int, turnSeat: Int) {
        timerJob?.cancel()
        _tableState.update { it.copy(turnSecondsLeft = totalSeconds, turnSecondsTotal = totalSeconds) }
        timerJob = viewModelScope.launch {
            var remaining = totalSeconds
            while (remaining > 0) {
                delay(1000L)
                if (_tableState.value.pausedMenuOpen) continue
                remaining--
                _tableState.update { it.copy(turnSecondsLeft = remaining) }
            }
            // Auto-play a safe legal card when human timer expires
            val current = _tableState.value.gameState ?: return@launch
            if (current.phase == RoundPhase.IN_PROGRESS && current.currentTurnSeat == turnSeat) {
                val legal = engine.getLegalMoves(current, turnSeat)
                if (legal.isNotEmpty()) {
                    val autoCard = bot.chooseCard(current.observationFor(turnSeat), legal, BotDifficulty.MEDIUM)
                    if (turnSeat == 0) showBanner("Time up! Auto-played ${autoCard.id}")
                    executePlay(turnSeat, autoCard)
                }
            }
        }
    }

    private fun finishRound(finalState: GameState) {
        stopGameLoops()
        val bhabhiSeat = finalState.bhabhiSeat ?: return
        val bhabhiName = finalState.seats[bhabhiSeat].name
        val safeNames = finalState.safeOrder.map { finalState.seats[it].name }
        val userWasBhabhi = bhabhiSeat == 0
        val userWasSafe = !userWasBhabhi
        val userRank = if (userWasBhabhi) finalState.playerCount else finalState.safeOrder.indexOf(0) + 1
        val userThullas = finalState.thullaCountBySeat[0] ?: 0
        val userPickups = finalState.pickupCountBySeat[0] ?: 0
        val cfg = _lobbyConfig.value

        feedback.onRoundOver(wasSafe = userWasSafe, settings = settings.value)

        val newSeriesBhabhi = _tableState.value.seriesBhabhiCounts.toMutableMap().apply {
            this[bhabhiName] = (this[bhabhiName] ?: 0) + 1
        }
        val newSeriesSafe = _tableState.value.seriesSafeCounts.toMutableMap().apply {
            safeNames.forEach { n -> this[n] = (this[n] ?: 0) + 1 }
        }

        viewModelScope.launch {
            val (xpEarned, coinsEarned) = repository.recordMatchResult(
                playerCount = finalState.playerCount,
                difficulty = cfg.difficulty,
                wasSafe = userWasSafe,
                wasBhabhi = userWasBhabhi,
                finishRank = userRank,
                thullasGiven = userThullas,
                cardsPickedUp = userPickups
            )
            _tableState.update {
                it.copy(
                    seriesBhabhiCounts = newSeriesBhabhi,
                    seriesSafeCounts = newSeriesSafe,
                    roundSummary = RoundSummary(
                        bhabhiSeat = bhabhiSeat,
                        bhabhiName = bhabhiName,
                        safeOrderNames = safeNames,
                        userWasSafe = userWasSafe,
                        userWasBhabhi = userWasBhabhi,
                        userFinishRank = userRank,
                        userThullas = userThullas,
                        userPickups = userPickups,
                        xpEarned = xpEarned,
                        coinsEarned = coinsEarned,
                        tricksPlayed = finalState.trickNumber - 1,
                        roundNumberInSeries = it.currentSeriesRound,
                        totalRoundsInSeries = cfg.totalRounds
                    )
                )
            }
            delay(500L)
            _screen.value = AppScreen.RoundResult
        }
    }

    private fun showBanner(msg: String, durationMs: Long = 2000L) {
        _tableState.update { it.copy(toastBanner = msg) }
        scheduleBannerClear(durationMs)
    }

    private fun scheduleBannerClear(durationMs: Long) {
        bannerJob?.cancel()
        bannerJob = viewModelScope.launch {
            delay(durationMs)
            _tableState.update { it.copy(toastBanner = null) }
        }
    }

    private fun stopGameLoops() {
        timerJob?.cancel()
        botTurnJob?.cancel()
        bannerJob?.cancel()
    }

    // Settings & Profile actions
    fun claimDailyReward() {
        val earned = repository.claimDailyReward()
        if (earned > 0) {
            feedback.onSafe(settings.value)
            showToast("Claimed +$earned Coins!")
        }
    }

    fun updateProfile(name: String, avatarIndex: Int) {
        repository.updateProfileName(name, avatarIndex)
        showToast("Profile saved")
    }

    fun toggleSound() {
        repository.updateSettings { it.copy(soundEnabled = !it.soundEnabled) }
    }

    fun toggleMusic() {
        repository.updateSettings { it.copy(musicEnabled = !it.musicEnabled) }
    }

    fun toggleVibration() {
        repository.updateSettings { it.copy(vibrationEnabled = !it.vibrationEnabled) }
    }

    fun toggleProfanityFilter() {
        repository.updateSettings { it.copy(chatProfanityFilter = !it.chatProfanityFilter) }
    }

    fun setTutorialRomanUrdu(enabled: Boolean) {
        repository.updateSettings { it.copy(tutorialLanguageRomanUrdu = enabled) }
    }

    fun selectOrBuyTableTheme(theme: TableTheme) {
        if (repository.selectOrBuyTableTheme(theme)) {
            showToast("Table theme: ${theme.displayName}")
        } else {
            showToast("Need ${theme.costCoins} coins to unlock ${theme.displayName}")
        }
    }

    fun selectOrBuyCardBack(theme: CardBackTheme) {
        if (repository.selectOrBuyCardBack(theme)) {
            showToast("Card back: ${theme.displayName}")
        } else {
            showToast("Need ${theme.costCoins} coins to unlock ${theme.displayName}")
        }
    }

    fun deleteAccountData() {
        viewModelScope.launch {
            repository.deleteLocalAccountData()
            showToast("All local stats and settings cleared")
        }
    }

    // Phase 3: Local Wi-Fi & Hotspot Multiplayer
    fun rescanLanRooms() {
        _lanUi.update { it.copy(localIp = nsdHelper.getLocalIpAddress()) }
        nsdHelper.startDiscovery()
    }

    fun hostLanRoom() {
        cleanupLanSession()
        nsdHelper.stopDiscovery()
        val ip = nsdHelper.getLocalIpAddress()
        val server = LanHostServer(
            hostName = profile.value.displayName,
            hostAvatarIndex = profile.value.avatarIndex,
            initialRules = HouseRules(
                takeLeftHandEnabled = _lobbyConfig.value.takeLeftHandEnabled,
                turnTimerSeconds = _lobbyConfig.value.turnTimerSeconds,
                totalRounds = _lobbyConfig.value.totalRounds
            )
        )
        val startResult = server.start()
        if (startResult.isFailure) {
            showToast("Failed to start Wi-Fi room: ${startResult.exceptionOrNull()?.message}")
            return
        }
        val port = startResult.getOrDefault(ProtocolVersion.DEFAULT_LAN_PORT)
        lanHost = server
        nsdHelper.registerHostRoom(server.roomCode, port)
        lastLanSequence = -1L
        lastLanFinishedRoundSeq = -1L

        _lanUi.value = LanUiState(
            isActive = true,
            isHost = true,
            localIp = ip,
            hostIp = ip,
            hostPort = port,
            mySeatIndex = 0,
            lobby = server.lobbyState.value,
            connectionState = LanConnectionState.Connected(ip, port, server.roomCode, 0)
        )

        lanObserveJobs += viewModelScope.launch {
            server.lobbyState.collect { lobby ->
                _lanUi.update { it.copy(lobby = lobby) }
            }
        }
        lanObserveJobs += viewModelScope.launch {
            server.hostGameSnapshot.collect { snap ->
                if (snap != null) applyLanSnapshot(snap)
            }
        }
        lanObserveJobs += viewModelScope.launch {
            server.chatFeed.collect { chat ->
                val count = _lanUi.value.lobby?.seats?.size ?: 1
                val relSeat = rotateSeatToLocal(chat.seatIndex, 0, count)
                addReaction(relSeat, "${chat.senderName}: ${chat.text}")
            }
        }
        lanObserveJobs += viewModelScope.launch {
            server.serverError.collect { err -> if (err != null) showToast(err) }
        }
        _screen.value = AppScreen.LanLobby
    }

    fun joinLanRoom(hostIp: String, port: Int, roomCode: String) {
        cleanupLanSession()
        nsdHelper.stopDiscovery()
        val client = LanRoomClient()
        lanClient = client
        lastLanSequence = -1L
        lastLanFinishedRoundSeq = -1L

        _lanUi.update {
            it.copy(
                isActive = true,
                isHost = false,
                hostIp = hostIp,
                hostPort = port,
                connectionState = LanConnectionState.Connecting
            )
        }

        lanObserveJobs += viewModelScope.launch {
            client.connectionState.collect { conn ->
                _lanUi.update { state ->
                    val seat = (conn as? LanConnectionState.Connected)?.seatIndex ?: state.mySeatIndex
                    state.copy(connectionState = conn, mySeatIndex = seat)
                }
                if (conn is LanConnectionState.Connected && _screen.value == AppScreen.LanHub) {
                    _screen.value = AppScreen.LanLobby
                }
            }
        }
        lanObserveJobs += viewModelScope.launch {
            client.lobbyState.collect { lobby ->
                if (lobby != null) _lanUi.update { it.copy(lobby = lobby) }
            }
        }
        lanObserveJobs += viewModelScope.launch {
            client.gameSnapshot.collect { snap ->
                if (snap != null) applyLanSnapshot(snap)
            }
        }
        lanObserveJobs += viewModelScope.launch {
            client.chatFeed.collect { chat ->
                val lobby = _lanUi.value.lobby
                val count = lobby?.seats?.size ?: 1
                val mySeat = _lanUi.value.mySeatIndex
                val relSeat = rotateSeatToLocal(chat.seatIndex, mySeat, count)
                addReaction(relSeat, "${chat.senderName}: ${chat.text}")
            }
        }
        lanObserveJobs += viewModelScope.launch {
            client.lastError.collect { err ->
                if (err != null) {
                    showToast(err)
                    client.clearError()
                }
            }
        }
        client.connect(hostIp, port, roomCode, profile.value.displayName, profile.value.avatarIndex)
    }

    fun lanToggleReady(ready: Boolean) { lanClient?.sendReady(ready) }
    fun lanAddBot(diff: BotDifficulty) { lanHost?.hostAddBot(diff) }
    fun lanRemoveBot() { lanHost?.hostRemoveLastBot() }
    fun lanUpdateRules(rules: HouseRules) { lanHost?.hostUpdateRules(rules) }
    fun lanStartMatch(resetSeries: Boolean = true) {
        val ok = lanHost?.hostStartRound(resetSeries = resetSeries) ?: false
        if (!ok) showToast("Need 3–6 ready players to start")
    }

    private fun playLanCard(card: Card) {
        _tableState.update { it.copy(selectedCard = null) }
        if (_lanUi.value.isHost) {
            lanHost?.hostPlayCard(card)
        } else {
            lanClient?.sendPlayCard(card)
        }
    }

    fun leaveLanRoom() {
        cleanupLanSession()
        _screen.value = AppScreen.ModeSelect
    }

    private fun cleanupLanSession() {
        stopGameLoops()
        lanObserveJobs.forEach { it.cancel() }
        lanObserveJobs.clear()
        nsdHelper.unregisterHostRoom()
        nsdHelper.stopDiscovery()
        lanHost?.stop()
        lanHost = null
        lanClient?.release()
        lanClient = null
        _lanUi.update { LanUiState(localIp = nsdHelper.getLocalIpAddress()) }
    }

    private fun rotateSeatToLocal(absSeat: Int, myAbsSeat: Int, count: Int): Int {
        if (count <= 0) return 0
        return (absSeat - myAbsSeat + count) % count
    }

    /** Projects an authoritative [LanGameSnapshot] into our seat-rotated [TableUiState] so GameTableScreen works identically. */
    private fun applyLanSnapshot(snap: LanGameSnapshot) {
        if (snap.sequence == lastLanSequence) return
        lastLanSequence = snap.sequence

        val lobby = _lanUi.value.lobby ?: return
        val count = lobby.seats.size
        val myAbs = snap.mySeatIndex

        val rotatedSeats = List(count) { relIdx ->
            val absIdx = (myAbs + relIdx) % count
            val ls = lobby.seats.first { it.seatIndex == absIdx }
            PlayerSeat(
                seatIndex = relIdx,
                id = "lan_$absIdx",
                name = ls.name,
                isBot = ls.isBot,
                difficulty = ls.difficulty,
                avatarIndex = ls.avatarIndex
            )
        }

        // Fill hidden opponent hands with unique dummy placeholders purely for card-count badges
        val dummyPool = Card.standardDeck().filter { it !in snap.myHand }
        var dummyCursor = 0
        val handsMap = mutableMapOf<Int, List<Card>>()
        handsMap[0] = snap.myHand.sorted()
        for (relIdx in 1 until count) {
            val absIdx = (myAbs + relIdx) % count
            val cnt = snap.cardCountsBySeat[absIdx] ?: 0
            val hidden = dummyPool.drop(dummyCursor).take(cnt)
            dummyCursor += hidden.size
            handsMap[relIdx] = hidden
        }

        val rotatedTrick = snap.currentTrick.mapNotNull { t ->
            CardIdCodec.parse(t.cardId)?.let { card ->
                TrickPlay(
                    seatIndex = rotateSeatToLocal(t.seatIndex, myAbs, count),
                    card = card,
                    isThulla = t.isThulla
                )
            }
        }
        val relTurn = rotateSeatToLocal(snap.currentTurnSeat, myAbs, count)
        val relSafe = snap.safeOrder.map { rotateSeatToLocal(it, myAbs, count) }
        val relBhabhi = snap.bhabhiSeat?.let { rotateSeatToLocal(it, myAbs, count) }
        val relThullaCounts = snap.thullaCountBySeat.mapKeys { rotateSeatToLocal(it.key, myAbs, count) }
        val relPickupCounts = snap.pickupCountBySeat.mapKeys { rotateSeatToLocal(it.key, myAbs, count) }
        val relTakeTarget = snap.takeLeftTargetSeat?.let { rotateSeatToLocal(it, myAbs, count) }

        val projectedState = GameState(
            seats = rotatedSeats,
            hands = handsMap,
            currentTrick = rotatedTrick,
            ledSuit = snap.ledSuit,
            discardPile = dummyPool.take(snap.discardCount),
            currentTurnSeat = relTurn,
            trickNumber = snap.trickNumber,
            phase = snap.phase,
            safeOrder = relSafe,
            bhabhiSeat = relBhabhi,
            houseRules = lobby.houseRules,
            thullaCountBySeat = relThullaCounts,
            pickupCountBySeat = relPickupCounts
        )

        val legalCards = snap.legalCardIds.mapNotNull { CardIdCodec.parse(it) }.toSet()
        val thullaOverlay = if (snap.thullaBySeat != null && snap.thullaVictimSeat != null && snap.thullaCardId != null) {
            val byName = rotatedSeats[rotateSeatToLocal(snap.thullaBySeat, myAbs, count)].name
            val victimName = rotatedSeats[rotateSeatToLocal(snap.thullaVictimSeat, myAbs, count)].name
            feedback.onThulla(settings.value)
            ThullaOverlayState(byName, victimName, snap.thullaCardId, snap.thullaPickupCount)
        } else {
            if (snap.currentTrick.isNotEmpty()) feedback.onCardPlay(settings.value)
            null
        }

        _tableState.update {
            it.copy(
                gameState = projectedState,
                legalMoves = legalCards,
                selectedCard = null,
                displayTrick = rotatedTrick,
                thullaOverlay = thullaOverlay,
                toastBanner = snap.bannerText,
                turnSecondsLeft = snap.turnSecondsTotal,
                turnSecondsTotal = snap.turnSecondsTotal,
                canTakeLeftHand = relTakeTarget != null,
                takeLeftTargetName = relTakeTarget?.let { r -> rotatedSeats[r].name },
                isResolvingAnimation = false,
                currentSeriesRound = snap.roundInSeries
            )
        }

        if (thullaOverlay != null) {
            viewModelScope.launch {
                delay(1450L)
                _tableState.update { cur -> if (cur.thullaOverlay == thullaOverlay) cur.copy(thullaOverlay = null) else cur }
            }
        }

        if (snap.phase == RoundPhase.IN_PROGRESS && _screen.value != AppScreen.GameTable) {
            _screen.value = AppScreen.GameTable
        }

        if (snap.phase == RoundPhase.ROUND_OVER && lastLanFinishedRoundSeq != snap.sequence && relBhabhi != null) {
            lastLanFinishedRoundSeq = snap.sequence
            val userWasBhabhi = relBhabhi == 0
            val userWasSafe = !userWasBhabhi
            val userRank = if (userWasBhabhi) count else relSafe.indexOf(0) + 1
            val safeNames = relSafe.map { rotatedSeats[it].name }
            val bhabhiName = rotatedSeats[relBhabhi].name
            feedback.onRoundOver(userWasSafe, settings.value)
            viewModelScope.launch {
                val (xp, coins) = repository.recordMatchResult(
                    playerCount = count,
                    difficulty = BotDifficulty.MEDIUM,
                    wasSafe = userWasSafe,
                    wasBhabhi = userWasBhabhi,
                    finishRank = userRank,
                    thullasGiven = relThullaCounts[0] ?: 0,
                    cardsPickedUp = relPickupCounts[0] ?: 0
                )
                _tableState.update {
                    it.copy(
                        roundSummary = RoundSummary(
                            bhabhiSeat = relBhabhi,
                            bhabhiName = bhabhiName,
                            safeOrderNames = safeNames,
                            userWasSafe = userWasSafe,
                            userWasBhabhi = userWasBhabhi,
                            userFinishRank = userRank,
                            userThullas = relThullaCounts[0] ?: 0,
                            userPickups = relPickupCounts[0] ?: 0,
                            xpEarned = xp,
                            coinsEarned = coins,
                            tricksPlayed = snap.trickNumber - 1,
                            roundNumberInSeries = snap.roundInSeries,
                            totalRoundsInSeries = snap.totalRoundsInSeries
                        )
                    )
                }
                delay(700L)
                _screen.value = AppScreen.RoundResult
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopGameLoops()
        cleanupLanSession()
        feedback.release()
    }
}
