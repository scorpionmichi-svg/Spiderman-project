package com.example.game

import android.opengl.Matrix
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Renders an articulated 3D Spider-Man superhero mesh with classic red & blue suit,
 * dark web-grid straps, chest & back spider emblems, and glowing white angled mask eyes.
 * Dynamically animates swinging arm aimed straight toward the web anchor, mid-air flips,
 * dive poses, and dual-arm Web-Zip lunges.
 */
class SpiderModel(
    private val boxMesh: GlMesh,
    private val sphereMesh: GlMesh,
) {
    private val mRoot = FloatArray(16)
    private val mTorso = FloatArray(16)
    private val mPart = FloatArray(16)
    private val mArm = FloatArray(16)
    private val mFore = FloatArray(16)
    private val mLeg = FloatArray(16)
    private val mCalf = FloatArray(16)

    // Exposed hand anchor position in world space so web line starts directly from the glove!
    val webHandWorldPos = Vec3()

    /**
     * @param drawPart callback taking (mesh, modelMatrix, colorRgba, emissiveStrength)
     */
    fun draw(
        pos: Vec3,
        yawDeg: Float,
        pitchDeg: Float,
        rollDeg: Float,
        flipAngleDeg: Float,
        isSwinging: Boolean,
        swingSide: Int, // -1 left hand, +1 right hand
        anchorPos: Vec3,
        isZipping: Boolean,
        animTime: Float,
        speedRatio: Float,
        suit: SpiderSuit,
        drawPart: (GlMesh, FloatArray, FloatArray, Float) -> Unit,
    ) {
        val redSuit = suit.primary
        val redDark = suit.primaryDark
        val blueSuit = suit.secondary
        val blackWeb = suit.detail
        val emblemColor = suit.emblem
        val eyeWhite = suit.eyeColor
        val primEm = suit.primaryEmissive
        val secEm = suit.secondaryEmissive
        val embEm = suit.emblemEmissive

        // Compute root transform positioned at hero center of mass
        Matrix.setIdentityM(mRoot, 0)
        Matrix.translateM(mRoot, 0, pos.x, pos.y, pos.z)
        Matrix.rotateM(mRoot, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(mRoot, 0, rollDeg, 0f, 0f, 1f)
        Matrix.rotateM(mRoot, 0, pitchDeg + flipAngleDeg, 1f, 0f, 0f)

        // Hero slightly enlarged (~1.3x real scale) for dramatic visual readability in skyline shots
        val scale = 1.28f
        Matrix.scaleM(mRoot, 0, scale, scale, scale)

        // Subtle torso breath / sway
        val sway = sin(animTime * 6.5f) * (if (isSwinging) 3f else 6f * speedRatio)

        // --- TORSO (Upper primary chest + lower secondary waist + belt + spider emblem) ---
        Matrix.setIdentityM(mTorso, 0)
        Matrix.multiplyMM(mTorso, 0, mRoot, 0, mTorso, 0)

        // Upper chest
        drawBox(mTorso, 0f, 0.28f, 0f, 0.56f, 0.50f, 0.30f, redSuit, primEm, drawPart)
        // Side torso panels for iconic silhouette
        drawBox(mTorso, -0.26f, 0.14f, 0f, 0.10f, 0.44f, 0.27f, blueSuit, secEm, drawPart)
        drawBox(mTorso, 0.26f, 0.14f, 0f, 0.10f, 0.44f, 0.27f, blueSuit, secEm, drawPart)
        // V-belt
        drawBox(mTorso, 0f, -0.06f, 0f, 0.48f, 0.14f, 0.28f, redSuit, primEm * 0.8f, drawPart)
        // Lower pelvis / hips
        drawBox(mTorso, 0f, -0.26f, 0f, 0.44f, 0.26f, 0.27f, blueSuit, secEm, drawPart)
        // Belt trim
        drawBox(mTorso, 0f, -0.01f, 0f, 0.50f, 0.04f, 0.30f, blackWeb, 0f, drawPart)
        // Chest center stripe down toward belt
        drawBox(mTorso, 0f, 0.04f, 0.01f, 0.22f, 0.26f, 0.30f, redSuit, primEm * 0.8f, drawPart)

        // Back spider emblem (visible to third-person camera!)
        drawBox(mTorso, 0f, 0.30f, 0.16f, 0.12f, 0.16f, 0.04f, emblemColor, embEm, drawPart)
        drawBox(mTorso, -0.09f, 0.36f, 0.16f, 0.10f, 0.03f, 0.04f, emblemColor, embEm, drawPart)
        drawBox(mTorso, 0.09f, 0.36f, 0.16f, 0.10f, 0.03f, 0.04f, emblemColor, embEm, drawPart)
        drawBox(mTorso, -0.11f, 0.28f, 0.16f, 0.12f, 0.03f, 0.04f, emblemColor, embEm, drawPart)
        drawBox(mTorso, 0.11f, 0.28f, 0.16f, 0.12f, 0.03f, 0.04f, emblemColor, embEm, drawPart)
        drawBox(mTorso, -0.09f, 0.20f, 0.16f, 0.10f, 0.03f, 0.04f, emblemColor, embEm, drawPart)
        drawBox(mTorso, 0.09f, 0.20f, 0.16f, 0.10f, 0.03f, 0.04f, emblemColor, embEm, drawPart)

        // Chest spider emblem (front -Z)
        drawBox(mTorso, 0f, 0.30f, -0.16f, 0.11f, 0.16f, 0.04f, emblemColor, embEm, drawPart)
        drawBox(mTorso, -0.10f, 0.32f, -0.16f, 0.12f, 0.03f, 0.04f, emblemColor, embEm, drawPart)
        drawBox(mTorso, 0.10f, 0.32f, -0.16f, 0.12f, 0.03f, 0.04f, emblemColor, embEm, drawPart)

        // --- HEAD (Mask + web straps + angled glowing eyes) ---
        Matrix.setIdentityM(mPart, 0)
        Matrix.translateM(mPart, 0, 0f, 0.72f, -0.04f)
        Matrix.rotateM(mPart, 0, if (isSwinging) -18f else 10f, 1f, 0f, 0f)
        Matrix.rotateM(mPart, 0, sway * 0.4f, 0f, 1f, 0f)
        val mHead = FloatArray(16)
        Matrix.multiplyMM(mHead, 0, mTorso, 0, mPart, 0)

        // Neck
        drawBox(mTorso, 0f, 0.56f, -0.01f, 0.20f, 0.14f, 0.20f, redDark, primEm * 0.5f, drawPart)
        // Head sphere
        val mHeadSphere = FloatArray(16)
        Matrix.setIdentityM(mPart, 0)
        Matrix.scaleM(mPart, 0, 0.40f, 0.47f, 0.43f)
        Matrix.multiplyMM(mHeadSphere, 0, mHead, 0, mPart, 0)
        drawPart(sphereMesh, mHeadSphere, redSuit, primEm * 1.2f)

        // Vertical & horizontal mask web lines
        drawBox(mHead, 0f, 0.02f, -0.20f, 0.02f, 0.36f, 0.04f, blackWeb, 0f, drawPart)
        drawBox(mHead, 0f, 0.02f, 0.20f, 0.02f, 0.36f, 0.04f, blackWeb, 0f, drawPart)
        drawBox(mHead, 0f, 0.04f, 0f, 0.39f, 0.02f, 0.41f, blackWeb, 0f, drawPart)

        // Glowing angled eyes with bold border frames!
        drawEye(mHead, -0.095f, 0.04f, -0.19f, 18f, blackWeb, eyeWhite, drawPart)
        drawEye(mHead, 0.095f, 0.04f, -0.19f, -18f, blackWeb, eyeWhite, drawPart)

        // --- ARMS ---
        val useLeftWeb = isSwinging && swingSide <= 0
        val useRightWeb = isSwinging && swingSide > 0

        val leftShoulderPitch: Float
        val leftShoulderRoll: Float
        val leftElbowPitch: Float
        val rightShoulderPitch: Float
        val rightShoulderRoll: Float
        val rightElbowPitch: Float

        when {
            isZipping -> {
                // Dual-arm straight forward lunge firing both webs!
                leftShoulderPitch = -112f; leftShoulderRoll = -16f; leftElbowPitch = -10f
                rightShoulderPitch = -112f; rightShoulderRoll = 16f; rightElbowPitch = -10f
            }
            useLeftWeb -> {
                // Left arm stretched high forward toward anchor, right arm trailing heroically
                leftShoulderPitch = -142f; leftShoulderRoll = -22f; leftElbowPitch = -8f
                rightShoulderPitch = 28f + sway; rightShoulderRoll = 42f; rightElbowPitch = -48f
            }
            useRightWeb -> {
                // Right arm stretched high forward toward anchor, left arm trailing heroically
                rightShoulderPitch = -142f; rightShoulderRoll = 22f; rightElbowPitch = -8f
                leftShoulderPitch = 28f - sway; leftShoulderRoll = -42f; leftElbowPitch = -48f
            }
            else -> {
                // Aerodynamic mid-air dive / freefall pose
                leftShoulderPitch = 36f + sway; leftShoulderRoll = -46f; leftElbowPitch = -32f
                rightShoulderPitch = 36f - sway; rightShoulderRoll = 46f; rightElbowPitch = -32f
            }
        }

        val leftHand = drawArm(mTorso, -0.34f, 0.44f, 0f, leftShoulderPitch, leftShoulderRoll, leftElbowPitch, suit, drawPart)
        val rightHand = drawArm(mTorso, 0.34f, 0.44f, 0f, rightShoulderPitch, rightShoulderRoll, rightElbowPitch, suit, drawPart)

        if (isZipping) {
            webHandWorldPos.set(
                (leftHand[0] + rightHand[0]) * 0.5f,
                (leftHand[1] + rightHand[1]) * 0.5f,
                (leftHand[2] + rightHand[2]) * 0.5f,
            )
        } else if (useLeftWeb) {
            webHandWorldPos.set(leftHand[0], leftHand[1], leftHand[2])
        } else if (useRightWeb) {
            webHandWorldPos.set(rightHand[0], rightHand[1], rightHand[2])
        } else {
            webHandWorldPos.set(rightHand[0], rightHand[1], rightHand[2])
        }

        // --- LEGS ---
        val leftHipPitch: Float
        val leftKneePitch: Float
        val rightHipPitch: Float
        val rightKneePitch: Float

        when {
            isZipping -> {
                leftHipPitch = 42f; leftKneePitch = 62f
                rightHipPitch = 14f; rightKneePitch = 36f
            }
            isSwinging -> {
                // Iconic dynamic crouched Spider-Man swing leg tuck (asymmetric!)
                leftHipPitch = -48f + sway * 0.6f; leftKneePitch = 82f
                rightHipPitch = 18f - sway * 0.6f; rightKneePitch = 66f
            }
            flipAngleDeg != 0f -> {
                // Tight acrobatic somersault tuck
                leftHipPitch = -68f; leftKneePitch = 98f
                rightHipPitch = -62f; rightKneePitch = 92f
            }
            else -> {
                // Dynamic aerial dive stride
                leftHipPitch = 12f + sway; leftKneePitch = 38f
                rightHipPitch = -20f - sway; rightKneePitch = 68f
            }
        }

        drawLeg(mTorso, -0.15f, -0.36f, 0f, leftHipPitch, -6f, leftKneePitch, suit, drawPart)
        drawLeg(mTorso, 0.15f, -0.36f, 0f, rightHipPitch, 6f, rightKneePitch, suit, drawPart)
    }

    private fun drawEye(
        mHead: FloatArray,
        x: Float,
        y: Float,
        z: Float,
        angleZ: Float,
        frameColor: FloatArray,
        lensColor: FloatArray,
        drawPart: (GlMesh, FloatArray, FloatArray, Float) -> Unit,
    ) {
        val mEye = FloatArray(16)
        Matrix.setIdentityM(mEye, 0)
        Matrix.translateM(mEye, 0, x, y, z)
        Matrix.rotateM(mEye, 0, angleZ, 0f, 0f, 1f)
        Matrix.multiplyMM(mEye, 0, mHead, 0, mEye, 0)

        // Frame
        drawBox(mEye, 0f, 0f, 0f, 0.145f, 0.115f, 0.045f, frameColor, 0f, drawPart)
        // Bright lens (emissive!)
        drawBox(mEye, 0f, 0f, -0.012f, 0.105f, 0.072f, 0.045f, lensColor, 0.92f, drawPart)
    }

    private fun drawArm(
        mTorso: FloatArray,
        sx: Float,
        sy: Float,
        sz: Float,
        pitchDeg: Float,
        rollDeg: Float,
        elbowPitchDeg: Float,
        suit: SpiderSuit,
        drawPart: (GlMesh, FloatArray, FloatArray, Float) -> Unit,
    ): FloatArray {
        val redSuit = suit.primary
        val redDark = suit.primaryDark
        val blueSuit = suit.secondary
        val blackWeb = suit.detail
        val primEm = suit.primaryEmissive
        val secEm = suit.secondaryEmissive

        Matrix.setIdentityM(mArm, 0)
        Matrix.translateM(mArm, 0, sx, sy, sz)
        Matrix.rotateM(mArm, 0, rollDeg, 0f, 0f, 1f)
        Matrix.rotateM(mArm, 0, pitchDeg, 1f, 0f, 0f)
        val mUpper = FloatArray(16)
        Matrix.multiplyMM(mUpper, 0, mTorso, 0, mArm, 0)

        // Shoulder cap + inner upper arm
        drawBox(mUpper, 0f, -0.03f, 0f, 0.19f, 0.17f, 0.19f, redSuit, primEm, drawPart)
        drawBox(mUpper, 0f, -0.22f, 0f, 0.145f, 0.30f, 0.145f, blueSuit, secEm, drawPart)
        // Outer stripe along upper arm
        drawBox(mUpper, if (sx < 0) -0.04f else 0.04f, -0.20f, -0.02f, 0.085f, 0.32f, 0.12f, redSuit, primEm * 0.8f, drawPart)

        // Forearm
        Matrix.setIdentityM(mFore, 0)
        Matrix.translateM(mFore, 0, 0f, -0.38f, 0f)
        Matrix.rotateM(mFore, 0, elbowPitchDeg, 1f, 0f, 0f)
        val mForeWorld = FloatArray(16)
        Matrix.multiplyMM(mForeWorld, 0, mUpper, 0, mFore, 0)

        // Forearm glove & wrist band
        drawBox(mForeWorld, 0f, -0.18f, 0f, 0.135f, 0.34f, 0.135f, redSuit, primEm, drawPart)
        drawBox(mForeWorld, 0f, -0.06f, 0f, 0.145f, 0.035f, 0.145f, blackWeb, 0f, drawPart)
        // Fist/hand
        drawBox(mForeWorld, 0f, -0.38f, 0f, 0.13f, 0.14f, 0.13f, redDark, primEm * 0.7f, drawPart)

        // Return hand tip in world coordinates for exact web line attachment!
        val localTip = floatArrayOf(0f, -0.44f, 0f, 1f)
        val worldTip = FloatArray(4)
        Matrix.multiplyMV(worldTip, 0, mForeWorld, 0, localTip, 0)
        return worldTip
    }

    private fun drawLeg(
        mTorso: FloatArray,
        hx: Float,
        hy: Float,
        hz: Float,
        hipPitchDeg: Float,
        hipRollDeg: Float,
        kneePitchDeg: Float,
        suit: SpiderSuit,
        drawPart: (GlMesh, FloatArray, FloatArray, Float) -> Unit,
    ) {
        val redSuit = suit.primary
        val redDark = suit.primaryDark
        val blueSuit = suit.secondary
        val blackWeb = suit.detail
        val primEm = suit.primaryEmissive
        val secEm = suit.secondaryEmissive

        Matrix.setIdentityM(mLeg, 0)
        Matrix.translateM(mLeg, 0, hx, hy, hz)
        Matrix.rotateM(mLeg, 0, hipRollDeg, 0f, 0f, 1f)
        Matrix.rotateM(mLeg, 0, hipPitchDeg, 1f, 0f, 0f)
        val mThigh = FloatArray(16)
        Matrix.multiplyMM(mThigh, 0, mTorso, 0, mLeg, 0)

        // Thigh
        drawBox(mThigh, 0f, -0.26f, 0f, 0.20f, 0.48f, 0.20f, blueSuit, secEm, drawPart)

        // Calf & boot
        Matrix.setIdentityM(mCalf, 0)
        Matrix.translateM(mCalf, 0, 0f, -0.50f, 0f)
        Matrix.rotateM(mCalf, 0, kneePitchDeg, 1f, 0f, 0f)
        val mCalfWorld = FloatArray(16)
        Matrix.multiplyMM(mCalfWorld, 0, mThigh, 0, mCalf, 0)

        // Boot shin + cuff band
        drawBox(mCalfWorld, 0f, -0.24f, 0f, 0.175f, 0.46f, 0.175f, redSuit, primEm, drawPart)
        drawBox(mCalfWorld, 0f, -0.04f, 0f, 0.185f, 0.04f, 0.185f, blackWeb, 0f, drawPart)
        // Boot foot angled forward
        drawBox(mCalfWorld, 0f, -0.49f, -0.08f, 0.165f, 0.11f, 0.29f, redDark, primEm * 0.7f, drawPart)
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
        val mWorld = FloatArray(16)
        Matrix.multiplyMM(mWorld, 0, parent, 0, mLocal, 0)
        drawPart(boxMesh, mWorld, color, emissive)
    }
}
