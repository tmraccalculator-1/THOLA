package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AppScreen
import com.example.ui.ThullaViewModel
import com.example.ui.screens.GameTableScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.HowToPlayScreen
import com.example.ui.screens.LanHubScreen
import com.example.ui.screens.LanLobbyScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.screens.ModeSelectScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RoundResultScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextIvory
import com.example.ui.theme.ThullaMasterTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Keep landscape play immersive while supporting notches gracefully
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.statusBars())
        }
        setContent {
            ThullaMasterTheme {
                ThullaMasterApp()
            }
        }
    }
}

@Composable
fun ThullaMasterApp(vm: ThullaViewModel = viewModel()) {
    val screen by vm.screen.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val lobbyConfig by vm.lobbyConfig.collectAsStateWithLifecycle()
    val tableState by vm.tableState.collectAsStateWithLifecycle()
    val recentMatches by vm.recentMatches.collectAsStateWithLifecycle()
    val lanUi by vm.lanUi.collectAsStateWithLifecycle()
    val snackbarMsg by vm.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMsg) {
        val msg = snackbarMsg ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearSnackbar()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Crossfade(
            targetState = screen,
            animationSpec = tween(260),
            label = "screen_crossfade"
        ) { current ->
            when (current) {
                AppScreen.Splash -> SplashScreen()

                AppScreen.Home -> HomeScreen(
                    profile = profile,
                    onQuickPlay = { vm.quickPlaySolo() },
                    onNavigate = { vm.navigateTo(it) },
                    onClaimDaily = { vm.claimDailyReward() }
                )

                AppScreen.ModeSelect -> ModeSelectScreen(
                    onBack = { vm.navigateBack() },
                    onSelectSolo = { vm.navigateTo(AppScreen.Lobby) },
                    onSelectLan = { vm.navigateTo(AppScreen.LanHub) }
                )

                AppScreen.LanHub -> LanHubScreen(
                    localIp = lanUi.localIp,
                    discoveredRooms = lanUi.discoveredRooms,
                    isScanning = lanUi.isScanning,
                    connectionState = lanUi.connectionState,
                    onHostRoom = { vm.hostLanRoom() },
                    onRescan = { vm.rescanLanRooms() },
                    onJoinRoom = { ip, port, code -> vm.joinLanRoom(ip, port, code) },
                    onBack = { vm.navigateBack() }
                )

                AppScreen.LanLobby -> LanLobbyScreen(
                    lobby = lanUi.lobby,
                    isHost = lanUi.isHost,
                    hostIp = lanUi.hostIp,
                    hostPort = lanUi.hostPort,
                    mySeatIndex = lanUi.mySeatIndex,
                    onToggleReady = { vm.lanToggleReady(it) },
                    onAddBot = { vm.lanAddBot(it) },
                    onRemoveBot = { vm.lanRemoveBot() },
                    onUpdateRules = { vm.lanUpdateRules(it) },
                    onStartMatch = { vm.lanStartMatch(resetSeries = true) },
                    onLeave = { vm.leaveLanRoom() }
                )

                AppScreen.Lobby -> LobbyScreen(
                    config = lobbyConfig,
                    onPlayerCountChange = { vm.updatePlayerCount(it) },
                    onDifficultyChange = { vm.updateDifficulty(it) },
                    onToggleTakeLeft = { vm.toggleTakeLeftHand() },
                    onTurnTimerChange = { vm.updateTurnTimer(it) },
                    onRoundsChange = { vm.updateTotalRounds(it) },
                    onStartGame = { vm.startMatch(resetSeries = true) },
                    onBack = { vm.navigateBack() }
                )

                AppScreen.GameTable -> GameTableScreen(
                    uiState = tableState,
                    settings = settings,
                    onCardTapped = { vm.onCardTapped(it) },
                    onCardSwiped = { vm.playCardDirectly(it) },
                    onTakeLeftHand = { vm.useTakeLeftHandRule() },
                    onSendPhrase = { vm.sendQuickPhrase(it) },
                    onPauseToggle = { vm.setPausedMenu(it) },
                    onRestartRound = {
                        if (lanUi.isActive) {
                            if (lanUi.isHost) vm.lanStartMatch(resetSeries = true) else vm.showToast("Only the host can restart the round")
                        } else {
                            vm.startMatch(resetSeries = true)
                        }
                    },
                    onToggleSound = { vm.toggleSound() },
                    onToggleVibration = { vm.toggleVibration() },
                    onLeaveToHome = { vm.leaveMatchToHome() }
                )

                AppScreen.RoundResult -> {
                    val summary = tableState.roundSummary
                    if (summary != null) {
                        RoundResultScreen(
                            summary = summary,
                            seriesBhabhiCounts = tableState.seriesBhabhiCounts,
                            onNextRound = {
                                if (lanUi.isActive) {
                                    if (lanUi.isHost) vm.lanStartMatch(resetSeries = false) else vm.navigateTo(AppScreen.LanLobby)
                                } else {
                                    vm.startMatch(resetSeries = false)
                                }
                            },
                            onPlayAgain = {
                                if (lanUi.isActive) {
                                    if (lanUi.isHost) vm.lanStartMatch(resetSeries = true) else vm.navigateTo(AppScreen.LanLobby)
                                } else {
                                    vm.startMatch(resetSeries = true)
                                }
                            },
                            onHome = { vm.leaveMatchToHome() }
                        )
                    } else {
                        HomeScreen(profile, { vm.quickPlaySolo() }, { vm.navigateTo(it) }, { vm.claimDailyReward() })
                    }
                }

                AppScreen.Leaderboard -> LeaderboardScreen(
                    profile = profile,
                    recentMatches = recentMatches,
                    onBack = { vm.navigateBack() }
                )

                AppScreen.Profile -> ProfileScreen(
                    profile = profile,
                    settings = settings,
                    onSaveProfile = { name, avatar -> vm.updateProfile(name, avatar) },
                    onSelectTableTheme = { vm.selectOrBuyTableTheme(it) },
                    onSelectCardBack = { vm.selectOrBuyCardBack(it) },
                    onBack = { vm.navigateBack() }
                )

                AppScreen.Settings -> SettingsScreen(
                    settings = settings,
                    onToggleSound = { vm.toggleSound() },
                    onToggleMusic = { vm.toggleMusic() },
                    onToggleVibration = { vm.toggleVibration() },
                    onToggleProfanityFilter = { vm.toggleProfanityFilter() },
                    onDeleteAccountData = { vm.deleteAccountData() },
                    onBack = { vm.navigateBack() }
                )

                AppScreen.HowToPlay -> HowToPlayScreen(
                    isRomanUrdu = settings.tutorialLanguageRomanUrdu,
                    onToggleLanguage = { vm.setTutorialRomanUrdu(it) },
                    onBack = { vm.navigateBack() }
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
        ) { data ->
            Snackbar(
                containerColor = SurfaceElevated,
                contentColor = TextIvory,
                actionColor = GoldPrimary,
                snackbarData = data
            )
        }
    }
}
