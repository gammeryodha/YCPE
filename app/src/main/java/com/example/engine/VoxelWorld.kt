package com.example.engine

import com.example.data.BlockType
import com.example.data.WorldTemplate
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

const val WORLD_MIN_X = -14
const val WORLD_MAX_X = 13
const val WORLD_MIN_Y = 0
const val WORLD_MAX_Y = 15
const val WORLD_MIN_Z = -14
const val WORLD_MAX_Z = 13

const val WORLD_SIZE_X = WORLD_MAX_X - WORLD_MIN_X + 1 // 28
const val WORLD_SIZE_Y = WORLD_MAX_Y - WORLD_MIN_Y + 1 // 16
const val WORLD_SIZE_Z = WORLD_MAX_Z - WORLD_MIN_Z + 1 // 28

/**
 * Deterministic voxel chunk world with compact delta serialization for Room persistence.
 */
class VoxelWorld(
    val seed: String,
    val template: WorldTemplate,
    initialDeltasRaw: String = ""
) {
    private val blocks = IntArray(WORLD_SIZE_X * WORLD_SIZE_Y * WORLD_SIZE_Z)
    private val deltas = LinkedHashMap<Int, Int>()
    private val seedHash: Long = seed.fold(1125899906842597L) { acc, c -> acc * 31L + c.code }

    var version: Int = 0
        private set

    init {
        generateBaseTerrain()
        applyDeltasRaw(initialDeltasRaw)
    }

    private fun index(x: Int, y: Int, z: Int): Int {
        val lx = x - WORLD_MIN_X
        val ly = y - WORLD_MIN_Y
        val lz = z - WORLD_MIN_Z
        return (ly * WORLD_SIZE_Z + lz) * WORLD_SIZE_X + lx
    }

    fun inBounds(x: Int, y: Int, z: Int): Boolean {
        return x in WORLD_MIN_X..WORLD_MAX_X &&
            y in WORLD_MIN_Y..WORLD_MAX_Y &&
            z in WORLD_MIN_Z..WORLD_MAX_Z
    }

    fun getBlock(x: Int, y: Int, z: Int): BlockType {
        if (!inBounds(x, y, z)) return BlockType.AIR
        return BlockType.fromId(blocks[index(x, y, z)])
    }

    fun setBlock(x: Int, y: Int, z: Int, type: BlockType, recordDelta: Boolean = true): Boolean {
        if (!inBounds(x, y, z)) return false
        val idx = index(x, y, z)
        if (blocks[idx] == type.id) return false
        blocks[idx] = type.id
        if (recordDelta) {
            deltas[idx] = type.id
        }
        version++
        return true
    }

    fun getDeltaCount(): Int = deltas.size

    fun serializeDeltas(): String {
        if (deltas.isEmpty()) return ""
        return deltas.entries.joinToString(";") { (idx, blockId) -> "$idx:$blockId" }
    }

    private fun applyDeltasRaw(raw: String) {
        if (raw.isBlank()) return
        raw.split(';').forEach { token ->
            val parts = token.split(':')
            if (parts.size == 2) {
                val idx = parts[0].toIntOrNull()
                val blockId = parts[1].toIntOrNull()
                if (idx != null && blockId != null && idx in blocks.indices) {
                    blocks[idx] = blockId
                    deltas[idx] = blockId
                }
            }
        }
    }

    fun findSurfaceY(x: Int, z: Int): Int {
        for (y in WORLD_MAX_Y downTo WORLD_MIN_Y) {
            if (getBlock(x, y, z).isSolid) return y
        }
        return 4
    }

    private fun hash2(x: Int, z: Int): Int {
        var h = (x * 374761393L) xor (z * 668265263L) xor seedHash
        h = (h xor (h ushr 13)) * 1274126177L
        return ((h xor (h ushr 16)) and 0x7FFFFFFFL).toInt()
    }

    private fun terrainHeight(x: Int, z: Int): Int {
        val phase = ((seedHash and 0xFFL).toFloat()) * 0.05f
        val h1 = sin((x * 0.24f) + phase) * cos((z * 0.24f) - phase)
        val h2 = sin((x + z) * 0.16f + phase) * 0.5f
        return (4.4f + h1 * 1.8f + h2 * 1.1f).toInt().coerceIn(2, 8)
    }

    private fun generateBaseTerrain() {
        blocks.fill(BlockType.AIR.id)
        when (template) {
            WorldTemplate.VALLEY -> generateValley()
            WorldTemplate.CASTLE -> generateCastle()
            WorldTemplate.SKYBLOCK -> generateSkyblock()
            WorldTemplate.PLAINS -> generatePlains()
        }
    }

    private fun generateValley() {
        val waterLevel = 3
        for (x in WORLD_MIN_X..WORLD_MAX_X) {
            for (z in WORLD_MIN_Z..WORLD_MAX_Z) {
                val h = terrainHeight(x, z)
                for (y in 0..h) {
                    val b = when {
                        y == 0 -> BlockType.BEDROCK
                        y == 1 && hash2(x * 3, z * 5) % 23 == 0 -> BlockType.LAVA
                        y == h && h <= waterLevel -> BlockType.SAND
                        y == h -> BlockType.GRASS
                        y >= h - 1 -> BlockType.DIRT
                        y <= 2 && hash2(x + y * 13, z - y * 7) % 19 == 0 -> BlockType.DIAMOND_ORE
                        y <= 3 && hash2(x + y * 9, z - y * 11) % 12 == 0 -> BlockType.REDSTONE_ORE
                        y <= 3 && hash2(x + y * 11, z + y * 5) % 14 == 0 -> BlockType.EMERALD_ORE
                        y <= 4 && hash2(x * 7 + y, z * 3) % 10 == 0 -> BlockType.IRON_ORE
                        y <= 5 && hash2(x * 5, z * 11 + y) % 8 == 0 -> BlockType.COAL_ORE
                        else -> BlockType.STONE
                    }
                    setBlock(x, y, z, b, false)
                }
                if (h < waterLevel) {
                    for (y in (h + 1)..waterLevel) {
                        setBlock(x, y, z, BlockType.WATER, false)
                    }
                } else if (abs(x) > 2 || z !in 0..6) {
                    val deco = hash2(x * 17, z * 19) % 18
                    if (deco == 0) {
                        setBlock(x, h + 1, z, BlockType.RED_FLOWER, false)
                    } else if (deco in 1..2) {
                        setBlock(x, h + 1, z, BlockType.TALL_GRASS, false)
                    }
                }
            }
        }
        // Scenic oak trees matching Minecraft forest edges (kept clear of starter house & cave)
        val treeSpots = listOf(-9 to -8, 6 to -10, -10 to 6, 8 to 5, 1 to -10, -4 to -9)
        for ((tx, tz) in treeSpots) {
            val ground = findSurfaceY(tx, tz)
            if (getBlock(tx, ground, tz) == BlockType.GRASS) {
                placeTree(tx, ground + 1, tz, 4 + (hash2(tx, tz) % 2))
            }
        }

        // Clear a scenic cobblestone path from spawn (0, 6) to front door (0, 1)
        for (pz in 2..6) {
            val py = 5
            for (y in 1..py) {
                if (getBlock(0, y, pz) == BlockType.AIR || getBlock(0, y, pz) == BlockType.WATER) {
                    setBlock(0, y, pz, BlockType.DIRT, false)
                }
            }
            setBlock(0, py, pz, BlockType.COBBLESTONE, false)
            for (cy in (py + 1)..11) setBlock(0, cy, pz, BlockType.AIR, false)
        }

        // 1. Iconic Minecraft Oak & Cobblestone Starter Cottage right in front of spawn!
        val floorY = 5
        for (x in -3..3) {
            for (z in -4..1) {
                for (y in 1 until floorY) setBlock(x, y, z, BlockType.STONE, false)
                setBlock(x, floorY, z, BlockType.COBBLESTONE, false)
                for (y in (floorY + 1)..12) setBlock(x, y, z, BlockType.AIR, false)
            }
        }
        // Corner oak log pillars
        for (y in (floorY + 1)..(floorY + 3)) {
            setBlock(-3, y, 1, BlockType.WOOD_LOG, false)
            setBlock(3, y, 1, BlockType.WOOD_LOG, false)
            setBlock(-3, y, -4, BlockType.WOOD_LOG, false)
            setBlock(3, y, -4, BlockType.WOOD_LOG, false)
        }
        // Front wall (doorway at x=0, windows at x=-2 and x=2)
        for (x in -2..2) {
            for (y in (floorY + 1)..(floorY + 3)) {
                val isDoor = x == 0 && y <= floorY + 2
                val isWindow = (x == -2 || x == 2) && y == floorY + 2
                if (!isDoor) {
                    setBlock(x, y, 1, if (isWindow) BlockType.GLASS else BlockType.PLANKS, false)
                }
            }
        }
        // Side & Back walls with windows
        for (z in -3..0) {
            for (y in (floorY + 1)..(floorY + 3)) {
                val isWin = (z == -2 || z == -1) && y == floorY + 2
                setBlock(-3, y, z, if (isWin) BlockType.GLASS else BlockType.PLANKS, false)
                setBlock(3, y, z, if (isWin) BlockType.GLASS else BlockType.PLANKS, false)
            }
        }
        for (x in -2..2) {
            for (y in (floorY + 1)..(floorY + 3)) {
                val isWin = x in -1..1 && y == floorY + 2
                setBlock(x, y, -4, if (isWin) BlockType.GLASS else BlockType.PLANKS, false)
            }
        }
        // Stepped Minecraft Wooden Roof with overhang
        for (x in -4..4) {
            for (z in -5..2) {
                setBlock(x, floorY + 4, z, if (abs(x) == 4 || z == -5 || z == 2) BlockType.WOOD_LOG else BlockType.PLANKS, false)
            }
        }
        for (x in -2..2) {
            for (z in -4..1) {
                setBlock(x, floorY + 5, z, BlockType.PLANKS, false)
            }
        }
        // Front porch torches & interior Crafting/Furnace/Chest/Bookshelf/Bed
        setBlock(-1, floorY + 2, 2, BlockType.TORCH_BLOCK, false)
        setBlock(1, floorY + 2, 2, BlockType.TORCH_BLOCK, false)
        setBlock(-2, floorY + 1, -3, BlockType.CHEST, false)
        setBlock(-1, floorY + 1, -3, BlockType.CRAFTING_TABLE, false)
        setBlock(0, floorY + 1, -3, BlockType.FURNACE, false)
        setBlock(1, floorY + 1, -3, BlockType.BOOKSHELF, false)
        setBlock(2, floorY + 1, -3, BlockType.BED, false)
        setBlock(0, floorY + 3, -1, BlockType.GLOWSTONE, false)

        // 2. Exposed Minecraft Mine Shaft & Ore Vein on East side (x=7..11, z=-7..-3)
        for (y in 4..7) {
            setBlock(7, y, -6, BlockType.WOOD_LOG, false)
            setBlock(7, y, -3, BlockType.WOOD_LOG, false)
        }
        for (z in -6..-3) setBlock(7, 7, z, BlockType.WOOD_LOG, false)
        setBlock(7, 6, -7, BlockType.TORCH_BLOCK, false)
        setBlock(7, 6, -2, BlockType.TORCH_BLOCK, false)
        for (mx in 8..11) {
            for (mz in -5..-4) {
                for (my in 4..6) setBlock(mx, my, mz, BlockType.AIR, false)
                setBlock(mx, 7, mz, BlockType.STONE, false)
                setBlock(mx, 3, mz, BlockType.COBBLESTONE, false)
            }
        }
        setBlock(11, 4, -5, BlockType.DIAMOND_ORE, false)
        setBlock(11, 5, -4, BlockType.IRON_ORE, false)
        setBlock(10, 4, -6, BlockType.COAL_ORE, false)
        setBlock(10, 5, -3, BlockType.EMERALD_ORE, false)
        setBlock(9, 4, -5, BlockType.REDSTONE_ORE, false)
        setBlock(11, 6, -5, BlockType.TORCH_BLOCK, false)

        // 3. Redstone & Redstone Engine Demo Circuit right beside the cottage path (x=-6..-3, z=3..5)
        for (rx in -6..-3) {
            for (rz in 3..5) {
                for (y in 1..4) setBlock(rx, y, rz, BlockType.DIRT, false)
                setBlock(rx, 5, rz, BlockType.STONE, false)
                for (cy in 6..10) setBlock(rx, cy, rz, BlockType.AIR, false)
            }
        }
        setBlock(-3, 6, 4, BlockType.LEVER_ON, false)
        setBlock(-4, 6, 4, BlockType.REDSTONE_WIRE, false)
        setBlock(-5, 6, 4, BlockType.REDSTONE_WIRE, false)
        setBlock(-6, 6, 4, BlockType.REDSTONE_LAMP, false)
        setBlock(-5, 6, 3, BlockType.REDSTONE_ENGINE, false)
        setBlock(-4, 6, 3, BlockType.PISTON, false)
        setBlock(-4, 7, 3, BlockType.GOLD_BLOCK, false)
    }

    private fun generatePlains() {
        for (x in WORLD_MIN_X..WORLD_MAX_X) {
            for (z in WORLD_MIN_Z..WORLD_MAX_Z) {
                for (y in 0..4) {
                    val b = when {
                        y == 0 -> BlockType.BEDROCK
                        y == 4 -> BlockType.GRASS
                        y == 3 -> BlockType.DIRT
                        else -> BlockType.STONE
                    }
                    setBlock(x, y, z, b, false)
                }
                val deco = hash2(x * 13, z * 17) % 16
                if (abs(x) > 4 || z !in -5..6) {
                    if (deco == 0) setBlock(x, 5, z, BlockType.RED_FLOWER, false)
                    else if (deco in 1..2) setBlock(x, 5, z, BlockType.TALL_GRASS, false)
                }
            }
        }
        placeTree(-8, 5, -6, 4)
        placeTree(8, 5, -6, 5)
        placeTree(0, 5, -10, 4)

        // Classic Minecraft Village Cobblestone Well at (-6, z=0)
        for (wx in -7..-5) {
            for (wz in -1..1) {
                val isCenter = wx == -6 && wz == 0
                setBlock(wx, 5, wz, if (isCenter) BlockType.WATER else BlockType.COBBLESTONE, false)
                if (isCenter) setBlock(wx, 4, wz, BlockType.WATER, false)
            }
        }
        for (y in 6..7) {
            setBlock(-7, y, -1, BlockType.PLANKS, false)
            setBlock(-5, y, -1, BlockType.PLANKS, false)
            setBlock(-7, y, 1, BlockType.PLANKS, false)
            setBlock(-5, y, 1, BlockType.PLANKS, false)
        }
        for (wx in -7..-5) for (wz in -1..1) setBlock(wx, 8, wz, BlockType.COBBLESTONE, false)

        // Starter Oak Arch & Utility station
        for (y in 5..7) {
            setBlock(-2, y, 0, BlockType.WOOD_LOG, false)
            setBlock(2, y, 0, BlockType.WOOD_LOG, false)
        }
        for (x in -2..2) setBlock(x, 8, 0, BlockType.PLANKS, false)
        setBlock(-2, 8, 0, BlockType.TORCH_BLOCK, false)
        setBlock(2, 8, 0, BlockType.TORCH_BLOCK, false)
        setBlock(-1, 5, -1, BlockType.CRAFTING_TABLE, false)
        setBlock(0, 5, -1, BlockType.CHEST, false)
        setBlock(1, 5, -1, BlockType.FURNACE, false)

        // Redstone & Engine Showcase next to Plains spawn
        setBlock(3, 5, 2, BlockType.LEVER_ON, false)
        setBlock(4, 5, 2, BlockType.REDSTONE_WIRE, false)
        setBlock(5, 5, 2, BlockType.REDSTONE_LAMP, false)
        setBlock(4, 5, 1, BlockType.REDSTONE_ENGINE, false)
        setBlock(5, 5, 1, BlockType.PISTON, false)
    }

    private fun generateCastle() {
        // Flat meadow base
        for (x in WORLD_MIN_X..WORLD_MAX_X) {
            for (z in WORLD_MIN_Z..WORLD_MAX_Z) {
                for (y in 0..4) {
                    val b = when {
                        y == 0 -> BlockType.BEDROCK
                        y == 4 && abs(x) <= 7 && abs(z) <= 7 -> BlockType.COBBLESTONE
                        y == 4 -> BlockType.GRASS
                        y == 3 -> BlockType.DIRT
                        else -> BlockType.STONE
                    }
                    setBlock(x, y, z, b, false)
                }
            }
        }
        // Castle curtain walls & corner towers
        for (x in -6..6) {
            for (y in 5..8) {
                val isGate = x in -1..1 && y <= 6
                if (!isGate) setBlock(x, y, 5, BlockType.STONE, false)
                setBlock(x, y, -6, BlockType.STONE, false)
            }
            if (x % 2 == 0) {
                setBlock(x, 9, 5, BlockType.COBBLESTONE, false)
                setBlock(x, 9, -6, BlockType.COBBLESTONE, false)
            }
        }
        for (z in -6..5) {
            for (y in 5..8) {
                setBlock(-6, y, z, BlockType.STONE, false)
                setBlock(6, y, z, BlockType.STONE, false)
            }
            if (z % 2 == 0) {
                setBlock(-6, 9, z, BlockType.COBBLESTONE, false)
                setBlock(6, 9, z, BlockType.COBBLESTONE, false)
            }
        }
        // Four corner turrets with gold & lanterns
        val corners = listOf(-6 to 5, 6 to 5, -6 to -6, 6 to -6)
        for ((cx, cz) in corners) {
            for (y in 5..11) {
                setBlock(cx, y, cz, BlockType.BRICK, false)
            }
            setBlock(cx, 12, cz, BlockType.TORCH_BLOCK, false)
        }
        // Inner keep & emerald fountain
        for (x in -2..2) {
            for (z in -3..1) {
                setBlock(x, 4, z, BlockType.PLANKS, false)
            }
        }
        setBlock(0, 5, -1, BlockType.EMERALD_ORE, false)
        setBlock(0, 6, -1, BlockType.GOLD_BLOCK, false)
        setBlock(-1, 5, -1, BlockType.WATER, false)
        setBlock(1, 5, -1, BlockType.WATER, false)
        // Gate torches
        setBlock(-2, 7, 6, BlockType.TORCH_BLOCK, false)
        setBlock(2, 7, 6, BlockType.TORCH_BLOCK, false)
        // Outside trees
        placeTree(-10, 5, 3, 4)
        placeTree(10, 5, -2, 5)
    }

    private fun generateSkyblock() {
        // Classic floating L-shaped grass island in the sky
        for (x in -4..4) {
            for (z in -4..3) {
                val dist = abs(x) + abs(z)
                if (dist <= 6) {
                    setBlock(x, 6, z, BlockType.GRASS, false)
                    setBlock(x, 5, z, BlockType.DIRT, false)
                    if (dist <= 4) {
                        setBlock(x, 4, z, BlockType.STONE, false)
                    }
                    if (dist <= 2) {
                        setBlock(x, 3, z, BlockType.COBBLESTONE, false)
                    }
                }
            }
        }
        setBlock(0, 6, -1, BlockType.WATER, false)
        setBlock(1, 6, -1, BlockType.WATER, false)
        setBlock(0, 3, 0, BlockType.EMERALD_ORE, false)
        setBlock(-2, 7, -2, BlockType.TORCH_BLOCK, false)
        placeTree(2, 7, -2, 4)
        // Distant tiny satellite island with gold treasure
        for (x in -1..1) {
            for (z in -11..-9) {
                setBlock(x, 7, z, BlockType.SAND, false)
                setBlock(x, 6, z, BlockType.STONE, false)
            }
        }
        setBlock(0, 8, -10, BlockType.GOLD_BLOCK, false)
        setBlock(0, 9, -10, BlockType.TORCH_BLOCK, false)
    }

    private fun placeTree(x: Int, baseY: Int, z: Int, trunkHeight: Int) {
        for (y in baseY until (baseY + trunkHeight).coerceAtMost(WORLD_MAX_Y)) {
            setBlock(x, y, z, BlockType.WOOD_LOG, false)
        }
        val topY = baseY + trunkHeight - 1
        for (dy in -1..2) {
            val radius = if (dy >= 1) 1 else 2
            for (dx in -radius..radius) {
                for (dz in -radius..radius) {
                    val ly = topY + dy
                    if (ly !in WORLD_MIN_Y..WORLD_MAX_Y) continue
                    if (abs(dx) == radius && abs(dz) == radius && dy >= 0) continue
                    if (dx == 0 && dz == 0 && dy <= 0) continue
                    if (getBlock(x + dx, ly, z + dz) == BlockType.AIR) {
                        setBlock(x + dx, ly, z + dz, BlockType.LEAVES, false)
                    }
                }
            }
        }
    }

    fun explodeAt(cx: Int, cy: Int, cz: Int, radius: Int = 2): List<Pair<BlockType, Triple<Int, Int, Int>>> {
        val destroyed = mutableListOf<Pair<BlockType, Triple<Int, Int, Int>>>()
        val rSq = radius * radius + 1
        for (dx in -radius..radius) {
            for (dy in -radius..radius) {
                for (dz in -radius..radius) {
                    if (dx * dx + dy * dy + dz * dz > rSq) continue
                    val bx = cx + dx
                    val by = cy + dy
                    val bz = cz + dz
                    val b = getBlock(bx, by, bz)
                    if (b != BlockType.AIR && b != BlockType.BEDROCK && b != BlockType.WATER) {
                        if (setBlock(bx, by, bz, BlockType.AIR)) {
                            destroyed.add(b to Triple(bx, by, bz))
                        }
                    }
                }
            }
        }
        return destroyed
    }
}
