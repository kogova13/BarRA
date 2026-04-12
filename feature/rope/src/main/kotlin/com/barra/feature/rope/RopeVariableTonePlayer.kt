package com.barra.feature.rope

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Continuous PCM sine via [AudioTrack]; [targetHz] and [targetVolume] are read each buffer (variable tone).
 */
internal class RopeVariableTonePlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var track: AudioTrack? = null
    private var writeJob: Job? = null

    @Volatile
    var targetHz: Double = 660.0

    @Volatile
    var targetVolume: Float = 0f

    fun start() {
        if (track != null) return
        val sampleRate = 44100
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(sampleRate / 5)
        val attr = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val fmt = AudioFormat.Builder()
            .setSampleRate(sampleRate)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val t = AudioTrack.Builder()
            .setAudioAttributes(attr)
            .setAudioFormat(fmt)
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        track = t
        t.play()
        writeJob = scope.launch {
            val buf = ShortArray(512)
            var phase = 0.0
            while (isActive) {
                val hz = targetHz.coerceIn(120.0, 4000.0)
                val vol = targetVolume.coerceIn(0f, 1f)
                for (i in buf.indices) {
                    phase += 2.0 * PI * hz / sampleRate
                    if (phase > 2 * PI) phase -= 2 * PI
                    val s = if (vol < 1e-4f) 0.0 else sin(phase) * vol
                    buf[i] = (s * Short.MAX_VALUE).toInt().toShort()
                }
                t.write(buf, 0, buf.size, AudioTrack.WRITE_BLOCKING)
            }
        }
    }

    fun stopAndRelease() {
        writeJob?.cancel()
        writeJob = null
        track?.stop()
        track?.release()
        track = null
        scope.cancel()
    }
}
