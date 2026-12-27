package com.example.game3d

import com.example.data.ArenaPlayer
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class Vec3(val x: Float, val y: Float, val z: Float)

data class GemOrb(
    var x: Float,
    var z: Float,
    var value: Int,
    var royalRelic: Boolean,
    var phase: Float,
    var colorIdx: Int
)

data class RemoteSnakeState(
    val userId: String,
    val username: String,
    val skinId: String,
    var targetX: Float,
    var targetZ: Float,
    var targetHeading: Float,
    var x: Float,
    var z: Float,
    var heading: Float,
    var length: Int,
    var score: Long,
    var alive: Boolean,
    var crown: Boolean,
    val segments: ArrayList<Vec3> = ArrayList()
)

data class WeatherParticle(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var alpha: Float
)

data class BurstParticle(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var life: Float,
    var maxLife: Float,
    var r: Float,
    var g: Float,
    var b: Float
)

data class ArenaHudSnapshot(
    val score: Long = 0L,
    val length: Int = 10,
    val boostEnergy: Float = 1f,
    val alive: Boolean = true,
    val hasCrown: Boolean = false,
    val eliminations: Int = 0,
    val durationSec: Int = 0,
    val posX: Float = 0f,
    val posZ: Float = 0f,
    val heading: Float = 0f,
    val eliminationReason: String = "",
    val crownEventBanner: String? = null,
    val shieldRemainingSec: Float = 0f,
    val doubleScoreRemainingSec: Float = 0f,
    val revivesUsed: Int = 0
)

/**
 * Pure Kotlin real-time 3D snake simulation.
 * Strictly zero fake AI opponents: only the local player and genuinely connected
 * Firestore ArenaPlayer peers are rendered and simulated.
 */
class SnakeSimulation(val arenaRadius: Float = 42f) {
    private val rng = Random(System.currentTimeMillis())

    @Volatile var localSkinId: String = "golden_royal"
    @Volatile var localName: String = "Royal Player"
    @Volatile var localUserId: String = ""
    @Volatile var targetHeading: Float = 0f
    @Volatile var steeringActive: Boolean = false
    @Volatile var boosting: Boolean = false

    @Volatile var headX: Float = 0f
    @Volatile var headZ: Float = 0f
    @Volatile var heading: Float = 0f
    @Volatile var score: Long = 0L
    @Volatile var targetLength: Int = 12
    @Volatile var boostEnergy: Float = 1f
    @Volatile var alive: Boolean = true
    @Volatile var hasCrown: Boolean = false
    @Volatile var heldCrownEver: Boolean = false
    @Volatile var eliminations: Int = 0
    @Volatile var elapsedSec: Float = 0f
    @Volatile var eliminationReason: String = ""
    @Volatile var crownBanner: String? = null
    @Volatile var shieldTimer: Float = 0f
    @Volatile var doubleScoreTimer: Float = 0f
    @Volatile var revivesUsed: Int = 0
    private var crownBannerTimer: Float = 0f

    val localTrail = ArrayList<Vec3>()
    val localSegments = ArrayList<Vec3>()
    val gems = ArrayList<GemOrb>()
    val remoteSnakes = LinkedHashMap<String, RemoteSnakeState>()
    val weather = ArrayList<WeatherParticle>()
    val bursts = ArrayList<BurstParticle>()

    var onGemCollected: ((Boolean) -> Unit)? = null
    var onEliminated: ((String) -> Unit)? = null
    var onCrownChanged: ((Boolean) -> Unit)? = null
    var onBurstSound: (() -> Unit)? = null

    init {
        initWeather(130)
        resetLocal(spawnAngle = rng.nextFloat() * 6.28f)
        seedGems(64)
    }

    fun initWeather(count: Int) {
        synchronized(weather) {
            weather.clear()
            repeat(count) {
                weather.add(
                    WeatherParticle(
                        x = (rng.nextFloat() - 0.5f) * arenaRadius * 2.4f,
                        y = rng.nextFloat() * 18f + 0.5f,
                        z = (rng.nextFloat() - 0.5f) * arenaRadius * 2.4f,
                        vx = (rng.nextFloat() - 0.5f) * 1.4f,
                        vy = -0.5f - rng.nextFloat() * 1.4f,
                        vz = (rng.nextFloat() - 0.5f) * 1.4f,
                        alpha = 0.35f + rng.nextFloat() * 0.55f
                    )
                )
            }
        }
    }

    fun resetLocal(spawnAngle: Float = 0.4f) {
        val r = 6f + rng.nextFloat() * 10f
        headX = cos(spawnAngle) * r
        headZ = sin(spawnAngle) * r
        heading = spawnAngle + PI.toFloat() * 0.7f
        targetHeading = heading
        score = 0L
        targetLength = 12
        boostEnergy = 1f
        alive = true
        eliminationReason = ""
        elapsedSec = 0f
        eliminations = 0
        heldCrownEver = false
        shieldTimer = 0f
        revivesUsed = 0
        synchronized(localTrail) {
            localTrail.clear()
            localSegments.clear()
            for (i in 0 until 60) {
                val dist = i * 0.25f
                localTrail.add(Vec3(headX - cos(heading) * dist, 0.58f, headZ - sin(heading) * dist))
            }
            rebuildLocalSegments()
        }
    }

    /**
     * Revives the player after watching a rewarded ad.
     * Preserves score, length, elapsed time, eliminations, and crown history,
     * spawns safely inside the arena away from opponents, and grants a 3.5s Royal Shield.
     */
    fun reviveLocal(shieldSec: Float = 3.5f) {
        var bestAngle = rng.nextFloat() * 2f * PI.toFloat()
        var bestMinDist = -1f
        val safeRadius = 8f
        repeat(10) {
            val candAngle = rng.nextFloat() * 2f * PI.toFloat()
            val cx = cos(candAngle) * safeRadius
            val cz = sin(candAngle) * safeRadius
            var minDist = Float.MAX_VALUE
            synchronized(remoteSnakes) {
                for (r in remoteSnakes.values) {
                    if (!r.alive) continue
                    val d = hypot(cx - r.x, cz - r.z)
                    if (d < minDist) minDist = d
                }
            }
            if (minDist > bestMinDist) {
                bestMinDist = minDist
                bestAngle = candAngle
            }
        }
        headX = cos(bestAngle) * safeRadius
        headZ = sin(bestAngle) * safeRadius
        heading = bestAngle + PI.toFloat() * 0.85f
        targetHeading = heading
        boostEnergy = 1f
        boosting = false
        alive = true
        eliminationReason = ""
        shieldTimer = shieldSec
        revivesUsed += 1
        crownBanner = "Revived! ${shieldSec.toInt()}s Royal Shield Active"
        crownBannerTimer = 3.0f
        synchronized(localTrail) {
            localTrail.clear()
            localSegments.clear()
            for (i in 0 until 60) {
                val dist = i * 0.25f
                localTrail.add(Vec3(headX - cos(heading) * dist, 0.58f, headZ - sin(heading) * dist))
            }
            rebuildLocalSegments()
        }
        emitBurst(headX, 1.2f, headZ, 0.35f, 0.95f, 0.72f, 28)
    }

    fun activateDoubleScore(seconds: Float = 45f) {
        doubleScoreTimer = seconds
        crownBanner = "2× Royal Score Aura Active (${seconds.toInt()}s)!"
        crownBannerTimer = 3.0f
        emitBurst(headX, 1.2f, headZ, 1.0f, 0.86f, 0.24f, 22)
    }

    fun doubleCurrentScore() {
        score *= 2L
    }

    private fun seedGems(count: Int) {
        synchronized(gems) {
            gems.clear()
            repeat(count) {
                gems.add(spawnGem(isRoyal = it < 8))
            }
        }
    }

    private fun spawnGem(isRoyal: Boolean = rng.nextFloat() < 0.14f): GemOrb {
        val rad = sqrt(rng.nextFloat()) * (arenaRadius - 4.5f)
        val ang = rng.nextFloat() * 2f * PI.toFloat()
        return GemOrb(
            x = cos(ang) * rad,
            z = sin(ang) * rad,
            value = if (isRoyal) 65 else 15 + rng.nextInt(15),
            royalRelic = isRoyal,
            phase = rng.nextFloat() * 6.28f,
            colorIdx = rng.nextInt(4)
        )
    }

    fun syncRemotePlayers(players: List<ArenaPlayer>, currentUserId: String) {
        synchronized(remoteSnakes) {
            val activeIds = HashSet<String>()
            for (p in players) {
                if (p.userId == currentUserId) continue
                activeIds.add(p.userId)
                val existing = remoteSnakes[p.userId]
                if (existing == null) {
                    val segs = ArrayList<Vec3>()
                    val len = p.length.toInt().coerceIn(6, 70)
                    for (i in 0 until len) {
                        val d = i * 0.72f
                        segs.add(
                            Vec3(
                                p.posX.toFloat() - cos(p.heading.toFloat()) * d,
                                0.58f,
                                p.posZ.toFloat() - sin(p.heading.toFloat()) * d
                            )
                        )
                    }
                    remoteSnakes[p.userId] = RemoteSnakeState(
                        userId = p.userId,
                        username = p.username,
                        skinId = p.skinId,
                        targetX = p.posX.toFloat(),
                        targetZ = p.posZ.toFloat(),
                        targetHeading = p.heading.toFloat(),
                        x = p.posX.toFloat(),
                        z = p.posZ.toFloat(),
                        heading = p.heading.toFloat(),
                        length = len,
                        score = p.score,
                        alive = p.alive,
                        crown = p.crown,
                        segments = segs
                    )
                } else {
                    existing.targetX = p.posX.toFloat()
                    existing.targetZ = p.posZ.toFloat()
                    existing.targetHeading = p.heading.toFloat()
                    existing.length = p.length.toInt().coerceIn(6, 70)
                    existing.score = p.score
                    existing.alive = p.alive
                    existing.crown = p.crown
                }
            }
            remoteSnakes.keys.retainAll(activeIds)
        }
    }

    fun updateCrownFromScoreboard(topHolderId: String?, topHolderName: String?) {
        val nowKing = topHolderId != null && topHolderId == localUserId
        if (nowKing != hasCrown) {
            hasCrown = nowKing
            if (nowKing) {
                heldCrownEver = true
                crownBanner = "👑 You Claimed the Royal Crown!"
                crownBannerTimer = 3.2f
                emitBurst(headX, 1.4f, headZ, 1f, 0.85f, 0.25f, 24)
            } else if (!topHolderName.isNullOrBlank()) {
                crownBanner = "👑 $topHolderName took the Crown"
                crownBannerTimer = 2.8f
            }
            onCrownChanged?.invoke(nowKing)
        }
    }

    fun step(dtRaw: Float, timeSec: Float, menuPreview: Boolean) {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        if (crownBannerTimer > 0f) {
            crownBannerTimer -= dt
            if (crownBannerTimer <= 0f) crownBanner = null
        }
        if (shieldTimer > 0f) shieldTimer = (shieldTimer - dt).coerceAtLeast(0f)
        if (doubleScoreTimer > 0f) doubleScoreTimer = (doubleScoreTimer - dt).coerceAtLeast(0f)

        // Update dynamic weather particles
        synchronized(weather) {
            for (p in weather) {
                p.x += (p.vx + sin(timeSec * 0.6f + p.z * 0.12f) * 0.4f) * dt
                p.y += p.vy * dt
                p.z += p.vz * dt
                if (p.y < 0.2f) {
                    p.y = 16f + rng.nextFloat() * 4f
                    p.x = (rng.nextFloat() - 0.5f) * arenaRadius * 2.3f
                    p.z = (rng.nextFloat() - 0.5f) * arenaRadius * 2.3f
                }
            }
        }

        // Update burst particles
        synchronized(bursts) {
            val iter = bursts.iterator()
            while (iter.hasNext()) {
                val b = iter.next()
                b.life += dt
                if (b.life >= b.maxLife) {
                    iter.remove()
                } else {
                    b.x += b.vx * dt
                    b.y += b.vy * dt
                    b.z += b.vz * dt
                    b.vy -= 4.2f * dt
                }
            }
        }

        // Interpolate genuinely connected remote players smoothly
        synchronized(remoteSnakes) {
            for (r in remoteSnakes.values) {
                val lerp = (dt * 7.5f).coerceIn(0f, 1f)
                r.x += (r.targetX - r.x) * lerp
                r.z += (r.targetZ - r.z) * lerp
                r.heading = lerpAngle(r.heading, r.targetHeading, lerp)
                if (r.segments.isNotEmpty()) {
                    r.segments[0] = Vec3(r.x, 0.58f, r.z)
                    while (r.segments.size < r.length) {
                        r.segments.add(r.segments.last())
                    }
                    while (r.segments.size > r.length) {
                        r.segments.removeAt(r.segments.lastIndex)
                    }
                    val spacing = 0.72f
                    for (i in 1 until r.segments.size) {
                        val prev = r.segments[i - 1]
                        val curr = r.segments[i]
                        val dx = prev.x - curr.x
                        val dz = prev.z - curr.z
                        val d = hypot(dx, dz)
                        if (d > spacing && d > 0.001f) {
                            val nx = prev.x - (dx / d) * spacing
                            val nz = prev.z - (dz / d) * spacing
                            r.segments[i] = Vec3(nx, 0.58f, nz)
                        }
                    }
                }
            }
        }

        if (menuPreview) {
            // Graceful showcase figure-8 loop for the animated 3D Main Menu background
            val orbitAngle = timeSec * 0.42f
            headX = cos(orbitAngle) * 14f
            headZ = sin(orbitAngle * 2f) * 8.5f
            val nextX = cos(orbitAngle + 0.05f) * 14f
            val nextZ = sin((orbitAngle + 0.05f) * 2f) * 8.5f
            heading = atan2(nextZ - headZ, nextX - headX)
            pushLocalTrail(timeSec)
            return
        }

        if (!alive) return
        elapsedSec += dt

        // Smooth natural turning
        val turnRate = 4.6f
        heading = lerpAngle(heading, targetHeading, (turnRate * dt).coerceIn(0f, 1f))

        // Speed & royal boost trail
        val canBoost = boosting && boostEnergy > 0.06f
        val speed = if (canBoost) 13.8f else 7.6f
        if (canBoost) {
            boostEnergy = (boostEnergy - 0.34f * dt).coerceAtLeast(0f)
            if (rng.nextFloat() < 0.65f) {
                emitBurst(headX - cos(heading) * 0.6f, 0.65f, headZ - sin(heading) * 0.6f, 1.0f, 0.80f, 0.28f, 1)
            }
        } else {
            boostEnergy = (boostEnergy + 0.16f * dt).coerceAtMost(1f)
        }

        headX += cos(heading) * speed * dt
        headZ += sin(heading) * speed * dt

        // Check royal arena wall boundary (bounce safely if Royal Shield is active)
        val distFromCenter = hypot(headX, headZ)
        if (distFromCenter >= arenaRadius - 0.7f) {
            if (shieldTimer > 0f) {
                val outAngle = atan2(headZ, headX)
                val angleBack = outAngle + PI.toFloat()
                val safeR = arenaRadius - 1.5f
                headX = cos(outAngle) * safeR
                headZ = sin(outAngle) * safeR
                heading = angleBack
                targetHeading = angleBack
            } else {
                triggerElimination("Struck the Royal Arena Rampart")
                return
            }
        }

        // Check collision with genuinely connected opponent bodies (skipped while shielded)
        if (shieldTimer <= 0f) {
            synchronized(remoteSnakes) {
                for (r in remoteSnakes.values) {
                    if (!r.alive) continue
                    for (i in 2 until r.segments.size) {
                        val seg = r.segments[i]
                        if (hypot(headX - seg.x, headZ - seg.z) < 0.92f) {
                            triggerElimination("Eliminated by ${r.username}")
                            return
                        }
                    }
                }
            }
        }

        // Collect glowing gems & royal relics
        synchronized(gems) {
            for (i in gems.indices) {
                val g = gems[i]
                val d = hypot(headX - g.x, headZ - g.z)
                val pickupR = if (g.royalRelic) 2.2f else 1.65f
                if (d < pickupR) {
                    val mult = if (doubleScoreTimer > 0f) 2L else 1L
                    score += g.value * mult
                    targetLength = (12 + (score / 45L).toInt()).coerceAtMost(64)
                    boostEnergy = (boostEnergy + if (g.royalRelic) 0.35f else 0.08f).coerceAtMost(1f)
                    if (g.royalRelic) {
                        emitBurst(g.x, 1.1f, g.z, 1.0f, 0.84f, 0.28f, 18)
                    } else {
                        emitBurst(g.x, 0.7f, g.z, 0.76f, 0.52f, 1.0f, 8)
                    }
                    onGemCollected?.invoke(g.royalRelic)
                    gems[i] = spawnGem(isRoyal = i < 8)
                }
            }
        }

        pushLocalTrail(timeSec)
    }

    private fun pushLocalTrail(timeSec: Float) {
        synchronized(localTrail) {
            val last = localTrail.firstOrNull()
            if (last == null || hypot(headX - last.x, headZ - last.z) >= 0.24f) {
                val waveY = 0.58f + sin(timeSec * 4.5f) * 0.04f
                localTrail.add(0, Vec3(headX, waveY, headZ))
                val maxTrail = (targetLength + 4) * 4
                while (localTrail.size > maxTrail) {
                    localTrail.removeAt(localTrail.lastIndex)
                }
            }
            rebuildLocalSegments()
        }
    }

    private fun rebuildLocalSegments() {
        localSegments.clear()
        val spacing = 0.68f
        if (localTrail.isEmpty()) return
        localSegments.add(localTrail[0])
        var acc = 0f
        for (i in 1 until localTrail.size) {
            val a = localTrail[i - 1]
            val b = localTrail[i]
            acc += hypot(b.x - a.x, b.z - a.z)
            if (acc >= spacing) {
                localSegments.add(b)
                acc = 0f
                if (localSegments.size >= targetLength) break
            }
        }
    }

    private fun triggerElimination(reason: String) {
        alive = false
        eliminationReason = reason
        emitBurst(headX, 1.0f, headZ, 0.96f, 0.22f, 0.36f, 32)
        onBurstSound?.invoke()
        onEliminated?.invoke(reason)
    }

    private fun emitBurst(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, count: Int) {
        synchronized(bursts) {
            repeat(count) {
                val ang = rng.nextFloat() * 6.283f
                val spd = 2f + rng.nextFloat() * 5.8f
                bursts.add(
                    BurstParticle(
                        x = x,
                        y = y,
                        z = z,
                        vx = cos(ang) * spd,
                        vy = 2.4f + rng.nextFloat() * 4.2f,
                        vz = sin(ang) * spd,
                        life = 0f,
                        maxLife = 0.45f + rng.nextFloat() * 0.55f,
                        r = r,
                        g = g,
                        b = b
                    )
                )
            }
            while (bursts.size > 160) bursts.removeAt(0)
        }
    }

    fun snapshotHud(): ArenaHudSnapshot = ArenaHudSnapshot(
        score = score,
        length = targetLength,
        boostEnergy = boostEnergy,
        alive = alive,
        hasCrown = hasCrown,
        eliminations = eliminations,
        durationSec = elapsedSec.toInt(),
        posX = headX,
        posZ = headZ,
        heading = heading,
        eliminationReason = eliminationReason,
        crownEventBanner = crownBanner,
        shieldRemainingSec = shieldTimer,
        doubleScoreRemainingSec = doubleScoreTimer,
        revivesUsed = revivesUsed
    )

    private fun lerpAngle(a: Float, b: Float, t: Float): Float {
        var diff = b - a
        while (diff > PI) diff -= (2 * PI).toFloat()
        while (diff < -PI) diff += (2 * PI).toFloat()
        return a + diff * t
    }
}
