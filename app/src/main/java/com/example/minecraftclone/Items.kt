package com.example.minecraftclone

// Tools and other things that the player holds but never places in the world.
enum class ToolKind { PICKAXE, AXE, SHOVEL, MATERIAL }

enum class ItemType(
    val id: Int,
    private val nameRu: String,
    val kind: ToolKind,
    // How many blocks the tool can break before it falls apart.
    val durability: Int,
    // Mining speed on the right block. 1 is the bare hand.
    val speed: Float
) {
    WOOD_PICKAXE(0, "Деревянная кирка", ToolKind.PICKAXE, 60, 2f),
    STONE_PICKAXE(1, "Каменная кирка", ToolKind.PICKAXE, 130, 3f),
    IRON_PICKAXE(2, "Железная кирка", ToolKind.PICKAXE, 250, 5f),
    WOOD_AXE(3, "Деревянный топор", ToolKind.AXE, 60, 2f),
    STONE_AXE(4, "Каменный топор", ToolKind.AXE, 130, 3f),
    IRON_AXE(5, "Железный топор", ToolKind.AXE, 250, 5f),
    WOOD_SHOVEL(6, "Деревянная лопата", ToolKind.SHOVEL, 60, 2f),
    STONE_SHOVEL(7, "Каменная лопата", ToolKind.SHOVEL, 130, 3f),
    IRON_SHOVEL(8, "Железная лопата", ToolKind.SHOVEL, 250, 5f),
    IRON_INGOT(9, "Железный слиток", ToolKind.MATERIAL, 0, 0f),
    GOLD_INGOT(10, "Золотой слиток", ToolKind.MATERIAL, 0, 0f);

    val displayName: String get() = T.t(nameRu)

    val isTool: Boolean get() = kind != ToolKind.MATERIAL

    val icon: String
        get() = when (kind) {
            ToolKind.PICKAXE -> "⛏"
            ToolKind.AXE -> "🪓"
            ToolKind.SHOVEL -> "🥄"
            ToolKind.MATERIAL -> "🔩"
        }

    // A tool works fast only on its own kind of block.
    fun fits(block: BlockType): Boolean = when (kind) {
        ToolKind.PICKAXE -> block in pickaxeBlocks
        ToolKind.AXE -> block in axeBlocks
        ToolKind.SHOVEL -> block in shovelBlocks
        ToolKind.MATERIAL -> false
    }

    companion object {
        private val pickaxeBlocks = setOf(
            BlockType.STONE, BlockType.COBBLESTONE, BlockType.STONE_BRICK,
            BlockType.CARVED_STONE, BlockType.MOSSY_COBBLE, BlockType.MOSS_STONE,
            BlockType.BASALT, BlockType.OBSIDIAN, BlockType.BEDROCK,
            BlockType.COAL, BlockType.IRON, BlockType.GOLD, BlockType.DIAMOND,
            BlockType.BRICK, BlockType.SANDSTONE, BlockType.ICE, BlockType.GLASS,
            BlockType.ANVIL, BlockType.FURNACE
        )
        private val axeBlocks = setOf(
            BlockType.WOOD, BlockType.PLANKS, BlockType.BOOKSHELF, BlockType.HAY
        )
        private val shovelBlocks = setOf(
            BlockType.GRASS, BlockType.DIRT, BlockType.DIRT_PATH, BlockType.SAND,
            BlockType.GRAVEL, BlockType.CLAY, BlockType.SNOW, BlockType.SNOW_BLOCK
        )

        fun fromId(id: Int): ItemType? = values().firstOrNull { it.id == id }
    }
}

// A tool recipe: a block or an item goes in, a tool comes out.
data class ToolRecipe(
    val inputBlock: BlockType?,
    val inputItem: ItemType?,
    val inputCount: Int,
    val output: ItemType
) {
    val inputName: String get() = inputBlock?.displayName ?: inputItem?.displayName ?: "?"
    val title: String get() = "$inputCount $inputName → ${output.displayName}"
}

// What the furnace does. Ore turns into an ingot, sand into glass.
data class SmeltRecipe(
    val input: BlockType,
    val inputCount: Int,
    val outputBlock: BlockType?,
    val outputItem: ItemType?,
    val outputCount: Int
) {
    val outputName: String get() = outputBlock?.displayName ?: outputItem?.displayName ?: "?"
    val title: String get() = "$inputCount ${input.displayName} → $outputCount $outputName"
}

object Items {
    val toolRecipes = listOf(
        ToolRecipe(BlockType.PLANKS, null, 3, ItemType.WOOD_PICKAXE),
        ToolRecipe(BlockType.PLANKS, null, 3, ItemType.WOOD_AXE),
        ToolRecipe(BlockType.PLANKS, null, 3, ItemType.WOOD_SHOVEL),
        ToolRecipe(BlockType.COBBLESTONE, null, 3, ItemType.STONE_PICKAXE),
        ToolRecipe(BlockType.COBBLESTONE, null, 3, ItemType.STONE_AXE),
        ToolRecipe(BlockType.COBBLESTONE, null, 3, ItemType.STONE_SHOVEL),
        ToolRecipe(null, ItemType.IRON_INGOT, 3, ItemType.IRON_PICKAXE),
        ToolRecipe(null, ItemType.IRON_INGOT, 3, ItemType.IRON_AXE),
        ToolRecipe(null, ItemType.IRON_INGOT, 3, ItemType.IRON_SHOVEL)
    )

    val smeltRecipes = listOf(
        SmeltRecipe(BlockType.IRON, 1, null, ItemType.IRON_INGOT, 1),
        SmeltRecipe(BlockType.GOLD, 1, null, ItemType.GOLD_INGOT, 1),
        SmeltRecipe(BlockType.SAND, 1, BlockType.GLASS, null, 1),
        SmeltRecipe(BlockType.CLAY, 1, BlockType.BRICK, null, 1),
        SmeltRecipe(BlockType.COBBLESTONE, 1, BlockType.STONE, null, 1)
    )
}
