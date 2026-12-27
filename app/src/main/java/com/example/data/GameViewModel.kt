package com.example.data

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.RoyalMusicEngine
import com.example.audio.RoyalSfxEngine
import com.example.ui.theme.ThemeMode
import com.example.voice.LiveVoiceEngine
import com.example.voice.VoiceQuality
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppScreen {
    MAIN_MENU,
    ARENA,
    FRIENDS,
    LIVE_PLAYERS,
    SKINS,
    ARENAS,
    LEADERBOARDS,
    PROFILE,
    ACHIEVEMENTS,
    VOICE_ROOMS,
    NOTIFICATIONS,
    SETTINGS,
    PRIVACY_POLICY
}

class GameViewModel(
    val socialRepo: SocialRepository,
    val arenaRepo: ArenaRepository,
    val voiceRepo: VoiceRepository,
    val prefsStore: PreferencesStore,
    val localAccountStore: LocalAccountStore,
    val musicEngine: RoyalMusicEngine,
    val sfxEngine: RoyalSfxEngine,
    val voiceEngine: LiveVoiceEngine,
    val currentUserId: String,
    val isCloudSignedIn: Boolean,
    initialDisplayName: String?,
    initialPhotoUrl: String?
) : ViewModel() {

    private val _screen = MutableStateFlow(AppScreen.MAIN_MENU)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    private val _selectedProfileUser = MutableStateFlow<PublicProfile?>(null)
    val selectedProfileUser: StateFlow<PublicProfile?> = _selectedProfileUser.asStateFlow()

    private val _activeArenaId = MutableStateFlow("royal_palace")
    val activeArenaId: StateFlow<String> = _activeArenaId.asStateFlow()

    private val _liveArenaPlayers = MutableStateFlow<List<ArenaPlayer>>(emptyList())
    val liveArenaPlayers: StateFlow<List<ArenaPlayer>> = _liveArenaPlayers.asStateFlow()

    private val _activeVoiceSessionId = MutableStateFlow<String?>(null)
    val activeVoiceSessionId: StateFlow<String?> = _activeVoiceSessionId.asStateFlow()

    private val _voiceMutedLocal = MutableStateFlow(false)
    val voiceMutedLocal: StateFlow<Boolean> = _voiceMutedLocal.asStateFlow()

    private val _speakerOn = MutableStateFlow(true)
    val speakerOn: StateFlow<Boolean> = _speakerOn.asStateFlow()

    private val _voiceQuality = MutableStateFlow(VoiceQuality.CONNECTING)
    val voiceQuality: StateFlow<VoiceQuality> = _voiceQuality.asStateFlow()

    private val _callDurationSec = MutableStateFlow(0)
    val callDurationSec: StateFlow<Int> = _callDurationSec.asStateFlow()

    private val _locallyMutedPeers = MutableStateFlow<Set<String>>(emptySet())
    val locallyMutedPeers: StateFlow<Set<String>> = _locallyMutedPeers.asStateFlow()

    private val _searchResults = MutableStateFlow<List<PublicProfile>>(emptyList())
    val searchResults: StateFlow<List<PublicProfile>> = _searchResults.asStateFlow()

    private val _inArenaMatch = MutableStateFlow(false)
    val inArenaMatch: StateFlow<Boolean> = _inArenaMatch.asStateFlow()

    private val _nextMatchDoubleBoost = MutableStateFlow(false)
    val nextMatchDoubleBoost: StateFlow<Boolean> = _nextMatchDoubleBoost.asStateFlow()

    val preferences: StateFlow<RoyalPreferences> = prefsStore.preferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, RoyalPreferences())

    private val localActiveAccount: StateFlow<LocalAccount?> = localAccountStore.activeAccountFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val localAllAccounts: StateFlow<List<LocalAccount>> = localAccountStore.accountsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Seamless PrivateUser: Cloud Firestore when Google-authenticated, LocalAccountStore otherwise!
    val privateUser: StateFlow<UiState<PrivateUser?>> = if (isCloudSignedIn) {
        socialRepo.observePrivateUser(currentUserId)
            .map<PrivateUser?, UiState<PrivateUser?>> { UiState.Success(it) }
            .catch { err ->
                val root = extractFirestoreError(err) ?: throw err
                emit(UiState.Error(root.message ?: "Unable to load profile"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    } else {
        localActiveAccount
            .map<LocalAccount?, UiState<PrivateUser?>> { acc -> UiState.Success(acc?.toPrivateUser()) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)
    }

    val friendships: StateFlow<List<Friendship>> = if (isCloudSignedIn) {
        socialRepo.observeFriendships(currentUserId)
            .catch { err -> extractFirestoreError(err) ?: throw err; emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    } else {
        flowOf(emptyList<Friendship>()).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    // Real Leaderboard combining local email-free accounts AND cloud profiles when signed in!
    val publicProfiles: StateFlow<List<PublicProfile>> = if (isCloudSignedIn) {
        combine(
            socialRepo.observePublicProfiles().catch { err -> extractFirestoreError(err) ?: throw err; emit(emptyList()) },
            localAllAccounts
        ) { cloud, local ->
            (cloud + local.map { it.toPublicProfile() })
                .distinctBy { it.userId }
                .sortedByDescending { it.bestScore }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    } else {
        localAllAccounts
            .map { accounts -> accounts.map { it.toPublicProfile() }.sortedByDescending { it.bestScore } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    val notifications: StateFlow<List<RoyalNotification>> = if (isCloudSignedIn) {
        socialRepo.observeNotifications(currentUserId)
            .catch { err -> extractFirestoreError(err) ?: throw err; emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    } else {
        flowOf(emptyList<RoyalNotification>()).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    val recentPlayers: StateFlow<List<RecentPlayer>> = if (isCloudSignedIn) {
        socialRepo.observeRecentPlayers(currentUserId)
            .catch { err -> extractFirestoreError(err) ?: throw err; emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    } else {
        flowOf(emptyList<RecentPlayer>()).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    val matchHistory: StateFlow<List<MatchRecord>> = if (isCloudSignedIn) {
        socialRepo.observeMatchHistory(currentUserId)
            .catch { err -> extractFirestoreError(err) ?: throw err; emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    } else {
        localActiveAccount
            .map { acc -> acc?.matchHistory?.map { it.toMatchRecord() } ?: emptyList() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    val activeArenas: StateFlow<List<ArenaRoom>> = if (isCloudSignedIn) {
        arenaRepo.observeActiveArenas()
            .catch { err -> extractFirestoreError(err) ?: throw err; emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    } else {
        flowOf(emptyList<ArenaRoom>()).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    val voiceSessions: StateFlow<List<VoiceSession>> = if (isCloudSignedIn) {
        voiceRepo.observeVoiceSessions(currentUserId)
            .catch { err -> extractFirestoreError(err) ?: throw err; emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    } else {
        flowOf(emptyList<VoiceSession>()).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    private var arenaPlayersJob: Job? = null
    private var callTimerJob: Job? = null

    init {
        viewModelScope.launch {
            if (isCloudSignedIn) {
                socialRepo.ensureProfileInitialized(currentUserId, initialDisplayName, initialPhotoUrl)
            }
            preferences.collect { p ->
                musicEngine.musicVolume = p.musicVolume
                musicEngine.muted = p.audioMuted
                musicEngine.enabled = p.backgroundMusicEnabled
                sfxEngine.sfxVolume = p.sfxVolume
                sfxEngine.muted = p.audioMuted
            }
        }
        if (isCloudSignedIn) {
            observeArena(_activeArenaId.value)
        }
        musicEngine.start()
        musicEngine.targetTrack = MusicTrack.MAIN_MENU
    }

    fun navigate(target: AppScreen) {
        sfxEngine.playRoyalTick()
        _screen.value = target
        when (target) {
            AppScreen.ARENA -> {
                musicEngine.targetTrack = MusicTrack.ARENA
                musicEngine.setWorldKey(findWorld(_activeArenaId.value).musicBaseMidi)
            }
            AppScreen.MAIN_MENU -> musicEngine.targetTrack = MusicTrack.MAIN_MENU
            else -> {}
        }
    }

    fun clearToast() { _toast.value = null }
    fun showToast(msg: String) { _toast.value = msg }

    fun grantNextMatchDoubleBoost() {
        _nextMatchDoubleBoost.value = true
        sfxEngine.playCrownFanfare()
        showToast("2× Score Aura ready for your next match!")
    }

    fun consumeNextMatchDoubleBoost(): Boolean {
        val active = _nextMatchDoubleBoost.value
        _nextMatchDoubleBoost.value = false
        return active
    }

    fun openPlayerProfile(profile: PublicProfile) { _selectedProfileUser.value = profile }
    fun closePlayerProfile() { _selectedProfileUser.value = null }

    fun selectArena(worldId: String) {
        _activeArenaId.value = worldId
        musicEngine.setWorldKey(findWorld(worldId).musicBaseMidi)
        if (isCloudSignedIn) {
            observeArena(worldId)
            viewModelScope.launch {
                socialRepo.updatePreferredArena(currentUserId, worldId)
                arenaRepo.ensureArenaRoom(findWorld(worldId))
            }
        } else {
            viewModelScope.launch { localAccountStore.updateArena(currentUserId, worldId) }
        }
    }

    private fun observeArena(arenaId: String) {
        if (!isCloudSignedIn) return
        arenaPlayersJob?.cancel()
        arenaPlayersJob = viewModelScope.launch {
            arenaRepo.observeLiveArenaPlayers(arenaId)
                .catch { err -> extractFirestoreError(err) ?: throw err; emit(emptyList()) }
                .collect { players -> _liveArenaPlayers.value = players }
        }
    }

    fun enterArenaMatch(worldId: String = _activeArenaId.value) {
        selectArena(worldId)
        _inArenaMatch.value = true
        navigate(AppScreen.ARENA)
        val user = currentPrivateUser() ?: return
        if (isCloudSignedIn) {
            viewModelScope.launch {
                arenaRepo.ensureArenaRoom(findWorld(worldId))
                arenaRepo.joinArena(worldId, user, 0f, 0f, 0f, _activeVoiceSessionId.value != null)
                socialRepo.setPresence(currentUserId, online = true, arenaId = worldId)
            }
        }
    }

    fun leaveArenaMatch() {
        val arenaId = _activeArenaId.value
        _inArenaMatch.value = false
        navigate(AppScreen.MAIN_MENU)
        if (isCloudSignedIn) {
            viewModelScope.launch {
                arenaRepo.leaveArena(arenaId, currentUserId)
                socialRepo.setPresence(currentUserId, online = true, arenaId = "")
            }
        }
    }

    fun recordMatchResult(
        worldId: String,
        score: Long,
        peakRank: Long,
        eliminations: Long,
        heldCrown: Boolean,
        durationSec: Long
    ) {
        val user = currentPrivateUser() ?: return
        viewModelScope.launch {
            if (isCloudSignedIn) {
                socialRepo.recordMatchResult(user, worldId, score, peakRank, eliminations, heldCrown, durationSec)
            } else {
                localAccountStore.recordMatch(currentUserId, worldId, score, peakRank, eliminations, heldCrown, durationSec)
            }
        }
    }

    fun currentPrivateUser(): PrivateUser? = (privateUser.value as? UiState.Success)?.data

    fun equipSkin(skinId: String) {
        sfxEngine.playRoyalTick()
        viewModelScope.launch {
            if (isCloudSignedIn) {
                socialRepo.updateSkin(currentUserId, skinId)
                    .onSuccess { showToast("Equipped ${findSkin(skinId).name}") }
                    .onFailure { showToast("Could not equip skin") }
            } else {
                localAccountStore.updateSkin(currentUserId, skinId)
                showToast("Equipped ${findSkin(skinId).name}")
            }
        }
    }

    fun renamePlayer(newName: String) {
        viewModelScope.launch {
            if (isCloudSignedIn) {
                socialRepo.updateUsername(currentUserId, newName)
                    .onSuccess { showToast("Royal name updated!") }
                    .onFailure { showToast(it.localizedMessage ?: "Invalid name") }
            } else {
                localAccountStore.updateName(currentUserId, newName)
                showToast("Royal name updated!")
            }
        }
    }

    fun updateProfilePhoto(uri: Uri) {
        viewModelScope.launch {
            if (!isCloudSignedIn) {
                localAccountStore.updateAvatar(currentUserId, uri)
                showToast("Profile photo updated!")
            } else {
                showToast("Photo saved on device for this session.")
            }
        }
    }

    fun searchPlayers(q: String) {
        val trimmed = q.trim().lowercase()
        if (isCloudSignedIn) {
            viewModelScope.launch {
                socialRepo.searchPlayers(q).onSuccess { _searchResults.value = it }
            }
        } else {
            _searchResults.value = localAllAccounts.value
                .map { it.toPublicProfile() }
                .filter { it.usernameLower.contains(trimmed) || it.playerCode.lowercase().contains(trimmed) }
        }
    }

    fun sendFriendRequest(targetUid: String) {
        if (!isCloudSignedIn) { showToast("Connect Google Cloud Sync for online friend requests."); return }
        val name = currentPrivateUser()?.username ?: "Royal Player"
        viewModelScope.launch {
            socialRepo.sendFriendRequest(name, targetUid)
                .onSuccess { showToast("Friend request sent!") }
                .onFailure { showToast(it.localizedMessage ?: "Could not send request") }
        }
    }

    fun acceptFriendRequest(f: Friendship) {
        if (!isCloudSignedIn) return
        val name = currentPrivateUser()?.username ?: "Royal Player"
        viewModelScope.launch {
            socialRepo.acceptFriendRequest(f, name).onSuccess { showToast("Friend added!") }
        }
    }

    fun removeFriendship(f: Friendship) {
        if (!isCloudSignedIn) return
        viewModelScope.launch {
            socialRepo.removeFriendship(f.id).onSuccess { showToast("Removed from friends") }
        }
    }

    fun inviteFriendToArena(targetUid: String, arenaId: String = _activeArenaId.value) {
        if (!isCloudSignedIn) { showToast("Connect Google Cloud Sync to send live invites."); return }
        val name = currentPrivateUser()?.username ?: "Royal Player"
        val world = findWorld(arenaId)
        viewModelScope.launch {
            socialRepo.sendNotification(targetUid, currentUserId, name, "ARENA_INVITE", "invited you to ${world.name}", arenaId)
                .onSuccess { showToast("Arena invite sent!") }
        }
    }

    fun sendQuickReaction(targetUid: String, reaction: String) {
        if (!isCloudSignedIn) { showToast("Reaction sent locally!"); return }
        val name = currentPrivateUser()?.username ?: "Royal Player"
        viewModelScope.launch {
            socialRepo.sendNotification(targetUid, currentUserId, name, "REACTION", reaction)
                .onSuccess { showToast("Sent $reaction") }
        }
    }

    fun blockUser(targetUid: String) {
        val user = currentPrivateUser() ?: return
        if (!isCloudSignedIn) return
        viewModelScope.launch {
            socialRepo.blockUser(user, targetUid).onSuccess { showToast("Player blocked") }
        }
    }

    fun unblockUser(targetUid: String) {
        val user = currentPrivateUser() ?: return
        if (!isCloudSignedIn) return
        viewModelScope.launch {
            socialRepo.unblockUser(user, targetUid).onSuccess { showToast("Player unblocked") }
        }
    }

    fun reportPlayer(targetUid: String, reason: String, details: String) {
        if (!isCloudSignedIn) { showToast("Report noted locally."); return }
        viewModelScope.launch {
            socialRepo.reportPlayer(targetUid, reason, details)
                .onSuccess { showToast("Safety report submitted.") }
                .onFailure { showToast(it.localizedMessage ?: "Report failed") }
        }
    }

    fun markNotificationRead(n: RoyalNotification) {
        if (!isCloudSignedIn) return
        viewModelScope.launch { socialRepo.markNotificationRead(currentUserId, n.id) }
    }

    fun startPrivateVoiceCall(friendUid: String, friendName: String, micPermissionGranted: Boolean) {
        if (!isCloudSignedIn) { showToast("Connect Google Cloud Sync for live online voice calls."); return }
        if (!micPermissionGranted) { showToast("Microphone permission is needed."); return }
        val acceptedFriend = friendships.value.any { it.status == "ACCEPTED" && friendUid in it.memberUids }
        if (!acceptedFriend) { showToast("Voice calls require an accepted friendship."); return }
        val me = currentPrivateUser()?.username ?: "Royal Player"
        viewModelScope.launch {
            voiceRepo.createVoiceSession(listOf(friendUid), "PRIVATE", "$me & $friendName", if (_inArenaMatch.value) _activeArenaId.value else null)
                .onSuccess { sid ->
                    _activeVoiceSessionId.value = sid
                    _voiceMutedLocal.value = false
                    _voiceQuality.value = VoiceQuality.CONNECTING
                    startHardwareMic(sid)
                    socialRepo.sendNotification(friendUid, currentUserId, me, "VOICE_CALL", "is calling you in private royal voice", sessionId = sid)
                    showToast("Calling $friendName...")
                }
                .onFailure { showToast(it.localizedMessage ?: "Could not start voice call") }
        }
    }

    fun startGroupVoiceRoom(friendUids: List<String>, title: String, micPermissionGranted: Boolean) {
        if (!isCloudSignedIn) { showToast("Connect Google Cloud Sync for group voice rooms."); return }
        if (!micPermissionGranted) { showToast("Microphone permission required."); return }
        viewModelScope.launch {
            voiceRepo.createVoiceSession(friendUids, "GROUP", title.ifBlank { "Royal Council Room" }, if (_inArenaMatch.value) _activeArenaId.value else null)
                .onSuccess { sid ->
                    _activeVoiceSessionId.value = sid
                    _voiceMutedLocal.value = false
                    _voiceQuality.value = VoiceQuality.GOOD
                    startHardwareMic(sid)
                    showToast("Voice room created!")
                }
        }
    }

    fun acceptIncomingCall(session: VoiceSession, micPermissionGranted: Boolean) {
        if (!micPermissionGranted) { showToast("Grant microphone permission to join."); return }
        viewModelScope.launch {
            voiceRepo.acceptVoiceSession(session).onSuccess {
                _activeVoiceSessionId.value = session.id
                _voiceMutedLocal.value = false
                _voiceQuality.value = VoiceQuality.EXCELLENT
                startHardwareMic(session.id)
            }
        }
    }

    fun rejectOrEndCall(session: VoiceSession) {
        stopHardwareMic()
        _activeVoiceSessionId.value = null
        if (isCloudSignedIn) {
            viewModelScope.launch { voiceRepo.endVoiceSession(session.id) }
        }
    }

    fun toggleLocalMicMute() {
        val next = !_voiceMutedLocal.value
        _voiceMutedLocal.value = next
        voiceEngine.micMuted = next
        val sid = _activeVoiceSessionId.value ?: return
        val session = voiceSessions.value.firstOrNull { it.id == sid } ?: return
        if (isCloudSignedIn) {
            viewModelScope.launch { voiceRepo.toggleMuteFlag(session, currentUserId, next) }
        }
    }

    fun toggleSpeakerphone() {
        val next = !_speakerOn.value
        _speakerOn.value = next
        voiceEngine.applySpeakerRouting(next)
    }

    fun toggleMutePeerLocally(peerUid: String) {
        val set = _locallyMutedPeers.value
        _locallyMutedPeers.value = if (peerUid in set) set - peerUid else set + peerUid
    }

    private fun startHardwareMic(sessionId: String) {
        voiceEngine.micMuted = false
        voiceEngine.applySpeakerRouting(_speakerOn.value)
        val ok = voiceEngine.startCapture { err -> showToast(err) }
        _voiceQuality.value = if (ok) VoiceQuality.GOOD else VoiceQuality.INTERRUPTED
        callTimerJob?.cancel()
        _callDurationSec.value = 0
        callTimerJob = viewModelScope.launch {
            while (_activeVoiceSessionId.value == sessionId) {
                delay(1000L)
                _callDurationSec.value += 1
                if (_callDurationSec.value >= 2 && ok) _voiceQuality.value = VoiceQuality.EXCELLENT
            }
        }
    }

    private fun stopHardwareMic() {
        callTimerJob?.cancel()
        callTimerJob = null
        _callDurationSec.value = 0
        voiceEngine.stopCapture()
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { prefsStore.setThemeMode(mode) }
    fun setMusicVolume(v: Float) = viewModelScope.launch { prefsStore.setMusicVolume(v) }
    fun setSfxVolume(v: Float) = viewModelScope.launch { prefsStore.setSfxVolume(v) }
    fun setAudioMuted(m: Boolean) = viewModelScope.launch { prefsStore.setAudioMuted(m) }
    fun setBgMusicEnabled(e: Boolean) = viewModelScope.launch { prefsStore.setBackgroundMusicEnabled(e) }
    fun setGraphicsQuality(q: GraphicsQuality) = viewModelScope.launch { prefsStore.setGraphicsQuality(q) }
    fun setIceServers(stun: String, turn: String, user: String, cred: String) =
        viewModelScope.launch {
            prefsStore.setIceServers(stun, turn, user, cred)
            showToast("Voice network config saved")
        }

    fun setPrivacy(allowRequests: Boolean, allowVoice: Boolean) {
        if (!isCloudSignedIn) { showToast("Saved locally"); return }
        viewModelScope.launch {
            socialRepo.updatePrivacy(currentUserId, allowRequests, allowVoice)
                .onSuccess { showToast("Privacy settings updated") }
        }
    }

    suspend fun cleanupBeforeSignOut() {
        stopHardwareMic()
        if (isCloudSignedIn) {
            if (_inArenaMatch.value) arenaRepo.leaveArena(_activeArenaId.value, currentUserId)
            socialRepo.setPresence(currentUserId, online = false)
        }
        localAccountStore.signOut()
        musicEngine.stop()
    }

    suspend fun deleteOwnAccountData(): Result<Unit> {
        stopHardwareMic()
        musicEngine.stop()
        if (_inArenaMatch.value && isCloudSignedIn) {
            arenaRepo.leaveArena(_activeArenaId.value, currentUserId)
            _inArenaMatch.value = false
        }
        return if (isCloudSignedIn) {
            socialRepo.deleteAllUserData(currentUserId)
        } else {
            localAccountStore.deleteAccount(currentUserId)
            Result.success(Unit)
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopHardwareMic()
        arenaPlayersJob?.cancel()
        musicEngine.stop()
        sfxEngine.release()
    }
}
