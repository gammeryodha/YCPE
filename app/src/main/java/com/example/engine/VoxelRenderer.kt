package com.example.engine

import android.graphics.Matrix
import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import com.example.data.BlockType
import com.example.data.FoodType
import com.example.data.HotbarSlot
import com.example.data.ToolType
import com.example.ui.theme.NightSkyHorizon
import com.example.ui.theme.NightSkyMid
import com.example.ui.theme.NightSkyTop
import com.example.ui.theme.SkyHorizon
import com.example.ui.theme.SkyMid
import com.example.ui.theme.SkyTop
import com.example.ui.theme.SunGlow
import com.example.ui.theme.SunYellow
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class BlockParticle(
    val x: Float,
    val y: Float,
    val z: Float,
    val vx: Float,
    val vy: Float,
    val vz: Float,
    val color: Color,
    val life: Float,
    val size: Float
)

private class ProjectedFace(
    val x0: Float, val y0: Float,
    val x1: Float, val y1: Float,
    val x2: Float, val y2: Float,
    val x3: Float, val y3: Float,
    val depth: Float,
    val color: Color,
    val accent: Color,
    val block: BlockType?,
    val faceKind: Int, // 0=top, 1=side, 2=bottom
    val isTargeted: Boolean,
    val mobFaceTag: Int = 0, // 0=none, 1=pigFace, 2=cowFace, 3=sheepFace, 4=zombieFace, 5=creeperFace, 6=skeletonFace
    val shadeFactor: Float = 1f,
    val fogAlpha: Float = 0f,
    val fogColor: Color = Color.Transparent,
    val warmGlow: Float = 0f,
    val isPowered: Boolean = false,
    val engineStage: Int = 0,
    val cardinalFace: Int = 0,
    val variant: Int = 0,
    val specAlpha: Float = 0f,
    val fresnelAlpha: Float = 0f,
    val specColor: Color = Color.White,
    val isInstancedProp: Boolean = false,
    val waterTopY: Float = Float.NaN
)

/**
 * Real-time 3D perspective voxel & articulated mob renderer on Compose Canvas.
 * Features Minecraft-style neighbor Ambient Occlusion, Torch/Glowstone point lighting,
 * PBR normal/metallic/roughness textures with real-time view-dependent specular & Fresnel highlights,
 * deterministic 3D procedural instancing, and held-item viewmodel.
 */
object VoxelRenderer {

    private val facePool = ArrayList<ProjectedFace>(4096)
    private val TEX_F = MinecraftTextures.TEX_SIZE.toFloat()
    private val SRC_TOP = floatArrayOf(0f, 0f, TEX_F, 0f, TEX_F, TEX_F, 0f, TEX_F)
    private val SRC_SIDE = floatArrayOf(0f, TEX_F, TEX_F, TEX_F, TEX_F, 0f, 0f, 0f)
    private val dstQuad = FloatArray(8)
    private val instSx = FloatArray(4)
    private val instSy = FloatArray(4)
    private val instQx = FloatArray(4)
    private val instQy = FloatArray(4)
    private val instQz = FloatArray(4)
    private val texMatrix = Matrix()
    private val pixelPaint = Paint().apply {
        isFilterBitmap = false
        isAntiAlias = false
    }

    private val FACE_NORMALS = arrayOf(
        intArrayOf(0, 1, 0),   // Top
        intArrayOf(0, -1, 0),  // Bottom
        intArrayOf(0, 0, -1),  // North (-Z)
        intArrayOf(0, 0, 1),   // South (+Z)
        intArrayOf(1, 0, 0),   // East (+X)
        intArrayOf(-1, 0, 0)   // West (-X)
    )

    private val FACE_VERTS = arrayOf(
        floatArrayOf(0f, 1f, 0f, 1f, 1f, 0f, 1f, 1f, 1f, 0f, 1f, 1f),
        floatArrayOf(0f, 0f, 1f, 1f, 0f, 1f, 1f, 0f, 0f, 0f, 0f, 0f),
        floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 1f, 1f, 0f),
        floatArrayOf(0f, 0f, 1f, 1f, 0f, 1f, 1f, 1f, 1f, 0f, 1f, 1f),
        floatArrayOf(1f, 0f, 1f, 1f, 0f, 0f, 1f, 1f, 0f, 1f, 1f, 1f),
        floatArrayOf(0f, 0f, 0f, 0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f, 0f)
    )

    fun render(
        drawScope: DrawScope,
        world: VoxelWorld,
        mobs: List<MobEntity>,
        projectiles: List<MobProjectile>,
        camX: Float,
        camY: Float,
        camZ: Float,
        yaw: Float,
        pitch: Float,
        isDay: Boolean,
        isInWater: Boolean,
        isInLava: Boolean = false,
        isRaining: Boolean = false,
        renderDistance: Int,
        targetedHit: RaycastHit?,
        targetedMob: MobRaycastHit?,
        particles: List<BlockParticle>,
        heldSlot: HotbarSlot,
        swingProgress: Float,
        walkBob: Float,
        cloudTime: Float,
        redstoneCircuit: RedstoneCircuit? = null,
        droppedItems: List<DroppedItem> = emptyList()
    ) = with(drawScope) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@with

        EmissiveBloomRenderer.beginFrame()

        // 1. Sky gradient + Sun/Moon + Clouds
        drawSky(w, h, yaw, pitch, isDay, isRaining, cloudTime)

        val focal = (h * 0.92f).coerceAtLeast(240f)
        val cx = w * 0.5f
        val cy = h * 0.5f

        val sinY = sin(yaw)
        val cosY = cos(yaw)
        val sinP = sin(pitch)
        val cosP = cos(pitch)

        val fogColor = when {
            isInLava -> Color(0xFFB73308)
            isInWater -> Color(0xFF1D4E89)
            isRaining && isDay -> Color(0xFF7B8E9F)
            isDay -> SkyHorizon
            else -> NightSkyHorizon
        }
        val maxDist = renderDistance.toFloat().coerceIn(7f, 18f)
        val maxDistSq = maxDist * maxDist

        facePool.clear()
        val reusedPath = Path()

        val minX = (camX - maxDist).toInt().coerceAtLeast(WORLD_MIN_X)
        val maxX = (camX + maxDist).toInt().coerceAtMost(WORLD_MAX_X)
        val minZ = (camZ - maxDist).toInt().coerceAtLeast(WORLD_MIN_Z)
        val maxZ = (camZ + maxDist).toInt().coerceAtMost(WORLD_MAX_Z)

        val fx = -sinY * cosP
        val fy = sinP
        val fz = -cosY * cosP
        val rx = cosY
        val rz = -sinY
        val ux = sinY * sinP
        val uy = cosP
        val uz = cosY * sinP

        // Collect nearby light sources (Glow Lantern, Glowstone, Redstone Lamps/Torches/Engines)
        val lightSources = ArrayList<Triple<Int, Int, Int>>(20)
        for (lx in minX..maxX) {
            for (lz in minZ..maxZ) {
                for (ly in WORLD_MIN_Y..WORLD_MAX_Y) {
                    val b = world.getBlock(lx, ly, lz)
                    val poweredLit = (b == BlockType.REDSTONE_LAMP || b == BlockType.REDSTONE_WIRE || b == BlockType.REDSTONE_ENGINE) &&
                        (redstoneCircuit?.isPowered(lx, ly, lz) == true)
                    if (b.lightEmission > 0 || poweredLit) {
                        lightSources.add(Triple(lx, ly, lz))
                    }
                }
            }
        }

        // Sun / moon unit direction for real-time PBR specular & Fresnel shading
        val sunLx: Float
        val sunLy: Float
        val sunLz: Float
        if (isDay) {
            val inv = 1f / sqrt(0.46f * 0.46f + 0.80f * 0.80f + 0.38f * 0.38f)
            sunLx = 0.46f * inv; sunLy = 0.80f * inv; sunLz = 0.38f * inv
        } else {
            val inv = 1f / sqrt(0.32f * 0.32f + 0.82f * 0.82f + 0.46f * 0.46f)
            sunLx = -0.32f * inv; sunLy = 0.82f * inv; sunLz = -0.46f * inv
        }

        // Reusable zero-allocation emitter for procedural instancing quads
        var pendingTargetForInstance = false
        val instancedEmitter = ProceduralInstancer.QuadEmitter {
            qx0, qy0, qz0, qx1, qy1, qz1, qx2, qy2, qz2, qx3, qy3, qz3, qCol, qEmis ->
            var dSum = 0f
            var anyInFront = false
            instQx[0] = qx0; instQx[1] = qx1; instQx[2] = qx2; instQx[3] = qx3
            instQy[0] = qy0; instQy[1] = qy1; instQy[2] = qy2; instQy[3] = qy3
            instQz[0] = qz0; instQz[1] = qz1; instQz[2] = qz2; instQz[3] = qz3
            for (v in 0..3) {
                val wx = instQx[v] - camX
                val wy = instQy[v] - camY
                val wz = instQz[v] - camZ
                val cz = wx * fx + wy * fy + wz * fz
                if (cz >= 0.16f) anyInFront = true
                val safeZ = if (cz < 0.16f) 0.16f else cz
                val vx = wx * rx + wz * rz
                val vy = wx * ux + wy * uy + wz * uz
                val sc = focal / safeZ
                instSx[v] = cx + vx * sc
                instSy[v] = cy - vy * sc
                dSum += cz
            }
            if (!anyInFront) return@QuadEmitter
            val minSx = minOf(instSx[0], instSx[1], instSx[2], instSx[3])
            val maxSx = maxOf(instSx[0], instSx[1], instSx[2], instSx[3])
            val minSy = minOf(instSy[0], instSy[1], instSy[2], instSy[3])
            val maxSy = maxOf(instSy[0], instSy[1], instSy[2], instSy[3])
            if (maxSx < -20f || minSx > w + 20f || maxSy < -20f || minSy > h + 20f) return@QuadEmitter
            val avgD = dSum * 0.25f
            val fT = if (qEmis) 0f else ((avgD - (maxDist * 0.55f)) / (maxDist * 0.45f)).coerceIn(0f, 0.70f)
            val instColor = if (fT > 0.01f) lerp(qCol, fogColor, fT) else qCol
            facePool.add(
                ProjectedFace(
                    x0 = instSx[0], y0 = instSy[0],
                    x1 = instSx[1], y1 = instSy[1],
                    x2 = instSx[2], y2 = instSy[2],
                    x3 = instSx[3], y3 = instSy[3],
                    depth = avgD - 0.02f,
                    color = instColor,
                    accent = instColor,
                    block = null,
                    faceKind = 1,
                    isTargeted = pendingTargetForInstance,
                    isInstancedProp = true
                )
            )
            pendingTargetForInstance = false
        }

        val dayLightFloor = if (isDay) 0.56f else 0.28f
        val horizonFogSpan = (maxDist + 16f).coerceAtLeast(20f)
        val meshInstanceEmitter = ProceduralInstancer.MeshInstanceEmitter {
            mesh, worldX, worldY, worldZ, sxScale, syScale, szScale, yawInst, tintFactor ->
            val cosYInst = cos(yawInst)
            val sinYInst = sin(yawInst)
            val quads = mesh.quads
            for (qi in quads.indices) {
                val q = quads[qi]
                val rnx = q.nx * cosYInst + q.nz * sinYInst
                val rny = q.ny
                val rnz = -q.nx * sinYInst + q.nz * cosYInst

                // Local center for quick backface culling
                val mcx = (q.x0 + q.x2) * 0.5f * sxScale
                val mcy = (q.y0 + q.y2) * 0.5f * syScale
                val mcz = (q.z0 + q.z2) * 0.5f * szScale
                val wcx = worldX + (mcx * cosYInst + mcz * sinYInst) - camX
                val wcy = worldY + mcy - camY
                val wcz = worldZ + (-mcx * sinYInst + mcz * cosYInst) - camZ
                if (wcx * rnx + wcy * rny + wcz * rnz >= 0f) continue

                instQx[0] = q.x0 * sxScale; instQx[1] = q.x1 * sxScale; instQx[2] = q.x2 * sxScale; instQx[3] = q.x3 * sxScale
                instQy[0] = q.y0 * syScale; instQy[1] = q.y1 * syScale; instQy[2] = q.y2 * syScale; instQy[3] = q.y3 * syScale
                instQz[0] = q.z0 * szScale; instQz[1] = q.z1 * szScale; instQz[2] = q.z2 * szScale; instQz[3] = q.z3 * szScale

                var dSum = 0f
                var allBehind = true
                for (v in 0..3) {
                    val lx = instQx[v]
                    val lz = instQz[v]
                    val wx = worldX + (lx * cosYInst + lz * sinYInst) - camX
                    val wy = worldY + instQy[v] - camY
                    val wz = worldZ + (-lx * sinYInst + lz * cosYInst) - camZ
                    val cz = wx * fx + wy * fy + wz * fz
                    if (cz >= 0.2f) allBehind = false
                    val safeZ = if (cz < 0.2f) 0.2f else cz
                    val vx = wx * rx + wz * rz
                    val vy = wx * ux + wy * uy + wz * uz
                    val sc = focal / safeZ
                    instSx[v] = cx + vx * sc
                    instSy[v] = cy - vy * sc
                    dSum += cz
                }
                if (allBehind) continue

                val minSx = minOf(instSx[0], instSx[1], instSx[2], instSx[3])
                val maxSx = maxOf(instSx[0], instSx[1], instSx[2], instSx[3])
                val minSy = minOf(instSy[0], instSy[1], instSy[2], instSy[3])
                val maxSy = maxOf(instSy[0], instSy[1], instSy[2], instSy[3])
                if (maxSx < -40f || minSx > w + 40f || maxSy < -40f || minSy > h + 40f) continue

                val avgD = dSum * 0.25f
                val ndotl = (rnx * sunLx + rny * sunLy + rnz * sunLz).coerceIn(0f, 1f)
                val shade = if (q.emissive) 1.0f else (dayLightFloor + ndotl * (if (isDay) 0.48f else 0.22f)) * tintFactor
                val shadedCol = shadeColor(q.color, shade)
                val fT = if (q.emissive) {
                    ((avgD - maxDist) / horizonFogSpan).coerceIn(0f, 0.35f)
                } else {
                    ((avgD - maxDist * 0.65f) / (horizonFogSpan * 0.85f)).coerceIn(0f, 0.84f)
                }
                val finalCol = if (fT > 0.01f) lerp(shadedCol, fogColor, fT) else shadedCol

                facePool.add(
                    ProjectedFace(
                        x0 = instSx[0], y0 = instSy[0],
                        x1 = instSx[1], y1 = instSy[1],
                        x2 = instSx[2], y2 = instSy[2],
                        x3 = instSx[3], y3 = instSy[3],
                        depth = avgD,
                        color = finalCol,
                        accent = finalCol,
                        block = null,
                        faceKind = 1,
                        isTargeted = false,
                        isInstancedProp = true
                    )
                )
            }
        }

        // 2. Project visible world blocks with Neighbor AO + Point Lighting + PBR & Procedural Instancing
        var closestWaterDist = Float.MAX_VALUE
        var dominantWaterPlaneY = Float.NaN
        for (bx in minX..maxX) {
            val dxC = (bx + 0.5f) - camX
            for (bz in minZ..maxZ) {
                val dzC = (bz + 0.5f) - camZ
                val horizDistSq = dxC * dxC + dzC * dzC
                if (horizDistSq > maxDistSq) continue

                for (by in WORLD_MIN_Y..WORLD_MAX_Y) {
                    val block = world.getBlock(bx, by, bz)
                    if (block == BlockType.AIR) continue

                    val isTargeted = targetedMob == null &&
                        targetedHit != null &&
                        targetedHit.blockX == bx &&
                        targetedHit.blockY == by &&
                        targetedHit.blockZ == bz

                    val dyC = (by + 0.5f) - camY
                    val dotCenter = dxC * fx + dyC * fy + dzC * fz
                    if (dotCenter < -1.5f) continue

                    val isBlockPowered = redstoneCircuit?.isPowered(bx, by, bz) == true
                    val engStage = if (block == BlockType.REDSTONE_ENGINE) {
                        redstoneCircuit?.getEngineStage(bx, by, bz) ?: 0
                    } else 0

                    // 3D Procedural Instancing for Poppy & Tall Grass foliage
                    if (block == BlockType.RED_FLOWER || block == BlockType.TALL_GRASS) {
                        pendingTargetForInstance = isTargeted
                        ProceduralInstancer.emitBlockInstances(
                            block = block,
                            bx = bx, by = by, bz = bz,
                            above = BlockType.AIR,
                            below = BlockType.AIR,
                            hasWaterNeighbor = false,
                            horizDistSq = horizDistSq,
                            isDay = isDay,
                            isPowered = isBlockPowered,
                            engineStage = engStage,
                            time = cloudTime,
                            emitter = instancedEmitter,
                            meshEmitter = meshInstanceEmitter
                        )
                        pendingTargetForInstance = false
                        continue
                    }

                    // Emit deterministic procedural instanced details (grass tufts, reeds, mushrooms, pebbles, sparks, caustics, fireflies)
                    if (horizDistSq < 110f) {
                        val aboveBlock = world.getBlock(bx, by + 1, bz)
                        val belowBlock = world.getBlock(bx, by - 1, bz)
                        val nearWater = block == BlockType.GRASS && (
                            world.getBlock(bx + 1, by, bz) == BlockType.WATER ||
                            world.getBlock(bx - 1, by, bz) == BlockType.WATER ||
                            world.getBlock(bx, by, bz + 1) == BlockType.WATER ||
                            world.getBlock(bx, by, bz - 1) == BlockType.WATER
                        )
                        pendingTargetForInstance = false
                        ProceduralInstancer.emitBlockInstances(
                            block = block,
                            bx = bx, by = by, bz = bz,
                            above = aboveBlock,
                            below = belowBlock,
                            hasWaterNeighbor = nearWater,
                            horizDistSq = horizDistSq,
                            isDay = isDay,
                            isPowered = isBlockPowered,
                            engineStage = engStage,
                            time = cloudTime,
                            emitter = instancedEmitter,
                            meshEmitter = meshInstanceEmitter
                        )
                    }

                    // Dynamic point light boost from nearby torches/glowstone/lava
                    var torchBoost = 0f
                    for (li in 0 until lightSources.size) {
                        val ls = lightSources[li]
                        val ddx = abs(ls.first - bx)
                        val ddy = abs(ls.second - by)
                        val ddz = abs(ls.third - bz)
                        val manhattan = ddx + ddy + ddz
                        if (manhattan <= 6) {
                            torchBoost = maxOf(torchBoost, (6 - manhattan) / 6f * 0.55f)
                        }
                    }

                    for (f in 0..5) {
                        val n = FACE_NORMALS[f]
                        val nbX = bx + n[0]
                        val nbY = by + n[1]
                        val nbZ = bz + n[2]
                        val neighbor = world.getBlock(nbX, nbY, nbZ)

                        if (neighbor != BlockType.AIR && (!neighbor.isTransparent || neighbor == block)) {
                            continue
                        }

                        val toFaceX = (bx + 0.5f + n[0] * 0.5f) - camX
                        val toFaceY = (by + 0.5f + n[1] * 0.5f) - camY
                        val toFaceZ = (bz + 0.5f + n[2] * 0.5f) - camZ
                        if (toFaceX * n[0] + toFaceY * n[1] + toFaceZ * n[2] >= 0f) continue

                        val verts = FACE_VERTS[f]
                        var allBehind = true
                        var depthSum = 0f
                        var zMin = Float.MAX_VALUE
                        val sx = FloatArray(4)
                        val sy = FloatArray(4)

                        val yMaxScale = when (block) {
                            BlockType.BED -> 0.56f
                            BlockType.REDSTONE_WIRE -> 0.08f
                            BlockType.REDSTONE_TORCH -> 0.68f
                            BlockType.LEVER, BlockType.LEVER_ON -> 0.58f
                            BlockType.REDSTONE_ENGINE -> 0.78f + (redstoneCircuit?.getEngineBobOffset(bx, by, bz) ?: 0f)
                            else -> 1f
                        }
                        val xzMin = when (block) {
                            BlockType.REDSTONE_TORCH -> 0.34f
                            BlockType.LEVER, BlockType.LEVER_ON -> 0.25f
                            else -> 0f
                        }
                        val xzMax = 1f - xzMin

                        for (v in 0..3) {
                            val vxLocal = if (verts[v * 3] > 0.5f) xzMax else xzMin
                            val vyLocal = if (verts[v * 3 + 1] > 0.5f) yMaxScale else 0f
                            val vzLocal = if (verts[v * 3 + 2] > 0.5f) xzMax else xzMin
                            val wx = bx + vxLocal - camX
                            val wy = by + vyLocal - camY
                            val wz = bz + vzLocal - camZ

                            val cz = wx * fx + wy * fy + wz * fz
                            val vx = wx * rx + wz * rz
                            val vy = wx * ux + wy * uy + wz * uz

                            val safeZ = if (cz < 0.14f) 0.14f else cz
                            if (cz >= 0.14f) allBehind = false
                            if (cz < zMin) zMin = cz
                            depthSum += cz

                            val scale = focal / safeZ
                            sx[v] = cx + vx * scale
                            sy[v] = cy - vy * scale
                        }

                        if (allBehind) continue
                        if (zMin < 0.08f && depthSum < 0.8f) continue

                        val minSx = minOf(sx[0], sx[1], sx[2], sx[3])
                        val maxSx = maxOf(sx[0], sx[1], sx[2], sx[3])
                        val minSy = minOf(sy[0], sy[1], sy[2], sy[3])
                        val maxSy = maxOf(sy[0], sy[1], sy[2], sy[3])
                        if (maxSx < -40f || minSx > w + 40f || maxSy < -40f || minSy > h + 40f) continue

                        val avgDepth = depthSum * 0.25f

                        // Neighbor Ambient Occlusion for realistic Minecraft depth
                        var aoPenalty = 0f
                        if (f == 0 && avgDepth < 14f) {
                            var occ = 0
                            if (world.getBlock(bx + 1, by + 1, bz).isSolid) occ++
                            if (world.getBlock(bx - 1, by + 1, bz).isSolid) occ++
                            if (world.getBlock(bx, by + 1, bz + 1).isSolid) occ++
                            if (world.getBlock(bx, by + 1, bz - 1).isSolid) occ++
                            aoPenalty = occ * 0.085f
                        } else if (f >= 2 && avgDepth < 12f) {
                            if (world.getBlock(nbX, nbY + 1, nbZ).isSolid) aoPenalty += 0.11f
                        }

                        val baseShade = when (f) {
                            0 -> if (isDay) 1.0f else 0.46f
                            1 -> if (isDay) 0.50f else 0.24f
                            2, 3 -> if (isDay) 0.82f else 0.36f
                            else -> if (isDay) 0.70f else 0.30f
                        }
                        val shadeFactor = (baseShade - aoPenalty + torchBoost).coerceIn(0.20f, 1.15f)
                        val baseColor = when (f) {
                            0 -> block.topColor
                            1 -> block.bottomColor
                            else -> block.sideColor
                        }
                        var shaded = shadeColor(baseColor, shadeFactor)
                        if (torchBoost > 0.1f && !isDay) {
                            shaded = lerp(shaded, Color(0xFFFFB74D), torchBoost * 0.32f)
                        }
                        val fogT = ((avgDepth - (maxDist * 0.55f)) / (maxDist * 0.45f)).coerceIn(0f, 0.72f)
                        val finalColor = if (block == BlockType.TORCH_BLOCK || block == BlockType.GLOWSTONE || block == BlockType.LAVA ||
                            (block == BlockType.REDSTONE_LAMP && isBlockPowered) || (block == BlockType.REDSTONE_WIRE && isBlockPowered)
                        ) {
                            baseColor
                        } else {
                            lerp(shaded, fogColor, fogT)
                        }
                        val finalAccent = lerp(shadeColor(block.sideAccent, shadeFactor), fogColor, fogT)

                        // Real-time view-dependent PBR Specular & Fresnel rim calculation
                        var specAlpha = 0f
                        var fresnelAlpha = 0f
                        var specColor = Color.White
                        if (avgDepth < 13f) {
                            val specInfo = MinecraftTextures.getSpecularity(block, isBlockPowered)
                            if (specInfo.isGlossyOrMetallic) {
                                val distV = sqrt(toFaceX * toFaceX + toFaceY * toFaceY + toFaceZ * toFaceZ).coerceAtLeast(0.01f)
                                val vux = -toFaceX / distV
                                val vuy = -toFaceY / distV
                                val vuz = -toFaceZ / distV
                                val ndotv = (vux * n[0] + vuy * n[1] + vuz * n[2]).coerceIn(0f, 1f)
                                val hx = sunLx + vux
                                val hy = sunLy + vuy
                                val hz = sunLz + vuz
                                val hLen = sqrt(hx * hx + hy * hy + hz * hz).coerceAtLeast(0.001f)
                                val ndoth = ((hx * n[0] + hy * n[1] + hz * n[2]) / hLen).coerceIn(0f, 1f)
                                val shininess = ((1f - specInfo.roughness) * (1f - specInfo.roughness) * 72f).coerceIn(4f, 64f)
                                val dayMult = if (isDay) 1f else 0.42f
                                specAlpha = (ndoth.pow(shininess) * (1f - specInfo.roughness * 0.55f) * 0.42f * dayMult).coerceIn(0f, 0.45f)
                                fresnelAlpha = ((1f - ndotv).pow(3f) * (0.12f + specInfo.metallic * 0.24f + (1f - specInfo.roughness) * 0.16f) * dayMult).coerceIn(0f, 0.34f)
                                specColor = specInfo.specularColor
                            }
                        }
                        val blockVariant = ProceduralInstancer.hash3(bx, by, bz, f + 99) and 3

                        var faceWaterTopY = Float.NaN
                        if (block == BlockType.WATER && f == 0 && !isInWater && camY > by + 1.08f) {
                            faceWaterTopY = by + 1.0f
                            if (avgDepth < closestWaterDist) {
                                closestWaterDist = avgDepth
                                dominantWaterPlaneY = faceWaterTopY
                            }
                        }

                        facePool.add(
                            ProjectedFace(
                                x0 = sx[0], y0 = sy[0],
                                x1 = sx[1], y1 = sy[1],
                                x2 = sx[2], y2 = sy[2],
                                x3 = sx[3], y3 = sy[3],
                                depth = avgDepth,
                                color = finalColor,
                                accent = finalAccent,
                                block = block,
                                faceKind = when (f) { 0 -> 0; 1 -> 2; else -> 1 },
                                isTargeted = isTargeted,
                                shadeFactor = shadeFactor,
                                fogAlpha = fogT,
                                fogColor = fogColor,
                                warmGlow = if (torchBoost > 0.1f && !isDay) torchBoost * 0.28f else 0f,
                                isPowered = isBlockPowered,
                                engineStage = engStage,
                                cardinalFace = f,
                                variant = blockVariant,
                                specAlpha = specAlpha,
                                fresnelAlpha = fresnelAlpha,
                                specColor = specColor,
                                waterTopY = faceWaterTopY
                            )
                        )
                    }
                }
            }
        }

        // 2b. Outer-Horizon Procedural Instancing (trees, rolling terrain, boulders, watchtowers, sky islands)
        ProceduralInstancer.emitHorizonInstances(
            template = world.template,
            seedHash = world.seedHash,
            camX = camX,
            camZ = camZ,
            fx = fx,
            fz = fz,
            maxDist = maxDist,
            meshEmitter = meshInstanceEmitter
        )

        // 3. Project 3D Articulated Mobs into the same depth-sorted facePool!
        for (mob in mobs) {
            val mdx = mob.x - camX
            val mdy = mob.y + 0.8f - camY
            val mdz = mob.z - camZ
            val distSq = mdx * mdx + mdz * mdz
            if (distSq > maxDistSq) continue
            if (mdx * fx + mdy * fy + mdz * fz < -1.2f) continue

            val isTargetMob = targetedMob?.mobId == mob.id
            projectMob3D(
                mob = mob,
                isTargeted = isTargetMob,
                isDay = isDay,
                camX = camX, camY = camY, camZ = camZ,
                fx = fx, fy = fy, fz = fz,
                rx = rx, rz = rz,
                ux = ux, uy = uy, uz = uz,
                focal = focal, cx = cx, cy = cy, w = w, h = h
            )
        }

        // 3a. Project 3D spinning, bobbing dropped loot items into the depth-sorted facePool
        if (droppedItems.isNotEmpty()) {
            for (di in droppedItems.indices) {
                val item = droppedItems[di]
                val idx = item.x - camX
                val idy = item.y - camY
                val idz = item.z - camZ
                val distSq = idx * idx + idz * idz
                if (distSq > maxDistSq) continue
                if (idx * fx + idy * fy + idz * fz < -0.6f) continue
                projectDroppedItem3D(
                    item = item,
                    world = world,
                    lightSources = lightSources,
                    isDay = isDay,
                    fogColor = fogColor,
                    maxDist = maxDist,
                    cloudTime = cloudTime,
                    camX = camX, camY = camY, camZ = camZ,
                    fx = fx, fy = fy, fz = fz,
                    rx = rx, rz = rz,
                    ux = ux, uy = uy, uz = uz,
                    focal = focal, cx = cx, cy = cy, w = w, h = h,
                    sunLx = sunLx, sunLy = sunLy, sunLz = sunLz
                )
            }
        }

        // 3b. Render real-time Planar Reflection pass ONCE per frame across the dominant water plane
        val hasPlanarReflection = !isInWater && dominantWaterPlaneY.isFinite() &&
            PlanarReflectionRenderer.renderReflectionBuffer(
                fullW = w,
                fullH = h,
                planeY = dominantWaterPlaneY,
                world = world,
                mobs = mobs,
                camX = camX,
                camY = camY,
                camZ = camZ,
                yaw = yaw,
                pitch = pitch,
                isDay = isDay,
                isRaining = isRaining,
                renderDistance = renderDistance,
                cloudTime = cloudTime
            )

        // 4. Depth-sort blocks + mobs together (Painter's algorithm)
        facePool.sortByDescending { it.depth }

        val softEdgeAlpha = if (isDay) 0.055f else 0.11f
        val nativeCanvas = drawContext.canvas.nativeCanvas
        for (i in 0 until facePool.size) {
            val face = facePool[i]
            reusedPath.reset()
            reusedPath.moveTo(face.x0, face.y0)
            reusedPath.lineTo(face.x1, face.y1)
            reusedPath.lineTo(face.x2, face.y2)
            reusedPath.lineTo(face.x3, face.y3)
            reusedPath.close()

            val block = face.block
            if (face.isInstancedProp) {
                drawPath(path = reusedPath, color = face.color)
            } else if (block == BlockType.RED_FLOWER || block == BlockType.TALL_GRASS) {
                drawFaceDetails(face, reusedPath, cloudTime)
            } else if (block != null) {
                val isEmissive = block == BlockType.TORCH_BLOCK ||
                    block == BlockType.GLOWSTONE ||
                    block == BlockType.LAVA ||
                    block == BlockType.REDSTONE_BLOCK ||
                    block == BlockType.REDSTONE_TORCH ||
                    block == BlockType.LEVER_ON ||
                    ((block == BlockType.REDSTONE_LAMP || block == BlockType.REDSTONE_WIRE || block == BlockType.REDSTONE_ENGINE) && face.isPowered)
                val area2 = (face.x0 * face.y1 - face.x1 * face.y0) +
                    (face.x1 * face.y2 - face.x2 * face.y1) +
                    (face.x2 * face.y3 - face.x3 * face.y2) +
                    (face.x3 * face.y0 - face.x0 * face.y3)
                val absArea = abs(area2) * 0.5f
                val spanX = maxOf(face.x0, face.x1, face.x2, face.x3) - minOf(face.x0, face.x1, face.x2, face.x3)
                val spanY = maxOf(face.y0, face.y1, face.y2, face.y3) - minOf(face.y0, face.y1, face.y2, face.y3)
                val finite = face.x0.isFinite() && face.y0.isFinite() &&
                    face.x1.isFinite() && face.y1.isFinite() &&
                    face.x2.isFinite() && face.y2.isFinite() &&
                    face.x3.isFinite() && face.y3.isFinite()
                val canTexture = finite && absArea > 8f && spanX < w * 3.5f && spanY < h * 3.5f

                var drewTexture = false
                val isReflectedWater = hasPlanarReflection &&
                    block == BlockType.WATER &&
                    face.faceKind == 0 &&
                    abs(face.waterTopY - dominantWaterPlaneY) < 0.05f
                if (canTexture) {
                    dstQuad[0] = face.x0
                    dstQuad[1] = face.y0
                    dstQuad[2] = face.x1
                    dstQuad[3] = face.y1
                    dstQuad[4] = face.x2
                    dstQuad[5] = face.y2
                    dstQuad[6] = face.x3
                    dstQuad[7] = face.y3
                    if (isReflectedWater) {
                        // Schlick Fresnel grazing blend: stronger mirror at shallow angles, deeper blue looking straight down
                        val graze = (1f - ((camY - dominantWaterPlaneY) / (face.depth.coerceAtLeast(1f)))).coerceIn(0f, 1f)
                        val reflAlpha = (0.42f + graze * 0.40f) * (1f - face.fogAlpha * 0.45f)
                        PlanarReflectionRenderer.drawReflectedQuad(
                            nativeCanvas = nativeCanvas,
                            fullW = w,
                            fullH = h,
                            x0 = face.x0, y0 = face.y0,
                            x1 = face.x1, y1 = face.y1,
                            x2 = face.x2, y2 = face.y2,
                            x3 = face.x3, y3 = face.y3,
                            depth = face.depth,
                            fresnelFactor = reflAlpha,
                            cloudTime = cloudTime
                        )
                    }
                    val src = if (face.faceKind == 1) SRC_SIDE else SRC_TOP
                    if (texMatrix.setPolyToPoly(src, 0, dstQuad, 0, 4)) {
                        val bmp = MinecraftTextures.getPbr(
                            block = block,
                            cardinalFace = face.cardinalFace,
                            faceKind = face.faceKind,
                            isDay = isDay,
                            isPowered = face.isPowered,
                            engineStage = face.engineStage,
                            variant = face.variant
                        )
                        pixelPaint.alpha = when {
                            isReflectedWater -> 118
                            block == BlockType.WATER -> 205
                            else -> 255
                        }
                        nativeCanvas.drawBitmap(bmp, texMatrix, pixelPaint)
                        drewTexture = true
                    }
                }

                if (drewTexture) {
                    if (!isEmissive && face.shadeFactor < 0.99f && block != BlockType.GLASS) {
                        val darkAlpha = (1f - face.shadeFactor).coerceIn(0f, 0.78f)
                        drawPath(path = reusedPath, color = Color.Black.copy(alpha = darkAlpha))
                    }
                    if (face.warmGlow > 0.01f) {
                        drawPath(path = reusedPath, color = Color(0xFFFFB74D).copy(alpha = face.warmGlow.coerceIn(0f, 0.35f)))
                    }
                    if (!isEmissive && face.fogAlpha > 0.01f) {
                        drawPath(path = reusedPath, color = face.fogColor.copy(alpha = face.fogAlpha))
                    }
                    if ((block == BlockType.WATER || block == BlockType.LAVA) && face.depth < 12f) {
                        drawFaceDetails(face, reusedPath, cloudTime)
                    }
                    // Real-time view-dependent PBR specular gradient sheen & Fresnel grazing rim
                    if (face.specAlpha > 0.02f && face.depth < 12.5f) {
                        val fade = (1f - face.fogAlpha).coerceIn(0f, 1f)
                        val peakAlpha = (face.specAlpha * 0.92f * fade).coerceIn(0f, 0.42f)
                        val softAlpha = peakAlpha * 0.28f
                        val gradStart = Offset(
                            bilerp(face.x0, face.x1, face.x2, face.x3, 0.08f, 0.88f),
                            bilerp(face.y0, face.y1, face.y2, face.y3, 0.08f, 0.88f)
                        )
                        val gradEnd = Offset(
                            bilerp(face.x0, face.x1, face.x2, face.x3, 0.92f, 0.12f),
                            bilerp(face.y0, face.y1, face.y2, face.y3, 0.92f, 0.12f)
                        )
                        drawPath(
                            path = reusedPath,
                            brush = Brush.linearGradient(
                                0.0f to Color.Transparent,
                                0.36f to face.specColor.copy(alpha = softAlpha),
                                0.50f to face.specColor.copy(alpha = peakAlpha),
                                0.64f to face.specColor.copy(alpha = softAlpha),
                                1.0f to Color.Transparent,
                                start = gradStart,
                                end = gradEnd
                            )
                        )
                    }
                    if (face.fresnelAlpha > 0.03f && face.depth < 12.0f) {
                        drawPath(
                            path = reusedPath,
                            color = face.specColor.copy(alpha = (face.fresnelAlpha * (1f - face.fogAlpha)).coerceIn(0f, 0.38f)),
                            style = Stroke(width = 1.6f)
                        )
                    }
                    // Register emissive HDR bloom sources (Glowstone, Lanterns, Lava, Lamps, Redstone, Engines, Furnace, Ores)
                    if (block == BlockType.GLOWSTONE || block == BlockType.TORCH_BLOCK || block == BlockType.LAVA ||
                        block == BlockType.REDSTONE_LAMP || block == BlockType.REDSTONE_BLOCK ||
                        block == BlockType.REDSTONE_TORCH || block == BlockType.REDSTONE_WIRE ||
                        block == BlockType.LEVER_ON || block == BlockType.REDSTONE_ENGINE ||
                        block == BlockType.FURNACE || block == BlockType.DIAMOND_ORE ||
                        block == BlockType.EMERALD_ORE || block == BlockType.REDSTONE_ORE
                    ) {
                        EmissiveBloomRenderer.addBlockGlow(
                            block = block,
                            faceX0 = face.x0, faceY0 = face.y0,
                            faceX1 = face.x1, faceY1 = face.y1,
                            faceX2 = face.x2, faceY2 = face.y2,
                            faceX3 = face.x3, faceY3 = face.y3,
                            spanX = spanX, spanY = spanY,
                            depth = face.depth,
                            isDay = isDay,
                            isPowered = face.isPowered,
                            engineStage = face.engineStage,
                            time = cloudTime
                        )
                    }
                } else {
                    drawPath(path = reusedPath, color = face.color)
                    if (face.depth < 14.5f) {
                        drawFaceDetails(face, reusedPath, cloudTime)
                    }
                }
            } else {
                drawPath(path = reusedPath, color = face.color)
                if (face.mobFaceTag != 0) {
                    drawMobFaceFeatures(face, reusedPath)
                    if (face.mobFaceTag == 8 && face.depth < 12f) {
                        val ex = (face.x0 + face.x1 + face.x2 + face.x3) * 0.25f
                        val ey = (face.y0 + face.y1 + face.y2 + face.y3) * 0.25f
                        val er = (abs(face.x1 - face.x0) * 1.45f).coerceIn(14f, 64f)
                        EmissiveBloomRenderer.addSource(ex, ey, er, EmissiveBloomRenderer.TINT_REDSTONE, if (isDay) 0.35f else 0.72f)
                    }
                }
            }

            if (face.isTargeted) {
                drawPath(path = reusedPath, color = Color.White.copy(alpha = 0.16f))
                drawPath(path = reusedPath, color = Color.Black.copy(alpha = 0.80f), style = Stroke(width = 2.6f))
                drawPath(path = reusedPath, color = Color.White.copy(alpha = 0.78f), style = Stroke(width = 1.2f))
            } else if (!face.isInstancedProp && block != null && face.depth < 8.5f && block != BlockType.WATER && block != BlockType.LEAVES && block != BlockType.BED) {
                drawPath(
                    path = reusedPath,
                    color = lerp(face.color, Color.Black, 0.25f).copy(alpha = softEdgeAlpha * 1.4f),
                    style = Stroke(width = 0.65f)
                )
            }
        }

        // 5. Flying Skeleton Arrows
        for (p in projectiles) {
            val wx = p.x - camX
            val wy = p.y - camY
            val wz = p.z - camZ
            val cz = wx * fx + wy * fy + wz * fz
            if (cz > 0.25f) {
                val vx = wx * rx + wz * rz
                val vy = wx * ux + wy * uy + wz * uz
                val sc = focal / cz
                val px = cx + vx * sc
                val py = cy - vy * sc
                val len = (0.35f * sc).coerceIn(8f, 34f)
                drawLine(Color(0xFF8A5E35), Offset(px - len * 0.4f, py), Offset(px + len * 0.4f, py), strokeWidth = 4f)
                drawRect(Color(0xFFDADEE2), Offset(px + len * 0.3f, py - 3f), Size(6f, 6f))
            }
        }

        // 6. Break / combat / explosion particles
        for (p in particles) {
            val wx = p.x - camX
            val wy = p.y - camY
            val wz = p.z - camZ
            val cz = wx * fx + wy * fy + wz * fz
            if (cz > 0.2f) {
                val vx = wx * rx + wz * rz
                val vy = wx * ux + wy * uy + wz * uz
                val sc = focal / cz
                val px = cx + vx * sc
                val py = cy - vy * sc
                val ps = (p.size * sc).coerceIn(3f, 22f)
                drawRect(
                    color = p.color.copy(alpha = p.life.coerceIn(0f, 1f)),
                    topLeft = Offset(px - ps * 0.5f, py - ps * 0.5f),
                    size = Size(ps, ps)
                )
            }
        }

        // 6b. Multi-pass Additive HDR Emissive Bloom composite over the rendered 3D scene
        EmissiveBloomRenderer.renderComposite(nativeCanvas, w, h)

        // 7. Rain Weather Streaks
        if (isRaining && !isInWater) {
            val dropColor = Color(0x99A5D6FF)
            for (r in 0..42) {
                val rxPos = ((r * 83f + yaw * 240f + cloudTime * 40f) % w + w) % w
                val ryPos = ((r * 67f + cloudTime * 520f) % h)
                drawLine(dropColor, Offset(rxPos, ryPos), Offset(rxPos - 4f, ryPos + 18f), strokeWidth = 1.6f)
            }
        }

        // 8. Underwater blue tint or Lava fiery tint
        if (isInLava) {
            drawRect(
                brush = Brush.verticalGradient(listOf(Color(0x88E64A19), Color(0xAAFF7043))),
                size = Size(w, h)
            )
        } else if (isInWater) {
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0x55185496), Color(0x77103B70))
                ),
                size = Size(w, h)
            )
        }

        // 9. Held block / tool / food viewmodel
        drawHeldItem(w, h, heldSlot, swingProgress, walkBob)
    }

    /**
     * Projects a realistic spinning, tumbling, bobbing 3D dropped loot item into facePool
     * with world point lighting, ambient occlusion, PBR specular sheen, HDR bloom,
     * soft dual-layer contact shadow, water ripples, and custom non-cube item silhouettes.
     */
    private fun projectDroppedItem3D(
        item: DroppedItem,
        world: VoxelWorld,
        lightSources: List<Triple<Int, Int, Int>>,
        isDay: Boolean,
        fogColor: Color,
        maxDist: Float,
        cloudTime: Float,
        camX: Float, camY: Float, camZ: Float,
        fx: Float, fy: Float, fz: Float,
        rx: Float, rz: Float,
        ux: Float, uy: Float, uz: Float,
        focal: Float, cx: Float, cy: Float, w: Float, h: Float,
        sunLx: Float, sunLy: Float, sunLz: Float
    ) {
        // Despawn blink warning during the final 8 seconds (age 52..60s)
        if (item.age > 52f) {
            val blinkFreq = if (item.age > 56.5f) 14f else 7f
            if (((item.age * blinkFreq).toInt() and 1) == 1) return
        }

        val bob = when {
            item.inWater -> 0.06f + sin(cloudTime * 3.1f + item.spinPhase) * 0.045f
            item.onGround -> 0.14f + sin(item.age * 3.4f + item.spinPhase) * 0.042f
            else -> 0.06f
        }
        val spinSpeed = if (item.inWater) 1.05f else 1.85f
        val rotY = item.age * spinSpeed + item.spinPhase
        val cosY = cos(rotY)
        val sinY = sin(rotY)
        val cosX = cos(item.rotX)
        val sinX = sin(item.rotX)
        val cosZ = cos(item.rotZ)
        val sinZ = sin(item.rotZ)

        // Transform local vector by Euler XYZ-ish (roll Z -> pitch X -> yaw Y)
        fun rotVecX(lx: Float, ly: Float, lz: Float): Float {
            val x1 = lx * cosZ - ly * sinZ
            val y1 = lx * sinZ + ly * cosZ
            val z2 = y1 * sinX + lz * cosX
            return x1 * cosY + z2 * sinY
        }
        fun rotVecY(lx: Float, ly: Float, lz: Float): Float {
            val y1 = lx * sinZ + ly * cosZ
            return y1 * cosX - lz * sinX
        }
        fun rotVecZ(lx: Float, ly: Float, lz: Float): Float {
            val x1 = lx * cosZ - ly * sinZ
            val y1 = lx * sinZ + ly * cosZ
            val z2 = y1 * sinX + lz * cosX
            return -x1 * sinY + z2 * cosY
        }

        val bx = floor(item.x.toDouble()).toInt()
        val byItem = floor(item.y.toDouble()).toInt()
        val bz = floor(item.z.toDouble()).toInt()

        // Dynamic point-light boost from nearby torches, glowstone, lamps, lava
        var torchBoost = 0f
        for (li in lightSources.indices) {
            val ls = lightSources[li]
            val manhattan = abs(ls.first - bx) + abs(ls.second - byItem) + abs(ls.third - bz)
            if (manhattan <= 6) {
                torchBoost = maxOf(torchBoost, (6 - manhattan) / 6f * 0.52f)
            }
        }
        // Subtle indoor/under-tree ambient occlusion if solid blocks sit overhead
        var overheadOcc = 0f
        if (world.getBlock(bx, byItem + 1, bz).isSolid || world.getBlock(bx, byItem + 2, bz).isSolid) {
            overheadOcc = 0.14f
        } else if (world.getBlock(bx, byItem + 1, bz) == BlockType.LEAVES || world.getBlock(bx, byItem + 2, bz) == BlockType.LEAVES) {
            overheadOcc = 0.08f
        }

        // Helper to emit a flat translucent ground quad (soft shadow or water ripple)
        fun emitFloorQuad(yWorld: Float, halfSize: Float, color: Color, depthBias: Float) {
            val cxArr = floatArrayOf(item.x - halfSize, item.x + halfSize, item.x + halfSize, item.x - halfSize)
            val czArr = floatArrayOf(item.z - halfSize, item.z - halfSize, item.z + halfSize, item.z + halfSize)
            var dSum = 0f
            for (v in 0..3) {
                val wx = cxArr[v] - camX
                val wy = yWorld - camY
                val wz = czArr[v] - camZ
                val cz = wx * fx + wy * fy + wz * fz
                if (cz < 0.16f) return
                val vx = wx * rx + wz * rz
                val vy = wx * ux + wy * uy + wz * uz
                val sc = focal / cz
                instSx[v] = cx + vx * sc
                instSy[v] = cy - vy * sc
                dSum += cz
            }
            facePool.add(
                ProjectedFace(
                    x0 = instSx[0], y0 = instSy[0],
                    x1 = instSx[1], y1 = instSy[1],
                    x2 = instSx[2], y2 = instSy[2],
                    x3 = instSx[3], y3 = instSy[3],
                    depth = dSum * 0.25f + depthBias,
                    color = color,
                    accent = Color.Transparent,
                    block = null,
                    faceKind = 0,
                    isTargeted = false,
                    isInstancedProp = true
                )
            )
        }

        // Soft dual-layer contact shadow on floor OR animated ripple ring on water surface
        if (item.inWater) {
            val pulse = ((cloudTime * 1.4f + item.spinPhase) % 1f)
            val rippleR = 0.16f + pulse * 0.22f
            val rippleA = (1f - pulse) * 0.26f
            emitFloorQuad(item.y + 0.14f, rippleR, Color(0xFFD8F0FF).copy(alpha = rippleA), 0.03f)
            emitFloorQuad(item.y + 0.135f, 0.14f, Color.Black.copy(alpha = 0.14f), 0.04f)
        } else {
            val checkY = floor((item.y - 0.05f).toDouble()).toInt()
            val shadowBlock = world.getBlock(bx, checkY, bz)
            val shadowBelow = world.getBlock(bx, checkY - 1, bz)
            val shadowFloorY = when {
                shadowBlock.isSolid -> checkY + surfaceHeightOf(shadowBlock) + 0.015f
                shadowBelow.isSolid -> (checkY - 1) + surfaceHeightOf(shadowBelow) + 0.015f
                else -> Float.NaN
            }
            if (shadowFloorY.isFinite()) {
                val shDist = (item.y + bob - shadowFloorY).coerceIn(0f, 2.2f)
                val outerR = (0.23f - shDist * 0.06f).coerceAtLeast(0.09f)
                val innerR = outerR * 0.60f
                val fade = (1f - shDist / 2.2f).coerceIn(0.15f, 1f)
                emitFloorQuad(shadowFloorY, outerR, Color.Black.copy(alpha = 0.16f * fade), 0.048f)
                emitFloorQuad(shadowFloorY + 0.004f, innerR, Color.Black.copy(alpha = 0.26f * fade), 0.042f)
            }
        }

        val cyItem = item.y + bob
        val specInfo = item.blockType?.let { MinecraftTextures.getSpecularity(it, it == BlockType.REDSTONE_WIRE || it == BlockType.REDSTONE_LAMP) }

        fun emitMiniBox(
            offsetX: Float, offsetY: Float, offsetZ: Float,
            halfX: Float, halfY: Float, halfZ: Float,
            block: BlockType?,
            solidTop: Color = Color.White,
            solidSide: Color = Color.White,
            solidBottom: Color = Color.White,
            extraPitch: Float = 0f
        ) {
            val sx = FloatArray(4)
            val sy = FloatArray(4)
            val cosEP = if (extraPitch != 0f) cos(extraPitch) else 1f
            val sinEP = if (extraPitch != 0f) sin(extraPitch) else 0f

            for (f in 0..5) {
                val n = FACE_NORMALS[f]
                val n1y = n[1] * cosEP - n[2] * sinEP
                val n1z = n[1] * sinEP + n[2] * cosEP
                val rnx = rotVecX(n[0].toFloat(), n1y, n1z)
                val rny = rotVecY(n[0].toFloat(), n1y, n1z)
                val rnz = rotVecZ(n[0].toFloat(), n1y, n1z)

                val oxRot = rotVecX(offsetX, offsetY, offsetZ)
                val oyRot = rotVecY(offsetX, offsetY, offsetZ)
                val ozRot = rotVecZ(offsetX, offsetY, offsetZ)
                val faceExt = if (n[0] != 0) halfX else if (n[1] != 0) halfY else halfZ
                val fcx = item.x + oxRot + rnx * faceExt - camX
                val fcy = cyItem + oyRot + rny * faceExt - camY
                val fcz = item.z + ozRot + rnz * faceExt - camZ
                if (fcx * rnx + fcy * rny + fcz * rnz >= 0f) continue

                val verts = FACE_VERTS[f]
                var dSum = 0f
                var behind = false
                for (v in 0..3) {
                    val lx0 = (verts[v * 3] - 0.5f) * 2f * halfX
                    val ly0 = (verts[v * 3 + 1] - 0.5f) * 2f * halfY
                    val lz0 = (verts[v * 3 + 2] - 0.5f) * 2f * halfZ
                    val lyP = ly0 * cosEP - lz0 * sinEP
                    val lzP = ly0 * sinEP + lz0 * cosEP
                    val lx = offsetX + lx0
                    val ly = offsetY + lyP
                    val lz = offsetZ + lzP
                    val wx = item.x + rotVecX(lx, ly, lz) - camX
                    val wy = cyItem + rotVecY(lx, ly, lz) - camY
                    val wz = item.z + rotVecZ(lx, ly, lz) - camZ
                    val cz = wx * fx + wy * fy + wz * fz
                    if (cz < 0.16f) {
                        behind = true
                        break
                    }
                    val vx = wx * rx + wz * rz
                    val vy = wx * ux + wy * uy + wz * uz
                    val sc = focal / cz
                    sx[v] = cx + vx * sc
                    sy[v] = cy - vy * sc
                    dSum += cz
                }
                if (behind) continue

                val minSx = minOf(sx[0], sx[1], sx[2], sx[3])
                val maxSx = maxOf(sx[0], sx[1], sx[2], sx[3])
                val minSy = minOf(sy[0], sy[1], sy[2], sy[3])
                val maxSy = maxOf(sy[0], sy[1], sy[2], sy[3])
                if (maxSx < -20f || minSx > w + 20f || maxSy < -20f || minSy > h + 20f) continue

                val avgDepth = dSum * 0.25f
                val ndotl = (rnx * sunLx + rny * sunLy + rnz * sunLz).coerceIn(0f, 1f)
                val baseLight = if (isDay) 0.62f else 0.34f
                val sunTerm = ndotl * (if (isDay) 0.42f else 0.20f)
                val shade = (baseLight + sunTerm - overheadOcc + torchBoost).coerceIn(0.24f, 1.15f)
                val fogT = ((avgDepth - (maxDist * 0.55f)) / (maxDist * 0.45f)).coerceIn(0f, 0.72f)
                val warmTint = if (torchBoost > 0.1f && !isDay) torchBoost * 0.28f else 0f

                if (block != null) {
                    val baseCol = when (f) {
                        0 -> block.topColor
                        1 -> block.bottomColor
                        else -> block.sideColor
                    }
                    var shaded = shadeColor(baseCol, shade)
                    if (warmTint > 0.01f) {
                        shaded = lerp(shaded, Color(0xFFFFB74D), warmTint)
                    }
                    val isLitBlock = block == BlockType.TORCH_BLOCK || block == BlockType.GLOWSTONE ||
                        block == BlockType.REDSTONE_BLOCK || block == BlockType.REDSTONE_TORCH
                    val finalCol = if (isLitBlock) baseCol else lerp(shaded, fogColor, fogT)

                    // Real-time PBR specular & Fresnel glint as the dropped block rotates
                    var specAlpha = 0f
                    var fresnelAlpha = 0f
                    var specColor = Color.White
                    if (specInfo != null && specInfo.isGlossyOrMetallic && avgDepth < 11f) {
                        val distV = sqrt(fcx * fcx + fcy * fcy + fcz * fcz).coerceAtLeast(0.01f)
                        val vux = -fcx / distV
                        val vuy = -fcy / distV
                        val vuz = -fcz / distV
                        val ndotv = (vux * rnx + vuy * rny + vuz * rnz).coerceIn(0f, 1f)
                        val hx = sunLx + vux
                        val hy = sunLy + vuy
                        val hz = sunLz + vuz
                        val hLen = sqrt(hx * hx + hy * hy + hz * hz).coerceAtLeast(0.001f)
                        val ndoth = ((hx * rnx + hy * rny + hz * rnz) / hLen).coerceIn(0f, 1f)
                        val shininess = ((1f - specInfo.roughness) * (1f - specInfo.roughness) * 72f).coerceIn(4f, 64f)
                        val dayMult = if (isDay) 1f else 0.45f
                        specAlpha = (ndoth.pow(shininess) * (1f - specInfo.roughness * 0.5f) * 0.52f * dayMult).coerceIn(0f, 0.52f)
                        fresnelAlpha = ((1f - ndotv).pow(3f) * (0.14f + specInfo.metallic * 0.28f) * dayMult).coerceIn(0f, 0.36f)
                        specColor = specInfo.specularColor
                    }

                    facePool.add(
                        ProjectedFace(
                            x0 = sx[0], y0 = sy[0],
                            x1 = sx[1], y1 = sy[1],
                            x2 = sx[2], y2 = sy[2],
                            x3 = sx[3], y3 = sy[3],
                            depth = avgDepth - 0.02f,
                            color = finalCol,
                            accent = finalCol,
                            block = block,
                            faceKind = when (f) { 0 -> 0; 1 -> 2; else -> 1 },
                            isTargeted = false,
                            shadeFactor = shade,
                            fogAlpha = fogT,
                            fogColor = fogColor,
                            warmGlow = warmTint,
                            isPowered = block == BlockType.REDSTONE_WIRE || block == BlockType.REDSTONE_LAMP,
                            cardinalFace = f,
                            variant = item.id and 3,
                            specAlpha = specAlpha,
                            fresnelAlpha = fresnelAlpha,
                            specColor = specColor
                        )
                    )
                } else {
                    val baseCol = when (f) {
                        0 -> solidTop
                        1 -> solidBottom
                        else -> solidSide
                    }
                    var shaded = shadeColor(baseCol, shade)
                    if (warmTint > 0.01f) {
                        shaded = lerp(shaded, Color(0xFFFFB74D), warmTint)
                    }
                    val finalCol = lerp(shaded, fogColor, fogT)
                    facePool.add(
                        ProjectedFace(
                            x0 = sx[0], y0 = sy[0],
                            x1 = sx[1], y1 = sy[1],
                            x2 = sx[2], y2 = sy[2],
                            x3 = sx[3], y3 = sy[3],
                            depth = avgDepth - 0.02f,
                            color = finalCol,
                            accent = finalCol,
                            block = null,
                            faceKind = if (f == 0) 0 else 1,
                            isTargeted = false,
                            isInstancedProp = true
                        )
                    )
                }
            }
        }

        // Helper to register HDR emissive bloom directly at the item's world center
        fun emitItemBloom(tintIdx: Int, radiusWorld: Float, intensity: Float) {
            val wx = item.x - camX
            val wy = cyItem - camY
            val wz = item.z - camZ
            val cz = wx * fx + wy * fy + wz * fz
            if (cz > 0.25f && cz < 14f) {
                val sc = focal / cz
                val pulse = 0.90f + 0.10f * sin(cloudTime * 4.5f + item.spinPhase)
                EmissiveBloomRenderer.addSource(
                    cx + (wx * rx + wz * rz) * sc,
                    cy - (wx * ux + wy * uy + wz * uz) * sc,
                    (radiusWorld * sc).coerceIn(12f, 68f),
                    tintIdx,
                    intensity * pulse
                )
            }
        }

        val blockType = item.blockType
        val foodType = item.foodType
        when {
            blockType == BlockType.TORCH_BLOCK -> {
                // Realistic miniature wooden torch with glowing amber flame tip
                emitMiniBox(0f, -0.02f, 0f, 0.036f, 0.145f, 0.036f, block = null,
                    solidTop = Color(0xFF9C7245), solidSide = Color(0xFF7D5832), solidBottom = Color(0xFF5D3F22))
                emitMiniBox(0f, 0.13f, 0f, 0.048f, 0.048f, 0.048f, block = null,
                    solidTop = Color(0xFFFFF59D), solidSide = Color(0xFFFFB74D), solidBottom = Color(0xFFFF8F00))
                emitItemBloom(EmissiveBloomRenderer.TINT_TORCH, 0.42f, if (isDay) 0.30f else 0.58f)
            }
            blockType == BlockType.REDSTONE_TORCH -> {
                emitMiniBox(0f, -0.02f, 0f, 0.035f, 0.14f, 0.035f, block = null,
                    solidTop = Color(0xFF8C6239), solidSide = Color(0xFF6B4B2B), solidBottom = Color(0xFF51371E))
                emitMiniBox(0f, 0.125f, 0f, 0.046f, 0.046f, 0.046f, block = null,
                    solidTop = Color(0xFFFF8A80), solidSide = Color(0xFFFF2B2B), solidBottom = Color(0xFFC62828))
                emitItemBloom(EmissiveBloomRenderer.TINT_REDSTONE, 0.40f, if (isDay) 0.32f else 0.62f)
            }
            blockType == BlockType.LEVER -> {
                emitMiniBox(0f, -0.05f, 0f, 0.105f, 0.045f, 0.085f, block = BlockType.COBBLESTONE)
                emitMiniBox(0f, 0.06f, 0.02f, 0.028f, 0.115f, 0.028f, block = null,
                    solidTop = Color(0xFF9C7245), solidSide = Color(0xFF7D5832), solidBottom = Color(0xFF5D3F22),
                    extraPitch = 0.48f)
                emitMiniBox(0f, 0.155f, 0.07f, 0.036f, 0.032f, 0.036f, block = null,
                    solidTop = Color(0xFFCF2E2E), solidSide = Color(0xFFA02020), solidBottom = Color(0xFF7A1515))
            }
            blockType == BlockType.REDSTONE_WIRE -> {
                // Low organic mound of glowing crimson redstone dust
                emitMiniBox(0f, -0.035f, 0f, 0.145f, 0.035f, 0.145f, block = null,
                    solidTop = Color(0xFFFF3838), solidSide = Color(0xFFC61D1D), solidBottom = Color(0xFF8E1111))
                emitMiniBox(0.02f, 0.01f, -0.015f, 0.075f, 0.032f, 0.075f, block = null,
                    solidTop = Color(0xFFFF6B6B), solidSide = Color(0xFFE52222), solidBottom = Color(0xFFA51616))
                if (item.count > 1) {
                    emitMiniBox(-0.08f, -0.01f, 0.06f, 0.065f, 0.028f, 0.065f, block = null,
                        solidTop = Color(0xFFFF5252), solidSide = Color(0xFFD31E1E), solidBottom = Color(0xFF991212))
                }
                emitItemBloom(EmissiveBloomRenderer.TINT_REDSTONE, 0.34f, if (isDay) 0.24f else 0.48f)
            }
            blockType == BlockType.RED_FLOWER -> {
                emitMiniBox(0f, -0.04f, 0f, 0.022f, 0.12f, 0.022f, block = null,
                    solidTop = Color(0xFF55A83A), solidSide = Color(0xFF3E8428), solidBottom = Color(0xFF2D651B))
                emitMiniBox(0f, 0.10f, 0f, 0.088f, 0.052f, 0.088f, block = null,
                    solidTop = Color(0xFFFF4A42), solidSide = Color(0xFFD82B24), solidBottom = Color(0xFFA31D18))
                emitMiniBox(0f, 0.145f, 0f, 0.038f, 0.022f, 0.038f, block = null,
                    solidTop = Color(0xFF2B2020), solidSide = Color(0xFF1F1616), solidBottom = Color(0xFF171010))
            }
            blockType == BlockType.TALL_GRASS -> {
                emitMiniBox(-0.035f, 0f, 0f, 0.026f, 0.135f, 0.095f, block = null,
                    solidTop = Color(0xFF7CD458), solidSide = Color(0xFF54A838), solidBottom = Color(0xFF3B7F24))
                emitMiniBox(0.035f, -0.015f, 0.01f, 0.095f, 0.115f, 0.026f, block = null,
                    solidTop = Color(0xFF6BC448), solidSide = Color(0xFF4B9930), solidBottom = Color(0xFF347320))
            }
            blockType != null -> {
                val halfY = if (blockType == BlockType.BED) 0.10f else 0.155f
                val halfXZ = if (blockType == BlockType.BED) 0.14f else 0.155f
                emitMiniBox(0f, 0f, 0f, halfXZ, halfY, halfXZ, block = blockType)
                if (item.count > 1) {
                    emitMiniBox(0.09f, 0.065f, -0.05f, halfXZ * 0.78f, halfY * 0.78f, halfXZ * 0.78f, block = blockType)
                }
                if (item.count >= 12) {
                    emitMiniBox(-0.085f, -0.045f, 0.065f, halfXZ * 0.68f, halfY * 0.68f, halfXZ * 0.68f, block = blockType)
                }
                when (blockType) {
                    BlockType.GLOWSTONE -> emitItemBloom(EmissiveBloomRenderer.TINT_GLOWSTONE, 0.50f, if (isDay) 0.30f else 0.60f)
                    BlockType.REDSTONE_BLOCK -> emitItemBloom(EmissiveBloomRenderer.TINT_REDSTONE, 0.42f, if (isDay) 0.25f else 0.52f)
                    BlockType.DIAMOND_ORE -> emitItemBloom(EmissiveBloomRenderer.TINT_DIAMOND, 0.32f, if (isDay) 0.18f else 0.38f)
                    BlockType.EMERALD_ORE -> emitItemBloom(EmissiveBloomRenderer.TINT_EMERALD, 0.32f, if (isDay) 0.18f else 0.38f)
                    BlockType.REDSTONE_ORE -> emitItemBloom(EmissiveBloomRenderer.TINT_REDSTONE, 0.30f, if (isDay) 0.16f else 0.34f)
                    else -> Unit
                }
            }
            foodType == FoodType.APPLE -> {
                emitMiniBox(0f, 0f, 0f, 0.135f, 0.135f, 0.128f, block = null,
                    solidTop = Color(0xFFEF473A), solidSide = Color(0xFFC62828), solidBottom = Color(0xFF911B1B))
                emitMiniBox(0f, 0.16f, 0f, 0.026f, 0.042f, 0.026f, block = null,
                    solidTop = Color(0xFF6D4C2F), solidSide = Color(0xFF5D4037), solidBottom = Color(0xFF4E342E))
                emitMiniBox(0.055f, 0.17f, 0f, 0.052f, 0.022f, 0.032f, block = null,
                    solidTop = Color(0xFF5AC23E), solidSide = Color(0xFF3E9427), solidBottom = Color(0xFF2D6E1C))
            }
            foodType == FoodType.GOLDEN_APPLE -> {
                emitMiniBox(0f, 0f, 0f, 0.14f, 0.14f, 0.132f, block = null,
                    solidTop = Color(0xFFFFEA61), solidSide = Color(0xFFF5B822), solidBottom = Color(0xFFC98A0E))
                emitMiniBox(0f, 0.165f, 0f, 0.028f, 0.042f, 0.028f, block = null,
                    solidTop = Color(0xFF6D4C2F), solidSide = Color(0xFF5D4037), solidBottom = Color(0xFF4E342E))
                emitItemBloom(EmissiveBloomRenderer.TINT_GLOWSTONE, 0.45f, 0.45f)
            }
            foodType == FoodType.COOKED_BEEF -> {
                emitMiniBox(0f, 0f, 0f, 0.175f, 0.068f, 0.118f, block = null,
                    solidTop = Color(0xFF9C5935), solidSide = Color(0xFF6E3B20), solidBottom = Color(0xFF4F2712))
                emitMiniBox(0.02f, 0.032f, 0f, 0.11f, 0.038f, 0.065f, block = null,
                    solidTop = Color(0xFFC47A52), solidSide = Color(0xFF8C4C2C), solidBottom = Color(0xFF6E3B20))
            }
        }
    }

    private fun surfaceHeightOf(block: BlockType): Float = when (block) {
        BlockType.BED -> 0.56f
        BlockType.REDSTONE_WIRE -> 0.08f
        BlockType.REDSTONE_TORCH -> 0.68f
        BlockType.LEVER, BlockType.LEVER_ON -> 0.58f
        BlockType.REDSTONE_ENGINE -> 0.78f
        else -> 1f
    }

    /**
     * Projects an articulated 3D voxel mob (head, torso, 4 legs or arms) into facePool.
     */
    private fun projectMob3D(
        mob: MobEntity,
        isTargeted: Boolean,
        isDay: Boolean,
        camX: Float, camY: Float, camZ: Float,
        fx: Float, fy: Float, fz: Float,
        rx: Float, rz: Float,
        ux: Float, uy: Float, uz: Float,
        focal: Float, cx: Float, cy: Float, w: Float, h: Float
    ) {
        val hurt = mob.hurtTimer > 0f
        val creeperFlash = mob.kind == MobKind.CREEPER && mob.fuseTimer > 0f && ((mob.fuseTimer * 10f).toInt() % 2 == 0)
        val swell = if (mob.kind == MobKind.CREEPER) 1f + (mob.fuseTimer / 1.35f) * 0.22f else 1f

        val legSwing = sin(mob.walkPhase) * 0.22f
        val light = if (isDay) 1.0f else 0.52f

        fun tint(c: Color): Color {
            val base = shadeColor(c, light)
            return when {
                creeperFlash -> Color.White
                hurt -> lerp(base, Color(0xFFFF2E2E), 0.55f)
                else -> base
            }
        }

        val sinM = sin(mob.yaw)
        val cosM = cos(mob.yaw)

        fun addBox(
            lx0: Float, ly0: Float, lz0: Float,
            lx1: Float, ly1: Float, lz1: Float,
            color: Color,
            frontFaceTag: Int = 0
        ) {
            // Local coordinates rotated around mob.yaw (forward = (0,0,-1) when yaw=0)
            val cornersX = FloatArray(8)
            val cornersY = FloatArray(8)
            val cornersZ = FloatArray(8)

            val xs = floatArrayOf(lx0 * swell, lx1 * swell)
            val ys = floatArrayOf(ly0 * swell, ly1 * swell)
            val zs = floatArrayOf(lz0 * swell, lz1 * swell)

            var idx = 0
            for (yi in 0..1) {
                for (zi in 0..1) {
                    for (xi in 0..1) {
                        val lx = xs[xi]
                        val lz = zs[zi]
                        cornersX[idx] = mob.x + (lx * cosM + lz * sinM)
                        cornersY[idx] = mob.y + ys[yi]
                        cornersZ[idx] = mob.z + (-lx * sinM + lz * cosM)
                        idx++
                    }
                }
            }

            // 6 box faces indexed into the 8 corners:
            // 0:Top(+Y), 1:Bottom(-Y), 2:Front(-Z local), 3:Back(+Z local), 4:Right(+X), 5:Left(-X)
            val boxFaces = arrayOf(
                intArrayOf(4, 5, 7, 6), // Top
                intArrayOf(2, 3, 1, 0), // Bottom
                intArrayOf(1, 0, 4, 5), // Front (-Z)
                intArrayOf(2, 3, 7, 6), // Back (+Z)
                intArrayOf(3, 1, 5, 7), // Right (+X)
                intArrayOf(0, 2, 6, 4)  // Left (-X)
            )
            val faceShades = floatArrayOf(1.0f, 0.55f, 0.92f, 0.72f, 0.80f, 0.68f)

            for (f in 0..5) {
                val fi = boxFaces[f]
                val sx = FloatArray(4)
                val sy = FloatArray(4)
                var depthSum = 0f
                var behind = false

                for (v in 0..3) {
                    val ci = fi[v]
                    val wx = cornersX[ci] - camX
                    val wy = cornersY[ci] - camY
                    val wz = cornersZ[ci] - camZ
                    val cz = wx * fx + wy * fy + wz * fz
                    if (cz < 0.18f) {
                        behind = true
                        break
                    }
                    val vx = wx * rx + wz * rz
                    val vy = wx * ux + wy * uy + wz * uz
                    val sc = focal / cz
                    sx[v] = cx + vx * sc
                    sy[v] = cy - vy * sc
                    depthSum += cz
                }
                if (behind) continue

                val minSx = minOf(sx[0], sx[1], sx[2], sx[3])
                val maxSx = maxOf(sx[0], sx[1], sx[2], sx[3])
                val minSy = minOf(sy[0], sy[1], sy[2], sy[3])
                val maxSy = maxOf(sy[0], sy[1], sy[2], sy[3])
                if (maxSx < -20f || minSx > w + 20f || maxSy < -20f || minSy > h + 20f) continue

                facePool.add(
                    ProjectedFace(
                        x0 = sx[0], y0 = sy[0],
                        x1 = sx[1], y1 = sy[1],
                        x2 = sx[2], y2 = sy[2],
                        x3 = sx[3], y3 = sy[3],
                        depth = depthSum * 0.25f,
                        color = shadeColor(tint(color), faceShades[f]),
                        accent = Color.Black,
                        block = null,
                        faceKind = if (f == 0) 0 else 1,
                        isTargeted = isTargeted,
                        mobFaceTag = if (f == 2) frontFaceTag else 0
                    )
                )
            }
        }

        when (mob.kind) {
            MobKind.PIG -> {
                val pink = Color(0xFFF19CA9)
                val snout = Color(0xFFF5B6C0)
                // 4 legs
                addBox(-0.22f, 0f, -0.34f + legSwing, -0.06f, 0.34f, -0.18f + legSwing, pink)
                addBox(0.06f, 0f, -0.34f - legSwing, 0.22f, 0.34f, -0.18f - legSwing, pink)
                addBox(-0.22f, 0f, 0.16f - legSwing, -0.06f, 0.34f, 0.32f - legSwing, pink)
                addBox(0.06f, 0f, 0.16f + legSwing, 0.22f, 0.34f, 0.32f + legSwing, pink)
                // Body
                addBox(-0.26f, 0.34f, -0.38f, 0.26f, 0.78f, 0.38f, pink)
                // Head + Snout
                addBox(-0.22f, 0.44f, -0.68f, 0.22f, 0.88f, -0.28f, pink, frontFaceTag = 1)
                addBox(-0.11f, 0.50f, -0.76f, 0.11f, 0.64f, -0.68f, snout)
            }
            MobKind.COW -> {
                val brown = Color(0xFF5A3E2B)
                val spot = Color(0xFFE7E4DC)
                val horn = Color(0xFFBEB7AA)
                // 4 legs
                addBox(-0.26f, 0f, -0.40f + legSwing, -0.08f, 0.48f, -0.22f + legSwing, brown)
                addBox(0.08f, 0f, -0.40f - legSwing, 0.26f, 0.48f, -0.22f - legSwing, brown)
                addBox(-0.26f, 0f, 0.22f - legSwing, -0.08f, 0.48f, 0.40f - legSwing, spot)
                addBox(0.08f, 0f, 0.22f + legSwing, 0.26f, 0.48f, 0.40f + legSwing, brown)
                // Body + white patch
                addBox(-0.30f, 0.48f, -0.46f, 0.30f, 1.04f, 0.46f, brown)
                addBox(-0.31f, 0.62f, -0.10f, 0.31f, 0.96f, 0.28f, spot)
                // Head + Horns
                addBox(-0.22f, 0.72f, -0.78f, 0.22f, 1.18f, -0.38f, brown, frontFaceTag = 2)
                addBox(-0.28f, 1.10f, -0.60f, -0.22f, 1.24f, -0.52f, horn)
                addBox(0.22f, 1.10f, -0.60f, 0.28f, 1.24f, -0.52f, horn)
            }
            MobKind.SHEEP -> {
                val wool = Color(0xFFF0EFEA)
                val skin = Color(0xFFDAB69C)
                // 4 legs
                addBox(-0.20f, 0f, -0.32f + legSwing, -0.06f, 0.44f, -0.18f + legSwing, skin)
                addBox(0.06f, 0f, -0.32f - legSwing, 0.20f, 0.44f, -0.18f - legSwing, skin)
                addBox(-0.20f, 0f, 0.18f - legSwing, -0.06f, 0.44f, 0.32f - legSwing, skin)
                addBox(0.06f, 0f, 0.18f + legSwing, 0.20f, 0.44f, 0.32f + legSwing, skin)
                // Fluffy wool body
                addBox(-0.30f, 0.44f, -0.42f, 0.30f, 1.00f, 0.42f, wool)
                // Head
                addBox(-0.18f, 0.66f, -0.70f, 0.18f, 1.02f, -0.34f, skin, frontFaceTag = 3)
            }
            MobKind.ZOMBIE -> {
                val skin = Color(0xFF538E43)
                val shirt = Color(0xFF289094)
                val pants = Color(0xFF333982)
                // Legs
                addBox(-0.20f, 0f, -0.10f + legSwing, -0.02f, 0.68f, 0.10f + legSwing, pants)
                addBox(0.02f, 0f, -0.10f - legSwing, 0.20f, 0.68f, 0.10f - legSwing, pants)
                // Torso
                addBox(-0.22f, 0.68f, -0.12f, 0.22f, 1.32f, 0.12f, shirt)
                // Outstretched Zombie Arms
                addBox(-0.38f, 1.10f, -0.58f, -0.22f, 1.30f, 0.06f, skin)
                addBox(0.22f, 1.10f, -0.58f, 0.38f, 1.30f, 0.06f, skin)
                // Head
                addBox(-0.22f, 1.32f, -0.22f, 0.22f, 1.76f, 0.22f, skin, frontFaceTag = 4)
            }
            MobKind.CREEPER -> {
                val green = Color(0xFF4BB543)
                val darkGreen = Color(0xFF368D30)
                // 4 iconic short creeper feet
                addBox(-0.22f, 0f, -0.28f + legSwing, -0.04f, 0.34f, -0.08f + legSwing, darkGreen)
                addBox(0.04f, 0f, -0.28f - legSwing, 0.22f, 0.34f, -0.08f - legSwing, darkGreen)
                addBox(-0.22f, 0f, 0.08f - legSwing, -0.04f, 0.34f, 0.28f - legSwing, darkGreen)
                addBox(0.04f, 0f, 0.08f + legSwing, 0.22f, 0.34f, 0.28f + legSwing, darkGreen)
                // Tall torso
                addBox(-0.20f, 0.34f, -0.14f, 0.20f, 1.12f, 0.14f, green)
                // Iconic Creeper Head
                addBox(-0.23f, 1.12f, -0.23f, 0.23f, 1.58f, 0.23f, green, frontFaceTag = 5)
            }
            MobKind.SKELETON -> {
                val bone = Color(0xFFDADEE2)
                val bowWood = Color(0xFF6B4728)
                addBox(-0.16f, 0f, -0.07f + legSwing, -0.04f, 0.68f, 0.07f + legSwing, bone)
                addBox(0.04f, 0f, -0.07f - legSwing, 0.16f, 0.68f, 0.07f - legSwing, bone)
                addBox(-0.20f, 0.68f, -0.10f, 0.20f, 1.32f, 0.10f, bone)
                addBox(-0.32f, 1.10f, -0.52f, -0.20f, 1.24f, 0.04f, bone)
                addBox(0.20f, 1.10f, -0.52f, 0.32f, 1.24f, 0.04f, bone)
                addBox(0.22f, 0.90f, -0.62f, 0.30f, 1.44f, -0.54f, bowWood)
                addBox(-0.22f, 1.32f, -0.22f, 0.22f, 1.76f, 0.22f, bone, frontFaceTag = 6)
            }
            MobKind.CHICKEN -> {
                val white = Color(0xFFF6F6F2)
                val wing = Color(0xFFE0DFD8)
                val legOrange = Color(0xFFE29D28)
                addBox(-0.12f, 0f, -0.05f + legSwing * 0.6f, -0.05f, 0.22f, 0.02f + legSwing * 0.6f, legOrange)
                addBox(0.05f, 0f, -0.05f - legSwing * 0.6f, 0.12f, 0.22f, 0.02f - legSwing * 0.6f, legOrange)
                addBox(-0.16f, 0.22f, -0.20f, 0.16f, 0.52f, 0.20f, white)
                addBox(-0.20f, 0.30f, -0.12f, -0.16f, 0.48f, 0.12f, wing)
                addBox(0.16f, 0.30f, -0.12f, 0.20f, 0.48f, 0.12f, wing)
                addBox(-0.11f, 0.46f, -0.28f, 0.11f, 0.74f, -0.08f, white, frontFaceTag = 7)
                addBox(-0.07f, 0.52f, -0.36f, 0.07f, 0.60f, -0.28f, legOrange)
            }
            MobKind.SPIDER -> {
                val darkChar = Color(0xFF2B282C)
                val bodyGray = Color(0xFF3A353B)
                // Abdomen & thorax
                addBox(-0.28f, 0.22f, 0.04f, 0.28f, 0.62f, 0.52f, darkChar)
                addBox(-0.20f, 0.24f, -0.22f, 0.20f, 0.54f, 0.04f, bodyGray)
                // Head with glowing red eyes
                addBox(-0.20f, 0.22f, -0.52f, 0.20f, 0.56f, -0.20f, darkChar, frontFaceTag = 8)
                // 8 splayed spider legs (4 per side)
                for (li in 0..3) {
                    val zOff = -0.22f + li * 0.16f + (if (li % 2 == 0) legSwing else -legSwing) * 0.4f
                    addBox(-0.56f, 0f, zOff - 0.04f, -0.20f, 0.28f, zOff + 0.04f, darkChar)
                    addBox(0.20f, 0f, zOff - 0.04f, 0.56f, 0.28f, zOff + 0.04f, darkChar)
                }
            }
        }
    }

    private fun DrawScope.drawMobFaceFeatures(face: ProjectedFace, path: Path) {
        when (face.mobFaceTag) {
            1 -> { // Pig eyes
                drawQuadSub(path, face, 0.14f, 0.56f, 0.30f, 0.72f, Color.White)
                drawQuadSub(path, face, 0.14f, 0.56f, 0.22f, 0.70f, Color.Black)
                drawQuadSub(path, face, 0.70f, 0.56f, 0.86f, 0.72f, Color.White)
                drawQuadSub(path, face, 0.78f, 0.56f, 0.86f, 0.70f, Color.Black)
            }
            2 -> { // Cow eyes + muzzle
                drawQuadSub(path, face, 0.14f, 0.58f, 0.28f, 0.72f, Color(0xFF1A1A1A))
                drawQuadSub(path, face, 0.72f, 0.58f, 0.86f, 0.72f, Color(0xFF1A1A1A))
                drawQuadSub(path, face, 0.20f, 0.10f, 0.80f, 0.40f, Color(0xFFD9AEB4))
            }
            3 -> { // Sheep eyes + wool tuft
                drawQuadSub(path, face, 0.12f, 0.76f, 0.88f, 0.96f, Color(0xFFF2F2EC))
                drawQuadSub(path, face, 0.16f, 0.48f, 0.30f, 0.62f, Color.White)
                drawQuadSub(path, face, 0.20f, 0.50f, 0.28f, 0.60f, Color.Black)
                drawQuadSub(path, face, 0.70f, 0.48f, 0.84f, 0.62f, Color.White)
                drawQuadSub(path, face, 0.72f, 0.50f, 0.80f, 0.60f, Color.Black)
            }
            4 -> { // Zombie hollow dark eyes
                drawQuadSub(path, face, 0.18f, 0.50f, 0.36f, 0.64f, Color(0xFF172617))
                drawQuadSub(path, face, 0.64f, 0.50f, 0.82f, 0.64f, Color(0xFF172617))
            }
            5 -> { // Iconic Creeper sad face
                val black = Color(0xFF111911)
                drawQuadSub(path, face, 0.16f, 0.58f, 0.38f, 0.78f, black)
                drawQuadSub(path, face, 0.62f, 0.58f, 0.84f, 0.78f, black)
                drawQuadSub(path, face, 0.38f, 0.40f, 0.62f, 0.58f, black)
                drawQuadSub(path, face, 0.28f, 0.18f, 0.72f, 0.42f, black)
                drawQuadSub(path, face, 0.40f, 0.16f, 0.60f, 0.28f, face.color)
            }
            6 -> { // Skeleton skull sockets + jaw
                val dark = Color(0xFF1B1E22)
                drawQuadSub(path, face, 0.18f, 0.50f, 0.38f, 0.68f, dark)
                drawQuadSub(path, face, 0.62f, 0.50f, 0.82f, 0.68f, dark)
                drawQuadSub(path, face, 0.42f, 0.36f, 0.58f, 0.46f, Color(0xFF555B61))
                drawQuadSub(path, face, 0.22f, 0.14f, 0.78f, 0.26f, dark)
            }
            7 -> { // Chicken eyes + red wattle
                drawQuadSub(path, face, 0.16f, 0.56f, 0.32f, 0.72f, Color.Black)
                drawQuadSub(path, face, 0.68f, 0.56f, 0.84f, 0.72f, Color.Black)
                drawQuadSub(path, face, 0.36f, 0.08f, 0.64f, 0.30f, Color(0xFFD32F2F))
            }
            8 -> { // Spider glowing red eyes
                val redEye = Color(0xFFFF1744)
                drawQuadSub(path, face, 0.12f, 0.52f, 0.28f, 0.70f, redEye)
                drawQuadSub(path, face, 0.32f, 0.62f, 0.44f, 0.76f, redEye)
                drawQuadSub(path, face, 0.56f, 0.62f, 0.68f, 0.76f, redEye)
                drawQuadSub(path, face, 0.72f, 0.52f, 0.88f, 0.70f, redEye)
            }
        }
    }

    private fun DrawScope.drawSky(
        w: Float,
        h: Float,
        yaw: Float,
        pitch: Float,
        isDay: Boolean,
        isRaining: Boolean,
        cloudTime: Float
    ) {
        val skyColors = when {
            isRaining && isDay -> listOf(Color(0xFF4B5E73), Color(0xFF6B7F94), Color(0xFF8C9EAE))
            isRaining -> listOf(Color(0xFF0A101D), Color(0xFF151F30), Color(0xFF243145))
            isDay -> listOf(SkyTop, SkyMid, SkyHorizon)
            else -> listOf(NightSkyTop, NightSkyMid, NightSkyHorizon)
        }
        drawRect(
            brush = Brush.verticalGradient(colors = skyColors),
            size = Size(w, h)
        )

        val horizonY = h * 0.54f + sin(pitch) * h * 0.6f
        val sunAngleOffset = ((yaw % (Math.PI.toFloat() * 2f)) + Math.PI.toFloat() * 2f) % (Math.PI.toFloat() * 2f)
        val sunX = w * 0.78f + sin(sunAngleOffset) * w * 0.35f
        val sunY = (horizonY - h * 0.34f).coerceIn(h * 0.04f, h * 0.45f)
        val sunSize = h * 0.14f

        if (isDay) {
            drawRect(
                color = SunGlow.copy(alpha = 0.28f),
                topLeft = Offset(sunX - sunSize * 0.28f, sunY - sunSize * 0.28f),
                size = Size(sunSize * 1.56f, sunSize * 1.56f)
            )
            drawRect(
                color = SunYellow,
                topLeft = Offset(sunX, sunY),
                size = Size(sunSize, sunSize)
            )
            drawRect(
                color = Color.White.copy(alpha = 0.85f),
                topLeft = Offset(sunX + sunSize * 0.15f, sunY + sunSize * 0.15f),
                size = Size(sunSize * 0.7f, sunSize * 0.7f)
            )
            EmissiveBloomRenderer.addSource(
                sunX + sunSize * 0.5f,
                sunY + sunSize * 0.5f,
                sunSize * 2.4f,
                EmissiveBloomRenderer.TINT_SUN,
                0.50f
            )
        } else {
            for (i in 0..28) {
                val sx = ((i * 97f + yaw * 140f) % w + w) % w
                val sy = ((i * 53f) % (horizonY.coerceAtLeast(100f)))
                drawRect(
                    color = Color.White.copy(alpha = 0.45f + (i % 3) * 0.2f),
                    topLeft = Offset(sx, sy),
                    size = Size(4f, 4f)
                )
            }
            drawRect(
                color = Color(0xFFE3EDFF),
                topLeft = Offset(sunX, sunY),
                size = Size(sunSize * 0.85f, sunSize * 0.85f)
            )
            EmissiveBloomRenderer.addSource(
                sunX + sunSize * 0.42f,
                sunY + sunSize * 0.42f,
                sunSize * 2.2f,
                EmissiveBloomRenderer.TINT_MOON,
                0.42f
            )
        }

        val cloudColor = if (isDay) Color.White.copy(alpha = 0.82f) else Color(0xFF394769).copy(alpha = 0.55f)
        val cloudShadow = if (isDay) Color(0xFFCFE4FA).copy(alpha = 0.75f) else Color(0xFF25304A).copy(alpha = 0.5f)
        for (i in 0..5) {
            val baseX = ((i * w * 0.28f + cloudTime * 10f + yaw * 160f) % (w + 260f) + (w + 260f)) % (w + 260f) - 130f
            val baseY = (h * (0.10f + (i % 3) * 0.08f) + sin(pitch) * h * 0.2f)
            val cw = 90f + (i % 3) * 44f
            val ch = 22f + (i % 2) * 8f
            drawRect(color = cloudShadow, topLeft = Offset(baseX, baseY + ch * 0.65f), size = Size(cw, ch * 0.4f))
            drawRect(color = cloudColor, topLeft = Offset(baseX, baseY), size = Size(cw, ch * 0.75f))
            drawRect(color = cloudColor, topLeft = Offset(baseX + cw * 0.2f, baseY - ch * 0.35f), size = Size(cw * 0.55f, ch * 0.4f))
        }
    }

    private fun DrawScope.drawFaceDetails(face: ProjectedFace, path: Path, time: Float) {
        val block = face.block ?: return
        val lightTone = lerp(face.color, Color.White, 0.14f)
        val darkTone = lerp(face.color, Color.Black, 0.16f)
        val deepTone = lerp(face.color, Color.Black, 0.26f)
        val near = face.depth < 9.5f

        when (block) {
            BlockType.GRASS -> {
                if (face.faceKind == 0) {
                    drawQuadSub(path, face, 0.08f, 0.10f, 0.42f, 0.36f, lightTone.copy(alpha = 0.55f))
                    drawQuadSub(path, face, 0.56f, 0.18f, 0.88f, 0.48f, darkTone.copy(alpha = 0.50f))
                    drawQuadSub(path, face, 0.18f, 0.58f, 0.54f, 0.86f, darkTone.copy(alpha = 0.42f))
                    drawQuadSub(path, face, 0.62f, 0.64f, 0.92f, 0.90f, lightTone.copy(alpha = 0.45f))
                    if (near) {
                        drawQuadSub(path, face, 0.44f, 0.38f, 0.54f, 0.50f, Color(0xFF9BE86D).copy(alpha = 0.55f))
                        drawQuadSub(path, face, 0.12f, 0.72f, 0.22f, 0.80f, Color(0xFF4C9B2E).copy(alpha = 0.55f))
                    }
                } else if (face.faceKind == 1) {
                    drawQuadSub(path, face, 0.0f, 0.76f, 1.0f, 1.0f, face.accent)
                    drawQuadSub(path, face, 0.06f, 0.66f, 0.24f, 0.78f, face.accent)
                    drawQuadSub(path, face, 0.36f, 0.62f, 0.58f, 0.78f, face.accent)
                    drawQuadSub(path, face, 0.72f, 0.68f, 0.90f, 0.78f, face.accent)
                    drawLineSub(face, 0.0f, 0.96f, 1.0f, 0.96f, Color(0xFF95E663).copy(alpha = 0.55f), 2.0f)
                    drawQuadSub(path, face, 0.14f, 0.32f, 0.34f, 0.48f, darkTone.copy(alpha = 0.55f))
                    drawQuadSub(path, face, 0.58f, 0.22f, 0.80f, 0.38f, lightTone.copy(alpha = 0.38f))
                    drawQuadSub(path, face, 0.0f, 0.0f, 1.0f, 0.18f, deepTone.copy(alpha = 0.35f))
                }
            }
            BlockType.DIRT -> {
                drawQuadSub(path, face, 0.10f, 0.18f, 0.36f, 0.38f, darkTone.copy(alpha = 0.55f))
                drawQuadSub(path, face, 0.58f, 0.12f, 0.86f, 0.32f, lightTone.copy(alpha = 0.42f))
                drawQuadSub(path, face, 0.42f, 0.52f, 0.68f, 0.72f, darkTone.copy(alpha = 0.48f))
                drawQuadSub(path, face, 0.12f, 0.68f, 0.34f, 0.86f, lightTone.copy(alpha = 0.35f))
            }
            BlockType.STONE -> {
                drawQuadSub(path, face, 0.0f, 0.62f, 1.0f, 0.84f, lightTone.copy(alpha = 0.26f))
                drawQuadSub(path, face, 0.0f, 0.20f, 1.0f, 0.42f, darkTone.copy(alpha = 0.28f))
                drawQuadSub(path, face, 0.14f, 0.44f, 0.44f, 0.56f, lightTone.copy(alpha = 0.32f))
                if (near) {
                    drawLineSub(face, 0.18f, 0.72f, 0.54f, 0.66f, deepTone.copy(alpha = 0.35f), 1.4f)
                    drawLineSub(face, 0.52f, 0.30f, 0.88f, 0.22f, deepTone.copy(alpha = 0.30f), 1.4f)
                }
            }
            BlockType.COBBLESTONE -> {
                val m = deepTone.copy(alpha = 0.55f)
                drawQuadSub(path, face, 0.04f, 0.54f, 0.44f, 0.94f, lightTone.copy(alpha = 0.45f))
                drawQuadSub(path, face, 0.50f, 0.56f, 0.96f, 0.92f, darkTone.copy(alpha = 0.35f))
                drawQuadSub(path, face, 0.06f, 0.06f, 0.54f, 0.48f, darkTone.copy(alpha = 0.38f))
                drawQuadSub(path, face, 0.60f, 0.08f, 0.94f, 0.46f, lightTone.copy(alpha = 0.40f))
                drawLineSub(face, 0f, 0.51f, 1f, 0.51f, m, 2.0f)
                drawLineSub(face, 0.47f, 0.51f, 0.47f, 1f, m, 1.8f)
                drawLineSub(face, 0.57f, 0f, 0.57f, 0.51f, m, 1.8f)
            }
            BlockType.WOOD_LOG -> {
                if (face.faceKind == 0 || face.faceKind == 2) {
                    drawQuadSub(path, face, 0.14f, 0.14f, 0.86f, 0.86f, Color(0xFFB88E58).copy(alpha = 0.72f))
                    drawQuadSub(path, face, 0.28f, 0.28f, 0.72f, 0.72f, Color(0xFF916A3F).copy(alpha = 0.62f))
                    drawQuadSub(path, face, 0.42f, 0.42f, 0.58f, 0.58f, Color(0xFF6B4B2B).copy(alpha = 0.65f))
                } else {
                    drawLineSub(face, 0.16f, 0f, 0.16f, 1f, face.accent.copy(alpha = 0.68f), 2.2f)
                    drawLineSub(face, 0.38f, 0.08f, 0.38f, 0.92f, lightTone.copy(alpha = 0.30f), 1.8f)
                    drawLineSub(face, 0.60f, 0f, 0.60f, 1f, face.accent.copy(alpha = 0.72f), 2.0f)
                    drawLineSub(face, 0.82f, 0.14f, 0.82f, 0.88f, darkTone.copy(alpha = 0.55f), 2.0f)
                }
            }
            BlockType.PLANKS -> {
                drawQuadSub(path, face, 0f, 0.76f, 1f, 0.98f, lightTone.copy(alpha = 0.32f))
                drawQuadSub(path, face, 0f, 0.26f, 1f, 0.48f, darkTone.copy(alpha = 0.22f))
                drawLineSub(face, 0f, 0.25f, 1f, 0.25f, deepTone.copy(alpha = 0.48f), 1.4f)
                drawLineSub(face, 0f, 0.50f, 1f, 0.50f, deepTone.copy(alpha = 0.48f), 1.4f)
                drawLineSub(face, 0f, 0.75f, 1f, 0.75f, deepTone.copy(alpha = 0.48f), 1.4f)
            }
            BlockType.LEAVES -> {
                drawQuadSub(path, face, 0.08f, 0.12f, 0.40f, 0.44f, Color(0xFF285F1B).copy(alpha = 0.52f))
                drawQuadSub(path, face, 0.48f, 0.06f, 0.86f, 0.38f, Color(0xFF69C445).copy(alpha = 0.45f))
                drawQuadSub(path, face, 0.22f, 0.52f, 0.58f, 0.88f, Color(0xFF68C242).copy(alpha = 0.40f))
                drawQuadSub(path, face, 0.64f, 0.58f, 0.92f, 0.88f, Color(0xFF235217).copy(alpha = 0.48f))
            }
            BlockType.SAND -> {
                drawLineSub(face, 0.06f, 0.72f, 0.94f, 0.66f, lightTone.copy(alpha = 0.55f), 2.2f)
                drawLineSub(face, 0.08f, 0.42f, 0.92f, 0.36f, darkTone.copy(alpha = 0.32f), 2.2f)
                drawLineSub(face, 0.12f, 0.16f, 0.88f, 0.20f, lightTone.copy(alpha = 0.45f), 1.8f)
            }
            BlockType.WATER -> {
                val shift = (sin(time * 2.2f) * 0.08f)
                drawLineSub(face, (0.10f + shift).coerceIn(0f, 1f), 0.72f, (0.55f + shift).coerceIn(0f, 1f), 0.68f, Color.White.copy(alpha = 0.42f), 2.2f)
                drawLineSub(face, (0.38f - shift).coerceIn(0f, 1f), 0.34f, (0.86f - shift).coerceIn(0f, 1f), 0.30f, Color.White.copy(alpha = 0.35f), 1.8f)
            }
            BlockType.GLASS -> {
                drawLineSub(face, 0.04f, 0.04f, 0.96f, 0.04f, face.accent, 2.0f)
                drawLineSub(face, 0.04f, 0.96f, 0.96f, 0.96f, face.accent, 2.0f)
                drawLineSub(face, 0.04f, 0.04f, 0.04f, 0.96f, face.accent, 2.0f)
                drawLineSub(face, 0.96f, 0.04f, 0.96f, 0.96f, face.accent, 2.0f)
                drawLineSub(face, 0.18f, 0.20f, 0.42f, 0.48f, Color.White.copy(alpha = 0.65f), 2.4f)
            }
            BlockType.BRICK -> {
                drawQuadSub(path, face, 0.04f, 0.54f, 0.46f, 0.94f, lightTone.copy(alpha = 0.32f))
                drawQuadSub(path, face, 0.54f, 0.06f, 0.96f, 0.46f, darkTone.copy(alpha = 0.28f))
                val mortar = face.accent.copy(alpha = 0.78f)
                drawLineSub(face, 0f, 0.50f, 1f, 0.50f, mortar, 2.0f)
                drawLineSub(face, 0.50f, 0.50f, 0.50f, 1f, mortar, 1.8f)
                drawLineSub(face, 0.25f, 0f, 0.25f, 0.50f, mortar, 1.8f)
                drawLineSub(face, 0.75f, 0f, 0.75f, 0.50f, mortar, 1.8f)
            }
            BlockType.EMERALD_ORE, BlockType.COAL_ORE, BlockType.IRON_ORE, BlockType.DIAMOND_ORE -> {
                drawQuadSub(path, face, 0f, 0.40f, 1f, 0.65f, darkTone.copy(alpha = 0.22f))
                drawQuadSub(path, face, 0.18f, 0.22f, 0.38f, 0.42f, face.accent)
                drawQuadSub(path, face, 0.58f, 0.54f, 0.80f, 0.74f, face.accent)
                drawQuadSub(path, face, 0.28f, 0.68f, 0.46f, 0.84f, face.accent)
                if (block == BlockType.DIAMOND_ORE || block == BlockType.EMERALD_ORE) {
                    drawQuadSub(path, face, 0.62f, 0.62f, 0.72f, 0.70f, Color.White.copy(alpha = 0.75f))
                }
            }
            BlockType.CRAFTING_TABLE -> {
                if (face.faceKind == 0) {
                    // Iconic 3x3 crafting grid on top
                    drawQuadSub(path, face, 0.12f, 0.12f, 0.88f, 0.88f, Color(0xFFA87743))
                    drawLineSub(face, 0.38f, 0.12f, 0.38f, 0.88f, face.accent, 2.0f)
                    drawLineSub(face, 0.62f, 0.12f, 0.62f, 0.88f, face.accent, 2.0f)
                    drawLineSub(face, 0.12f, 0.38f, 0.88f, 0.38f, face.accent, 2.0f)
                    drawLineSub(face, 0.12f, 0.62f, 0.88f, 0.62f, face.accent, 2.0f)
                } else {
                    // Saw/hammer side tool silhouette
                    drawLineSub(face, 0.1f, 0.85f, 0.9f, 0.85f, face.accent, 2.2f)
                    drawQuadSub(path, face, 0.22f, 0.24f, 0.36f, 0.66f, Color(0xFF474C52))
                    drawQuadSub(path, face, 0.56f, 0.28f, 0.76f, 0.66f, Color(0xFFB3B8BE))
                }
            }
            BlockType.TNT -> {
                if (face.faceKind == 1) {
                    // Iconic white TNT band + dark vertical stripes
                    drawQuadSub(path, face, 0f, 0.32f, 1f, 0.68f, face.accent)
                    drawLineSub(face, 0.20f, 0.42f, 0.36f, 0.42f, Color.Black, 2.2f)
                    drawLineSub(face, 0.28f, 0.42f, 0.28f, 0.58f, Color.Black, 2.2f)
                    drawLineSub(face, 0.46f, 0.42f, 0.56f, 0.58f, Color.Black, 2.2f)
                    drawLineSub(face, 0.66f, 0.42f, 0.82f, 0.42f, Color.Black, 2.2f)
                    drawLineSub(face, 0.74f, 0.42f, 0.74f, 0.58f, Color.Black, 2.2f)
                } else {
                    drawQuadSub(path, face, 0.15f, 0.15f, 0.85f, 0.85f, Color(0xFF9C291E))
                    drawQuadSub(path, face, 0.44f, 0.44f, 0.56f, 0.56f, Color(0xFF2B2B2B))
                }
            }
            BlockType.GLOWSTONE -> {
                drawQuadSub(path, face, 0.08f, 0.12f, 0.44f, 0.48f, face.accent)
                drawQuadSub(path, face, 0.52f, 0.48f, 0.88f, 0.84f, face.accent)
                drawLineSub(face, 0f, 0.50f, 1f, 0.50f, Color(0xFF9E6E1E).copy(alpha = 0.65f), 2.0f)
                drawLineSub(face, 0.50f, 0f, 0.50f, 1f, Color(0xFF9E6E1E).copy(alpha = 0.65f), 2.0f)
            }
            BlockType.GOLD_BLOCK -> {
                drawQuadSub(path, face, 0.10f, 0.10f, 0.90f, 0.90f, lightTone.copy(alpha = 0.38f))
                drawLineSub(face, 0.18f, 0.82f, 0.82f, 0.18f, Color.White.copy(alpha = 0.48f), 2.4f)
            }
            BlockType.TORCH_BLOCK -> {
                drawQuadSub(path, face, 0.10f, 0.10f, 0.90f, 0.90f, Color(0xFFFFD54F))
                drawQuadSub(path, face, 0.24f, 0.24f, 0.76f, 0.76f, Color(0xFFFFF9C4))
                drawLineSub(face, 0.06f, 0.06f, 0.94f, 0.06f, face.accent, 2.2f)
                drawLineSub(face, 0.06f, 0.94f, 0.94f, 0.94f, face.accent, 2.2f)
            }
            BlockType.SNOW -> {
                drawQuadSub(path, face, 0.08f, 0.56f, 0.62f, 0.88f, Color.White.copy(alpha = 0.65f))
                drawQuadSub(path, face, 0.36f, 0.12f, 0.92f, 0.44f, Color(0xFFC6DDF2).copy(alpha = 0.45f))
            }
            BlockType.BEDROCK -> {
                drawQuadSub(path, face, 0.08f, 0.18f, 0.42f, 0.50f, Color(0xFF17191C).copy(alpha = 0.72f))
                drawQuadSub(path, face, 0.54f, 0.44f, 0.88f, 0.78f, Color(0xFF535961).copy(alpha = 0.52f))
            }
            BlockType.CHEST -> {
                if (face.faceKind == 1) {
                    drawLineSub(face, 0f, 0.68f, 1f, 0.68f, Color.Black.copy(alpha = 0.65f), 2.2f)
                    drawQuadSub(path, face, 0.42f, 0.52f, 0.58f, 0.74f, Color(0xFFDADEE2))
                } else {
                    drawLineSub(face, 0.08f, 0.08f, 0.92f, 0.08f, Color(0xFF5E3B16), 2.0f)
                }
            }
            BlockType.FURNACE -> {
                if (face.faceKind == 1) {
                    drawQuadSub(path, face, 0.20f, 0.54f, 0.80f, 0.80f, Color(0xFF232528))
                    drawQuadSub(path, face, 0.22f, 0.12f, 0.78f, 0.40f, Color(0xFF232528))
                    drawQuadSub(path, face, 0.28f, 0.16f, 0.72f, 0.28f, Color(0xFFFF7043))
                } else {
                    drawLineSub(face, 0.1f, 0.5f, 0.9f, 0.5f, darkTone, 1.8f)
                }
            }
            BlockType.BOOKSHELF -> {
                if (face.faceKind == 1) {
                    drawQuadSub(path, face, 0f, 0.82f, 1f, 1f, Color(0xFFBA8E54))
                    drawQuadSub(path, face, 0f, 0f, 1f, 0.18f, Color(0xFFBA8E54))
                    drawQuadSub(path, face, 0.08f, 0.22f, 0.28f, 0.78f, Color(0xFFC63E38))
                    drawQuadSub(path, face, 0.30f, 0.22f, 0.48f, 0.78f, Color(0xFF3E82C6))
                    drawQuadSub(path, face, 0.52f, 0.22f, 0.72f, 0.78f, Color(0xFFD4AC3D))
                    drawQuadSub(path, face, 0.74f, 0.22f, 0.92f, 0.78f, Color(0xFF3E9C4A))
                }
            }
            BlockType.BED -> {
                if (face.faceKind == 0) {
                    drawQuadSub(path, face, 0.06f, 0.58f, 0.94f, 0.94f, Color(0xFFF2F2F2))
                } else {
                    drawQuadSub(path, face, 0f, 0f, 1f, 0.32f, Color(0xFF8A5D2E))
                }
            }
            BlockType.LAVA -> {
                val pulse = sin(time * 3.0f) * 0.08f
                drawQuadSub(path, face, (0.14f + pulse).coerceIn(0f, 0.6f), 0.18f, 0.48f, 0.54f, Color(0xFFFFD54F))
                drawQuadSub(path, face, 0.52f, (0.50f - pulse).coerceIn(0.2f, 0.7f), 0.86f, 0.84f, Color(0xFFFF9800))
            }
            BlockType.RED_FLOWER -> {
                val cxF = (face.x0 + face.x1) * 0.5f
                val stemW = ((face.x1 - face.x0) * 0.14f).coerceAtLeast(2.2f)
                val topY = face.y3
                val botY = face.y0
                val hh = botY - topY
                drawRect(Color(0xFF3E8E27), Offset(cxF - stemW * 0.5f, topY + hh * 0.38f), Size(stemW, hh * 0.62f))
                drawRect(face.accent, Offset(cxF - hh * 0.22f, topY + hh * 0.12f), Size(hh * 0.44f, hh * 0.32f))
                drawRect(Color(0xFF212121), Offset(cxF - hh * 0.08f, topY + hh * 0.20f), Size(hh * 0.16f, hh * 0.14f))
            }
            BlockType.TALL_GRASS -> {
                val bw = face.x1 - face.x0
                val topY = face.y3
                val hh = face.y0 - topY
                drawRect(face.accent, Offset(face.x0 + bw * 0.20f, topY + hh * 0.32f), Size(bw * 0.14f, hh * 0.68f))
                drawRect(face.accent, Offset(face.x0 + bw * 0.44f, topY + hh * 0.15f), Size(bw * 0.16f, hh * 0.85f))
                drawRect(face.accent, Offset(face.x0 + bw * 0.68f, topY + hh * 0.38f), Size(bw * 0.14f, hh * 0.62f))
            }
            else -> Unit
        }
    }

    private fun DrawScope.drawQuadSub(
        path: Path,
        f: ProjectedFace,
        u0: Float, v0: Float,
        u1: Float, v1: Float,
        color: Color
    ) {
        val ax = bilerp(f.x0, f.x1, f.x2, f.x3, u0, v0)
        val ay = bilerp(f.y0, f.y1, f.y2, f.y3, u0, v0)
        val bx = bilerp(f.x0, f.x1, f.x2, f.x3, u1, v0)
        val by = bilerp(f.y0, f.y1, f.y2, f.y3, u1, v0)
        val cx = bilerp(f.x0, f.x1, f.x2, f.x3, u1, v1)
        val cy = bilerp(f.y0, f.y1, f.y2, f.y3, u1, v1)
        val dx = bilerp(f.x0, f.x1, f.x2, f.x3, u0, v1)
        val dy = bilerp(f.y0, f.y1, f.y2, f.y3, u0, v1)
        path.reset()
        path.moveTo(ax, ay)
        path.lineTo(bx, by)
        path.lineTo(cx, cy)
        path.lineTo(dx, dy)
        path.close()
        drawPath(path, color = color)
    }

    private fun DrawScope.drawLineSub(
        f: ProjectedFace,
        u0: Float, v0: Float,
        u1: Float, v1: Float,
        color: Color,
        strokeWidth: Float
    ) {
        val sx = bilerp(f.x0, f.x1, f.x2, f.x3, u0, v0)
        val sy = bilerp(f.y0, f.y1, f.y2, f.y3, u0, v0)
        val ex = bilerp(f.x0, f.x1, f.x2, f.x3, u1, v1)
        val ey = bilerp(f.y0, f.y1, f.y2, f.y3, u1, v1)
        drawLine(color, Offset(sx, sy), Offset(ex, ey), strokeWidth = strokeWidth)
    }

    private fun DrawScope.drawHeldItem(
        w: Float,
        h: Float,
        slot: HotbarSlot,
        swingProgress: Float,
        walkBob: Float
    ) {
        val s = (h * 0.22f).coerceIn(58f, 118f)
        val swingArc = sin(swingProgress * Math.PI.toFloat())
        val baseX = w * 0.72f - swingArc * s * 0.55f
        val baseY = h * 0.66f + sin(walkBob * 2f) * 6f - swingArc * s * 0.35f

        when (slot) {
            is HotbarSlot.Block -> {
                val b = slot.blockType
                if (b == BlockType.RED_FLOWER) {
                    drawRect(Color(0xFF3E8E27), Offset(baseX + s * 0.42f, baseY + s * 0.36f), Size(s * 0.12f, s * 0.52f))
                    drawRect(Color(0xFFE53935), Offset(baseX + s * 0.24f, baseY + s * 0.14f), Size(s * 0.48f, s * 0.32f))
                    drawRect(Color(0xFF212121), Offset(baseX + s * 0.40f, baseY + s * 0.22f), Size(s * 0.16f, s * 0.14f))
                } else if (b == BlockType.TALL_GRASS) {
                    drawRect(Color(0xFF56B438), Offset(baseX + s * 0.22f, baseY + s * 0.34f), Size(s * 0.12f, s * 0.54f))
                    drawRect(Color(0xFF69CA48), Offset(baseX + s * 0.42f, baseY + s * 0.16f), Size(s * 0.14f, s * 0.72f))
                    drawRect(Color(0xFF479D2D), Offset(baseX + s * 0.64f, baseY + s * 0.38f), Size(s * 0.12f, s * 0.50f))
                } else {
                    val topBmp = MinecraftTextures.getPbr(b, 0, 0, isDay = true, isPowered = false, engineStage = 0, variant = 0)
                    val leftBmp = MinecraftTextures.getPbr(b, 3, 1, isDay = true, isPowered = false, engineStage = 0, variant = 0)
                    val rightBmp = MinecraftTextures.getPbr(b, 4, 1, isDay = true, isPowered = false, engineStage = 0, variant = 0)
                    val specInfo = MinecraftTextures.getSpecularity(b, false)
                    val nc = drawContext.canvas.nativeCanvas
                    EmissiveBloomRenderer.drawHeldGlow(nc, b, baseX + s * 0.45f, baseY + s * 0.46f, s * 1.05f)
                    pixelPaint.alpha = if (b == BlockType.WATER) 210 else 255

                    val topPts = floatArrayOf(
                        baseX, baseY + s * 0.22f,
                        baseX + s * 0.45f, baseY,
                        baseX + s * 0.90f, baseY + s * 0.22f,
                        baseX + s * 0.45f, baseY + s * 0.44f
                    )
                    val leftPts = floatArrayOf(
                        baseX, baseY + s * 0.22f,
                        baseX + s * 0.45f, baseY + s * 0.44f,
                        baseX + s * 0.45f, baseY + s * 0.92f,
                        baseX, baseY + s * 0.70f
                    )
                    val rightPts = floatArrayOf(
                        baseX + s * 0.45f, baseY + s * 0.44f,
                        baseX + s * 0.90f, baseY + s * 0.22f,
                        baseX + s * 0.90f, baseY + s * 0.70f,
                        baseX + s * 0.45f, baseY + s * 0.92f
                    )

                    val top = Path().apply {
                        moveTo(topPts[0], topPts[1]); lineTo(topPts[2], topPts[3])
                        lineTo(topPts[4], topPts[5]); lineTo(topPts[6], topPts[7]); close()
                    }
                    val left = Path().apply {
                        moveTo(leftPts[0], leftPts[1]); lineTo(leftPts[2], leftPts[3])
                        lineTo(leftPts[4], leftPts[5]); lineTo(leftPts[6], leftPts[7]); close()
                    }
                    val right = Path().apply {
                        moveTo(rightPts[0], rightPts[1]); lineTo(rightPts[2], rightPts[3])
                        lineTo(rightPts[4], rightPts[5]); lineTo(rightPts[6], rightPts[7]); close()
                    }

                    if (texMatrix.setPolyToPoly(SRC_TOP, 0, topPts, 0, 4)) {
                        nc.drawBitmap(topBmp, texMatrix, pixelPaint)
                        if (specInfo.isGlossyOrMetallic) {
                            drawPath(
                                top,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        specInfo.specularColor.copy(alpha = 0.28f),
                                        Color.Transparent
                                    ),
                                    start = Offset(topPts[0], topPts[1]),
                                    end = Offset(topPts[4], topPts[5])
                                )
                            )
                        }
                    } else {
                        drawPath(top, color = b.topColor)
                    }
                    if (texMatrix.setPolyToPoly(SRC_TOP, 0, leftPts, 0, 4)) {
                        nc.drawBitmap(leftBmp, texMatrix, pixelPaint)
                        drawPath(left, color = Color.Black.copy(alpha = 0.12f))
                        if (specInfo.isGlossyOrMetallic) {
                            drawPath(left, color = specInfo.specularColor.copy(alpha = 0.10f))
                        }
                    } else {
                        drawPath(left, color = b.sideColor)
                    }
                    if (texMatrix.setPolyToPoly(SRC_TOP, 0, rightPts, 0, 4)) {
                        nc.drawBitmap(rightBmp, texMatrix, pixelPaint)
                        drawPath(right, color = Color.Black.copy(alpha = 0.28f))
                    } else {
                        drawPath(right, color = shadeColor(b.sideColor, 0.72f))
                    }
                    drawPath(top, color = Color.Black.copy(alpha = 0.26f), style = Stroke(1.6f))
                    drawPath(left, color = Color.Black.copy(alpha = 0.26f), style = Stroke(1.6f))
                    drawPath(right, color = Color.Black.copy(alpha = 0.26f), style = Stroke(1.6f))
                }
            }
            is HotbarSlot.Tool -> {
                val tx = baseX + s * 0.1f
                val ty = baseY + s * 0.1f
                val handleColor = Color(0xFF7D532B)
                val headColor = if (slot.toolType == ToolType.SWORD) Color(0xFF42E5EA) else Color(0xFFD5DCE2)
                when (slot.toolType) {
                    ToolType.PICKAXE -> {
                        drawLine(handleColor, Offset(tx + s * 0.65f, ty + s * 0.85f), Offset(tx + s * 0.18f, ty + s * 0.28f), strokeWidth = 11f)
                        drawLine(headColor, Offset(tx, ty + s * 0.42f), Offset(tx + s * 0.50f, ty + s * 0.08f), strokeWidth = 12f)
                    }
                    ToolType.SWORD -> {
                        drawLine(handleColor, Offset(tx + s * 0.65f, ty + s * 0.85f), Offset(tx + s * 0.18f, ty + s * 0.28f), strokeWidth = 11f)
                        drawLine(headColor, Offset(tx + s * 0.35f, ty + s * 0.45f), Offset(tx - s * 0.05f, ty - s * 0.02f), strokeWidth = 14f)
                    }
                    ToolType.BOW -> {
                        drawLine(handleColor, Offset(tx + s * 0.22f, ty + s * 0.06f), Offset(tx + s * 0.58f, ty + s * 0.46f), strokeWidth = 10f)
                        drawLine(handleColor, Offset(tx + s * 0.58f, ty + s * 0.46f), Offset(tx + s * 0.22f, ty + s * 0.88f), strokeWidth = 10f)
                        drawLine(Color(0xFFE0E0E0), Offset(tx + s * 0.22f, ty + s * 0.06f), Offset(tx + s * 0.22f, ty + s * 0.88f), strokeWidth = 3f)
                        drawLine(Color(0xFFAE8048), Offset(tx - s * 0.05f, ty + s * 0.46f), Offset(tx + s * 0.55f, ty + s * 0.46f), strokeWidth = 5f)
                    }
                }
            }
            is HotbarSlot.Food -> {
                val fx0 = baseX + s * 0.2f
                val fy0 = baseY + s * 0.25f
                val color = when (slot.foodType) {
                    FoodType.COOKED_BEEF -> Color(0xFFA84C2C)
                    FoodType.APPLE -> Color(0xFFE53935)
                    FoodType.GOLDEN_APPLE -> Color(0xFFEAB308)
                }
                drawRect(color = color, topLeft = Offset(fx0, fy0), size = Size(s * 0.48f, s * 0.42f))
                drawRect(color = Color(0xFFF3D5B5), topLeft = Offset(fx0 + s * 0.08f, fy0 + s * 0.08f), size = Size(s * 0.14f, s * 0.14f))
            }
            HotbarSlot.Empty -> {
                // First-person Steve empty hand
                val handX = baseX + s * 0.25f
                val handY = baseY + s * 0.26f
                drawRect(color = Color(0xFFB58969), topLeft = Offset(handX, handY), size = Size(s * 0.42f, s * 0.68f))
                drawRect(color = Color(0xFF966C4E), topLeft = Offset(handX + s * 0.28f, handY), size = Size(s * 0.14f, s * 0.68f))
                drawRect(color = Color(0xFF289094), topLeft = Offset(handX, handY + s * 0.48f), size = Size(s * 0.42f, s * 0.20f))
            }
            HotbarSlot.InventoryMore -> Unit
        }
    }

    private fun shadeColor(c: Color, factor: Float): Color = Color(
        red = (c.red * factor).coerceIn(0f, 1f),
        green = (c.green * factor).coerceIn(0f, 1f),
        blue = (c.blue * factor).coerceIn(0f, 1f),
        alpha = c.alpha
    )

    private fun bilerp(p0: Float, p1: Float, p2: Float, p3: Float, u: Float, v: Float): Float {
        val top = p0 + (p1 - p0) * u
        val bot = p3 + (p2 - p3) * u
        return top + (bot - top) * v
    }

    fun normalizeYaw(yaw: Float): Float {
        var y = yaw
        val twoPi = (Math.PI * 2.0).toFloat()
        while (y > Math.PI) y -= twoPi
        while (y < -Math.PI) y += twoPi
        return y
    }

    fun facingLabel(yaw: Float): String {
        val deg = (((-Math.toDegrees(yaw.toDouble())) % 360.0) + 360.0) % 360.0
        return when {
            deg < 45 || deg >= 315 -> "N"
            deg < 135 -> "E"
            deg < 225 -> "S"
            else -> "W"
        }
    }
}
