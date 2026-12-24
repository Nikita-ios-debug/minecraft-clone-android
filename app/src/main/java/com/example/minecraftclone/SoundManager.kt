package com.example.minecraftclone

import android.media.AudioFormat
import android.media.AudioTrack

object SoundManager {
    private val sampleRate = 44100

    enum class SoundType { THUD, POP, STEP }

    fun play(freq: Float, duration: Float = 0.1f, type: SoundType = SoundType.THUD) {
        Thread {
            val frameCount = (sampleRate * duration).toInt().coerceAtLeast(1)
            val samples = ShortArray(frameCount)
            val rnd = java.util.Random()
            for (i in 0 until frameCount) {
                val t = i.toFloat() / sampleRate
                val env = Math.exp((-t * (if (type == SoundType.POP) 20 else 10)).toDouble()).toFloat()
                val s = when (type) {
                    SoundType.THUD -> Math.sin(2.0 * Math.PI * freq * t).toFloat() * env * 0.5f
                    SoundType.POP -> (Math.sin(2.0 * Math.PI * freq * t) +
                            Math.sin(2.0 * Math.PI * freq * 2 * t) * 0.5).toFloat() * env * 0.3f
                    SoundType.STEP -> (rnd.nextFloat() * 2f - 1f) * env * 0.3f
                }
                samples[i] = (s * 32767f).toInt().coerceIn(-32768, 32767).toShort()
            }
            try {
                val track = AudioTrack.Builder()
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(frameCount * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep((duration * 1000).toLong() + 50)
                track.release()
            } catch (_: Exception) { }
        }.start()
    }

    fun playBreak(type: BlockType) {
        val f = when (type) {
            BlockType.STONE, BlockType.BRICK -> 80f
            BlockType.WOOD -> 120f
            BlockType.GLASS -> 800f
            else -> 100f
        }
        play(f, 0.12f, if (type == BlockType.GLASS) SoundType.POP else SoundType.THUD)
    }

    fun playPlace() = play(150f, 0.08f, SoundType.POP)
    fun playStep() = play(70f, 0.06f, SoundType.STEP)
    fun playJump() = play(200f, 0.1f, SoundType.POP)
}
