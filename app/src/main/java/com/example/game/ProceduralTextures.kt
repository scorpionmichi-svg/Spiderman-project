package com.example.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.opengl.GLES20
import android.opengl.GLUtils
import kotlin.random.Random

/**
 * Generates crisp procedural textures for Manhattan skyscrapers and avenue streets,
 * eliminating external bitmap assets while giving strong depth and realism.
 */
object ProceduralTextures {

    fun createBuildingTexture(styleIndex: Int): Int {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(1000 + styleIndex * 313)

        // Base facade color
        val bgTop: Int
        val bgBottom: Int
        val cols: Int
        val rows: Int
        val frameColor: Int
        val glassDark: Int
        val glassBright: Int
        val glassWarm: Int

        when (styleIndex) {
            0 -> { // Modern cobalt glass curtain wall
                bgTop = 0xFF284870.toInt()
                bgBottom = 0xFF16253A.toInt()
                cols = 8
                rows = 12
                frameColor = 0xFF101C2C.toInt()
                glassDark = 0xFF1E3A5F.toInt()
                glassBright = 0xFF72A7D9.toInt()
                glassWarm = 0xFFFFDDA1.toInt()
            }
            1 -> { // Golden Art Deco limestone
                bgTop = 0xFFC7B293.toInt()
                bgBottom = 0xFF7A6852.toInt()
                cols = 6
                rows = 10
                frameColor = 0xFF5E4E3D.toInt()
                glassDark = 0xFF2D3342.toInt()
                glassBright = 0xFF7895B8.toInt()
                glassWarm = 0xFFFFCF7D.toInt()
            }
            2 -> { // Dark charcoal steel skyscraper
                bgTop = 0xFF3A4454.toInt()
                bgBottom = 0xFF1D232C.toInt()
                cols = 10
                rows = 14
                frameColor = 0xFF14181F.toInt()
                glassDark = 0xFF252F3F.toInt()
                glassBright = 0xFF5F84AB.toInt()
                glassWarm = 0xFFFFC978.toInt()
            }
            else -> { // Classic warm terracotta tower
                bgTop = 0xFFA66B56.toInt()
                bgBottom = 0xFF5E392E.toInt()
                cols = 6
                rows = 10
                frameColor = 0xFF472A22.toInt()
                glassDark = 0xFF232936.toInt()
                glassBright = 0xFF6B85A3.toInt()
                glassWarm = 0xFFFFD88A.toInt()
            }
        }

        paint.shader = LinearGradient(
            0f, 0f, 0f, size.toFloat(),
            bgTop, bgBottom, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        paint.shader = null

        val cellW = size.toFloat() / cols
        val cellH = size.toFloat() / rows
        val padX = cellW * 0.16f
        val padY = cellH * 0.22f

        for (r in 0 until rows) {
            // Subtle architectural cornice line every 4 floors
            if (r % 4 == 0) {
                paint.color = frameColor
                canvas.drawRect(0f, r * cellH, size.toFloat(), r * cellH + 3.5f, paint)
            }
            for (c in 0 until cols) {
                val left = c * cellW + padX
                val top = r * cellH + padY
                val right = (c + 1) * cellW - padX
                val bottom = (r + 1) * cellH - padY

                val p = rng.nextFloat()
                paint.color = when {
                    p > 0.78f -> glassWarm
                    p > 0.44f -> glassBright
                    else -> glassDark
                }
                canvas.drawRect(left, top, right, bottom, paint)

                // Subtle sky reflection diagonal glint inside window
                paint.color = 0x30FFFFFF
                canvas.drawRect(left, top, left + (right - left) * 0.4f, top + (bottom - top) * 0.5f, paint)

                // Crisp dark mullion border
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.6f
                paint.color = frameColor
                canvas.drawRect(left, top, right, bottom, paint)
                paint.style = Paint.Style.FILL
            }
        }

        return uploadTexture(bmp, repeat = true)
    }

    fun createStreetTexture(): Int {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Deep asphalt base
        paint.color = 0xFF282D38.toInt()
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)

        // Subtle asphalt grain
        val rng = Random(42)
        paint.color = 0x16FFFFFF
        for (i in 0 until 600) {
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            canvas.drawRect(x, y, x + 2f, y + 2f, paint)
        }

        // Sidewalks on left and right edges of each tile
        paint.color = 0xFF5D6472.toInt()
        canvas.drawRect(0f, 0f, 34f, size.toFloat(), paint)
        canvas.drawRect(size - 34f, 0f, size.toFloat(), size.toFloat(), paint)

        // Curb highlight lines
        paint.color = 0xFF8B93A3.toInt()
        canvas.drawRect(32f, 0f, 36f, size.toFloat(), paint)
        canvas.drawRect(size - 36f, 0f, size - 32f, size.toFloat(), paint)

        // Double yellow center line
        paint.color = 0xFFF2B63D.toInt()
        canvas.drawRect(size * 0.5f - 6f, 0f, size * 0.5f - 2f, size.toFloat(), paint)
        canvas.drawRect(size * 0.5f + 2f, 0f, size * 0.5f + 6f, size.toFloat(), paint)

        // Crisp dashed lane dividers
        paint.color = 0xFFE2E8F0.toInt()
        for (y in 0 until 4) {
            val top = y * 64f + 10f
            canvas.drawRect(size * 0.30f - 2f, top, size * 0.30f + 2f, top + 34f, paint)
            canvas.drawRect(size * 0.70f - 2f, top, size * 0.70f + 2f, top + 34f, paint)
        }

        // Subtle crosswalk stripes at tile boundary
        paint.color = 0x44FFFFFF
        for (i in 0 until 8) {
            val x = 44f + i * 22f
            canvas.drawRect(x, 0f, x + 12f, 18f, paint)
        }

        return uploadTexture(bmp, repeat = true)
    }

    /**
     * Generates a dramatic molten rogue planet texture with dark volcanic obsidian crust,
     * swirling glowing magma rivers, craters, and smoky atmospheric bands.
     */
    fun createPlanetTexture(): Int {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(707)

        // Dark crimson-obsidian planetary base gradient
        paint.shader = LinearGradient(
            0f, 0f, 0f, size.toFloat(),
            intArrayOf(
                0xFF2B0F18.toInt(),
                0xFF5A1C1C.toInt(),
                0xFF3E1318.toInt(),
                0xFF1F0A10.toInt(),
            ),
            null,
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        paint.shader = null

        // Swirling dusty atmospheric bands
        for (i in 0 until 12) {
            val y = rng.nextFloat() * size
            val h = 6f + rng.nextFloat() * 18f
            paint.color = if (i % 2 == 0) 0x33FF6A2B else 0x2620080C
            canvas.drawRect(0f, y, size.toFloat(), y + h, paint)
        }

        // Glowing lava craters & impact scars
        for (i in 0 until 26) {
            val cx = rng.nextFloat() * size
            val cy = rng.nextFloat() * size
            val r = 6f + rng.nextFloat() * 20f
            paint.color = 0x55180608
            canvas.drawCircle(cx, cy, r * 1.25f, paint)
            paint.color = if (i % 3 == 0) 0xCCFF8C24.toInt() else 0x88FF4518.toInt()
            canvas.drawCircle(cx, cy, r * 0.55f, paint)
            if (i % 4 == 0) {
                paint.color = 0xEEFFE066.toInt()
                canvas.drawCircle(cx, cy, r * 0.25f, paint)
            }
        }

        // Jagged molten tectonic lava fissures across the crust
        paint.style = Paint.Style.STROKE
        for (i in 0 until 14) {
            paint.strokeWidth = 1.6f + rng.nextFloat() * 2.8f
            paint.color = if (i % 2 == 0) 0xDDFF6A1A.toInt() else 0xEEFFD166.toInt()
            var x = rng.nextFloat() * size
            var y = rng.nextFloat() * size
            for (s in 0 until 5) {
                val nx = x + (rng.nextFloat() - 0.5f) * 44f
                val ny = y + (rng.nextFloat() - 0.5f) * 28f
                canvas.drawLine(x, y, nx, ny, paint)
                x = nx; y = ny
            }
        }

        return uploadTexture(bmp, repeat = true)
    }

    private fun uploadTexture(bmp: Bitmap, repeat: Boolean): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_MIN_FILTER,
            GLES20.GL_LINEAR_MIPMAP_LINEAR,
        )
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_MAG_FILTER,
            GLES20.GL_LINEAR,
        )
        val wrap = if (repeat) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bmp.recycle()
        return id
    }
}
