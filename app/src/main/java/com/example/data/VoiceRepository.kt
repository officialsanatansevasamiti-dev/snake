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

class VoiceRepository(private val db: FirebaseFirestore) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Google Sign-In required.")

    fun observeVoiceSessions(userId: String): Flow<List<VoiceSession>> =
        db.collection("voice_sessions")
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(VoiceSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.status != "ENDED" }
            }
            .catch { err ->
                val fe = extractFirestoreError(err) ?: throw err
                if (auth.currentUser?.uid == userId) handleFirestoreError(fe, OperationType.LIST, "voice_sessions")
                throw err
            }

    fun observeIceCandidates(sessionId: String, userId: String): Flow<List<IceCandidateDoc>> =
        db.collection("voice_sessions").document(sessionId)
            .collection("candidates")
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { snap -> snap.toObjects(IceCandidateDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { err ->
                val fe = extractFirestoreError(err) ?: throw err
                if (auth.currentUser?.uid == userId) handleFirestoreError(fe, OperationType.LIST, "voice_sessions/$sessionId/candidates")
                throw err
            }

    suspend fun createVoiceSession(
        memberUids: List<String>,
        roomType: String,
        roomTitle: String,
        arenaId: String? = null
    ): Result<String> = try {
        val uid = requireUserId()
        val unique = (memberUids + uid).distinct().take(6)
        require(unique.size >= 2) { "At least two players are required for a voice session." }
        val ref = db.collection("voice_sessions").document()
        val payload = mapOf(
            "memberUids" to unique,
            "hostId" to uid,
            "roomType" to roomType,
            "roomTitle" to roomTitle.take(60).ifBlank { "Royal Voice" },
            "status" to "RINGING",
            "acceptedUids" to listOf(uid),
            "mutedUids" to emptyList<String>(),
            "arenaId" to arenaId?.take(64),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        ref.set(payload).await()
        Result.success(ref.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "voice_sessions")
        Result.failure(e)
    }

    suspend fun acceptVoiceSession(session: VoiceSession): Result<Unit> = try {
        val uid = requireUserId()
        val updatedAccepted = (session.acceptedUids + uid).distinct().take(6)
        db.collection("voice_sessions").document(session.id).update(
            mapOf(
                "status" to "ACTIVE",
                "acceptedUids" to updatedAccepted,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "voice_sessions/${session.id}")
        Result.failure(e)
    }

    suspend fun toggleMuteFlag(session: VoiceSession, targetUid: String, muted: Boolean): Result<Unit> = try {
        requireUserId()
        val updatedMuted = if (muted) {
            (session.mutedUids + targetUid).distinct().take(6)
        } else {
            session.mutedUids.filterNot { it == targetUid }
        }
        db.collection("voice_sessions").document(session.id).update(
            mapOf(
                "mutedUids" to updatedMuted,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "voice_sessions/${session.id}")
        Result.failure(e)
    }

    suspend fun publishSdp(sessionId: String, isOffer: Boolean, sdp: String): Result<Unit> = try {
        requireUserId()
        val key = if (isOffer) "sdpOffer" else "sdpAnswer"
        db.collection("voice_sessions").document(sessionId).update(
            mapOf(key to sdp.take(12000), "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "voice_sessions/$sessionId")
        Result.failure(e)
    }

    suspend fun publishIceCandidate(
        session: VoiceSession,
        candidate: String,
        sdpMid: String?,
        sdpMLineIndex: Int
    ): Result<Unit> = try {
        val uid = requireUserId()
        val payload = mapOf(
            "memberUids" to session.memberUids,
            "senderId" to uid,
            "candidate" to candidate.take(1024),
            "sdpMid" to sdpMid?.take(64),
            "sdpMLineIndex" to sdpMLineIndex.coerceIn(0, 16).toLong(),
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        db.collection("voice_sessions").document(session.id)
            .collection("candidates").document()
            .set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "voice_sessions/${session.id}/candidates")
        Result.failure(e)
    }

    suspend fun endVoiceSession(sessionId: String): Result<Unit> = try {
        requireUserId()
        db.collection("voice_sessions").document(sessionId).update(
            mapOf(
                "status" to "ENDED",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "voice_sessions/$sessionId")
        Result.failure(e)
    }
}
