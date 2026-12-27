package com.example.minecraftclone

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.util.Random

// Sound effects play from res/raw. The game owns the files.
object SoundManager {
    // Settings switch. A new game reads it on start.
    @Volatile
    var enabled = true

    private var pool: SoundPool? = null
    private val ids = HashMap<String, Int>()
    private val rnd = Random()

    private val files = mapOf(
        "dig_stone" to R.raw.dig_stone,
        "dig_wood" to R.raw.dig_wood,
        "dig_grass" to R.raw.dig_grass,
        "dig_sand" to R.raw.dig_sand,
        "dig_glass" to R.raw.dig_glass,
        "place" to R.raw.place,
        "jump" to R.raw.jump,
        "hit" to R.raw.hit,
        "step_stone" to R.raw.step_stone,
        "step_wood" to R.raw.step_wood,
        "step_grass" to R.raw.step_grass,
        "step_sand" to R.raw.step_sand,
        "step_snow" to R.raw.step_snow
    )

    fun init(context: Context) {
        if (pool != null) return
        val p = SoundPool.Builder()
            .setMaxStreams(8)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
        for ((name, res) in files) {
            ids[name] = try {
                p.load(context.applicationContext, res, 1)
            } catch (_: Exception) {
                0
            }
        }
        pool = p
    }

    private fun play(name: String, volume: Float = 1f, rate: Float = 1f) {
        if (!enabled) return
        val p = pool ?: return
        val id = ids[name] ?: return
        if (id == 0) return
        try {
            p.play(id, volume, volume, 1, 0, rate.coerceIn(0.5f, 2f))
        } catch (_: Exception) {
        }
    }

    // A small pitch change makes repeated sounds less boring.
    private fun rate(): Float = 0.9f + rnd.nextFloat() * 0.2f

    fun playBreak(type: BlockType) = play(digName(type), 0.9f, rate())

    // A soft knock while the player holds the break button.
    fun playHit(type: BlockType) = if (type == BlockType.GLASS) {
        play("hit", 0.4f, rate() * 1.3f)
    } else {
        play("hit", 0.45f, rate())
    }

    fun playPlace() = play("place", 0.8f, rate())
    fun playJump() = play("jump", 0.5f, rate())
    fun playStep(type: BlockType, running: Boolean) =
        play(stepName(type), if (running) 0.55f else 0.4f, rate())

    private fun digName(type: BlockType): String = when (type) {
        BlockType.STONE, BlockType.BRICK, BlockType.COAL, BlockType.IRON,
        BlockType.GOLD, BlockType.DIAMOND, BlockType.SANDSTONE,
        BlockType.BEDROCK -> "dig_stone"
        BlockType.WOOD, BlockType.PLANKS -> "dig_wood"
        BlockType.SAND -> "dig_sand"
        BlockType.GLASS -> "dig_glass"
        else -> "dig_grass"
    }

    private fun stepName(type: BlockType): String = when (type) {
        BlockType.STONE, BlockType.BRICK, BlockType.COAL, BlockType.IRON,
        BlockType.GOLD, BlockType.DIAMOND, BlockType.SANDSTONE,
        BlockType.BEDROCK, BlockType.GLASS -> "step_stone"
        BlockType.WOOD, BlockType.PLANKS -> "step_wood"
        BlockType.SAND -> "step_sand"
        BlockType.SNOW -> "step_snow"
        else -> "step_grass"
    }

    fun release() {
        pool?.release()
        pool = null
        ids.clear()
    }
}
