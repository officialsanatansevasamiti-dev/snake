package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class SocialRepository(private val db: FirebaseFirestore) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Google Sign-In required.")

    fun generatePlayerCode(uid: String): String {
        val hex = uid.filter { it.isLetterOrDigit() }.takeLast(6).uppercase(Locale.US).padStart(6, 'X')
        return "DG-$hex"
    }

    fun friendshipDocId(uidA: String, uidB: String): String =
        if (uidA < uidB) "${uidA}_${uidB}" else "${uidB}_${uidA}"

    suspend fun ensureProfileInitialized(userId: String, displayName: String?, photoUrl: String?): Result<Unit> {
        val userRef = db.collection("users").document(userId)
        val pubRef = db.collection("public_profiles").document(userId)
        return try {
            val uid = requireUserId()
            check(uid == userId) { "User mismatch" }
            val existing = userRef.get().await()
            val cleanName = (displayName?.trim().takeIf { !it.isNullOrBlank() } ?: "Royal Player")
                .take(32).padEnd(2, '_')
            val cleanAvatar = photoUrl?.take(500)
            val code = generatePlayerCode(userId)

            if (!existing.exists()) {
                val privatePayload = mapOf(
                    "userId" to userId,
                    "playerCode" to code,
                    "username" to cleanName,
                    "avatarUrl" to cleanAvatar,
                    "selectedSkinId" to "golden_royal",
                    "selectedArenaId" to "royal_palace",
                    "bestScore" to 0L,
                    "totalScore" to 0L,
                    "crownsWon" to 0L,
                    "matchesPlayed" to 0L,
                    "eliminations" to 0L,
                    "achievements" to emptyList<String>(),
                    "blockedUserIds" to emptyList<String>(),
                    "allowFriendRequests" to true,
                    "allowVoiceFromFriends" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userRef.set(privatePayload).await()
            } else {
                userRef.update(
                    mapOf("updatedAt" to FieldValue.serverTimestamp())
                ).await()
            }

            val existingPub = pubRef.get().await()
            if (!existingPub.exists()) {
                val pubPayload = mapOf(
                    "userId" to userId,
                    "playerCode" to code,
                    "username" to cleanName,
                    "usernameLower" to cleanName.lowercase(Locale.US),
                    "avatarUrl" to cleanAvatar,
                    "selectedSkinId" to "golden_royal",
                    "selectedArenaId" to "royal_palace",
                    "bestScore" to 0L,
                    "totalScore" to 0L,
                    "crownsWon" to 0L,
                    "matchesPlayed" to 0L,
                    "eliminations" to 0L,
                    "online" to true,
                    "voiceAvailable" to true,
                    "rankTitle" to "Royal Initiate",
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                pubRef.set(pubPayload).await()
            } else {
                pubRef.update(
                    mapOf(
                        "online" to true,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$userId")
            Result.failure(e)
        }
    }

    fun observePrivateUser(userId: String): Flow<PrivateUser?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { it.toObject(PrivateUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { err ->
                val fe = extractFirestoreError(err) ?: throw err
                if (auth.currentUser?.uid == userId) handleFirestoreError(fe, OperationType.GET, "users/$userId")
                throw err
            }

    fun observeFriendships(userId: String): Flow<List<Friendship>> =
        db.collection("friendships")
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { snap -> snap.toObjects(Friendship::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { err ->
                val fe = extractFirestoreError(err) ?: throw err
                if (auth.currentUser?.uid == userId) handleFirestoreError(fe, OperationType.LIST, "friendships")
                throw err
            }

    fun observePublicProfiles(): Flow<List<PublicProfile>> =
        db.collection("public_profiles")
            .orderBy("bestScore", Query.Direction.DESCENDING)
            .limit(60)
            .snapshots()
            .map { snap -> snap.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { err ->
                val fe = extractFirestoreError(err) ?: throw err
                if (auth.currentUser != null) handleFirestoreError(fe, OperationType.LIST, "public_profiles")
                throw err
            }

    fun observeNotifications(userId: String): Flow<List<RoyalNotification>> =
        db.collection("users").document(userId).collection("notifications")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .snapshots()
            .map { snap -> snap.toObjects(RoyalNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { err ->
                val fe = extractFirestoreError(err) ?: throw err
                if (auth.currentUser?.uid == userId) handleFirestoreError(fe, OperationType.LIST, "users/$userId/notifications")
                throw err
            }

    fun observeRecentPlayers(userId: String): Flow<List<RecentPlayer>> =
        db.collection("users").document(userId).collection("recent_players")
            .orderBy("playedAt", Query.Direction.DESCENDING)
            .limit(30)
            .snapshots()
            .map { snap -> snap.toObjects(RecentPlayer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { err ->
                val fe = extractFirestoreError(err) ?: throw err
                if (auth.currentUser?.uid == userId) handleFirestoreError(fe, OperationType.LIST, "users/$userId/recent_players")
                throw err
            }

    fun observeMatchHistory(userId: String): Flow<List<MatchRecord>> =
        db.collection("users").document(userId).collection("match_history")
            .orderBy("playedAt", Query.Direction.DESCENDING)
            .limit(30)
            .snapshots()
            .map { snap -> snap.toObjects(MatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { err ->
                val fe = extractFirestoreError(err) ?: throw err
                if (auth.currentUser?.uid == userId) handleFirestoreError(fe, OperationType.LIST, "users/$userId/match_history")
                throw err
            }

    suspend fun searchPlayers(query: String): Result<List<PublicProfile>> = try {
        requireUserId()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return Result.success(emptyList())
        val snap = db.collection("public_profiles").limit(60).get().await()
        val lower = trimmed.lowercase(Locale.US)
        val matches = snap.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .filter {
                it.usernameLower.contains(lower) || it.playerCode.lowercase(Locale.US).contains(lower)
            }
        Result.success(matches)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "public_profiles")
        Result.failure(e)
    }

    suspend fun updateSkin(userId: String, skinId: String): Result<Unit> = try {
        check(requireUserId() == userId)
        db.collection("users").document(userId).update(
            mapOf("selectedSkinId" to skinId, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        db.collection("public_profiles").document(userId).update(
            mapOf("selectedSkinId" to skinId, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
        Result.failure(e)
    }

    suspend fun updateUsername(userId: String, newName: String): Result<Unit> = try {
        check(requireUserId() == userId)
        val clean = newName.trim().take(32)
        require(clean.length >= 2) { "Username must be at least 2 characters." }
        db.collection("users").document(userId).update(
            mapOf("username" to clean, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        db.collection("public_profiles").document(userId).update(
            mapOf(
                "username" to clean,
                "usernameLower" to clean.lowercase(Locale.US),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
        Result.failure(e)
    }

    suspend fun updatePreferredArena(userId: String, arenaId: String): Result<Unit> = try {
        check(requireUserId() == userId)
        db.collection("users").document(userId).update(
            mapOf("selectedArenaId" to arenaId, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        db.collection("public_profiles").document(userId).update(
            mapOf("selectedArenaId" to arenaId, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
        Result.failure(e)
    }

    suspend fun updatePrivacy(userId: String, allowFriendRequests: Boolean, allowVoice: Boolean): Result<Unit> = try {
        check(requireUserId() == userId)
        db.collection("users").document(userId).update(
            mapOf(
                "allowFriendRequests" to allowFriendRequests,
                "allowVoiceFromFriends" to allowVoice,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        db.collection("public_profiles").document(userId).update(
            mapOf("voiceAvailable" to allowVoice, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
        Result.failure(e)
    }

    suspend fun setPresence(userId: String, online: Boolean, arenaId: String? = null): Result<Unit> = try {
        if (auth.currentUser?.uid != userId) return Result.success(Unit)
        val map = mutableMapOf<String, Any>(
            "online" to online,
            "lastSeenAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (arenaId != null) map["currentArenaId"] = arenaId
        db.collection("public_profiles").document(userId).update(map).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "public_profiles/$userId")
        Result.failure(e)
    }

    suspend fun recordMatchResult(
        user: PrivateUser,
        worldId: String,
        score: Long,
        peakRank: Long,
        eliminations: Long,
        heldCrown: Boolean,
        durationSec: Long
    ): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == user.userId)
        val matchRef = db.collection("users").document(uid).collection("match_history").document()
        matchRef.set(
            mapOf(
                "worldId" to worldId,
                "score" to score.coerceAtLeast(0L),
                "peakRank" to peakRank.coerceIn(1L, 1000L),
                "eliminations" to eliminations.coerceAtLeast(0L),
                "heldCrown" to heldCrown,
                "durationSec" to durationSec.coerceIn(0L, 86400L),
                "playedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        val newBest = maxOf(user.bestScore, score)
        val newTotal = user.totalScore + score
        val newCrowns = user.crownsWon + if (heldCrown) 1L else 0L
        val newMatches = user.matchesPlayed + 1L
        val newElims = user.eliminations + eliminations
        val rankTitle = computeRankTitle(newBest, newCrowns)
        val updatedUser = user.copy(
            bestScore = newBest,
            totalScore = newTotal,
            crownsWon = newCrowns,
            matchesPlayed = newMatches,
            eliminations = newElims
        )
        val unlocked = ROYAL_ACHIEVEMENTS.filter { it.unlocked(updatedUser) }.map { it.id }.take(40)

        db.collection("users").document(uid).update(
            mapOf(
                "bestScore" to newBest,
                "totalScore" to newTotal,
                "crownsWon" to newCrowns,
                "matchesPlayed" to newMatches,
                "eliminations" to newElims,
                "achievements" to unlocked,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        db.collection("public_profiles").document(uid).update(
            mapOf(
                "bestScore" to newBest,
                "totalScore" to newTotal,
                "crownsWon" to newCrowns,
                "matchesPlayed" to newMatches,
                "eliminations" to newElims,
                "rankTitle" to rankTitle,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/${user.userId}/match_history")
        Result.failure(e)
    }

    suspend fun saveRecentPlayer(userId: String, player: ArenaPlayer, arenaId: String): Result<Unit> = try {
        check(requireUserId() == userId)
        if (player.userId == userId) return Result.success(Unit)
        val payload = mapOf(
            "otherUserId" to player.userId,
            "username" to player.username.take(32),
            "playerCode" to player.playerCode.take(20),
            "avatarUrl" to player.avatarUrl?.take(500),
            "skinId" to player.skinId,
            "arenaId" to arenaId.take(64),
            "lastScore" to player.score.coerceAtLeast(0L),
            "playedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        db.collection("users").document(userId)
            .collection("recent_players").document(player.userId)
            .set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$userId/recent_players")
        Result.failure(e)
    }

    suspend fun sendFriendRequest(senderName: String, targetUserId: String): Result<Unit> = try {
        val uid = requireUserId()
        require(targetUserId != uid) { "Cannot add yourself." }
        val fid = friendshipDocId(uid, targetUserId)
        val members = listOf(uid, targetUserId).sorted()
        db.collection("friendships").document(fid).set(
            mapOf(
                "memberUids" to members,
                "requesterId" to uid,
                "recipientId" to targetUserId,
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        sendNotification(targetUserId, uid, senderName, "FRIEND_REQUEST", "sent you a royal friend request")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "friendships")
        Result.failure(e)
    }

    suspend fun acceptFriendRequest(friendship: Friendship, acceptorName: String): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("friendships").document(friendship.id).update(
            mapOf("status" to "ACCEPTED", "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        sendNotification(friendship.requesterId, uid, acceptorName, "FRIEND_ACCEPTED", "accepted your royal friend request")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "friendships/${friendship.id}")
        Result.failure(e)
    }

    suspend fun removeFriendship(friendshipId: String): Result<Unit> = try {
        requireUserId()
        db.collection("friendships").document(friendshipId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "friendships/$friendshipId")
        Result.failure(e)
    }

    suspend fun sendNotification(
        recipientId: String,
        senderId: String,
        senderName: String,
        type: String,
        message: String,
        arenaId: String? = null,
        sessionId: String? = null
    ): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == senderId)
        val payload = mapOf(
            "recipientId" to recipientId,
            "senderId" to senderId,
            "senderName" to senderName.take(32).ifBlank { "Royal Player" },
            "type" to type,
            "message" to message.take(240),
            "arenaId" to arenaId?.take(64),
            "sessionId" to sessionId?.take(128),
            "read" to false,
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        db.collection("users").document(recipientId).collection("notifications").document().set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/$recipientId/notifications")
        Result.failure(e)
    }

    suspend fun markNotificationRead(userId: String, notificationId: String): Result<Unit> = try {
        check(requireUserId() == userId)
        db.collection("users").document(userId).collection("notifications").document(notificationId)
            .update(mapOf("read" to true)).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId/notifications/$notificationId")
        Result.failure(e)
    }

    suspend fun blockUser(user: PrivateUser, targetUserId: String): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == user.userId)
        val updated = (user.blockedUserIds + targetUserId).distinct().take(100)
        db.collection("users").document(uid).update(
            mapOf("blockedUserIds" to updated, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        val fid = friendshipDocId(uid, targetUserId)
        try {
            db.collection("friendships").document(fid).delete().await()
        } catch (_: Exception) {
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/${user.userId}")
        Result.failure(e)
    }

    suspend fun unblockUser(user: PrivateUser, targetUserId: String): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == user.userId)
        val updated = user.blockedUserIds.filterNot { it == targetUserId }
        db.collection("users").document(uid).update(
            mapOf("blockedUserIds" to updated, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/${user.userId}")
        Result.failure(e)
    }

    suspend fun reportPlayer(reportedUserId: String, reason: String, details: String): Result<Unit> = try {
        val uid = requireUserId()
        require(reportedUserId != uid)
        val payload = mapOf(
            "reporterId" to uid,
            "reportedUserId" to reportedUserId,
            "reason" to reason,
            "details" to details.trim().take(500).ifEmpty { null },
            "status" to "OPEN",
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        db.collection("reports").document().set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "reports")
        Result.failure(e)
    }

    /**
     * Permanently deletes all owner-scoped cloud data for account deletion compliance:
     * notifications, recent_players, match_history, friendships, voice_sessions/candidates,
     * active arena presence, public_profiles/{uid}, and users/{uid}.
     */
    suspend fun deleteAllUserData(userId: String): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }

        val subcollections = listOf("notifications", "recent_players", "match_history")
        for (sub in subcollections) {
            val snap = db.collection("users").document(uid).collection(sub).get().await()
            for (doc in snap.documents) {
                doc.reference.delete().await()
            }
        }

        val friendships = db.collection("friendships")
            .whereArrayContains("memberUids", uid)
            .get()
            .await()
        for (doc in friendships.documents) {
            doc.reference.delete().await()
        }

        val sessions = db.collection("voice_sessions")
            .whereArrayContains("memberUids", uid)
            .get()
            .await()
        for (doc in sessions.documents) {
            val candidates = doc.reference.collection("candidates")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            for (cand in candidates.documents) {
                cand.reference.delete().await()
            }
            doc.reference.delete().await()
        }

        for (world in ROYAL_WORLDS) {
            try {
                db.collection("arenas").document(world.id)
                    .collection("players").document(uid)
                    .delete()
                    .await()
            } catch (_: Exception) {
            }
        }

        try {
            db.collection("public_profiles").document(uid).delete().await()
        } catch (_: Exception) {
        }
        db.collection("users").document(uid).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/$userId")
        Result.failure(e)
    }
}
