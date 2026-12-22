package com.example.game

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Interleaved vertex buffer: position(3), normal(3), uv(2) => 8 floats per vertex.
 */
class GlMesh(val data: FloatArray, val vertexCount: Int) {
    val buffer: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(data)
            position(0)
        }

    companion object {
        const val FLOATS_PER_VERTEX = 8
        const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4

        /** Unit cube centered at origin with side length 1. */
        fun createBox(): GlMesh {
            val v = ArrayList<Float>(36 * 8)
            fun push(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, w: Float) {
                v.add(x); v.add(y); v.add(z)
                v.add(nx); v.add(ny); v.add(nz)
                v.add(u); v.add(w)
            }
            fun quad(
                p0: FloatArray, p1: FloatArray, p2: FloatArray, p3: FloatArray,
                nx: Float, ny: Float, nz: Float,
            ) {
                push(p0[0], p0[1], p0[2], nx, ny, nz, 0f, 1f)
                push(p1[0], p1[1], p1[2], nx, ny, nz, 1f, 1f)
                push(p2[0], p2[1], p2[2], nx, ny, nz, 1f, 0f)
                push(p0[0], p0[1], p0[2], nx, ny, nz, 0f, 1f)
                push(p2[0], p2[1], p2[2], nx, ny, nz, 1f, 0f)
                push(p3[0], p3[1], p3[2], nx, ny, nz, 0f, 0f)
            }
            val h = 0.5f
            // Front (+Z)
            quad(floatArrayOf(-h, -h, h), floatArrayOf(h, -h, h), floatArrayOf(h, h, h), floatArrayOf(-h, h, h), 0f, 0f, 1f)
            // Back (-Z)
            quad(floatArrayOf(h, -h, -h), floatArrayOf(-h, -h, -h), floatArrayOf(-h, h, -h), floatArrayOf(h, h, -h), 0f, 0f, -1f)
            // Left (-X)
            quad(floatArrayOf(-h, -h, -h), floatArrayOf(-h, -h, h), floatArrayOf(-h, h, h), floatArrayOf(-h, h, -h), -1f, 0f, 0f)
            // Right (+X)
            quad(floatArrayOf(h, -h, h), floatArrayOf(h, -h, -h), floatArrayOf(h, h, -h), floatArrayOf(h, h, h), 1f, 0f, 0f)
            // Top (+Y)
            quad(floatArrayOf(-h, h, h), floatArrayOf(h, h, h), floatArrayOf(h, h, -h), floatArrayOf(-h, h, -h), 0f, 1f, 0f)
            // Bottom (-Y)
            quad(floatArrayOf(-h, -h, -h), floatArrayOf(h, -h, -h), floatArrayOf(h, -h, h), floatArrayOf(-h, -h, h), 0f, -1f, 0f)
            val arr = v.toFloatArray()
            return GlMesh(arr, arr.size / FLOATS_PER_VERTEX)
        }

        /** Flat XZ ground quad centered at origin (1x1). */
        fun createGroundQuad(): GlMesh {
            val h = 0.5f
            val arr = floatArrayOf(
                -h, 0f, h, 0f, 1f, 0f, 0f, 1f,
                h, 0f, h, 0f, 1f, 0f, 1f, 1f,
                h, 0f, -h, 0f, 1f, 0f, 1f, 0f,
                -h, 0f, h, 0f, 1f, 0f, 0f, 1f,
                h, 0f, -h, 0f, 1f, 0f, 1f, 0f,
                -h, 0f, -h, 0f, 1f, 0f, 0f, 0f,
            )
            return GlMesh(arr, 6)
        }

        /** Smooth sphere of radius 0.5 centered at origin (for head/joints/orbs). */
        fun createSphere(stacks: Int = 10, slices: Int = 14): GlMesh {
            val v = ArrayList<Float>()
            fun pushSph(phi: Double, theta: Double) {
                val x = (sin(phi) * cos(theta)).toFloat()
                val y = cos(phi).toFloat()
                val z = (sin(phi) * sin(theta)).toFloat()
                v.add(x * 0.5f); v.add(y * 0.5f); v.add(z * 0.5f)
                v.add(x); v.add(y); v.add(z)
                v.add((theta / (2.0 * PI)).toFloat())
                v.add((phi / PI).toFloat())
            }
            for (i in 0 until stacks) {
                val p0 = PI * i / stacks
                val p1 = PI * (i + 1) / stacks
                for (j in 0 until slices) {
                    val t0 = 2.0 * PI * j / slices
                    val t1 = 2.0 * PI * (j + 1) / slices
                    pushSph(p0, t0); pushSph(p1, t0); pushSph(p1, t1)
                    pushSph(p0, t0); pushSph(p1, t1); pushSph(p0, t1)
                }
            }
            val arr = v.toFloatArray()
            return GlMesh(arr, arr.size / FLOATS_PER_VERTEX)
        }

        /** Torus hoop facing Z axis (for aerial swing rings and reticle). */
        fun createTorus(majorRadius: Float = 1f, minorRadius: Float = 0.085f, majorSeg: Int = 28, minorSeg: Int = 10): GlMesh {
            val v = ArrayList<Float>()
            fun pushT(u: Double, w: Double) {
                val cu = cos(u).toFloat()
                val su = sin(u).toFloat()
                val cw = cos(w).toFloat()
                val sw = sin(w).toFloat()
                val r = majorRadius + minorRadius * cw
                val x = r * cu
                val y = r * su
                val z = minorRadius * sw
                val nx = cw * cu
                val ny = cw * su
                val nz = sw
                v.add(x); v.add(y); v.add(z)
                v.add(nx); v.add(ny); v.add(nz)
                v.add((u / (2.0 * PI)).toFloat())
                v.add((w / (2.0 * PI)).toFloat())
            }
            for (i in 0 until majorSeg) {
                val u0 = 2.0 * PI * i / majorSeg
                val u1 = 2.0 * PI * (i + 1) / majorSeg
                for (j in 0 until minorSeg) {
                    val w0 = 2.0 * PI * j / minorSeg
                    val w1 = 2.0 * PI * (j + 1) / minorSeg
                    pushT(u0, w0); pushT(u1, w0); pushT(u1, w1)
                    pushT(u0, w0); pushT(u1, w1); pushT(u0, w1)
                }
            }
            val arr = v.toFloatArray()
            return GlMesh(arr, arr.size / FLOATS_PER_VERTEX)
        }

        /** Inverted dome sky sphere centered at origin. */
        fun createSkyDome(stacks: Int = 12, slices: Int = 20): GlMesh {
            val v = ArrayList<Float>()
            fun pushS(phi: Double, theta: Double) {
                val x = (sin(phi) * cos(theta)).toFloat()
                val y = cos(phi).toFloat()
                val z = (sin(phi) * sin(theta)).toFloat()
                v.add(x); v.add(y); v.add(z)
                v.add(-x); v.add(-y); v.add(-z)
                v.add(0f); v.add(0f)
            }
            for (i in 0 until stacks) {
                val p0 = PI * i / stacks
                val p1 = PI * (i + 1) / stacks
                for (j in 0 until slices) {
                    val t0 = 2.0 * PI * j / slices
                    val t1 = 2.0 * PI * (j + 1) / slices
                    // Winding inward
                    pushS(p0, t0); pushS(p1, t1); pushS(p1, t0)
                    pushS(p0, t0); pushS(p0, t1); pushS(p1, t1)
                }
            }
            val arr = v.toFloatArray()
            return GlMesh(arr, arr.size / FLOATS_PER_VERTEX)
        }
    }
}
