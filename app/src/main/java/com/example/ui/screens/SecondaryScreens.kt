package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CardBackTheme
import com.example.data.MatchRecordEntity
import com.example.data.PlayerProfile
import com.example.data.PlayerSettings
import com.example.data.TableTheme
import com.example.engine.Card
import com.example.engine.Rank
import com.example.engine.Suit
import com.example.ui.RoundSummary
import com.example.ui.components.AvatarCrest
import com.example.ui.components.CardBackView
import com.example.ui.components.CoinPill
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.PlayingCardView
import com.example.ui.theme.CinzelFamily
import com.example.ui.theme.CrimsonVelvetMid
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.FeltDeep
import com.example.ui.theme.FeltEmerald
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.OnyxNoirMid
import com.example.ui.theme.RoyalBlueFeltMid
import com.example.ui.theme.SafeJade
import com.example.ui.theme.TextIvory
import com.example.ui.theme.TextMuted
import com.example.ui.theme.ThullaCrimson
import com.example.ui.theme.ThullaGlow
import com.example.ui.theme.WarningAmber

@Composable
fun RoundResultScreen(
    summary: RoundSummary,
    seriesBhabhiCounts: Map<String, Int>,
    onNextRound: () -> Unit,
    onPlayAgain: () -> Unit,
    onHome: () -> Unit
) {
    BackHandler { onHome() }
    val hasMoreRounds = summary.roundNumberInSeries < summary.totalRoundsInSeries

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    listOf(
                        if (summary.userWasSafe) FeltEmerald else Color(0xFF471616),
                        ObsidianNight
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (summary.userWasSafe) "SAFE! WELL PLAYED" else "OH NO — YOU'RE BHABHI!",
                        fontFamily = CinzelFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp,
                        color = if (summary.userWasSafe) GoldLight else ThullaGlow
                    )
                    Text(
                        text = "Round ${summary.roundNumberInSeries} of ${summary.totalRoundsInSeries}  •  ${summary.tricksPlayed} tricks played",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatChip("+${summary.xpEarned} XP", GoldPrimary)
                    StatChip("+${summary.coinsEarned} Coins", WarningAmber)
                }
            }

            // Middle columns: Podium & Your Stats
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    color = GlassSurface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .padding(16.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Round Standings", style = MaterialTheme.typography.titleLarge, color = GoldLight)
                        summary.safeOrderNames.forEachIndexed { idx, name ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SafeJade.copy(alpha = 0.14f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("#${idx + 1}  $name", style = MaterialTheme.typography.titleMedium, color = TextIvory)
                                Text("SAFE", style = MaterialTheme.typography.labelSmall, color = SafeJade)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ThullaCrimson.copy(alpha = 0.24f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(summary.bhabhiName, style = MaterialTheme.typography.titleMedium, color = TextIvory)
                            Text("BHABHI", style = MaterialTheme.typography.labelSmall, color = ThullaGlow)
                        }
                    }
                }

                Surface(
                    color = GlassSurface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier
                        .weight(0.9f)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .padding(16.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Your Performance", style = MaterialTheme.typography.titleLarge, color = GoldLight)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MiniStatBox("Rank", "#${summary.userFinishRank}", Modifier.weight(1f))
                            MiniStatBox("Thullas", "${summary.userThullas}", Modifier.weight(1f))
                            MiniStatBox("Picked Up", "${summary.userPickups}", Modifier.weight(1f))
                        }
                        if (seriesBhabhiCounts.isNotEmpty() && summary.totalRoundsInSeries > 1) {
                            HorizontalDivider(color = GlassBorder)
                            Text("Series Bhabhi Tally", style = MaterialTheme.typography.titleMedium, color = GoldLight)
                            seriesBhabhiCounts.entries.sortedByDescending { it.value }.forEach { (name, count) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(name, color = TextIvory, style = MaterialTheme.typography.bodyLarge)
                                    Text("$count× Bhabhi", color = ThullaGlow, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            // Bottom buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
            ) {
                GlassSecondaryButton(text = "Home", leadingIcon = Icons.Filled.Home, onClick = onHome)
                if (hasMoreRounds) {
                    GoldPrimaryButton(
                        text = "Next Round (${summary.roundNumberInSeries + 1}/${summary.totalRoundsInSeries})",
                        leadingIcon = Icons.Filled.PlayArrow,
                        onClick = onNextRound,
                        testTag = "next_round_button"
                    )
                } else {
                    GoldPrimaryButton(
                        text = "Play Again",
                        leadingIcon = Icons.Filled.Replay,
                        onClick = onPlayAgain,
                        testTag = "play_again_button"
                    )
                }
            }
        }
    }
}

@Composable
fun HowToPlayScreen(
    isRomanUrdu: Boolean,
    onToggleLanguage: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val steps = if (isRomanUrdu) {
        listOf(
            "1. A♠ se Shuru" to "Jiske paas Ace of Spades (Hukum ka Yakka) hota hai woh pehli chaal mein A♠ zaroor khelta hai.",
            "2. Rang Follow Karein" to "Agar aapke paas usi suit ka card hai jo led kiya gaya hai, to aapko wahi suit khelna hoga.",
            "3. Pehli Chaal Safe Hai!" to "Pehli chaal mein koi card nahi uthata — chahe kisi ke paas Spades na ho, sab cards discard ho jaate hain.",
            "4. THULLA!" to "Dusri chaal se, agar aapke paas led suit nahi hai to koi bhi card phenk dein! Chaal foran khatam hogi aur sabse bada led-suit wala player saare cards uthayega.",
            "5. Safe aur Bhabhi" to "Jiske saare cards khatam ho jayein woh SAFE ho jaata hai. Aakhir mein jis player ke paas cards bache rahein woh BHABHI haarta hai.",
            "6. Khaali Haath Lead" to "Agar aap aakhri card se jeet kar lead karna ho, to discard pile se 1 random card utha kar lead karein."
        )
    } else {
        listOf(
            "1. Ace of Spades Starts" to "Whoever holds the Ace of Spades (A♠) starts the round and must play it on Trick 1.",
            "2. Follow the Led Suit" to "Play moves counter-clockwise. You must play a card of the led suit if you have one.",
            "3. First Trick is Safe" to "On Trick 1, there is NO pickup penalty even if someone cannot follow Spades. All cards go to the discard pile.",
            "4. THULLA!" to "From Trick 2 onward, if you cannot follow the led suit, play any card. The trick ends immediately and whoever played the highest led-suit card picks up ALL cards in the trick!",
            "5. Safe & The Bhabhi" to "When you run out of cards you are SAFE and leave the round. The last player holding cards loses as the BHABHI.",
            "6. Empty-Hand Lead Rule" to "If you shed your last card on a winning discard and must lead next, draw 1 random card from the discard pile and lead it."
        )
    }

    ScreenScaffold(
        title = if (isRomanUrdu) "KHELNE KA TAREEKA" else "HOW TO PLAY",
        onBack = onBack,
        trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(end = 12.dp)) {
                FilterChip(
                    selected = !isRomanUrdu,
                    onClick = { onToggleLanguage(false) },
                    label = { Text("English") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GoldPrimary,
                        selectedLabelColor = ObsidianNight
                    ),
                    modifier = Modifier.height(48.dp)
                )
                FilterChip(
                    selected = isRomanUrdu,
                    onClick = { onToggleLanguage(true) },
                    label = { Text("Roman Urdu") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GoldPrimary,
                        selectedLabelColor = ObsidianNight
                    ),
                    modifier = Modifier.height(48.dp)
                )
            }
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1.3f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(steps) { (heading, desc) ->
                    Surface(
                        color = GlassSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, GlassBorder)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(heading, style = MaterialTheme.typography.titleMedium, color = GoldLight)
                            Spacer(Modifier.height(4.dp))
                            Text(desc, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                        }
                    }
                }
            }

            // Visual interactive Thulla example card panel
            Surface(
                color = FeltEmerald.copy(alpha = 0.6f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.5.dp, GoldPrimary.copy(alpha = 0.6f)),
                modifier = Modifier
                    .weight(0.9f)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("THULLA EXAMPLE", fontFamily = CinzelFamily, color = GoldLight, fontSize = 16.sp)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy((-8).dp), verticalAlignment = Alignment.CenterVertically) {
                        PlayingCardView(Card(Suit.HEARTS, Rank.FIVE), width = 56.dp, height = 82.dp)
                        PlayingCardView(Card(Suit.HEARTS, Rank.KING), width = 56.dp, height = 82.dp, isSelected = true)
                        PlayingCardView(Card(Suit.SPADES, Rank.TWO), width = 56.dp, height = 82.dp, isThullaCard = true)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = if (isRomanUrdu) {
                            "Led suit Hearts (♥) tha. Teesre player ne 2♠ phenk kar THULLA diya! K♥ sabse bada hai — isliye K♥ wala player teeno cards uthayega."
                        } else {
                            "Hearts (♥) was led. The 3rd player had no Hearts and played 2♠ for a THULLA! K♥ is highest, so its player picks up all 3 cards."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextIvory
                    )
                }
            }
        }
    }
}

@Composable
fun LeaderboardScreen(
    profile: PlayerProfile,
    recentMatches: List<MatchRecordEntity>,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val rivals = remember(profile.wins, profile.xp) {
        listOf(
            Triple(profile.displayName, profile.xp, profile.wins),
            Triple("Hamza (Pro Bot)", 1420, 14),
            Triple("Ayesha (Ace)", 1180, 11),
            Triple("Bilal (Shahi)", 890, 9),
            Triple("Zainab", 640, 6)
        ).sortedByDescending { it.second }
    }

    ScreenScaffold(title = "LEADERBOARD & HISTORY", onBack = onBack) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                color = GlassSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.EmojiEvents, null, tint = GoldPrimary)
                        Text("Local Club Standings", style = MaterialTheme.typography.titleLarge, color = GoldLight)
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(rivals.indices.toList()) { idx ->
                            val (name, xp, wins) = rivals[idx]
                            val isYou = name == profile.displayName
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isYou) GoldPrimary.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.04f))
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "#${idx + 1}  $name",
                                    color = if (isYou) GoldLight else TextIvory,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text("$xp XP • $wins W", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                        }
                    }
                }
            }

            Surface(
                color = GlassSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Recent Matches", style = MaterialTheme.typography.titleLarge, color = GoldLight)
                    Spacer(Modifier.height(8.dp))
                    if (recentMatches.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Play a round to log your match history!", color = TextMuted, style = MaterialTheme.typography.bodyLarge)
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(recentMatches) { m ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (m.wasSafe) SafeJade.copy(alpha = 0.14f) else ThullaCrimson.copy(alpha = 0.16f)
                                        )
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            if (m.wasSafe) "SAFE (#${m.finishRank}) • ${m.playerCount}P" else "BHABHI • ${m.playerCount}P",
                                            color = if (m.wasSafe) SafeJade else ThullaGlow,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Text("${m.botDifficulty} • ${m.thullasGiven} Thullas", color = TextMuted, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    Text("+${m.xpEarned} XP", color = GoldLight, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(
    profile: PlayerProfile,
    settings: PlayerSettings,
    onSaveProfile: (String, Int) -> Unit,
    onSelectTableTheme: (TableTheme) -> Unit,
    onSelectCardBack: (CardBackTheme) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var draftName by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var draftAvatar by remember(profile.avatarIndex) { mutableIntStateOf(profile.avatarIndex) }

    ScreenScaffold(
        title = "PROFILE & THEMES",
        onBack = onBack,
        trailing = { CoinPill(profile.coins, modifier = Modifier.padding(end = 16.dp)) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Left: Profile edit & stats
            Surface(
                color = GlassSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AvatarCrest(draftName, draftAvatar, size = 50.dp)
                        OutlinedTextField(
                            value = draftName,
                            onValueChange = { if (it.length <= 18) draftName = it },
                            label = { Text("Display Name") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                unfocusedBorderColor = GlassBorder,
                                focusedTextColor = TextIvory,
                                unfocusedTextColor = TextIvory
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (0..5).forEach { idx ->
                            AvatarCrest(
                                name = "Avatar $idx",
                                avatarIndex = idx,
                                size = 38.dp,
                                borderColor = if (draftAvatar == idx) GoldPrimary else Color.Transparent,
                                modifier = Modifier.clickable { draftAvatar = idx }
                            )
                        }
                    }
                    GoldPrimaryButton(
                        text = "Save Profile",
                        onClick = { onSaveProfile(draftName, draftAvatar) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider(color = GlassBorder)
                    Text("Career Stats • Level ${profile.level}", style = MaterialTheme.typography.titleMedium, color = GoldLight)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniStatBox("Games", "${profile.gamesPlayed}", Modifier.weight(1f))
                        MiniStatBox("Wins", "${profile.wins}", Modifier.weight(1f))
                        MiniStatBox("Win %", "${profile.winRatePercent}%", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniStatBox("Bhabhi", "${profile.timesBhabhi}", Modifier.weight(1f))
                        MiniStatBox("Streak", "${profile.bestStreak}", Modifier.weight(1f))
                        MiniStatBox("Thullas", "${profile.thullasDealt}", Modifier.weight(1f))
                    }
                }
            }

            // Right: Unlockable Table Themes & Card Backs
            Surface(
                color = GlassSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .weight(1.05f)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Table Felt Themes", style = MaterialTheme.typography.titleLarge, color = GoldLight)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        TableTheme.entries.forEach { theme ->
                            val unlocked = theme.name in settings.unlockedTables
                            val active = settings.tableTheme == theme
                            val swatch = when (theme) {
                                TableTheme.EMERALD -> FeltEmerald
                                TableTheme.ROYAL_BLUE -> RoyalBlueFeltMid
                                TableTheme.CRIMSON -> CrimsonVelvetMid
                                TableTheme.ONYX -> OnyxNoirMid
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) GoldPrimary.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.04f))
                                    .border(if (active) 2.dp else 1.dp, if (active) GoldPrimary else GlassBorder, RoundedCornerShape(12.dp))
                                    .clickable { onSelectTableTheme(theme) }
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .border(1.dp, GoldLight.copy(alpha = 0.6f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (active) Icon(Icons.Filled.Check, null, tint = GoldLight, modifier = Modifier.size(16.dp))
                                    else if (!unlocked) Icon(Icons.Filled.Lock, null, tint = GoldLight, modifier = Modifier.size(14.dp))
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(theme.displayName.substringBefore(" "), style = MaterialTheme.typography.labelSmall, color = TextIvory, maxLines = 1)
                                Text(
                                    if (unlocked) (if (active) "Active" else "Owned") else "${theme.costCoins}★",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (unlocked) SafeJade else GoldLight,
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }

                    Text("Card Back Designs", style = MaterialTheme.typography.titleLarge, color = GoldLight)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        CardBackTheme.entries.forEach { back ->
                            val unlocked = back.name in settings.unlockedCardBacks
                            val active = settings.cardBackTheme == back
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) GoldPrimary.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.04f))
                                    .border(if (active) 2.dp else 1.dp, if (active) GoldPrimary else GlassBorder, RoundedCornerShape(12.dp))
                                    .clickable { onSelectCardBack(back) }
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CardBackView(theme = back, width = 36.dp, height = 52.dp)
                                Spacer(Modifier.height(4.dp))
                                Text(back.displayName.substringBefore(" "), style = MaterialTheme.typography.labelSmall, color = TextIvory, maxLines = 1)
                                Text(
                                    if (unlocked) (if (active) "Active" else "Owned") else "${back.costCoins}★",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (unlocked) SafeJade else GoldLight,
                                    fontSize = 9.sp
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
fun SettingsScreen(
    settings: PlayerSettings,
    onToggleSound: () -> Unit,
    onToggleMusic: () -> Unit,
    onToggleVibration: () -> Unit,
    onToggleProfanityFilter: () -> Unit,
    onDeleteAccountData: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    ScreenScaffold(title = "SETTINGS", onBack = onBack) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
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
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Audio & Haptics", style = MaterialTheme.typography.titleLarge, color = GoldLight)
                    SettingSwitchRow("Card & Thulla Sound FX", "Crisp audio cues on plays & slams", settings.soundEnabled, onToggleSound)
                    SettingSwitchRow("Background Music", "Soft ambient card-room music", settings.musicEnabled, onToggleMusic)
                    SettingSwitchRow("Vibration", "Haptic slams on Thulla & round end", settings.vibrationEnabled, onToggleVibration)
                    SettingSwitchRow("Chat Word Filter", "Filter abusive words in quick chat", settings.chatProfanityFilter, onToggleProfanityFilter)
                }
            }

            Surface(
                color = GlassSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Privacy & Safety", style = MaterialTheme.typography.titleLarge, color = GoldLight)
                    Text(
                        "Thulla Master contains zero real-money betting or gambling. Coins are strictly cosmetic and earned by playing.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                    GlassSecondaryButton(
                        text = "Privacy Policy",
                        leadingIcon = Icons.Filled.PrivacyTip,
                        onClick = { showPrivacyDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                    GlassSecondaryButton(
                        text = "Delete All Local Data",
                        leadingIcon = Icons.Filled.DeleteForever,
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "delete_data_button"
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "Thulla Master v1.0  •  Pure Kotlin Engine",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = DeepSlate,
            title = { Text("Privacy Policy", fontFamily = CinzelFamily, color = GoldLight) },
            text = {
                Text(
                    "In offline mode, all game stats, coins, match history, and preferences remain strictly on your device. No personal information is uploaded, sold, or shared. You may delete all stored data at any time using 'Delete All Local Data'.",
                    color = TextMuted,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text("Close", color = GoldPrimary) }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = DeepSlate,
            title = { Text("Delete Local Data?", fontFamily = CinzelFamily, color = ThullaGlow) },
            text = {
                Text(
                    "This resets your display name, XP, coins, match history, and unlocked themes.",
                    color = TextMuted
                )
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel", color = TextIvory) }
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteAccountData()
                    showDeleteConfirm = false
                }) {
                    Text("Delete", color = ThullaGlow)
                }
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(title: String, subtitle: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextIvory)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(checkedThumbColor = ObsidianNight, checkedTrackColor = GoldPrimary)
        )
    }
}

@Composable
private fun StatChip(label: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.2f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, color)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = color,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun MiniStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontFamily = CinzelFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = GoldLight)
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted, fontSize = 9.sp)
    }
}
