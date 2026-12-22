package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight zero-asset procedural sound engine synthesizing crisp web-shooter "Thwip!",
 * release whoosh, dual-web zip burst, combo-pitched ring chimes, and wall-kick thuds.
 */
class SoundEngine {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    var enabled: Boolean = true

    private val thwipPcm: ShortArray by lazy { synthesizeThwip() }
    private val releasePerfectPcm: ShortArray by lazy { synthesizePerfectRelease() }
    private val releaseSoftPcm: ShortArray by lazy { synthesizeSoftWhoosh() }
    private val webZipPcm: ShortArray by lazy { synthesizeWebZip() }
    private val wallKickPcm: ShortArray by lazy { synthesizeWallKick() }
    private val bouncePcm: ShortArray by lazy { synthesizeBounce() }
    private val bossStrikePcm: ShortArray by lazy { synthesizeBossStrike() }
    private val bossVictoryPcm: ShortArray by lazy { synthesizeBossVictory() }
    private val bombDetonatePcm: ShortArray by lazy { synthesizeBombDetonate() }
    private val projectileHitPcm: ShortArray by lazy { synthesizeProjectileHit() }
    private val coinPcm: ShortArray by lazy { synthesizeCoin() }

    fun play(cue: AudioCue, combo: Int = 1) {
        if (!enabled) return
        scope.launch {
            try {
                val pcm = when (cue) {
                    AudioCue.THWIP -> thwipPcm
                    AudioCue.RELEASE_PERFECT -> releasePerfectPcm
                    AudioCue.RELEASE_SOFT -> releaseSoftPcm
                    AudioCue.WEB_ZIP -> webZipPcm
                    AudioCue.RING -> synthesizeRingChime(combo)
                    AudioCue.WALL_KICK -> wallKickPcm
                    AudioCue.BOUNCE -> bouncePcm
                    AudioCue.BOSS_STRIKE -> bossStrikePcm
                    AudioCue.BOSS_VICTORY -> bossVictoryPcm
                    AudioCue.BOMB_DETONATE -> bombDetonatePcm
                    AudioCue.PROJECTILE_HIT -> projectileHitPcm
                    AudioCue.COIN -> coinPcm
                }
                playPcm(pcm)
            } catch (_: Exception) {
                // Ignore audio hardware edge cases safely
            }
        }
    }

    private fun playPcm(pcm: ShortArray) {
        val byteLen = pcm.size * 2
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(byteLen.coerceAtLeast(2048))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        track.write(pcm, 0, pcm.size)
        track.play()
        // Wait roughly for clip length then release cleanly
        Thread.sleep(((pcm.size * 1000L) / sampleRate) + 40L)
        track.stop()
        track.release()
    }

    private fun synthesizeThwip(): ShortArray {
        val n = (sampleRate * 0.16f).toInt()
        val out = ShortArray(n)
        val rng = Random(12)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            // Sharp snap + fast upward hiss + crisp click
            val envSnap = exp(-t * 48f)
            val envHiss = (t / 0.02f).coerceAtMost(1f) * exp(-t * 22f)
            val pitch = 210f + 980f * exp(-t * 36f)
            val tone = sin(2.0 * PI * pitch * t).toFloat() * envSnap * 0.65f
            val noise = (rng.nextFloat() * 2f - 1f) * envHiss * 0.45f
            out[i] = ((tone + noise).coerceIn(-1f, 1f) * 24000f).toInt().toShort()
        }
        return out
    }

    private fun synthesizePerfectRelease(): ShortArray {
        val n = (sampleRate * 0.28f).toInt()
        val out = ShortArray(n)
        val rng = Random(55)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val env = sin((t / 0.28f).coerceIn(0f, 1f) * PI.toFloat())
            val freq = 340f + t * 1450f
            val chime = sin(2.0 * PI * freq * t).toFloat() * 0.48f
            val harm = sin(2.0 * PI * freq * 1.5f * t).toFloat() * 0.22f
            val whoosh = (rng.nextFloat() * 2f - 1f) * 0.18f * exp(-t * 8f)
            out[i] = (((chime + harm + whoosh) * env).coerceIn(-1f, 1f) * 24000f).toInt().toShort()
        }
        return out
    }

    private fun synthesizeSoftWhoosh(): ShortArray {
        val n = (sampleRate * 0.14f).toInt()
        val out = ShortArray(n)
        val rng = Random(9)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val env = sin((t / 0.14f).coerceIn(0f, 1f) * PI.toFloat()) * 0.35f
            val noise = (rng.nextFloat() * 2f - 1f) * env
            out[i] = (noise.coerceIn(-1f, 1f) * 18000f).toInt().toShort()
        }
        return out
    }

    private fun synthesizeWebZip(): ShortArray {
        val n = (sampleRate * 0.24f).toInt()
        val out = ShortArray(n)
        val rng = Random(77)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            // Double rapid thwip + bass surge
            val env1 = exp(-t * 28f)
            val env2 = if (t > 0.045f) exp(-(t - 0.045f) * 26f) else 0f
            val freq1 = 280f + 1200f * exp(-t * 24f)
            val tone = sin(2.0 * PI * freq1 * t).toFloat() * (env1 * 0.55f + env2 * 0.45f)
            val noise = (rng.nextFloat() * 2f - 1f) * (env1 + env2) * 0.28f
            out[i] = ((tone + noise).coerceIn(-1f, 1f) * 25000f).toInt().toShort()
        }
        return out
    }

    private fun synthesizeRingChime(combo: Int): ShortArray {
        val n = (sampleRate * 0.32f).toInt()
        val out = ShortArray(n)
        val semitones = (combo - 1).coerceIn(0, 10)
        val baseFreq = 523.25f * 2f.pow(semitones / 12f)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 9.5f)
            val v = sin(2.0 * PI * baseFreq * t).toFloat() * 0.52f +
                sin(2.0 * PI * baseFreq * 1.5f * t).toFloat() * 0.26f +
                sin(2.0 * PI * baseFreq * 2f * t).toFloat() * 0.14f
            out[i] = ((v * env).coerceIn(-1f, 1f) * 23000f).toInt().toShort()
        }
        return out
    }

    private fun synthesizeWallKick(): ShortArray {
        val n = (sampleRate * 0.11f).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 34f)
            val freq = 140f * exp(-t * 14f) + 60f
            val v = sin(2.0 * PI * freq * t).toFloat() * env * 0.72f
            out[i] = (v.coerceIn(-1f, 1f) * 22000f).toInt().toShort()
        }
        return out
    }

    private fun synthesizeBounce(): ShortArray {
        val n = (sampleRate * 0.18f).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 18f)
            val freq = 110f + t * 540f
            val v = sin(2.0 * PI * freq * t).toFloat() * env * 0.65f
            out[i] = (v.coerceIn(-1f, 1f) * 22000f).toInt().toShort()
        }
        return out
    }

    private fun synthesizeBossStrike(): ShortArray {
        val n = (sampleRate * 0.36f).toInt()
        val out = ShortArray(n)
        val rng = Random(202)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 8.5f)
            val sub = sin(2.0 * PI * (120f * exp(-t * 10f) + 45f) * t).toFloat() * 0.68f
            val clang = sin(2.0 * PI * 680f * t).toFloat() * exp(-t * 18f) * 0.34f
            val noise = (rng.nextFloat() * 2f - 1f) * exp(-t * 15f) * 0.40f
            out[i] = (((sub + clang + noise) * env).coerceIn(-1f, 1f) * 28000f).toInt().toShort()
        }
        return out
    }

    private fun synthesizeBossVictory(): ShortArray {
        val n = (sampleRate * 0.65f).toInt()
        val out = ShortArray(n)
        val notes = floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val idx = (t / 0.14f).toInt().coerceIn(0, notes.lastIndex)
            val localT = t - idx * 0.14f
            val env = exp(-localT * 5.2f)
            val f = notes[idx]
            val v = sin(2.0 * PI * f * t).toFloat() * 0.48f +
                sin(2.0 * PI * f * 1.5f * t).toFloat() * 0.20f
            out[i] = ((v * env).coerceIn(-1f, 1f) * 25000f).toInt().toShort()
        }
        return out
    }

    private fun synthesizeBombDetonate(): ShortArray {
        val n = (sampleRate * 0.72f).toInt()
        val out = ShortArray(n)
        val rng = Random(909)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 4.2f)
            val rumble = sin(2.0 * PI * (68f * exp(-t * 3.5f) + 28f) * t).toFloat() * 0.72f
            val blast = (rng.nextFloat() * 2f - 1f) * exp(-t * 5.5f) * 0.55f
            out[i] = (((rumble + blast) * env).coerceIn(-1f, 1f) * 30000f).toInt().toShort()
        }
        return out
    }

    private fun synthesizeProjectileHit(): ShortArray {
        val n = (sampleRate * 0.22f).toInt()
        val out = ShortArray(n)
        val rng = Random(303)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 14f)
            val buzz = sin(2.0 * PI * (180f - t * 240f) * t).toFloat() * 0.55f
            val crack = (rng.nextFloat() * 2f - 1f) * 0.35f
            out[i] = (((buzz + crack) * env).coerceIn(-1f, 1f) * 25000f).toInt().toShort()
        }
        return out
    }

    private fun synthesizeCoin(): ShortArray {
        val n = (sampleRate * 0.14f).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val f = if (t < 0.055f) 987.77f else 1318.51f // crisp classic B5 -> E6 chime!
            val env = exp(-t * 16f)
            val v = sin(2.0 * PI * f * t).toFloat() * 0.55f +
                sin(2.0 * PI * f * 2f * t).toFloat() * 0.18f
            out[i] = ((v * env).coerceIn(-1f, 1f) * 21000f).toInt().toShort()
        }
        return out
    }
}
