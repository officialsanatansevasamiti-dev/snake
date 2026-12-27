package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ads.RoyalAdsManager
import com.example.audio.RoyalMusicEngine
import com.example.audio.RoyalSfxEngine
import com.example.data.AppScreen
import com.example.data.ArenaRepository
import com.example.data.GameViewModel
import com.example.data.LocalAccountStore
import com.example.data.NetworkMonitor
import com.example.data.PreferencesStore
import com.example.data.RoyalPreferences
import com.example.data.SocialRepository
import com.example.data.UiState
import com.example.data.VoiceRepository
import com.example.data.deleteFullAccount
import com.example.data.signOutUser
import com.example.ui.components.IncomingVoiceCallBanner
import com.example.ui.components.RoyalBannerAd
import com.example.ui.screens.AchievementsScreen
import com.example.ui.screens.ArenaScreen
import com.example.ui.screens.ArenaSelectScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CollectionScreen
import com.example.ui.screens.FriendsScreen
import com.example.ui.screens.LeaderboardsScreen
import com.example.ui.screens.LivePlayersScreen
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OfflineGateScreen
import com.example.ui.screens.PlayerProfileSheet
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VoiceRoomsScreen
import com.example.ui.theme.DGSnakeRoyaleTheme
import com.example.ui.theme.RoyalTheme
import com.example.voice.LiveVoiceEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var networkMonitor: NetworkMonitor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        networkMonitor = NetworkMonitor(applicationContext)
        networkMonitor.start()
        if (networkMonitor.refreshState()) {
            RoyalAdsManager.initialize(applicationContext)
        }
        val prefsStore = PreferencesStore(applicationContext)
        val localAccountStore = LocalAccountStore(applicationContext)
        setContent {
            val prefs by prefsStore.preferences.collectAsStateWithLifecycle(initialValue = RoyalPreferences())
            DGSnakeRoyaleTheme(themeMode = prefs.themeMode) {
                DGSnakeRoyaleRoot(
                    prefsStore = prefsStore,
                    localAccountStore = localAccountStore,
                    networkMonitor = networkMonitor
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::networkMonitor.isInitialized) {
            networkMonitor.refreshState()
        }
    }

    override fun onDestroy() {
        if (::networkMonitor.isInitialized) {
            networkMonitor.stop()
        }
        super.onDestroy()
    }
}

private sealed interface LocalSessionState {
    data object Loading : LocalSessionState
    data class Ready(val account: com.example.data.LocalAccount?) : LocalSessionState
}

@Composable
private fun DGSnakeRoyaleRoot(
    prefsStore: PreferencesStore,
    localAccountStore: LocalAccountStore,
    networkMonitor: NetworkMonitor
) {
    val isOnline by networkMonitor.isOnline.collectAsStateWithLifecycle()
    if (!isOnline) {
        OfflineGateScreen(
            onRetryCheck = { networkMonitor.verifyInternetNow() }
        )
        return
    }

    var firebaseUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    val localSessionFlow = remember(localAccountStore) {
        kotlinx.coroutines.flow.flow {
            localAccountStore.activeAccountFlow.collect { acc ->
                emit(LocalSessionState.Ready(acc))
            }
        }
    }
    val localSession by localSessionFlow.collectAsStateWithLifecycle(initialValue = LocalSessionState.Loading)

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            firebaseUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val cloudUser = firebaseUser
    val localState = localSession
    if (cloudUser == null && localState is LocalSessionState.Loading) {
        Box(modifier = Modifier.fillMaxSize())
        return
    }
    val localUser = (localState as? LocalSessionState.Ready)?.account
    if (cloudUser == null && localUser == null) {
        AuthScreen(
            localAccountStore = localAccountStore,
            onLocalAuthSuccess = { /* activeAccountFlow updates state immediately */ },
            onCloudAuthSuccess = { firebaseUser = Firebase.auth.currentUser }
        )
    } else {
        val isCloud = cloudUser != null
        val uid = cloudUser?.uid ?: checkNotNull(localUser).uid
        val displayName = cloudUser?.displayName ?: localUser?.fullName
        val photoUrl = cloudUser?.photoUrl?.toString() ?: localUser?.avatarPath
        key(uid, isCloud) {
            val viewModel: GameViewModel = viewModel(
                key = "${uid}_$isCloud",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        GameViewModel(
                            socialRepo = SocialRepository(db),
                            arenaRepo = ArenaRepository(db),
                            voiceRepo = VoiceRepository(db),
                            prefsStore = prefsStore,
                            localAccountStore = localAccountStore,
                            musicEngine = RoyalMusicEngine(),
                            sfxEngine = RoyalSfxEngine(),
                            voiceEngine = LiveVoiceEngine(app),
                            currentUserId = uid,
                            isCloudSignedIn = isCloud,
                            initialDisplayName = displayName,
                            initialPhotoUrl = photoUrl
                        )
                    }
                }
            )
            AuthenticatedRoyalApp(viewModel = viewModel)
        }
    }
}

@Composable
private fun AuthenticatedRoyalApp(viewModel: GameViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val userState by viewModel.privateUser.collectAsStateWithLifecycle()
    val user = (userState as? UiState.Success)?.data
    val friendships by viewModel.friendships.collectAsStateWithLifecycle()
    val publicProfiles by viewModel.publicProfiles.collectAsStateWithLifecycle()
    val livePlayers by viewModel.liveArenaPlayers.collectAsStateWithLifecycle()
    val activeArenas by viewModel.activeArenas.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val recentPlayers by viewModel.recentPlayers.collectAsStateWithLifecycle()
    val matchHistory by viewModel.matchHistory.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val activeArenaId by viewModel.activeArenaId.collectAsStateWithLifecycle()
    val selectedProfile by viewModel.selectedProfileUser.collectAsStateWithLifecycle()
    val toast by viewModel.toast.collectAsStateWithLifecycle()

    val voiceSessions by viewModel.voiceSessions.collectAsStateWithLifecycle()
    val activeVoiceId by viewModel.activeVoiceSessionId.collectAsStateWithLifecycle()
    val voiceMutedLocal by viewModel.voiceMutedLocal.collectAsStateWithLifecycle()
    val speakerOn by viewModel.speakerOn.collectAsStateWithLifecycle()
    val voiceQuality by viewModel.voiceQuality.collectAsStateWithLifecycle()
    val callDurationSec by viewModel.callDurationSec.collectAsStateWithLifecycle()
    val locallyMutedPeers by viewModel.locallyMutedPeers.collectAsStateWithLifecycle()
    val micLevel by viewModel.voiceEngine.micLevel.collectAsStateWithLifecycle()
    val nextMatchDoubleBoost by viewModel.nextMatchDoubleBoost.collectAsStateWithLifecycle()

    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var deleteConfirmed by remember { mutableStateOf(false) }
    var isDeletingAccount by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toast) {
        val msg = toast ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearToast()
    }

    // Explicit runtime RECORD_AUDIO permission request only when user initiates or accepts voice
    var pendingMicAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingMicAction?.invoke()
        } else {
            viewModel.showToast("Microphone permission denied. Voice chat remains off.")
        }
        pendingMicAction = null
    }

    fun runWithMicConsent(action: () -> Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            action()
        } else {
            pendingMicAction = action
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val profileById = remember(publicProfiles) { publicProfiles.associateBy { it.userId } }
    val activeVoiceSession = voiceSessions.firstOrNull { it.id == activeVoiceId }
    val voicePeerId = activeVoiceSession?.memberUids?.firstOrNull { it != viewModel.currentUserId }
    val voicePeerProfile = voicePeerId?.let { profileById[it] }
    val incomingCall = voiceSessions.firstOrNull {
        it.status == "RINGING" && viewModel.currentUserId !in it.acceptedUids
    }
    val unreadCount = remember(notifications) { notifications.count { !it.read } }

    val showBanner = screen != AppScreen.ARENA
    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .then(if (showBanner) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier)
        ) {
            when (screen) {
                AppScreen.MAIN_MENU -> MainMenuScreen(
                    user = user,
                    activeArenaId = activeArenaId,
                    livePlayerCount = livePlayers.size,
                    unreadNotifications = unreadCount,
                    graphicsQuality = prefs.graphicsQuality,
                    onPlayNow = { viewModel.enterArenaMatch(activeArenaId) },
                    onNavigate = { viewModel.navigate(it) },
                    onToggleTheme = { viewModel.setThemeMode(it) },
                    nextMatchDoubleBoost = nextMatchDoubleBoost,
                    onGrantDoubleBoost = { viewModel.grantNextMatchDoubleBoost() },
                    onShowToast = { viewModel.showToast(it) }
                )

                AppScreen.ARENA -> ArenaScreen(
                    arenaId = activeArenaId,
                    user = user,
                    livePlayers = livePlayers,
                    graphicsQuality = prefs.graphicsQuality,
                    isCloudSignedIn = viewModel.isCloudSignedIn,
                    socialRepo = viewModel.socialRepo,
                    arenaRepo = viewModel.arenaRepo,
                    onRecordMatch = { worldId, score, peakRank, eliminations, heldCrown, durationSec ->
                        viewModel.recordMatchResult(worldId, score, peakRank, eliminations, heldCrown, durationSec)
                    },
                    onPlayGemSound = { relic -> viewModel.sfxEngine.playGemChime(relic) },
                    onPlayCrownSound = { viewModel.sfxEngine.playCrownFanfare() },
                    onPlayEliminationSound = { viewModel.sfxEngine.playEliminationGong() },
                    onMusicTrackChange = { viewModel.musicEngine.targetTrack = it },
                    activeVoiceSession = activeVoiceSession,
                    voicePeerProfile = voicePeerProfile,
                    voiceMicMuted = voiceMutedLocal,
                    voiceSpeakerOn = speakerOn,
                    voiceMicLevel = micLevel,
                    voiceDurationSec = callDurationSec,
                    voiceQuality = voiceQuality,
                    onToggleVoiceMic = { viewModel.toggleLocalMicMute() },
                    onToggleVoiceSpeaker = { viewModel.toggleSpeakerphone() },
                    onDisconnectVoice = { activeVoiceSession?.let { viewModel.rejectOrEndCall(it) } },
                    onOpenPlayer = { viewModel.openPlayerProfile(it) },
                    onExitArena = { viewModel.leaveArenaMatch() },
                    onConsumeDoubleStartBoost = { viewModel.consumeNextMatchDoubleBoost() },
                    onShowToast = { viewModel.showToast(it) }
                )

            AppScreen.FRIENDS -> FriendsScreen(
                currentUserId = viewModel.currentUserId,
                friendships = friendships,
                publicProfiles = publicProfiles,
                recentPlayers = recentPlayers,
                searchResults = searchResults,
                onSearch = { viewModel.searchPlayers(it) },
                onAcceptRequest = { viewModel.acceptFriendRequest(it) },
                onRemoveFriendship = { viewModel.removeFriendship(it) },
                onAddFriend = { viewModel.sendFriendRequest(it) },
                onInvite = { viewModel.inviteFriendToArena(it) },
                onVoiceCall = { fUid, fName ->
                    runWithMicConsent { viewModel.startPrivateVoiceCall(fUid, fName, true) }
                },
                onOpenProfile = { viewModel.openPlayerProfile(it) },
                onBack = { viewModel.navigate(AppScreen.MAIN_MENU) }
            )

            AppScreen.LIVE_PLAYERS -> LivePlayersScreen(
                arenaId = activeArenaId,
                livePlayers = livePlayers,
                onOpenProfile = { viewModel.openPlayerProfile(it) },
                onEnterArena = { viewModel.enterArenaMatch(activeArenaId) },
                onBack = { viewModel.navigate(AppScreen.MAIN_MENU) }
            )

            AppScreen.SKINS -> CollectionScreen(
                selectedSkinId = user?.selectedSkinId ?: "golden_royal",
                onEquip = { viewModel.equipSkin(it) },
                onBack = { viewModel.navigate(AppScreen.MAIN_MENU) }
            )

            AppScreen.ARENAS -> ArenaSelectScreen(
                selectedArenaId = activeArenaId,
                activeArenas = activeArenas,
                onSelectAndPlay = { worldId -> viewModel.enterArenaMatch(worldId) },
                onBack = { viewModel.navigate(AppScreen.MAIN_MENU) }
            )

            AppScreen.LEADERBOARDS -> LeaderboardsScreen(
                publicProfiles = publicProfiles,
                liveArenaPlayers = livePlayers,
                arenaId = activeArenaId,
                onOpenProfile = { viewModel.openPlayerProfile(it) },
                onBack = { viewModel.navigate(AppScreen.MAIN_MENU) }
            )

            AppScreen.PROFILE -> ProfileScreen(
                user = user,
                matchHistory = matchHistory,
                onRename = { viewModel.renamePlayer(it) },
                onUpdatePhoto = { uri -> viewModel.updateProfilePhoto(uri) },
                onBack = { viewModel.navigate(AppScreen.MAIN_MENU) }
            )

            AppScreen.ACHIEVEMENTS -> AchievementsScreen(
                user = user,
                onBack = { viewModel.navigate(AppScreen.MAIN_MENU) }
            )

            AppScreen.VOICE_ROOMS -> VoiceRoomsScreen(
                currentUserId = viewModel.currentUserId,
                friendships = friendships,
                publicProfiles = publicProfiles,
                sessions = voiceSessions,
                activeSessionId = activeVoiceId,
                micMuted = voiceMutedLocal,
                speakerOn = speakerOn,
                micLevel = micLevel,
                callDurationSec = callDurationSec,
                quality = voiceQuality,
                locallyMutedPeers = locallyMutedPeers,
                onStartPrivateCall = { fid, name ->
                    runWithMicConsent { viewModel.startPrivateVoiceCall(fid, name, true) }
                },
                onCreateGroupRoom = { ids, title ->
                    runWithMicConsent { viewModel.startGroupVoiceRoom(ids, title, true) }
                },
                onAcceptCall = { s ->
                    runWithMicConsent { viewModel.acceptIncomingCall(s, true) }
                },
                onEndCall = { viewModel.rejectOrEndCall(it) },
                onToggleMic = { viewModel.toggleLocalMicMute() },
                onToggleSpeaker = { viewModel.toggleSpeakerphone() },
                onToggleMutePeer = { viewModel.toggleMutePeerLocally(it) },
                onOpenSettings = { viewModel.navigate(AppScreen.SETTINGS) },
                onBack = { viewModel.navigate(AppScreen.MAIN_MENU) }
            )

            AppScreen.NOTIFICATIONS -> NotificationsScreen(
                notifications = notifications,
                onMarkRead = { viewModel.markNotificationRead(it) },
                onJoinArena = { viewModel.enterArenaMatch(it) },
                onOpenFriends = { viewModel.navigate(AppScreen.FRIENDS) },
                onOpenVoice = { viewModel.navigate(AppScreen.VOICE_ROOMS) },
                onBack = { viewModel.navigate(AppScreen.MAIN_MENU) }
            )

            AppScreen.SETTINGS -> SettingsScreen(
                prefs = prefs,
                user = user,
                onThemeChange = { viewModel.setThemeMode(it) },
                onMusicVolume = { viewModel.setMusicVolume(it) },
                onSfxVolume = { viewModel.setSfxVolume(it) },
                onMuted = { viewModel.setAudioMuted(it) },
                onBgMusic = { viewModel.setBgMusicEnabled(it) },
                onGraphics = { viewModel.setGraphicsQuality(it) },
                onPrivacy = { req, voice -> viewModel.setPrivacy(req, voice) },
                onSaveIce = { s, t, u, c -> viewModel.setIceServers(s, t, u, c) },
                onOpenPrivacyPolicy = { viewModel.navigate(AppScreen.PRIVACY_POLICY) },
                onDeleteAccount = {
                    deleteConfirmed = false
                    deleteError = null
                    showDeleteAccountDialog = true
                },
                onSignOut = {
                    signOutUser(
                        credentialManager = credentialManager,
                        scope = scope,
                        beforeSignOut = { viewModel.cleanupBeforeSignOut() }
                    )
                },
                onBack = { viewModel.navigate(AppScreen.MAIN_MENU) }
            )

            AppScreen.PRIVACY_POLICY -> PrivacyPolicyScreen(
                canDeleteAccount = true,
                onRequestDeleteAccount = {
                    deleteConfirmed = false
                    deleteError = null
                    showDeleteAccountDialog = true
                },
                onBack = { viewModel.navigate(AppScreen.SETTINGS) }
            )
        }

        // Global Incoming Voice Call Notification (outside VoiceRoomsScreen)
        if (incomingCall != null && screen != AppScreen.VOICE_ROOMS) {
            IncomingVoiceCallBanner(
                session = incomingCall,
                callerProfile = profileById[incomingCall.hostId],
                onAccept = {
                    runWithMicConsent { viewModel.acceptIncomingCall(incomingCall, true) }
                },
                onReject = { viewModel.rejectOrEndCall(incomingCall) },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            )
        }

        // Player Profile Action Sheet
        val prof = selectedProfile
        if (prof != null) {
            val edge = friendships.firstOrNull {
                prof.userId in it.memberUids && viewModel.currentUserId in it.memberUids
            }
            val blocked = user?.blockedUserIds?.contains(prof.userId) == true
            PlayerProfileSheet(
                profile = prof,
                currentUserId = viewModel.currentUserId,
                friendship = edge,
                blocked = blocked,
                onDismiss = { viewModel.closePlayerProfile() },
                onAddFriend = { viewModel.sendFriendRequest(prof.userId) },
                onAcceptFriend = { viewModel.acceptFriendRequest(it) },
                onRemoveFriend = { viewModel.removeFriendship(it) },
                onInviteToPlay = { viewModel.inviteFriendToArena(prof.userId) },
                onStartVoiceCall = {
                    runWithMicConsent { viewModel.startPrivateVoiceCall(prof.userId, prof.username, true) }
                },
                onSendReaction = { viewModel.sendQuickReaction(prof.userId, it) },
                onBlockToggle = {
                    if (blocked) viewModel.unblockUser(prof.userId) else viewModel.blockUser(prof.userId)
                },
                onReport = { reason, details -> viewModel.reportPlayer(prof.userId, reason, details) }
            )
        }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
            )
        }

        if (showDeleteAccountDialog) {
            val extras = RoyalTheme.extras
            AlertDialog(
                onDismissRequest = { if (!isDeletingAccount) showDeleteAccountDialog = false },
                title = { Text(stringResource(R.string.delete_account_title)) },
                text = {
                    Column {
                        Text(
                            text = stringResource(R.string.delete_account_warning),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isDeletingAccount) { deleteConfirmed = !deleteConfirmed }
                                .padding(vertical = 4.dp)
                        ) {
                            Checkbox(
                                checked = deleteConfirmed,
                                onCheckedChange = { if (!isDeletingAccount) deleteConfirmed = it },
                                modifier = Modifier.testTag("confirm_delete_checkbox")
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.delete_account_confirm_check),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (deleteError != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = deleteError ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = extras.danger
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = deleteConfirmed && !isDeletingAccount,
                        colors = ButtonDefaults.buttonColors(containerColor = extras.danger),
                        onClick = {
                            isDeletingAccount = true
                            deleteError = null
                            scope.launch {
                                val res = deleteFullAccount(
                                    context = context,
                                    credentialManager = credentialManager,
                                    isCloudSignedIn = viewModel.isCloudSignedIn
                                ) {
                                    viewModel.deleteOwnAccountData()
                                }
                                isDeletingAccount = false
                                res.onSuccess {
                                    showDeleteAccountDialog = false
                                }.onFailure { err ->
                                    deleteError = err.localizedMessage ?: "Account deletion failed. Please try again."
                                }
                            }
                        },
                        modifier = Modifier.testTag("confirm_delete_account_button")
                    ) {
                        if (isDeletingAccount) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onError
                            )
                        } else {
                            Text(stringResource(R.string.delete_account_confirm_btn))
                        }
                    }
                },
                dismissButton = {
                    TextButton(
                        enabled = !isDeletingAccount,
                        onClick = { showDeleteAccountDialog = false }
                    ) {
                        Text("Cancel")
                    }
                }
            )
        }

        // Single persistent Adaptive Banner Ad strictly on non-gameplay screens
        if (showBanner) {
            RoyalBannerAd(modifier = Modifier.navigationBarsPadding())
        }
    }
}
