package com.example.game

import android.opengl.Matrix
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders the 3D Final Boss: Magneto hovering majestically with a billowing purple cape,
 * iconic horned crimson-purple helmet, orbiting steel debris, magnetic energy aura,
 * and a massive pulsing Doomsday Magnetic Bomb!
 */
class MagnetoBossModel(
    private val boxMesh: GlMesh,
    private val sphereMesh: GlMesh,
    private val torusMesh: GlMesh,
) {
    private val mRoot = FloatArray(16)
    private val mPart = FloatArray(16)
    private val mWorld = FloatArray(16)

    private val crimsonArmor = floatArrayOf(0.76f, 0.09f, 0.16f, 1f)
    private val royalPurple = floatArrayOf(0.42f, 0.11f, 0.56f, 1f)
    private val darkMetal = floatArrayOf(0.16f, 0.18f, 0.24f, 1f)
    private val steelGirder = floatArrayOf(0.42f, 0.46f, 0.54f, 1f)
    private val faceShadow = floatArrayOf(0.11f, 0.07f, 0.10f, 1f)
    private val eyeGlow = floatArrayOf(1.0f, 0.90f, 1.0f, 1f)
    private val magMagenta = floatArrayOf(0.88f, 0.25f, 1.0f, 0.90f)
    private val magCyan = floatArrayOf(0.32f, 0.88f, 1.0f, 0.80f)
    private val bombCoreRed = floatArrayOf(1.0f, 0.18f, 0.12f, 1f)
    private val bombCoreHot = floatArrayOf(1.0f, 0.84f, 0.28f, 1f)
    private val strikeGold = floatArrayOf(1.0f, 0.85f, 0.22f, 0.92f)

    fun draw(
        bossPos: Vec3,
        bombPos: Vec3,
        animTime: Float,
        health: Int,
        maxHealth: Int,
        inStrikeRange: Boolean,
        bombUrgency: Float, // 0..1 (1 when timer almost out)
        hitFlash: Float, // 0..1
        drawPart: (GlMesh, FloatArray, FloatArray, Float) -> Unit,
    ) {
        val hoverBob = sin(animTime * 2.8f) * 1.1f
        val baseY = bossPos.y + hoverBob

        Matrix.setIdentityM(mRoot, 0)
        Matrix.translateM(mRoot, 0, bossPos.x, baseY, bossPos.z)
        // Slight intimidating lean facing back toward pursuing Spider-Man (+Z)
        val swayRoll = sin(animTime * 1.9f) * 6f
        Matrix.rotateM(mRoot, 0, swayRoll, 0f, 0f, 1f)
        // Large dramatic boss silhouette (~2.35x scale so clearly readable from 60m away!)
        Matrix.scaleM(mRoot, 0, 2.35f, 2.35f, 2.35f)

        val armorCol = if (hitFlash > 0.2f) bombCoreHot else crimsonArmor
        val capeCol = if (hitFlash > 0.2f) bombCoreRed else royalPurple

        // --- TORSO & PAULDRONS ---
        drawBox(mRoot, 0f, 0.25f, 0f, 0.72f, 0.62f, 0.36f, armorCol, 0.16f, drawPart)
        drawBox(mRoot, 0f, -0.20f, 0f, 0.56f, 0.34f, 0.30f, capeCol, 0.10f, drawPart)
        // Iconic wide shoulder armor pauldrons
        drawBox(mRoot, -0.48f, 0.44f, 0f, 0.34f, 0.24f, 0.40f, armorCol, 0.18f, drawPart)
        drawBox(mRoot, 0.48f, 0.44f, 0f, 0.34f, 0.24f, 0.40f, armorCol, 0.18f, drawPart)
        // Purple metallic chest harness V
        drawBox(mRoot, 0f, 0.32f, 0.19f, 0.54f, 0.14f, 0.05f, capeCol, 0.15f, drawPart)
        drawBox(mRoot, 0f, 0.32f, -0.19f, 0.54f, 0.14f, 0.05f, capeCol, 0.15f, drawPart)

        // --- BILLOWING PURPLE CAPE (3 articulated fluttering panels!) ---
        val wave1 = sin(animTime * 4.8f) * 14f
        val wave2 = sin(animTime * 4.8f - 1.0f) * 20f
        val wave3 = sin(animTime * 4.8f - 2.0f) * 26f
        val mCape1 = FloatArray(16)
        Matrix.setIdentityM(mPart, 0)
        Matrix.translateM(mPart, 0, 0f, 0.48f, -0.22f)
        Matrix.rotateM(mPart, 0, -22f + wave1, 1f, 0f, 0f)
        Matrix.multiplyMM(mCape1, 0, mRoot, 0, mPart, 0)
        drawBox(mCape1, 0f, -0.38f, 0f, 0.96f, 0.78f, 0.06f, capeCol, 0.12f, drawPart)

        val mCape2 = FloatArray(16)
        Matrix.setIdentityM(mPart, 0)
        Matrix.translateM(mPart, 0, 0f, -0.76f, 0f)
        Matrix.rotateM(mPart, 0, -14f + wave2 * 0.6f, 1f, 0f, 0f)
        Matrix.multiplyMM(mCape2, 0, mCape1, 0, mPart, 0)
        drawBox(mCape2, 0f, -0.38f, 0f, 1.18f, 0.78f, 0.05f, capeCol, 0.14f, drawPart)

        val mCape3 = FloatArray(16)
        Matrix.setIdentityM(mPart, 0)
        Matrix.translateM(mPart, 0, 0f, -0.76f, 0f)
        Matrix.rotateM(mPart, 0, -10f + wave3 * 0.5f, 1f, 0f, 0f)
        Matrix.multiplyMM(mCape3, 0, mCape2, 0, mPart, 0)
        drawBox(mCape3, 0f, -0.32f, 0f, 1.38f, 0.65f, 0.04f, armorCol, 0.16f, drawPart)

        // --- HEAD & ICONIC MAGNETO HELMET ---
        drawSphere(mRoot, 0f, 0.80f, 0f, 0.44f, 0.48f, 0.44f, faceShadow, 0f, drawPart)
        // Crimson helmet dome
        drawSphere(mRoot, 0f, 0.88f, -0.02f, 0.50f, 0.42f, 0.50f, armorCol, 0.22f, drawPart)
        // Purple winged horns on both sides + brow crest
        drawBox(mRoot, -0.26f, 0.90f, 0.10f, 0.09f, 0.36f, 0.24f, capeCol, 0.2f, drawPart)
        drawBox(mRoot, 0.26f, 0.90f, 0.10f, 0.09f, 0.36f, 0.24f, capeCol, 0.2f, drawPart)
        drawBox(mRoot, 0f, 1.08f, 0.12f, 0.14f, 0.22f, 0.28f, capeCol, 0.25f, drawPart)
        // Glowing intense white-violet eyes visible from front (+Z toward player)
        drawBox(mRoot, -0.095f, 0.80f, 0.22f, 0.09f, 0.045f, 0.04f, eyeGlow, 1.0f, drawPart)
        drawBox(mRoot, 0.095f, 0.80f, 0.22f, 0.09f, 0.045f, 0.04f, eyeGlow, 1.0f, drawPart)

        // --- ARMS (Commanding raised magnetic pose!) ---
        val armRaise = sin(animTime * 3.4f) * 10f
        val mLeft = FloatArray(16)
        Matrix.setIdentityM(mPart, 0)
        Matrix.translateM(mPart, 0, -0.54f, 0.38f, 0.06f)
        Matrix.rotateM(mPart, 0, 28f + armRaise, 1f, 0f, 0f)
        Matrix.rotateM(mPart, 0, -34f, 0f, 0f, 1f)
        Matrix.multiplyMM(mLeft, 0, mRoot, 0, mPart, 0)
        drawBox(mLeft, 0f, -0.28f, 0f, 0.20f, 0.56f, 0.20f, armorCol, 0.15f, drawPart)
        drawBox(mLeft, 0f, -0.60f, 0f, 0.24f, 0.22f, 0.24f, capeCol, 0.22f, drawPart)
        drawSphere(mLeft, 0f, -0.78f, 0f, 0.28f, 0.28f, 0.28f, magMagenta, 1.0f, drawPart)

        val mRight = FloatArray(16)
        Matrix.setIdentityM(mPart, 0)
        Matrix.translateM(mPart, 0, 0.54f, 0.38f, 0.06f)
        Matrix.rotateM(mPart, 0, 28f - armRaise, 1f, 0f, 0f)
        Matrix.rotateM(mPart, 0, 34f, 0f, 0f, 1f)
        Matrix.multiplyMM(mRight, 0, mRoot, 0, mPart, 0)
        drawBox(mRight, 0f, -0.28f, 0f, 0.20f, 0.56f, 0.20f, armorCol, 0.15f, drawPart)
        drawBox(mRight, 0f, -0.60f, 0f, 0.24f, 0.22f, 0.24f, capeCol, 0.22f, drawPart)
        drawSphere(mRight, 0f, -0.78f, 0f, 0.28f, 0.28f, 0.28f, magMagenta, 1.0f, drawPart)

        // --- LEGS (Hovering levitation stance) ---
        drawBox(mRoot, -0.20f, -0.68f, 0.04f, 0.24f, 0.66f, 0.24f, armorCol, 0.14f, drawPart)
        drawBox(mRoot, 0.20f, -0.76f, -0.04f, 0.24f, 0.66f, 0.24f, armorCol, 0.14f, drawPart)
        drawBox(mRoot, -0.20f, -1.02f, 0.06f, 0.26f, 0.22f, 0.34f, capeCol, 0.14f, drawPart)
        drawBox(mRoot, 0.20f, -1.10f, -0.02f, 0.26f, 0.22f, 0.34f, capeCol, 0.14f, drawPart)

        // --- MAGNETIC ENERGY AURA & ORBITING STEEL DEBRIS ---
        Matrix.setIdentityM(mPart, 0)
        Matrix.translateM(mPart, 0, bossPos.x, baseY + 0.3f, bossPos.z)
        Matrix.rotateM(mPart, 0, animTime * 75f, 0f, 1f, 0f)
        Matrix.rotateM(mPart, 0, 26f, 1f, 0f, 0f)
        Matrix.scaleM(mPart, 0, 5.2f, 5.2f, 5.2f)
        drawPart(torusMesh, mPart, if (inStrikeRange) strikeGold else magMagenta, 0.95f)

        // Orbiting twisted steel girders magnetically held around Magneto
        for (i in 0 until 4) {
            val angle = animTime * 2.2f + i * (Math.PI.toFloat() * 0.5f)
            val gx = bossPos.x + cos(angle) * 6.5f
            val gy = baseY + sin(angle * 1.6f) * 2.4f
            val gz = bossPos.z + sin(angle) * 6.5f
            Matrix.setIdentityM(mWorld, 0)
            Matrix.translateM(mWorld, 0, gx, gy, gz)
            Matrix.rotateM(mWorld, 0, animTime * 110f + i * 45f, 1f, 1f, 0f)
            Matrix.scaleM(mWorld, 0, 0.85f, 0.85f, 4.6f)
            drawPart(boxMesh, mWorld, steelGirder, 0.1f)
        }

        // --- GIANT DOOMSDAY MAGNETIC BOMB ---
        val pulseFreq = 6f + bombUrgency * 18f + (maxHealth - health) * 4f
        val pulse = 0.5f + 0.5f * sin(animTime * pulseFreq)
        val bombScale = 6.2f + pulse * (0.45f + bombUrgency * 0.45f)
        val coreColor = if (pulse > 0.55f) bombCoreHot else bombCoreRed

        Matrix.setIdentityM(mPart, 0)
        Matrix.translateM(mPart, 0, bombPos.x, bombPos.y + hoverBob * 0.7f, bombPos.z)

        // Dark armored outer bomb sphere
        drawSphere(mPart, 0f, 0f, 0f, bombScale, bombScale, bombScale, darkMetal, 0.18f, drawPart)

        // Glowing warning core band rings crossing the bomb
        Matrix.setIdentityM(mWorld, 0)
        Matrix.translateM(mWorld, 0, bombPos.x, bombPos.y + hoverBob * 0.7f, bombPos.z)
        Matrix.rotateM(mWorld, 0, animTime * 90f, 1f, 0.4f, 0f)
        Matrix.scaleM(mWorld, 0, bombScale * 0.58f, bombScale * 0.58f, bombScale * 0.58f)
        drawPart(torusMesh, mWorld, coreColor, 1.0f)

        Matrix.setIdentityM(mWorld, 0)
        Matrix.translateM(mWorld, 0, bombPos.x, bombPos.y + hoverBob * 0.7f, bombPos.z)
        Matrix.rotateM(mWorld, 0, -animTime * 115f, 0.2f, 1f, 0.6f)
        Matrix.scaleM(mWorld, 0, bombScale * 0.68f, bombScale * 0.68f, bombScale * 0.68f)
        drawPart(torusMesh, mWorld, if (inStrikeRange) strikeGold else magCyan, 0.95f)

        // Blazing hazard core light protruding toward player
        drawSphere(mPart, 0f, 0f, bombScale * 0.42f, 2.2f + pulse * 0.8f, 2.2f + pulse * 0.8f, 1.4f, coreColor, 1.0f, drawPart)

        // Prominent strike-lock pulsing golden halo when Spider-Man gets close!
        if (inStrikeRange) {
            Matrix.setIdentityM(mWorld, 0)
            Matrix.translateM(mWorld, 0, bossPos.x, (baseY + bombPos.y) * 0.5f, bossPos.z + 2f)
            Matrix.rotateM(mWorld, 0, animTime * 180f, 0f, 0f, 1f)
            val lockScale = 7.8f + sin(animTime * 14f) * 0.9f
            Matrix.scaleM(mWorld, 0, lockScale, lockScale, lockScale)
            drawPart(torusMesh, mWorld, strikeGold, 1.0f)
        }
    }

    private fun drawBox(
        parent: FloatArray,
        tx: Float,
        ty: Float,
        tz: Float,
        sx: Float,
        sy: Float,
        sz: Float,
        color: FloatArray,
        emissive: Float,
        drawPart: (GlMesh, FloatArray, FloatArray, Float) -> Unit,
    ) {
        val mLocal = FloatArray(16)
        Matrix.setIdentityM(mLocal, 0)
        Matrix.translateM(mLocal, 0, tx, ty, tz)
        Matrix.scaleM(mLocal, 0, sx, sy, sz)
        val out = FloatArray(16)
        Matrix.multiplyMM(out, 0, parent, 0, mLocal, 0)
        drawPart(boxMesh, out, color, emissive)
    }

    private fun drawSphere(
        parent: FloatArray,
        tx: Float,
        ty: Float,
        tz: Float,
        sx: Float,
        sy: Float,
        sz: Float,
        color: FloatArray,
        emissive: Float,
        drawPart: (GlMesh, FloatArray, FloatArray, Float) -> Unit,
    ) {
        val mLocal = FloatArray(16)
        Matrix.setIdentityM(mLocal, 0)
        Matrix.translateM(mLocal, 0, tx, ty, tz)
        Matrix.scaleM(mLocal, 0, sx, sy, sz)
        val out = FloatArray(16)
        Matrix.multiplyMM(out, 0, parent, 0, mLocal, 0)
        drawPart(sphereMesh, out, color, emissive)
    }
}
