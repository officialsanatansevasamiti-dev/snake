package com.example.game3d

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class Mesh3D(
    vertices: FloatArray,
    indices: ShortArray,
    val hasNormals: Boolean = true
) {
    private val vertexBuffer: FloatBuffer
    private val indexBuffer: ShortBuffer
    val indexCount: Int = indices.size
    private val strideBytes: Int = if (hasNormals) 24 else 12

    init {
        vertexBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply { put(vertices); position(0) }
        indexBuffer = ByteBuffer.allocateDirect(indices.size * 2)
            .order(ByteOrder.nativeOrder())
            .asShortBuffer()
            .apply { put(indices); position(0) }
    }

    fun draw() {
        vertexBuffer.position(0)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, strideBytes, vertexBuffer)
        if (hasNormals) {
            vertexBuffer.position(3)
            GLES30.glEnableVertexAttribArray(1)
            GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, strideBytes, vertexBuffer)
        }
        indexBuffer.position(0)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_SHORT, indexBuffer)
        GLES30.glDisableVertexAttribArray(0)
        if (hasNormals) GLES30.glDisableVertexAttribArray(1)
    }
}

object MeshBuilder {
    fun buildSphere(stacks: Int = 10, slices: Int = 14, sx: Float = 1f, sy: Float = 1f, sz: Float = 1f): Mesh3D {
        val verts = ArrayList<Float>()
        val idx = ArrayList<Short>()
        for (i in 0..stacks) {
            val phi = PI * i / stacks
            val sinP = sin(phi).toFloat()
            val cosP = cos(phi).toFloat()
            for (j in 0..slices) {
                val theta = 2.0 * PI * j / slices
                val nx = (cos(theta) * sinP).toFloat()
                val ny = cosP
                val nz = (sin(theta) * sinP).toFloat()
                verts.add(nx * sx); verts.add(ny * sy); verts.add(nz * sz)
                // Normalized ellipsoid normal
                val inv = 1f / sqrt((nx / sx) * (nx / sx) + (ny / sy) * (ny / sy) + (nz / sz) * (nz / sz))
                verts.add((nx / sx) * inv); verts.add((ny / sy) * inv); verts.add((nz / sz) * inv)
            }
        }
        val stride = slices + 1
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = (i * stride + j).toShort()
                val b = ((i + 1) * stride + j).toShort()
                val c = ((i + 1) * stride + j + 1).toShort()
                val d = (i * stride + j + 1).toShort()
                idx.add(a); idx.add(b); idx.add(c)
                idx.add(a); idx.add(c); idx.add(d)
            }
        }
        return Mesh3D(verts.toFloatArray(), idx.toShortArray())
    }

    fun buildCylinder(
        slices: Int = 12,
        rBottom: Float = 0.5f,
        rTop: Float = 0.4f,
        height: Float = 1f
    ): Mesh3D {
        val verts = ArrayList<Float>()
        val idx = ArrayList<Short>()
        for (i in 0..slices) {
            val a = 2.0 * PI * i / slices
            val cx = cos(a).toFloat()
            val cz = sin(a).toFloat()
            val slope = (rBottom - rTop) / height.coerceAtLeast(0.01f)
            val nl = sqrt(1f + slope * slope)
            val nx = cx / nl
            val ny = slope / nl
            val nz = cz / nl
            verts.add(cx * rBottom); verts.add(0f); verts.add(cz * rBottom)
            verts.add(nx); verts.add(ny); verts.add(nz)
            verts.add(cx * rTop); verts.add(height); verts.add(cz * rTop)
            verts.add(nx); verts.add(ny); verts.add(nz)
        }
        for (i in 0 until slices) {
            val b0 = (i * 2).toShort()
            val t0 = (b0 + 1).toShort()
            val b1 = (b0 + 2).toShort()
            val t1 = (b0 + 3).toShort()
            idx.add(b0); idx.add(b1); idx.add(t1)
            idx.add(b0); idx.add(t1); idx.add(t0)
        }
        return Mesh3D(verts.toFloatArray(), idx.toShortArray())
    }

    fun buildCrownSpire(points: Int = 6): Mesh3D {
        // Faceted jeweled royal crown ring with tall spikes
        val verts = ArrayList<Float>()
        val idx = ArrayList<Short>()
        val total = points * 2
        val innerR = 0.48f
        val baseH = 0.24f
        for (i in 0..total) {
            val a = 2.0 * PI * i / total
            val cx = cos(a).toFloat()
            val cz = sin(a).toFloat()
            val isPeak = i % 2 == 0
            val topH = if (isPeak) 0.78f else 0.40f
            val rTop = if (isPeak) 0.56f else 0.49f
            verts.add(cx * innerR); verts.add(0f); verts.add(cz * innerR)
            verts.add(cx); verts.add(0.15f); verts.add(cz)
            verts.add(cx * rTop); verts.add(topH); verts.add(cz * rTop)
            verts.add(cx); verts.add(0.55f); verts.add(cz)
        }
        for (i in 0 until total) {
            val b0 = (i * 2).toShort()
            val t0 = (b0 + 1).toShort()
            val b1 = (b0 + 2).toShort()
            val t1 = (b0 + 3).toShort()
            idx.add(b0); idx.add(b1); idx.add(t1)
            idx.add(b0); idx.add(t1); idx.add(t0)
        }
        // Subtle base rim thickness
        val baseStart = (verts.size / 6).toShort()
        for (i in 0..total) {
            val a = 2.0 * PI * i / total
            val cx = cos(a).toFloat()
            val cz = sin(a).toFloat()
            verts.add(cx * (innerR + 0.05f)); verts.add(baseH); verts.add(cz * (innerR + 0.05f))
            verts.add(cx); verts.add(0.2f); verts.add(cz)
            verts.add(cx * (innerR - 0.02f)); verts.add(0f); verts.add(cz * (innerR - 0.02f))
            verts.add(cx); verts.add(-0.2f); verts.add(cz)
        }
        for (i in 0 until total) {
            val b0 = (baseStart + i * 2).toShort()
            val t0 = (b0 + 1).toShort()
            val b1 = (b0 + 2).toShort()
            val t1 = (b0 + 3).toShort()
            idx.add(b0); idx.add(t0); idx.add(t1)
            idx.add(b0); idx.add(t1); idx.add(b1)
        }
        return Mesh3D(verts.toFloatArray(), idx.toShortArray())
    }

    fun buildFlatPlane(halfExtent: Float): Mesh3D {
        val v = floatArrayOf(
            -halfExtent, 0f, -halfExtent,
             halfExtent, 0f, -halfExtent,
             halfExtent, 0f,  halfExtent,
            -halfExtent, 0f,  halfExtent
        )
        val i = shortArrayOf(0, 2, 1, 0, 3, 2)
        return Mesh3D(v, i, hasNormals = false)
    }

    fun buildSkyDome(radius: Float = 160f): Mesh3D {
        val stacks = 12
        val slices = 20
        val verts = ArrayList<Float>()
        val idx = ArrayList<Short>()
        for (i in 0..stacks) {
            val phi = PI * i / stacks
            val sinP = sin(phi).toFloat()
            val cosP = cos(phi).toFloat()
            for (j in 0..slices) {
                val theta = 2.0 * PI * j / slices
                verts.add((cos(theta) * sinP).toFloat() * radius)
                verts.add(cosP * radius)
                verts.add((sin(theta) * sinP).toFloat() * radius)
            }
        }
        val stride = slices + 1
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = (i * stride + j).toShort()
                val b = ((i + 1) * stride + j).toShort()
                val c = ((i + 1) * stride + j + 1).toShort()
                val d = (i * stride + j + 1).toShort()
                idx.add(a); idx.add(c); idx.add(b)
                idx.add(a); idx.add(d); idx.add(c)
            }
        }
        return Mesh3D(verts.toFloatArray(), idx.toShortArray(), hasNormals = false)
    }

    fun buildDiamondGem(): Mesh3D = buildCylinder(slices = 6, rBottom = 0.0f, rTop = 0.55f, height = 0.65f)
}
