package com.example.game

enum class GameMode {
    BOSS,
    RACE,
    FREE,
}

enum class GamePhase {
    MENU,
    PLAYING,
    PAUSED,
    PLANET_CRASH,
    GAME_OVER,
    VICTORY,
}

enum class SkyTheme(
    val zenithRgb: FloatArray,
    val horizonRgb: FloatArray,
    val groundBounceRgb: FloatArray,
    val sunColorRgb: FloatArray,
    val sunDir: FloatArray,
    val fogDensity: Float,
    val windowGlowRgb: FloatArray,
    val ambientStrength: Float,
    val streetTint: FloatArray,
    val isRuined: Boolean = false,
) {
    RUINED(
        zenithRgb = floatArrayOf(0.14f, 0.08f, 0.11f),
        horizonRgb = floatArrayOf(0.68f, 0.28f, 0.18f),
        groundBounceRgb = floatArrayOf(0.24f, 0.11f, 0.09f),
        sunColorRgb = floatArrayOf(1.0f, 0.48f, 0.24f),
        sunDir = floatArrayOf(-0.32f, 0.22f, -0.92f),
        fogDensity = 0.0062f,
        windowGlowRgb = floatArrayOf(1.0f, 0.46f, 0.18f),
        ambientStrength = 0.40f,
        streetTint = floatArrayOf(0.56f, 0.44f, 0.40f),
        isRuined = true,
    ),
    SUNSET(
        zenithRgb = floatArrayOf(0.11f, 0.21f, 0.49f),
        horizonRgb = floatArrayOf(0.98f, 0.56f, 0.34f),
        groundBounceRgb = floatArrayOf(0.32f, 0.20f, 0.26f),
        sunColorRgb = floatArrayOf(1.0f, 0.80f, 0.52f),
        sunDir = floatArrayOf(-0.42f, 0.26f, -0.87f),
        fogDensity = 0.0044f,
        windowGlowRgb = floatArrayOf(1.0f, 0.82f, 0.52f),
        ambientStrength = 0.48f,
        streetTint = floatArrayOf(0.92f, 0.80f, 0.78f),
    ),
    DAY(
        zenithRgb = floatArrayOf(0.16f, 0.47f, 0.86f),
        horizonRgb = floatArrayOf(0.76f, 0.89f, 0.99f),
        groundBounceRgb = floatArrayOf(0.38f, 0.44f, 0.52f),
        sunColorRgb = floatArrayOf(1.0f, 0.98f, 0.90f),
        sunDir = floatArrayOf(0.45f, 0.72f, -0.52f),
        fogDensity = 0.0036f,
        windowGlowRgb = floatArrayOf(0.86f, 0.94f, 1.0f),
        ambientStrength = 0.56f,
        streetTint = floatArrayOf(0.95f, 0.97f, 1.0f),
    ),
    NIGHT(
        zenithRgb = floatArrayOf(0.02f, 0.04f, 0.14f),
        horizonRgb = floatArrayOf(0.12f, 0.18f, 0.38f),
        groundBounceRgb = floatArrayOf(0.08f, 0.10f, 0.20f),
        sunColorRgb = floatArrayOf(0.58f, 0.74f, 1.0f),
        sunDir = floatArrayOf(-0.35f, 0.52f, -0.78f),
        fogDensity = 0.0052f,
        windowGlowRgb = floatArrayOf(1.0f, 0.86f, 0.48f),
        ambientStrength = 0.34f,
        streetTint = floatArrayOf(0.62f, 0.68f, 0.84f),
    ),
}

enum class FeedbackType {
    PERFECT,
    ZIP,
    RING,
    FLIP,
    BOUNCE,
    BOOST,
    BOSS_STRIKE,
    BOSS_HIT,
    BOSS_CLOSE,
    COIN,
}

enum class UpgradeType(val baseCost: Int, val stepCost: Int, val maxLevel: Int = 5) {
    WEB_BOOST(baseCost = 35, stepCost = 45),
    ZIP_SPEED(baseCost = 40, stepCost = 50),
    COIN_MAGNET(baseCost = 30, stepCost = 40),
    TIME_SHIELD(baseCost = 45, stepCost = 55);

    fun costForNextLevel(currentLevel: Int): Int = baseCost + (currentLevel - 1) * stepCost
}

data class UpgradeLevels(
    val webBoost: Int = 1,
    val zipSpeed: Int = 1,
    val coinMagnet: Int = 1,
    val timeShield: Int = 1,
) {
    fun levelOf(type: UpgradeType): Int = when (type) {
        UpgradeType.WEB_BOOST -> webBoost
        UpgradeType.ZIP_SPEED -> zipSpeed
        UpgradeType.COIN_MAGNET -> coinMagnet
        UpgradeType.TIME_SHIELD -> timeShield
    }

    fun withLevel(type: UpgradeType, newLevel: Int): UpgradeLevels = when (type) {
        UpgradeType.WEB_BOOST -> copy(webBoost = newLevel)
        UpgradeType.ZIP_SPEED -> copy(zipSpeed = newLevel)
        UpgradeType.COIN_MAGNET -> copy(coinMagnet = newLevel)
        UpgradeType.TIME_SHIELD -> copy(timeShield = newLevel)
    }
}

enum class SpiderSuit(
    val cost: Int,
    val primary: FloatArray,
    val primaryDark: FloatArray,
    val secondary: FloatArray,
    val detail: FloatArray,
    val emblem: FloatArray,
    val eyeColor: FloatArray,
    val primaryEmissive: Float = 0.08f,
    val secondaryEmissive: Float = 0.04f,
    val emblemEmissive: Float = 0.0f,
) {
    CLASSIC(
        cost = 0,
        primary = floatArrayOf(0.92f, 0.14f, 0.17f, 1f),
        primaryDark = floatArrayOf(0.70f, 0.08f, 0.11f, 1f),
        secondary = floatArrayOf(0.09f, 0.28f, 0.78f, 1f),
        detail = floatArrayOf(0.07f, 0.08f, 0.12f, 1f),
        emblem = floatArrayOf(0.06f, 0.07f, 0.10f, 1f),
        eyeColor = floatArrayOf(1.0f, 1.0f, 1.0f, 1f),
    ),
    SYMBIOTE(
        cost = 80,
        primary = floatArrayOf(0.08f, 0.08f, 0.11f, 1f),
        primaryDark = floatArrayOf(0.04f, 0.04f, 0.07f, 1f),
        secondary = floatArrayOf(0.14f, 0.14f, 0.20f, 1f),
        detail = floatArrayOf(0.22f, 0.24f, 0.30f, 1f),
        emblem = floatArrayOf(0.96f, 0.98f, 1.0f, 1f),
        eyeColor = floatArrayOf(1.0f, 1.0f, 1.0f, 1f),
        primaryEmissive = 0.03f,
        secondaryEmissive = 0.05f,
        emblemEmissive = 0.65f,
    ),
    STEALTH(
        cost = 120,
        primary = floatArrayOf(0.10f, 0.13f, 0.16f, 1f),
        primaryDark = floatArrayOf(0.05f, 0.07f, 0.09f, 1f),
        secondary = floatArrayOf(0.06f, 0.20f, 0.18f, 1f),
        detail = floatArrayOf(0.14f, 0.92f, 0.48f, 1f),
        emblem = floatArrayOf(0.16f, 0.98f, 0.54f, 1f),
        eyeColor = floatArrayOf(0.22f, 1.0f, 0.58f, 1f),
        primaryEmissive = 0.04f,
        secondaryEmissive = 0.06f,
        emblemEmissive = 0.85f,
    ),
    IRON_SPIDER(
        cost = 150,
        primary = floatArrayOf(0.78f, 0.09f, 0.14f, 1f),
        primaryDark = floatArrayOf(0.54f, 0.06f, 0.09f, 1f),
        secondary = floatArrayOf(0.96f, 0.74f, 0.16f, 1f),
        detail = floatArrayOf(0.32f, 0.06f, 0.08f, 1f),
        emblem = floatArrayOf(1.0f, 0.84f, 0.24f, 1f),
        eyeColor = floatArrayOf(1.0f, 0.90f, 0.42f, 1f),
        primaryEmissive = 0.16f,
        secondaryEmissive = 0.30f,
        emblemEmissive = 0.72f,
    ),
    SPIDER_2099(
        cost = 180,
        primary = floatArrayOf(0.07f, 0.16f, 0.48f, 1f),
        primaryDark = floatArrayOf(0.04f, 0.09f, 0.32f, 1f),
        secondary = floatArrayOf(0.86f, 0.12f, 0.22f, 1f),
        detail = floatArrayOf(0.10f, 0.72f, 1.0f, 1f),
        emblem = floatArrayOf(1.0f, 0.16f, 0.24f, 1f),
        eyeColor = floatArrayOf(1.0f, 0.24f, 0.28f, 1f),
        primaryEmissive = 0.10f,
        secondaryEmissive = 0.22f,
        emblemEmissive = 0.78f,
    ),
    URBAN_NOIR(
        cost = 220,
        primary = floatArrayOf(0.09f, 0.09f, 0.13f, 1f),
        primaryDark = floatArrayOf(0.05f, 0.05f, 0.08f, 1f),
        secondary = floatArrayOf(0.90f, 0.10f, 0.16f, 1f),
        detail = floatArrayOf(0.86f, 0.10f, 0.16f, 1f),
        emblem = floatArrayOf(1.0f, 0.14f, 0.19f, 1f),
        eyeColor = floatArrayOf(1.0f, 1.0f, 1.0f, 1f),
        primaryEmissive = 0.04f,
        secondaryEmissive = 0.22f,
        emblemEmissive = 0.75f,
    ),
}

data class FeedbackEvent(
    val id: Long,
    val type: FeedbackType,
    val bonusPoints: Int = 0,
)

data class HudSnapshot(
    val phase: GamePhase = GamePhase.MENU,
    val mode: GameMode = GameMode.BOSS,
    val skyTheme: SkyTheme = SkyTheme.RUINED,
    val score: Int = 0,
    val bestScore: Int = 0,
    val combo: Int = 1,
    val maxCombo: Int = 1,
    val speedKmh: Int = 0,
    val maxSpeedKmh: Int = 0,
    val altitudeMeters: Int = 0,
    val distanceMeters: Int = 0,
    val timeRemainingSec: Float = 60f,
    val ringsCollected: Int = 0,
    val hasAnchorLock: Boolean = false,
    val anchorSide: Int = 0, // -1 left, 1 right, 0 center
    val isSwinging: Boolean = false,
    val isZipping: Boolean = false,
    val zipCharge: Float = 1f, // 0..1
    val webTension: Float = 0f, // 0..1
    val speedFactor: Float = 0f, // 0..1 for speed lines
    val soundEnabled: Boolean = true,
    val lastFeedback: FeedbackEvent? = null,
    val isNewRecord: Boolean = false,
    val flipActive: Boolean = false,
    // Final Boss (Magneto & Bomb) HUD state
    val bossActive: Boolean = false,
    val bossHealth: Int = 3,
    val bossMaxHealth: Int = 3,
    val bossDistanceMeters: Int = 60,
    val bossInStrikeRange: Boolean = false,
    val bossBombTimerSec: Float = 65f,
    val bossDefeated: Boolean = false,
    val hitFlashAlpha: Float = 0f,
    val strikeFlashAlpha: Float = 0f,
    // Approaching rogue planet state
    val planetImpactProgress: Float = 0f,
    val planetCrashed: Boolean = false,
    // Coins, upgrades & unlockable suits progression
    val totalCoins: Int = 0,
    val runCoins: Int = 0,
    val upgrades: UpgradeLevels = UpgradeLevels(),
    val selectedSuit: SpiderSuit = SpiderSuit.CLASSIC,
    val unlockedSuits: Set<SpiderSuit> = setOf(SpiderSuit.CLASSIC),
)

data class Building(
    val gx: Int,
    val gz: Int,
    val centerX: Float,
    val centerZ: Float,
    val halfW: Float,
    val halfD: Float,
    val height: Float,
    val styleIndex: Int,
    val tintR: Float,
    val tintG: Float,
    val tintB: Float,
    val hasSetback: Boolean,
    val setbackHeight: Float,
    val setbackScale: Float,
    val hasSpire: Boolean,
    val spireHeight: Float,
    val hasRooftopBox: Boolean,
    val isDamaged: Boolean = false,
    val tiltZDeg: Float = 0f,
    val tiltXDeg: Float = 0f,
    val hasFire: Boolean = false,
    val rubbleSeed: Float = 0f,
)

data class MagneticProjectile(
    val pos: Vec3 = Vec3(),
    val vel: Vec3 = Vec3(),
    var radius: Float = 2.1f,
    var age: Float = 0f,
    var maxAge: Float = 5.5f,
    var spin: Float = 0f,
)

data class AerialRing(
    val id: Long,
    val x: Float,
    val y: Float,
    val z: Float,
    val radius: Float = 4.6f,
    val isGolden: Boolean = false,
    var collected: Boolean = false,
    var collectAnim: Float = 0f,
)

data class CollectibleCoin(
    val id: Long,
    val pos: Vec3 = Vec3(),
    var collected: Boolean = false,
    var collectAnim: Float = 0f,
)

data class SparkParticle(
    val pos: Vec3 = Vec3(),
    val vel: Vec3 = Vec3(),
    var life: Float = 0f,
    var maxLife: Float = 0.5f,
    var size: Float = 0.45f,
    var r: Float = 1f,
    var g: Float = 1f,
    var b: Float = 1f,
)

data class AmbientDust(
    val pos: Vec3 = Vec3(),
    var drift: Float = 0f,
    val size: Float = 0.25f,
)

data class AnchorCandidate(
    val point: Vec3 = Vec3(),
    var side: Int = 0, // -1 left, +1 right
    var buildingHeight: Float = 0f,
    var distance: Float = 0f,
    var valid: Boolean = false,
)

enum class AudioCue {
    THWIP,
    RELEASE_PERFECT,
    RELEASE_SOFT,
    WEB_ZIP,
    RING,
    WALL_KICK,
    BOUNCE,
    BOSS_STRIKE,
    BOSS_VICTORY,
    BOMB_DETONATE,
    PROJECTILE_HIT,
    COIN,
}
