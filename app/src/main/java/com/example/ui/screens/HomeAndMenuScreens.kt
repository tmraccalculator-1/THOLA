package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.PlayerProfile
import com.example.engine.BotDifficulty
import com.example.ui.AppScreen
import com.example.ui.LobbyConfig
import com.example.ui.components.AvatarCrest
import com.example.ui.components.CoinPill
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.theme.CinzelFamily
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.FeltDeep
import com.example.ui.theme.FeltEmerald
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SafeJade
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextIvory
import com.example.ui.theme.TextMuted
import com.example.ui.theme.WarningAmber

@Composable
fun SplashScreen() {
    val pulse = rememberInfiniteTransition(label = "splash")
    val scale by pulse.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "logo_scale"
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(listOf(FeltEmerald, ObsidianNight))
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(id = R.drawable.ic_thulla_logo),
                contentDescription = "Thulla Master Logo",
                modifier = Modifier
                    .size(116.dp)
                    .scale(scale)
                    .clip(RoundedCornerShape(26.dp))
                    .border(2.dp, GoldPrimary.copy(alpha = 0.7f), RoundedCornerShape(26.dp))
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "THULLA MASTER",
                style = MaterialTheme.typography.displayLarge,
                color = GoldLight
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.tagline),
                style = MaterialTheme.typography.bodyLarge,
                color = TextMuted
            )
        }
    }
}

@Composable
fun HomeScreen(
    profile: PlayerProfile,
    onQuickPlay: () -> Unit,
    onNavigate: (AppScreen) -> Unit,
    onClaimDaily: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Atmospheric hero table photograph background
        Image(
            painter = painterResource(id = R.drawable.img_home_hero),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            ObsidianNight.copy(alpha = 0.88f),
                            ObsidianNight.copy(alpha = 0.56f),
                            ObsidianNight.copy(alpha = 0.76f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: Profile pill + Daily reward + Coins + Settings
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = GlassSurface,
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier
                        .clickable { onNavigate(AppScreen.Profile) }
                        .testTag("home_profile_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AvatarCrest(profile.displayName, profile.avatarIndex, size = 36.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = profile.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextIvory,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "LVL ${profile.level}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldPrimary
                                )
                                Spacer(Modifier.width(6.dp))
                                LinearProgressIndicator(
                                    progress = { profile.xpIntoLevel / 250f },
                                    modifier = Modifier
                                        .width(56.dp)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp)),
                                    color = GoldPrimary,
                                    trackColor = Color.White.copy(alpha = 0.16f)
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (profile.canClaimDaily) {
                        Surface(
                            color = WarningAmber.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, WarningAmber),
                            modifier = Modifier
                                .clickable { onClaimDaily() }
                                .testTag("daily_reward_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.CardGiftcard, null, tint = GoldLight, modifier = Modifier.size(16.dp))
                                Text("+250", style = MaterialTheme.typography.labelLarge, color = GoldLight)
                            }
                        }
                    }
                    CoinPill(profile.coins)
                    Surface(
                        color = GlassSurface,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, GlassBorder)
                    ) {
                        IconButton(
                            onClick = { onNavigate(AppScreen.Settings) },
                            modifier = Modifier.testTag("home_settings_button")
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = GoldLight)
                        }
                    }
                }
            }

            // Center hero row: Brand title left, primary play cards right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1.1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_thulla_logo),
                            contentDescription = "Thulla Master crest",
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.5.dp, GoldPrimary, RoundedCornerShape(14.dp))
                        )
                        Surface(
                            color = GoldPrimary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "3–6 PLAYERS  •  ACE HIGH",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldLight,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "THULLA\nMASTER",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 44.sp,
                            lineHeight = 46.sp
                        ),
                        color = GoldLight
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Authentic Pakistani Bhabhi card rules, smart offline bots, and house rules.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextMuted,
                        maxLines = 2
                    )
                }

                Spacer(Modifier.width(24.dp))

                // Action cards column
                Column(
                    modifier = Modifier.width(280.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = GoldPrimary,
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onQuickPlay() }
                            .testTag("home_quick_play_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "PLAY NOW",
                                    fontFamily = CinzelFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp,
                                    color = ObsidianNight
                                )
                                Text(
                                    text = "Instant Offline Solo Table",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ObsidianNight.copy(alpha = 0.78f)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(ObsidianNight.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.PlayArrow, null, tint = ObsidianNight, modifier = Modifier.size(26.dp))
                            }
                        }
                    }

                    GlassSecondaryButton(
                        text = "Choose Mode & House Rules",
                        leadingIcon = Icons.Filled.Tune,
                        onClick = { onNavigate(AppScreen.ModeSelect) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "home_mode_select_button"
                    )
                }
            }

            // Bottom utility rail
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
            ) {
                HomeNavChip("How to Play", Icons.AutoMirrored.Filled.MenuBook, "nav_tutorial") {
                    onNavigate(AppScreen.HowToPlay)
                }
                HomeNavChip("Leaderboard", Icons.Filled.EmojiEvents, "nav_leaderboard") {
                    onNavigate(AppScreen.Leaderboard)
                }
                HomeNavChip("Themes & Profile", Icons.Filled.Style, "nav_profile") {
                    onNavigate(AppScreen.Profile)
                }
                HomeNavChip("Settings", Icons.Filled.Settings, "nav_settings") {
                    onNavigate(AppScreen.Settings)
                }
            }
        }
    }
}

@Composable
private fun HomeNavChip(
    label: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = GlassSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, GlassBorder),
        modifier = Modifier
            .height(48.dp)
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(icon, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = TextIvory, maxLines = 1)
        }
    }
}

@Composable
fun ModeSelectScreen(
    onBack: () -> Unit,
    onSelectSolo: () -> Unit,
    onSelectLan: () -> Unit
) {
    BackHandler { onBack() }
    var roadmapModal by remember { mutableStateOf<Pair<String, String>?>(null) }

    ScreenScaffold(title = "SELECT MODE", onBack = onBack) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ModeCard(
                title = "Offline Solo",
                subtitle = "Play 3–6 players vs Easy, Medium & Hard bots with custom house rules.",
                badge = "READY TO PLAY",
                badgeColor = SafeJade,
                icon = Icons.Filled.SmartToy,
                highlighted = true,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(0.84f)
                    .testTag("mode_solo_card"),
                onClick = onSelectSolo
            )
            ModeCard(
                title = "Local Wi-Fi",
                subtitle = "3–6 phones on the same Wi-Fi or hotspot. One phone acts as host, no internet.",
                badge = "READY TO PLAY",
                badgeColor = SafeJade,
                icon = Icons.Filled.Wifi,
                highlighted = true,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(0.84f)
                    .testTag("mode_lan_card"),
                onClick = onSelectLan
            )
            ModeCard(
                title = "Online Rooms",
                subtitle = "6-char private room codes, quick match, friends, chat & LiveKit voice.",
                badge = "PHASE 4–5",
                badgeColor = GoldPrimary,
                icon = Icons.Filled.Public,
                highlighted = false,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(0.84f)
                    .testTag("mode_online_card"),
                onClick = {
                    roadmapModal = "Online Server & Friends" to
                        "This build runs completely offline with no external backend attached. Authoritative Ktor WebSocket rooms, Firebase Auth, chat, and LiveKit voice are planned for Phases 4–5."
                }
            )
        }
    }

    roadmapModal?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = { roadmapModal = null },
            containerColor = DeepSlate,
            title = { Text(title, fontFamily = CinzelFamily, color = GoldLight) },
            text = { Text(body, color = TextMuted, style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                TextButton(onClick = { roadmapModal = null }) {
                    Text("Got It", color = GoldPrimary)
                }
            }
        )
    }
}

@Composable
private fun ModeCard(
    title: String,
    subtitle: String,
    badge: String,
    badgeColor: Color,
    icon: ImageVector,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = if (highlighted) FeltEmerald.copy(alpha = 0.72f) else GlassSurface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(if (highlighted) 2.dp else 1.dp, if (highlighted) GoldPrimary else GlassBorder),
        modifier = modifier.clickable { onClick() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(badgeColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = badgeColor, modifier = Modifier.size(26.dp))
                }
                Surface(
                    color = badgeColor.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Column {
                Text(title, fontFamily = CinzelFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = TextIvory)
                Spacer(Modifier.height(6.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
            }
            if (highlighted) {
                GoldPrimaryButton(text = "Configure Table", onClick = onClick, modifier = Modifier.fillMaxWidth())
            } else {
                GlassSecondaryButton(text = "View Details", onClick = onClick, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
fun LobbyScreen(
    config: LobbyConfig,
    onPlayerCountChange: (Int) -> Unit,
    onDifficultyChange: (BotDifficulty) -> Unit,
    onToggleTakeLeft: () -> Unit,
    onTurnTimerChange: (Int) -> Unit,
    onRoundsChange: (Int) -> Unit,
    onStartGame: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    ScreenScaffold(title = "TABLE SETUP", onBack = onBack) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Left: Seat & Difficulty
            Surface(
                color = GlassSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Players at Table", style = MaterialTheme.typography.titleLarge, color = GoldLight)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(3, 4, 5, 6).forEach { count ->
                            FilterChip(
                                selected = config.playerCount == count,
                                onClick = { onPlayerCountChange(count) },
                                label = { Text("$count Players", maxLines = 1) },
                                leadingIcon = if (config.playerCount == count) {
                                    { Icon(Icons.Filled.Groups, null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoldPrimary,
                                    selectedLabelColor = ObsidianNight,
                                    selectedLeadingIconColor = ObsidianNight
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("players_$count")
                            )
                        }
                    }

                    val dealText = when (config.playerCount) {
                        3 -> "Deal: 18, 17, 17 cards"
                        4 -> "Deal: 13 cards each"
                        5 -> "Deal: 11, 11, 10, 10, 10 cards"
                        else -> "Deal: 9, 9, 9, 9, 8, 8 cards"
                    }
                    Text(dealText, style = MaterialTheme.typography.labelSmall, color = TextMuted)

                    Text("Bot Difficulty", style = MaterialTheme.typography.titleLarge, color = GoldLight)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BotDifficulty.entries.forEach { diff ->
                            FilterChip(
                                selected = config.difficulty == diff,
                                onClick = { onDifficultyChange(diff) },
                                label = { Text(diff.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoldPrimary,
                                    selectedLabelColor = ObsidianNight
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("diff_${diff.name}")
                            )
                        }
                    }
                    Text(config.difficulty.subtitle, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                }
            }

            // Right: House rules & Deal button
            Surface(
                color = GlassSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("House Rules", style = MaterialTheme.typography.titleLarge, color = GoldLight)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Take Left Player's Hand", style = MaterialTheme.typography.titleMedium, color = TextIvory)
                                Text("Once per round on your turn", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                            }
                            Switch(
                                checked = config.takeLeftHandEnabled,
                                onCheckedChange = { onToggleTakeLeft() },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianNight,
                                    checkedTrackColor = GoldPrimary
                                ),
                                modifier = Modifier.testTag("toggle_take_left_hand")
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Timer, null, tint = GoldPrimary, modifier = Modifier.size(16.dp))
                            Text("Turn Timer", style = MaterialTheme.typography.titleMedium, color = TextIvory)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(15, 30, 45).forEach { sec ->
                                FilterChip(
                                    selected = config.turnTimerSeconds == sec,
                                    onClick = { onTurnTimerChange(sec) },
                                    label = { Text("${sec}s") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = GoldPrimary,
                                        selectedLabelColor = ObsidianNight
                                    ),
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }

                        Text("Series Length", style = MaterialTheme.typography.titleMedium, color = TextIvory)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1, 3, 5).forEach { rounds ->
                                FilterChip(
                                    selected = config.totalRounds == rounds,
                                    onClick = { onRoundsChange(rounds) },
                                    label = { Text(if (rounds == 1) "1 Round" else "$rounds Rounds") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = GoldPrimary,
                                        selectedLabelColor = ObsidianNight
                                    ),
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    GoldPrimaryButton(
                        text = "DEAL CARDS",
                        leadingIcon = Icons.Filled.PlayArrow,
                        onClick = onStartGame,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "deal_cards_button"
                    )
                }
            }
        }
    }
}

@Composable
fun ScreenScaffold(
    title: String,
    onBack: () -> Unit,
    trailing: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(FeltDeep, ObsidianNight)))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("screen_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = GoldLight)
                }
                Spacer(Modifier.width(4.dp))
                Text(title, style = MaterialTheme.typography.headlineLarge, color = GoldLight)
            }
            trailing?.invoke()
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            content()
        }
    }
}
