package com.example.game

import kotlin.math.sqrt

data class Vec3(
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
) {
    fun set(nx: Float, ny: Float, nz: Float): Vec3 {
        x = nx
        y = ny
        z = nz
        return this
    }

    fun copyFrom(other: Vec3): Vec3 {
        x = other.x
        y = other.y
        z = other.z
        return this
    }

    fun lengthSquared(): Float = x * x + y * y + z * z

    fun length(): Float = sqrt(lengthSquared())

    fun horizontalLength(): Float = sqrt(x * x + z * z)

    fun dot(other: Vec3): Float = x * other.x + y * other.y + z * other.z

    fun normalize(): Vec3 {
        val len = length()
        if (len > 1e-5f) {
            val inv = 1f / len
            x *= inv
            y *= inv
            z *= inv
        }
        return this
    }

    fun addScaled(other: Vec3, scale: Float): Vec3 {
        x += other.x * scale
        y += other.y * scale
        z += other.z * scale
        return this
    }

    fun immutableCopy(): Vec3 = Vec3(x, y, z)

    companion object {
        fun distance(a: Vec3, b: Vec3): Float {
            val dx = a.x - b.x
            val dy = a.y - b.y
            val dz = a.z - b.z
            return sqrt(dx * dx + dy * dy + dz * dz)
        }

        fun lerp(a: Vec3, b: Vec3, t: Float, out: Vec3): Vec3 {
            out.x = a.x + (b.x - a.x) * t
            out.y = a.y + (b.y - a.y) * t
            out.z = a.z + (b.z - a.z) * t
            return out
        }
    }
}
