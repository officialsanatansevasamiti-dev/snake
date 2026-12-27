package com.example.ui.screens

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ads.RoyalAdsManager
import com.example.data.ArenaPlayer
import com.example.data.ArenaRepository
import com.example.data.GraphicsQuality
import com.example.data.MusicTrack
import com.example.data.PrivateUser
import com.example.data.PublicProfile
import com.example.data.SocialRepository
import com.example.data.VoiceSession
import com.example.data.findSkin
import com.example.data.findWorld
import com.example.game3d.ArenaHudSnapshot
import com.example.game3d.RoyalArenaRenderer
import com.example.game3d.SnakeSimulation
import com.example.ui.components.FloatingVoiceControlPanel
import com.example.ui.components.RoyalAvatar
import com.example.ui.components.RoyalCard
import com.example.ui.components.RoyalGoldButton
import com.example.ui.components.RoyalNativeAdCard
import com.example.ui.theme.RoyalTheme
import com.example.voice.VoiceQuality
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.hypot

@Composable
fun ArenaScreen(
    arenaId: String,
    user: PrivateUser?,
    livePlayers: List<ArenaPlayer>,
    graphicsQuality: GraphicsQuality,
    isCloudSignedIn: Boolean,
    socialRepo: SocialRepository,
    arenaRepo: ArenaRepository,
    onRecordMatch: (worldId: String, score: Long, peakRank: Long, eliminations: Long, heldCrown: Boolean, durationSec: Long) -> Unit,
    onPlayGemSound: (Boolean) -> Unit,
    onPlayCrownSound: () -> Unit,
    onPlayEliminationSound: () -> Unit,
    onMusicTrackChange: (MusicTrack) -> Unit,
    activeVoiceSession: VoiceSession?,
    voicePeerProfile: PublicProfile?,
    voiceMicMuted: Boolean,
    voiceSpeakerOn: Boolean,
    voiceMicLevel: Float,
    voiceDurationSec: Int,
    voiceQuality: VoiceQuality,
    onToggleVoiceMic: () -> Unit,
    onToggleVoiceSpeaker: () -> Unit,
    onDisconnectVoice: () -> Unit,
    onOpenPlayer: (PublicProfile) -> Unit,
    onExitArena: () -> Unit,
    onConsumeDoubleStartBoost: () -> Boolean = { false },
    onShowToast: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extras = RoyalTheme.extras
    val world = findWorld(arenaId)
    val myUid = user?.userId ?: ""

    val sim = remember(arenaId) { SnakeSimulation(arenaRadius = 42f) }
    val renderer = remember(arenaId) { RoyalArenaRenderer(sim, menuPreview = false) }
    var hud by remember { mutableStateOf(ArenaHudSnapshot()) }
    var stickKnob by remember { mutableStateOf(Offset.Zero) }
    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }
    var doubleBonusApplied by remember(arenaId) { mutableStateOf(false) }
    var matchRecordedForRun by remember(arenaId) { mutableStateOf(false) }
    val rewardedReady by RoyalAdsManager.rewardedReady.collectAsStateWithLifecycle()
    val adUnavailableText = stringResource(R.string.ad_unavailable_toast)

    fun commitRunIfNeeded() {
        if (matchRecordedForRun) return
        val u = user ?: return
        if (sim.score <= 0L && sim.elapsedSec < 2f) return
        matchRecordedForRun = true
        val rank = (livePlayers.indexOfFirst { it.userId == u.userId }.takeIf { it >= 0 } ?: 0) + 1
        onRecordMatch(
            arenaId,
            sim.score,
            rank.toLong(),
            sim.eliminations.toLong(),
            sim.heldCrownEver,
            sim.elapsedSec.toLong()
        )
    }

    val safeExit: () -> Unit = {
        if (!sim.alive) commitRunIfNeeded()
        onExitArena()
    }

    BackHandler { safeExit() }

    sim.localUserId = myUid
    sim.localName = user?.username ?: "Royal Player"
    sim.localSkinId = user?.selectedSkinId ?: "golden_royal"
    renderer.worldSpec = world
    renderer.quality = graphicsQuality

    LaunchedEffect(arenaId) {
        RoyalAdsManager.preloadRewarded(context)
        if (onConsumeDoubleStartBoost()) {
            sim.activateDoubleScore(45f)
        }
    }

    LaunchedEffect(sim) {
        sim.onGemCollected = { relic -> onPlayGemSound(relic) }
        sim.onCrownChanged = { gotIt ->
            if (gotIt) onPlayCrownSound()
        }
        sim.onEliminated = {
            onPlayEliminationSound()
            onMusicTrackChange(MusicTrack.ELIMINATION)
            RoyalAdsManager.preloadRewarded(context)
        }
        renderer.onHudTick = { snap -> hud = snap }
    }

    // Sync real connected Firestore players into the 3D simulation & save recent encounters
    LaunchedEffect(livePlayers, myUid) {
        sim.syncRemotePlayers(livePlayers, myUid)
        val top = livePlayers.maxByOrNull { it.score }
        if (top != null && top.score > 0L) {
            sim.updateCrownFromScoreboard(top.userId, top.username)
        } else if (sim.score > 0L) {
            sim.updateCrownFromScoreboard(myUid, user?.username)
        }
        if (isCloudSignedIn && myUid.isNotBlank()) {
            livePlayers.filter { it.userId != myUid }.take(6).forEach { peer ->
                socialRepo.saveRecentPlayer(myUid, peer, arenaId)
            }
        }
    }

    // Periodic real-time position & crown heartbeat sync to Firestore (only when cloud signed in)
    LaunchedEffect(arenaId, myUid, isCloudSignedIn) {
        if (!isCloudSignedIn || myUid.isBlank()) return@LaunchedEffect
        while (true) {
            delay(1800L)
            arenaRepo.syncPlayerState(
                arenaId = arenaId,
                userId = myUid,
                skinId = sim.localSkinId,
                score = sim.score,
                length = sim.targetLength,
                posX = sim.headX,
                posZ = sim.headZ,
                heading = sim.heading,
                alive = sim.alive,
                crown = sim.hasCrown,
                voiceReady = activeVoiceSession != null
            )
            val top = livePlayers.maxByOrNull { it.score }
            if (sim.hasCrown && sim.score >= (top?.score ?: 0L)) {
                arenaRepo.updateCrownOwnership(arenaId, myUid, sim.localName, sim.score)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { glViewRef?.onPause() }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Real Full-Screen OpenGL ES 3.0 3D Royal Arena
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(3)
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    glViewRef = this
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Top HUD: Live Connected Players Directory + Exit + Score
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = extras.hudScrim,
                    modifier = Modifier.border(1.dp, extras.borderGold, RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Default.EmojiEvents,
                            contentDescription = "Crown",
                            tint = if (hud.hasCrown) extras.goldBright else extras.gold,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "${hud.score} PTS",
                                style = MaterialTheme.typography.titleSmall,
                                color = extras.goldBright,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${world.name} • ${livePlayers.size} live",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                IconButton(
                    onClick = safeExit,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(extras.hudScrim)
                        .border(1.dp, extras.borderSubtle, CircleShape)
                        .testTag("arena_exit_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = "Leave arena",
                        tint = extras.gold
                    )
                }
            }

            // LIVE PLAYERS DIRECTORY STRIP (Real connected players ONLY!)
            if (livePlayers.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(livePlayers) { idx, p ->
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
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = extras.hudScrim,
                            modifier = Modifier
                                .border(
                                    1.dp,
                                    if (p.crown || idx == 0) extras.goldBright else extras.borderSubtle,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { onOpenPlayer(profile) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                RoyalAvatar(
                                    avatarUrl = p.avatarUrl,
                                    username = p.username,
                                    size = 28.dp,
                                    online = true,
                                    crowned = p.crown || idx == 0
                                )
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = "#${idx + 1} ${p.username}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (p.voiceReady) {
                                            Icon(
                                                Icons.Default.Mic,
                                                contentDescription = "Voice available",
                                                tint = extras.online,
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${p.score} • ${findSkin(p.skinId).name}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extras.gold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Crown Transfer Announcement Banner
            AnimatedVisibility(visible = hud.crownEventBanner != null, enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = extras.maroon.copy(alpha = 0.92f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.2.dp, extras.goldBright, RoundedCornerShape(14.dp))
                ) {
                    Text(
                        text = hud.crownEventBanner ?: "",
                        style = MaterialTheme.typography.titleSmall,
                        color = extras.goldBright,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            // Active Shield / 2x Score Boost Chips (only while active)
            if (hud.alive && (hud.shieldRemainingSec > 0f || hud.doubleScoreRemainingSec > 0f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hud.shieldRemainingSec > 0f) {
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = extras.online.copy(alpha = 0.88f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Shield, null, tint = Color(0xFF062015), modifier = Modifier.size(14.dp))
                                Text(
                                    text = "SHIELD ${String.format("%.1f", hud.shieldRemainingSec)}s",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF062015)
                                )
                            }
                        }
                    }
                    if (hud.doubleScoreRemainingSec > 0f) {
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = extras.goldBright.copy(alpha = 0.92f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Bolt, null, tint = Color(0xFF1F1202), modifier = Modifier.size(14.dp))
                                Text(
                                    text = "2× SCORE ${hud.doubleScoreRemainingSec.toInt()}s",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1F1202)
                                )
                            }
                        }
                    }
                }
            }

            // Compact Floating Voice Control Panel (stays accessible during gameplay!)
            FloatingVoiceControlPanel(
                session = activeVoiceSession,
                peerProfile = voicePeerProfile,
                currentUserId = myUid,
                micMuted = voiceMicMuted,
                speakerOn = voiceSpeakerOn,
                micLevel = voiceMicLevel,
                callDurationSec = voiceDurationSec,
                quality = voiceQuality,
                onToggleMic = onToggleVoiceMic,
                onToggleSpeaker = onToggleVoiceSpeaker,
                onDisconnect = onDisconnectVoice
            )
        }

        // Bottom Touch Controls: Virtual Steering Joystick + Royal Boost Control
        if (hud.alive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Smooth 360-degree touch steering joystick
                val outerR = 58.dp
                Box(
                    modifier = Modifier
                        .size(outerR * 2)
                        .clip(CircleShape)
                        .background(extras.hudScrim.copy(alpha = 0.55f))
                        .border(1.5.dp, extras.borderGold.copy(alpha = 0.7f), CircleShape)
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragEnd = {
                                    stickKnob = Offset.Zero
                                    sim.steeringActive = false
                                },
                                onDragCancel = {
                                    stickKnob = Offset.Zero
                                    sim.steeringActive = false
                                }
                            ) { change, dragAmount ->
                                change.consume()
                                val next = stickKnob + dragAmount
                                val dist = hypot(next.x, next.y)
                                val maxPx = 92f
                                val clamped = if (dist > maxPx) {
                                    Offset(next.x / dist * maxPx, next.y / dist * maxPx)
                                } else next
                                stickKnob = clamped
                                if (dist > 10f) {
                                    sim.targetHeading = atan2(clamped.y, clamped.x)
                                    sim.steeringActive = true
                                }
                            }
                        }
                        .testTag("arena_joystick"),
                    contentAlignment = Alignment.Center
                ) {
                    val goldCol = extras.goldBright
                    val outlineCol = extras.borderGold
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        drawCircle(outlineCol.copy(alpha = 0.3f), radius = size.minDimension * 0.28f, center = center)
                        drawCircle(goldCol.copy(alpha = 0.88f), radius = 28f, center = center + stickKnob)
                    }
                }

                // Royal Speed Boost button + energy bar
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { hud.boostEnergy },
                        color = extras.goldBright,
                        trackColor = extras.hudScrim,
                        modifier = Modifier
                            .width(86.dp)
                            .height(6.dp)
                            .clip(CircleShape)
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (sim.boosting) extras.gold else extras.maroon.copy(alpha = 0.88f),
                        modifier = Modifier
                            .size(76.dp)
                            .border(2.dp, extras.goldBright, CircleShape)
                            .clickable { sim.boosting = !sim.boosting }
                            .testTag("arena_boost_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = "Toggle speed boost",
                                tint = if (sim.boosting) Color(0xFF1F1202) else extras.goldBright,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                    Text(
                        text = if (sim.boosting) "BOOST ON" else "BOOST",
                        style = MaterialTheme.typography.labelSmall,
                        color = extras.goldBright
                    )
                }
            }
        } else {
            // Elimination, Rewarded Revive, 2x Bonus & Rejoin Overlay
            val canRevive = hud.revivesUsed < 1
            val canDouble = hud.score > 0L && !doubleBonusApplied
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xB30A0306))
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    RoyalCard(
                        goldBorder = true,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "FALLEN IN BATTLE",
                                style = MaterialTheme.typography.headlineMedium,
                                color = extras.danger
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = hud.eliminationReason.ifBlank { "Your royal run has ended" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "${hud.score} PTS",
                                style = MaterialTheme.typography.displayMedium,
                                color = extras.goldBright,
                                fontWeight = FontWeight.Bold
                            )
                            if (doubleBonusApplied) {
                                Text(
                                    text = "2× Reward Bonus Applied!",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extras.online
                                )
                            }
                            Spacer(Modifier.height(16.dp))

                            // PRIMARY REWARDED AD: Revive with score + 3.5s Royal Shield
                            if (canRevive) {
                                Button(
                                    onClick = {
                                        RoyalAdsManager.showRewardedAd(
                                            context = context,
                                            onEarnedReward = {
                                                sim.reviveLocal(3.5f)
                                                hud = sim.snapshotHud()
                                                onMusicTrackChange(MusicTrack.ARENA)
                                                onPlayCrownSound()
                                                onShowToast("Revived! 3.5s Royal Shield active.")
                                            },
                                            onDismissedWithoutReward = {
                                                onShowToast("Watch the full video to revive your snake.")
                                            },
                                            onUnavailable = {
                                                onShowToast(adUnavailableText)
                                            }
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = extras.online,
                                        contentColor = Color(0xFF062015)
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("arena_revive_ad_button")
                                ) {
                                    Icon(Icons.Default.Favorite, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = if (rewardedReady) stringResource(R.string.ad_revive_button)
                                            else "Revive (Loading Ad…)",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = stringResource(R.string.ad_revive_sub),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                            }

                            // SECONDARY REWARDED AD: Double final match score
                            if (canDouble) {
                                OutlinedButton(
                                    onClick = {
                                        RoyalAdsManager.showRewardedAd(
                                            context = context,
                                            onEarnedReward = {
                                                sim.doubleCurrentScore()
                                                doubleBonusApplied = true
                                                hud = sim.snapshotHud()
                                                onPlayCrownSound()
                                                onShowToast("Score doubled to ${sim.score} PTS!")
                                            },
                                            onDismissedWithoutReward = {
                                                onShowToast("Finish watching to claim 2× score.")
                                            },
                                            onUnavailable = {
                                                onShowToast(adUnavailableText)
                                            }
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("arena_double_score_ad_button")
                                ) {
                                    Icon(Icons.Default.OndemandVideo, contentDescription = null, tint = extras.goldBright, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (rewardedReady) "${stringResource(R.string.ad_double_score_button)} (+${hud.score})"
                                        else "2× Score (Loading Ad…)",
                                        color = extras.goldBright,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                            }

                            RoyalGoldButton(
                                text = "REJOIN ARENA",
                                icon = Icons.Default.Refresh,
                                onClick = {
                                    commitRunIfNeeded()
                                    doubleBonusApplied = false
                                    matchRecordedForRun = false
                                    sim.resetLocal()
                                    hud = sim.snapshotHud()
                                    onMusicTrackChange(MusicTrack.ARENA)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("arena_rejoin_button")
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = safeExit,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = extras.surfaceElevated,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Return to Kingdom")
                            }
                        }
                    }

                    // Tasteful compact Native Advanced Ad below the card (auto-collapses if unavailable)
                    RoyalNativeAdCard(
                        showMedia = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
