package com.example.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Real-time 3D pendulum web-swinging physics engine.
 * - Finds valid anchor points on nearby skyscraper facade walls ahead of Spider-Man.
 * - Enforces true radial rope constraint preserving 100% of tangential speed.
 * - Converts vertical dive momentum into blistering horizontal forward thrust.
 * - Rewards upward peak releases with slingshot boosts, front-flips, and combo multipliers.
 */
class SwingPhysicsEngine(
    private val cityGenerator: CityGenerator,
    private val onAudioCue: (AudioCue, Int) -> Unit,
    private val onHaptic: (Int) -> Unit,
) {
    companion object {
        const val GRAVITY = 31.5f
        const val MAX_WEB_RANGE = 82f
        const val MIN_SWING_ROPE = 14f
        const val MAX_SWING_ROPE = 52f
        const val RACE_DURATION_SEC = 75f
        const val ZIP_COOLDOWN_SEC = 2.9f
        const val BASE_AIR_DRAG = 0.08f
        const val MAX_SPEED_MS = 64f
        const val MIN_CLEARANCE_Y = 2.2f
    }

    // Player physical state
    val playerPos = Vec3(0f, 38f, 0f)
    val playerVel = Vec3(0f, -2f, -28f)

    // Visual orientation (degrees)
    var playerYawDeg = 0f
    var playerPitchDeg = -18f
    var playerRollDeg = 0f
    var flipAngleDeg = 0f
    var flipVelocityDeg = 0f
    var animTime = 0f

    // Web swinging state
    var isSwinging = false
        private set
    val activeAnchor = Vec3()
    var activeAnchorSide = 1 // -1 left hand, +1 right hand
    var ropeLength = 30f
    var webShootProgress = 1f // 0..1 whip animation
    var webTension = 0f
    var swingElapsed = 0f

    // Candidate anchor shown as a diegetic 3D reticle on the skyscraper wall
    val bestCandidate = AnchorCandidate()

    // Web-Zip burst state
    var isZipping = false
        private set
    var zipTimer = 0f
    var zipCharge = 1f
    val zipLeftAnchor = Vec3()
    val zipRightAnchor = Vec3()

    // Camera shake intensity
    var cameraShake = 0f
    var fovKick = 0f

    // Input state (written from UI thread via volatile fields)
    @Volatile var inputSwingHeld = false
    @Volatile var inputSteerX = 0f // -1 left .. +1 right
    @Volatile var inputZipRequested = false

    // World caches (reused zero-alloc lists)
    val nearbyBuildings = ArrayList<Building>(96)
    val nearbyRings = ArrayList<AerialRing>(16)
    val sparks = ArrayList<SparkParticle>(120)
    val dust = ArrayList<AmbientDust>(64)
    val bossProjectiles = ArrayList<MagneticProjectile>(16)
    val nearbyCoins = ArrayList<CollectibleCoin>(40)

    // Final Boss: Magneto & Giant Bomb state
    var bossActive = true
    val bossPos = Vec3(0f, 36f, -54f)
    val bombPos = Vec3(0f, 28f, -54f)
    var bossHealth = 3
    val bossMaxHealth = 3
    var bossGap = 54f
    var bossBombTimerSec = 70f
    var bossInitialTimerSec = 70f
    var bossProjectileCooldown = 2.0f
    var bossHitFlash = 0f
    var bossInStrikeRange = false
    var bossDefeated = false
    var hitFlashAlpha = 0f
    var strikeFlashAlpha = 0f
    private var announcedStrikeRange = false

    // Approaching Rogue Planet & collision animation state
    var planetImpactProgress = 0f // 0..1 as bomb ticks down
    var planetCrashAnim = 0f // 0..1 during apocalyptic impact cutscene
    var planetCrashed = false

    // Coins, persistent upgrades & unlockable suits
    var totalCoins = 0
    var runCoins = 0
    var upgrades = UpgradeLevels()
    var selectedSuit = SpiderSuit.CLASSIC
    var unlockedSuits: Set<SpiderSuit> = setOf(SpiderSuit.CLASSIC)

    // Game progression & telemetry
    var phase = GamePhase.MENU
    var mode = GameMode.BOSS
    var skyTheme = SkyTheme.RUINED
    var score = 0
    var bestScore = 0
    var combo = 1
    var maxCombo = 1
    var comboDecayTimer = 0f
    var ringsCollected = 0
    var maxSpeedKmh = 0
    var timeRemainingSec = RACE_DURATION_SEC
    var startZ = 0f
    var distanceMeters = 0
    var isNewRecord = false
    private var feedbackSeq = 0L
    var lastFeedback: FeedbackEvent? = null
    private var feedbackAge = 0f

    // Track autopilot switching for title menu
    private var autopilotSwingTimer = 0f
    private var autopilotReleaseTimer = 0f
    private var lastSwingPressed = false
    private val rng = Random(77)

    // Temp vectors
    private val tmpVec = Vec3()
    private val tmpVec2 = Vec3()
    private val tmpTangent = Vec3()

    init {
        initAmbientDust()
        resetRun(GameMode.BOSS, GamePhase.MENU)
    }

    private fun initAmbientDust() {
        dust.clear()
        for (i in 0 until 52) {
            dust.add(
                AmbientDust(
                    pos = Vec3(
                        x = (rng.nextFloat() - 0.5f) * 70f,
                        y = 8f + rng.nextFloat() * 58f,
                        z = -rng.nextFloat() * 140f,
                    ),
                    drift = rng.nextFloat() * 6.28f,
                    size = 0.22f + rng.nextFloat() * 0.30f,
                )
            )
        }
    }

    fun resetRun(newMode: GameMode, targetPhase: GamePhase) {
        mode = newMode
        phase = targetPhase
        cityGenerator.resetRings()

        playerPos.set(0f, 39f, 0f)
        playerVel.set(0f, -1f, -31f)
        playerYawDeg = 0f
        playerPitchDeg = -14f
        playerRollDeg = 0f
        flipAngleDeg = 0f
        flipVelocityDeg = 0f
        isSwinging = false
        webTension = 0f
        webShootProgress = 1f
        swingElapsed = 0f
        isZipping = false
        zipTimer = 0f
        zipCharge = 1f
        cameraShake = 0f
        fovKick = 0f
        score = 0
        combo = 1
        maxCombo = 1
        comboDecayTimer = 0f
        ringsCollected = 0
        maxSpeedKmh = 0
        timeRemainingSec = RACE_DURATION_SEC + (upgrades.timeShield - 1) * 8f
        startZ = playerPos.z
        distanceMeters = 0
        runCoins = 0
        isNewRecord = false
        lastFeedback = null
        feedbackAge = 0f
        autopilotSwingTimer = 0.45f
        autopilotReleaseTimer = 0f
        lastSwingPressed = false
        inputSwingHeld = false
        inputSteerX = 0f
        inputZipRequested = false
        sparks.clear()
        bossProjectiles.clear()

        // Initialize Magneto & Destroyed City for BOSS mode (and preview on MENU!)
        bossActive = (newMode == GameMode.BOSS)
        if (newMode == GameMode.BOSS) {
            skyTheme = SkyTheme.RUINED
        }
        bossHealth = bossMaxHealth
        bossGap = 52f
        bossInitialTimerSec = 70f + (upgrades.timeShield - 1) * 8f
        bossBombTimerSec = bossInitialTimerSec
        bossProjectileCooldown = 2.0f
        bossHitFlash = 0f
        bossInStrikeRange = false
        bossDefeated = false
        planetImpactProgress = if (targetPhase == GamePhase.MENU) 0.34f else 0.12f
        planetCrashAnim = 0f
        planetCrashed = false
        hitFlashAlpha = 0f
        strikeFlashAlpha = 0f
        announcedStrikeRange = false
        bossPos.set(0f, 36f, playerPos.z - bossGap)
        bombPos.set(0f, 27.5f, playerPos.z - bossGap)

        cityGenerator.collectNearbyBuildings(playerPos, nearbyBuildings)
        cityGenerator.collectNearbyRings(playerPos, nearbyRings)
        cityGenerator.collectNearbyCoins(playerPos, nearbyCoins)
        updateBestAnchorCandidate(0f)

        // Start cleanly in a dramatic mid-swing pose on the menu
        if (targetPhase == GamePhase.MENU && bestCandidate.valid) {
            attachWeb(bestCandidate, playEffects = false)
        }
    }

    fun step(rawDt: Float) {
        if (phase == GamePhase.PAUSED || phase == GamePhase.GAME_OVER || phase == GamePhase.VICTORY) {
            updateParticles(min(rawDt, 0.04f))
            hitFlashAlpha = max(0f, hitFlashAlpha - rawDt * 1.8f)
            strikeFlashAlpha = max(0f, strikeFlashAlpha - rawDt * 1.6f)
            return
        }

        if (phase == GamePhase.PLANET_CRASH) {
            val cdt = rawDt.coerceIn(0.001f, 0.05f)
            animTime += cdt
            planetCrashAnim = (planetCrashAnim + cdt * 0.48f).coerceAtMost(1f)
            planetImpactProgress = 1f
            cameraShake = (0.35f + planetCrashAnim * 0.95f).coerceAtMost(1.25f)
            if (planetCrashAnim > 0.55f) {
                hitFlashAlpha = ((planetCrashAnim - 0.55f) / 0.45f).coerceIn(0f, 1f)
            }
            updateParticles(cdt)
            if (planetCrashAnim >= 1f) {
                planetCrashed = true
                phase = GamePhase.GAME_OVER
                if (score > bestScore) {
                    bestScore = score
                    isNewRecord = true
                }
            }
            return
        }

        val dt = rawDt.coerceIn(0.001f, 0.05f)
        animTime += dt
        feedbackAge += dt
        if (feedbackAge > 1.8f && lastFeedback != null) {
            lastFeedback = null
        }

        // Update city streaming
        cityGenerator.collectNearbyBuildings(playerPos, nearbyBuildings)
        cityGenerator.collectNearbyRings(playerPos, nearbyRings)
        cityGenerator.collectNearbyCoins(playerPos, nearbyCoins)

        val steer = if (phase == GamePhase.MENU) {
            computeMenuAutopilot(dt)
        } else {
            inputSteerX.coerceIn(-1f, 1f)
        }

        val swingHeld = if (phase == GamePhase.MENU) {
            autopilotSwingTimer > 0f
        } else {
            inputSwingHeld
        }

        // Handle Web-Zip request
        if (phase == GamePhase.PLAYING && inputZipRequested) {
            inputZipRequested = false
            tryTriggerWebZip()
        }

        // Recharge Web-Zip (upgraded via ZIP_SPEED!)
        val effectiveZipCooldown = (ZIP_COOLDOWN_SEC - (upgrades.zipSpeed - 1) * 0.36f).coerceAtLeast(1.1f)
        if (zipCharge < 1f) {
            zipCharge = (zipCharge + dt / effectiveZipCooldown).coerceAtMost(1f)
        }

        // Find best skyscraper anchor ahead (biased slightly toward player's steer side)
        updateBestAnchorCandidate(steer)

        // Handle swing press / release edges
        if (swingHeld && !lastSwingPressed) {
            if (bestCandidate.valid) {
                attachWeb(bestCandidate, playEffects = phase == GamePhase.PLAYING)
            }
        } else if (!swingHeld && lastSwingPressed) {
            if (isSwinging) {
                releaseWeb(playEffects = phase == GamePhase.PLAYING)
            }
        }
        lastSwingPressed = swingHeld

        // If player is still holding RED and flew past anchor too far behind, smoothly auto-reattach ahead!
        if (isSwinging && swingHeld && (activeAnchor.z > playerPos.z + 24f || playerPos.y > activeAnchor.y + 6f)) {
            if (bestCandidate.valid && bestCandidate.point.z < playerPos.z - 8f) {
                releaseWeb(playEffects = false)
                attachWeb(bestCandidate, playEffects = phase == GamePhase.PLAYING)
            }
        }

        // Substepped physics integration for rock-solid pendulum constraint
        val substeps = 2
        val subDt = dt / substeps
        repeat(substeps) {
            integratePhysics(subDt, steer, swingHeld)
            resolveBuildingCollisions()
            resolveStreetBounce()
        }

        // Update web whip animation
        if (webShootProgress < 1f) {
            webShootProgress = (webShootProgress + dt * 11f).coerceAtMost(1f)
        }

        // Update flip somersault animation
        if (flipVelocityDeg != 0f) {
            flipAngleDeg += flipVelocityDeg * dt
            if (abs(flipAngleDeg) >= 360f) {
                flipAngleDeg = 0f
                flipVelocityDeg = 0f
                if (phase == GamePhase.PLAYING) {
                    awardFeedback(FeedbackType.FLIP, 75)
                }
            }
        }

        // Update character visual orientation smoothly
        updateCharacterOrientation(dt, steer)

        // Decay camera shake, flashes, and FOV kick
        cameraShake = max(0f, cameraShake - dt * 3.8f)
        fovKick = max(0f, fovKick - dt * 2.4f)
        hitFlashAlpha = max(0f, hitFlashAlpha - dt * 2.6f)
        strikeFlashAlpha = max(0f, strikeFlashAlpha - dt * 2.1f)
        bossHitFlash = max(0f, bossHitFlash - dt * 3.2f)

        // Update Final Boss (Magneto & Doomsday Bomb)
        if (bossActive && !bossDefeated) {
            updateBoss(dt)
        }

        // Collect aerial rings, gold coins & score
        if (phase == GamePhase.PLAYING) {
            checkRingCollisions(dt)
            checkCoinCollisions(dt)
            updateScoringAndTimer(dt)
        } else {
            // Still spin rings & coins smoothly in menu
            for (r in nearbyRings) {
                if (r.collected) r.collectAnim = (r.collectAnim + dt * 3f).coerceAtMost(1f)
            }
            for (c in nearbyCoins) {
                if (c.collected) c.collectAnim = (c.collectAnim + dt * 4f).coerceAtMost(1f)
            }
        }

        updateParticles(dt)
        updateAmbientDust(dt)
    }

    private fun computeMenuAutopilot(dt: Float): Float {
        // Gracefully steer down center avenue & alternate left/right swings
        val steer = (-playerPos.x * 0.045f).coerceIn(-0.6f, 0.6f)
        if (autopilotSwingTimer > 0f) {
            autopilotSwingTimer -= dt
            // Release naturally on upward rise
            if (playerVel.y > 10f && swingElapsed > 0.7f) {
                autopilotSwingTimer = 0f
                autopilotReleaseTimer = 0.75f
            }
        } else {
            autopilotReleaseTimer -= dt
            if (autopilotReleaseTimer <= 0f || (playerPos.y < 24f && playerVel.y < -2f)) {
                if (bestCandidate.valid) {
                    autopilotSwingTimer = 1.15f + rng.nextFloat() * 0.55f
                }
            }
        }
        return steer
    }

    private fun updateBestAnchorCandidate(steerBias: Float) {
        bestCandidate.valid = false
        var bestScore = Float.NEGATIVE_INFINITY

        val preferredSide = when {
            steerBias < -0.2f -> -1
            steerBias > 0.2f -> 1
            else -> if (activeAnchorSide > 0) -1 else 1 // Natural left-right alternating rhythm!
        }

        for (b in nearbyBuildings) {
            // Must be roughly ahead of player along -Z
            val dzCenter = b.centerZ - playerPos.z
            if (dzCenter > 16f || dzCenter < -MAX_WEB_RANGE - b.halfD) continue
            if (abs(b.centerX - playerPos.x) > 58f) continue

            // Find closest facade surface facing the player (NOT inside the building)
            val minX = b.centerX - b.halfW
            val maxX = b.centerX + b.halfW
            val minZ = b.centerZ - b.halfD
            val maxZ = b.centerZ + b.halfD

            val side = if (b.centerX >= playerPos.x) 1 else -1
            val anchorX = if (side > 0) minX else maxX
            // Clamp Z nicely onto visible front/side wall ahead of hero
            val targetZ = (playerPos.z - 28f).coerceIn(minZ + 4f, maxZ - 4f)
            // Anchor height comfortably above player so rope pulls up & forward
            val desiredY = (playerPos.y + 18f).coerceAtLeast(36f)
            val anchorY = desiredY.coerceAtMost(b.height - 4f)
            if (anchorY < playerPos.y + 4f) continue

            val dx = anchorX - playerPos.x
            val dy = anchorY - playerPos.y
            val dz = targetZ - playerPos.z
            val dist = sqrt(dx * dx + dy * dy + dz * dz)

            if (dist < 14f || dist > MAX_WEB_RANGE) continue
            if (dz > -6f) continue // Only anchor ahead!

            // Ideal elevation angle for heroic pendulum swing
            val horizDist = sqrt(dx * dx + dz * dz)
            val angleScore = -abs((dy / horizDist) - 0.52f) * 30f
            val distScore = -abs(dist - 38f) * 0.65f
            val sideBonus = if (side == preferredSide) 14f else 0f
            val closeAvenueBonus = if (abs(dx) < 30f) 10f else -abs(dx) * 0.35f

            val score = angleScore + distScore + sideBonus + closeAvenueBonus
            if (score > bestScore) {
                bestScore = score
                bestCandidate.point.set(anchorX, anchorY, targetZ)
                bestCandidate.side = side
                bestCandidate.buildingHeight = b.height
                bestCandidate.distance = dist
                bestCandidate.valid = true
            }
        }
    }

    private fun attachWeb(candidate: AnchorCandidate, playEffects: Boolean) {
        isSwinging = true
        isZipping = false
        activeAnchor.copyFrom(candidate.point)
        activeAnchorSide = candidate.side
        val currentDist = Vec3.distance(playerPos, activeAnchor)
        // Slightly shorten long ropes so the arc snaps taut and clears street traffic cleanly!
        ropeLength = (currentDist * 0.94f).coerceIn(MIN_SWING_ROPE, MAX_SWING_ROPE)
        webShootProgress = 0f
        swingElapsed = 0f
        flipAngleDeg = 0f
        flipVelocityDeg = 0f

        // Instant taut tug gives tactile "Thwip!" launch snap
        tmpVec.set(
            activeAnchor.x - playerPos.x,
            activeAnchor.y - playerPos.y,
            activeAnchor.z - playerPos.z,
        ).normalize()
        playerVel.addScaled(tmpVec, 4.2f)
        // Maintain forward momentum
        if (playerVel.z > -22f) playerVel.z -= 5f

        spawnBurst(activeAnchor, count = 12, r = 0.92f, g = 0.96f, b = 1f, speed = 11f)

        if (playEffects) {
            onAudioCue(AudioCue.THWIP, combo)
            onHaptic(0)
            cameraShake = max(cameraShake, 0.22f)
        }
    }

    private fun releaseWeb(playEffects: Boolean) {
        isSwinging = false
        webTension = 0f
        val horizSpeed = playerVel.horizontalLength()

        // Optimal release near upward forward arc triggers heroic slingshot boost!
        val isPerfect = playerVel.y > 4.5f && horizSpeed > 24f && swingElapsed > 0.35f
        if (isPerfect) {
            playerVel.y = max(playerVel.y * 1.24f + 7.5f, 18f)
            playerVel.z *= 1.13f
            playerVel.x *= 1.06f
            flipVelocityDeg = -640f // Front somersault!
            fovKick = 1f
            cameraShake = max(cameraShake, 0.48f)
            zipCharge = (zipCharge + 0.28f).coerceAtMost(1f)
            spawnBurst(playerPos, count = 18, r = 1f, g = 0.85f, b = 0.35f, speed = 15f)
            if (playEffects) {
                combo = (combo + 1).coerceAtMost(12)
                if (combo > maxCombo) maxCombo = combo
                comboDecayTimer = 5.5f
                awardFeedback(FeedbackType.PERFECT, 150)
                onAudioCue(AudioCue.RELEASE_PERFECT, combo)
                onHaptic(1)
            }
        } else {
            // Smooth forward hop on release so even casual taps feel airy and responsive
            playerVel.y += 4.5f
            if (horizSpeed > 20f && swingElapsed > 0.5f) {
                flipVelocityDeg = -520f
            }
            if (playEffects) {
                onAudioCue(AudioCue.RELEASE_SOFT, combo)
            }
        }
    }

    private fun tryTriggerWebZip() {
        if (zipCharge < 0.99f) return
        if (isSwinging) {
            isSwinging = false
            webTension = 0f
        }
        isZipping = true
        zipTimer = 0.34f
        zipCharge = 0f
        flipAngleDeg = 0f
        flipVelocityDeg = 0f

        // Twin forward anchor points on flanking avenue facades
        val aveIdx = kotlin.math.floor((playerPos.x + CityGenerator.CELL_X * 0.5f) / CityGenerator.CELL_X)
        val aveCenterX = aveIdx * CityGenerator.CELL_X
        zipLeftAnchor.set(aveCenterX - 18f, playerPos.y + 12f, playerPos.z - 42f)
        zipRightAnchor.set(aveCenterX + 18f, playerPos.y + 12f, playerPos.z - 42f)

        // Blistering slingshot forward & slightly up!
        playerVel.z = min(playerVel.z - 22f, -49f)
        playerVel.y = max(playerVel.y * 0.4f + 13.5f, 15f)
        if (bossActive && !bossDefeated) {
            bossGap = max(12f, bossGap - 11.5f)
        }
        cameraShake = 0.65f
        fovKick = 1.2f
        spawnBurst(playerPos, count = 20, r = 0.48f, g = 0.85f, b = 1f, speed = 16f)
        spawnBurst(zipLeftAnchor, count = 8, r = 1f, g = 1f, b = 1f, speed = 9f)
        spawnBurst(zipRightAnchor, count = 8, r = 1f, g = 1f, b = 1f, speed = 9f)

        if (bossActive && bossInStrikeRange && !bossDefeated) {
            triggerBossStrike()
        } else {
            awardFeedback(FeedbackType.ZIP, 100)
            onAudioCue(AudioCue.WEB_ZIP, combo)
            onHaptic(2)
        }
    }

    private fun integratePhysics(dt: Float, steer: Float, swingHeld: Boolean) {
        if (isZipping) {
            zipTimer -= dt
            if (zipTimer <= 0f) {
                isZipping = false
            }
        }

        // Apply gravity (reduced briefly during Web-Zip lunge)
        playerVel.y -= GRAVITY * (if (isZipping) 0.25f else 1f) * dt

        // Maintain forward momentum along avenue (-Z) so gameplay always flows forward smoothly
        val forwardBaseline = if (phase == GamePhase.MENU) 28f else 24f
        if (!isSwinging && !isZipping && -playerVel.z < forwardBaseline) {
            playerVel.z -= 7.5f * dt
        }

        // Carving lateral steering (stronger & more gratifying during swing!)
        val steerForce = if (isSwinging) 36f else 26f
        playerVel.x += steer * steerForce * dt

        // Soft centering guard so player stays inside the bustling skyscraper corridor unless steering
        if (abs(steer) < 0.08f && !isSwinging) {
            val aveIdx = kotlin.math.floor((playerPos.x + CityGenerator.CELL_X * 0.5f) / CityGenerator.CELL_X)
            val aveCenterX = aveIdx * CityGenerator.CELL_X
            playerVel.x += (aveCenterX - playerPos.x) * 0.45f * dt
        }

        // Integrate position
        playerPos.addScaled(playerVel, dt)

        // Apply True 3D Pendulum Web Constraint
        if (isSwinging) {
            swingElapsed += dt

            // Subtle reel-in if skimming dangerously low near the avenue
            if (playerPos.y < 14f && ropeLength > MIN_SWING_ROPE) {
                ropeLength = max(MIN_SWING_ROPE, ropeLength - 18f * dt)
            } else if (swingElapsed < 0.65f && ropeLength > 26f) {
                // Slight initial tension tighten gives energetic swing acceleration
                ropeLength -= 5.2f * dt
            }

            tmpVec.set(
                playerPos.x - activeAnchor.x,
                playerPos.y - activeAnchor.y,
                playerPos.z - activeAnchor.z,
            )
            val dist = tmpVec.length()

            if (dist > 0.001f) {
                val invD = 1f / dist
                tmpVec.x *= invD
                tmpVec.y *= invD
                tmpVec.z *= invD // unit vector from anchor -> player

                if (dist >= ropeLength) {
                    // Project Spider-Man onto pendulum sphere surface
                    playerPos.set(
                        activeAnchor.x + tmpVec.x * ropeLength,
                        activeAnchor.y + tmpVec.y * ropeLength,
                        activeAnchor.z + tmpVec.z * ropeLength,
                    )

                    // Cancel outward radial velocity while preserving 100% of tangential speed!
                    val radialSpeed = playerVel.dot(tmpVec)
                    if (radialSpeed > 0f) {
                        playerVel.addScaled(tmpVec, -radialSpeed)
                        webTension = (radialSpeed / 22f + 0.45f).coerceIn(0.25f, 1f)
                    } else {
                        webTension = 0.65f
                    }

                    // Tangential Swing Pump: holding RED naturally pumps energy forward down the arc
                    if (swingHeld) {
                        // Project forward (-Z) onto tangent plane perpendicular to rope
                        tmpTangent.set(steer * 0.42f, 0f, -1f)
                        val proj = tmpTangent.dot(tmpVec)
                        tmpTangent.addScaled(tmpVec, -proj)
                        if (tmpTangent.lengthSquared() > 0.001f) {
                            tmpTangent.normalize()
                            // Strongest boost near bottom/descent of arc (amplified by WEB_BOOST upgrade!)
                            val boostMult = 1f + (upgrades.webBoost - 1) * 0.14f
                            val pumpStrength = (if (playerVel.y < 3f) 19.5f else 11.5f) * boostMult
                            playerVel.addScaled(tmpTangent, pumpStrength * dt)
                        }
                    }
                } else {
                    webTension = (dist / ropeLength * 0.4f).coerceIn(0f, 0.45f)
                }
            }
        } else {
            webTension = max(0f, webTension - dt * 5f)
        }

        // Gentle aerodynamic drag & speed clamp
        val drag = if (isSwinging) 0.045f else BASE_AIR_DRAG
        val damp = 1f - drag * dt
        playerVel.x *= damp
        playerVel.z *= damp

        val spd = playerVel.length()
        if (spd > MAX_SPEED_MS) {
            val s = MAX_SPEED_MS / spd
            playerVel.x *= s
            playerVel.y *= s
            playerVel.z *= s
        }

        // Clamp absurd ceiling altitude
        if (playerPos.y > 120f) {
            playerPos.y = 120f
            if (playerVel.y > 0f) playerVel.y *= 0.2f
        }
    }

    private fun resolveBuildingCollisions() {
        val heroRadius = 1.45f
        for (b in nearbyBuildings) {
            if (playerPos.y > b.height + 1.5f) continue
            val minX = b.centerX - b.halfW - heroRadius
            val maxX = b.centerX + b.halfW + heroRadius
            val minZ = b.centerZ - b.halfD - heroRadius
            val maxZ = b.centerZ + b.halfD + heroRadius

            if (playerPos.x > minX && playerPos.x < maxX && playerPos.z > minZ && playerPos.z < maxZ) {
                // Find shallowest penetration axis -> agile hero Wall-Kick!
                val dLeft = abs(playerPos.x - minX)
                val dRight = abs(maxX - playerPos.x)
                val dFront = abs(maxZ - playerPos.z)
                val dBack = abs(playerPos.z - minZ)
                val minPen = min(min(dLeft, dRight), min(dFront, dBack))

                when (minPen) {
                    dLeft -> {
                        playerPos.x = minX
                        playerVel.x = -max(abs(playerVel.x) * 0.65f, 11f)
                    }
                    dRight -> {
                        playerPos.x = maxX
                        playerVel.x = max(abs(playerVel.x) * 0.65f, 11f)
                    }
                    dFront -> {
                        playerPos.z = maxZ
                        playerVel.z = -max(abs(playerVel.z) * 0.5f, 16f)
                        playerPos.y = max(playerPos.y + 1.2f, 6f)
                    }
                    else -> {
                        playerPos.z = minZ
                        playerVel.z = min(playerVel.z, -20f)
                    }
                }
                // Agile upward spring off skyscraper glass
                playerVel.y = max(playerVel.y, 12f)
                spawnBurst(playerPos, count = 10, r = 1f, g = 0.9f, b = 0.7f, speed = 11f)
                if (phase == GamePhase.PLAYING) {
                    cameraShake = max(cameraShake, 0.35f)
                    onAudioCue(AudioCue.WALL_KICK, combo)
                    onHaptic(0)
                }
            }
        }
    }

    private fun resolveStreetBounce() {
        if (playerPos.y < MIN_CLEARANCE_Y) {
            playerPos.y = MIN_CLEARANCE_Y
            if (isSwinging) {
                isSwinging = false
                webTension = 0f
            }
            // Athletic avenue vault / spring-launch keeps flow alive!
            playerVel.y = max(abs(playerVel.y) * 0.75f + 16f, 22f)
            if (playerVel.z > -24f) playerVel.z -= 7f
            flipVelocityDeg = -560f
            spawnBurst(playerPos, count = 14, r = 0.95f, g = 0.92f, b = 0.85f, speed = 12f)
            if (phase == GamePhase.PLAYING) {
                cameraShake = max(cameraShake, 0.4f)
                awardFeedback(FeedbackType.BOUNCE, 50)
                onAudioCue(AudioCue.BOUNCE, combo)
                onHaptic(1)
            }
        }
    }

    private fun updateCharacterOrientation(dt: Float, steer: Float) {
        val horizSpeed = playerVel.horizontalLength()
        // Smooth yaw toward velocity vector (facing -Z is yaw = 0)
        val targetYaw = if (horizSpeed > 3f) {
            Math.toDegrees(atan2(-playerVel.x.toDouble(), -playerVel.z.toDouble())).toFloat()
                .coerceIn(-48f, 48f)
        } else {
            0f
        }
        playerYawDeg += (targetYaw - playerYawDeg) * (dt * 7f).coerceAtMost(1f)

        // Heroic pitch angle: pitches forward in dive, pitches up on swing ascent!
        val targetPitch = when {
            isZipping -> -72f
            isSwinging -> (playerVel.y * 1.45f - 22f).coerceIn(-62f, 38f)
            else -> (playerVel.y * 1.65f - 26f).coerceIn(-74f, 42f)
        }
        playerPitchDeg += (targetPitch - playerPitchDeg) * (dt * 8f).coerceAtMost(1f)

        // Dynamic banking roll when carving left/right or swinging off a side building
        val anchorRoll = if (isSwinging) -activeAnchorSide * 18f else 0f
        val targetRoll = (-steer * 30f + anchorRoll - playerVel.x * 0.65f).coerceIn(-44f, 44f)
        playerRollDeg += (targetRoll - playerRollDeg) * (dt * 7.5f).coerceAtMost(1f)
    }

    private fun checkRingCollisions(dt: Float) {
        for (r in nearbyRings) {
            if (r.collected) {
                r.collectAnim = (r.collectAnim + dt * 2.8f).coerceAtMost(1f)
                continue
            }
            val dx = playerPos.x - r.x
            val dy = playerPos.y - r.y
            val dz = playerPos.z - r.z
            val hitRadius = r.radius + 2.6f
            if (dx * dx + dy * dy + dz * dz <= hitRadius * hitRadius) {
                r.collected = true
                r.collectAnim = 0f
                ringsCollected++
                combo = (combo + 1).coerceAtMost(12)
                if (combo > maxCombo) maxCombo = combo
                comboDecayTimer = 6.5f

                // Satisfying speed surge & timer extension!
                playerVel.z = min(playerVel.z - 9.5f, -38f)
                if (bossActive && !bossDefeated) {
                    bossGap = max(13f, bossGap - 6.5f)
                    bossBombTimerSec = min(bossBombTimerSec + 3.5f, 99f)
                }
                if (r.isGolden) {
                    timeRemainingSec = min(timeRemainingSec + 6f, 99f)
                    zipCharge = 1f
                    awardFeedback(FeedbackType.BOOST, 300)
                    spawnBurst(Vec3(r.x, r.y, r.z), count = 24, r = 1f, g = 0.84f, b = 0.25f, speed = 18f)
                } else {
                    timeRemainingSec = min(timeRemainingSec + 3f, 99f)
                    zipCharge = (zipCharge + 0.35f).coerceAtMost(1f)
                    awardFeedback(FeedbackType.RING, 200)
                    spawnBurst(Vec3(r.x, r.y, r.z), count = 18, r = 0.38f, g = 0.92f, b = 1f, speed = 15f)
                }
                fovKick = 0.9f
                cameraShake = max(cameraShake, 0.32f)
                onAudioCue(AudioCue.RING, combo)
                onHaptic(1)
            }
        }
    }

    private fun checkCoinCollisions(dt: Float) {
        val magnetRadius = 4.2f + (upgrades.coinMagnet - 1) * 5.2f
        val pullSpeed = 24f + (upgrades.coinMagnet - 1) * 8f
        for (c in nearbyCoins) {
            if (c.collected) {
                c.collectAnim = (c.collectAnim + dt * 4.2f).coerceAtMost(1f)
                continue
            }
            val dx = playerPos.x - c.pos.x
            val dy = playerPos.y - c.pos.y
            val dz = playerPos.z - c.pos.z
            val distSq = dx * dx + dy * dy + dz * dz

            // Pull coins magnetically when inside magnet radius!
            if (distSq <= magnetRadius * magnetRadius && distSq > 9f) {
                val dist = sqrt(distSq)
                val step = (pullSpeed * dt) / dist
                c.pos.x += dx * step
                c.pos.y += dy * step
                c.pos.z += dz * step
            }

            if (distSq <= 11.5f) {
                c.collected = true
                c.collectAnim = 0f
                val value = 5
                runCoins += value
                totalCoins += value
                score += 25 * combo
                if (score > bestScore) {
                    bestScore = score
                    isNewRecord = true
                }
                spawnBurst(c.pos, count = 8, r = 1f, g = 0.88f, b = 0.25f, speed = 10f)
                onAudioCue(AudioCue.COIN, combo)
                onHaptic(0)
            }
        }
    }

    private fun updateBoss(dt: Float) {
        val phaseIdx = (bossMaxHealth - bossHealth).coerceIn(0, 2) // 0, 1, 2
        val aveIdx = kotlin.math.floor((playerPos.x + CityGenerator.CELL_X * 0.5f) / CityGenerator.CELL_X)
        val aveCenterX = aveIdx * CityGenerator.CELL_X

        if (phase == GamePhase.MENU) {
            // Dramatic cinematic framing on the title screen over the destroyed city
            bossGap = 48f
            planetImpactProgress = 0.34f + sin(animTime * 0.5f) * 0.04f
            bossPos.set(
                aveCenterX + sin(animTime * 0.9f) * 8.5f,
                35f + sin(animTime * 1.4f) * 3.5f,
                playerPos.z - bossGap,
            )
            bombPos.set(bossPos.x, bossPos.y - 8.5f, bossPos.z)
            return
        }

        // Countdown the giant magnetic bomb & draw the rogue planet closer!
        bossBombTimerSec -= dt
        planetImpactProgress = (1f - bossBombTimerSec / bossInitialTimerSec.coerceAtLeast(1f)).coerceIn(0.08f, 1f)
        if (bossBombTimerSec <= 0f) {
            bossBombTimerSec = 0f
            isSwinging = false
            planetCrashAnim = 0f
            planetImpactProgress = 1f
            hitFlashAlpha = 0.55f
            cameraShake = 1.0f
            spawnBurst(bombPos, count = 48, r = 1f, g = 0.45f, b = 0.12f, speed = 28f)
            onAudioCue(AudioCue.BOMB_DETONATE, combo)
            onHaptic(2)
            phase = GamePhase.PLANET_CRASH
            return
        }

        // Gap dynamically narrows when player swings fast & hits momentum boosts!
        val forwardSpeed = (-playerVel.z).coerceAtLeast(0f)
        val escapeSpeed = 29.5f + phaseIdx * 3.8f
        val gapDelta = (escapeSpeed - forwardSpeed) * 0.62f * dt
        bossGap = (bossGap + gapDelta).coerceIn(11f, 82f)

        // Weave menacingly between destroyed skyscrapers
        val weaveSpeed = 1.05f + phaseIdx * 0.35f
        val targetBossX = aveCenterX + sin(animTime * weaveSpeed) * 11.5f
        val targetBossY = 31f + sin(animTime * (weaveSpeed * 0.8f) + 1.0f) * 7.5f
        bossPos.x += (targetBossX - bossPos.x) * (dt * 4.2f).coerceAtMost(1f)
        bossPos.y += (targetBossY - bossPos.y) * (dt * 4.2f).coerceAtMost(1f)
        bossPos.z = playerPos.z - bossGap
        bombPos.set(bossPos.x, bossPos.y - 8.5f, bossPos.z)

        // Approach & strike detection!
        val actualDist = Vec3.distance(playerPos, bossPos)
        bossInStrikeRange = bossGap <= 24f || actualDist <= 28f
        if (bossInStrikeRange && !announcedStrikeRange) {
            announcedStrikeRange = true
            awardFeedback(FeedbackType.BOSS_CLOSE, 0)
        } else if (!bossInStrikeRange && bossGap > 30f) {
            announcedStrikeRange = false
        }

        if (bossGap <= 15.5f || actualDist <= 16.5f) {
            triggerBossStrike()
            return
        }

        // Magneto launches pulsing magnetic debris orbs down the avenue
        bossProjectileCooldown -= dt
        if (bossProjectileCooldown <= 0f) {
            val interval = when (phaseIdx) {
                0 -> 2.65f
                1 -> 1.95f
                else -> 1.48f
            }
            bossProjectileCooldown = interval
            spawnMagneticProjectile()
        }

        // Move & check collisions on projectiles
        val iter = bossProjectiles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.age += dt
            p.spin += dt * 240f
            p.pos.addScaled(p.vel, dt)
            if (p.age >= p.maxAge || p.pos.z > playerPos.z + 18f) {
                iter.remove()
                continue
            }
            val dx = playerPos.x - p.pos.x
            val dy = playerPos.y - p.pos.y
            val dz = playerPos.z - p.pos.z
            val hitR = p.radius + 1.85f
            if (dx * dx + dy * dy + dz * dz <= hitR * hitR) {
                iter.remove()
                // Knockback & magnetic stun — never cheap instant-kill
                isSwinging = false
                webTension = 0f
                playerVel.z = min(-16f, playerVel.z * 0.55f)
                playerVel.y = max(playerVel.y, 10f)
                bossGap = (bossGap + 10.5f).coerceAtMost(82f)
                hitFlashAlpha = 0.85f
                cameraShake = 0.72f
                combo = 1
                spawnBurst(p.pos, count = 20, r = 0.92f, g = 0.25f, b = 1.0f, speed = 16f)
                awardFeedback(FeedbackType.BOSS_HIT, 0)
                onAudioCue(AudioCue.PROJECTILE_HIT, combo)
                onHaptic(2)
            }
        }
    }

    private fun spawnMagneticProjectile() {
        val startPos = Vec3(bossPos.x, bossPos.y - 2f, bossPos.z + 3f)
        val aimX = playerPos.x + (rng.nextFloat() - 0.5f) * 6f
        val aimY = playerPos.y.coerceIn(12f, 44f)
        val dir = Vec3(aimX - startPos.x, aimY - startPos.y, playerPos.z - startPos.z).normalize()
        val speed = 22f + (bossMaxHealth - bossHealth) * 4f
        bossProjectiles.add(
            MagneticProjectile(
                pos = startPos,
                vel = Vec3(dir.x * speed, dir.y * speed * 0.65f, dir.z * speed),
                radius = 2.25f,
            )
        )
    }

    private fun triggerBossStrike() {
        bossHealth = (bossHealth - 1).coerceAtLeast(0)
        bossHitFlash = 1.0f
        strikeFlashAlpha = 0.90f
        cameraShake = 0.95f
        fovKick = 1.4f
        zipCharge = 1.0f
        isZipping = false
        isSwinging = false
        webTension = 0f
        bossProjectiles.clear()

        combo = (combo + 2).coerceAtMost(12)
        if (combo > maxCombo) maxCombo = combo
        comboDecayTimer = 7.0f

        spawnBurst(bombPos, count = 36, r = 1f, g = 0.85f, b = 0.25f, speed = 24f)
        spawnBurst(bossPos, count = 24, r = 0.42f, g = 0.92f, b = 1f, speed = 20f)
        awardFeedback(FeedbackType.BOSS_STRIKE, 500)

        // Heroic back/front flip launch off Magneto!
        flipVelocityDeg = -700f
        playerVel.y = 22f
        playerVel.z = min(playerVel.z, -34f)
        onHaptic(2)

        if (bossHealth <= 0) {
            bossDefeated = true
            score += (bossBombTimerSec.toInt() * 50) + 1500
            if (score > bestScore) {
                bestScore = score
                isNewRecord = true
            }
            spawnBurst(bombPos, count = 55, r = 1f, g = 0.92f, b = 0.35f, speed = 32f)
            onAudioCue(AudioCue.BOSS_VICTORY, combo)
            phase = GamePhase.VICTORY
        } else {
            bossBombTimerSec = min(bossBombTimerSec + 9f, 99f)
            bossGap = 62f + (bossMaxHealth - bossHealth) * 6f
            bossInStrikeRange = false
            announcedStrikeRange = false
            bossProjectileCooldown = 1.5f
            onAudioCue(AudioCue.BOSS_STRIKE, combo)
        }
    }

    private fun updateScoringAndTimer(dt: Float) {
        val forwardDist = (startZ - playerPos.z).coerceAtLeast(0f)
        val newDist = forwardDist.toInt()
        if (newDist > distanceMeters) {
            val delta = newDist - distanceMeters
            distanceMeters = newDist
            score += delta * combo
        }

        val speedKmh = (playerVel.length() * 3.2f).toInt()
        if (speedKmh > maxSpeedKmh) maxSpeedKmh = speedKmh

        if (combo > 1) {
            comboDecayTimer -= dt
            if (comboDecayTimer <= 0f) {
                combo = 1
            }
        }

        if (mode == GameMode.RACE) {
            timeRemainingSec -= dt
            if (timeRemainingSec <= 0f) {
                timeRemainingSec = 0f
                isSwinging = false
                phase = GamePhase.GAME_OVER
                if (score > bestScore) {
                    bestScore = score
                    isNewRecord = true
                }
            }
        }
    }

    private fun awardFeedback(type: FeedbackType, basePoints: Int) {
        score += basePoints * combo
        if (score > bestScore && mode == GameMode.RACE) {
            bestScore = score
            isNewRecord = true
        }
        lastFeedback = FeedbackEvent(
            id = ++feedbackSeq,
            type = type,
            bonusPoints = basePoints * combo,
        )
        feedbackAge = 0f
    }

    private fun spawnBurst(center: Vec3, count: Int, r: Float, g: Float, b: Float, speed: Float) {
        for (i in 0 until count) {
            if (sparks.size >= 115) break
            val theta = rng.nextFloat() * 2f * PI.toFloat()
            val phi = (rng.nextFloat() - 0.5f) * PI.toFloat()
            val spd = speed * (0.45f + rng.nextFloat() * 0.75f)
            sparks.add(
                SparkParticle(
                    pos = center.immutableCopy(),
                    vel = Vec3(
                        cos(theta) * cos(phi) * spd,
                        sin(phi) * spd + 2f,
                        sin(theta) * cos(phi) * spd,
                    ),
                    life = 0f,
                    maxLife = 0.28f + rng.nextFloat() * 0.30f,
                    size = 0.35f + rng.nextFloat() * 0.38f,
                    r = r,
                    g = g,
                    b = b,
                )
            )
        }
    }

    private fun updateParticles(dt: Float) {
        val iter = sparks.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.life += dt
            if (p.life >= p.maxLife) {
                iter.remove()
            } else {
                p.vel.y -= 14f * dt
                p.pos.addScaled(p.vel, dt)
            }
        }
    }

    private fun updateAmbientDust(dt: Float) {
        for (d in dust) {
            d.drift += dt * 1.4f
            d.pos.y += sin(d.drift) * 0.8f * dt
            // Keep dust cloud recycled ahead of hero
            if (d.pos.z > playerPos.z + 25f) {
                d.pos.z = playerPos.z - 95f - rng.nextFloat() * 45f
                d.pos.x = playerPos.x + (rng.nextFloat() - 0.5f) * 66f
                d.pos.y = 8f + rng.nextFloat() * 58f
            } else if (d.pos.z < playerPos.z - 150f) {
                d.pos.z = playerPos.z - 20f - rng.nextFloat() * 80f
            }
        }
    }

    fun buildSnapshot(soundEnabled: Boolean): HudSnapshot {
        val speedMs = playerVel.length()
        val speedKmh = (speedMs * 3.2f).toInt().coerceIn(0, 260)
        return HudSnapshot(
            phase = phase,
            mode = mode,
            skyTheme = skyTheme,
            score = score,
            bestScore = bestScore,
            combo = combo,
            maxCombo = maxCombo,
            speedKmh = speedKmh,
            maxSpeedKmh = maxSpeedKmh,
            altitudeMeters = playerPos.y.toInt().coerceAtLeast(0),
            distanceMeters = distanceMeters,
            timeRemainingSec = timeRemainingSec,
            ringsCollected = ringsCollected,
            hasAnchorLock = bestCandidate.valid,
            anchorSide = bestCandidate.side,
            isSwinging = isSwinging,
            isZipping = isZipping,
            zipCharge = zipCharge,
            webTension = webTension,
            speedFactor = ((speedMs - 26f) / 28f).coerceIn(0f, 1f),
            soundEnabled = soundEnabled,
            lastFeedback = lastFeedback,
            isNewRecord = isNewRecord,
            flipActive = flipVelocityDeg != 0f,
            bossActive = bossActive,
            bossHealth = bossHealth,
            bossMaxHealth = bossMaxHealth,
            bossDistanceMeters = bossGap.toInt().coerceAtLeast(0),
            bossInStrikeRange = bossInStrikeRange,
            bossBombTimerSec = bossBombTimerSec,
            bossDefeated = bossDefeated,
            hitFlashAlpha = hitFlashAlpha,
            strikeFlashAlpha = strikeFlashAlpha,
            planetImpactProgress = planetImpactProgress,
            planetCrashed = planetCrashed,
            totalCoins = totalCoins,
            runCoins = runCoins,
            upgrades = upgrades,
            selectedSuit = selectedSuit,
            unlockedSuits = unlockedSuits,
        )
    }
}
