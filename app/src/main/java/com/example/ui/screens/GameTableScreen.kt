package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.CardBackTheme
import com.example.data.PlayerSettings
import com.example.data.TableTheme
import com.example.engine.Card
import com.example.engine.GameState
import com.example.engine.PlayerSeat
import com.example.engine.Suit
import com.example.ui.ReactionBubble
import com.example.ui.TableUiState
import com.example.ui.components.AvatarCrest
import com.example.ui.components.CardBackView
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.PlayingCardView
import com.example.ui.theme.CinzelFamily
import com.example.ui.theme.CrimsonVelvetDeep
import com.example.ui.theme.CrimsonVelvetMid
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.FeltDeep
import com.example.ui.theme.FeltEmerald
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.MahoganyDark
import com.example.ui.theme.MahoganyRich
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.OnyxNoirDeep
import com.example.ui.theme.OnyxNoirMid
import com.example.ui.theme.RoyalBlueFeltDeep
import com.example.ui.theme.RoyalBlueFeltMid
import com.example.ui.theme.SafeJade
import com.example.ui.theme.TextIvory
import com.example.ui.theme.TextMuted
import com.example.ui.theme.ThullaCrimson
import com.example.ui.theme.ThullaGlow
import com.example.ui.theme.WarningAmber
import kotlin.math.roundToInt

private data class NormalizedSeatPos(val xFraction: Float, val yFraction: Float)

/**
 * Counter-clockwise seat positions around the oval table.
 * Seat 0 = bottom (You). Index increments go right -> top-right -> top -> top-left -> left.
 */
private fun opponentPositionsFor(playerCount: Int): List<Pair<Int, NormalizedSeatPos>> = when (playerCount) {
    3 -> listOf(
        1 to NormalizedSeatPos(0.84f, 0.36f),
        2 to NormalizedSeatPos(0.16f, 0.36f)
    )
    4 -> listOf(
        1 to NormalizedSeatPos(0.87f, 0.44f),
        2 to NormalizedSeatPos(0.50f, 0.14f),
        3 to NormalizedSeatPos(0.13f, 0.44f)
    )
    5 -> listOf(
        1 to NormalizedSeatPos(0.88f, 0.46f),
        2 to NormalizedSeatPos(0.71f, 0.14f),
        3 to NormalizedSeatPos(0.29f, 0.14f),
        4 to NormalizedSeatPos(0.12f, 0.46f)
    )
    else -> listOf(
        1 to NormalizedSeatPos(0.89f, 0.50f),
        2 to NormalizedSeatPos(0.78f, 0.16f),
        3 to NormalizedSeatPos(0.50f, 0.12f),
        4 to NormalizedSeatPos(0.22f, 0.16f),
        5 to NormalizedSeatPos(0.11f, 0.50f)
    )
}

@Composable
fun GameTableScreen(
    uiState: TableUiState,
    settings: PlayerSettings,
    onCardTapped: (Card) -> Unit,
    onCardSwiped: (Card) -> Unit,
    onTakeLeftHand: () -> Unit,
    onSendPhrase: (String) -> Unit,
    onPauseToggle: (Boolean) -> Unit,
    onRestartRound: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleVibration: () -> Unit,
    onLeaveToHome: () -> Unit
) {
    val gState = uiState.gameState ?: return
    BackHandler { onPauseToggle(!uiState.pausedMenuOpen) }

    var chatDrawerOpen by remember { mutableStateOf(false) }
    val quickPhrases = listOf("Wah! 🔥", "THULLA! 😂", "Bach gaye! 😅", "Oho! 😮", "Well played!", "Jaldi khelo!")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
    ) {
        // Table felt background
        TableFeltBackdrop(theme = settings.tableTheme)

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val tableW = maxWidth
            val tableH = maxHeight

            // Top HUD bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = GlassSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GlassBorder)
                    ) {
                        Text(
                            text = "Trick ${gState.trickNumber}  •  R${uiState.currentSeriesRound}/${gState.houseRules.totalRounds}",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldLight,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    if (gState.trickNumber == 1) {
                        Surface(
                            color = SafeJade.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, SafeJade)
                        ) {
                            Text(
                                text = "1st TRICK SAFE",
                                style = MaterialTheme.typography.labelSmall,
                                color = SafeJade,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    } else {
                        gState.ledSuit?.let { suit ->
                            SuitPill(suit = suit)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = GlassSurface,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, GlassBorder)
                    ) {
                        IconButton(onClick = onToggleSound, modifier = Modifier.testTag("table_sound_toggle")) {
                            Icon(
                                if (settings.soundEnabled) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                                contentDescription = "Toggle sound",
                                tint = if (settings.soundEnabled) GoldLight else TextMuted
                            )
                        }
                    }
                    Surface(
                        color = GlassSurface,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, GlassBorder)
                    ) {
                        IconButton(onClick = { onPauseToggle(true) }, modifier = Modifier.testTag("table_pause_button")) {
                            Icon(Icons.Filled.Pause, contentDescription = "Pause menu", tint = GoldLight)
                        }
                    }
                }
            }

            // Opponent Seats positioned counter-clockwise around the oval
            opponentPositionsFor(gState.playerCount).forEach { (seatIdx, pos) ->
                val seat = gState.seats[seatIdx]
                val isTurn = gState.currentTurnSeat == seatIdx && !uiState.isResolvingAnimation
                val isSafe = gState.isSafe(seatIdx)
                val cardCount = gState.handOf(seatIdx).size
                val reaction = uiState.reactions.lastOrNull { it.seatIndex == seatIdx }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset {
                            IntOffset(
                                x = (tableW.toPx() * pos.xFraction - 66.dp.toPx()).roundToInt(),
                                y = (tableH.toPx() * pos.yFraction - 34.dp.toPx()).roundToInt()
                            )
                        }
                ) {
                    OpponentSeatBadge(
                        seat = seat,
                        cardCount = cardCount,
                        isTurn = isTurn,
                        isSafe = isSafe,
                        timerProgress = if (isTurn && uiState.turnSecondsTotal > 0) {
                            uiState.turnSecondsLeft / uiState.turnSecondsTotal.toFloat()
                        } else 1f,
                        cardBackTheme = settings.cardBackTheme,
                        reaction = reaction
                    )
                }
            }

            // Center Oval Area: Trick Pile + Discard Pile to the right
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = (-24).dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(26.dp)
            ) {
                // Center trick pile
                Box(
                    modifier = Modifier
                        .size(width = 210.dp, height = 116.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (uiState.displayTrick.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(width = 128.dp, height = 78.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.2.dp, GoldPrimary.copy(alpha = 0.25f), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (gState.trickNumber == 1) "PLAY A♠" else "TRICK PILE",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldLight.copy(alpha = 0.45f)
                            )
                        }
                    } else {
                        uiState.displayTrick.forEachIndexed { idx, play ->
                            val fanX = ((idx - (uiState.displayTrick.size - 1) / 2f) * 32f).dp
                            val rot = ((idx - (uiState.displayTrick.size - 1) / 2f) * 7f)
                            val cardOwner = gState.seats[play.seatIndex].name.take(8)
                            Column(
                                modifier = Modifier
                                    .offset(x = fanX)
                                    .zIndex(idx.toFloat())
                                    .rotate(rot),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                PlayingCardView(
                                    card = play.card,
                                    width = 58.dp,
                                    height = 84.dp,
                                    isThullaCard = play.isThulla
                                )
                                Text(
                                    text = cardOwner,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (play.isThulla) ThullaGlow else TextIvory.copy(alpha = 0.85f),
                                    fontSize = 8.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Discard pile stack
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(contentAlignment = Alignment.Center) {
                        if (gState.discardPile.isNotEmpty()) {
                            CardBackView(
                                theme = settings.cardBackTheme,
                                width = 42.dp,
                                height = 60.dp,
                                modifier = Modifier.offset(x = 2.dp, y = 2.dp)
                            )
                            CardBackView(
                                theme = settings.cardBackTheme,
                                width = 42.dp,
                                height = 60.dp
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(width = 42.dp, height = 60.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .border(1.dp, GoldPrimary.copy(alpha = 0.25f), RoundedCornerShape(7.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("0", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "DISCARD (${gState.discardPile.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldLight.copy(alpha = 0.72f),
                        fontSize = 8.sp
                    )
                }
            }

            // Toast / status banner
            AnimatedVisibility(
                visible = uiState.toastBanner != null && uiState.thullaOverlay == null,
                enter = fadeIn() + scaleIn(initialScale = 0.9f),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 46.dp)
                    .zIndex(5f)
            ) {
                Surface(
                    color = ObsidianNight.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.65f))
                ) {
                    Text(
                        text = uiState.toastBanner.orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        color = GoldLight,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }
            }

            // Human player seat + fanned hand at bottom
            val myHand = gState.handOf(0)
            val isMyTurn = gState.currentTurnSeat == 0 && !uiState.isResolvingAnimation
            val myReaction = uiState.reactions.lastOrNull { it.seatIndex == 0 }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Human turn indicator + reaction bubble + House Rule Take Left Hand
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    // Left corner: Quick Phrases button
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = GlassSurface,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            IconButton(
                                onClick = { chatDrawerOpen = !chatDrawerOpen },
                                modifier = Modifier.testTag("quick_chat_button")
                            ) {
                                Icon(Icons.Filled.ChatBubbleOutline, "Quick chat", tint = GoldLight)
                            }
                        }
                        if (gState.isSafe(0)) {
                            Surface(
                                color = SafeJade.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, SafeJade)
                            ) {
                                Text(
                                    "YOU ARE SAFE",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SafeJade,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        } else if (isMyTurn) {
                            Surface(
                                color = GoldPrimary.copy(alpha = 0.92f),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    text = "YOUR TURN • ${uiState.turnSecondsLeft}s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ObsidianNight,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    // My reaction bubble
                    if (myReaction != null) {
                        Surface(
                            color = GoldLight,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                myReaction.text,
                                color = ObsidianNight,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Right corner: Optional House Rule Take Left Hand
                    if (uiState.canTakeLeftHand && uiState.takeLeftTargetName != null) {
                        Surface(
                            color = WarningAmber,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .clickable { onTakeLeftHand() }
                                .testTag("take_left_hand_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Filled.SwapHoriz, null, tint = ObsidianNight, modifier = Modifier.size(16.dp))
                                Text(
                                    "Take ${uiState.takeLeftTargetName}'s Hand",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ObsidianNight
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "${myHand.size} cards",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldLight.copy(alpha = 0.85f),
                            modifier = Modifier.padding(end = 6.dp, bottom = 4.dp)
                        )
                    }
                }

                // Quick phrase picker bar
                AnimatedVisibility(visible = chatDrawerOpen) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickPhrases.forEach { phrase ->
                            Surface(
                                color = ObsidianNight.copy(alpha = 0.9f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .clickable {
                                        onSendPhrase(phrase)
                                        chatDrawerOpen = false
                                    }
                            ) {
                                Text(
                                    phrase,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextIvory,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                // Player's fanned hand
                PlayerHandFan(
                    hand = myHand,
                    legalMoves = if (isMyTurn) uiState.legalMoves else emptySet(),
                    selectedCard = uiState.selectedCard,
                    onCardTapped = onCardTapped,
                    onCardSwiped = onCardSwiped
                )
            }
        }

        // Giant THULLA! slam overlay
        AnimatedVisibility(
            visible = uiState.thullaOverlay != null,
            enter = scaleIn(
                initialScale = 0.4f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
            ) + fadeIn(),
            exit = scaleOut(targetScale = 1.15f) + fadeOut(),
            modifier = Modifier
                .fillMaxSize()
                .zIndex(20f)
        ) {
            uiState.thullaOverlay?.let { overlay ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                listOf(ThullaCrimson.copy(alpha = 0.42f), Color.Transparent)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = ObsidianNight.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(3.dp, ThullaGlow),
                        shadowElevation = 24.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 34.dp, vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "THULLA!",
                                fontFamily = CinzelFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 44.sp,
                                color = ThullaGlow,
                                letterSpacing = 4.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${overlay.byName} dropped ${overlay.cardLabel}",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextIvory
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${overlay.victimName} picks up ${overlay.pickedUpCount} cards!",
                                style = MaterialTheme.typography.bodyLarge,
                                color = GoldLight
                            )
                        }
                    }
                }
            }
        }

        // Pause menu dialog
        if (uiState.pausedMenuOpen) {
            AlertDialog(
                onDismissRequest = { onPauseToggle(false) },
                containerColor = DeepSlate,
                title = {
                    Text("GAME PAUSED", fontFamily = CinzelFamily, color = GoldLight)
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassSecondaryButton(
                                text = if (settings.soundEnabled) "Sound ON" else "Sound OFF",
                                onClick = onToggleSound,
                                modifier = Modifier.weight(1f)
                            )
                            GlassSecondaryButton(
                                text = if (settings.vibrationEnabled) "Vibrate ON" else "Vibrate OFF",
                                onClick = onToggleVibration,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        GlassSecondaryButton(
                            text = "Restart Round",
                            leadingIcon = Icons.Filled.Refresh,
                            onClick = {
                                onPauseToggle(false)
                                onRestartRound()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        GlassSecondaryButton(
                            text = "Exit to Home",
                            onClick = onLeaveToHome,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    GoldPrimaryButton(
                        text = "Resume",
                        leadingIcon = Icons.Filled.PlayArrow,
                        onClick = { onPauseToggle(false) }
                    )
                }
            )
        }
    }
}

@Composable
private fun TableFeltBackdrop(theme: TableTheme) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (theme == TableTheme.EMERALD) {
            Image(
                painter = painterResource(id = R.drawable.img_felt_texture),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val (mid, deep) = when (theme) {
                TableTheme.ROYAL_BLUE -> RoyalBlueFeltMid to RoyalBlueFeltDeep
                TableTheme.CRIMSON -> CrimsonVelvetMid to CrimsonVelvetDeep
                TableTheme.ONYX -> OnyxNoirMid to OnyxNoirDeep
                TableTheme.EMERALD -> FeltEmerald to FeltDeep
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.radialGradient(listOf(mid, deep, ObsidianNight)))
            )
        }

        // Elegant mahogany & double gold oval rim framing the playing table
        Canvas(modifier = Modifier.fillMaxSize()) {
            val padX = size.width * 0.045f
            val padY = size.height * 0.08f
            val ovalSize = Size(size.width - padX * 2, size.height - padY * 2)
            val ovalTopLeft = Offset(padX, padY)
            drawRoundRect(
                color = MahoganyDark.copy(alpha = 0.72f),
                topLeft = ovalTopLeft,
                size = ovalSize,
                cornerRadius = CornerRadius(ovalSize.height * 0.48f, ovalSize.height * 0.48f),
                style = Stroke(width = 18.dp.toPx())
            )
            drawRoundRect(
                color = MahoganyRich.copy(alpha = 0.5f),
                topLeft = ovalTopLeft,
                size = ovalSize,
                cornerRadius = CornerRadius(ovalSize.height * 0.48f, ovalSize.height * 0.48f),
                style = Stroke(width = 8.dp.toPx())
            )
            drawRoundRect(
                color = GoldPrimary.copy(alpha = 0.52f),
                topLeft = Offset(padX + 10.dp.toPx(), padY + 10.dp.toPx()),
                size = Size(ovalSize.width - 20.dp.toPx(), ovalSize.height - 20.dp.toPx()),
                cornerRadius = CornerRadius(ovalSize.height * 0.46f, ovalSize.height * 0.46f),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
    }
}

@Composable
private fun OpponentSeatBadge(
    seat: PlayerSeat,
    cardCount: Int,
    isTurn: Boolean,
    isSafe: Boolean,
    timerProgress: Float,
    cardBackTheme: CardBackTheme,
    reaction: ReactionBubble?
) {
    val scale by animateFloatAsState(if (isTurn) 1.07f else 1f, label = "turn_scale")

    Box(modifier = Modifier.scale(scale)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Reaction bubble floating above avatar
            if (reaction != null) {
                Surface(
                    color = GoldLight,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.padding(bottom = 2.dp)
                ) {
                    Text(
                        reaction.text,
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianNight,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Surface(
                color = GlassSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    width = if (isTurn) 2.dp else 1.dp,
                    color = when {
                        isSafe -> SafeJade
                        isTurn -> GoldPrimary
                        else -> GlassBorder
                    }
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(40.dp)) {
                        if (isTurn) {
                            Canvas(modifier = Modifier.size(40.dp)) {
                                drawArc(
                                    color = if (timerProgress < 0.3f) ThullaCrimson else GoldPrimary,
                                    startAngle = -90f,
                                    sweepAngle = 360f * timerProgress,
                                    useCenter = false,
                                    style = Stroke(width = 3.dp.toPx())
                                )
                            }
                        }
                        AvatarCrest(
                            name = seat.name,
                            avatarIndex = seat.avatarIndex,
                            size = 33.dp,
                            borderColor = if (isSafe) SafeJade else if (isTurn) GoldLight else GoldPrimary.copy(alpha = 0.45f)
                        )
                    }
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = seat.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = TextIvory,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 11.sp
                            )
                            Icon(Icons.Filled.MicOff, contentDescription = null, tint = TextMuted, modifier = Modifier.size(10.dp))
                        }
                        if (isSafe) {
                            Text("SAFE ✓", style = MaterialTheme.typography.labelSmall, color = SafeJade, fontSize = 9.sp)
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                CardBackView(theme = cardBackTheme, width = 14.dp, height = 20.dp)
                                Text(
                                    text = "$cardCount",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldLight,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SuitPill(suit: Suit) {
    Surface(
        color = if (suit.isRed) Color(0xFF4A1515) else Color(0xFF15241E),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (suit.isRed) Color(0xFFE57373) else GoldPrimary.copy(alpha = 0.6f))
    ) {
        Text(
            text = "LED: ${suit.symbol} ${suit.displayName}",
            style = MaterialTheme.typography.labelSmall,
            color = TextIvory,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun PlayerHandFan(
    hand: List<Card>,
    legalMoves: Set<Card>,
    selectedCard: Card?,
    onCardTapped: (Card) -> Unit,
    onCardSwiped: (Card) -> Unit
) {
    if (hand.isEmpty()) return
    val scrollState = rememberScrollState()
    val cardW = 64.dp
    val cardH = 92.dp
    val overlapSpacing = when {
        hand.size <= 9 -> (-10).dp
        hand.size <= 14 -> (-20).dp
        else -> (-28).dp
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(114.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(scrollState)
                .padding(horizontal = 24.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(overlapSpacing),
            verticalAlignment = Alignment.Bottom
        ) {
            hand.forEachIndexed { idx, card ->
                val isLegal = card in legalMoves
                val isSelected = selectedCard == card
                val mid = (hand.size - 1) / 2f
                val angle = ((idx - mid) * 1.1f).coerceIn(-8f, 8f)
                PlayingCardView(
                    card = card,
                    width = cardW,
                    height = cardH,
                    isLegal = isLegal,
                    isSelected = isSelected,
                    modifier = Modifier
                        .zIndex(if (isSelected) 99f else idx.toFloat())
                        .rotate(if (isSelected) 0f else angle),
                    onClick = { onCardTapped(card) },
                    onSwipePlay = { onCardSwiped(card) }
                )
            }
        }
    }
}
