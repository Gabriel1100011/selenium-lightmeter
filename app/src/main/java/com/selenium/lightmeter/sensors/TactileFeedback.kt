package com.selenium.lightmeter.sensors

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class ClickStyle {
    DIAL_DETENT,
    APERTURE_RING,
    MECHANICAL_SWITCH,
    SHUTTER_HOLD,
    TIMER_BEEP
}

/**
 * Provides tactile mechanical haptics and procedurally synthesized analog dial click sounds
 * via low-latency SoundPool without requiring external binary audio assets.
 */
class TactileFeedback(context: Context) {

    private val appContext = context.applicationContext

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vm?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val soundIds = mutableMapOf<ClickStyle, Int>()

    @Volatile
    var hapticsEnabled: Boolean = true

    @Volatile
    var soundEnabled: Boolean = true

    init {
        runCatching {
            val cacheDir = File(appContext.cacheDir, "selenium_sfx").apply { mkdirs() }
            soundIds[ClickStyle.DIAL_DETENT] = loadSynthWav(
                File(cacheDir, "dial_detent.wav"),
                durationMs = 14,
                freqHz = 2850.0,
                decay = 320.0,
                noiseMix = 0.35
            )
            soundIds[ClickStyle.APERTURE_RING] = loadSynthWav(
                File(cacheDir, "aperture_ring.wav"),
                durationMs = 16,
                freqHz = 1950.0,
                decay = 260.0,
                noiseMix = 0.28
            )
            soundIds[ClickStyle.MECHANICAL_SWITCH] = loadSynthWav(
                File(cacheDir, "mech_switch.wav"),
                durationMs = 24,
                freqHz = 1400.0,
                decay = 190.0,
                noiseMix = 0.45
            )
            soundIds[ClickStyle.SHUTTER_HOLD] = loadSynthWav(
                File(cacheDir, "shutter_hold.wav"),
                durationMs = 34,
                freqHz = 950.0,
                decay = 140.0,
                noiseMix = 0.5
            )
            soundIds[ClickStyle.TIMER_BEEP] = loadSynthWav(
                File(cacheDir, "timer_beep.wav"),
                durationMs = 110,
                freqHz = 1760.0,
                decay = 18.0,
                noiseMix = 0.0
            )
        }
    }

    fun trigger(style: ClickStyle) {
        if (hapticsEnabled) {
            vibrateFor(style)
        }
        if (soundEnabled) {
            val id = soundIds[style]
            if (id != null && id != 0) {
                val vol = when (style) {
                    ClickStyle.DIAL_DETENT -> 0.42f
                    ClickStyle.APERTURE_RING -> 0.48f
                    ClickStyle.MECHANICAL_SWITCH -> 0.60f
                    ClickStyle.SHUTTER_HOLD -> 0.68f
                    ClickStyle.TIMER_BEEP -> 0.72f
                }
                soundPool.play(id, vol, vol, 1, 0, 1.0f)
            }
        }
    }

    private fun vibrateFor(style: ClickStyle) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val effectId = when (style) {
                    ClickStyle.DIAL_DETENT, ClickStyle.APERTURE_RING -> VibrationEffect.EFFECT_TICK
                    ClickStyle.MECHANICAL_SWITCH, ClickStyle.SHUTTER_HOLD -> VibrationEffect.EFFECT_CLICK
                    ClickStyle.TIMER_BEEP -> VibrationEffect.EFFECT_HEAVY_CLICK
                }
                vib.vibrate(VibrationEffect.createPredefined(effectId))
            } else {
                val ms = when (style) {
                    ClickStyle.DIAL_DETENT, ClickStyle.APERTURE_RING -> 8L
                    ClickStyle.MECHANICAL_SWITCH, ClickStyle.SHUTTER_HOLD -> 18L
                    ClickStyle.TIMER_BEEP -> 35L
                }
                vib.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    private fun loadSynthWav(
        file: File,
        durationMs: Int,
        freqHz: Double,
        decay: Double,
        noiseMix: Double
    ): Int {
        val sampleRate = 22050
        val numSamples = (sampleRate * durationMs) / 1000
        val pcm = ShortArray(numSamples)
        var rng = 0x5EED1974L

        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * decay)
            val tone = sin(2.0 * PI * freqHz * t) * 0.7 + sin(2.0 * PI * (freqHz * 1.62) * t) * 0.3
            // Deterministic LCG metallic transient noise
            rng = (rng * 1664525L + 1013904223L) and 0xFFFFFFFFL
            val noise = ((rng.toDouble() / 0xFFFFFFFFL.toDouble()) * 2.0 - 1.0)
            val sample = ((tone * (1.0 - noiseMix) + noise * noiseMix) * env).coerceIn(-1.0, 1.0)
            pcm[i] = (sample * Short.MAX_VALUE * 0.85).toInt().toShort()
        }

        writeWav16Mono(file, sampleRate, pcm)
        return soundPool.load(file.absolutePath, 1)
    }

    private fun writeWav16Mono(file: File, sampleRate: Int, samples: ShortArray) {
        val dataSize = samples.size * 2
        val totalSize = 36 + dataSize
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // AudioFormat = PCM
            putShort(1) // NumChannels = Mono
            putInt(sampleRate)
            putInt(sampleRate * 2) // ByteRate
            putShort(2) // BlockAlign
            putShort(16) // BitsPerSample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }
        val body = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) body.putShort(s)

        FileOutputStream(file).use { out ->
            out.write(header.array())
            out.write(body.array())
        }
    }

    fun release() {
        soundPool.release()
    }
}
