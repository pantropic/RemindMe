/*
 * Remind Me! – set alarms and notes for specific future dates.
 * Copyright (C) 2026 pantropic
 * Fork of RemindMe by VishnuSanal (GPL-3.0).
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published
 * by the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

package com.ak.remindme.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.ak.remindme.core.model.AlarmSoundId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.exp
import kotlin.math.sin

object AlarmAudioPlayer {
    private const val SAMPLE_RATE = 22_050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playJob: Job? = null
    private var currentVibrator: Vibrator? = null

    fun preview(sound: AlarmSoundId) {
        if (sound == AlarmSoundId.SILENT) return
        scope.launch {
            playSingleBurst(sound)
        }
    }

    fun start(context: Context, sound: AlarmSoundId, vibrate: Boolean) {
        stop()
        if (sound != AlarmSoundId.SILENT) {
            playJob = scope.launch {
                while (isActive) {
                    playSingleBurst(sound)
                    delay(1_400L)
                }
            }
        }
        if (vibrate) {
            val vibrator = resolveVibrator(context)
            currentVibrator = vibrator
            if (vibrator?.hasVibrator() == true) {
                val pattern = longArrayOf(0, 800, 600)
                val effect = VibrationEffect.createWaveform(pattern, 0)
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        vibrator.vibrate(
                            effect,
                            VibrationAttributes.Builder()
                                .setUsage(VibrationAttributes.USAGE_ALARM)
                                .build(),
                        )
                    } else {
                        vibrator.vibrate(effect)
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    fun stop() {
        playJob?.cancel()
        playJob = null
        try {
            currentVibrator?.cancel()
        } catch (_: Exception) {
        }
        currentVibrator = null
    }

    private fun resolveVibrator(context: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    private suspend fun playSingleBurst(sound: AlarmSoundId) {
        val pcm = synthesizeBurst(sound)
        val byteLen = pcm.size * 2
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(maxOf(byteLen, AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)))
                .build()
        } catch (_: Exception) {
            return
        }
        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            delay((pcm.size * 1000L) / SAMPLE_RATE + 50L)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        } finally {
            try {
                track.stop()
                track.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun synthesizeBurst(sound: AlarmSoundId): ShortArray {
        val durationSec = when (sound) {
            AlarmSoundId.DEFAULT -> 0.60
            AlarmSoundId.CHIME -> 1.15
            AlarmSoundId.CLASSIC -> 0.62
            AlarmSoundId.SILENT -> 0.05
        }
        val totalSamples = (SAMPLE_RATE * durationSec).toInt()
        val out = ShortArray(totalSamples)

        fun addTone(freq: Double, startSec: Double, durSec: Double, gain: Double, wave: String) {
            val startIdx = (startSec * SAMPLE_RATE).toInt()
            val endIdx = minOf(totalSamples, ((startSec + durSec) * SAMPLE_RATE).toInt())
            for (i in startIdx until endIdx) {
                val t = (i - startIdx).toDouble() / SAMPLE_RATE
                val phase = 2.0 * PI * freq * t
                val raw = when (wave) {
                    "triangle" -> (2.0 / PI) * asin(sin(phase))
                    "square" -> if (sin(phase) >= 0.0) 1.0 else -1.0
                    else -> sin(phase)
                }
                val env = (if (t < 0.02) t / 0.02 else 1.0) * exp(-t * (4.0 / durSec))
                val sample = out[i] + (raw * env * gain * Short.MAX_VALUE).toInt()
                out[i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }

        when (sound) {
            AlarmSoundId.DEFAULT -> {
                addTone(880.0, 0.0, 0.35, 0.35, "sine")
                addTone(1174.66, 0.2, 0.35, 0.35, "sine")
            }
            AlarmSoundId.CHIME -> {
                listOf(523.25, 659.25, 783.99, 1046.5).forEachIndexed { idx, freq ->
                    addTone(freq, idx * 0.14, 0.65, 0.30, "triangle")
                }
            }
            AlarmSoundId.CLASSIC -> {
                repeat(4) { i ->
                    addTone(1000.0, i * 0.16, 0.10, 0.20, "square")
                }
            }
            AlarmSoundId.SILENT -> Unit
        }
        return out
    }
}
