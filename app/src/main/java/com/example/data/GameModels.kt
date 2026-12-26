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
 * Voxel block catalog with top, side, accent, and bottom shading colors.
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
    val placeable: Boolean = true,
    val lightEmission: Int = 0
) {
    AIR(0, "Air", Color.Transparent, Color.Transparent, Color.Transparent, Color.Transparent, true, false, false),
    GRASS(1, "Grass Block", Color(0xFF5FB542), Color(0xFF7D5638), Color(0xFF52A137), Color(0xFF65442B)),
    DIRT(2, "Dirt", Color(0xFF7F5638), Color(0xFF744E32), Color(0xFF5D3D26), Color(0xFF593B24)),
    STONE(3, "Stone", Color(0xFF888E94), Color(0xFF767C82), Color(0xFF60666C), Color(0xFF555A60)),
    COBBLESTONE(4, "Cobblestone", Color(0xFF80868B), Color(0xFF6F747A), Color(0xFF4F5459), Color(0xFF494E53)),
    WOOD_LOG(5, "Oak Log", Color(0xFFA68054), Color(0xFF6B4B2C), Color(0xFF51371E), Color(0xFF8A6842)),
    PLANKS(6, "Oak Planks", Color(0xFFBA8E54), Color(0xFFAF8249), Color(0xFF8B6435), Color(0xFF9A713E)),
    LEAVES(7, "Oak Leaves", Color(0xFF499B30), Color(0xFF3C8326), Color(0xFF2B671B), Color(0xFF2A621A)),
    SAND(8, "Sand", Color(0xFFE1D298), Color(0xFFD5C486), Color(0xFFC1B071), Color(0xFFB9A667)),
    WATER(9, "Water", Color(0xB83282D4), Color(0xA6296EB8), Color(0x9962ACFA), Color(0xA6225C9C), true, false, true),
    GLASS(10, "Glass", Color(0xA29AD6F2), Color(0x8288CCE8), Color(0xCCE0F5FF), Color(0x8278BADC), true, true, true),
    BRICK(11, "Bricks", Color(0xFFAD503F), Color(0xFF9E4637), Color(0xFFC4BCB0), Color(0xFF82372A)),
    EMERALD_ORE(12, "Emerald Ore", Color(0xFF858B91), Color(0xFF747B81), Color(0xFF2EE074), Color(0xFF575D63)),
    GOLD_BLOCK(13, "Gold Block", Color(0xFFF6D246), Color(0xFFE4B829), Color(0xFFC08E16), Color(0xFFB18214)),
    TORCH_BLOCK(14, "Glow Lantern", Color(0xFFFFE57F), Color(0xFFFFB74D), Color(0xFF6D4C2F), Color(0xFF8D6035), false, true, true, 12),
    SNOW(15, "Snow Block", Color(0xFFF2F6FA), Color(0xFFDFEAF3), Color(0xFFC2D5E6), Color(0xFFCCD9E5)),
    BEDROCK(16, "Bedrock", Color(0xFF383C40), Color(0xFF2B2E32), Color(0xFF4D5258), Color(0xFF1D1F22), false, true, false),
    COAL_ORE(17, "Coal Ore", Color(0xFF848A90), Color(0xFF72787E), Color(0xFF232629), Color(0xFF54595F)),
    IRON_ORE(18, "Iron Ore", Color(0xFF858B91), Color(0xFF747A80), Color(0xFFD7B194), Color(0xFF555B61)),
    DIAMOND_ORE(19, "Diamond Ore", Color(0xFF858B91), Color(0xFF747A80), Color(0xFF42E5EA), Color(0xFF555B61), false, true, true, 2),
    CRAFTING_TABLE(20, "Crafting Table", Color(0xFFC79B5E), Color(0xFFA77842), Color(0xFF6C4B2A), Color(0xFF8F6738)),
    TNT(21, "TNT", Color(0xFFD14536), Color(0xFFC93E30), Color(0xFFF0EDE6), Color(0xFFB83528)),
    GLOWSTONE(22, "Glowstone", Color(0xFFF9D976), Color(0xFFE7BA52), Color(0xFFFFF4B8), Color(0xFFC89836), false, true, true, 14);

    companion object {
        private val byId = entries.associateBy { it.id }
        fun fromId(id: Int): BlockType = byId[id] ?: AIR
    }
}

sealed class HotbarSlot {
    data class Block(val blockType: BlockType, val count: Int = 64) : HotbarSlot()
    data class Tool(val toolType: ToolType) : HotbarSlot()
    data class Food(val foodType: FoodType, val count: Int = 4) : HotbarSlot()
    data object InventoryMore : HotbarSlot()
}

enum class ToolType(val displayName: String) {
    PICKAXE("Iron Pickaxe"),
    SWORD("Diamond Sword")
}

enum class FoodType(val displayName: String, val hungerRestore: Int, val healthRestore: Int) {
    COOKED_BEEF("Steak", 6, 4),
    APPLE("Red Apple", 4, 2)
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
    val xpPoints: Int = 0,
    val modifiedBlocksRaw: String = ""
)

data class GameSettings(
    val soundEnabled: Boolean = true,
    val renderDistance: Int = 11, // 7..16
    val touchSensitivity: Float = 1.0f, // 0.5..2.0
    val showCoordinates: Boolean = true,
    val autoJump: Boolean = true
)
