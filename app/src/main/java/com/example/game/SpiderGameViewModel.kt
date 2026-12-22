package com.example.game

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Coordinates the OpenGL physics engine, audio synthesizer, haptics, local high-score persistence,
 * and throttled HUD snapshots for Jetpack Compose overlays.
 */
enum class ShopTab {
    UPGRADES,
    SUITS,
}

class SpiderGameViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("spider_swing_prefs", Context.MODE_PRIVATE)
    private val soundEngine = SoundEngine()
    private val cityGenerator = CityGenerator()

    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            app.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Exception) {
        null
    }

    val engine: SwingPhysicsEngine = SwingPhysicsEngine(
        cityGenerator = cityGenerator,
        onAudioCue = { cue, combo ->
            soundEngine.play(cue, combo)
        },
        onHaptic = { level ->
            performHaptic(level)
        },
    )

    private val _hudState = MutableStateFlow(HudSnapshot())
    val hudState: StateFlow<HudSnapshot> = _hudState.asStateFlow()

    private val _shopOpen = MutableStateFlow(false)
    val shopOpen: StateFlow<Boolean> = _shopOpen.asStateFlow()

    private val _shopTab = MutableStateFlow(ShopTab.UPGRADES)
    val shopTab: StateFlow<ShopTab> = _shopTab.asStateFlow()

    private var soundEnabled: Boolean = prefs.getBoolean(KEY_SOUND, true)

    init {
        val savedBest = prefs.getInt(KEY_BEST_SCORE, 0)
        val savedCoins = prefs.getInt(KEY_TOTAL_COINS, 0)
        val savedUpgrades = UpgradeLevels(
            webBoost = prefs.getInt(KEY_UPG_WEB, 1),
            zipSpeed = prefs.getInt(KEY_UPG_ZIP, 1),
            coinMagnet = prefs.getInt(KEY_UPG_MAGNET, 1),
            timeShield = prefs.getInt(KEY_UPG_TIME, 1),
        )
        val savedUnlockedRaw = prefs.getStringSet(KEY_UNLOCKED_SUITS, setOf(SpiderSuit.CLASSIC.name))
            ?: setOf(SpiderSuit.CLASSIC.name)
        val savedUnlocked = savedUnlockedRaw
            .mapNotNull { name -> SpiderSuit.entries.firstOrNull { it.name == name } }
            .toMutableSet()
            .apply { add(SpiderSuit.CLASSIC) }
        val savedSuitName = prefs.getString(KEY_SELECTED_SUIT, SpiderSuit.CLASSIC.name) ?: SpiderSuit.CLASSIC.name
        val savedSuit = SpiderSuit.entries.firstOrNull { it.name == savedSuitName && it in savedUnlocked }
            ?: SpiderSuit.CLASSIC
        val savedSkyName = prefs.getString(KEY_SKY_THEME, SkyTheme.RUINED.name) ?: SkyTheme.RUINED.name
        val savedSky = SkyTheme.entries.firstOrNull { it.name == savedSkyName } ?: SkyTheme.RUINED

        engine.bestScore = savedBest
        engine.totalCoins = savedCoins
        engine.upgrades = savedUpgrades
        engine.unlockedSuits = savedUnlocked
        engine.selectedSuit = savedSuit
        engine.skyTheme = savedSky
        soundEngine.enabled = soundEnabled
        pushSnapshot()
    }

    fun onEngineSnapshot(snapshot: HudSnapshot) {
        val synced = snapshot.copy(soundEnabled = soundEnabled)
        // Persist new high score and coins cleanly
        val editor = prefs.edit()
        var dirty = false
        if (synced.bestScore > prefs.getInt(KEY_BEST_SCORE, 0)) {
            editor.putInt(KEY_BEST_SCORE, synced.bestScore)
            dirty = true
        }
        if (synced.totalCoins != prefs.getInt(KEY_TOTAL_COINS, 0)) {
            editor.putInt(KEY_TOTAL_COINS, synced.totalCoins)
            dirty = true
        }
        if (dirty) editor.apply()
        _hudState.value = synced
    }

    fun openShop(tab: ShopTab = ShopTab.UPGRADES) {
        _shopTab.value = tab
        _shopOpen.value = true
    }

    fun selectShopTab(tab: ShopTab) {
        _shopTab.value = tab
    }

    fun closeShop() {
        _shopOpen.value = false
    }

    fun selectOrBuySuit(suit: SpiderSuit) {
        if (suit in engine.unlockedSuits) {
            if (engine.selectedSuit == suit) return
            engine.selectedSuit = suit
            prefs.edit().putString(KEY_SELECTED_SUIT, suit.name).apply()
            soundEngine.play(AudioCue.THWIP, 1)
            performHaptic(0)
            pushSnapshot()
            return
        }

        if (engine.totalCoins < suit.cost) return
        engine.totalCoins -= suit.cost
        val newUnlocked = engine.unlockedSuits + suit
        engine.unlockedSuits = newUnlocked
        engine.selectedSuit = suit

        prefs.edit()
            .putInt(KEY_TOTAL_COINS, engine.totalCoins)
            .putStringSet(KEY_UNLOCKED_SUITS, newUnlocked.map { it.name }.toSet())
            .putString(KEY_SELECTED_SUIT, suit.name)
            .apply()

        soundEngine.play(AudioCue.RING, 4)
        performHaptic(1)
        pushSnapshot()
    }

    fun purchaseUpgrade(type: UpgradeType) {
        val currentLevel = engine.upgrades.levelOf(type)
        if (currentLevel >= type.maxLevel) return
        val cost = type.costForNextLevel(currentLevel)
        if (engine.totalCoins < cost) return

        engine.totalCoins -= cost
        val updated = engine.upgrades.withLevel(type, currentLevel + 1)
        engine.upgrades = updated

        prefs.edit()
            .putInt(KEY_TOTAL_COINS, engine.totalCoins)
            .putInt(KEY_UPG_WEB, updated.webBoost)
            .putInt(KEY_UPG_ZIP, updated.zipSpeed)
            .putInt(KEY_UPG_MAGNET, updated.coinMagnet)
            .putInt(KEY_UPG_TIME, updated.timeShield)
            .apply()

        soundEngine.play(AudioCue.RING, currentLevel + 2)
        performHaptic(1)
        pushSnapshot()
    }

    fun startGame(mode: GameMode) {
        _shopOpen.value = false
        engine.resetRun(mode, GamePhase.PLAYING)
        pushSnapshot()
    }

    fun togglePause() {
        when (engine.phase) {
            GamePhase.PLAYING -> {
                engine.inputSwingHeld = false
                engine.inputSteerX = 0f
                engine.phase = GamePhase.PAUSED
            }
            GamePhase.PAUSED -> {
                engine.phase = GamePhase.PLAYING
            }
            else -> Unit
        }
        pushSnapshot()
    }

    fun returnToMenu() {
        engine.resetRun(engine.mode, GamePhase.MENU)
        pushSnapshot()
    }

    fun setSkyTheme(theme: SkyTheme) {
        engine.skyTheme = theme
        prefs.edit().putString(KEY_SKY_THEME, theme.name).apply()
        pushSnapshot()
    }

    fun toggleSound() {
        soundEnabled = !soundEnabled
        soundEngine.enabled = soundEnabled
        prefs.edit().putBoolean(KEY_SOUND, soundEnabled).apply()
        pushSnapshot()
    }

    fun setSwingHeld(held: Boolean) {
        engine.inputSwingHeld = held
    }

    fun setSteerX(steer: Float) {
        engine.inputSteerX = steer.coerceIn(-1f, 1f)
    }

    fun requestWebZip() {
        engine.inputZipRequested = true
    }

    fun onHostPause() {
        engine.inputSwingHeld = false
        engine.inputSteerX = 0f
        if (engine.phase == GamePhase.PLAYING) {
            engine.phase = GamePhase.PAUSED
            pushSnapshot()
        }
    }

    private fun pushSnapshot() {
        _hudState.value = engine.buildSnapshot(soundEnabled)
    }

    private fun performHaptic(level: Int) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            val ms = when (level) {
                0 -> 20L
                1 -> 38L
                else -> 58L
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val amp = when (level) {
                    0 -> 95
                    1 -> 180
                    else -> 255
                }
                v.vibrate(VibrationEffect.createOneShot(ms, amp))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(ms)
            }
        } catch (_: Exception) {
            // Safe ignore if emulator lacks vibration service
        }
    }

    companion object {
        private const val KEY_BEST_SCORE = "best_score"
        private const val KEY_SKY_THEME = "sky_theme"
        private const val KEY_SOUND = "sound_enabled"
        private const val KEY_TOTAL_COINS = "total_coins"
        private const val KEY_UPG_WEB = "upg_web_boost"
        private const val KEY_UPG_ZIP = "upg_zip_speed"
        private const val KEY_UPG_MAGNET = "upg_coin_magnet"
        private const val KEY_UPG_TIME = "upg_time_shield"
        private const val KEY_SELECTED_SUIT = "selected_suit"
        private const val KEY_UNLOCKED_SUITS = "unlocked_suits"
    }
}
