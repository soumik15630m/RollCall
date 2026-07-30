package com.rollcall.app.ui.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlinx.coroutines.*
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

class FocusAmbiencePlayer(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var track: AudioTrack? = null
    private var job: Job? = null
    private var currentMode: String = "none"

    fun play(mode: String) {
        if (mode == "none") {
            stop()
            return
        }
        if (currentMode == mode && job?.isActive == true) return
        stop()
        currentMode = mode

        val sampleRate = 44100
        val channelConfig = AudioFormat.CHANNEL_OUT_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minBufferSize = AudioTrack.getMinBufferSize(sampleRate, channelConfig, encoding).coerceAtLeast(2048)

        track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(encoding)
                    .setChannelMask(channelConfig)
                    .build()
            )
            .setBufferSizeInBytes(minBufferSize * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        val localTrack = track ?: return
        localTrack.setVolume(0.12f)
        localTrack.play()

        job = scope.launch {
            val rng = Random(mode.hashCode())
            val buffer = ShortArray(minBufferSize / 2)
            var phase = 0.0
            var drift = 0.0

            while (isActive) {
                for (i in buffer.indices) {
                    val sample = when (mode) {
                        "rain" -> {
                            val burst = if (rng.nextFloat() > 0.86f) rng.nextDouble(-1.0, 1.0) * 0.45 else rng.nextDouble(-0.2, 0.2)
                            (burst * 0.15).coerceIn(-0.18, 0.18)
                        }
                        "wind" -> {
                            drift = drift * 0.993 + rng.nextDouble(-1.0, 1.0) * 0.02
                            (drift * 0.12).coerceIn(-0.16, 0.16)
                        }
                        "sanctuary" -> {
                            val s1 = sin(phase)
                            val s2 = sin(phase * 1.5 + PI / 3)
                            val s3 = sin(phase * 2.0 + PI / 2)
                            val mod = (sin(phase * 0.005) * 0.35 + 0.65)
                            (s1 * 0.08 + s2 * 0.05 + s3 * 0.03) * mod
                        }
                        else -> 0.0
                    }

                    if (mode == "sanctuary") {
                        phase += 2 * PI * 220 / sampleRate
                    } else {
                        phase += 2 * PI * 55 / sampleRate
                    }

                    buffer[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE * 0.25).toInt().toShort()
                }

                runCatching {
                    localTrack.write(buffer, 0, buffer.size)
                }.onFailure {
                    return@launch
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        currentMode = "none"
        runCatching {
            track?.pause()
            track?.flush()
            track?.release()
        }
        track = null
    }
}
