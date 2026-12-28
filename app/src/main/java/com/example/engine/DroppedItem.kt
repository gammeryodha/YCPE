package com.example.engine

import com.example.data.BlockType
import com.example.data.FoodType
import kotlin.random.Random

/**
 * Physical 3D dropped loot item floating, bouncing, and spinning in the voxel world.
 */
data class DroppedItem(
    val id: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val vx: Float,
    val vy: Float,
    val vz: Float,
    val blockType: BlockType? = null,
    val foodType: FoodType? = null,
    val count: Int = 1,
    val sourceBlock: BlockType? = null,
    val age: Float = 0f,
    val pickupDelay: Float = 0.28f,
    val spinPhase: Float = 0f,
    val onGround: Boolean = false,
    val inWater: Boolean = false,
    val rotX: Float = 0f,
    val rotZ: Float = 0f,
    val angularX: Float = 0f,
    val angularZ: Float = 0f,
    val landedSoundPlayed: Boolean = false
) {
    val displayName: String
        get() = blockType?.displayName ?: foodType?.displayName ?: "Item"
}

/**
 * A single loot entry generated when a block is mined, extracted, or exploded.
 */
data class LootEntry(
    val blockType: BlockType? = null,
    val foodType: FoodType? = null,
    val count: Int = 1
)

/**
 * Canonical block-to-loot drop rules and XP rewards.
 */
object LootDropTable {
    fun dropsForBlock(block: BlockType, rng: Random = Random.Default): List<LootEntry> {
        return when (block) {
            BlockType.AIR,
            BlockType.BEDROCK,
            BlockType.WATER,
            BlockType.LAVA -> emptyList()
            BlockType.GRASS -> listOf(LootEntry(blockType = BlockType.DIRT, count = 1))
            BlockType.STONE -> listOf(LootEntry(blockType = BlockType.COBBLESTONE, count = 1))
            BlockType.REDSTONE_ORE -> listOf(LootEntry(blockType = BlockType.REDSTONE_WIRE, count = 2))
            BlockType.LEVER_ON -> listOf(LootEntry(blockType = BlockType.LEVER, count = 1))
            BlockType.LEAVES -> {
                if (rng.nextInt(10) < 3) {
                    listOf(
                        LootEntry(blockType = BlockType.LEAVES, count = 1),
                        LootEntry(foodType = FoodType.APPLE, count = 1)
                    )
                } else {
                    listOf(LootEntry(blockType = BlockType.LEAVES, count = 1))
                }
            }
            else -> listOf(LootEntry(blockType = block, count = 1))
        }
    }

    fun xpForBlock(block: BlockType?): Int {
        return when (block) {
            BlockType.DIAMOND_ORE, BlockType.EMERALD_ORE -> 10
            BlockType.REDSTONE_ORE -> 6
            BlockType.GOLD_BLOCK, BlockType.IRON_ORE, BlockType.COAL_ORE -> 4
            null -> 0
            else -> 1
        }
    }
}
