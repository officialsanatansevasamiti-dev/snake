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
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Friendship
import com.example.data.PublicProfile
import com.example.data.VoiceSession
import com.example.ui.components.FloatingVoiceControlPanel
import com.example.ui.components.IncomingVoiceCallBanner
import com.example.ui.components.RoyalAvatar
import com.example.ui.components.RoyalBackdrop
import com.example.ui.components.RoyalCard
import com.example.ui.components.RoyalEmptyState
import com.example.ui.components.RoyalGoldButton
import com.example.ui.components.RoyalTopBar
import com.example.ui.theme.RoyalTheme
import com.example.voice.VoiceQuality

@Composable
fun VoiceRoomsScreen(
    currentUserId: String,
    friendships: List<Friendship>,
    publicProfiles: List<PublicProfile>,
    sessions: List<VoiceSession>,
    activeSessionId: String?,
    micMuted: Boolean,
    speakerOn: Boolean,
    micLevel: Float,
    callDurationSec: Int,
    quality: VoiceQuality,
    locallyMutedPeers: Set<String>,
    onStartPrivateCall: (String, String) -> Unit,
    onCreateGroupRoom: (List<String>, String) -> Unit,
    onAcceptCall: (VoiceSession) -> Unit,
    onEndCall: (VoiceSession) -> Unit,
    onToggleMic: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleMutePeer: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val extras = RoyalTheme.extras
    val profileById = publicProfiles.associateBy { it.userId }
    val acceptedFriendIds = friendships
        .filter { it.status == "ACCEPTED" }
        .mapNotNull { f -> f.memberUids.firstOrNull { it != currentUserId } }
        .distinct()

    val incomingCalls = sessions.filter { it.status == "RINGING" && currentUserId !in it.acceptedUids }
    val activeSession = sessions.firstOrNull { it.id == activeSessionId }

    RoyalBackdrop(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            RoyalTopBar(
                title = "Voice Rooms",
                subtitle = "Consent-gated encrypted signaling",
                onBack = onBack
            )

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    RoyalCard(goldBorder = true) {
                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.Security, null, tint = extras.gold, modifier = Modifier.size(22.dp))
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.voice_consent_title), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    stringResource(R.string.voice_consent_message),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    stringResource(R.string.voice_turn_notice),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extras.purpleGlow
                                )
                                Spacer(Modifier.height(6.dp))
                                OutlinedButton(onClick = onOpenSettings, modifier = Modifier.height(48.dp)) {
                                    Text("Configure STUN / TURN")
                                }
                            }
                        }
                    }
                }

                items(incomingCalls, key = { it.id }) { call ->
                    IncomingVoiceCallBanner(
                        session = call,
                        callerProfile = profileById[call.hostId],
                        onAccept = { onAcceptCall(call) },
                        onReject = { onEndCall(call) }
                    )
                }

                if (activeSession != null) {
                    item {
                        val peerId = activeSession.memberUids.firstOrNull { it != currentUserId }
                        FloatingVoiceControlPanel(
                            session = activeSession,
                            peerProfile = profileById[peerId],
                            currentUserId = currentUserId,
                            micMuted = micMuted,
                            speakerOn = speakerOn,
                            micLevel = micLevel,
                            callDurationSec = callDurationSec,
                            quality = quality,
                            onToggleMic = onToggleMic,
                            onToggleSpeaker = onToggleSpeaker,
                            onDisconnect = { onEndCall(activeSession) }
                        )
                    }
                    items(activeSession.memberUids.filter { it != currentUserId }, key = { "peer_$it" }) { peerId ->
                        val peer = profileById[peerId]
                        val mutedLocally = peerId in locallyMutedPeers
                        RoyalCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RoyalAvatar(peer?.avatarUrl, peer?.username ?: "Friend", 40.dp, online = true)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(peer?.username ?: "Royal Friend", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        if (peerId in activeSession.mutedUids) "Microphone muted by player" else "Connected to session",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onToggleMutePeer(peerId) }) {
                                    Icon(
                                        imageVector = if (mutedLocally) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Mute individual player",
                                        tint = if (mutedLocally) extras.danger else extras.gold
                                    )
                                }
                            }
                        }
                    }
                }

                if (acceptedFriendIds.size >= 2 && activeSession == null) {
                    item {
                        RoyalGoldButton(
                            text = "Start Group Voice Room (${acceptedFriendIds.take(5).size} Friends)",
                            icon = Icons.Default.RecordVoiceOver,
                            onClick = { onCreateGroupRoom(acceptedFriendIds.take(5), "Royal Council Room") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                item {
                    Text("ACCEPTED FRIENDS", style = MaterialTheme.typography.labelSmall, color = extras.goldBright)
                }

                if (acceptedFriendIds.isEmpty()) {
                    item {
                        RoyalEmptyState(
                            icon = Icons.Default.RecordVoiceOver,
                            title = "No Friends to Call Yet",
                            message = "Private voice calls require an accepted friendship first. Add a friend to begin."
                        )
                    }
                } else {
                    items(acceptedFriendIds, key = { it }) { fid ->
                        val p = profileById[fid] ?: PublicProfile(userId = fid, username = "Royal Friend", playerCode = "DG-USER")
                        RoyalCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RoyalAvatar(p.avatarUrl, p.username, 44.dp, online = p.online)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(p.username, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        if (p.online) "Available for private call" else "Offline — invite will notify",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (p.online) extras.online else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = { onStartPrivateCall(fid, p.username) },
                                    colors = ButtonDefaults.buttonColors(containerColor = extras.online),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Default.Call, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Call")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
