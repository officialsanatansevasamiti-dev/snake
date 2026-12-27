package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Friendship
import com.example.data.PublicProfile
import com.example.data.RecentPlayer
import com.example.data.findSkin
import com.example.ui.components.RoyalAvatar
import com.example.ui.components.RoyalBackdrop
import com.example.ui.components.RoyalCard
import com.example.ui.components.RoyalEmptyState
import com.example.ui.components.RoyalNativeAdCard
import com.example.ui.components.RoyalTopBar
import com.example.ui.theme.RoyalTheme

@Composable
fun FriendsScreen(
    currentUserId: String,
    friendships: List<Friendship>,
    publicProfiles: List<PublicProfile>,
    recentPlayers: List<RecentPlayer>,
    searchResults: List<PublicProfile>,
    onSearch: (String) -> Unit,
    onAcceptRequest: (Friendship) -> Unit,
    onRemoveFriendship: (Friendship) -> Unit,
    onAddFriend: (String) -> Unit,
    onInvite: (String) -> Unit,
    onVoiceCall: (String, String) -> Unit,
    onOpenProfile: (PublicProfile) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val extras = RoyalTheme.extras
    var tab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    val profileById = remember(publicProfiles) { publicProfiles.associateBy { it.userId } }

    val accepted = remember(friendships) { friendships.filter { it.status == "ACCEPTED" } }
    val incoming = remember(friendships, currentUserId) {
        friendships.filter { it.status == "PENDING" && it.recipientId == currentUserId }
    }
    val outgoing = remember(friendships, currentUserId) {
        friendships.filter { it.status == "PENDING" && it.requesterId == currentUserId }
    }
    val tabs = listOf("Friends (${accepted.size})", "Requests (${incoming.size})", "Recent", "Search")

    RoyalBackdrop(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            RoyalTopBar(title = "Royal Friends", subtitle = "Persistent across devices", onBack = onBack)

            PrimaryTabRow(selectedTabIndex = tab) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = tab == idx,
                        onClick = { tab = idx },
                        text = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelLarge) }
                    )
                }
            }

            when (tab) {
                0 -> {
                    val onlineFriends = accepted.filter { f ->
                        val other = f.memberUids.firstOrNull { it != currentUserId }
                        profileById[other]?.online == true
                    }
                    val offlineFriends = accepted - onlineFriends.toSet()

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (accepted.isEmpty()) {
                            item {
                                RoyalEmptyState(
                                    icon = Icons.Default.Groups,
                                    title = "No Friends Yet",
                                    message = stringResource(R.string.empty_friends),
                                    actionLabel = "Search Players",
                                    onAction = { tab = 3 }
                                )
                            }
                        } else {
                            if (onlineFriends.isNotEmpty()) {
                                item {
                                    Text("ONLINE (${onlineFriends.size})", style = MaterialTheme.typography.labelSmall, color = extras.online)
                                }
                                items(onlineFriends, key = { it.id }) { f ->
                                    val otherId = f.memberUids.firstOrNull { it != currentUserId } ?: ""
                                    val p = profileById[otherId] ?: PublicProfile(userId = otherId, username = "Royal Friend", playerCode = "DG-FRIEND")
                                    FriendRow(
                                        profile = p,
                                        onOpen = { onOpenProfile(p) },
                                        onInvite = { onInvite(otherId) },
                                        onCall = { onVoiceCall(otherId, p.username) }
                                    )
                                }
                            }
                            if (offlineFriends.isNotEmpty()) {
                                item {
                                    Spacer(Modifier.height(6.dp))
                                    Text("OFFLINE (${offlineFriends.size})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                items(offlineFriends, key = { it.id }) { f ->
                                    val otherId = f.memberUids.firstOrNull { it != currentUserId } ?: ""
                                    val p = profileById[otherId] ?: PublicProfile(userId = otherId, username = "Royal Friend", playerCode = "DG-FRIEND")
                                    FriendRow(
                                        profile = p,
                                        onOpen = { onOpenProfile(p) },
                                        onInvite = { onInvite(otherId) },
                                        onCall = { onVoiceCall(otherId, p.username) }
                                    )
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
                1 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (incoming.isEmpty() && outgoing.isEmpty()) {
                            item {
                                RoyalEmptyState(
                                    icon = Icons.Default.PersonAdd,
                                    title = "All Clear",
                                    message = stringResource(R.string.empty_requests)
                                )
                            }
                        }
                        if (incoming.isNotEmpty()) {
                            item { Text("INCOMING REQUESTS", style = MaterialTheme.typography.labelSmall, color = extras.goldBright) }
                            items(incoming, key = { it.id }) { f ->
                                val p = profileById[f.requesterId] ?: PublicProfile(userId = f.requesterId, username = "Royal Challenger", playerCode = "DG-USER")
                                RoyalCard(goldBorder = true, onClick = { onOpenProfile(p) }) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        RoyalAvatar(p.avatarUrl, p.username, 44.dp, online = p.online)
                                        Spacer(Modifier.width(10.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(p.username, style = MaterialTheme.typography.titleSmall)
                                            Text(p.playerCode, style = MaterialTheme.typography.labelSmall, color = extras.gold)
                                        }
                                        IconButton(onClick = { onAcceptRequest(f) }) {
                                            Icon(Icons.Default.Check, "Accept friend request", tint = extras.online)
                                        }
                                        IconButton(onClick = { onRemoveFriendship(f) }) {
                                            Icon(Icons.Default.Close, "Decline request", tint = extras.danger)
                                        }
                                    }
                                }
                            }
                        }
                        if (outgoing.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(6.dp))
                                Text("SENT (PENDING)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            items(outgoing, key = { it.id }) { f ->
                                val p = profileById[f.recipientId] ?: PublicProfile(userId = f.recipientId, username = "Royal Player", playerCode = "DG-USER")
                                RoyalCard(onClick = { onOpenProfile(p) }) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        RoyalAvatar(p.avatarUrl, p.username, 42.dp)
                                        Spacer(Modifier.width(10.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(p.username, style = MaterialTheme.typography.titleSmall)
                                            Text("Pending approval", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        IconButton(onClick = { onRemoveFriendship(f) }) {
                                            Icon(Icons.Default.Close, "Cancel pending request", tint = extras.danger)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (recentPlayers.isEmpty()) {
                            item {
                                RoyalEmptyState(
                                    icon = Icons.Default.History,
                                    title = "No Recent Matches",
                                    message = stringResource(R.string.empty_recent)
                                )
                            }
                        }
                        items(recentPlayers, key = { it.otherUserId }) { rp ->
                            val p = PublicProfile(
                                userId = rp.otherUserId,
                                username = rp.username,
                                usernameLower = rp.username.lowercase(),
                                playerCode = rp.playerCode,
                                avatarUrl = rp.avatarUrl,
                                selectedSkinId = rp.skinId,
                                bestScore = rp.lastScore
                            )
                            RoyalCard(onClick = { onOpenProfile(p) }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RoyalAvatar(rp.avatarUrl, rp.username, 44.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(rp.username, style = MaterialTheme.typography.titleSmall)
                                        Text("${rp.playerCode} • ${rp.lastScore} pts", style = MaterialTheme.typography.labelSmall, color = extras.gold)
                                    }
                                    IconButton(onClick = { onAddFriend(rp.otherUserId) }) {
                                        Icon(Icons.Default.PersonAdd, "Add friend", tint = extras.gold)
                                    }
                                }
                            }
                        }
                    }
                }
                3 -> {
                    Column(Modifier.fillMaxSize().padding(16.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = {
                                searchQuery = it
                                onSearch(it)
                            },
                            label = { Text("Search username or Player ID (DG-...)") },
                            leadingIcon = { Icon(Icons.Default.Search, null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("friend_search_input")
                        )
                        Spacer(Modifier.height(12.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            val list = if (searchQuery.isBlank()) publicProfiles.filter { it.userId != currentUserId } else searchResults.filter { it.userId != currentUserId }
                            if (list.isEmpty()) {
                                item {
                                    RoyalEmptyState(
                                        icon = Icons.Default.Search,
                                        title = "No Players Found",
                                        message = "Invite friends to sign in to DG Snake Royale to connect with them here."
                                    )
                                }
                            }
                            items(list, key = { it.userId }) { p ->
                                RoyalCard(onClick = { onOpenProfile(p) }) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        RoyalAvatar(p.avatarUrl, p.username, 44.dp, online = p.online)
                                        Spacer(Modifier.width(10.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(p.username, style = MaterialTheme.typography.titleSmall)
                                            Text("${p.playerCode} • ${findSkin(p.selectedSkinId).name}", style = MaterialTheme.typography.labelSmall, color = extras.gold)
                                        }
                                        IconButton(onClick = { onAddFriend(p.userId) }) {
                                            Icon(Icons.Default.PersonAdd, "Add friend", tint = extras.gold)
                                        }
                                    }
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
private fun FriendRow(
    profile: PublicProfile,
    onOpen: () -> Unit,
    onInvite: () -> Unit,
    onCall: () -> Unit
) {
    val extras = RoyalTheme.extras
    RoyalCard(goldBorder = profile.online, onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoyalAvatar(profile.avatarUrl, profile.username, 46.dp, online = profile.online, crowned = profile.crownsWon > 0L)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(profile.username, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "${profile.playerCode} • ${if (profile.online) "Online" else "Offline"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (profile.online) extras.online else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onInvite) {
                Icon(Icons.Default.SportsEsports, "Invite to play", tint = extras.gold)
            }
            IconButton(onClick = onCall) {
                Icon(Icons.Default.Call, "Start voice call", tint = if (profile.voiceAvailable) extras.online else MaterialTheme.colorScheme.outline)
            }
        }
    }
}
