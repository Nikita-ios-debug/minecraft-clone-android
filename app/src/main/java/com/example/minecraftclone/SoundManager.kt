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

    // Volume from the settings: 0 .. 1. Multiplied with the sound own volume.
    @Volatile
    var volume = 0.8f

    // Music has its own volume, so the player can turn it down alone.
    @Volatile
    var musicVolume = 0.5f

    // Stream of the looping music track, 0 when nothing plays.
    private var musicStream = 0
    private var musicName = ""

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
        "step_snow" to R.raw.step_snow,
        "splash" to R.raw.splash,
        "craft" to R.raw.craft,
        "click" to R.raw.click,
        "ambient_day" to R.raw.ambient_day,
        "ambient_night" to R.raw.ambient_night,
        "mob_pig" to R.raw.mob_pig,
        "mob_sheep" to R.raw.mob_sheep,
        "mob_cow" to R.raw.mob_cow,
        "mob_chicken" to R.raw.mob_chicken,
        "mob_horse" to R.raw.mob_horse,
        "mob_wolf" to R.raw.mob_wolf,
        "mob_rabbit" to R.raw.mob_rabbit,
        "ambient_birds" to R.raw.ambient_birds,
        "ambient_crickets" to R.raw.ambient_crickets,
        "ambient_drip" to R.raw.ambient_drip,
        "ambient_wind" to R.raw.ambient_wind,
        "music_day" to R.raw.music_day,
        "music_night" to R.raw.music_night,
        "mob_zombie" to R.raw.mob_zombie,
        "player_hurt" to R.raw.player_hurt
    )

    fun init(context: Context) {
        if (pool != null) return
        val p = SoundPool.Builder()
            .setMaxStreams(10)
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

    private fun play(name: String, soundVolume: Float = 1f, rate: Float = 1f) {
        if (!enabled || volume <= 0f) return
        val p = pool ?: return
        val id = ids[name] ?: return
        if (id == 0) return
        try {
            val v = (soundVolume * volume).coerceIn(0f, 1f)
            p.play(id, v, v, 1, 0, rate.coerceIn(0.5f, 2f))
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

    fun playSplash() = play("splash", 0.6f, rate())
    fun playCraft() = play("craft", 0.7f, 1f)
    fun playClick() = play("click", 0.5f, 1f)

    fun playPickup() = play("click", 0.35f, 1.4f)

    // Quiet background sound: wind by day, crickets by night.
    fun playAmbient(night: Boolean) = play(if (night) "ambient_night" else "ambient_day", 0.35f, 1f)

    // A single quiet sound from the place the player stands in.
    fun playBirds() = play("ambient_birds", 0.4f, 1f)
    fun playCrickets() = play("ambient_crickets", 0.35f, 1f)
    fun playDrip() = play("ambient_drip", 0.45f, 1f)
    fun playWind() = play("ambient_wind", 0.35f, 1f)

    // Looping music: the day track and the night track. A new track replaces the old one.
    fun startMusic(night: Boolean) {
        if (!enabled || musicVolume <= 0f) {
            stopMusic()
            return
        }
        val name = if (night) "music_night" else "music_day"
        if (name == musicName && musicStream != 0) return
        stopMusic()
        val p = pool ?: return
        val id = ids[name] ?: return
        if (id == 0) return
        try {
            musicStream = p.play(id, musicVolume, musicVolume, 0, -1, 1f)
            musicName = name
        } catch (_: Exception) {
            musicStream = 0
        }
    }

    fun stopMusic() {
        val p = pool ?: return
        if (musicStream != 0) {
            try {
                p.stop(musicStream)
            } catch (_: Exception) {
            }
        }
        musicStream = 0
        musicName = ""
    }

    // The music volume slider changed while the track plays.
    fun applyMusicVolume() {
        val p = pool ?: return
        if (musicStream == 0) return
        try {
            p.setVolume(musicStream, musicVolume, musicVolume)
        } catch (_: Exception) {
        }
    }

    fun playMob(kind: MobKind) = when (kind) {
        MobKind.PIG -> play("mob_pig", 0.5f, rate())
        MobKind.SHEEP -> play("mob_sheep", 0.5f, rate())
        MobKind.COW -> play("mob_cow", 0.5f, rate())
        MobKind.CHICKEN -> play("mob_chicken", 0.4f, rate())
        MobKind.HORSE -> play("mob_horse", 0.5f, rate())
        MobKind.WOLF -> play("mob_wolf", 0.5f, rate())
        MobKind.RABBIT -> play("mob_rabbit", 0.35f, rate() * 1.15f)
        MobKind.ZOMBIE -> play("mob_zombie", 0.6f, rate())
    }

    // The player takes a hit.
    fun playHurt() = play("player_hurt", 0.8f, rate())

    private fun digName(type: BlockType): String = when (type) {
        BlockType.STONE, BlockType.BRICK, BlockType.COAL, BlockType.IRON,
        BlockType.GOLD, BlockType.DIAMOND, BlockType.SANDSTONE,
        BlockType.BEDROCK, BlockType.COBBLESTONE, BlockType.OBSIDIAN,
        BlockType.MOSS_STONE, BlockType.STONE_BRICK, BlockType.CARVED_STONE,
        BlockType.MOSSY_COBBLE, BlockType.BASALT, BlockType.ANVIL -> "dig_stone"
        BlockType.WOOD, BlockType.PLANKS, BlockType.BOOKSHELF, BlockType.TORCH -> "dig_wood"
        BlockType.SAND, BlockType.GRAVEL, BlockType.CLAY, BlockType.SNOW_BLOCK -> "dig_sand"
        BlockType.GLASS, BlockType.ICE -> "dig_glass"
        else -> "dig_grass"
    }

    private fun stepName(type: BlockType): String = when (type) {
        BlockType.STONE, BlockType.BRICK, BlockType.COAL, BlockType.IRON,
        BlockType.GOLD, BlockType.DIAMOND, BlockType.SANDSTONE,
        BlockType.BEDROCK, BlockType.GLASS, BlockType.COBBLESTONE,
        BlockType.OBSIDIAN, BlockType.MOSS_STONE, BlockType.STONE_BRICK,
        BlockType.CARVED_STONE, BlockType.MOSSY_COBBLE, BlockType.BASALT,
        BlockType.ANVIL -> "step_stone"
        BlockType.WOOD, BlockType.PLANKS, BlockType.BOOKSHELF, BlockType.TORCH -> "step_wood"
        BlockType.SAND, BlockType.GRAVEL, BlockType.CLAY -> "step_sand"
        BlockType.SNOW, BlockType.ICE, BlockType.SNOW_BLOCK -> "step_snow"
        else -> "step_grass"
    }

    fun release() {
        stopMusic()
        pool?.release()
        pool = null
        ids.clear()
    }
}
