package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ArenaPlayer
import com.example.data.PublicProfile
import com.example.data.findSkin
import com.example.data.findWorld
import com.example.ui.components.RoyalAvatar
import com.example.ui.components.RoyalBackdrop
import com.example.ui.components.RoyalCard
import com.example.ui.components.RoyalEmptyState
import com.example.ui.components.RoyalNativeAdCard
import com.example.ui.components.RoyalTopBar
import com.example.ui.components.SkinColorBadge
import com.example.ui.theme.RoyalTheme

@Composable
fun LivePlayersScreen(
    arenaId: String,
    livePlayers: List<ArenaPlayer>,
    onOpenProfile: (PublicProfile) -> Unit,
    onEnterArena: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val extras = RoyalTheme.extras
    val world = findWorld(arenaId)

    RoyalBackdrop(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            RoyalTopBar(
                title = "Live Players",
                subtitle = "${world.name} • ${livePlayers.size} verified connected",
                onBack = onBack
            )

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (livePlayers.isEmpty()) {
                    item {
                        RoyalEmptyState(
                            icon = Icons.Default.Public,
                            title = "Arena Awaits Champions",
                            message = stringResource(R.string.empty_live_players),
                            actionLabel = "Enter Arena",
                            onAction = onEnterArena
                        )
                    }
                } else {
                    itemsIndexed(livePlayers, key = { _, p -> p.userId }) { idx, p ->
                        val skin = findSkin(p.skinId)
                        val profile = PublicProfile(
                            userId = p.userId,
                            playerCode = p.playerCode,
                            username = p.username,
                            usernameLower = p.username.lowercase(),
                            avatarUrl = p.avatarUrl,
                            selectedSkinId = p.skinId,
                            bestScore = p.score,
                            online = true,
                            voiceAvailable = p.voiceReady,
                            currentArenaId = arenaId
                        )
                        RoyalCard(goldBorder = p.crown || idx == 0, onClick = { onOpenProfile(profile) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "#${idx + 1}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (idx == 0) extras.goldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(32.dp)
                                )
                                RoyalAvatar(p.avatarUrl, p.username, 46.dp, online = true, crowned = p.crown || idx == 0)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(p.username, style = MaterialTheme.typography.titleSmall)
                                    Text("${p.playerCode} • ${skin.name}", style = MaterialTheme.typography.labelSmall, color = extras.gold)
                                }
                                if (p.voiceReady) {
                                    Icon(Icons.Default.Mic, "Voice available", tint = extras.online)
                                    Spacer(Modifier.width(8.dp))
                                }
                                SkinColorBadge(skin = skin, size = 22.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "${p.score}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = extras.goldBright,
                                    fontWeight = FontWeight.Bold
                                )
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
