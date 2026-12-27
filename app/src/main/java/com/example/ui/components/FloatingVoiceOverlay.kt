package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PublicProfile
import com.example.data.VoiceSession
import com.example.ui.theme.RoyalTheme
import com.example.voice.VoiceQuality

@Composable
fun FloatingVoiceControlPanel(
    session: VoiceSession?,
    peerProfile: PublicProfile?,
    currentUserId: String,
    micMuted: Boolean,
    speakerOn: Boolean,
    micLevel: Float,
    callDurationSec: Int,
    quality: VoiceQuality,
    onToggleMic: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = RoyalTheme.extras
    AnimatedVisibility(
        visible = session != null && session.status != "ENDED" && currentUserId in session.acceptedUids,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier
    ) {
        if (session == null) return@AnimatedVisibility
        val peerName = peerProfile?.username ?: session.roomTitle
        val peerMuted = peerProfile?.userId?.let { it in session.mutedUids } ?: false
        val mins = callDurationSec / 60
        val secs = callDurationSec % 60
        val timer = "%02d:%02d".format(mins, secs)

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = extras.hudScrim,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.2.dp, extras.borderGold, RoundedCornerShape(22.dp))
                .testTag("floating_voice_panel")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RoyalAvatar(
                    avatarUrl = peerProfile?.avatarUrl,
                    username = peerName,
                    size = 40.dp,
                    online = true
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = peerName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SignalBars(bars = quality.bars)
                        Text(
                            text = if (peerMuted) "Muted • $timer" else "${quality.label} • $timer",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (micLevel > 0.14f && !micMuted) extras.online else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    // Real RMS microphone activity indicator bar
                    Box(
                        modifier = Modifier
                            .padding(top = 3.dp)
                            .fillMaxWidth(0.7f)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (micMuted) 0f else micLevel.coerceIn(0f, 1f))
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(extras.online)
                        )
                    }
                }
                IconButton(
                    onClick = onToggleMic,
                    modifier = Modifier.testTag("voice_mic_toggle")
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (micMuted) extras.danger.copy(alpha = 0.25f) else extras.online.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (micMuted) Icons.Default.MicOff else Icons.Default.Mic,
                            contentDescription = if (micMuted) "Unmute microphone" else "Mute microphone",
                            tint = if (micMuted) extras.danger else extras.online,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onToggleSpeaker,
                    modifier = Modifier.testTag("voice_speaker_toggle")
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(extras.surfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (speakerOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = "Toggle speakerphone",
                            tint = if (speakerOn) extras.gold else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onDisconnect,
                    modifier = Modifier.testTag("voice_disconnect_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(extras.danger),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CallEnd,
                            contentDescription = "Disconnect voice call",
                            tint = MaterialTheme.colorScheme.onError,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun IncomingVoiceCallBanner(
    session: VoiceSession,
    callerProfile: PublicProfile?,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = RoyalTheme.extras
    val callerName = callerProfile?.username ?: session.roomTitle
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = extras.surfaceGlass,
        tonalElevation = 10.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(1.5.dp, extras.goldBright, RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoyalAvatar(
                    avatarUrl = callerProfile?.avatarUrl,
                    username = callerName,
                    size = 44.dp,
                    online = true
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Incoming Royal Voice Call",
                        style = MaterialTheme.typography.labelSmall,
                        color = extras.goldBright
                    )
                    Text(
                        text = callerName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Requires your explicit consent & microphone permission",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onReject,
                    modifier = Modifier.weight(1f).height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = extras.danger)
                ) {
                    Icon(Icons.Default.CallEnd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Decline")
                }
                Button(
                    onClick = onAccept,
                    modifier = Modifier.weight(1f).height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = extras.online)
                ) {
                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Accept")
                }
            }
        }
    }
}

@Composable
fun SignalBars(bars: Int) {
    val extras = RoyalTheme.extras
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        for (i in 1..4) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((4 + i * 2).dp)
                    .clip(CircleShape)
                    .background(
                        if (i <= bars) {
                            if (bars >= 3) extras.online else extras.warning
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        }
                    )
            )
        }
    }
}
