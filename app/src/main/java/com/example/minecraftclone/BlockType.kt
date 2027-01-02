package com.example.minecraftclone

import android.graphics.Color

enum class BlockType(val id: Int, private val nameRu: String) {
    AIR(0, "Воздух"),
    GRASS(1, "Трава"),
    DIRT(2, "Земля"),
    STONE(3, "Камень"),
    WOOD(4, "Дерево"),
    LEAVES(5, "Листва"),
    SAND(6, "Песок"),
    WATER(7, "Вода"),
    GLASS(8, "Стекло"),
    BRICK(9, "Кирпич"),
    SNOW(10, "Снег"),
    COAL(11, "Уголь"),
    IRON(12, "Железо"),
    GOLD(13, "Золото"),
    DIAMOND(14, "Алмаз"),
    SANDSTONE(15, "Песчаник"),
    TALL_GRASS(16, "Трава высокая"),
    BEDROCK(17, "Коренная порода"),
    PLANKS(18, "Доски"),
    COBBLESTONE(19, "Булыжник"),
    FLOWER(20, "Цветок"),
    CACTUS(21, "Кактус"),
    GRAVEL(22, "Гравий"),
    CLAY(23, "Глина"),
    ICE(24, "Лёд"),
    OBSIDIAN(25, "Обсидиан"),
    MOSS_STONE(26, "Мшистый камень"),
    STONE_BRICK(27, "Каменный кирпич"),
    CARVED_STONE(28, "Резной камень"),
    WOOL_WHITE(29, "Белая шерсть"),
    WOOL_RED(30, "Красная шерсть"),
    WOOL_BLUE(31, "Синяя шерсть"),
    WOOL_YELLOW(32, "Жёлтая шерсть"),
    WOOL_BLACK(33, "Чёрная шерсть"),
    HAY(34, "Сноп сена"),
    BOOKSHELF(35, "Книжная полка"),
    SNOW_BLOCK(36, "Снежный блок"),
    DIRT_PATH(37, "Дёрн"),
    MOSSY_COBBLE(38, "Мшистый булыжник"),
    BASALT(39, "Вулканический камень"),
    ANVIL(40, "Наковальня"),
    TORCH(41, "Факел"),
    FURNACE(42, "Печь");

    val displayName: String get() = T.t(nameRu)

    val isSolid: Boolean
        get() = this != AIR && this != WATER && this != TALL_GRASS && this != FLOWER &&
                this != TORCH

    // Seconds to break the block by hand. The player holds the break button.
    val breakTime: Float
        get() = when (this) {
            TALL_GRASS, FLOWER, TORCH -> 0.08f
            LEAVES, SNOW, GLASS, PLANKS -> 0.2f
            GRASS, DIRT, SAND, CACTUS, CLAY -> 0.35f
            GRAVEL -> 0.4f
            ICE -> 0.5f
            WOOD -> 0.7f
            STONE, BRICK, SANDSTONE, COBBLESTONE, MOSS_STONE -> 1.0f
            STONE_BRICK, CARVED_STONE, MOSSY_COBBLE -> 1.0f
            WOOL_WHITE, WOOL_RED, WOOL_BLUE, WOOL_YELLOW, WOOL_BLACK -> 0.3f
            HAY, BOOKSHELF, DIRT_PATH -> 0.3f
            SNOW_BLOCK -> 0.25f
            BASALT -> 1.2f
            FURNACE -> 1.2f
            ANVIL -> 1.5f
            COAL, IRON, GOLD, DIAMOND -> 1.4f
            OBSIDIAN -> 3.0f
            AIR, WATER, BEDROCK -> 1e9f
        }

    val isTransparent: Boolean
        get() = this == AIR || this == WATER || this == GLASS ||
                this == LEAVES || this == TALL_GRASS || this == FLOWER || this == TORCH

    // PBR material: roughness 0 is a mirror, 1 is fully dull.
    val roughness: Float
        get() = when (this) {
            WATER -> 0.05f
            ICE -> 0.08f
            GLASS -> 0.12f
            OBSIDIAN -> 0.2f
            DIAMOND, GOLD -> 0.32f
            ANVIL -> 0.4f
            IRON -> 0.45f
            COAL -> 0.72f
            SAND, SANDSTONE, SNOW, SNOW_BLOCK -> 0.9f
            WOOL_WHITE, WOOL_RED, WOOL_BLUE, WOOL_YELLOW, WOOL_BLACK -> 0.95f
            LEAVES, TALL_GRASS, FLOWER, HAY -> 0.86f
            else -> 0.8f
        }

    // PBR material: 0 is a plain insulator, 1 is a bare metal.
    val metalness: Float
        get() = when (this) {
            ANVIL -> 0.6f
            GOLD -> 0.5f
            IRON -> 0.35f
            DIAMOND -> 0.2f
            else -> 0f
        }

    // Bright parts that glow on their own and feed the bloom pass.
    val emissive: Float
        get() = when (this) {
            TORCH -> 1f
            FURNACE -> 0.25f
            DIAMOND -> 0.15f
            else -> 0f
        }

    fun baseColor(): Int = when (this) {
        AIR -> Color.TRANSPARENT
        GRASS -> Color.rgb(76, 175, 80)
        DIRT -> Color.rgb(121, 85, 56)
        STONE -> Color.rgb(130, 130, 135)
        WOOD -> Color.rgb(109, 76, 45)
        LEAVES -> Color.rgb(56, 142, 60)
        SAND -> Color.rgb(238, 224, 170)
        WATER -> Color.argb(200, 64, 140, 235)
        GLASS -> Color.argb(90, 200, 235, 255)
        BRICK -> Color.rgb(178, 76, 62)
        SNOW -> Color.rgb(245, 250, 255)
        COAL -> Color.rgb(40, 40, 40)
        IRON -> Color.rgb(210, 175, 150)
        GOLD -> Color.rgb(250, 210, 70)
        DIAMOND -> Color.rgb(90, 230, 240)
        SANDSTONE -> Color.rgb(220, 205, 150)
        TALL_GRASS -> Color.rgb(90, 190, 70)
        BEDROCK -> Color.rgb(35, 35, 40)
        PLANKS -> Color.rgb(186, 146, 96)
        COBBLESTONE -> Color.rgb(128, 128, 132)
        FLOWER -> Color.rgb(222, 60, 70)
        CACTUS -> Color.rgb(58, 150, 62)
        GRAVEL -> Color.rgb(132, 126, 122)
        CLAY -> Color.rgb(160, 166, 179)
        ICE -> Color.rgb(170, 215, 245)
        OBSIDIAN -> Color.rgb(28, 22, 40)
        MOSS_STONE -> Color.rgb(104, 124, 90)
        STONE_BRICK -> Color.rgb(132, 132, 138)
        CARVED_STONE -> Color.rgb(126, 126, 132)
        WOOL_WHITE -> Color.rgb(238, 238, 232)
        WOOL_RED -> Color.rgb(176, 50, 46)
        WOOL_BLUE -> Color.rgb(52, 78, 168)
        WOOL_YELLOW -> Color.rgb(226, 196, 62)
        WOOL_BLACK -> Color.rgb(40, 40, 44)
        HAY -> Color.rgb(206, 172, 66)
        BOOKSHELF -> Color.rgb(166, 126, 74)
        SNOW_BLOCK -> Color.rgb(248, 250, 255)
        DIRT_PATH -> Color.rgb(156, 128, 88)
        MOSSY_COBBLE -> Color.rgb(112, 128, 96)
        BASALT -> Color.rgb(62, 58, 62)
        ANVIL -> Color.rgb(88, 88, 94)
        TORCH -> Color.rgb(238, 150, 40)
        FURNACE -> Color.rgb(118, 118, 124)
    }

    // Fallback picture, used only when the PNG file in assets is missing.
    fun generateTextureBytes(): ByteArray {
        val size = TexturePack.SIZE
        val pixels = IntArray(size * size)
        val base = baseColor()
        val r0 = Color.red(base)
        val g0 = Color.green(base)
        val b0 = Color.blue(base)
        val a0 = Color.alpha(base)
        val rnd = java.util.Random(id.toLong() * 987654321L)

        for (y in 0 until size) {
            for (x in 0 until size) {
                val n1 = (rnd.nextFloat() - 0.5f) * 0.28f
                val n2 = (Math.sin(x * 0.4 + y * 0.3) * 0.08).toFloat()
                val n = n1 + n2
                val r = (r0 * (1f + n)).toInt().coerceIn(0, 255)
                val g = (g0 * (1f + n)).toInt().coerceIn(0, 255)
                val b = (b0 * (1f + n)).toInt().coerceIn(0, 255)
                pixels[y * size + x] = Color.argb(a0, r, g, b)
            }
        }

        when (this) {
            GRASS -> {
                for (y in 0 until size) for (x in 0 until size) {
                    if (y > size * 0.65f) {
                        val c = Color.rgb(121, 85, 56)
                        val n = (rnd.nextFloat() - 0.5f) * 0.3f
                        pixels[y * size + x] = Color.argb(255,
                            (Color.red(c) * (1 + n)).toInt().coerceIn(0, 255),
                            (Color.green(c) * (1 + n)).toInt().coerceIn(0, 255),
                            (Color.blue(c) * (1 + n)).toInt().coerceIn(0, 255))
                    } else if (y > size * 0.55f) {
                        if (rnd.nextFloat() > 0.5f) pixels[y * size + x] = Color.rgb(60, 140, 60)
                    } else {
                        if (rnd.nextFloat() > 0.85f) pixels[y * size + x] = Color.rgb(110, 200, 90)
                        else if (rnd.nextFloat() > 0.9f) pixels[y * size + x] = Color.rgb(40, 100, 40)
                    }
                }
            }
            DIRT -> {
                for (i in 0 until 200) {
                    val x = rnd.nextInt(size); val y = rnd.nextInt(size)
                    pixels[y * size + x] = if (rnd.nextBoolean()) Color.rgb(80, 55, 35) else Color.rgb(150, 110, 75)
                }
            }
            STONE -> {
                for (i in 0 until 5) {
                    var x = rnd.nextInt(size); var y = rnd.nextInt(size)
                    for (s in 0 until 15) {
                        if (x in 0 until size && y in 0 until size) pixels[y * size + x] = Color.rgb(90, 90, 95)
                        x += rnd.nextInt(3) - 1; y += rnd.nextInt(3) - 1
                    }
                }
                for (i in 0 until 100) {
                    val x = rnd.nextInt(size); val y = rnd.nextInt(size)
                    pixels[y * size + x] = Color.rgb(170, 170, 175)
                }
            }
            WOOD -> {
                for (y in 0 until size) for (x in 0 until size) {
                    if (x % 8 == 2 || x % 8 == 6) pixels[y * size + x] = Color.rgb(60, 40, 20)
                    else if (x % 8 == 0) pixels[y * size + x] = Color.rgb(140, 100, 65)
                }
                for (i in 0 until 3) {
                    val cx = rnd.nextInt(size); val cy = rnd.nextInt(size)
                    for (dx in -2..2) for (dy in -2..2) {
                        val px = cx + dx; val py = cy + dy
                        if (px in 0 until size && py in 0 until size && dx * dx + dy * dy <= 4)
                            pixels[py * size + px] = Color.rgb(50, 30, 15)
                    }
                }
            }
            LEAVES -> {
                for (i in 0 until 400) {
                    val x = rnd.nextInt(size); val y = rnd.nextInt(size)
                    pixels[y * size + x] = when (rnd.nextInt(4)) {
                        0 -> Color.rgb(30, 90, 30)
                        1 -> Color.rgb(80, 160, 70)
                        2 -> Color.rgb(40, 110, 40)
                        else -> Color.rgb(100, 180, 80)
                    }
                }
                for (i in 0 until 50) {
                    val x = rnd.nextInt(size); val y = rnd.nextInt(size)
                    pixels[y * size + x] = Color.argb(0, 0, 0, 0)
                }
            }
            SAND -> {
                for (i in 0 until 600) {
                    val x = rnd.nextInt(size); val y = rnd.nextInt(size)
                    pixels[y * size + x] = if (rnd.nextBoolean()) Color.rgb(255, 240, 190) else Color.rgb(210, 195, 145)
                }
            }
            WATER -> {
                for (y in 0 until size) for (x in 0 until size) {
                    val wave = Math.sin(x * 0.3 + y * 0.5) * 0.15f + Math.cos(x * 0.2 - y * 0.4) * 0.1f
                    pixels[y * size + x] = Color.argb(200,
                        (64 + 100 * wave).toInt().coerceIn(0, 255),
                        (140 + 100 * wave).toInt().coerceIn(0, 255),
                        (235 + 50 * wave).toInt().coerceIn(0, 255))
                }
                for (i in 0 until 30) {
                    val x = rnd.nextInt(size); val y = rnd.nextInt(size)
                    pixels[y * size + x] = Color.argb(255, 200, 230, 255)
                }
            }
            GLASS -> {
                for (y in 0 until size) for (x in 0 until size) {
                    pixels[y * size + x] = when {
                        x == 0 || y == 0 || x == size - 1 || y == size - 1 -> Color.argb(255, 150, 220, 240)
                        (x + y) % 16 == 0 -> Color.argb(120, 220, 245, 255)
                        else -> Color.argb(60, 180, 230, 255)
                    }
                }
            }
            BRICK -> {
                for (y in 0 until size) for (x in 0 until size) {
                    if (y % 16 == 0) pixels[y * size + x] = Color.rgb(90, 40, 30)
                    else if ((x + (y / 16) * 16) % 32 == 0) pixels[y * size + x] = Color.rgb(90, 40, 30)
                }
            }
            SNOW -> {
                for (i in 0 until 100) { val x = rnd.nextInt(size); val y = rnd.nextInt(size); pixels[y * size + x] = Color.rgb(255, 255, 255) }
                for (i in 0 until 50) { val x = rnd.nextInt(size); val y = rnd.nextInt(size); pixels[y * size + x] = Color.rgb(200, 220, 240) }
            }
            COAL, IRON, GOLD, DIAMOND -> {
                val colors = when (this) {
                    COAL -> arrayOf(Color.rgb(30, 30, 30), Color.rgb(60, 60, 60))
                    IRON -> arrayOf(Color.rgb(180, 140, 120), Color.rgb(240, 220, 200))
                    GOLD -> arrayOf(Color.rgb(200, 160, 40), Color.rgb(255, 240, 150))
                    DIAMOND -> arrayOf(Color.rgb(60, 200, 210), Color.rgb(200, 255, 255))
                    else -> arrayOf(Color.WHITE, Color.WHITE)
                }
                for (i in 0 until 15) {
                    val cx = rnd.nextInt(size); val cy = rnd.nextInt(size)
                    val r = 2 + rnd.nextInt(2)
                    for (dx in -r..r) for (dy in -r..r) {
                        val px = cx + dx; val py = cy + dy
                        if (px in 0 until size && py in 0 until size && dx * dx + dy * dy <= r * r)
                            pixels[py * size + px] = colors[rnd.nextInt(colors.size)]
                    }
                }
            }
            SANDSTONE -> {
                for (y in 0 until size) for (x in 0 until size) {
                    if (y % 8 == 0) pixels[y * size + x] = Color.rgb(190, 175, 130)
                    else if (y % 8 == 4) pixels[y * size + x] = Color.rgb(240, 225, 180)
                }
            }
            PLANKS -> {
                for (y in 0 until size) for (x in 0 until size) {
                    val board = y / 16
                    pixels[y * size + x] = when {
                        y % 16 == 0 -> Color.rgb(110, 80, 45)
                        (x + board * 11) % 32 == 0 -> Color.rgb(130, 95, 55)
                        else -> Color.rgb(186, 146, 96)
                    }
                }
                for (i in 0 until 120) {
                    val x = rnd.nextInt(size); val y = rnd.nextInt(size)
                    pixels[y * size + x] = Color.rgb(166, 126, 80)
                }
            }
            TALL_GRASS -> {
                for (y in 0 until size) for (x in 0 until size) {
                    val isBlade = (x % 6 in 1..2) && (y > 6)
                    val isTip = (x % 6 in 1..2) && (y in 6..10)
                    pixels[y * size + x] = when {
                        isTip -> Color.argb(255, 110, 210, 90)
                        isBlade -> Color.argb(255, 70, 170, 60)
                        else -> Color.argb(0, 0, 0, 0)
                    }
                }
            }
            COBBLESTONE -> {
                for (y in 0 until size) for (x in 0 until size) {
                    val sx = x % 8; val sy = y % 8
                    val gap = sx == 0 || sx == 7 || sy == 0 || sy == 7
                    val shade = if (gap) 78 else 128 + rnd.nextInt(33) - 16
                    pixels[y * size + x] = Color.rgb(shade, shade, shade + 4)
                }
            }
            FLOWER -> {
                for (y in 0 until size) for (x in 0 until size) {
                    pixels[y * size + x] = Color.argb(0, 0, 0, 0)
                }
                for (y in 7 until 15) pixels[y * size + 8] = Color.rgb(60, 140, 50)
                for (x in 5..7) pixels[11 * size + x] = Color.rgb(70, 160, 60)
                for (y in 3..6) for (x in 6..10) {
                    val dx = x - 8f; val dy = y - 4.5f
                    val d = Math.sqrt((dx * dx + dy * dy).toDouble())
                    if (d < 3.2) {
                        pixels[y * size + x] = if (d > 1.4) Color.rgb(222, 60, 70) else Color.rgb(250, 200, 60)
                    }
                }
            }
            CACTUS -> {
                for (y in 0 until size) for (x in 0 until size) {
                    val c = when {
                        x == 0 || x == size - 1 -> Color.rgb(40, 110, 45)
                        x % 4 == 0 -> Color.rgb(52, 128, 52)
                        else -> Color.rgb(58, 150, 62)
                    }
                    pixels[y * size + x] = c
                }
            }
            GRAVEL -> {
                for (i in 0 until 600) {
                    val x = rnd.nextInt(size); val y = rnd.nextInt(size)
                    val v = 100 + rnd.nextInt(70)
                    pixels[y * size + x] = Color.rgb(v, v - 4, v - 8)
                }
            }
            CLAY -> {
                for (y in 0 until size) for (x in 0 until size) {
                    val band = (y / 4) % 2
                    val v = if (band == 0) 158 else 170
                    pixels[y * size + x] = Color.rgb(v, v + 5, v + 16)
                }
            }
            ICE -> {
                for (y in 0 until size) for (x in 0 until size) {
                    val crack = (x * 3 + y * 5) % 17 == 0
                    pixels[y * size + x] = if (crack) Color.rgb(226, 244, 255) else Color.rgb(166, 212, 242)
                }
            }
            OBSIDIAN -> {
                for (y in 0 until size) for (x in 0 until size) {
                    val shine = (x * 7 + y * 11) % 23 == 0
                    pixels[y * size + x] = if (shine) Color.rgb(78, 60, 116) else Color.rgb(26, 20, 38)
                }
            }
            MOSS_STONE -> {
                for (y in 0 until size) for (x in 0 until size) {
                    val n = (Math.sin(x * 0.7) + Math.cos(y * 0.6)).toFloat()
                    pixels[y * size + x] = if (n > 0.6f) Color.rgb(92, 134, 66) else Color.rgb(122, 122, 126)
                }
            }
            STONE_BRICK -> {
                for (y in 0 until size) for (x in 0 until size) {
                    val row = y / 4
                    val shift = if (row % 2 == 0) 0 else 4
                    val gap = y % 4 == 0 || (x + shift) % 8 == 0
                    val v = if (gap) 88 else 132 + rnd.nextInt(21) - 10
                    pixels[y * size + x] = Color.rgb(v, v, v + 4)
                }
            }
            CARVED_STONE -> {
                for (y in 0 until size) for (x in 0 until size) {
                    val inner = x in 4..11 && y in 4..11
                    val edge = inner && (x == 4 || x == 11 || y == 4 || y == 11)
                    val cross = inner && (x == 7 || x == 8 || y == 7 || y == 8)
                    pixels[y * size + x] = when {
                        edge -> Color.rgb(96, 96, 100)
                        cross -> Color.rgb(150, 150, 156)
                        else -> Color.rgb(126 + rnd.nextInt(17) - 8, 126 + rnd.nextInt(17) - 8, 130)
                    }
                }
            }
            WOOL_WHITE -> {
                for (i in 0 until 400) {
                    val x = rnd.nextInt(size); val y = rnd.nextInt(size)
                    val v = 232 + rnd.nextInt(14)
                    pixels[y * size + x] = Color.rgb(v, v, v - 4)
                }
            }
            WOOL_RED, WOOL_BLUE, WOOL_YELLOW, WOOL_BLACK -> {
                val wool = baseColor()
                val wr = Color.red(wool); val wg = Color.green(wool); val wb = Color.blue(wool)
                for (y in 0 until size) for (x in 0 until size) {
                    val n = rnd.nextInt(21) - 10
                    pixels[y * size + x] = Color.rgb(
                        (wr + n).coerceIn(0, 255),
                        (wg + n).coerceIn(0, 255),
                        (wb + n).coerceIn(0, 255))
                }
            }
            HAY -> {
                for (y in 0 until size) for (x in 0 until size) {
                    val n = rnd.nextInt(17) - 8
                    pixels[y * size + x] = when {
                        y % 8 == 0 -> Color.rgb(150, 110, 40)
                        (x * 3 + y * 5) % 11 == 0 -> Color.rgb(196, 164, 60)
                        else -> Color.rgb((206 + n).coerceIn(0, 255), (172 + n).coerceIn(0, 255), (66 + n).coerceIn(0, 255))
                    }
                }
            }
            BOOKSHELF -> {
                val books = arrayOf(Color.rgb(178, 52, 48), Color.rgb(46, 96, 160), Color.rgb(60, 132, 66), Color.rgb(168, 132, 44))
                for (y in 0 until size) for (x in 0 until size) {
                    pixels[y * size + x] = when {
                        y in 0..1 || y in 7..8 || y in 14..15 -> Color.rgb(150, 112, 62)
                        x == 0 || x == size - 1 -> Color.rgb(132, 96, 52)
                        x % 4 == 0 -> Color.rgb(110, 78, 40)
                        else -> books[(x + (y / 7) * 3) % 4]
                    }
                }
            }
            SNOW_BLOCK -> {
                for (y in 0 until size) for (x in 0 until size) {
                    pixels[y * size + x] = if ((x * 5 + y * 3) % 13 == 0) Color.rgb(222, 236, 250) else Color.rgb(248, 250, 255)
                }
            }
            DIRT_PATH -> {
                for (i in 0 until 500) {
                    val x = rnd.nextInt(size); val y = rnd.nextInt(size)
                    val n = rnd.nextInt(25) - 12
                    pixels[y * size + x] = Color.rgb(
                        (156 + n).coerceIn(0, 255), (128 + n).coerceIn(0, 255), (88 + n).coerceIn(0, 255))
                }
            }
            MOSSY_COBBLE -> {
                for (y in 0 until size) for (x in 0 until size) {
                    val sx = x % 8; val sy = y % 8
                    val gap = sx == 0 || sx == 7 || sy == 0 || sy == 7
                    val moss = Math.sin(x * 0.6) + Math.cos(y * 0.5) > 0.7
                    pixels[y * size + x] = when {
                        moss -> Color.rgb(86, 126, 62)
                        gap -> Color.rgb(78, 78, 80)
                        else -> { val v = 126 + rnd.nextInt(33) - 16; Color.rgb(v, v, v + 4) }
                    }
                }
            }
            BASALT -> {
                for (y in 0 until size) for (x in 0 until size) {
                    val v = 62 + rnd.nextInt(17) - 8
                    pixels[y * size + x] = when {
                        x % 5 == 0 -> Color.rgb(44, 40, 44)
                        (x * 3 + y * 7) % 19 == 0 -> Color.rgb(86, 78, 84)
                        else -> Color.rgb(v, v - 2, v + 2)
                    }
                }
            }
            ANVIL -> {
                for (y in 0 until size) for (x in 0 until size) {
                    pixels[y * size + x] = when {
                        y in 2..4 && x in 1..14 -> if (y == 4) Color.rgb(86, 86, 92) else Color.rgb(110, 110, 118)
                        y in 5..7 && x in 5..10 -> Color.rgb(74, 74, 80)
                        y in 8..13 && x in 3..12 -> if (x == 3 || x == 12) Color.rgb(66, 66, 72) else Color.rgb(96, 96, 104)
                        else -> { val n = rnd.nextInt(13) - 6; Color.rgb(58 + n, 58 + n, 64 + n) }
                    }
                }
            }
            TORCH -> {
                for (i in 0 until size * size) pixels[i] = Color.argb(0, 0, 0, 0)
                for (y in 8 until size) {
                    pixels[y * size + 7] = Color.rgb(122, 86, 48)
                    pixels[y * size + 8] = Color.rgb(96, 66, 36)
                }
                for (y in 3 until 8) for (x in 6..9) {
                    pixels[y * size + x] = Color.rgb(238, 150, 40)
                }
                for (y in 4..7) {
                    pixels[y * size + 7] = Color.rgb(255, 220, 90)
                    pixels[y * size + 8] = Color.rgb(246, 190, 60)
                }
                pixels[6 * size + 7] = Color.rgb(255, 250, 210)
            }
            FURNACE -> {
                for (y in 0 until size) for (x in 0 until size) {
                    val n = rnd.nextInt(9) - 4
                    pixels[y * size + x] = when {
                        y == 0 || x == 0 || y == size - 1 || x == size - 1 -> Color.rgb(74, 74, 80)
                        y == 1 -> Color.rgb(152, 152, 158)
                        y in 9..13 && x in 3..12 -> Color.rgb(38, 34, 36)
                        y in 11..13 && x in 4..11 -> Color.rgb(196, 96, 30)
                        else -> Color.rgb(118 + n, 118 + n, 124 + n)
                    }
                }
            }
            else -> {}
        }

        val buf = ByteArray(size * size * 4)
        for (i in 0 until size * size) {
            val c = pixels[i]
            buf[i * 4] = Color.red(c).toByte()
            buf[i * 4 + 1] = Color.green(c).toByte()
            buf[i * 4 + 2] = Color.blue(c).toByte()
            buf[i * 4 + 3] = Color.alpha(c).toByte()
        }
        return buf
    }

    companion object {
        fun fromId(id: Int): BlockType = values().firstOrNull { it.id == id } ?: AIR
    }
}