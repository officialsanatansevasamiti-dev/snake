package com.example.data

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

// --- Firestore Domain Models (no `id` field in writes, no `is`-prefixed Booleans, all defaults!) ---

@Keep
@IgnoreExtraProperties
data class PrivateUser(
    @DocumentId val id: String = "",
    val userId: String = "",
    val playerCode: String = "",
    val username: String = "Royal Player",
    val avatarUrl: String? = null,
    val selectedSkinId: String = "golden_royal",
    val selectedArenaId: String = "royal_palace",
    val bestScore: Long = 0L,
    val totalScore: Long = 0L,
    val crownsWon: Long = 0L,
    val matchesPlayed: Long = 0L,
    val eliminations: Long = 0L,
    val achievements: List<String> = emptyList(),
    val blockedUserIds: List<String> = emptyList(),
    val allowFriendRequests: Boolean = true,
    val allowVoiceFromFriends: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val playerCode: String = "",
    val username: String = "Royal Player",
    val usernameLower: String = "royal player",
    val avatarUrl: String? = null,
    val selectedSkinId: String = "golden_royal",
    val selectedArenaId: String = "royal_palace",
    val bestScore: Long = 0L,
    val totalScore: Long = 0L,
    val crownsWon: Long = 0L,
    val matchesPlayed: Long = 0L,
    val eliminations: Long = 0L,
    val online: Boolean = false,
    val voiceAvailable: Boolean = true,
    val currentArenaId: String? = null,
    val rankTitle: String = "Royal Initiate",
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Friendship(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val requesterId: String = "",
    val recipientId: String = "",
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ArenaRoom(
    @DocumentId val id: String = "",
    val worldId: String = "royal_palace",
    val title: String = "Royal Golden Palace",
    val crownHolderId: String? = null,
    val crownHolderName: String? = null,
    val crownScore: Long = 0L,
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ArenaPlayer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val playerCode: String = "",
    val username: String = "Royal Player",
    val avatarUrl: String? = null,
    val skinId: String = "golden_royal",
    val score: Long = 0L,
    val length: Long = 8L,
    val posX: Double = 0.0,
    val posZ: Double = 0.0,
    val heading: Double = 0.0,
    val alive: Boolean = true,
    val voiceReady: Boolean = false,
    val crown: Boolean = false,
    val online: Boolean = true,
    @ServerTimestamp val lastHeartbeatAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VoiceSession(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val hostId: String = "",
    val roomType: String = "PRIVATE",
    val roomTitle: String = "Royal Voice",
    val status: String = "RINGING",
    val acceptedUids: List<String> = emptyList(),
    val mutedUids: List<String> = emptyList(),
    val sdpOffer: String? = null,
    val sdpAnswer: String? = null,
    val arenaId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class IceCandidateDoc(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val senderId: String = "",
    val candidate: String = "",
    val sdpMid: String? = null,
    val sdpMLineIndex: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoyalNotification(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val type: String = "REACTION",
    val message: String = "",
    val arenaId: String? = null,
    val sessionId: String? = null,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RecentPlayer(
    @DocumentId val id: String = "",
    val otherUserId: String = "",
    val username: String = "",
    val playerCode: String = "",
    val avatarUrl: String? = null,
    val skinId: String = "golden_royal",
    val arenaId: String = "royal_palace",
    val lastScore: Long = 0L,
    @ServerTimestamp val playedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchRecord(
    @DocumentId val id: String = "",
    val worldId: String = "royal_palace",
    val score: Long = 0L,
    val peakRank: Long = 1L,
    val eliminations: Long = 0L,
    val heldCrown: Boolean = false,
    val durationSec: Long = 0L,
    @ServerTimestamp val playedAt: Timestamp? = null
)

// --- Graphics & Audio Enums ---

enum class GraphicsQuality(val label: String, val segmentDetail: Int, val particleCount: Int, val shadowQuality: Float) {
    LOW("Battery Saver", 10, 40, 0.5f),
    MEDIUM("Balanced", 14, 80, 0.75f),
    HIGH("Royal HD", 18, 130, 1.0f),
    ULTRA("Ultra 3D", 22, 190, 1.0f)
}

enum class MusicTrack(val title: String) {
    MAIN_MENU("Crown of Dawn"),
    ARENA("Sovereign Trial"),
    VICTORY("Triumph of Kings"),
    ELIMINATION("Fallen Banner"),
    SPECIAL_EVENT("Festival of Embers")
}

// --- 12 Premium 3D Snake Skins ---

data class SnakeSkinSpec(
    val id: String,
    val name: String,
    val subtitle: String,
    val rarity: String,
    val primaryRgb: FloatArray,
    val secondaryRgb: FloatArray,
    val bellyRgb: FloatArray,
    val glowRgb: FloatArray,
    val metallic: Float,
    val pulseSpeed: Float,
    val rainbow: Boolean = false,
    val scalePattern: Int = 0
)

val ROYAL_SNAKE_SKINS: List<SnakeSkinSpec> = listOf(
    SnakeSkinSpec("golden_royal", "Golden Royal", "Forged in sovereign gold", "ROYAL",
        floatArrayOf(0.88f, 0.70f, 0.22f), floatArrayOf(0.55f, 0.12f, 0.20f), floatArrayOf(0.98f, 0.89f, 0.55f), floatArrayOf(1.0f, 0.85f, 0.30f), 0.92f, 2.2f, scalePattern = 0),
    SnakeSkinSpec("diamond", "Diamond", "Faceted prism brilliance", "LEGENDARY",
        floatArrayOf(0.82f, 0.93f, 1.00f), floatArrayOf(0.58f, 0.76f, 0.96f), floatArrayOf(0.96f, 0.99f, 1.00f), floatArrayOf(0.70f, 0.92f, 1.0f), 0.95f, 3.0f, scalePattern = 1),
    SnakeSkinSpec("emerald", "Emerald", "Living jade serpent", "EPIC",
        floatArrayOf(0.08f, 0.68f, 0.42f), floatArrayOf(0.04f, 0.36f, 0.22f), floatArrayOf(0.55f, 0.95f, 0.68f), floatArrayOf(0.18f, 0.95f, 0.55f), 0.72f, 1.9f, scalePattern = 2),
    SnakeSkinSpec("ruby", "Ruby", "Crimson throne flame", "EPIC",
        floatArrayOf(0.82f, 0.08f, 0.22f), floatArrayOf(0.38f, 0.02f, 0.10f), floatArrayOf(0.98f, 0.52f, 0.58f), floatArrayOf(1.0f, 0.18f, 0.32f), 0.80f, 2.6f, scalePattern = 1),
    SnakeSkinSpec("sapphire", "Sapphire", "Deep celestial azure", "EPIC",
        floatArrayOf(0.10f, 0.36f, 0.86f), floatArrayOf(0.06f, 0.14f, 0.48f), floatArrayOf(0.56f, 0.80f, 1.0f), floatArrayOf(0.28f, 0.62f, 1.0f), 0.85f, 2.1f, scalePattern = 0),
    SnakeSkinSpec("neon", "Neon", "Cyber-royal voltage", "RARE",
        floatArrayOf(0.12f, 0.95f, 0.92f), floatArrayOf(0.78f, 0.14f, 0.96f), floatArrayOf(0.88f, 1.0f, 0.98f), floatArrayOf(0.10f, 1.0f, 0.95f), 0.60f, 4.4f, scalePattern = 3),
    SnakeSkinSpec("fire", "Fire", "Molten dragon scales", "LEGENDARY",
        floatArrayOf(1.00f, 0.36f, 0.05f), floatArrayOf(0.45f, 0.04f, 0.02f), floatArrayOf(1.0f, 0.86f, 0.22f), floatArrayOf(1.0f, 0.48f, 0.08f), 0.68f, 4.8f, scalePattern = 2),
    SnakeSkinSpec("ice", "Ice", "Glacial northern fang", "RARE",
        floatArrayOf(0.48f, 0.84f, 0.98f), floatArrayOf(0.18f, 0.42f, 0.72f), floatArrayOf(0.92f, 0.98f, 1.0f), floatArrayOf(0.62f, 0.94f, 1.0f), 0.88f, 1.6f, scalePattern = 1),
    SnakeSkinSpec("shadow", "Shadow", "Obsidian eclipse aura", "EPIC",
        floatArrayOf(0.14f, 0.10f, 0.18f), floatArrayOf(0.46f, 0.16f, 0.72f), floatArrayOf(0.32f, 0.22f, 0.44f), floatArrayOf(0.68f, 0.32f, 1.0f), 0.78f, 2.8f, scalePattern = 3),
    SnakeSkinSpec("rainbow", "Rainbow", "Prismatic aurora weave", "LEGENDARY",
        floatArrayOf(0.95f, 0.30f, 0.55f), floatArrayOf(0.28f, 0.72f, 1.0f), floatArrayOf(0.98f, 0.95f, 0.75f), floatArrayOf(0.98f, 0.82f, 0.36f), 0.86f, 3.6f, rainbow = true, scalePattern = 0),
    SnakeSkinSpec("ancient_king", "Ancient King", "Bronze relic & turquoise", "MYTHIC",
        floatArrayOf(0.68f, 0.50f, 0.24f), floatArrayOf(0.16f, 0.52f, 0.48f), floatArrayOf(0.86f, 0.72f, 0.46f), floatArrayOf(0.25f, 0.88f, 0.76f), 0.90f, 1.8f, scalePattern = 2),
    SnakeSkinSpec("legendary_royal", "Legendary Royal", "Imperial violet & gold", "MYTHIC",
        floatArrayOf(0.58f, 0.16f, 0.84f), floatArrayOf(0.94f, 0.74f, 0.20f), floatArrayOf(0.98f, 0.88f, 0.48f), floatArrayOf(0.86f, 0.45f, 1.0f), 0.96f, 3.2f, scalePattern = 0)
)

fun findSkin(id: String): SnakeSkinSpec =
    ROYAL_SNAKE_SKINS.firstOrNull { it.id == id } ?: ROYAL_SNAKE_SKINS.first()

// --- 8 Interconnected 3D Royal Worlds ---

enum class WeatherType {
    GOLDEN_EMBERS, POLLEN_BREEZE, DIAMOND_SNOW, STARDUST, CRYSTAL_MIST, COSMIC_AURORA, SAND_SHIMMER, NEON_RAIN
}

data class RoyalWorldSpec(
    val id: String,
    val name: String,
    val tagline: String,
    val musicKey: String,
    @DrawableRes val previewDrawable: Int,
    val skyTopRgb: FloatArray,
    val skyBottomRgb: FloatArray,
    val fogRgb: FloatArray,
    val floorPrimaryRgb: FloatArray,
    val floorAccentRgb: FloatArray,
    val wallRgb: FloatArray,
    val waterRgb: FloatArray,
    val lightRgb: FloatArray,
    val particleRgb: FloatArray,
    val weather: WeatherType,
    val pillarStyle: Int,
    val musicBaseMidi: Int
)

val ROYAL_WORLDS: List<RoyalWorldSpec> = listOf(
    RoyalWorldSpec(
        "royal_palace", "Royal Golden Palace", "Gilded marble courtyards & sunset fountains", "D Minor",
        R.drawable.img_arena_palace_1798301968520,
        floatArrayOf(0.14f, 0.06f, 0.12f), floatArrayOf(0.48f, 0.24f, 0.18f), floatArrayOf(0.28f, 0.14f, 0.16f),
        floatArrayOf(0.22f, 0.14f, 0.14f), floatArrayOf(0.84f, 0.66f, 0.24f), floatArrayOf(0.38f, 0.20f, 0.22f),
        floatArrayOf(0.14f, 0.34f, 0.44f), floatArrayOf(1.0f, 0.88f, 0.64f), floatArrayOf(1.0f, 0.82f, 0.36f),
        WeatherType.GOLDEN_EMBERS, 0, 50
    ),
    RoyalWorldSpec(
        "emerald_garden", "Emerald Garden", "Jade terraces, glowing lanterns & koi ponds", "G Minor",
        R.drawable.img_arena_emerald_1798301970207,
        floatArrayOf(0.05f, 0.16f, 0.14f), floatArrayOf(0.14f, 0.38f, 0.30f), floatArrayOf(0.10f, 0.26f, 0.22f),
        floatArrayOf(0.08f, 0.22f, 0.16f), floatArrayOf(0.24f, 0.72f, 0.48f), floatArrayOf(0.14f, 0.34f, 0.24f),
        floatArrayOf(0.06f, 0.46f, 0.42f), floatArrayOf(0.82f, 1.0f, 0.84f), floatArrayOf(0.75f, 1.0f, 0.56f),
        WeatherType.POLLEN_BREEZE, 1, 55
    ),
    RoyalWorldSpec(
        "diamond_kingdom", "Diamond Kingdom", "Glacial mirrors & prismatic royal spires", "C# Minor",
        R.drawable.img_arena_galaxy_1798301970500,
        floatArrayOf(0.08f, 0.14f, 0.28f), floatArrayOf(0.36f, 0.56f, 0.78f), floatArrayOf(0.24f, 0.38f, 0.58f),
        floatArrayOf(0.18f, 0.28f, 0.42f), floatArrayOf(0.78f, 0.92f, 1.0f), floatArrayOf(0.34f, 0.52f, 0.72f),
        floatArrayOf(0.18f, 0.48f, 0.74f), floatArrayOf(0.88f, 0.96f, 1.0f), floatArrayOf(0.86f, 0.96f, 1.0f),
        WeatherType.DIAMOND_SNOW, 2, 49
    ),
    RoyalWorldSpec(
        "mystic_night", "Mystic Night World", "Velvet twilight, violet runes & moon pools", "E Minor",
        R.drawable.img_royal_hero_1798301969352,
        floatArrayOf(0.03f, 0.02f, 0.09f), floatArrayOf(0.18f, 0.08f, 0.28f), floatArrayOf(0.10f, 0.05f, 0.18f),
        floatArrayOf(0.09f, 0.06f, 0.15f), floatArrayOf(0.62f, 0.32f, 0.95f), floatArrayOf(0.18f, 0.10f, 0.26f),
        floatArrayOf(0.16f, 0.08f, 0.38f), floatArrayOf(0.78f, 0.62f, 1.0f), floatArrayOf(0.78f, 0.52f, 1.0f),
        WeatherType.STARDUST, 0, 52
    ),
    RoyalWorldSpec(
        "crystal_kingdom", "Crystal Kingdom", "Translucent amethyst caverns & aurora mist", "F Minor",
        R.drawable.img_arena_galaxy_1798301970500,
        floatArrayOf(0.06f, 0.08f, 0.20f), floatArrayOf(0.28f, 0.16f, 0.44f), floatArrayOf(0.16f, 0.12f, 0.30f),
        floatArrayOf(0.12f, 0.10f, 0.24f), floatArrayOf(0.82f, 0.44f, 0.96f), floatArrayOf(0.26f, 0.18f, 0.44f),
        floatArrayOf(0.20f, 0.28f, 0.58f), floatArrayOf(0.92f, 0.78f, 1.0f), floatArrayOf(0.56f, 0.92f, 1.0f),
        WeatherType.CRYSTAL_MIST, 2, 53
    ),
    RoyalWorldSpec(
        "royal_galaxy", "Royal Galaxy", "Orbital golden rings amid cosmic nebulae", "A Minor",
        R.drawable.img_arena_galaxy_1798301970500,
        floatArrayOf(0.02f, 0.01f, 0.06f), floatArrayOf(0.16f, 0.08f, 0.26f), floatArrayOf(0.08f, 0.04f, 0.16f),
        floatArrayOf(0.06f, 0.05f, 0.12f), floatArrayOf(0.94f, 0.72f, 0.26f), floatArrayOf(0.20f, 0.12f, 0.34f),
        floatArrayOf(0.12f, 0.08f, 0.32f), floatArrayOf(1.0f, 0.86f, 0.58f), floatArrayOf(1.0f, 0.78f, 0.36f),
        WeatherType.COSMIC_AURORA, 2, 57
    ),
    RoyalWorldSpec(
        "ancient_kingdom", "Ancient Kingdom", "Sunlit sandstone colossus & turquoise oasis", "D Phrygian",
        R.drawable.img_arena_palace_1798301968520,
        floatArrayOf(0.22f, 0.14f, 0.08f), floatArrayOf(0.58f, 0.36f, 0.18f), floatArrayOf(0.36f, 0.22f, 0.12f),
        floatArrayOf(0.30f, 0.22f, 0.14f), floatArrayOf(0.22f, 0.72f, 0.66f), floatArrayOf(0.46f, 0.32f, 0.18f),
        floatArrayOf(0.10f, 0.44f, 0.46f), floatArrayOf(1.0f, 0.84f, 0.56f), floatArrayOf(0.96f, 0.76f, 0.42f),
        WeatherType.SAND_SHIMMER, 1, 50
    ),
    RoyalWorldSpec(
        "neon_city", "Neon Royal City", "Midnight glass citadel & electric cyan canals", "B Minor",
        R.drawable.img_royal_hero_1798301969352,
        floatArrayOf(0.02f, 0.04f, 0.10f), floatArrayOf(0.12f, 0.04f, 0.24f), floatArrayOf(0.06f, 0.04f, 0.14f),
        floatArrayOf(0.05f, 0.07f, 0.14f), floatArrayOf(0.08f, 0.92f, 0.92f), floatArrayOf(0.14f, 0.08f, 0.26f),
        floatArrayOf(0.04f, 0.32f, 0.48f), floatArrayOf(0.54f, 0.96f, 1.0f), floatArrayOf(0.96f, 0.24f, 0.82f),
        WeatherType.NEON_RAIN, 3, 59
    )
)

fun findWorld(id: String): RoyalWorldSpec =
    ROYAL_WORLDS.firstOrNull { it.id == id } ?: ROYAL_WORLDS.first()

// --- Achievements ---

data class AchievementSpec(
    val id: String,
    val title: String,
    val description: String,
    val unlocked: (PrivateUser) -> Boolean
)

val ROYAL_ACHIEVEMENTS: List<AchievementSpec> = listOf(
    AchievementSpec("first_match", "First Decree", "Complete your first match in any royal arena.") { it.matchesPlayed >= 1L },
    AchievementSpec("score_500", "Gilded Fang", "Reach a score of 500 in a single arena match.") { it.bestScore >= 500L },
    AchievementSpec("score_2000", "Sovereign Serpent", "Score 2,000 points in one royal run.") { it.bestScore >= 2000L },
    AchievementSpec("first_crown", "Heir of the Throne", "Hold the Royal Crown in a live multiplayer arena.") { it.crownsWon >= 1L },
    AchievementSpec("five_crowns", "Immortal Monarch", "Claim the Royal Crown 5 times.") { it.crownsWon >= 5L },
    AchievementSpec("ten_matches", "Arena Veteran", "Play 10 matches across the kingdom.") { it.matchesPlayed >= 10L },
    AchievementSpec("hunter", "Royal Champion", "Earn 10 eliminations in live battles.") { it.eliminations >= 10L },
    AchievementSpec("collector", "Crown Wardrobe", "Equip a Legendary or Mythic snake skin.") {
        findSkin(it.selectedSkinId).rarity in listOf("LEGENDARY", "MYTHIC")
    }
)

fun computeRankTitle(bestScore: Long, crownsWon: Long): String = when {
    crownsWon >= 10L || bestScore >= 5000L -> "Grand Sovereign"
    crownsWon >= 3L || bestScore >= 2500L -> "Royal Monarch"
    crownsWon >= 1L || bestScore >= 1200L -> "Crown Challenger"
    bestScore >= 500L -> "Imperial Knight"
    bestScore >= 150L -> "Gilded Noble"
    else -> "Royal Initiate"
}

val QUICK_REACTIONS = listOf("👑 Hail!", "⚔️ Duel?", "🔥 Nice!", "✨ GG!", "🛡️ Team Up")
val REPORT_REASONS = listOf(
    "HARASSMENT" to "Harassment or Bullying",
    "VOICE_ABUSE" to "Disruptive Voice Behavior",
    "CHEATING" to "Suspected Cheating",
    "INAPPROPRIATE_NAME" to "Inappropriate Username",
    "SPAM" to "Spam or Scams"
)
