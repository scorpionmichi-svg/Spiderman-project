package com.example.game

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Full OpenGL ES 2.0 3D renderer for Spider Swing 3D.
 * Renders sky dome with sun glow, streamed textured skyscrapers with spires/setbacks,
 * avenue roads, articulated 3D Spider-Man, braided animated web lines, anchor reticle,
 * spinning collectible rings, sparks, and atmospheric horizon fog.
 */
class SpiderGlRenderer(
    private val engine: SwingPhysicsEngine,
    private val onSnapshot: (HudSnapshot) -> Unit,
) : GLSurfaceView.Renderer {

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)

    // Smooth chase camera state
    private val camPos = Vec3(0f, 44f, 16f)
    private val camTarget = Vec3(0f, 36f, -18f)
    private var camFov = 62f
    private var camRollDeg = 0f

    // Frame timing
    private var lastFrameNanos = 0L
    private var snapshotTimer = 0f
    private var viewportAspect = 1f

    // Meshes
    private lateinit var boxMesh: GlMesh
    private lateinit var groundMesh: GlMesh
    private lateinit var sphereMesh: GlMesh
    private lateinit var torusMesh: GlMesh
    private lateinit var skyDomeMesh: GlMesh
    private lateinit var spiderModel: SpiderModel
    private lateinit var magnetoBossModel: MagnetoBossModel

    // Dynamic line/ribbon buffer for web strand (up to 24 segments)
    private val webVerts = FloatArray(24 * 3)
    private val webBuffer: FloatBuffer = ByteBuffer.allocateDirect(webVerts.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()

    // Textures
    private val buildingTextures = IntArray(4)
    private var streetTexture = 0
    private var planetTexture = 0

    // Shaders
    private var texProg = 0
    private var solidProg = 0
    private var skyProg = 0
    private var lineProg = 0

    // Cached attribute/uniform handles: Textured lit shader
    private var texPosH = 0; private var texNormH = 0; private var texUvH = 0
    private var texMvpH = 0; private var texModelH = 0; private var texUvScaleH = 0
    private var texColorH = 0; private var texFogColorH = 0; private var texFogDensityH = 0
    private var texCamPosH = 0; private var texSunDirH = 0; private var texSunColorH = 0
    private var texAmbientH = 0; private var texSamplerH = 0

    // Solid lit hero shader
    private var solPosH = 0; private var solNormH = 0
    private var solMvpH = 0; private var solModelH = 0
    private var solColorH = 0; private var solEmissiveH = 0
    private var solFogColorH = 0; private var solFogDensityH = 0
    private var solCamPosH = 0; private var solSunDirH = 0; private var solSunColorH = 0
    private var solAmbientH = 0

    // Sky dome shader
    private var skyPosH = 0; private var skyMvpH = 0
    private var skyZenithH = 0; private var skyHorizonH = 0; private var skyGroundH = 0
    private var skySunDirH = 0; private var skySunColorH = 0

    // Line / web strand shader
    private var linePosH = 0; private var lineMvpH = 0; private var lineColorH = 0

    // Reusable color arrays
    private val tmpColor = FloatArray(4)
    private val rooftopColor = floatArrayOf(0.26f, 0.28f, 0.34f, 1f)
    private val spireColor = floatArrayOf(0.72f, 0.77f, 0.86f, 1f)
    private val rubbleColor = floatArrayOf(0.28f, 0.24f, 0.24f, 1f)
    private val fireOrange = floatArrayOf(1.0f, 0.42f, 0.08f, 0.92f)
    private val fireYellow = floatArrayOf(1.0f, 0.85f, 0.22f, 0.95f)
    private val projMagenta = floatArrayOf(0.95f, 0.22f, 1.0f, 1f)
    private val projMetal = floatArrayOf(0.32f, 0.36f, 0.44f, 1f)
    private val ringCyan = floatArrayOf(0.28f, 0.90f, 1.0f, 1f)
    private val ringGold = floatArrayOf(1.0f, 0.82f, 0.24f, 1f)
    private val reticleRed = floatArrayOf(1.0f, 0.32f, 0.34f, 1f)
    private val reticleWhite = floatArrayOf(1.0f, 1.0f, 1.0f, 1f)
    private val webCoreColor = floatArrayOf(0.97f, 0.99f, 1.0f, 1f)
    private val webGlowColor = floatArrayOf(0.62f, 0.86f, 1.0f, 0.65f)
    private val dustColor = floatArrayOf(1.0f, 0.96f, 0.86f, 1f)
    private val emberColor = floatArrayOf(1.0f, 0.56f, 0.18f, 0.95f)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        boxMesh = GlMesh.createBox()
        groundMesh = GlMesh.createGroundQuad()
        sphereMesh = GlMesh.createSphere()
        torusMesh = GlMesh.createTorus(majorRadius = 1f, minorRadius = 0.095f)
        skyDomeMesh = GlMesh.createSkyDome()
        spiderModel = SpiderModel(boxMesh, sphereMesh)
        magnetoBossModel = MagnetoBossModel(boxMesh, sphereMesh, torusMesh)

        for (i in 0 until 4) {
            buildingTextures[i] = ProceduralTextures.createBuildingTexture(i)
        }
        streetTexture = ProceduralTextures.createStreetTexture()
        planetTexture = ProceduralTextures.createPlanetTexture()

        compileShaders()
        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        val safeW = max(1, width)
        val safeH = max(1, height)
        GLES20.glViewport(0, 0, safeW, safeH)
        viewportAspect = safeW.toFloat() / safeH.toFloat()
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = if (lastFrameNanos == 0L) 0.016f else ((now - lastFrameNanos) / 1_000_000_000.0).toFloat()
        lastFrameNanos = now

        engine.step(dt.coerceIn(0.001f, 0.05f))
        updateCamera(dt.coerceIn(0.001f, 0.05f))

        val sky = engine.skyTheme
        GLES20.glClearColor(sky.horizonRgb[0], sky.horizonRgb[1], sky.horizonRgb[2], 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // Update projection with speed-dynamic FOV & deep far plane for colossal looming planet
        Matrix.perspectiveM(projMatrix, 0, camFov, viewportAspect, 0.8f, 900f)
        // Compute camera roll up-vector
        val rollRad = Math.toRadians(camRollDeg.toDouble())
        val upX = sin(rollRad).toFloat()
        val upY = cos(rollRad).toFloat()
        Matrix.setLookAtM(
            viewMatrix, 0,
            camPos.x, camPos.y, camPos.z,
            camTarget.x, camTarget.y, camTarget.z,
            upX, upY, 0f,
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        drawSkyDome(sky)
        drawApproachingPlanet(sky)
        drawStreets(sky)
        drawBuildings(sky)
        drawAerialRings(sky)
        drawCoins(sky)
        drawBossAndProjectiles(sky)
        drawHero(sky)
        drawWebsAndReticle()
        drawParticles(sky)

        // Push throttled snapshot to Compose UI (~25-30 fps)
        snapshotTimer += dt
        if (snapshotTimer >= 0.033f) {
            snapshotTimer = 0f
            onSnapshot(engine.buildSnapshot(soundEnabled = true))
        }
    }

    private fun updateCamera(dt: Float) {
        val p = engine.playerPos
        val v = engine.playerVel
        val speed = v.length()

        val desiredCamX: Float
        val desiredCamY: Float
        val desiredCamZ: Float
        val desiredTargetX: Float
        val desiredTargetY: Float
        val desiredTargetZ: Float
        val targetFov: Float

        if (engine.phase == GamePhase.MENU) {
            // Sweeping cinematic angle showing Spider-Man swinging boldly between towers!
            val orbit = sin(engine.animTime * 0.45f) * 6.5f
            desiredCamX = p.x + 5.2f + orbit
            desiredCamY = p.y + 3.2f
            desiredCamZ = p.z + 12.8f
            desiredTargetX = p.x
            desiredTargetY = p.y + 1.0f
            desiredTargetZ = p.z - 12f
            targetFov = 62f
        } else {
            // Thrilling third-person chase camera with dynamic look-ahead
            val steerOffset = engine.inputSteerX * 2.2f
            val distBack = 10.6f + (speed / 55f) * 3.8f
            val heightAbove = if (engine.isSwinging) 4.4f else 3.8f
            desiredCamX = p.x * 0.92f + v.x * -0.06f + steerOffset
            desiredCamY = max(5.5f, p.y + heightAbove - v.y * 0.07f)
            desiredCamZ = p.z + distBack

            desiredTargetX = p.x + v.x * 0.14f
            desiredTargetY = p.y + 0.9f + v.y * 0.08f
            desiredTargetZ = p.z - 18f

            val speedBoostFov = ((speed - 24f) / 36f).coerceIn(0f, 1f) * 16f
            targetFov = (60f + speedBoostFov + engine.fovKick * 8f).coerceIn(58f, 84f)
        }

        val followRate = (dt * 7.8f).coerceAtMost(1f)
        camPos.x += (desiredCamX - camPos.x) * followRate
        camPos.y += (desiredCamY - camPos.y) * followRate
        camPos.z += (desiredCamZ - camPos.z) * (dt * 12f).coerceAtMost(1f)

        val lookRate = (dt * 10.5f).coerceAtMost(1f)
        camTarget.x += (desiredTargetX - camTarget.x) * lookRate
        camTarget.y += (desiredTargetY - camTarget.y) * lookRate
        camTarget.z += (desiredTargetZ - camTarget.z) * (dt * 14f).coerceAtMost(1f)

        // Subtle crisp screen shake
        if (engine.cameraShake > 0.005f) {
            val s = engine.cameraShake * 0.52f
            camPos.x += sin(engine.animTime * 87f) * s
            camPos.y += cos(engine.animTime * 113f) * s
        }

        camFov += (targetFov - camFov) * (dt * 6f).coerceAtMost(1f)
        val targetCamRoll = engine.playerRollDeg * 0.14f
        camRollDeg += (targetCamRoll - camRollDeg) * (dt * 6.5f).coerceAtMost(1f)
    }

    private fun drawSkyDome(sky: SkyTheme) {
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(skyProg)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, camPos.x, camPos.y, camPos.z)
        Matrix.scaleM(modelMatrix, 0, 420f, 420f, 420f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(skyMvpH, 1, false, mvpMatrix, 0)
        GLES20.glUniform3fv(skyZenithH, 1, sky.zenithRgb, 0)
        GLES20.glUniform3fv(skyHorizonH, 1, sky.horizonRgb, 0)
        GLES20.glUniform3fv(skyGroundH, 1, sky.groundBounceRgb, 0)
        GLES20.glUniform3fv(skySunDirH, 1, sky.sunDir, 0)
        GLES20.glUniform3fv(skySunColorH, 1, sky.sunColorRgb, 0)

        skyDomeMesh.buffer.position(0)
        GLES20.glEnableVertexAttribArray(skyPosH)
        GLES20.glVertexAttribPointer(skyPosH, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, skyDomeMesh.buffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, skyDomeMesh.vertexCount)
        GLES20.glDisableVertexAttribArray(skyPosH)
        GLES20.glDepthMask(true)
    }

    private fun drawStreets(sky: SkyTheme) {
        GLES20.glUseProgram(texProg)
        bindCommonTexUniforms(sky)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, streetTexture)
        GLES20.glUniform1i(texSamplerH, 0)

        tmpColor[0] = sky.streetTint[0]
        tmpColor[1] = sky.streetTint[1]
        tmpColor[2] = sky.streetTint[2]
        tmpColor[3] = 1f
        GLES20.glUniform4fv(texColorH, 1, tmpColor, 0)
        GLES20.glUniform2f(texUvScaleH, 1f, 18f)

        groundMesh.buffer.position(0)
        GLES20.glEnableVertexAttribArray(texPosH)
        GLES20.glVertexAttribPointer(texPosH, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, groundMesh.buffer)
        groundMesh.buffer.position(3)
        GLES20.glEnableVertexAttribArray(texNormH)
        GLES20.glVertexAttribPointer(texNormH, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, groundMesh.buffer)
        groundMesh.buffer.position(6)
        GLES20.glEnableVertexAttribArray(texUvH)
        GLES20.glVertexAttribPointer(texUvH, 2, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, groundMesh.buffer)

        // Draw broad street grid centered around player
        val baseAve = floor((engine.playerPos.x + CityGenerator.CELL_X * 0.5f) / CityGenerator.CELL_X).toInt()
        val snappedZ = floor(engine.playerPos.z / 68f) * 68f - 180f

        for (ax in (baseAve - 3)..(baseAve + 3)) {
            val roadX = ax * CityGenerator.CELL_X
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, roadX, 0f, snappedZ)
            Matrix.scaleM(modelMatrix, 0, 64f, 1f, 760f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(texMvpH, 1, false, mvpMatrix, 0)
            GLES20.glUniformMatrix4fv(texModelH, 1, false, modelMatrix, 0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, groundMesh.vertexCount)
        }

        GLES20.glDisableVertexAttribArray(texPosH)
        GLES20.glDisableVertexAttribArray(texNormH)
        GLES20.glDisableVertexAttribArray(texUvH)
    }

    private fun drawBuildings(sky: SkyTheme) {
        GLES20.glUseProgram(texProg)
        bindCommonTexUniforms(sky)

        boxMesh.buffer.position(0)
        GLES20.glEnableVertexAttribArray(texPosH)
        GLES20.glVertexAttribPointer(texPosH, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, boxMesh.buffer)
        boxMesh.buffer.position(3)
        GLES20.glEnableVertexAttribArray(texNormH)
        GLES20.glVertexAttribPointer(texNormH, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, boxMesh.buffer)
        boxMesh.buffer.position(6)
        GLES20.glEnableVertexAttribArray(texUvH)
        GLES20.glVertexAttribPointer(texUvH, 2, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, boxMesh.buffer)

        var lastTex = -1
        val ruined = sky.isRuined
        for (b in engine.nearbyBuildings) {
            val texId = buildingTextures[b.styleIndex]
            if (texId != lastTex) {
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
                GLES20.glUniform1i(texSamplerH, 0)
                lastTex = texId
            }

            if (ruined) {
                // Scorched smoky ash coloration on destroyed skyscrapers
                tmpColor[0] = b.tintR * 0.72f
                tmpColor[1] = b.tintG * 0.58f
                tmpColor[2] = b.tintB * 0.52f
            } else {
                tmpColor[0] = b.tintR
                tmpColor[1] = b.tintG
                tmpColor[2] = b.tintB
            }
            tmpColor[3] = 1f
            GLES20.glUniform4fv(texColorH, 1, tmpColor, 0)

            // Main skyscraper body (leaning/tilted when city is destroyed!)
            val mainH = if (b.hasSetback) b.height - b.setbackHeight else b.height
            GLES20.glUniform2f(texUvScaleH, (b.halfW * 2f / 14f).coerceAtLeast(1f), (mainH / 24f).coerceAtLeast(2f))
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, b.centerX, mainH * 0.5f, b.centerZ)
            if (ruined && b.isDamaged) {
                Matrix.rotateM(modelMatrix, 0, b.tiltZDeg, 0f, 0f, 1f)
                Matrix.rotateM(modelMatrix, 0, b.tiltXDeg, 1f, 0f, 0f)
            }
            Matrix.scaleM(modelMatrix, 0, b.halfW * 2f, mainH, b.halfD * 2f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(texMvpH, 1, false, mvpMatrix, 0)
            GLES20.glUniformMatrix4fv(texModelH, 1, false, modelMatrix, 0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, boxMesh.vertexCount)

            // Optional stepped Art Deco setback crown (shifted slightly when damaged)
            if (b.hasSetback) {
                val sw = b.halfW * 2f * b.setbackScale
                val sd = b.halfD * 2f * b.setbackScale
                GLES20.glUniform2f(texUvScaleH, 1.5f, (b.setbackHeight / 18f).coerceAtLeast(1f))
                Matrix.setIdentityM(modelMatrix, 0)
                val shiftX = if (ruined && b.isDamaged) (b.rubbleSeed - 0.5f) * 3.8f else 0f
                Matrix.translateM(modelMatrix, 0, b.centerX + shiftX, mainH + b.setbackHeight * 0.5f, b.centerZ)
                if (ruined && b.isDamaged) {
                    Matrix.rotateM(modelMatrix, 0, b.tiltZDeg * 1.4f, 0f, 0f, 1f)
                }
                Matrix.scaleM(modelMatrix, 0, sw, b.setbackHeight, sd)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                GLES20.glUniformMatrix4fv(texMvpH, 1, false, mvpMatrix, 0)
                GLES20.glUniformMatrix4fv(texModelH, 1, false, modelMatrix, 0)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, boxMesh.vertexCount)
            }
        }

        GLES20.glDisableVertexAttribArray(texPosH)
        GLES20.glDisableVertexAttribArray(texNormH)
        GLES20.glDisableVertexAttribArray(texUvH)

        // Rooftop spires, jagged destruction rubble, and burning fires via solid lit shader
        GLES20.glUseProgram(solidProg)
        bindCommonSolidUniforms(sky)
        for (b in engine.nearbyBuildings) {
            if (ruined && b.isDamaged) {
                // Jagged broken concrete slabs + exposed twisted girders on rooftop
                val side = if (b.rubbleSeed > 0.5f) 1f else -1f
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, b.centerX + side * b.halfW * 0.35f, b.height + 2.6f, b.centerZ)
                Matrix.rotateM(modelMatrix, 0, side * 19f, 0f, 0f, 1f)
                Matrix.scaleM(modelMatrix, 0, b.halfW * 0.72f, 5.2f, b.halfD * 0.55f)
                drawSolidMesh(boxMesh, modelMatrix, rubbleColor, 0f)

                // Street-level fallen debris blocks along the avenue curb
                val curbX = if (b.centerX > engine.playerPos.x) b.centerX - b.halfW - 2.6f else b.centerX + b.halfW + 2.6f
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, curbX, 1.8f, b.centerZ + (b.rubbleSeed - 0.5f) * 14f)
                Matrix.rotateM(modelMatrix, 0, b.rubbleSeed * 45f, 0.3f, 1f, 0.2f)
                Matrix.scaleM(modelMatrix, 0, 5.5f, 3.6f, 6.2f)
                drawSolidMesh(boxMesh, modelMatrix, rubbleColor, 0f)

                // Flickering rooftop & facade fire flames!
                if (b.hasFire) {
                    val flicker = 0.85f + sin(engine.animTime * 11f + b.gz * 1.7f) * 0.25f
                    val wallX = if (b.centerX > 0f) b.centerX - b.halfW - 0.5f else b.centerX + b.halfW + 0.5f
                    val fireY = (b.height * (0.42f + b.rubbleSeed * 0.42f)).coerceAtLeast(18f)

                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, wallX, fireY, b.centerZ + (b.rubbleSeed - 0.5f) * 10f)
                    Matrix.scaleM(modelMatrix, 0, 3.2f * flicker, 6.2f * flicker, 4.8f * flicker)
                    drawSolidMesh(sphereMesh, modelMatrix, fireOrange, 1.0f)

                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, wallX, fireY + 1.6f, b.centerZ + (b.rubbleSeed - 0.5f) * 10f)
                    Matrix.scaleM(modelMatrix, 0, 1.9f * flicker, 3.6f * flicker, 2.8f * flicker)
                    drawSolidMesh(sphereMesh, modelMatrix, fireYellow, 1.0f)
                }
            } else if (b.hasSpire) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, b.centerX, b.height + b.spireHeight * 0.5f, b.centerZ)
                Matrix.scaleM(modelMatrix, 0, 1.0f, b.spireHeight, 1.0f)
                drawSolidMesh(boxMesh, modelMatrix, spireColor, 0.25f)
            } else if (b.hasRooftopBox) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, b.centerX, b.height + 2.2f, b.centerZ)
                Matrix.scaleM(modelMatrix, 0, b.halfW * 0.55f, 4.4f, b.halfD * 0.45f)
                drawSolidMesh(boxMesh, modelMatrix, rooftopColor, 0f)
            }
        }
    }

    private fun drawAerialRings(sky: SkyTheme) {
        GLES20.glUseProgram(solidProg)
        bindCommonSolidUniforms(sky)
        val spin = engine.animTime * 95f

        for (r in engine.nearbyRings) {
            if (r.collected && r.collectAnim >= 1f) continue
            val scale = if (r.collected) r.radius * (1f + r.collectAnim * 1.4f) else r.radius
            val bob = sin(engine.animTime * 2.5f + r.id * 0.3f) * 0.7f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, r.x, r.y + bob, r.z)
            Matrix.rotateM(modelMatrix, 0, spin, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, scale, scale, scale)

            val base = if (r.isGolden) ringGold else ringCyan
            if (r.collected) {
                tmpColor[0] = base[0]; tmpColor[1] = base[1]; tmpColor[2] = base[2]
                tmpColor[3] = (1f - r.collectAnim).coerceIn(0f, 1f)
                drawSolidMesh(torusMesh, modelMatrix, tmpColor, 1.0f)
            } else {
                drawSolidMesh(torusMesh, modelMatrix, base, 0.85f)
            }
        }
    }

    private fun drawApproachingPlanet(sky: SkyTheme) {
        if (!engine.bossActive && !sky.isRuined) return
        if (engine.bossDefeated) return

        val p = engine.planetImpactProgress.coerceIn(0f, 1f)
        val crash = engine.planetCrashAnim.coerceIn(0f, 1f)

        // Planet looms dramatically ahead along -Z, growing larger & dropping lower toward our skyline!
        val distAhead = 460f - p * 185f - crash * 175f
        val planetY = 175f - p * 78f - crash * 84f
        val planetX = camPos.x + sin(engine.animTime * 0.16f) * 14f - 28f * (1f - p)
        val planetRadius = 64f + p * 128f + crash * 115f

        GLES20.glUseProgram(texProg)
        // Use very faint fog so the colossal molten world dominates the apocalyptic sky
        GLES20.glUniform3fv(texFogColorH, 1, sky.horizonRgb, 0)
        GLES20.glUniform1f(texFogDensityH, 0.00055f)
        GLES20.glUniform3f(texCamPosH, camPos.x, camPos.y, camPos.z)
        GLES20.glUniform3fv(texSunDirH, 1, sky.sunDir, 0)
        GLES20.glUniform3fv(texSunColorH, 1, sky.sunColorRgb, 0)
        GLES20.glUniform1f(texAmbientH, 0.85f + p * 0.25f)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, planetTexture)
        GLES20.glUniform1i(texSamplerH, 0)

        tmpColor[0] = 1.0f
        tmpColor[1] = 0.82f - p * 0.22f
        tmpColor[2] = 0.72f - p * 0.30f
        tmpColor[3] = 1f
        GLES20.glUniform4fv(texColorH, 1, tmpColor, 0)
        GLES20.glUniform2f(texUvScaleH, 1f, 1f)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, planetX, planetY, camPos.z - distAhead)
        Matrix.rotateM(modelMatrix, 0, engine.animTime * (7f + p * 10f), 0f, 1f, 0.25f)
        Matrix.scaleM(modelMatrix, 0, planetRadius, planetRadius, planetRadius)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(texMvpH, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(texModelH, 1, false, modelMatrix, 0)

        sphereMesh.buffer.position(0)
        GLES20.glEnableVertexAttribArray(texPosH)
        GLES20.glVertexAttribPointer(texPosH, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, sphereMesh.buffer)
        sphereMesh.buffer.position(3)
        GLES20.glEnableVertexAttribArray(texNormH)
        GLES20.glVertexAttribPointer(texNormH, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, sphereMesh.buffer)
        sphereMesh.buffer.position(6)
        GLES20.glEnableVertexAttribArray(texUvH)
        GLES20.glVertexAttribPointer(texUvH, 2, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, sphereMesh.buffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, sphereMesh.vertexCount)
        GLES20.glDisableVertexAttribArray(texPosH)
        GLES20.glDisableVertexAttribArray(texNormH)
        GLES20.glDisableVertexAttribArray(texUvH)

        // Glowing planetary ring / atmospheric fire corona
        GLES20.glUseProgram(solidProg)
        bindCommonSolidUniforms(sky)
        GLES20.glUniform1f(solFogDensityH, 0.0005f)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, planetX, planetY, camPos.z - distAhead)
        Matrix.rotateM(modelMatrix, 0, 72f, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, 18f + sin(engine.animTime * 0.4f) * 4f, 0f, 1f, 0f)
        val ringScale = planetRadius * 0.72f
        Matrix.scaleM(modelMatrix, 0, ringScale, ringScale, ringScale * 0.35f)
        tmpColor[0] = 1.0f
        tmpColor[1] = 0.46f + crash * 0.45f
        tmpColor[2] = 0.16f + crash * 0.35f
        tmpColor[3] = 0.72f
        drawSolidMesh(torusMesh, modelMatrix, tmpColor, 1.0f)

        // Catastrophic expanding collision fireball & shockwave ring during PLANET_CRASH!
        if (crash > 0.05f) {
            val blastScale = 18f + crash * 280f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, planetX, 24f, camPos.z - distAhead + 35f)
            Matrix.rotateM(modelMatrix, 0, 82f, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, blastScale, blastScale, blastScale * 0.4f)
            tmpColor[0] = 1.0f
            tmpColor[1] = 0.68f
            tmpColor[2] = 0.18f
            tmpColor[3] = (1f - crash * 0.35f).coerceIn(0.2f, 1f)
            drawSolidMesh(torusMesh, modelMatrix, tmpColor, 1.0f)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, planetX, 32f, camPos.z - distAhead + 25f)
            Matrix.scaleM(modelMatrix, 0, blastScale * 0.9f, blastScale * 0.9f, blastScale * 0.9f)
            tmpColor[0] = 1.0f
            tmpColor[1] = 0.52f
            tmpColor[2] = 0.12f
            tmpColor[3] = (crash * 0.95f).coerceIn(0f, 0.95f)
            drawSolidMesh(sphereMesh, modelMatrix, tmpColor, 1.0f)
        }
    }

    private fun drawCoins(sky: SkyTheme) {
        GLES20.glUseProgram(solidProg)
        bindCommonSolidUniforms(sky)
        val spin = engine.animTime * 195f

        for (c in engine.nearbyCoins) {
            if (c.collected && c.collectAnim >= 1f) continue
            val bob = sin(engine.animTime * 3.8f + c.id * 0.7f) * 0.45f
            val scale = if (c.collected) 1.55f * (1f + c.collectAnim * 0.9f) else 1.55f

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, c.pos.x, c.pos.y + bob, c.pos.z)
            Matrix.rotateM(modelMatrix, 0, spin + (c.id % 12) * 30f, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, scale, scale, scale * 0.30f)

            if (c.collected) {
                tmpColor[0] = 1f; tmpColor[1] = 0.92f; tmpColor[2] = 0.35f
                tmpColor[3] = (1f - c.collectAnim).coerceIn(0f, 1f)
                drawSolidMesh(sphereMesh, modelMatrix, tmpColor, 1.0f)
            } else {
                // Gleaming solid gold coin with bright emissive glint
                drawSolidMesh(sphereMesh, modelMatrix, ringGold, 0.85f)
                // Inner bright star glint
                Matrix.scaleM(modelMatrix, 0, 0.62f, 0.62f, 1.25f)
                drawSolidMesh(sphereMesh, modelMatrix, fireYellow, 1.0f)
            }
        }
    }

    private fun drawBossAndProjectiles(sky: SkyTheme) {
        if (!engine.bossActive || engine.bossDefeated) return
        GLES20.glUseProgram(solidProg)
        bindCommonSolidUniforms(sky)

        val urgency = (1f - engine.bossBombTimerSec / 70f).coerceIn(0f, 1f)
        magnetoBossModel.draw(
            bossPos = engine.bossPos,
            bombPos = engine.bombPos,
            animTime = engine.animTime,
            health = engine.bossHealth,
            maxHealth = engine.bossMaxHealth,
            inStrikeRange = engine.bossInStrikeRange,
            bombUrgency = urgency,
            hitFlash = engine.bossHitFlash,
        ) { mesh, mat, color, emissive ->
            drawSolidMesh(mesh, mat, color, emissive)
        }

        // Draw spinning magnetic energy debris orbs hurled by Magneto!
        for (p in engine.bossProjectiles) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, p.pos.x, p.pos.y, p.pos.z)
            Matrix.scaleM(modelMatrix, 0, p.radius * 1.45f, p.radius * 1.45f, p.radius * 1.45f)
            drawSolidMesh(sphereMesh, modelMatrix, projMagenta, 1.0f)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, p.pos.x, p.pos.y, p.pos.z)
            Matrix.rotateM(modelMatrix, 0, p.spin, 1f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, p.radius * 2.2f, 0.72f, 0.72f)
            drawSolidMesh(boxMesh, modelMatrix, projMetal, 0.1f)
        }
    }

    private fun drawHero(sky: SkyTheme) {
        GLES20.glUseProgram(solidProg)
        bindCommonSolidUniforms(sky)

        val speedRatio = (engine.playerVel.length() / 50f).coerceIn(0f, 1f)
        spiderModel.draw(
            pos = engine.playerPos,
            yawDeg = engine.playerYawDeg,
            pitchDeg = engine.playerPitchDeg,
            rollDeg = engine.playerRollDeg,
            flipAngleDeg = engine.flipAngleDeg,
            isSwinging = engine.isSwinging,
            swingSide = engine.activeAnchorSide,
            anchorPos = engine.activeAnchor,
            isZipping = engine.isZipping,
            animTime = engine.animTime,
            speedRatio = speedRatio,
            suit = engine.selectedSuit,
        ) { mesh, mat, color, emissive ->
            drawSolidMesh(mesh, mat, color, emissive)
        }
    }

    private fun drawWebsAndReticle() {
        val hand = spiderModel.webHandWorldPos

        // 1) Active Swing Web Line (braided white strand with initial whip wave!)
        if (engine.isSwinging) {
            drawWebStrand(hand, engine.activeAnchor, engine.webShootProgress, engine.webTension)

            // Impact white web node sticking directly onto skyscraper wall
            GLES20.glUseProgram(solidProg)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, engine.activeAnchor.x, engine.activeAnchor.y, engine.activeAnchor.z)
            Matrix.scaleM(modelMatrix, 0, 1.15f, 1.15f, 1.15f)
            drawSolidMesh(sphereMesh, modelMatrix, webCoreColor, 1.0f)
        }

        // 2) Twin Web-Zip Strands during zip lunge!
        if (engine.isZipping) {
            drawWebStrand(hand, engine.zipLeftAnchor, 1f, 1f)
            drawWebStrand(hand, engine.zipRightAnchor, 1f, 1f)
        }

        // 3) Pulsing Diegetic 3D Anchor Reticle on next targeted skyscraper wall
        if (engine.bestCandidate.valid && engine.phase == GamePhase.PLAYING) {
            val pt = engine.bestCandidate.point
            val pulse = 1.6f + sin(engine.animTime * 9f) * 0.35f
            val sideFaceYaw = 90f // Align reticle flat against skyscraper facade wall!

            GLES20.glUseProgram(solidProg)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, pt.x - engine.bestCandidate.side * 0.35f, pt.y, pt.z)
            Matrix.rotateM(modelMatrix, 0, sideFaceYaw, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, engine.animTime * 110f, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, pulse, pulse, pulse)
            drawSolidMesh(torusMesh, modelMatrix, reticleRed, 1.0f)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, pt.x - engine.bestCandidate.side * 0.35f, pt.y, pt.z)
            Matrix.scaleM(modelMatrix, 0, 0.85f, 0.85f, 0.85f)
            drawSolidMesh(sphereMesh, modelMatrix, reticleWhite, 1.0f)
        }
    }

    private fun drawWebStrand(from: Vec3, to: Vec3, shootProgress: Float, tension: Float) {
        val segments = 20
        val whipAmp = (1f - shootProgress) * 2.2f + (1f - tension) * 0.25f

        for (i in 0..segments) {
            val t = i.toFloat() / segments
            val reach = t * shootProgress
            val wave = sin(t * Math.PI.toFloat() * 3f + engine.animTime * 28f) * whipAmp * sin(t * Math.PI.toFloat())
            // Slight realistic catenary sag when slack
            val sag = (1f - tension) * -1.8f * sin(t * Math.PI.toFloat())
            val x = from.x + (to.x - from.x) * reach + wave * 0.5f
            val y = from.y + (to.y - from.y) * reach + sag
            val z = from.z + (to.z - from.z) * reach + wave * 0.5f
            val idx = i * 3
            webVerts[idx] = x
            webVerts[idx + 1] = y
            webVerts[idx + 2] = z
        }

        webBuffer.position(0)
        webBuffer.put(webVerts, 0, (segments + 1) * 3)
        webBuffer.position(0)

        GLES20.glUseProgram(lineProg)
        GLES20.glUniformMatrix4fv(lineMvpH, 1, false, vpMatrix, 0)

        // Bright white core strand
        GLES20.glLineWidth(6.5f)
        GLES20.glUniform4fv(lineColorH, 1, webCoreColor, 0)
        GLES20.glEnableVertexAttribArray(linePosH)
        GLES20.glVertexAttribPointer(linePosH, 3, GLES20.GL_FLOAT, false, 0, webBuffer)
        GLES20.glDrawArrays(GLES20.GL_LINE_STRIP, 0, segments + 1)

        // Subtle offset twin glow strand for crisp visibility against bright sunlit sky
        GLES20.glLineWidth(11f)
        GLES20.glUniform4fv(lineColorH, 1, webGlowColor, 0)
        GLES20.glDrawArrays(GLES20.GL_LINE_STRIP, 0, segments + 1)

        GLES20.glDisableVertexAttribArray(linePosH)
    }

    private fun drawParticles(sky: SkyTheme) {
        GLES20.glUseProgram(solidProg)
        bindCommonSolidUniforms(sky)

        // Burst sparks
        for (p in engine.sparks) {
            val alpha = (1f - p.life / p.maxLife).coerceIn(0f, 1f)
            val s = p.size * (0.4f + alpha * 0.8f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, p.pos.x, p.pos.y, p.pos.z)
            Matrix.scaleM(modelMatrix, 0, s, s, s)
            tmpColor[0] = p.r; tmpColor[1] = p.g; tmpColor[2] = p.b; tmpColor[3] = alpha
            drawSolidMesh(boxMesh, modelMatrix, tmpColor, 1.0f)
        }

        // Subtle atmospheric sunlit dust or glowing burning embers in the destroyed city
        val speckColor = if (sky.isRuined) emberColor else dustColor
        for (d in engine.dust) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, d.pos.x, d.pos.y, d.pos.z)
            val s = if (sky.isRuined) d.size * 1.45f else d.size
            Matrix.scaleM(modelMatrix, 0, s, s, s * 3.2f)
            drawSolidMesh(boxMesh, modelMatrix, speckColor, if (sky.isRuined) 1.0f else 0.8f)
        }
    }

    private fun drawSolidMesh(mesh: GlMesh, model: FloatArray, color: FloatArray, emissive: Float) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(solMvpH, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(solModelH, 1, false, model, 0)
        GLES20.glUniform4fv(solColorH, 1, color, 0)
        GLES20.glUniform1f(solEmissiveH, emissive)

        mesh.buffer.position(0)
        GLES20.glEnableVertexAttribArray(solPosH)
        GLES20.glVertexAttribPointer(solPosH, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, mesh.buffer)
        mesh.buffer.position(3)
        GLES20.glEnableVertexAttribArray(solNormH)
        GLES20.glVertexAttribPointer(solNormH, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, mesh.buffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)

        GLES20.glDisableVertexAttribArray(solPosH)
        GLES20.glDisableVertexAttribArray(solNormH)
    }

    private fun bindCommonTexUniforms(sky: SkyTheme) {
        GLES20.glUniform3fv(texFogColorH, 1, sky.horizonRgb, 0)
        GLES20.glUniform1f(texFogDensityH, sky.fogDensity)
        GLES20.glUniform3f(texCamPosH, camPos.x, camPos.y, camPos.z)
        GLES20.glUniform3fv(texSunDirH, 1, sky.sunDir, 0)
        GLES20.glUniform3fv(texSunColorH, 1, sky.sunColorRgb, 0)
        GLES20.glUniform1f(texAmbientH, sky.ambientStrength)
    }

    private fun bindCommonSolidUniforms(sky: SkyTheme) {
        GLES20.glUniform3fv(solFogColorH, 1, sky.horizonRgb, 0)
        GLES20.glUniform1f(solFogDensityH, sky.fogDensity)
        GLES20.glUniform3f(solCamPosH, camPos.x, camPos.y, camPos.z)
        GLES20.glUniform3fv(solSunDirH, 1, sky.sunDir, 0)
        GLES20.glUniform3fv(solSunColorH, 1, sky.sunColorRgb, 0)
        GLES20.glUniform1f(solAmbientH, sky.ambientStrength)
    }

    private fun compileShaders() {
        val texVs = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            uniform vec2 uUvScale;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec2 aUv;
            varying vec3 vNormal;
            varying vec3 vWorldPos;
            varying vec2 vUv;
            void main() {
                vec4 wp = uModel * vec4(aPos, 1.0);
                vWorldPos = wp.xyz;
                vNormal = normalize(mat3(uModel) * aNormal);
                vUv = aUv * uUvScale;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """.trimIndent()
        val texFs = """
            precision mediump float;
            uniform sampler2D uTex;
            uniform vec4 uColor;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform vec3 uCamPos;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform float uAmbient;
            varying vec3 vNormal;
            varying vec3 vWorldPos;
            varying vec2 vUv;
            void main() {
                vec3 texCol = texture2D(uTex, vUv).rgb * uColor.rgb;
                vec3 N = normalize(vNormal);
                vec3 L = normalize(uSunDir);
                float diff = max(dot(N, L), 0.0);
                // Hemisphere ambient fill (sky above vs warm ground bounce)
                float hemi = N.y * 0.5 + 0.5;
                vec3 lit = texCol * (uAmbient * (0.65 + 0.35 * hemi) + diff * 0.72 * uSunColor);
                float dist = length(vWorldPos - uCamPos);
                float fog = clamp(1.0 - exp(-pow(dist * uFogDensity, 1.5)), 0.0, 1.0);
                vec3 finalCol = mix(lit, uFogColor, fog);
                gl_FragColor = vec4(finalCol, 1.0);
            }
        """.trimIndent()
        texProg = buildProgram(texVs, texFs)
        texPosH = GLES20.glGetAttribLocation(texProg, "aPos")
        texNormH = GLES20.glGetAttribLocation(texProg, "aNormal")
        texUvH = GLES20.glGetAttribLocation(texProg, "aUv")
        texMvpH = GLES20.glGetUniformLocation(texProg, "uMvp")
        texModelH = GLES20.glGetUniformLocation(texProg, "uModel")
        texUvScaleH = GLES20.glGetUniformLocation(texProg, "uUvScale")
        texColorH = GLES20.glGetUniformLocation(texProg, "uColor")
        texFogColorH = GLES20.glGetUniformLocation(texProg, "uFogColor")
        texFogDensityH = GLES20.glGetUniformLocation(texProg, "uFogDensity")
        texCamPosH = GLES20.glGetUniformLocation(texProg, "uCamPos")
        texSunDirH = GLES20.glGetUniformLocation(texProg, "uSunDir")
        texSunColorH = GLES20.glGetUniformLocation(texProg, "uSunColor")
        texAmbientH = GLES20.glGetUniformLocation(texProg, "uAmbient")
        texSamplerH = GLES20.glGetUniformLocation(texProg, "uTex")

        val solVs = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            varying vec3 vNormal;
            varying vec3 vWorldPos;
            void main() {
                vec4 wp = uModel * vec4(aPos, 1.0);
                vWorldPos = wp.xyz;
                vNormal = normalize(mat3(uModel) * aNormal);
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """.trimIndent()
        val solFs = """
            precision mediump float;
            uniform vec4 uColor;
            uniform float uEmissive;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform vec3 uCamPos;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform float uAmbient;
            varying vec3 vNormal;
            varying vec3 vWorldPos;
            void main() {
                vec3 N = normalize(vNormal);
                vec3 L = normalize(uSunDir);
                vec3 V = normalize(uCamPos - vWorldPos);
                float diff = max(dot(N, L), 0.0);
                // Crisp hero rim highlight so Spider-Man pops against city skyline
                float rim = pow(1.0 - max(dot(N, V), 0.0), 2.5) * 0.35;
                vec3 lit = uColor.rgb * (uAmbient + 0.16 + diff * 0.72 * uSunColor + uEmissive) + rim * uSunColor * 0.5;
                float dist = length(vWorldPos - uCamPos);
                float fog = clamp(1.0 - exp(-pow(dist * uFogDensity * 0.72, 1.5)), 0.0, 1.0);
                vec3 finalCol = mix(lit, uFogColor, fog * (1.0 - uEmissive * 0.6));
                gl_FragColor = vec4(finalCol, uColor.a);
            }
        """.trimIndent()
        solidProg = buildProgram(solVs, solFs)
        solPosH = GLES20.glGetAttribLocation(solidProg, "aPos")
        solNormH = GLES20.glGetAttribLocation(solidProg, "aNormal")
        solMvpH = GLES20.glGetUniformLocation(solidProg, "uMvp")
        solModelH = GLES20.glGetUniformLocation(solidProg, "uModel")
        solColorH = GLES20.glGetUniformLocation(solidProg, "uColor")
        solEmissiveH = GLES20.glGetUniformLocation(solidProg, "uEmissive")
        solFogColorH = GLES20.glGetUniformLocation(solidProg, "uFogColor")
        solFogDensityH = GLES20.glGetUniformLocation(solidProg, "uFogDensity")
        solCamPosH = GLES20.glGetUniformLocation(solidProg, "uCamPos")
        solSunDirH = GLES20.glGetUniformLocation(solidProg, "uSunDir")
        solSunColorH = GLES20.glGetUniformLocation(solidProg, "uSunColor")
        solAmbientH = GLES20.glGetUniformLocation(solidProg, "uAmbient")

        val skyVs = """
            uniform mat4 uMvp;
            attribute vec3 aPos;
            varying vec3 vDir;
            void main() {
                vDir = normalize(aPos);
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """.trimIndent()
        val skyFs = """
            precision mediump float;
            uniform vec3 uZenith;
            uniform vec3 uHorizon;
            uniform vec3 uGround;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            varying vec3 vDir;
            void main() {
                vec3 d = normalize(vDir);
                vec3 col = d.y >= 0.0
                    ? mix(uHorizon, uZenith, pow(clamp(d.y, 0.0, 1.0), 0.55))
                    : mix(uHorizon, uGround, clamp(-d.y * 2.5, 0.0, 1.0));
                float sunAmt = max(dot(d, normalize(uSunDir)), 0.0);
                col += uSunColor * pow(sunAmt, 14.0) * 0.45;
                col += vec3(1.0, 0.96, 0.88) * smoothstep(0.996, 0.9992, sunAmt) * 0.95;
                gl_FragColor = vec4(col, 1.0);
            }
        """.trimIndent()
        skyProg = buildProgram(skyVs, skyFs)
        skyPosH = GLES20.glGetAttribLocation(skyProg, "aPos")
        skyMvpH = GLES20.glGetUniformLocation(skyProg, "uMvp")
        skyZenithH = GLES20.glGetUniformLocation(skyProg, "uZenith")
        skyHorizonH = GLES20.glGetUniformLocation(skyProg, "uHorizon")
        skyGroundH = GLES20.glGetUniformLocation(skyProg, "uGround")
        skySunDirH = GLES20.glGetUniformLocation(skyProg, "uSunDir")
        skySunColorH = GLES20.glGetUniformLocation(skyProg, "uSunColor")

        val lineVs = """
            uniform mat4 uMvp;
            attribute vec3 aPos;
            void main() {
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """.trimIndent()
        val lineFs = """
            precision mediump float;
            uniform vec4 uColor;
            void main() {
                gl_FragColor = uColor;
            }
        """.trimIndent()
        lineProg = buildProgram(lineVs, lineFs)
        linePosH = GLES20.glGetAttribLocation(lineProg, "aPos")
        lineMvpH = GLES20.glGetUniformLocation(lineProg, "uMvp")
        lineColorH = GLES20.glGetUniformLocation(lineProg, "uColor")
    }

    private fun buildProgram(vsSrc: String, fsSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsSrc)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        val status = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("SpiderGlRenderer", "Link error: ${GLES20.glGetProgramInfoLog(prog)}")
        }
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        val status = IntArray(1)
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("SpiderGlRenderer", "Shader compile error: ${GLES20.glGetShaderInfoLog(s)}")
        }
        return s
    }
}
