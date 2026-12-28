package com.example.engine

import androidx.compose.ui.graphics.Color
import com.example.data.BlockType
import com.example.data.WorldTemplate
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Local-space 3D quad belonging to a reusable procedural prefab mesh.
 * Normal vector is used for directional sunlight/moonlight shading on every rotated instance.
 */
data class InstanceMeshQuad(
    val x0: Float, val y0: Float, val z0: Float,
    val x1: Float, val y1: Float, val z1: Float,
    val x2: Float, val y2: Float, val z2: Float,
    val x3: Float, val y3: Float, val z3: Float,
    val nx: Float, val ny: Float, val nz: Float,
    val color: Color,
    val emissive: Boolean = false
)

class InstanceMesh(val quads: Array<InstanceMeshQuad>)

/**
 * Deterministic, zero-allocation Procedural Instancing engine.
 * Combines:
 *  1) Reusable 3D prefab mesh templates (Oak trees, Pine trees, Boulders, Mushrooms, Watchtowers, Sky Islands).
 *  2) Infinite-feeling horizon ring instancing outside the playable 28x28 chunk.
 *  3) Close-range animated foliage blades, wildflowers, cattails, pebbles, shells, snow frost,
 *     hanging canopy fronds, water caustics, embers, and night fireflies.
 */
object ProceduralInstancer {

    fun interface QuadEmitter {
        fun emit(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            color: Color,
            emissive: Boolean
        )
    }

    fun interface MeshInstanceEmitter {
        fun emitMesh(
            mesh: InstanceMesh,
            worldX: Float,
            worldY: Float,
            worldZ: Float,
            scaleX: Float,
            scaleY: Float,
            scaleZ: Float,
            yaw: Float,
            tintFactor: Float
        )
    }

    // --- Reusable 3D Prefab Mesh Catalog ---

    private fun buildBoxQuads(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        topCol: Color,
        sideCol: Color,
        botCol: Color,
        includeBottom: Boolean = false,
        emissive: Boolean = false
    ): List<InstanceMeshQuad> {
        val list = ArrayList<InstanceMeshQuad>(6)
        // Top (+Y)
        list.add(InstanceMeshQuad(x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, 0f, 1f, 0f, topCol, emissive))
        if (includeBottom) {
            list.add(InstanceMeshQuad(x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0, 0f, -1f, 0f, botCol, emissive))
        }
        // North (-Z)
        list.add(InstanceMeshQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, -1f, sideCol, emissive))
        // South (+Z)
        list.add(InstanceMeshQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, 1f, sideCol, emissive))
        // East (+X)
        list.add(InstanceMeshQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1f, 0f, 0f, sideCol, emissive))
        // West (-X)
        list.add(InstanceMeshQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1f, 0f, 0f, sideCol, emissive))
        return list
    }

    val MESH_GRASS_COLUMN: InstanceMesh by lazy {
        val quads = ArrayList<InstanceMeshQuad>(12)
        // Grass cap (top 0.65m) + Stone/Dirt skirt
        quads.addAll(buildBoxQuads(-1f, -0.5f, -1f, 1f, 0f, 1f, Color(0xFF5FB542), Color(0xFF795437), Color(0xFF555A60)))
        quads.addAll(buildBoxQuads(-1f, -4f, -1f, 1f, -0.5f, 1f, Color(0xFF72787E), Color(0xFF6B7177), Color(0xFF494E53)))
        InstanceMesh(quads.toTypedArray())
    }

    val MESH_WATER_PATCH: InstanceMesh by lazy {
        val q = InstanceMeshQuad(-1f, 0f, -1f, 1f, 0f, -1f, 1f, 0f, 1f, -1f, 0f, 1f, 0f, 1f, 0f, Color(0xBF3181D2), false)
        InstanceMesh(arrayOf(q))
    }

    val MESH_OAK_TREE: InstanceMesh by lazy {
        val quads = ArrayList<InstanceMeshQuad>(18)
        // Trunk
        quads.addAll(buildBoxQuads(-0.42f, 0f, -0.42f, 0.42f, 3.2f, 0.42f, Color(0xFF8E683D), Color(0xFF6B4B2C), Color(0xFF5B3D20)))
        // Lower canopy
        quads.addAll(buildBoxQuads(-1.85f, 2.5f, -1.85f, 1.85f, 4.4f, 1.85f, Color(0xFF4CA332), Color(0xFF398324), Color(0xFF285F19), includeBottom = true))
        // Upper crown
        quads.addAll(buildBoxQuads(-1.15f, 4.4f, -1.15f, 1.15f, 5.6f, 1.15f, Color(0xFF5AB63D), Color(0xFF44942D), Color(0xFF2E6B1E), includeBottom = false))
        InstanceMesh(quads.toTypedArray())
    }

    val MESH_PINE_TREE: InstanceMesh by lazy {
        val quads = ArrayList<InstanceMeshQuad>(24)
        quads.addAll(buildBoxQuads(-0.36f, 0f, -0.36f, 0.36f, 2.6f, 0.36f, Color(0xFF6E4E2E), Color(0xFF533920), Color(0xFF422C18)))
        quads.addAll(buildBoxQuads(-1.7f, 2.0f, -1.7f, 1.7f, 3.5f, 1.7f, Color(0xFF2E6C2A), Color(0xFF235620), Color(0xFF1A4217), includeBottom = true))
        quads.addAll(buildBoxQuads(-1.25f, 3.5f, -1.25f, 1.25f, 5.0f, 1.25f, Color(0xFF367A30), Color(0xFF286324), Color(0xFF1E4C1B), includeBottom = true))
        quads.addAll(buildBoxQuads(-0.72f, 5.0f, -0.72f, 0.72f, 6.4f, 0.72f, Color(0xFF438D3C), Color(0xFF33732D), Color(0xFF255920), includeBottom = true))
        InstanceMesh(quads.toTypedArray())
    }

    val MESH_BOULDER: InstanceMesh by lazy {
        val quads = ArrayList<InstanceMeshQuad>(12)
        quads.addAll(buildBoxQuads(-0.68f, 0f, -0.58f, 0.68f, 0.62f, 0.58f, Color(0xFF83898F), Color(0xFF6C7278), Color(0xFF52575D)))
        quads.addAll(buildBoxQuads(-0.38f, 0.62f, -0.35f, 0.42f, 0.96f, 0.36f, Color(0xFF91979D), Color(0xFF787E84), Color(0xFF5A5F65)))
        InstanceMesh(quads.toTypedArray())
    }

    val MESH_WATCHTOWER: InstanceMesh by lazy {
        val quads = ArrayList<InstanceMeshQuad>(18)
        quads.addAll(buildBoxQuads(-1.1f, 0f, -1.1f, 1.1f, 5.5f, 1.1f, Color(0xFF7A8086), Color(0xFF666C72), Color(0xFF4D5258)))
        quads.addAll(buildBoxQuads(-1.35f, 5.5f, -1.35f, 1.35f, 6.4f, 1.35f, Color(0xFF9E4637), Color(0xFF87392D), Color(0xFF555A60), includeBottom = true))
        quads.addAll(buildBoxQuads(-0.35f, 6.4f, -0.35f, 0.35f, 7.1f, 0.35f, Color(0xFFFFF59D), Color(0xFFFFB74D), Color(0xFF8D6035), emissive = true))
        InstanceMesh(quads.toTypedArray())
    }

    val MESH_SKY_ISLAND: InstanceMesh by lazy {
        val quads = ArrayList<InstanceMeshQuad>(18)
        quads.addAll(buildBoxQuads(-1.8f, 0f, -1.8f, 1.8f, 0.7f, 1.8f, Color(0xFF5FB542), Color(0xFF795437), Color(0xFF593B24), includeBottom = true))
        quads.addAll(buildBoxQuads(-1.2f, -1.2f, -1.2f, 1.2f, 0f, 1.2f, Color(0xFF767C82), Color(0xFF686E74), Color(0xFF4D5258), includeBottom = true))
        // Mini tree on top
        quads.addAll(buildBoxQuads(-0.22f, 0.7f, -0.22f, 0.22f, 2.2f, 0.22f, Color(0xFF8E683D), Color(0xFF6B4B2C), Color(0xFF5B3D20)))
        quads.addAll(buildBoxQuads(-0.95f, 1.9f, -0.95f, 0.95f, 3.2f, 0.95f, Color(0xFF4CA332), Color(0xFF398324), Color(0xFF285F19), includeBottom = true))
        InstanceMesh(quads.toTypedArray())
    }

    val MESH_RED_MUSHROOM: InstanceMesh by lazy {
        val quads = ArrayList<InstanceMeshQuad>(12)
        // Stalk
        quads.addAll(buildBoxQuads(-0.045f, 0f, -0.045f, 0.045f, 0.14f, 0.045f, Color(0xFFEAE5DA), Color(0xFFD6CFC2), Color(0xFFB5AE9F)))
        // Red cap
        quads.addAll(buildBoxQuads(-0.11f, 0.14f, -0.11f, 0.11f, 0.23f, 0.11f, Color(0xFFD9362E), Color(0xFFB82922), Color(0xFF9C201A), includeBottom = true))
        InstanceMesh(quads.toTypedArray())
    }

    val MESH_PEBBLE_CLUSTER: InstanceMesh by lazy {
        val quads = ArrayList<InstanceMeshQuad>(10)
        quads.addAll(buildBoxQuads(-0.08f, 0f, -0.06f, 0.08f, 0.05f, 0.06f, Color(0xFF8E949A), Color(0xFF70767C), Color(0xFF555A60)))
        quads.addAll(buildBoxQuads(0.05f, 0f, 0.03f, 0.14f, 0.035f, 0.11f, Color(0xFF7F858B), Color(0xFF63696F), Color(0xFF4B5055)))
        InstanceMesh(quads.toTypedArray())
    }

    private val GRASS_COLORS = arrayOf(
        Color(0xFF4BA031),
        Color(0xFF5FB841),
        Color(0xFF72CA50),
        Color(0xFF81D85E)
    )

    private val WILDFLOWER_COLORS = arrayOf(
        Color(0xFFFFF394), // Buttercup
        Color(0xFFF5F8FA), // Daisy
        Color(0xFF90CAF9)  // Cornflower
    )

    fun hash3(x: Int, y: Int, z: Int, salt: Int = 0): Int {
        var h = (x * 73856093) xor (y * 19349663) xor (z * 83492791) xor (salt * 1442695041)
        h = (h xor (h ushr 13)) * 1274126177
        return (h xor (h ushr 16)) and 0x7FFFFFFF
    }

    private fun hashFloat(x: Int, y: Int, z: Int, salt: Int): Float {
        return (hash3(x, y, z, salt) and 0xFFFF) / 65535f
    }

    private fun terrainHeightAt(x: Int, z: Int, seedHash: Long): Float {
        val phase = ((seedHash and 0xFFL).toFloat()) * 0.05f
        val h1 = sin((x * 0.24f) + phase) * cos((z * 0.24f) - phase)
        val h2 = sin((x + z) * 0.16f + phase) * 0.5f
        return (4.4f + h1 * 1.8f + h2 * 1.1f).coerceIn(2f, 9f)
    }

    /**
     * Procedurally instances distant horizon terrain, trees, boulders, towers, and sky islands
     * outside the 28x28 playable chunk using reusable 3D InstanceMesh templates.
     */
    fun emitHorizonInstances(
        template: WorldTemplate,
        seedHash: Long,
        camX: Float,
        camZ: Float,
        fx: Float,
        fz: Float,
        maxDist: Float,
        meshEmitter: MeshInstanceEmitter
    ) {
        val outerMinX = WORLD_MIN_X - 18
        val outerMaxX = WORLD_MAX_X + 18
        val outerMinZ = WORLD_MIN_Z - 18
        val outerMaxZ = WORLD_MAX_Z + 18
        val maxOuterDistSq = (maxDist + 20f) * (maxDist + 20f)

        var gx = outerMinX
        while (gx <= outerMaxX) {
            var gz = outerMinZ
            while (gz <= outerMaxZ) {
                // Skip interior playable voxel grid (-14..13)
                if (gx in WORLD_MIN_X..WORLD_MAX_X && gz in WORLD_MIN_Z..WORLD_MAX_Z) {
                    gz += 2
                    continue
                }
                val cx = gx + 1f
                val cz = gz + 1f
                val dx = cx - camX
                val dz = cz - camZ
                val distSq = dx * dx + dz * dz
                if (distSq > maxOuterDistSq || dx * fx + dz * fz < -4.5f) {
                    gz += 2
                    continue
                }

                val h = hash3(gx, 0, gz, (seedHash and 0xFFFFL).toInt())
                when (template) {
                    WorldTemplate.SKYBLOCK -> {
                        // Sparse floating procedural sky-islands in the horizon void
                        if (gx % 6 == 0 && gz % 6 == 0 && h % 5 <= 1) {
                            val islandY = 4.5f + (h % 6)
                            val sc = 0.75f + (h % 4) * 0.18f
                            meshEmitter.emitMesh(
                                MESH_SKY_ISLAND,
                                cx, islandY, cz,
                                sc, sc, sc,
                                (h % 628) * 0.01f,
                                0.96f
                            )
                        }
                    }

                    WorldTemplate.CASTLE -> {
                        val baseH = if (abs(gx) > 16 || abs(gz) > 16) terrainHeightAt(gx, gz, seedHash) else 4.5f
                        meshEmitter.emitMesh(MESH_GRASS_COLUMN, cx, baseH, cz, 1.0f, 1.0f, 1.0f, 0f, 0.96f)
                        if (gx % 4 == 0 && gz % 4 == 0) {
                            when {
                                h % 11 == 0 -> meshEmitter.emitMesh(MESH_WATCHTOWER, cx, baseH, cz, 0.95f, 0.95f + (h % 3) * 0.12f, 0.95f, 0f, 1.0f)
                                h % 4 == 0 -> meshEmitter.emitMesh(MESH_PINE_TREE, cx, baseH, cz, 0.85f, 0.9f + (h % 3) * 0.18f, 0.85f, (h % 314) * 0.01f, 0.95f)
                                h % 7 == 0 -> meshEmitter.emitMesh(MESH_BOULDER, cx, baseH, cz, 0.9f, 0.85f, 0.9f, (h % 314) * 0.02f, 0.92f)
                            }
                        }
                    }

                    WorldTemplate.PLAINS -> {
                        val baseH = 4.2f + ((h % 3) * 0.25f)
                        meshEmitter.emitMesh(MESH_GRASS_COLUMN, cx, baseH, cz, 1.0f, 1.0f, 1.0f, 0f, 0.98f)
                        if (gx % 4 == 0 && gz % 4 == 0) {
                            if (h % 5 == 0) {
                                meshEmitter.emitMesh(MESH_OAK_TREE, cx, baseH, cz, 0.9f, 0.85f + (h % 4) * 0.12f, 0.9f, (h % 314) * 0.01f, 0.96f)
                            } else if (h % 9 == 0) {
                                meshEmitter.emitMesh(MESH_BOULDER, cx, baseH, cz, 0.8f, 0.75f, 0.8f, (h % 314) * 0.02f, 0.94f)
                            }
                        }
                    }

                    WorldTemplate.VALLEY -> {
                        val baseH = terrainHeightAt(gx, gz, seedHash)
                        val waterLevel = 3.2f
                        if (baseH <= waterLevel) {
                            meshEmitter.emitMesh(MESH_WATER_PATCH, cx, waterLevel, cz, 1.0f, 1.0f, 1.0f, 0f, 1.0f)
                        } else {
                            meshEmitter.emitMesh(MESH_GRASS_COLUMN, cx, baseH, cz, 1.0f, 1.0f, 1.0f, 0f, 0.97f)
                            if (gx % 4 == 0 && gz % 4 == 0) {
                                when {
                                    h % 5 == 0 -> meshEmitter.emitMesh(MESH_OAK_TREE, cx, baseH, cz, 0.88f, 0.85f + (h % 3) * 0.15f, 0.88f, (h % 314) * 0.01f, 0.96f)
                                    h % 5 == 2 -> meshEmitter.emitMesh(MESH_PINE_TREE, cx, baseH, cz, 0.84f, 0.90f + (h % 3) * 0.16f, 0.84f, (h % 314) * 0.01f, 0.94f)
                                    h % 11 == 0 -> meshEmitter.emitMesh(MESH_BOULDER, cx, baseH, cz, 0.85f, 0.80f, 0.85f, (h % 314) * 0.02f, 0.92f)
                                }
                            }
                        }
                    }
                }
                gz += 2
            }
            gx += 2
        }
    }

    /**
     * Emits deterministic close-range procedural instanced props (3D grass tufts, wildflowers,
     * shoreline reeds, 3D mushrooms, 3D pebble clusters, hanging canopy leaves, caustics, and night fireflies).
     */
    fun emitBlockInstances(
        block: BlockType,
        bx: Int,
        by: Int,
        bz: Int,
        above: BlockType,
        below: BlockType,
        hasWaterNeighbor: Boolean,
        horizDistSq: Float,
        isDay: Boolean,
        isPowered: Boolean,
        engineStage: Int,
        time: Float,
        emitter: QuadEmitter,
        meshEmitter: MeshInstanceEmitter
    ) {
        val dayScale = if (isDay) 1.0f else 0.48f

        when (block) {
            BlockType.GRASS -> {
                if (above == BlockType.AIR && horizDistSq < 88f) {
                    val h0 = hash3(bx, by, bz, 1)
                    // 70% of grass tiles get 1..3 instanced swaying 3D grass blades
                    if (h0 % 10 < 7) {
                        val bladeCount = if (horizDistSq < 36f) (1 + (h0 % 3)) else 1
                        val wind = sin(time * 2.2f + bx * 0.65f + bz * 0.45f) * 0.07f
                        for (i in 0 until bladeCount) {
                            val ox = 0.16f + hashFloat(bx, by, bz, 10 + i * 3) * 0.68f
                            val oz = 0.16f + hashFloat(bx, by, bz, 20 + i * 3) * 0.68f
                            val bh = 0.15f + hashFloat(bx, by, bz, 30 + i * 3) * 0.19f
                            val bw = 0.06f + hashFloat(bx, by, bz, 40 + i) * 0.03f
                            val yaw = hashFloat(bx, by, bz, 50 + i) * 3.14159f
                            val dx = cos(yaw) * bw
                            val dz = sin(yaw) * bw
                            val col = shade(GRASS_COLORS[(h0 + i) and 3], dayScale)
                            val px = bx + ox
                            val py = by + 1.0f
                            val pz = bz + oz
                            emitter.emit(
                                px - dx, py, pz - dz,
                                px + dx, py, pz + dz,
                                px + dx + wind, py + bh, pz + dz + wind * 0.5f,
                                px - dx + wind, py + bh, pz - dz + wind * 0.5f,
                                col,
                                false
                            )
                        }
                    }

                    // Shoreline cattail reeds next to water
                    if (hasWaterNeighbor && horizDistSq < 64f && h0 % 3 == 0) {
                        val wind = sin(time * 2.0f + bx * 0.4f + bz * 0.6f) * 0.07f
                        val ox = 0.3f + hashFloat(bx, by, bz, 81) * 0.4f
                        val oz = 0.3f + hashFloat(bx, by, bz, 82) * 0.4f
                        val px = bx + ox
                        val py = by + 1.0f
                        val pz = bz + oz
                        emitter.emit(
                            px - 0.03f, py, pz,
                            px + 0.03f, py, pz,
                            px + 0.03f + wind, py + 0.62f, pz + wind * 0.3f,
                            px - 0.03f + wind, py + 0.62f, pz + wind * 0.3f,
                            shade(Color(0xFF4F8E30), dayScale),
                            false
                        )
                        emitter.emit(
                            px - 0.045f + wind * 0.8f, py + 0.42f, pz + wind * 0.25f,
                            px + 0.045f + wind * 0.8f, py + 0.42f, pz + wind * 0.25f,
                            px + 0.045f + wind, py + 0.58f, pz + wind * 0.3f,
                            px - 0.045f + wind, py + 0.58f, pz + wind * 0.3f,
                            shade(Color(0xFF6B3F22), dayScale),
                            false
                        )
                    }

                    // 3D Instanced Red Mushrooms on select grass tiles
                    if (horizDistSq < 46f && h0 % 23 == 0) {
                        val ox = 0.28f + hashFloat(bx, by, bz, 91) * 0.44f
                        val oz = 0.28f + hashFloat(bx, by, bz, 92) * 0.44f
                        meshEmitter.emitMesh(
                            MESH_RED_MUSHROOM,
                            bx + ox, by + 1.0f, bz + oz,
                            1f, 0.9f + (h0 % 3) * 0.15f, 1f,
                            (h0 % 628) * 0.01f,
                            dayScale
                        )
                    } else if (horizDistSq < 42f && h0 % 11 == 0) {
                        // Sparse tiny procedural clover/wildflowers
                        val ox = 0.28f + hashFloat(bx, by, bz, 71) * 0.44f
                        val oz = 0.28f + hashFloat(bx, by, bz, 72) * 0.44f
                        val wind = sin(time * 2.1f + bx * 0.5f + bz * 0.6f) * 0.045f
                        val cx = bx + ox + wind
                        val cy = by + 1.09f
                        val cz = bz + oz
                        val r = 0.065f
                        val petal = shade(WILDFLOWER_COLORS[h0 % WILDFLOWER_COLORS.size], dayScale)
                        emitter.emit(
                            bx + ox - 0.015f, by + 1.0f, bz + oz,
                            bx + ox + 0.015f, by + 1.0f, bz + oz,
                            cx + 0.015f, cy, cz,
                            cx - 0.015f, cy, cz,
                            shade(GRASS_COLORS[0], dayScale),
                            false
                        )
                        emitter.emit(
                            cx - r, cy, cz - r,
                            cx + r, cy, cz - r,
                            cx + r, cy + 0.02f, cz + r,
                            cx - r, cy + 0.02f, cz + r,
                            petal,
                            false
                        )
                    }

                    // Drifting glowing fireflies above grass at night!
                    if (!isDay && horizDistSq < 64f && h0 % 17 == 0) {
                        val fPhase = time * 1.3f + (h0 % 100) * 0.1f
                        val fxPos = bx + 0.5f + sin(fPhase) * 0.35f
                        val fyPos = by + 1.45f + sin(fPhase * 1.7f) * 0.25f
                        val fzPos = bz + 0.5f + cos(fPhase * 0.9f) * 0.35f
                        val glow = (0.45f + 0.55f * (0.5f + 0.5f * sin(fPhase * 2.5f))).coerceIn(0f, 1f)
                        val s = 0.04f
                        emitter.emit(
                            fxPos - s, fyPos - s, fzPos,
                            fxPos + s, fyPos - s, fzPos,
                            fxPos + s, fyPos + s, fzPos,
                            fxPos - s, fyPos + s, fzPos,
                            Color(0xFFD4FF54).copy(alpha = glow),
                            true
                        )
                    }
                }
            }

            BlockType.TALL_GRASS -> {
                if (horizDistSq < 110f) {
                    val wind = sin(time * 2.4f + bx * 0.7f + bz * 0.5f) * 0.11f
                    val bladeCount = if (horizDistSq < 48f) 5 else 3
                    for (i in 0 until bladeCount) {
                        val ox = 0.22f + hashFloat(bx, by, bz, 100 + i) * 0.56f
                        val oz = 0.22f + hashFloat(bx, by, bz, 120 + i) * 0.56f
                        val bh = 0.45f + hashFloat(bx, by, bz, 140 + i) * 0.36f
                        val bw = 0.09f
                        val yaw = i * 0.68f + hashFloat(bx, by, bz, 160 + i) * 0.4f
                        val dx = cos(yaw) * bw
                        val dz = sin(yaw) * bw
                        val px = bx + ox
                        val py = by.toFloat()
                        val pz = bz + oz
                        val col = shade(GRASS_COLORS[(i + (bx xor bz)) and 3], dayScale)
                        emitter.emit(
                            px - dx, py, pz - dz,
                            px + dx, py, pz + dz,
                            px + dx + wind, py + bh, pz + dz + wind * 0.6f,
                            px - dx + wind, py + bh, pz - dz + wind * 0.6f,
                            col,
                            false
                        )
                    }
                }
            }

            BlockType.RED_FLOWER -> {
                if (horizDistSq < 110f) {
                    val wind = sin(time * 2.1f + bx * 0.55f + bz * 0.6f) * 0.07f
                    val px = bx + 0.5f
                    val py = by.toFloat()
                    val pz = bz + 0.5f
                    val stemCol = shade(Color(0xFF3E8E27), dayScale)
                    emitter.emit(
                        px - 0.03f, py, pz,
                        px + 0.03f, py, pz,
                        px + 0.03f + wind, py + 0.56f, pz + wind * 0.4f,
                        px - 0.03f + wind, py + 0.56f, pz + wind * 0.4f,
                        stemCol,
                        false
                    )
                    emitter.emit(
                        px, py, pz - 0.03f,
                        px, py, pz + 0.03f,
                        px + wind, py + 0.56f, pz + 0.03f + wind * 0.4f,
                        px + wind, py + 0.56f, pz - 0.03f + wind * 0.4f,
                        stemCol,
                        false
                    )
                    val topX = px + wind
                    val topY = py + 0.56f
                    val topZ = pz + wind * 0.4f
                    val r = 0.16f
                    val petalCol = shade(Color(0xFFE53935), dayScale)
                    emitter.emit(
                        topX - r, topY, topZ - r,
                        topX + r, topY, topZ - r,
                        topX + r, topY + 0.08f, topZ + r,
                        topX - r, topY + 0.08f, topZ + r,
                        petalCol,
                        false
                    )
                    emitter.emit(
                        topX - r * 0.35f, topY + 0.09f, topZ - r * 0.35f,
                        topX + r * 0.35f, topY + 0.09f, topZ - r * 0.35f,
                        topX + r * 0.35f, topY + 0.10f, topZ + r * 0.35f,
                        topX - r * 0.35f, topY + 0.10f, topZ + r * 0.35f,
                        shade(Color(0xFF212121), dayScale),
                        false
                    )
                }
            }

            BlockType.STONE, BlockType.COBBLESTONE -> {
                if (above == BlockType.AIR && horizDistSq < 52f) {
                    val h = hash3(bx, by, bz, 201)
                    if (h % 6 == 0) {
                        val ox = 0.25f + hashFloat(bx, by, bz, 210) * 0.50f
                        val oz = 0.25f + hashFloat(bx, by, bz, 220) * 0.50f
                        meshEmitter.emitMesh(
                            MESH_PEBBLE_CLUSTER,
                            bx + ox, by + 1.0f, bz + oz,
                            0.9f + (h % 3) * 0.15f, 1f, 0.9f + (h % 2) * 0.2f,
                            (h % 314) * 0.02f,
                            dayScale
                        )
                    }
                }
            }

            BlockType.SAND -> {
                if (above == BlockType.AIR && horizDistSq < 56f) {
                    val h = hash3(bx, by, bz, 301)
                    if (h % 4 == 0) {
                        val ox = 0.22f + hashFloat(bx, by, bz, 310) * 0.56f
                        val oz = 0.22f + hashFloat(bx, by, bz, 320) * 0.56f
                        val r = 0.055f
                        val px = bx + ox
                        val py = by + 1.008f
                        val pz = bz + oz
                        val shellCol = shade(Color(0xFFF6ECD1), dayScale)
                        emitter.emit(
                            px - r, py, pz - r * 0.7f,
                            px + r, py, pz - r * 0.7f,
                            px + r * 0.6f, py + 0.015f, pz + r * 0.7f,
                            px - r * 0.6f, py + 0.015f, pz + r * 0.7f,
                            shellCol,
                            false
                        )
                    }
                }
            }

            BlockType.LEAVES -> {
                if (below == BlockType.AIR && horizDistSq < 84f) {
                    val h = hash3(bx, by, bz, 401)
                    if (h % 3 == 0) {
                        val sway = sin(time * 1.8f + bx * 0.5f + bz * 0.5f) * 0.04f
                        val ox = 0.25f + hashFloat(bx, by, bz, 410) * 0.5f
                        val oz = 0.25f + hashFloat(bx, by, bz, 420) * 0.5f
                        val drop = 0.14f + hashFloat(bx, by, bz, 430) * 0.12f
                        val px = bx + ox
                        val py = by.toFloat()
                        val pz = bz + oz
                        val col = shade(Color(0xFF397F24), dayScale)
                        emitter.emit(
                            px - 0.10f, py, pz,
                            px + 0.10f, py, pz,
                            px + 0.08f + sway, py - drop, pz + sway * 0.5f,
                            px - 0.08f + sway, py - drop, pz + sway * 0.5f,
                            col,
                            false
                        )
                    }
                }
            }

            BlockType.WATER -> {
                if (above == BlockType.AIR && horizDistSq < 88f) {
                    val h = hash3(bx, by, bz, 501)
                    val phase = time * 1.6f + (h % 100) * 0.06f
                    val drift = sin(phase) * 0.18f
                    val py = by + 1.005f
                    val cx = bx + 0.5f + drift
                    val cz = bz + 0.5f + cos(phase * 0.8f) * 0.14f
                    val alpha = (0.18f + 0.14f * (0.5f + 0.5f * sin(phase * 1.4f))) * (if (isDay) 1f else 0.55f)
                    val glint = Color(0xFFD9F4FF).copy(alpha = alpha)
                    emitter.emit(
                        cx - 0.18f, py, cz - 0.04f,
                        cx + 0.18f, py, cz - 0.04f,
                        cx + 0.18f, py, cz + 0.04f,
                        cx - 0.18f, py, cz + 0.04f,
                        glint,
                        true
                    )
                }
            }

            BlockType.TORCH_BLOCK, BlockType.LAVA, BlockType.REDSTONE_ENGINE, BlockType.REDSTONE_TORCH -> {
                val active = block != BlockType.REDSTONE_ENGINE || engineStage > 0 || isPowered
                if (active && horizDistSq < 90f) {
                    val sparkCount = when {
                        block == BlockType.REDSTONE_ENGINE && engineStage >= 2 -> 2
                        block == BlockType.LAVA -> 2
                        else -> 1
                    }
                    for (i in 0 until sparkCount) {
                        val speed = if (block == BlockType.REDSTONE_ENGINE) 0.7f + engineStage * 0.35f else 0.55f
                        val rawT = (time * speed + hashFloat(bx, by, bz, 600 + i)) % 1.0f
                        val lift = rawT * 0.65f
                        val ox = 0.5f + sin(rawT * 6.28f + i) * 0.16f
                        val oz = 0.5f + cos(rawT * 6.28f + i) * 0.16f
                        val s = 0.045f * (1f - rawT * 0.5f)
                        val px = bx + ox
                        val py = by + 0.85f + lift
                        val pz = bz + oz
                        val sparkColor = when (block) {
                            BlockType.REDSTONE_TORCH -> Color(0xFFFF4D4D)
                            BlockType.REDSTONE_ENGINE -> when (engineStage) {
                                1 -> Color(0xFF76FF76)
                                2 -> Color(0xFFFFB74D)
                                3 -> Color(0xFFFF5252)
                                else -> Color(0xFF81D4FA)
                            }
                            else -> Color(0xFFFFCC4D)
                        }.copy(alpha = (1f - rawT).coerceIn(0f, 0.9f))
                        emitter.emit(
                            px - s, py - s, pz,
                            px + s, py - s, pz,
                            px + s, py + s, pz,
                            px - s, py + s, pz,
                            sparkColor,
                            true
                        )
                    }
                }
            }

            BlockType.SNOW -> {
                if (above == BlockType.AIR && horizDistSq < 56f) {
                    val h = hash3(bx, by, bz, 701)
                    if (h % 4 == 0) {
                        val shimmer = 0.45f + 0.45f * sin(time * 3.0f + (h % 20))
                        val ox = 0.2f + hashFloat(bx, by, bz, 710) * 0.6f
                        val oz = 0.2f + hashFloat(bx, by, bz, 720) * 0.6f
                        val py = by + 1.007f
                        val s = 0.04f
                        emitter.emit(
                            bx + ox - s, py, bz + oz - s,
                            bx + ox + s, py, bz + oz - s,
                            bx + ox + s, py, bz + oz + s,
                            bx + ox - s, py, bz + oz + s,
                            Color.White.copy(alpha = shimmer * dayScale),
                            true
                        )
                    }
                }
            }

            else -> Unit
        }
    }

    private fun shade(c: Color, factor: Float): Color = Color(
        red = (c.red * factor).coerceIn(0f, 1f),
        green = (c.green * factor).coerceIn(0f, 1f),
        blue = (c.blue * factor).coerceIn(0f, 1f),
        alpha = c.alpha
    )
}
