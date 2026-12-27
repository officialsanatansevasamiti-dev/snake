package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Friendship
import com.example.data.PublicProfile
import com.example.data.QUICK_REACTIONS
import com.example.data.findSkin
import com.example.ui.components.ReportPlayerDialog
import com.example.ui.components.RoyalAvatar
import com.example.ui.components.RoyalGoldButton
import com.example.ui.components.SkinColorBadge
import com.example.ui.theme.RoyalTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlayerProfileSheet(
    profile: PublicProfile,
    currentUserId: String,
    friendship: Friendship?,
    blocked: Boolean,
    onDismiss: () -> Unit,
    onAddFriend: () -> Unit,
    onAcceptFriend: (Friendship) -> Unit,
    onRemoveFriend: (Friendship) -> Unit,
    onInviteToPlay: () -> Unit,
    onStartVoiceCall: () -> Unit,
    onSendReaction: (String) -> Unit,
    onBlockToggle: () -> Unit,
    onReport: (reason: String, details: String) -> Unit
) {
    val extras = RoyalTheme.extras
    val isSelf = profile.userId == currentUserId
    val skin = findSkin(profile.selectedSkinId)
    var showReport by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoyalAvatar(
                    avatarUrl = profile.avatarUrl,
                    username = profile.username,
                    size = 64.dp,
                    online = profile.online,
                    crowned = profile.crownsWon > 0L
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.username,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${profile.playerCode}  •  ${profile.rankTitle}",
                        style = MaterialTheme.typography.labelSmall,
                        color = extras.goldBright
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        SkinColorBadge(skin = skin, size = 16.dp)
                        Text(
                            text = "${skin.name} • ${if (profile.online) "Online" else "Offline"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (profile.online) extras.online else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProfileStatBox("Best Score", profile.bestScore.toString(), Modifier.weight(1f))
                ProfileStatBox("Crowns", profile.crownsWon.toString(), Modifier.weight(1f))
                ProfileStatBox("Matches", profile.matchesPlayed.toString(), Modifier.weight(1f))
            }

            if (!isSelf) {
                // Friendship actions
                when {
                    friendship == null && !blocked -> {
                        RoyalGoldButton(
                            text = "Add Friend",
                            icon = Icons.Default.PersonAdd,
                            onClick = onAddFriend,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    friendship?.status == "PENDING" && friendship.recipientId == currentUserId -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { onAcceptFriend(friendship) },
                                colors = ButtonDefaults.buttonColors(containerColor = extras.online),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.Check, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Accept Request")
                            }
                            OutlinedButton(
                                onClick = { onRemoveFriend(friendship) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.Close, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Decline")
                            }
                        }
                    }
                    friendship?.status == "PENDING" -> {
                        OutlinedButton(
                            onClick = { onRemoveFriend(friendship) },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Cancel Pending Request")
                        }
                    }
                    friendship?.status == "ACCEPTED" -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            RoyalGoldButton(
                                text = "Invite",
                                icon = Icons.Default.SportsEsports,
                                onClick = onInviteToPlay,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = onStartVoiceCall,
                                colors = ButtonDefaults.buttonColors(containerColor = extras.online),
                                modifier = Modifier.weight(1f).height(52.dp),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Default.Call, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Voice Call", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Quick reactions
                Text(
                    text = "Quick Reactions",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QUICK_REACTIONS.forEach { reaction ->
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = extras.surfaceElevated,
                            modifier = Modifier
                                .border(1.dp, extras.borderGold.copy(alpha = 0.5f), RoundedCornerShape(99.dp))
                                .clickable { onSendReaction(reaction) }
                        ) {
                            Text(
                                text = reaction,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                // Safety controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (friendship?.status == "ACCEPTED") {
                        TextButton(onClick = { onRemoveFriend(friendship) }) {
                            Icon(Icons.Default.PersonRemove, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Remove")
                        }
                    }
                    TextButton(onClick = { showReport = true }) {
                        Icon(Icons.Default.Flag, null, tint = extras.warning, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Report", color = extras.warning)
                    }
                    TextButton(onClick = onBlockToggle) {
                        Icon(Icons.Default.Block, null, tint = extras.danger, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (blocked) "Unblock" else "Block", color = extras.danger)
                    }
                }
            }
        }
    }

    if (showReport) {
        ReportPlayerDialog(
            targetName = profile.username,
            onDismiss = { showReport = false },
            onSubmit = { reason, details ->
                showReport = false
                onReport(reason, details)
            }
        )
    }
}

@Composable
private fun ProfileStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    val extras = RoyalTheme.extras
    Column(
        modifier = modifier
            .background(extras.surfaceElevated, RoundedCornerShape(14.dp))
            .border(1.dp, extras.borderSubtle, RoundedCornerShape(14.dp))
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = extras.goldBright,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
