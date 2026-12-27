package com.example.game3d

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.data.GraphicsQuality
import com.example.data.RoyalWorldSpec
import com.example.data.SnakeSkinSpec
import com.example.data.findSkin
import com.example.data.findWorld
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class RoyalArenaRenderer(
    val simulation: SnakeSimulation,
    @Volatile var menuPreview: Boolean = false
) : GLSurfaceView.Renderer {

    @Volatile var worldSpec: RoyalWorldSpec = findWorld("royal_palace")
    @Volatile var quality: GraphicsQuality = GraphicsQuality.HIGH
    @Volatile var onHudTick: ((ArenaHudSnapshot) -> Unit)? = null

    private var litProg = 0
    private var floorProg = 0
    private var skyProg = 0
    private var particleProg = 0

    private lateinit var sphereMesh: Mesh3D
    private lateinit var eyeMesh: Mesh3D
    private lateinit var pillarMesh: Mesh3D
    private lateinit var crownMesh: Mesh3D
    private lateinit var gemMesh: Mesh3D
    private lateinit var floorMesh: Mesh3D
    private lateinit var skyMesh: Mesh3D

    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val vp = FloatArray(16)
    private val model = FloatArray(16)
    private val mvp = FloatArray(16)

    private var lastNs = System.nanoTime()
    private var elapsed = 0f
    private var hudAccum = 0f
    private var camX = 0f
    private var camY = 18f
    private var camZ = 22f
    private var lookX = 0f
    private var lookZ = 0f

    private var particleBuf: FloatBuffer = ByteBuffer.allocateDirect(400 * 7 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        litProg = RoyalShaders.buildProgram(RoyalShaders.LIT_VERTEX, RoyalShaders.LIT_FRAGMENT)
        floorProg = RoyalShaders.buildProgram(RoyalShaders.FLOOR_VERTEX, RoyalShaders.FLOOR_FRAGMENT)
        skyProg = RoyalShaders.buildProgram(RoyalShaders.SKY_VERTEX, RoyalShaders.SKY_FRAGMENT)
        particleProg = RoyalShaders.buildProgram(RoyalShaders.PARTICLE_VERTEX, RoyalShaders.PARTICLE_FRAGMENT)

        sphereMesh = MeshBuilder.buildSphere(stacks = 10, slices = 14)
        eyeMesh = MeshBuilder.buildSphere(stacks = 6, slices = 8)
        pillarMesh = MeshBuilder.buildCylinder(slices = 12, rBottom = 1.4f, rTop = 1.15f, height = 10f)
        crownMesh = MeshBuilder.buildCrownSpire(points = 6)
        gemMesh = MeshBuilder.buildDiamondGem()
        floorMesh = MeshBuilder.buildFlatPlane(130f)
        skyMesh = MeshBuilder.buildSkyDome(150f)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(proj, 0, if (menuPreview) 48f else 54f, aspect, 0.5f, 260f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        lastNs = now
        elapsed += dt

        simulation.step(dt, elapsed, menuPreview)
        hudAccum += dt
        if (!menuPreview && hudAccum >= 0.09f) {
            hudAccum = 0f
            onHudTick?.invoke(simulation.snapshotHud())
        }

        val w = worldSpec
        GLES30.glClearColor(w.fogRgb[0], w.fogRgb[1], w.fogRgb[2], 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // Dynamic smooth cinematic camera
        if (menuPreview) {
            val orbit = elapsed * 0.22f
            camX = cos(orbit) * 24f
            camY = 12.5f + sin(elapsed * 0.45f) * 1.4f
            camZ = sin(orbit) * 24f
            lookX = simulation.headX * 0.45f
            lookZ = simulation.headZ * 0.45f
        } else {
            val backDist = 14.5f
            val targetCamX = simulation.headX - cos(simulation.heading) * backDist
            val targetCamZ = simulation.headZ - sin(simulation.heading) * backDist
            val camLerp = (dt * 4.5f).coerceIn(0f, 1f)
            camX += (targetCamX - camX) * camLerp
            camY += (12.8f - camY) * camLerp
            camZ += (targetCamZ - camZ) * camLerp
            lookX += (simulation.headX + cos(simulation.heading) * 3.8f - lookX) * (dt * 6.5f).coerceIn(0f, 1f)
            lookZ += (simulation.headZ + sin(simulation.heading) * 3.8f - lookZ) * (dt * 6.5f).coerceIn(0f, 1f)
        }
        Matrix.setLookAtM(view, 0, camX, camY, camZ, lookX, 0.8f, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)

        drawSky(w)
        drawFloor(w)

        // Lit 3D pass
        GLES30.glUseProgram(litProg)
        setVec3(litProg, "uLightDir", 0.48f, 0.88f, 0.35f)
        setVec3(litProg, "uLightColor", w.lightRgb[0], w.lightRgb[1], w.lightRgb[2])
        setVec3(litProg, "uFogColor", w.fogRgb[0], w.fogRgb[1], w.fogRgb[2])
        setVec3(litProg, "uCameraPos", camX, camY, camZ)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(litProg, "uFogDensity"), 0.0115f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(litProg, "uAlpha"), 1.0f)

        drawRoyalArchitecture(w)
        drawGems(w)
        drawLocalSnake()
        drawRemoteSnakes()

        drawParticles(w)
    }

    private fun drawSky(w: RoyalWorldSpec) {
        GLES30.glDepthMask(false)
        GLES30.glUseProgram(skyProg)
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, camX, 0f, camZ)
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(skyProg, "uMVP"), 1, false, mvp, 0)
        setVec3(skyProg, "uTopColor", w.skyTopRgb[0], w.skyTopRgb[1], w.skyTopRgb[2])
        setVec3(skyProg, "uBottomColor", w.skyBottomRgb[0], w.skyBottomRgb[1], w.skyBottomRgb[2])
        setVec3(skyProg, "uAccentColor", w.floorAccentRgb[0], w.floorAccentRgb[1], w.floorAccentRgb[2])
        GLES30.glUniform1f(GLES30.glGetUniformLocation(skyProg, "uTime"), elapsed)
        skyMesh.draw()
        GLES30.glDepthMask(true)
    }

    private fun drawFloor(w: RoyalWorldSpec) {
        GLES30.glUseProgram(floorProg)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(floorProg, "uMVP"), 1, false, vp, 0)
        setVec3(floorProg, "uPrimaryColor", w.floorPrimaryRgb[0], w.floorPrimaryRgb[1], w.floorPrimaryRgb[2])
        setVec3(floorProg, "uAccentColor", w.floorAccentRgb[0], w.floorAccentRgb[1], w.floorAccentRgb[2])
        setVec3(floorProg, "uFogColor", w.fogRgb[0], w.fogRgb[1], w.fogRgb[2])
        setVec3(floorProg, "uLightColor", w.lightRgb[0], w.lightRgb[1], w.lightRgb[2])
        setVec3(floorProg, "uCameraPos", camX, camY, camZ)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(floorProg, "uTime"), elapsed)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(floorProg, "uArenaRadius"), simulation.arenaRadius)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(floorProg, "uFogDensity"), 0.0115f)
        floorMesh.draw()
    }

    private fun drawRoyalArchitecture(w: RoyalWorldSpec) {
        val count = if (quality == GraphicsQuality.LOW) 12 else 18
        val radius = simulation.arenaRadius + 0.6f
        for (i in 0 until count) {
            val a = 2.0 * PI * i / count
            val px = (cos(a) * radius).toFloat()
            val pz = (sin(a) * radius).toFloat()
            val tallScale = when (w.pillarStyle) {
                2 -> 1.55f + (i % 3) * 0.35f
                3 -> 1.85f
                else -> 1.15f + (i % 2) * 0.45f
            }
            // Main royal column or crystal spire
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, px, 0f, pz)
            Matrix.scaleM(model, 0, 1.0f, tallScale, 1.0f)
            drawLit(pillarMesh, w.wallRgb, 0.04f, 0.45f)

            // Glowing royal lantern / crystal beacon atop each pillar
            val pulse = 0.55f + 0.45f * sin(elapsed * 2.4f + i * 0.7f)
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, px, 10.6f * tallScale, pz)
            Matrix.scaleM(model, 0, 0.95f, 1.3f, 0.95f)
            drawLit(
                sphereMesh,
                w.floorAccentRgb,
                emissiveScale = 0.65f * pulse,
                metallic = 0.8f
            )
        }

        // Majestic central royal plinth ring + floating crown shrine on menu preview
        if (menuPreview) {
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, 0f, 3.6f + sin(elapsed * 1.8f) * 0.45f, 0f)
            Matrix.rotateM(model, 0, elapsed * 32f, 0f, 1f, 0f)
            Matrix.scaleM(model, 0, 2.8f, 2.8f, 2.8f)
            drawLit(crownMesh, floatArrayOf(0.96f, 0.78f, 0.22f), 0.38f, 0.95f)
        }
    }

    private fun drawGems(w: RoyalWorldSpec) {
        synchronized(simulation.gems) {
            for (g in simulation.gems) {
                val bob = 0.78f + sin(elapsed * 3.1f + g.phase) * 0.22f
                val s = if (g.royalRelic) 1.05f else 0.62f
                Matrix.setIdentityM(model, 0)
                Matrix.translateM(model, 0, g.x, bob, g.z)
                Matrix.rotateM(model, 0, elapsed * 80f + g.phase * 40f, 0f, 1f, 0f)
                Matrix.scaleM(model, 0, s, s * 1.15f, s)
                val col = when {
                    g.royalRelic -> floatArrayOf(1.0f, 0.82f, 0.20f)
                    g.colorIdx == 0 -> w.floorAccentRgb
                    g.colorIdx == 1 -> floatArrayOf(0.76f, 0.42f, 1.0f)
                    g.colorIdx == 2 -> floatArrayOf(0.18f, 0.90f, 0.76f)
                    else -> floatArrayOf(0.96f, 0.28f, 0.48f)
                }
                drawLit(gemMesh, col, emissiveScale = if (g.royalRelic) 0.58f else 0.35f, metallic = 0.92f)
            }
        }
    }

    private fun drawLocalSnake() {
        val skin = findSkin(simulation.localSkinId)
        val segs = ArrayList<Vec3>()
        synchronized(simulation.localSegments) {
            segs.addAll(simulation.localSegments)
        }
        if (segs.isEmpty()) return
        drawSnakeMesh(segs, simulation.heading, skin, simulation.hasCrown || menuPreview, simulation.alive)
    }

    private fun drawRemoteSnakes() {
        synchronized(simulation.remoteSnakes) {
            for (r in simulation.remoteSnakes.values) {
                if (!r.alive || r.segments.isEmpty()) continue
                drawSnakeMesh(r.segments, r.heading, findSkin(r.skinId), r.crown, true)
            }
        }
    }

    private fun drawSnakeMesh(
        segs: List<Vec3>,
        headHeading: Float,
        skin: SnakeSkinSpec,
        crowned: Boolean,
        alive: Boolean
    ) {
        val n = segs.size
        val alpha = if (alive) 1f else 0.35f
        GLES30.glUniform1f(GLES30.glGetUniformLocation(litProg, "uAlpha"), alpha)

        // Articulated body segments with sinusoidal slither ripple & dorsal ridge scale taper
        for (i in n - 1 downTo 1) {
            val s = segs[i]
            val t = i.toFloat() / n.coerceAtLeast(1).toFloat()
            val taper = (1.0f - t * 0.56f).coerceAtLeast(0.32f)
            val pulse = 0.5f + 0.5f * sin(elapsed * skin.pulseSpeed - i * 0.65f)
            val segColor = if (skin.rainbow) {
                hueRgb((elapsed * 0.28f + t * 1.4f) % 1f)
            } else if (i % 2 == 0) {
                skin.primaryRgb
            } else {
                blendRgb(skin.secondaryRgb, skin.primaryRgb, pulse * 0.45f)
            }

            // Sculpted oval body scale segment
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, s.x, s.y + sin(elapsed * 4.5f - i * 0.5f) * 0.03f, s.z)
            if (i > 0) {
                val p = segs[i - 1]
                val angDeg = Math.toDegrees(atan2((p.z - s.z).toDouble(), (p.x - s.x).toDouble())).toFloat()
                Matrix.rotateM(model, 0, -angDeg, 0f, 1f, 0f)
            }
            Matrix.scaleM(model, 0, 0.78f * taper, 0.62f * taper, 0.68f * taper)
            drawLit(sphereMesh, segColor, emissiveScale = 0.14f + pulse * 0.10f, metallic = skin.metallic)

            // Dorsal royal ridge crest on alternating segments
            if (i % 2 == 0 && i < n - 2) {
                Matrix.setIdentityM(model, 0)
                Matrix.translateM(model, 0, s.x, s.y + 0.46f * taper, s.z)
                Matrix.scaleM(model, 0, 0.18f * taper, 0.34f * taper, 0.18f * taper)
                drawLit(gemMesh, skin.glowRgb, emissiveScale = 0.42f, metallic = 0.9f)
            }
        }

        // Detailed 3D royal head
        val head = segs[0]
        val yawDeg = -Math.toDegrees(headHeading.toDouble()).toFloat()

        // Main snout/skull
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, head.x, head.y + 0.08f, head.z)
        Matrix.rotateM(model, 0, yawDeg, 0f, 1f, 0f)
        Matrix.scaleM(model, 0, 1.05f, 0.68f, 0.86f)
        drawLit(sphereMesh, skin.primaryRgb, emissiveScale = 0.22f, metallic = skin.metallic)

        // Glowing royal hood / cheek crests
        for (side in floatArrayOf(-1f, 1f)) {
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, head.x, head.y + 0.05f, head.z)
            Matrix.rotateM(model, 0, yawDeg, 0f, 1f, 0f)
            Matrix.translateM(model, 0, -0.35f, 0.05f, side * 0.62f)
            Matrix.scaleM(model, 0, 0.56f, 0.42f, 0.34f)
            drawLit(sphereMesh, skin.secondaryRgb, emissiveScale = 0.18f, metallic = skin.metallic)

            // Glowing eyes
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, head.x, head.y + 0.08f, head.z)
            Matrix.rotateM(model, 0, yawDeg, 0f, 1f, 0f)
            Matrix.translateM(model, 0, 0.42f, 0.30f, side * 0.42f)
            Matrix.scaleM(model, 0, 0.22f, 0.22f, 0.22f)
            drawLit(eyeMesh, skin.glowRgb, emissiveScale = 0.95f, metallic = 1.0f)
        }

        // Animated forked tongue flick
        val flick = (sin(elapsed * 7.5f) - 0.65f).coerceAtLeast(0f)
        if (flick > 0.05f) {
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, head.x, head.y - 0.02f, head.z)
            Matrix.rotateM(model, 0, yawDeg, 0f, 1f, 0f)
            Matrix.translateM(model, 0, 0.98f + flick * 0.85f, 0f, 0f)
            Matrix.scaleM(model, 0, 0.42f + flick * 0.4f, 0.05f, 0.12f)
            drawLit(sphereMesh, floatArrayOf(0.95f, 0.12f, 0.24f), emissiveScale = 0.65f, metallic = 0.3f)
        }

        // Smooth hovering jeweled 3D Royal Crown for King of the Arena!
        if (crowned) {
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, head.x, head.y + 1.15f + sin(elapsed * 3.8f) * 0.16f, head.z)
            Matrix.rotateM(model, 0, elapsed * 58f, 0f, 1f, 0f)
            Matrix.scaleM(model, 0, 1.02f, 1.02f, 1.02f)
            drawLit(crownMesh, floatArrayOf(0.98f, 0.80f, 0.22f), emissiveScale = 0.48f, metallic = 0.98f)
        }
    }

    private fun drawParticles(w: RoyalWorldSpec) {
        var count = 0
        particleBuf.position(0)
        synchronized(simulation.weather) {
            val limit = quality.particleCount.coerceAtMost(simulation.weather.size)
            for (i in 0 until limit) {
                val p = simulation.weather[i]
                particleBuf.put(p.x); particleBuf.put(p.y); particleBuf.put(p.z)
                particleBuf.put(w.particleRgb[0]); particleBuf.put(w.particleRgb[1]); particleBuf.put(w.particleRgb[2])
                particleBuf.put(p.alpha)
                count++
            }
        }
        synchronized(simulation.bursts) {
            for (b in simulation.bursts) {
                if (count >= 380) break
                val a = (1f - b.life / b.maxLife).coerceIn(0f, 1f)
                particleBuf.put(b.x); particleBuf.put(b.y); particleBuf.put(b.z)
                particleBuf.put(b.r); particleBuf.put(b.g); particleBuf.put(b.b)
                particleBuf.put(a)
                count++
            }
        }
        if (count == 0) return

        GLES30.glDepthMask(false)
        GLES30.glUseProgram(particleProg)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(particleProg, "uMVP"), 1, false, vp, 0)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(particleProg, "uPointSize"), 240f)

        particleBuf.position(0)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 28, particleBuf)
        particleBuf.position(3)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 4, GLES30.GL_FLOAT, false, 28, particleBuf)
        GLES30.glDrawArrays(GLES30.GL_POINTS, 0, count)
        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glDepthMask(true)
    }

    private fun drawLit(mesh: Mesh3D, rgb: FloatArray, emissiveScale: Float, metallic: Float) {
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(litProg, "uMVP"), 1, false, mvp, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(litProg, "uModel"), 1, false, model, 0)
        setVec3(litProg, "uColor", rgb[0], rgb[1], rgb[2])
        setVec3(litProg, "uEmissive", rgb[0] * emissiveScale, rgb[1] * emissiveScale, rgb[2] * emissiveScale)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(litProg, "uMetallic"), metallic)
        mesh.draw()
    }

    private fun setVec3(prog: Int, name: String, x: Float, y: Float, z: Float) {
        GLES30.glUniform3f(GLES30.glGetUniformLocation(prog, name), x, y, z)
    }

    private fun blendRgb(a: FloatArray, b: FloatArray, t: Float): FloatArray = floatArrayOf(
        a[0] + (b[0] - a[0]) * t,
        a[1] + (b[1] - a[1]) * t,
        a[2] + (b[2] - a[2]) * t
    )

    private fun hueRgb(h: Float): FloatArray {
        val k = (h * 6f)
        val r = (kotlin.math.abs((k % 6f) - 3f) - 1f).coerceIn(0f, 1f)
        val g = (kotlin.math.abs(((k + 4f) % 6f) - 3f) - 1f).coerceIn(0f, 1f)
        val b = (kotlin.math.abs(((k + 2f) % 6f) - 3f) - 1f).coerceIn(0f, 1f)
        return floatArrayOf(r, g, b)
    }
}
