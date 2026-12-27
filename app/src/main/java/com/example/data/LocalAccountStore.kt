package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private val Context.accountsDataStore by preferencesDataStore(name = "dg_snake_local_accounts")

data class LocalAccount(
    val uid: String,
    val playerCode: String,
    val fullName: String,
    val username: String,
    val passwordHash: String,
    val saltBase64: String,
    val avatarPath: String? = null,
    val selectedSkinId: String = "golden_royal",
    val selectedArenaId: String = "royal_palace",
    val bestScore: Long = 0L,
    val totalScore: Long = 0L,
    val crownsWon: Long = 0L,
    val matchesPlayed: Long = 0L,
    val eliminations: Long = 0L,
    val matchHistory: List<LocalMatchEntry> = emptyList()
) {
    fun toPrivateUser(): PrivateUser = PrivateUser(
        id = uid,
        userId = uid,
        playerCode = playerCode,
        username = fullName.ifBlank { username },
        avatarUrl = avatarPath,
        selectedSkinId = selectedSkinId,
        selectedArenaId = selectedArenaId,
        bestScore = bestScore,
        totalScore = totalScore,
        crownsWon = crownsWon,
        matchesPlayed = matchesPlayed,
        eliminations = eliminations
    )

    fun toPublicProfile(): PublicProfile = PublicProfile(
        id = uid,
        userId = uid,
        playerCode = playerCode,
        username = "${fullName.ifBlank { username }} (@$username)",
        usernameLower = username.lowercase(Locale.US),
        avatarUrl = avatarPath,
        selectedSkinId = selectedSkinId,
        selectedArenaId = selectedArenaId,
        bestScore = bestScore,
        totalScore = totalScore,
        crownsWon = crownsWon,
        matchesPlayed = matchesPlayed,
        eliminations = eliminations,
        online = true,
        voiceAvailable = false,
        rankTitle = computeRankTitle(bestScore, crownsWon)
    )
}

data class LocalMatchEntry(
    val id: String,
    val worldId: String,
    val score: Long,
    val peakRank: Long,
    val eliminations: Long,
    val heldCrown: Boolean,
    val durationSec: Long,
    val playedAtMs: Long
) {
    fun toMatchRecord(): MatchRecord = MatchRecord(
        id = id,
        worldId = worldId,
        score = score,
        peakRank = peakRank,
        eliminations = eliminations,
        heldCrown = heldCrown,
        durationSec = durationSec
    )
}

/**
 * Persistent local account & leaderboard store using PBKDF2WithHmacSHA256 salted
 * password hashing. Allows full Sign Up / Sign In using only Name, Username,
 * Password, and optional Profile Photo — NO email or Gmail required!
 */
class LocalAccountStore(private val context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val ACCOUNTS_JSON = stringPreferencesKey("accounts_json")
        val ACTIVE_UID = stringPreferencesKey("active_uid")
    }

    val accountsFlow: Flow<List<LocalAccount>> = appContext.accountsDataStore.data.map { prefs ->
        decodeAccounts(prefs[Keys.ACCOUNTS_JSON])
    }

    val activeAccountFlow: Flow<LocalAccount?> = appContext.accountsDataStore.data.map { prefs ->
        val uid = prefs[Keys.ACTIVE_UID] ?: return@map null
        decodeAccounts(prefs[Keys.ACCOUNTS_JSON]).firstOrNull { it.uid == uid }
    }

    suspend fun copyAvatarToInternal(uri: Uri, username: String): String? = withContext(Dispatchers.IO) {
        try {
            val dir = File(appContext.filesDir, "avatars").apply { mkdirs() }
            val safeName = username.filter { it.isLetterOrDigit() || it == '_' }.ifBlank { "player" }
            val outFile = File(dir, "avatar_${safeName}_${System.currentTimeMillis()}.jpg")
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext null
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    suspend fun signUp(
        fullName: String,
        usernameRaw: String,
        password: String,
        avatarUri: Uri?
    ): Result<LocalAccount> = withContext(Dispatchers.IO) {
        val cleanName = fullName.trim().take(32)
        val cleanUser = usernameRaw.trim().lowercase(Locale.US).filter { it.isLetterOrDigit() || it == '_' || it == '.' }
        if (cleanName.length < 2) return@withContext Result.failure(IllegalArgumentException("Name must be at least 2 characters."))
        if (cleanUser.length < 3 || cleanUser.length > 24) return@withContext Result.failure(IllegalArgumentException("Username must be 3–24 letters/numbers."))
        if (password.length < 4) return@withContext Result.failure(IllegalArgumentException("Password must be at least 4 characters."))

        val existing = accountsFlow.first()
        if (existing.any { it.username.equals(cleanUser, ignoreCase = true) }) {
            return@withContext Result.failure(IllegalArgumentException("Username @$cleanUser is already taken. Please Sign In."))
        }

        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hash = hashPassword(password, salt)
        val avatarPath = avatarUri?.let { copyAvatarToInternal(it, cleanUser) }
        val uid = "local_${cleanUser}_${System.currentTimeMillis().toString(36)}"
        val codeSuffix = (cleanUser.hashCode() and 0xFFFFFF).toString(16).uppercase(Locale.US).padStart(6, '0').take(6)

        val account = LocalAccount(
            uid = uid,
            playerCode = "DG-$codeSuffix",
            fullName = cleanName,
            username = cleanUser,
            passwordHash = hash,
            saltBase64 = saltB64,
            avatarPath = avatarPath
        )

        val updated = existing + account
        appContext.accountsDataStore.edit { prefs ->
            prefs[Keys.ACCOUNTS_JSON] = encodeAccounts(updated)
            prefs[Keys.ACTIVE_UID] = account.uid
        }
        Result.success(account)
    }

    suspend fun signIn(usernameRaw: String, password: String): Result<LocalAccount> = withContext(Dispatchers.IO) {
        val cleanUser = usernameRaw.trim().lowercase(Locale.US).removePrefix("@")
        if (cleanUser.isBlank() || password.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter your username and password."))
        }
        val accounts = accountsFlow.first()
        val match = accounts.firstOrNull { it.username.equals(cleanUser, ignoreCase = true) }
            ?: return@withContext Result.failure(IllegalArgumentException("Account @$cleanUser not found. Please Sign Up first."))
        val salt = Base64.decode(match.saltBase64, Base64.NO_WRAP)
        val candidateHash = hashPassword(password, salt)
        if (candidateHash != match.passwordHash) {
            return@withContext Result.failure(IllegalArgumentException("Incorrect password for @$cleanUser."))
        }
        appContext.accountsDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_UID] = match.uid
        }
        Result.success(match)
    }

    suspend fun signOut() {
        appContext.accountsDataStore.edit { prefs ->
            prefs.remove(Keys.ACTIVE_UID)
        }
    }

    suspend fun deleteAccount(uid: String) = withContext(Dispatchers.IO) {
        val current = accountsFlow.first()
        val target = current.firstOrNull { it.uid == uid }
        target?.avatarPath?.let { path ->
            try {
                File(path).takeIf { it.exists() }?.delete()
            } catch (_: Exception) {
            }
        }
        val remaining = current.filterNot { it.uid == uid }
        appContext.accountsDataStore.edit { prefs ->
            prefs[Keys.ACCOUNTS_JSON] = encodeAccounts(remaining)
            if (prefs[Keys.ACTIVE_UID] == uid) {
                prefs.remove(Keys.ACTIVE_UID)
            }
        }
    }

    suspend fun updateSkin(uid: String, skinId: String) {
        mutateAccount(uid) { it.copy(selectedSkinId = skinId) }
    }

    suspend fun updateArena(uid: String, arenaId: String) {
        mutateAccount(uid) { it.copy(selectedArenaId = arenaId) }
    }

    suspend fun updateName(uid: String, newName: String) {
        val clean = newName.trim().take(32)
        if (clean.length < 2) return
        mutateAccount(uid) { it.copy(fullName = clean) }
    }

    suspend fun updateAvatar(uid: String, uri: Uri) {
        val acc = accountsFlow.first().firstOrNull { it.uid == uid } ?: return
        val path = copyAvatarToInternal(uri, acc.username) ?: return
        mutateAccount(uid) { it.copy(avatarPath = path) }
    }

    suspend fun recordMatch(
        uid: String,
        worldId: String,
        score: Long,
        peakRank: Long,
        eliminations: Long,
        heldCrown: Boolean,
        durationSec: Long
    ) {
        mutateAccount(uid) { acc ->
            val entry = LocalMatchEntry(
                id = "m_${System.currentTimeMillis()}",
                worldId = worldId,
                score = score.coerceAtLeast(0L),
                peakRank = peakRank.coerceAtLeast(1L),
                eliminations = eliminations.coerceAtLeast(0L),
                heldCrown = heldCrown,
                durationSec = durationSec.coerceAtLeast(0L),
                playedAtMs = System.currentTimeMillis()
            )
            acc.copy(
                bestScore = maxOf(acc.bestScore, score),
                totalScore = acc.totalScore + score,
                crownsWon = acc.crownsWon + if (heldCrown) 1L else 0L,
                matchesPlayed = acc.matchesPlayed + 1L,
                eliminations = acc.eliminations + eliminations,
                matchHistory = (listOf(entry) + acc.matchHistory).take(40)
            )
        }
    }

    private suspend fun mutateAccount(uid: String, transform: (LocalAccount) -> LocalAccount) {
        appContext.accountsDataStore.edit { prefs ->
            val list = decodeAccounts(prefs[Keys.ACCOUNTS_JSON]).toMutableList()
            val idx = list.indexOfFirst { it.uid == uid }
            if (idx >= 0) {
                list[idx] = transform(list[idx])
                prefs[Keys.ACCOUNTS_JSON] = encodeAccounts(list)
            }
        }
    }

    private fun hashPassword(password: String, salt: ByteArray): String {
        val spec = PBEKeySpec(password.toCharArray(), salt, 60_000, 256)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return Base64.encodeToString(key, Base64.NO_WRAP)
    }

    private fun encodeAccounts(accounts: List<LocalAccount>): String {
        val arr = JSONArray()
        for (a in accounts) {
            val historyArr = JSONArray()
            for (m in a.matchHistory) {
                historyArr.put(
                    JSONObject().apply {
                        put("id", m.id)
                        put("worldId", m.worldId)
                        put("score", m.score)
                        put("peakRank", m.peakRank)
                        put("eliminations", m.eliminations)
                        put("heldCrown", m.heldCrown)
                        put("durationSec", m.durationSec)
                        put("playedAtMs", m.playedAtMs)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("uid", a.uid)
                    put("playerCode", a.playerCode)
                    put("fullName", a.fullName)
                    put("username", a.username)
                    put("passwordHash", a.passwordHash)
                    put("saltBase64", a.saltBase64)
                    put("avatarPath", a.avatarPath ?: "")
                    put("selectedSkinId", a.selectedSkinId)
                    put("selectedArenaId", a.selectedArenaId)
                    put("bestScore", a.bestScore)
                    put("totalScore", a.totalScore)
                    put("crownsWon", a.crownsWon)
                    put("matchesPlayed", a.matchesPlayed)
                    put("eliminations", a.eliminations)
                    put("matchHistory", historyArr)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeAccounts(raw: String?): List<LocalAccount> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<LocalAccount>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val hist = ArrayList<LocalMatchEntry>()
                val hArr = o.optJSONArray("matchHistory")
                if (hArr != null) {
                    for (j in 0 until hArr.length()) {
                        val m = hArr.getJSONObject(j)
                        hist.add(
                            LocalMatchEntry(
                                id = m.optString("id"),
                                worldId = m.optString("worldId", "royal_palace"),
                                score = m.optLong("score", 0L),
                                peakRank = m.optLong("peakRank", 1L),
                                eliminations = m.optLong("eliminations", 0L),
                                heldCrown = m.optBoolean("heldCrown", false),
                                durationSec = m.optLong("durationSec", 0L),
                                playedAtMs = m.optLong("playedAtMs", 0L)
                            )
                        )
                    }
                }
                val avatarRaw = o.optString("avatarPath", "").ifBlank { null }
                out.add(
                    LocalAccount(
                        uid = o.getString("uid"),
                        playerCode = o.optString("playerCode", "DG-000001"),
                        fullName = o.optString("fullName", "Royal Player"),
                        username = o.getString("username"),
                        passwordHash = o.getString("passwordHash"),
                        saltBase64 = o.getString("saltBase64"),
                        avatarPath = avatarRaw,
                        selectedSkinId = o.optString("selectedSkinId", "golden_royal"),
                        selectedArenaId = o.optString("selectedArenaId", "royal_palace"),
                        bestScore = o.optLong("bestScore", 0L),
                        totalScore = o.optLong("totalScore", 0L),
                        crownsWon = o.optLong("crownsWon", 0L),
                        matchesPlayed = o.optLong("matchesPlayed", 0L),
                        eliminations = o.optLong("eliminations", 0L),
                        matchHistory = hist
                    )
                )
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }
}
