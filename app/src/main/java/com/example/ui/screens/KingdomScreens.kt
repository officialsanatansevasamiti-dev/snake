package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ArenaPlayer
import com.example.data.ArenaRoom
import com.example.data.MatchRecord
import com.example.data.PrivateUser
import com.example.data.PublicProfile
import com.example.data.ROYAL_ACHIEVEMENTS
import com.example.data.ROYAL_SNAKE_SKINS
import com.example.data.ROYAL_WORLDS
import com.example.data.RoyalNotification
import com.example.data.computeRankTitle
import com.example.data.findSkin
import com.example.data.findWorld
import com.example.ui.components.RoyalAvatar
import com.example.ui.components.RoyalBackdrop
import com.example.ui.components.RoyalCard
import com.example.ui.components.RoyalEmptyState
import com.example.ui.components.RoyalGoldButton
import com.example.ui.components.RoyalNativeAdCard
import com.example.ui.components.RoyalTopBar
import com.example.ui.components.SkinColorBadge
import com.example.ui.theme.RoyalTheme

@Composable
fun CollectionScreen(
    selectedSkinId: String,
    onEquip: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val extras = RoyalTheme.extras

    RoyalBackdrop(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            RoyalTopBar(title = "Snake Collection", subtitle = "12 articulated 3D royal skins", onBack = onBack)
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(ROYAL_SNAKE_SKINS, key = { it.id }) { skin ->
                    val equipped = skin.id == selectedSkinId
                    val c1 = Color(skin.primaryRgb[0], skin.primaryRgb[1], skin.primaryRgb[2])
                    val c2 = Color(skin.secondaryRgb[0], skin.secondaryRgb[1], skin.secondaryRgb[2])
                    val glow = Color(skin.glowRgb[0], skin.glowRgb[1], skin.glowRgb[2])

                    RoyalCard(
                        goldBorder = equipped,
                        onClick = { onEquip(skin.id) }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.horizontalGradient(listOf(c2, c1, glow, c1))),
                            contentAlignment = Alignment.Center
                        ) {
                            SkinColorBadge(skin = skin, size = 36.dp)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(skin.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                        Text(
                            "${skin.rarity} • ${if (equipped) "EQUIPPED" else "Tap to equip"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (equipped) extras.goldBright else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            skin.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                item(span = { GridItemSpan(2) }) {
                    RoyalNativeAdCard(
                        showMedia = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ArenaSelectScreen(
    selectedArenaId: String,
    activeArenas: List<ArenaRoom>,
    onSelectAndPlay: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val extras = RoyalTheme.extras
    val roomById = activeArenas.associateBy { it.worldId }

    RoyalBackdrop(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            RoyalTopBar(title = "Arena Selection", subtitle = "8 interconnected 3D kingdom worlds", onBack = onBack)
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(ROYAL_WORLDS, key = { it.id }) { world ->
                    val room = roomById[world.id]
                    val previewPainter = if (LocalInspectionMode.current) painterResource(world.previewDrawable) else null
                    RoyalCard(
                        goldBorder = world.id == selectedArenaId,
                        onClick = { onSelectAndPlay(world.id) }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(14.dp))
                        ) {
                            AsyncImage(
                                model = world.previewDrawable,
                                contentDescription = world.name,
                                placeholder = previewPainter,
                                error = previewPainter,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = extras.hudScrim,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = "♪ ${world.musicKey}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extras.goldBright,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(world.name, style = MaterialTheme.typography.titleMedium)
                                Text(world.tagline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (!room?.crownHolderName.isNullOrBlank()) {
                                    Text(
                                        "👑 King: ${room?.crownHolderName} (${room?.crownScore} pts)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extras.goldBright
                                    )
                                }
                            }
                            RoyalGoldButton(text = "Enter", onClick = { onSelectAndPlay(world.id) })
                        }
                    }
                }
                item {
                    RoyalNativeAdCard(
                        showMedia = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun LeaderboardsScreen(
    publicProfiles: List<PublicProfile>,
    liveArenaPlayers: List<ArenaPlayer>,
    arenaId: String,
    onOpenProfile: (PublicProfile) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val extras = RoyalTheme.extras
    var tab by remember { mutableIntStateOf(0) }
    val world = findWorld(arenaId)

    RoyalBackdrop(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            RoyalTopBar(title = "Leaderboards", subtitle = "Legitimate server-synced rankings", onBack = onBack)
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Global") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Arena (${world.name.split(" ").first()})") })
            }
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (tab == 0) {
                    if (publicProfiles.isEmpty()) {
                        item {
                            RoyalEmptyState(Icons.Default.Leaderboard, "No Champions Yet", stringResource(R.string.empty_leaderboard))
                        }
                    }
                    itemsIndexed(publicProfiles, key = { _, p -> p.userId }) { idx, p ->
                        RoyalCard(goldBorder = idx < 3, onClick = { onOpenProfile(p) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "#${idx + 1}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (idx == 0) extras.goldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(34.dp)
                                )
                                RoyalAvatar(p.avatarUrl, p.username, 44.dp, online = p.online, crowned = idx == 0)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(p.username, style = MaterialTheme.typography.titleSmall)
                                    Text("${p.rankTitle} • ${p.crownsWon} crowns", style = MaterialTheme.typography.labelSmall, color = extras.gold)
                                }
                                Text("${p.bestScore}", style = MaterialTheme.typography.titleMedium, color = extras.goldBright, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    if (liveArenaPlayers.isEmpty()) {
                        item {
                            RoyalEmptyState(Icons.Default.Leaderboard, "Arena Empty", "Join ${world.name} to claim the first crown on this board.")
                        }
                    }
                    itemsIndexed(liveArenaPlayers, key = { _, p -> p.userId }) { idx, p ->
                        RoyalCard(goldBorder = idx == 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("#${idx + 1}", style = MaterialTheme.typography.titleMedium, color = extras.goldBright, modifier = Modifier.width(34.dp))
                                RoyalAvatar(p.avatarUrl, p.username, 44.dp, online = true, crowned = idx == 0)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(p.username, style = MaterialTheme.typography.titleSmall)
                                    Text(findSkin(p.skinId).name, style = MaterialTheme.typography.labelSmall, color = extras.gold)
                                }
                                Text("${p.score}", style = MaterialTheme.typography.titleMedium, color = extras.goldBright, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                item {
                    RoyalNativeAdCard(
                        showMedia = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(
    user: PrivateUser?,
    matchHistory: List<MatchRecord>,
    onRename: (String) -> Unit,
    onUpdatePhoto: (android.net.Uri) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val extras = RoyalTheme.extras
    var showRename by remember { mutableStateOf(false) }
    var nameInput by remember(user?.username) { mutableStateOf(user?.username ?: "") }
    val photoPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onUpdatePhoto(uri) }

    RoyalBackdrop(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            RoyalTopBar(title = "Player Profile", subtitle = user?.playerCode, onBack = onBack)
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    RoyalCard(goldBorder = true) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.clip(androidx.compose.foundation.shape.CircleShape)
                                    .let { m -> m }
                            ) {
                                RoyalAvatar(user?.avatarUrl, user?.username ?: "Royal", 64.dp, online = true, crowned = (user?.crownsWon ?: 0L) > 0L)
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(user?.username ?: "Royal Player", style = MaterialTheme.typography.headlineSmall)
                                Text(
                                    computeRankTitle(user?.bestScore ?: 0L, user?.crownsWon ?: 0L),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = extras.purpleGlow
                                )
                                Text(user?.playerCode ?: "", style = MaterialTheme.typography.labelSmall, color = extras.goldBright)
                                TextButton(
                                    onClick = {
                                        photoPicker.launch(
                                            androidx.activity.result.PickVisualMediaRequest(
                                                androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
                                            )
                                        )
                                    },
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text("Change Photo", style = MaterialTheme.typography.labelSmall, color = extras.goldBright)
                                }
                            }
                            IconButton(onClick = { showRename = true }) {
                                Icon(Icons.Default.Edit, "Rename player", tint = extras.gold)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            MiniStat("Best", "${user?.bestScore ?: 0}")
                            MiniStat("Crowns", "${user?.crownsWon ?: 0}")
                            MiniStat("Matches", "${user?.matchesPlayed ?: 0}")
                            MiniStat("Elims", "${user?.eliminations ?: 0}")
                        }
                    }
                }
                item { Text("MATCH HISTORY", style = MaterialTheme.typography.labelSmall, color = extras.goldBright) }
                if (matchHistory.isEmpty()) {
                    item {
                        RoyalEmptyState(Icons.Default.EmojiEvents, "No Matches Recorded", "Play your first arena match to build your royal legacy.")
                    }
                } else {
                    items(matchHistory, key = { it.id }) { m ->
                        val world = findWorld(m.worldId)
                        RoyalCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(world.name, style = MaterialTheme.typography.titleSmall)
                                    Text("Rank #${m.peakRank} • ${m.durationSec}s ${if (m.heldCrown) "• 👑 Crowned" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("${m.score} pts", style = MaterialTheme.typography.titleMedium, color = extras.goldBright, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRename) {
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("Update Royal Name") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { if (it.length <= 32) nameInput = it },
                    label = { Text("Display Name (2–32 chars)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (nameInput.trim().length >= 2) {
                        onRename(nameInput.trim())
                        showRename = false
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRename = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = RoyalTheme.extras.goldBright, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun AchievementsScreen(user: PrivateUser?, onBack: () -> Unit) {
    BackHandler { onBack() }
    val extras = RoyalTheme.extras
    val u = user ?: PrivateUser()
    RoyalBackdrop(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            RoyalTopBar(title = "Achievements", subtitle = "Royal honors & milestones", onBack = onBack)
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(ROYAL_ACHIEVEMENTS, key = { it.id }) { a ->
                    val done = a.unlocked(u) || a.id in u.achievements
                    RoyalCard(goldBorder = done) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (done) Icons.Default.CheckCircle else Icons.Default.Lock,
                                contentDescription = null,
                                tint = if (done) extras.goldBright else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(a.title, style = MaterialTheme.typography.titleSmall)
                                Text(a.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                item {
                    RoyalNativeAdCard(
                        showMedia = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun NotificationsScreen(
    notifications: List<RoyalNotification>,
    onMarkRead: (RoyalNotification) -> Unit,
    onJoinArena: (String) -> Unit,
    onOpenFriends: () -> Unit,
    onOpenVoice: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val extras = RoyalTheme.extras
    RoyalBackdrop(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            RoyalTopBar(title = "Notifications", subtitle = "Invites, requests & reactions", onBack = onBack)
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (notifications.isEmpty()) {
                    item {
                        RoyalEmptyState(Icons.Default.Notifications, "All Caught Up", stringResource(R.string.empty_notifications))
                    }
                }
                items(notifications, key = { it.id }) { n ->
                    RoyalCard(
                        goldBorder = !n.read,
                        onClick = {
                            onMarkRead(n)
                            when (n.type) {
                                "ARENA_INVITE" -> n.arenaId?.let(onJoinArena)
                                "FRIEND_REQUEST", "FRIEND_ACCEPTED" -> onOpenFriends()
                                "VOICE_CALL" -> onOpenVoice()
                            }
                        }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${n.senderName} ${n.message}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (!n.read) extras.goldBright else MaterialTheme.colorScheme.onSurface
                                )
                                Text(n.type.replace('_', ' '), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
