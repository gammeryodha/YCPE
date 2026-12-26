package com.example.data

import androidx.compose.ui.graphics.Color

enum class AppScreen {
    APP_LOADING,
    MAIN_MENU,
    WORLDS,
    CREATE_WORLD,
    WORLD_LOADING,
    GAMEPLAY,
    PAUSE_MENU,
    SAVING_WORLD
}

enum class GameMode(val label: String, val displayName: String) {
    SURVIVAL("SURVIVAL", "Survival"),
    CREATIVE("CREATIVE", "Creative")
}

enum class Difficulty(val label: String, val displayName: String) {
    PEACEFUL("PEACEFUL", "Peaceful"),
    EASY("EASY", "Easy"),
    NORMAL("NORMAL", "Normal"),
    HARD("HARD", "Hard")
}

enum class WorldTemplate(val id: String) {
    VALLEY("valley"),
    CASTLE("castle"),
    SKYBLOCK("skyblock"),
    PLAINS("plains")
}

/**
 * Voxel block catalog with top, side, and dark-side shading colors for crisp pixel-art rendering.
 */
enum class BlockType(
    val id: Int,
    val displayName: String,
    val topColor: Color,
    val sideColor: Color,
    val sideAccent: Color,
    val bottomColor: Color,
    val isTransparent: Boolean = false,
    val isSolid: Boolean = true,
    val placeable: Boolean = true
) {
    AIR(0, "Air", Color.Transparent, Color.Transparent, Color.Transparent, Color.Transparent, true, false, false),
    GRASS(1, "Grass Block", Color(0xFF63BD3D), Color(0xFF835B3A), Color(0xFF59AC35), Color(0xFF6D4B30)),
    DIRT(2, "Dirt", Color(0xFF865B3A), Color(0xFF7B5335), Color(0xFF634128), Color(0xFF5E3E26)),
    STONE(3, "Stone", Color(0xFF8E949A), Color(0xFF7B8187), Color(0xFF666C72), Color(0xFF595E64)),
    COBBLESTONE(4, "Cobblestone", Color(0xFF858B90), Color(0xFF74797F), Color(0xFF52575C), Color(0xFF4D5257)),
    WOOD_LOG(5, "Oak Log", Color(0xFFA98356), Color(0xFF6E4E2E), Color(0xFF553A20), Color(0xFF8D6B44)),
    PLANKS(6, "Oak Planks", Color(0xFFBE9257), Color(0xFFB3864C), Color(0xFF8F6838), Color(0xFF9E7541)),
    LEAVES(7, "Oak Leaves", Color(0xFF4C9F32), Color(0xFF3E8728), Color(0xFF2E6B1D), Color(0xFF2D651C)),
    SAND(8, "Sand", Color(0xFFE4D59A), Color(0xFFD8C789), Color(0xFFC4B374), Color(0xFFBDA96A)),
    WATER(9, "Water", Color(0xBB3B88D8), Color(0xAA2F76C2), Color(0x9958A2EC), Color(0xAA2763A6), true, false, true),
    GLASS(10, "Glass", Color(0xAA9EDAF5), Color(0x888BCFF0), Color(0xCCE0F5FF), Color(0x887CBFE0), true, true, true),
    BRICK(11, "Bricks", Color(0xFFB25342), Color(0xFFA3493A), Color(0xFFC4BCB0), Color(0xFF87392C)),
    EMERALD_ORE(12, "Emerald Ore", Color(0xFF8A9096), Color(0xFF798086), Color(0xFF31E87A), Color(0xFF5A6066)),
    GOLD_BLOCK(13, "Gold Block", Color(0xFFFAD748), Color(0xFFE8BC2B), Color(0xFFC49218), Color(0xFFB58616)),
    TORCH_BLOCK(14, "Glow Lantern", Color(0xFFFFE57F), Color(0xFFFFB74D), Color(0xFF6D4C2F), Color(0xFF8D6035)),
    SNOW(15, "Snow Block", Color(0xFFF4F8FC), Color(0xFFE1ECF5), Color(0xFFC6D8E8), Color(0xFFCFDCE8)),
    BEDROCK(16, "Bedrock", Color(0xFF3A3E42), Color(0xFF2D3034), Color(0xFF4F545A), Color(0xFF1F2124), false, true, false);

    companion object {
        private val byId = entries.associateBy { it.id }
        fun fromId(id: Int): BlockType = byId[id] ?: AIR
    }
}

sealed class HotbarSlot {
    data class Block(val blockType: BlockType, val count: Int = 64) : HotbarSlot()
    data class Tool(val toolType: ToolType) : HotbarSlot()
    data object InventoryMore : HotbarSlot()
}

enum class ToolType(val displayName: String) {
    PICKAXE("Iron Pickaxe"),
    SWORD("Emerald Sword")
}

data class SavedWorld(
    val id: String,
    val name: String,
    val seed: String,
    val gameMode: GameMode,
    val difficulty: Difficulty,
    val commandsEnabled: Boolean,
    val template: WorldTemplate,
    val lastPlayedEpochMs: Long,
    val sizeMb: Float,
    val dayCount: Int = 1,
    val isDay: Boolean = true,
    val playerX: Float = 0.5f,
    val playerY: Float = 7.0f,
    val playerZ: Float = 5.5f,
    val playerYaw: Float = 0f,
    val playerPitch: Float = -0.18f,
    val health: Int = 20, // 20 = 10 full hearts
    val hunger: Int = 20, // 20 = 10 drumsticks
    val modifiedBlocksRaw: String = ""
)

data class GameSettings(
    val soundEnabled: Boolean = true,
    val renderDistance: Int = 10, // 6..16
    val touchSensitivity: Float = 1.0f, // 0.5..2.0
    val showCoordinates: Boolean = true,
    val autoJump: Boolean = true
)
