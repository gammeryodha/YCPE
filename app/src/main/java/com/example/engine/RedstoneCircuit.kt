package com.example.engine

import androidx.compose.ui.graphics.Color
import com.example.data.BlockType
import kotlin.math.sin

data class ExtractedBlock(
    val block: BlockType,
    val x: Int,
    val y: Int,
    val z: Int
)

data class RedstoneStepEvents(
    val pistonMoved: Boolean = false,
    val enginePulsed: Boolean = false,
    val tntIgnitions: List<Triple<Int, Int, Int>> = emptyList(),
    val extractedBlocks: List<ExtractedBlock> = emptyList(),
    val particles: List<BlockParticle> = emptyList()
)

/**
 * Deterministic Minecraft-style Redstone & Redstone Engine simulation:
 * - Power sources: Redstone Torch, Lever (ON), Redstone Block, and pulsing Redstone Engines
 * - Signal propagation through Redstone Dust (with 1-block step up/down)
 * - Powers Redstone Lamps, Pistons (push/retract vertical stack), TNT, and Redstone Engines
 * - Redstone Engines warm through 4 stages (Blue -> Green -> Orange -> Overdrive Red),
 *   pump rhythmically, emit clock pulses, and auto-extract blocks/ores sitting above them.
 */
class RedstoneCircuit {

    private val totalCells = WORLD_SIZE_X * WORLD_SIZE_Y * WORLD_SIZE_Z
    private val power = IntArray(totalCells)
    private val prevPower = IntArray(totalCells)
    private val engineHeat = FloatArray(totalCells)
    private val engineCycleTimer = FloatArray(totalCells)
    private val engineCyclesDone = IntArray(totalCells)

    // Pre-allocated BFS buffers for zero-GC updates
    private val qx = IntArray(totalCells)
    private val qy = IntArray(totalCells)
    private val qz = IntArray(totalCells)
    private val qp = IntArray(totalCells)

    private var lastWorldVersion = -1
    private var lastClockPulse = false
    var enginePhase: Float = 0f
        private set
    private var clockTimer: Float = 0f
    private var clockPulseOn: Boolean = false

    private fun idx(x: Int, y: Int, z: Int): Int {
        return ((y - WORLD_MIN_Y) * WORLD_SIZE_Z + (z - WORLD_MIN_Z)) * WORLD_SIZE_X + (x - WORLD_MIN_X)
    }

    fun getPower(x: Int, y: Int, z: Int): Int {
        if (x !in WORLD_MIN_X..WORLD_MAX_X || y !in WORLD_MIN_Y..WORLD_MAX_Y || z !in WORLD_MIN_Z..WORLD_MAX_Z) {
            return 0
        }
        return power[idx(x, y, z)]
    }

    fun isPowered(x: Int, y: Int, z: Int): Boolean = getPower(x, y, z) > 0

    fun getEngineHeat(x: Int, y: Int, z: Int): Float {
        if (x !in WORLD_MIN_X..WORLD_MAX_X || y !in WORLD_MIN_Y..WORLD_MAX_Y || z !in WORLD_MIN_Z..WORLD_MAX_Z) {
            return 0f
        }
        return engineHeat[idx(x, y, z)]
    }

    fun getEngineStage(x: Int, y: Int, z: Int): Int {
        val h = getEngineHeat(x, y, z)
        return when {
            h >= 0.78f -> 3
            h >= 0.48f -> 2
            h >= 0.18f -> 1
            else -> 0
        }
    }

    fun getEngineBobOffset(x: Int, y: Int, z: Int): Float {
        if (!isPowered(x, y, z)) return 0f
        val heat = getEngineHeat(x, y, z)
        val speedMult = 1f + heat * 1.8f
        val s = (sin(enginePhase * speedMult + (x + z) * 0.5f) * 0.5f + 0.5f)
        return s * 0.22f
    }

    fun recompute(world: VoxelWorld) {
        System.arraycopy(power, 0, prevPower, 0, totalCells)
        power.fill(0)

        var head = 0
        var tail = 0

        fun enqueue(x: Int, y: Int, z: Int, p: Int) {
            if (x !in WORLD_MIN_X..WORLD_MAX_X || y !in WORLD_MIN_Y..WORLD_MAX_Y || z !in WORLD_MIN_Z..WORLD_MAX_Z) return
            val i = idx(x, y, z)
            if (p <= power[i]) return
            power[i] = p
            qx[tail] = x
            qy[tail] = y
            qz[tail] = z
            qp[tail] = p
            tail++
        }

        // Seed all active Redstone sources
        for (x in WORLD_MIN_X..WORLD_MAX_X) {
            for (z in WORLD_MIN_Z..WORLD_MAX_Z) {
                for (y in WORLD_MIN_Y..WORLD_MAX_Y) {
                    val b = world.getBlock(x, y, z)
                    when (b) {
                        BlockType.REDSTONE_TORCH,
                        BlockType.LEVER_ON,
                        BlockType.REDSTONE_BLOCK -> enqueue(x, y, z, 15)
                        BlockType.REDSTONE_ENGINE -> {
                            // An engine running on external power emits clock pulses when clockPulseOn
                            if (clockPulseOn && hasAdjacentSource(world, x, y, z)) {
                                enqueue(x, y, z, 14)
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }

        val dirs = arrayOf(
            intArrayOf(1, 0, 0), intArrayOf(-1, 0, 0),
            intArrayOf(0, 1, 0), intArrayOf(0, -1, 0),
            intArrayOf(0, 0, 1), intArrayOf(0, 0, -1)
        )

        while (head < tail) {
            val cx = qx[head]
            val cy = qy[head]
            val cz = qz[head]
            val cp = qp[head]
            head++
            if (cp <= 1) continue

            val centerBlock = world.getBlock(cx, cy, cz)
            val isSource = centerBlock == BlockType.REDSTONE_TORCH ||
                centerBlock == BlockType.LEVER_ON ||
                centerBlock == BlockType.REDSTONE_BLOCK ||
                centerBlock == BlockType.REDSTONE_ENGINE
            val isWire = centerBlock == BlockType.REDSTONE_WIRE

            if (!isSource && !isWire) continue

            for (d in dirs) {
                val nx = cx + d[0]
                val ny = cy + d[1]
                val nz = cz + d[2]
                if (nx !in WORLD_MIN_X..WORLD_MAX_X || ny !in WORLD_MIN_Y..WORLD_MAX_Y || nz !in WORLD_MIN_Z..WORLD_MAX_Z) continue
                val nb = world.getBlock(nx, ny, nz)
                when {
                    nb == BlockType.REDSTONE_WIRE -> {
                        val nextP = if (isSource) 15 else cp - 1
                        enqueue(nx, ny, nz, nextP)
                    }
                    nb == BlockType.REDSTONE_LAMP ||
                        nb == BlockType.PISTON ||
                        nb == BlockType.REDSTONE_ENGINE ||
                        nb == BlockType.TNT -> {
                        enqueue(nx, ny, nz, cp - 1)
                    }
                    nb.isSolid && isSource && d[1] == 0 -> {
                        // Strongly powered solid block next to a lever/torch can power lamps/wire on top
                        val i = idx(nx, ny, nz)
                        if (cp - 1 > power[i]) {
                            power[i] = cp - 1
                            val above = world.getBlock(nx, ny + 1, nz)
                            if (above == BlockType.REDSTONE_WIRE || above == BlockType.REDSTONE_LAMP || above == BlockType.PISTON || above == BlockType.REDSTONE_ENGINE) {
                                enqueue(nx, ny + 1, nz, cp - 2)
                            }
                        }
                    }
                }
            }

            // Redstone Dust climbs up/down 1-block stairs cleanly
            if (isWire) {
                val horiz = arrayOf(intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1))
                for (h in horiz) {
                    val nx = cx + h[0]
                    val nz = cz + h[1]
                    if (world.getBlock(nx, cy + 1, nz) == BlockType.REDSTONE_WIRE && !world.getBlock(cx, cy + 1, cz).isSolid) {
                        enqueue(nx, cy + 1, nz, cp - 1)
                    }
                    if (world.getBlock(nx, cy - 1, nz) == BlockType.REDSTONE_WIRE && !world.getBlock(nx, cy, nz).isSolid) {
                        enqueue(nx, cy - 1, nz, cp - 1)
                    }
                }
            }
        }

        lastWorldVersion = world.version
        lastClockPulse = clockPulseOn
    }

    private fun hasAdjacentSource(world: VoxelWorld, x: Int, y: Int, z: Int): Boolean {
        val dirs = arrayOf(
            intArrayOf(1, 0, 0), intArrayOf(-1, 0, 0),
            intArrayOf(0, 1, 0), intArrayOf(0, -1, 0),
            intArrayOf(0, 0, 1), intArrayOf(0, 0, -1)
        )
        for (d in dirs) {
            val nb = world.getBlock(x + d[0], y + d[1], z + d[2])
            if (nb == BlockType.LEVER_ON || nb == BlockType.REDSTONE_TORCH || nb == BlockType.REDSTONE_BLOCK) {
                return true
            }
            if (nb == BlockType.REDSTONE_WIRE && prevPower[idx(x + d[0], y + d[1], z + d[2])] > 0) {
                return true
            }
        }
        return false
    }

    fun step(world: VoxelWorld, dt: Float): RedstoneStepEvents {
        val clampedDt = dt.coerceIn(0f, 0.05f)
        enginePhase += clampedDt * 4.2f
        clockTimer += clampedDt
        if (clockTimer >= 0.75f) {
            clockTimer = 0f
            clockPulseOn = !clockPulseOn
        }

        if (lastWorldVersion != world.version || lastClockPulse != clockPulseOn) {
            recompute(world)
        }

        var pistonMoved = false
        var enginePulsed = false
        val tntList = mutableListOf<Triple<Int, Int, Int>>()
        val extracted = mutableListOf<ExtractedBlock>()
        val particles = mutableListOf<BlockParticle>()

        for (x in WORLD_MIN_X..WORLD_MAX_X) {
            for (z in WORLD_MIN_Z..WORLD_MAX_Z) {
                for (y in WORLD_MIN_Y..WORLD_MAX_Y) {
                    val b = world.getBlock(x, y, z)
                    val i = idx(x, y, z)
                    val nowPow = power[i] > 0
                    val wasPow = prevPower[i] > 0

                    when (b) {
                        BlockType.TNT -> {
                            if (nowPow) {
                                tntList.add(Triple(x, y, z))
                            }
                        }

                        BlockType.PISTON -> {
                            if (nowPow && !wasPow) {
                                if (pushColumnUp(world, x, y + 1, z)) {
                                    pistonMoved = true
                                    particles.add(
                                        BlockParticle(
                                            x + 0.5f, y + 1.05f, z + 0.5f,
                                            0f, 1.4f, 0f,
                                            Color(0xFFD59B), 0.55f, 0.09f
                                        )
                                    )
                                }
                            } else if (!nowPow && wasPow) {
                                if (retractColumnDown(world, x, y + 1, z)) {
                                    pistonMoved = true
                                }
                            }
                        }

                        BlockType.REDSTONE_ENGINE -> {
                            if (nowPow) {
                                engineHeat[i] = (engineHeat[i] + clampedDt * 0.14f).coerceAtMost(1f)
                                engineCycleTimer[i] += clampedDt
                                val interval = (1.35f - engineHeat[i] * 0.72f).coerceAtLeast(0.48f)
                                if (engineCycleTimer[i] >= interval) {
                                    engineCycleTimer[i] = 0f
                                    enginePulsed = true
                                    engineCyclesDone[i]++
                                    val stage = getEngineStage(x, y, z)
                                    val sparkColor = when (stage) {
                                        3 -> Color(0xFFFF3333)
                                        2 -> Color(0xFFFF9800)
                                        1 -> Color(0xFF4CAF50)
                                        else -> Color(0xFF4FC3F7)
                                    }
                                    particles.add(
                                        BlockParticle(
                                            x + 0.5f, y + 1.05f, z + 0.5f,
                                            (x % 3 - 1) * 0.4f, 2.2f, (z % 3 - 1) * 0.4f,
                                            sparkColor, 0.65f, 0.08f
                                        )
                                    )

                                    // Engine Quarry / Resource Extractor: mines block placed directly on top after 3 cycles!
                                    val topBlock = world.getBlock(x, y + 1, z)
                                    if (topBlock != BlockType.AIR &&
                                        topBlock != BlockType.BEDROCK &&
                                        topBlock != BlockType.WATER &&
                                        topBlock != BlockType.LAVA &&
                                        topBlock != BlockType.REDSTONE_ENGINE &&
                                        engineCyclesDone[i] % 3 == 0
                                    ) {
                                        if (world.setBlock(x, y + 1, z, BlockType.AIR)) {
                                            extracted.add(ExtractedBlock(topBlock, x, y + 1, z))
                                            particles.add(
                                                BlockParticle(
                                                    x + 0.5f, y + 1.4f, z + 0.5f,
                                                    0.3f, 2.8f, -0.3f,
                                                    topBlock.topColor, 0.8f, 0.11f
                                                )
                                            )
                                        }
                                    }
                                }
                            } else {
                                engineHeat[i] = (engineHeat[i] - clampedDt * 0.25f).coerceAtLeast(0f)
                                engineCycleTimer[i] = 0f
                            }
                        }

                        else -> {
                            engineHeat[i] = 0f
                        }
                    }
                }
            }
        }

        // Sync prevPower after edge transitions are processed
        System.arraycopy(power, 0, prevPower, 0, totalCells)

        return RedstoneStepEvents(
            pistonMoved = pistonMoved,
            enginePulsed = enginePulsed,
            tntIgnitions = tntList,
            extractedBlocks = extracted,
            particles = particles
        )
    }

    private fun pushColumnUp(world: VoxelWorld, x: Int, startY: Int, z: Int): Boolean {
        if (startY > WORLD_MAX_Y) return false
        val first = world.getBlock(x, startY, z)
        if (first == BlockType.AIR) return false
        var topY = startY
        while (topY < WORLD_MAX_Y && world.getBlock(x, topY, z) != BlockType.AIR) {
            val b = world.getBlock(x, topY, z)
            if (b == BlockType.BEDROCK || b == BlockType.PISTON || topY - startY >= 3) return false
            topY++
        }
        if (world.getBlock(x, topY, z) != BlockType.AIR) return false
        for (y in topY downTo startY + 1) {
            world.setBlock(x, y, z, world.getBlock(x, y - 1, z))
        }
        world.setBlock(x, startY, z, BlockType.AIR)
        return true
    }

    private fun retractColumnDown(world: VoxelWorld, x: Int, startY: Int, z: Int): Boolean {
        if (startY + 1 > WORLD_MAX_Y) return false
        if (world.getBlock(x, startY, z) != BlockType.AIR) return false
        val above = world.getBlock(x, startY + 1, z)
        if (above == BlockType.AIR || above == BlockType.BEDROCK || above == BlockType.WATER || above == BlockType.LAVA) return false
        world.setBlock(x, startY, z, above)
        world.setBlock(x, startY + 1, z, BlockType.AIR)
        return true
    }
}
