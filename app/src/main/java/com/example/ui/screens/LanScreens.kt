package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiFind
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.BotDifficulty
import com.example.engine.HouseRules
import com.example.network.DiscoveredLanRoom
import com.example.network.LanConnectionState
import com.example.network.LanServerPacket
import com.example.network.ProtocolVersion
import com.example.ui.components.AvatarCrest
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.theme.CinzelFamily
import com.example.ui.theme.FeltEmerald
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SafeJade
import com.example.ui.theme.TextIvory
import com.example.ui.theme.TextMuted
import com.example.ui.theme.ThullaGlow
import com.example.ui.theme.WarningAmber

@Composable
fun LanHubScreen(
    localIp: String,
    discoveredRooms: List<DiscoveredLanRoom>,
    isScanning: Boolean,
    connectionState: LanConnectionState,
    onHostRoom: () -> Unit,
    onRescan: () -> Unit,
    onJoinRoom: (hostIp: String, port: Int, roomCode: String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var ipInput by remember { mutableStateOf("") }
    var codeInput by remember { mutableStateOf("") }
    val isConnecting = connectionState is LanConnectionState.Connecting

    ScreenScaffold(
        title = "LOCAL WI-FI & HOTSPOT",
        onBack = onBack,
        trailing = {
            Surface(
                color = GlassSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.padding(end = 14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.Wifi, null, tint = SafeJade, modifier = Modifier.size(16.dp))
                    Text("IP: $localIp", style = MaterialTheme.typography.labelSmall, color = GoldLight)
                }
            }
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Left: Host Room card
            Surface(
                color = FeltEmerald.copy(alpha = 0.65f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.5.dp, GoldPrimary),
                modifier = Modifier
                    .weight(0.88f)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(GoldPrimary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Wifi, null, tint = GoldLight, modifier = Modifier.size(28.dp))
                        }
                        Text(
                            text = "HOST A ROOM",
                            fontFamily = CinzelFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = GoldLight
                        )
                        Text(
                            text = "Turn this phone into the authoritative Thulla host. Up to 5 friends join over the same Wi-Fi or your mobile hotspot with zero internet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextIvory.copy(alpha = 0.85f)
                        )
                        Surface(
                            color = ObsidianNight.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Host Address", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                Text(
                                    "$localIp:${ProtocolVersion.DEFAULT_LAN_PORT}",
                                    fontFamily = JetBrainsMonoFamily,
                                    color = GoldLight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }

                    GoldPrimaryButton(
                        text = "Create LAN Room",
                        leadingIcon = Icons.Filled.Add,
                        onClick = onHostRoom,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "lan_host_room_button"
                    )
                }
            }

            // Right: Discover nearby rooms + manual join
            Surface(
                color = GlassSurface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .weight(1.12f)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.WifiFind, null, tint = GoldPrimary)
                            Text("Nearby Wi-Fi Rooms", style = MaterialTheme.typography.titleLarge, color = GoldLight)
                            if (isScanning) {
                                CircularProgressIndicator(
                                    color = GoldPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        IconButton(onClick = onRescan, modifier = Modifier.testTag("lan_rescan_button")) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Rescan rooms", tint = GoldLight)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.04f))
                            .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
                            .padding(8.dp)
                    ) {
                        if (discoveredRooms.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (isScanning) "Scanning Wi-Fi for Thulla rooms…" else "No rooms found yet — tap Rescan or enter IP & code below.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted
                                )
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(discoveredRooms) { room ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(FeltEmerald.copy(alpha = 0.55f))
                                            .border(1.dp, GoldPrimary.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                            .clickable { onJoinRoom(room.hostIp, room.port, room.roomCode) }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                "Room ${room.roomCode}",
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold,
                                                color = GoldLight
                                            )
                                            Text("${room.hostIp}:${room.port}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                        }
                                        Text("JOIN", style = MaterialTheme.typography.labelLarge, color = SafeJade)
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = GlassBorder)
                    Text("Manual Join (Best for Hotspots)", style = MaterialTheme.typography.labelLarge, color = GoldLight)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = ipInput,
                            onValueChange = { ipInput = it.trim() },
                            label = { Text("Host IP") },
                            placeholder = { Text("192.168.43.1") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                unfocusedBorderColor = GlassBorder,
                                focusedTextColor = TextIvory,
                                unfocusedTextColor = TextIvory
                            ),
                            modifier = Modifier
                                .weight(1.1f)
                                .testTag("lan_ip_input")
                        )
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { if (it.length <= 6) codeInput = it.uppercase() },
                            label = { Text("Code") },
                            placeholder = { Text("ABC123") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                unfocusedBorderColor = GlassBorder,
                                focusedTextColor = TextIvory,
                                unfocusedTextColor = TextIvory
                            ),
                            modifier = Modifier
                                .weight(0.7f)
                                .testTag("lan_code_input")
                        )
                        GoldPrimaryButton(
                            text = if (isConnecting) "..." else "Join",
                            enabled = !isConnecting && ipInput.isNotBlank() && codeInput.length == 6,
                            onClick = { onJoinRoom(ipInput, ProtocolVersion.DEFAULT_LAN_PORT, codeInput) },
                            testTag = "lan_manual_join_button"
                        )
                    }
                    if (connectionState is LanConnectionState.Error) {
                        Text(connectionState.message, style = MaterialTheme.typography.labelSmall, color = ThullaGlow)
                    }
                }
            }
        }
    }
}

@Composable
fun LanLobbyScreen(
    lobby: LanServerPacket.LobbyUpdate?,
    isHost: Boolean,
    hostIp: String,
    hostPort: Int,
    mySeatIndex: Int,
    onToggleReady: (Boolean) -> Unit,
    onAddBot: (BotDifficulty) -> Unit,
    onRemoveBot: () -> Unit,
    onUpdateRules: (HouseRules) -> Unit,
    onStartMatch: () -> Unit,
    onLeave: () -> Unit
) {
    BackHandler { onLeave() }
    val context = LocalContext.current
    val data = lobby ?: return
    val mySeat = data.seats.firstOrNull { it.seatIndex == mySeatIndex }
    var botDiff by remember { mutableStateOf(BotDifficulty.MEDIUM) }

    ScreenScaffold(
        title = "LAN ROOM  •  ${data.roomCode}",
        onBack = onLeave,
        trailing = {
            Row(
                modifier = Modifier.padding(end = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = GlassSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, GlassBorder)
                ) {
                    Text(
                        text = "$hostIp:$hostPort",
                        fontFamily = JetBrainsMonoFamily,
                        color = GoldLight,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                if (isHost) {
                    IconButton(
                        onClick = {
                            val shareText = "Join my Thulla Master Wi-Fi room!\nCode: ${data.roomCode}\nIP: $hostIp:$hostPort"
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            runCatching { context.startActivity(Intent.createChooser(intent, "Share Room Code")) }
                        },
                        modifier = Modifier.testTag("lan_share_room_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share room code", tint = GoldLight)
                    }
                }
            }
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Left: Seat list (3-6 seats)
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
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Seats (${data.seats.size}/6)",
                            style = MaterialTheme.typography.titleLarge,
                            color = GoldLight
                        )
                        if (isHost) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = { onRemoveBot() },
                                    enabled = data.seats.any { it.isBot },
                                    modifier = Modifier.testTag("lan_remove_bot")
                                ) {
                                    Icon(Icons.Filled.Remove, "Remove bot", tint = TextIvory)
                                }
                                IconButton(
                                    onClick = { onAddBot(botDiff) },
                                    enabled = data.seats.size < 6,
                                    modifier = Modifier.testTag("lan_add_bot")
                                ) {
                                    Icon(Icons.Filled.Add, "Add bot", tint = GoldLight)
                                }
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(data.seats) { s ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (s.seatIndex == mySeatIndex) GoldPrimary.copy(alpha = 0.16f)
                                        else Color.White.copy(alpha = 0.04f)
                                    )
                                    .border(
                                        1.dp,
                                        if (s.seatIndex == mySeatIndex) GoldPrimary else GlassBorder,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AvatarCrest(s.name, s.avatarIndex, size = 34.dp)
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                s.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = TextIvory,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (s.isBot) Icon(Icons.Filled.SmartToy, null, tint = GoldPrimary, modifier = Modifier.size(14.dp))
                                        }
                                        Text(
                                            when {
                                                s.isHost -> "HOST"
                                                s.isBot -> "BOT • ${s.difficulty.label}"
                                                !s.isConnected -> "RECONNECTING..."
                                                else -> "PLAYER"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (!s.isConnected) WarningAmber else TextMuted,
                                            fontSize = 9.sp
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        null,
                                        tint = if (s.isReady || s.isBot) SafeJade else TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        if (s.isReady || s.isBot) "READY" else "WAIT",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (s.isReady || s.isBot) SafeJade else TextMuted
                                    )
                                }
                            }
                        }
                    }

                    if (isHost) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Bot AI:", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            BotDifficulty.entries.forEach { d ->
                                FilterChip(
                                    selected = botDiff == d,
                                    onClick = { botDiff = d },
                                    label = { Text(d.label, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = GoldPrimary,
                                        selectedLabelColor = ObsidianNight
                                    ),
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Right: Rules + Start / Ready button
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
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("House Rules", style = MaterialTheme.typography.titleLarge, color = GoldLight)
                        if (isHost) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Take Left Hand", style = MaterialTheme.typography.titleMedium, color = TextIvory)
                                Switch(
                                    checked = data.houseRules.takeLeftHandEnabled,
                                    onCheckedChange = {
                                        onUpdateRules(data.houseRules.copy(takeLeftHandEnabled = it))
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = ObsidianNight, checkedTrackColor = GoldPrimary)
                                )
                            }
                            Text("Turn Timer", style = MaterialTheme.typography.titleMedium, color = TextIvory)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(15, 30, 45).forEach { sec ->
                                    FilterChip(
                                        selected = data.houseRules.turnTimerSeconds == sec,
                                        onClick = { onUpdateRules(data.houseRules.copy(turnTimerSeconds = sec)) },
                                        label = { Text("${sec}s") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = GoldPrimary,
                                            selectedLabelColor = ObsidianNight
                                        ),
                                        modifier = Modifier.height(48.dp)
                                    )
                                }
                            }
                            Text("Series Rounds", style = MaterialTheme.typography.titleMedium, color = TextIvory)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(1, 3, 5).forEach { rounds ->
                                    FilterChip(
                                        selected = data.houseRules.totalRounds == rounds,
                                        onClick = { onUpdateRules(data.houseRules.copy(totalRounds = rounds)) },
                                        label = { Text("${rounds}R") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = GoldPrimary,
                                            selectedLabelColor = ObsidianNight
                                        ),
                                        modifier = Modifier.height(48.dp)
                                    )
                                }
                            }
                        } else {
                            Text(
                                "Take Left Hand: ${if (data.houseRules.takeLeftHandEnabled) "ON" else "OFF"}\n" +
                                    "Turn Timer: ${data.houseRules.turnTimerSeconds}s\n" +
                                    "Series: ${data.houseRules.totalRounds} Round(s)",
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextMuted
                            )
                        }
                    }

                    if (isHost) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!data.canStart) {
                                Text(
                                    "Need at least 3 ready seats (add bots or wait for friends).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarningAmber
                                )
                            }
                            GoldPrimaryButton(
                                text = "START MATCH",
                                leadingIcon = Icons.Filled.PlayArrow,
                                enabled = data.canStart,
                                onClick = onStartMatch,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "lan_start_match_button"
                            )
                        }
                    } else {
                        val currentlyReady = mySeat?.isReady ?: false
                        if (currentlyReady) {
                            GlassSecondaryButton(
                                text = "Ready ✓ (Tap to Unready)",
                                onClick = { onToggleReady(false) },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "lan_ready_toggle"
                            )
                        } else {
                            GoldPrimaryButton(
                                text = "I'M READY",
                                onClick = { onToggleReady(true) },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "lan_ready_toggle"
                            )
                        }
                    }
                }
            }
        }
    }
}
