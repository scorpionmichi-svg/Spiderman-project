package com.example.game

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

/**
 * Deterministic infinite Manhattan-style skyscraper grid centered around grand avenues.
 * Avenues run along the Z axis (player travels primarily toward -Z) with cross-streets along X.
 */
class CityGenerator {
    companion object {
        const val CELL_X = 64f
        const val CELL_Z = 68f
        const val AVENUE_HALF_WIDTH = 19f // Buildings line both sides of X = 0, +-64, +-128...
        const val STREET_HALF_GAP = 14f
        const val VISIBLE_RANGE_X = 4
        const val VISIBLE_RANGE_Z_AHEAD = 7
        const val VISIBLE_RANGE_Z_BEHIND = 2
    }

    private val buildingCache = HashMap<Long, Building>(256)
    private val ringCache = HashMap<Long, AerialRing>(64)
    private val coinCache = HashMap<Long, CollectibleCoin>(160)

    fun resetRings() {
        ringCache.clear()
        coinCache.clear()
    }

    private fun packKey(gx: Int, gz: Int): Long {
        return (gx.toLong() shl 32) or (gz.toLong() and 0xFFFFFFFFL)
    }

    private fun hash(a: Int, b: Int, seed: Int): Float {
        var h = a * 374761393 + b * 668265263 + seed * 2147483647
        h = (h xor (h shr 13)) * 1274126177
        h = h xor (h shr 16)
        return ((h and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat())
    }

    /**
     * Grid index gx = 0 is the block directly to the right of X = 0 avenue,
     * gx = -1 is the block directly to the left of X = 0 avenue.
     */
    fun getBuilding(gx: Int, gz: Int): Building {
        val key = packKey(gx, gz)
        buildingCache[key]?.let { return it }

        val centerX = (gx + 0.5f) * CELL_X
        val centerZ = (gz + 0.5f) * CELL_Z

        val r1 = hash(gx, gz, 11)
        val r2 = hash(gx, gz, 29)
        val r3 = hash(gx, gz, 47)
        val r4 = hash(gx, gz, 73)
        val r5 = hash(gx, gz, 97)

        val halfW = (CELL_X * 0.5f - AVENUE_HALF_WIDTH) + r1 * 2.5f
        val halfD = (CELL_Z * 0.5f - STREET_HALF_GAP) + (r2 - 0.5f) * 3.5f

        // Taller dramatic skyline near the central avenue, with nice vertical rhythm
        val distFromCenter = abs(gx + 0.5f)
        val baseHeight = 56f + r3 * 68f + (if (r4 > 0.72f) 42f else 0f)
        val height = max(48f, baseHeight - distFromCenter * 2.5f + sin(gz * 0.35f) * 14f)

        val styleIndex = ((r5 * 4f).toInt()).coerceIn(0, 3)

        // Subtle architectural color tints per building
        val tintR: Float
        val tintG: Float
        val tintB: Float
        when (styleIndex) {
            0 -> { // Modern cobalt glass curtain wall
                tintR = 0.74f + r1 * 0.16f
                tintG = 0.84f + r2 * 0.12f
                tintB = 0.96f + r3 * 0.04f
            }
            1 -> { // Golden Art Deco limestone
                tintR = 0.95f - r1 * 0.08f
                tintG = 0.84f - r2 * 0.08f
                tintB = 0.70f - r3 * 0.08f
            }
            2 -> { // Sleek charcoal steel tower
                tintR = 0.62f + r1 * 0.12f
                tintG = 0.68f + r2 * 0.12f
                tintB = 0.78f + r3 * 0.12f
            }
            else -> { // Warm terracotta brick classic
                tintR = 0.92f - r1 * 0.10f
                tintG = 0.72f - r2 * 0.10f
                tintB = 0.62f - r3 * 0.08f
            }
        }

        val hasSetback = height > 74f && r2 > 0.32f
        val setbackHeight = 10f + r4 * 18f
        val setbackScale = 0.62f + r1 * 0.14f
        val hasSpire = height > 98f && r3 > 0.58f
        val spireHeight = 14f + r5 * 22f
        val hasRooftopBox = !hasSpire && r4 > 0.35f

        val isDamaged = r2 > 0.24f
        val tiltZDeg = if (r3 > 0.58f) (r4 - 0.5f) * 14f else 0f
        val tiltXDeg = if (r1 > 0.68f) (r5 - 0.5f) * 8f else 0f
        val hasFire = r4 > 0.45f

        val b = Building(
            gx = gx,
            gz = gz,
            centerX = centerX,
            centerZ = centerZ,
            halfW = halfW,
            halfD = halfD,
            height = height,
            styleIndex = styleIndex,
            tintR = tintR,
            tintG = tintG,
            tintB = tintB,
            hasSetback = hasSetback,
            setbackHeight = setbackHeight,
            setbackScale = setbackScale,
            hasSpire = hasSpire,
            spireHeight = spireHeight,
            hasRooftopBox = hasRooftopBox,
            isDamaged = isDamaged,
            tiltZDeg = tiltZDeg,
            tiltXDeg = tiltXDeg,
            hasFire = hasFire,
            rubbleSeed = r5,
        )
        buildingCache[key] = b
        return b
    }

    fun collectNearbyBuildings(playerPos: Vec3, out: MutableList<Building>) {
        out.clear()
        val pgx = floor(playerPos.x / CELL_X).toInt()
        val pgz = floor(playerPos.z / CELL_Z).toInt()

        for (dz in -VISIBLE_RANGE_Z_AHEAD..VISIBLE_RANGE_Z_BEHIND) {
            for (dx in -VISIBLE_RANGE_X..VISIBLE_RANGE_X) {
                out.add(getBuilding(pgx + dx, pgz + dz))
            }
        }

        // Prevent unbounded cache growth on very long sessions
        if (buildingCache.size > 600) {
            val iter = buildingCache.entries.iterator()
            while (iter.hasNext()) {
                val b = iter.next().value
                if (abs(b.gx - pgx) > 10 || abs(b.gz - pgz) > 14) {
                    iter.remove()
                }
            }
        }
    }

    fun collectNearbyRings(playerPos: Vec3, out: MutableList<AerialRing>) {
        out.clear()
        val currentIdx = floor(-playerPos.z / 52f).toInt()
        val aveIndex = floor((playerPos.x + CELL_X * 0.5f) / CELL_X).toInt()
        val aveCenterX = aveIndex * CELL_X

        for (i in (currentIdx - 1)..(currentIdx + 8)) {
            if (i < 1) continue
            val ringZ = -i * 52f - 28f
            val key = packKey(aveIndex, i)
            val existing = ringCache[key]
            if (existing != null) {
                out.add(existing)
            } else {
                // Smooth meandering path down the canyon encourages carving & timing releases
                val sway = sin(i * 0.85f) * 8.5f
                val waveY = 27f + sin(i * 1.15f + 0.5f) * 11f
                val isGolden = (i % 4 == 0)
                val ring = AerialRing(
                    id = key,
                    x = aveCenterX + sway,
                    y = waveY,
                    z = ringZ,
                    radius = if (isGolden) 5.2f else 4.6f,
                    isGolden = isGolden,
                )
                ringCache[key] = ring
                out.add(ring)
            }
        }

        if (ringCache.size > 160) {
            val iter = ringCache.entries.iterator()
            while (iter.hasNext()) {
                val r = iter.next().value
                if (r.z > playerPos.z + 120f || r.z < playerPos.z - 650f) {
                    iter.remove()
                }
            }
        }
    }

    fun collectNearbyCoins(playerPos: Vec3, out: MutableList<CollectibleCoin>) {
        out.clear()
        val currentIdx = floor(-playerPos.z / 26f).toInt()
        val aveIndex = floor((playerPos.x + CELL_X * 0.5f) / CELL_X).toInt()
        val aveCenterX = aveIndex * CELL_X

        for (i in (currentIdx - 2)..(currentIdx + 12)) {
            if (i < 1) continue
            val groupIdx = i / 4
            // Graceful arc clusters of 4 coins down the avenue
            val key = packKey(aveIndex + 1000, i)
            val existing = coinCache[key]
            if (existing != null) {
                out.add(existing)
            } else {
                val phase = (i % 4) / 3f
                val sideSway = sin(groupIdx * 1.1f) * 9.5f
                val coinZ = -i * 26f - 18f
                val coinY = 23f + sin(phase * Math.PI.toFloat()) * 11f
                val coin = CollectibleCoin(
                    id = key,
                    pos = Vec3(aveCenterX + sideSway, coinY, coinZ),
                )
                coinCache[key] = coin
                out.add(coin)
            }
        }

        if (coinCache.size > 240) {
            val iter = coinCache.entries.iterator()
            while (iter.hasNext()) {
                val c = iter.next().value
                if (c.pos.z > playerPos.z + 100f || c.pos.z < playerPos.z - 420f) {
                    iter.remove()
                }
            }
        }
    }
}
