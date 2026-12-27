package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ArenaRepository(private val db: FirebaseFirestore) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Google Sign-In required.")

    suspend fun ensureArenaRoom(world: RoyalWorldSpec): Result<Unit> = try {
        requireUserId()
        val ref = db.collection("arenas").document(world.id)
        if (!ref.get().await().exists()) {
            ref.set(
                mapOf(
                    "worldId" to world.id,
                    "title" to world.name,
                    "crownScore" to 0L,
                    "status" to "ACTIVE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "arenas/${world.id}")
        Result.failure(e)
    }

    fun observeActiveArenas(): Flow<List<ArenaRoom>> =
        db.collection("arenas")
            .whereEqualTo("status", "ACTIVE")
            .snapshots()
            .map { snap -> snap.toObjects(ArenaRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { err ->
                val fe = extractFirestoreError(err) ?: throw err
                if (auth.currentUser != null) handleFirestoreError(fe, OperationType.LIST, "arenas")
                throw err
            }

    /**
     * Streams ONLY genuinely connected players with fresh online heartbeat (<= 60s old).
     * Never injects artificial bots or fabricated online counts.
     */
    fun observeLiveArenaPlayers(arenaId: String): Flow<List<ArenaPlayer>> =
        db.collection("arenas").document(arenaId).collection("players")
            .whereEqualTo("online", true)
            .snapshots()
            .map { snap ->
                val cutoffMs = System.currentTimeMillis() - 60_000L
                snap.toObjects(ArenaPlayer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { p ->
                        val hb = p.lastHeartbeatAt?.toDate()?.time ?: System.currentTimeMillis()
                        p.online && hb >= cutoffMs
                    }
                    .sortedByDescending { it.score }
            }
            .catch { err ->
                val fe = extractFirestoreError(err) ?: throw err
                if (auth.currentUser != null) handleFirestoreError(fe, OperationType.LIST, "arenas/$arenaId/players")
                throw err
            }

    suspend fun joinArena(
        arenaId: String,
        user: PrivateUser,
        posX: Float,
        posZ: Float,
        heading: Float,
        voiceReady: Boolean
    ): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == user.userId)
        val payload = mapOf(
            "userId" to uid,
            "playerCode" to user.playerCode.take(20),
            "username" to user.username.take(32),
            "avatarUrl" to user.avatarUrl?.take(500),
            "skinId" to user.selectedSkinId,
            "score" to 0L,
            "length" to 12L,
            "posX" to posX.toDouble().coerceIn(-200.0, 200.0),
            "posZ" to posZ.toDouble().coerceIn(-200.0, 200.0),
            "heading" to heading.toDouble(),
            "alive" to true,
            "voiceReady" to voiceReady,
            "crown" to false,
            "online" to true,
            "lastHeartbeatAt" to FieldValue.serverTimestamp(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        db.collection("arenas").document(arenaId).collection("players").document(uid)
            .set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "arenas/$arenaId/players")
        Result.failure(e)
    }

    suspend fun syncPlayerState(
        arenaId: String,
        userId: String,
        skinId: String,
        score: Long,
        length: Int,
        posX: Float,
        posZ: Float,
        heading: Float,
        alive: Boolean,
        crown: Boolean,
        voiceReady: Boolean
    ): Result<Unit> = try {
        val uid = requireUserId()
        if (uid != userId) return Result.success(Unit)
        db.collection("arenas").document(arenaId).collection("players").document(uid).update(
            mapOf(
                "skinId" to skinId,
                "score" to score.coerceIn(0L, 100_000_000L),
                "length" to length.coerceIn(1, 500).toLong(),
                "posX" to posX.toDouble().coerceIn(-200.0, 200.0),
                "posZ" to posZ.toDouble().coerceIn(-200.0, 200.0),
                "heading" to heading.toDouble().coerceIn(-99.0, 99.0),
                "alive" to alive,
                "crown" to crown,
                "voiceReady" to voiceReady,
                "online" to true,
                "lastHeartbeatAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "arenas/$arenaId/players/$userId")
        Result.failure(e)
    }

    suspend fun updateCrownOwnership(
        arenaId: String,
        holderId: String?,
        holderName: String?,
        score: Long
    ): Result<Unit> = try {
        requireUserId()
        val payload = mapOf(
            "crownHolderId" to holderId,
            "crownHolderName" to holderName?.take(32),
            "crownScore" to score.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        db.collection("arenas").document(arenaId).update(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "arenas/$arenaId")
        Result.failure(e)
    }

    suspend fun leaveArena(arenaId: String, userId: String): Result<Unit> = try {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (uid != userId) return Result.success(Unit)
        db.collection("arenas").document(arenaId).collection("players").document(uid).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "arenas/$arenaId/players/$userId")
        Result.failure(e)
    }
}
