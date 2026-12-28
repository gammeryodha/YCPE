package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.data.BlockType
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
import kotlin.math.sin

/**
 * Real-time planar reflection engine rendered from a virtual camera mirrored across the active
 * horizontal water plane (y = planeY). The result is captured once per frame into a reusable
 * half-resolution offscreen Bitmap (authentic soft water blur + zero GC churn), then clipped
 * directly into depth-sorted water surface quads with wave ripple wobble and Fresnel blending.
 */
object PlanarReflectionRenderer {

    private var reflBitmap: Bitmap? = null
    private var reflCanvas: Canvas? = null
    private var bufW: Int = 0
    private var bufH: Int = 0

    private val facePaint = Paint().apply {
        isAntiAlias = false
        style = Paint.Style.FILL
    }
    private val skyPaint = Paint().apply {
        isAntiAlias = false
        style = Paint.Style.FILL
    }
    private val blitPaint = Paint().apply {
        isFilterBitmap = true
        isAntiAlias = true
    }
    private val reflMatrix = Matrix()
    private val clipPath = Path()
    private val quadPath = Path()

    private class ReflFace(
        val x0: Float, val y0: Float,
        val x1: Float, val y1: Float,
        val x2: Float, val y2: Float,
        val x3: Float, val y3: Float,
        val depth: Float,
        val argb: Int
    )

    private val reflPool = ArrayList<ReflFace>(640)
    private val FACE_NORMALS = arrayOf(
        intArrayOf(0, 1, 0),
        intArrayOf(0, -1, 0),
        intArrayOf(0, 0, -1),
        intArrayOf(0, 0, 1),
        intArrayOf(1, 0, 0),
        intArrayOf(-1, 0, 0)
    )
    private val FACE_VERTS = arrayOf(
        floatArrayOf(0f, 1f, 0f, 1f, 1f, 0f, 1f, 1f, 1f, 0f, 1f, 1f),
        floatArrayOf(0f, 0f, 1f, 1f, 0f, 1f, 1f, 0f, 0f, 0f, 0f, 0f),
        floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 1f, 1f, 0f),
        floatArrayOf(0f, 0f, 1f, 1f, 0f, 1f, 1f, 1f, 1f, 0f, 1f, 1f),
        floatArrayOf(1f, 0f, 1f, 1f, 0f, 0f, 1f, 1f, 0f, 1f, 1f, 1f),
        floatArrayOf(0f, 0f, 0f, 0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f, 0f)
    )
    private val sxBuf = FloatArray(4)
    private val syBuf = FloatArray(4)

    var activePlaneY: Float = Float.NaN
        private set

    fun renderReflectionBuffer(
        fullW: Float,
        fullH: Float,
        planeY: Float,
        world: VoxelWorld,
        mobs: List<MobEntity>,
        camX: Float,
        camY: Float,
        camZ: Float,
        yaw: Float,
        pitch: Float,
        isDay: Boolean,
        isRaining: Boolean,
        renderDistance: Int,
        cloudTime: Float
    ): Boolean {
        if (camY <= planeY + 0.08f || fullW < 32f || fullH < 32f) {
            activePlaneY = Float.NaN
            return false
        }

        val targetW = (fullW * 0.5f).toInt().coerceIn(64, 960)
        val targetH = (fullH * 0.5f).toInt().coerceIn(64, 600)
        if (reflBitmap == null || bufW != targetW || bufH != targetH) {
            reflBitmap?.recycle()
            reflBitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            reflCanvas = Canvas(reflBitmap!!)
            bufW = targetW
            bufH = targetH
        }

        val canvas = reflCanvas ?: return false
        val rw = bufW.toFloat()
        val rh = bufH.toFloat()

        // Virtual camera mirrored strictly across y = planeY with inverted pitch
        val refCamY = 2f * planeY - camY
        val refPitch = -pitch
        val sinY = sin(yaw)
        val cosY = cos(yaw)
        val sinP = sin(refPitch)
        val cosP = cos(refPitch)

        val fx = -sinY * cosP
        val fy = sinP
        val fz = -cosY * cosP
        val rx = cosY
        val rz = -sinY
        val ux = sinY * sinP
        val uy = cosP
        val uz = cosY * sinP

        val focal = (rh * 0.92f).coerceAtLeast(120f)
        val cx = rw * 0.5f
        val cy = rh * 0.5f

        // 1. Mirrored Sky gradient, Sun/Moon, and Drifting Clouds
        drawReflectedSky(canvas, rw, rh, yaw, refPitch, isDay, isRaining, cloudTime)

        val fogColor = when {
            isRaining && isDay -> Color(0xFF7B8E9F)
            isDay -> SkyHorizon
            else -> NightSkyHorizon
        }
        val maxDist = (renderDistance.toFloat() * 0.92f).coerceIn(7f, 16f)
        val maxDistSq = maxDist * maxDist
        val minBlockY = planeY.toInt().coerceIn(WORLD_MIN_Y, WORLD_MAX_Y)
        val minX = (camX - maxDist).toInt().coerceAtLeast(WORLD_MIN_X)
        val maxX = (camX + maxDist).toInt().coerceAtMost(WORLD_MAX_X)
        val minZ = (camZ - maxDist).toInt().coerceAtLeast(WORLD_MIN_Z)
        val maxZ = (camZ + maxDist).toInt().coerceAtMost(WORLD_MAX_Z)

        reflPool.clear()

        // 2. Project above-water voxel faces from mirrored camera
        for (bx in minX..maxX) {
            val dxC = (bx + 0.5f) - camX
            for (bz in minZ..maxZ) {
                val dzC = (bz + 0.5f) - camZ
                if (dxC * dxC + dzC * dzC > maxDistSq) continue
                for (by in minBlockY..WORLD_MAX_Y) {
                    val block = world.getBlock(bx, by, bz)
                    if (block == BlockType.AIR || block == BlockType.WATER) continue
                    val dyC = (by + 0.5f) - refCamY
                    if (dxC * fx + dyC * fy + dzC * fz < -1.4f) continue

                    // Compact reflected silhouette for flowers / tall grass
                    if (block == BlockType.RED_FLOWER || block == BlockType.TALL_GRASS) {
                        val wx = bx + 0.5f - camX
                        val wy = by + 0.42f - refCamY
                        val wz = bz + 0.5f - camZ
                        val cz = wx * fx + wy * fy + wz * fz
                        if (cz > 0.35f) {
                            val sc = focal / cz
                            val px = cx + (wx * rx + wz * rz) * sc
                            val py = cy - (wx * ux + wy * uy + wz * uz) * sc
                            val hw = (0.28f * sc).coerceIn(2f, 24f)
                            val hh = (0.36f * sc).coerceIn(3f, 28f)
                            reflPool.add(
                                ReflFace(
                                    px - hw, py + hh, px + hw, py + hh,
                                    px + hw, py - hh, px - hw, py - hh,
                                    cz, shadeArgb(block.topColor, if (isDay) 1f else 0.5f, fogColor, 0.1f)
                                )
                            )
                        }
                        continue
                    }

                    for (f in 0..5) {
                        val n = FACE_NORMALS[f]
                        val nb = world.getBlock(bx + n[0], by + n[1], bz + n[2])
                        if (nb != BlockType.AIR && (!nb.isTransparent || nb == block)) continue
                        val toX = (bx + 0.5f + n[0] * 0.5f) - camX
                        val toY = (by + 0.5f + n[1] * 0.5f) - refCamY
                        val toZ = (bz + 0.5f + n[2] * 0.5f) - camZ
                        if (toX * n[0] + toY * n[1] + toZ * n[2] >= 0f) continue

                        val verts = FACE_VERTS[f]
                        var allBehind = true
                        var dSum = 0f
                        for (v in 0..3) {
                            val wx = bx + verts[v * 3] - camX
                            val wy = by + verts[v * 3 + 1] - refCamY
                            val wz = bz + verts[v * 3 + 2] - camZ
                            val cz = wx * fx + wy * fy + wz * fz
                            if (cz >= 0.2f) allBehind = false
                            val safeZ = if (cz < 0.2f) 0.2f else cz
                            val sc = focal / safeZ
                            sxBuf[v] = cx + (wx * rx + wz * rz) * sc
                            syBuf[v] = cy - (wx * ux + wy * uy + wz * uz) * sc
                            dSum += cz
                        }
                        if (allBehind) continue
                        val minSx = minOf(sxBuf[0], sxBuf[1], sxBuf[2], sxBuf[3])
                        val maxSx = maxOf(sxBuf[0], sxBuf[1], sxBuf[2], sxBuf[3])
                        val minSy = minOf(syBuf[0], syBuf[1], syBuf[2], syBuf[3])
                        val maxSy = maxOf(syBuf[0], syBuf[1], syBuf[2], syBuf[3])
                        if (maxSx < -20f || minSx > rw + 20f || maxSy < -20f || minSy > rh + 20f) continue

                        val avgD = dSum * 0.25f
                        val isEmissive = block.lightEmission >= 6
                        val baseCol = when (f) {
                            0 -> block.topColor
                            1 -> block.bottomColor
                            else -> block.sideColor
                        }
                        val shade = when {
                            isEmissive -> 1.05f
                            f == 0 -> if (isDay) 1.0f else 0.48f
                            f == 1 -> if (isDay) 0.55f else 0.26f
                            f == 2 || f == 3 -> if (isDay) 0.84f else 0.38f
                            else -> if (isDay) 0.72f else 0.32f
                        }
                        val fogT = if (isEmissive) 0f else ((avgD - maxDist * 0.45f) / (maxDist * 0.55f)).coerceIn(0f, 0.70f)
                        reflPool.add(
                            ReflFace(
                                sxBuf[0], syBuf[0], sxBuf[1], syBuf[1],
                                sxBuf[2], syBuf[2], sxBuf[3], syBuf[3],
                                avgD, shadeArgb(baseCol, shade, fogColor, fogT)
                            )
                        )
                    }
                }
            }
        }

        // 3. Project simplified above-water Mob silhouettes into the planar reflection
        for (mob in mobs) {
            if (mob.y < planeY - 0.3f) continue
            val mdx = mob.x - camX
            val mdy = (mob.y + 0.7f) - refCamY
            val mdz = mob.z - camZ
            if (mdx * mdx + mdz * mdz > maxDistSq) continue
            val cz = mdx * fx + mdy * fy + mdz * fz
            if (cz < 0.35f) continue
            val sc = focal / cz
            val px = cx + (mdx * rx + mdz * rz) * sc
            val py = cy - (mdx * ux + mdy * uy + mdz * uz) * sc
            val hw = (0.30f * sc).coerceIn(3f, 28f)
            val hh = (0.72f * sc).coerceIn(5f, 54f)
            val mColor = when (mob.kind) {
                MobKind.PIG -> Color(0xFFF19CA9)
                MobKind.COW -> Color(0xFF5A3E2B)
                MobKind.SHEEP -> Color(0xFFF0EFEA)
                MobKind.ZOMBIE -> Color(0xFF3E8968)
                MobKind.CREEPER -> Color(0xFF4BB543)
                MobKind.SKELETON -> Color(0xFFDADEE2)
                MobKind.CHICKEN -> Color(0xFFF6F6F2)
                MobKind.SPIDER -> Color(0xFF2B282C)
            }
            reflPool.add(
                ReflFace(
                    px - hw, py + hh, px + hw, py + hh,
                    px + hw, py - hh, px - hw, py - hh,
                    cz, shadeArgb(mColor, if (isDay) 0.95f else 0.5f, fogColor, 0.15f)
                )
            )
        }

        reflPool.sortByDescending { it.depth }
        for (i in 0 until reflPool.size) {
            val rf = reflPool[i]
            quadPath.reset()
            quadPath.moveTo(rf.x0, rf.y0)
            quadPath.lineTo(rf.x1, rf.y1)
            quadPath.lineTo(rf.x2, rf.y2)
            quadPath.lineTo(rf.x3, rf.y3)
            quadPath.close()
            facePaint.color = rf.argb
            canvas.drawPath(quadPath, facePaint)
        }

        activePlaneY = planeY
        return true
    }

    /**
     * Composites the mirrored planar reflection cleanly inside a single depth-sorted water quad
     * using exact vertical reflection inversion (sy_main = h - sy_ref) plus subtle animated ripple wobble.
     */
    fun drawReflectedQuad(
        nativeCanvas: Canvas,
        fullW: Float,
        fullH: Float,
        x0: Float, y0: Float,
        x1: Float, y1: Float,
        x2: Float, y2: Float,
        x3: Float, y3: Float,
        depth: Float,
        fresnelFactor: Float,
        cloudTime: Float
    ) {
        val bmp = reflBitmap ?: return
        if (bufW <= 0 || bufH <= 0) return

        clipPath.reset()
        clipPath.moveTo(x0, y0)
        clipPath.lineTo(x1, y1)
        clipPath.lineTo(x2, y2)
        clipPath.lineTo(x3, y3)
        clipPath.close()

        val waveX = sin(cloudTime * 3.1f + depth * 1.45f) * 3.2f
        val waveY = cos(cloudTime * 2.4f + depth * 0.95f) * 1.4f

        reflMatrix.reset()
        reflMatrix.setScale(fullW / bufW.toFloat(), -fullH / bufH.toFloat())
        reflMatrix.postTranslate(waveX, fullH + waveY)

        blitPaint.alpha = (fresnelFactor.coerceIn(0.32f, 0.80f) * 255f).toInt()
        nativeCanvas.save()
        nativeCanvas.clipPath(clipPath)
        nativeCanvas.drawBitmap(bmp, reflMatrix, blitPaint)
        nativeCanvas.restore()
    }

    private fun drawReflectedSky(
        canvas: Canvas,
        w: Float,
        h: Float,
        yaw: Float,
        refPitch: Float,
        isDay: Boolean,
        isRaining: Boolean,
        cloudTime: Float
    ) {
        val c0: Color; val c1: Color; val c2: Color
        when {
            isRaining && isDay -> { c0 = Color(0xFF4B5E73); c1 = Color(0xFF6B7F94); c2 = Color(0xFF8C9EAE) }
            isRaining -> { c0 = Color(0xFF0A101D); c1 = Color(0xFF151F30); c2 = Color(0xFF243145) }
            isDay -> { c0 = SkyTop; c1 = SkyMid; c2 = SkyHorizon }
            else -> { c0 = NightSkyTop; c1 = NightSkyMid; c2 = NightSkyHorizon }
        }
        skyPaint.shader = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(c0.toArgb(), c1.toArgb(), c2.toArgb()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, skyPaint)
        skyPaint.shader = null

        val horizonY = h * 0.54f + sin(refPitch) * h * 0.6f
        val sunAngle = ((yaw % (Math.PI.toFloat() * 2f)) + Math.PI.toFloat() * 2f) % (Math.PI.toFloat() * 2f)
        val sunX = w * 0.78f + sin(sunAngle) * w * 0.35f
        val sunY = (horizonY - h * 0.34f).coerceIn(h * 0.04f, h * 0.45f)
        val sunSize = h * 0.14f

        if (isDay) {
            facePaint.color = SunGlow.copy(alpha = 0.35f).toArgb()
            canvas.drawRect(sunX - sunSize * 0.3f, sunY - sunSize * 0.3f, sunX + sunSize * 1.3f, sunY + sunSize * 1.3f, facePaint)
            facePaint.color = SunYellow.toArgb()
            canvas.drawRect(sunX, sunY, sunX + sunSize, sunY + sunSize, facePaint)
            facePaint.color = Color.White.copy(alpha = 0.90f).toArgb()
            canvas.drawRect(sunX + sunSize * 0.16f, sunY + sunSize * 0.16f, sunX + sunSize * 0.84f, sunY + sunSize * 0.84f, facePaint)
        } else {
            facePaint.color = Color(0xFFE3EDFF).toArgb()
            canvas.drawRect(sunX, sunY, sunX + sunSize * 0.85f, sunY + sunSize * 0.85f, facePaint)
            for (i in 0..14) {
                val sx = ((i * 61f + yaw * 70f) % w + w) % w
                val sy = (i * 33f) % (horizonY.coerceAtLeast(40f))
                facePaint.color = Color.White.copy(alpha = 0.65f).toArgb()
                canvas.drawRect(sx, sy, sx + 2.5f, sy + 2.5f, facePaint)
            }
        }

        val cloudCol = (if (isDay) Color.White.copy(alpha = 0.85f) else Color(0xFF47577A).copy(alpha = 0.55f)).toArgb()
        facePaint.color = cloudCol
        for (i in 0..5) {
            val bx = ((i * w * 0.28f + cloudTime * 5f + yaw * 80f) % (w + 130f) + (w + 130f)) % (w + 130f) - 65f
            val by = h * (0.10f + (i % 3) * 0.08f) + sin(refPitch) * h * 0.2f
            val cw = 46f + (i % 3) * 22f
            val ch = 12f + (i % 2) * 5f
            canvas.drawRect(bx, by, bx + cw, by + ch, facePaint)
        }
    }

    private fun shadeArgb(c: Color, factor: Float, fog: Color, fogT: Float): Int {
        val r0 = (c.red * factor).coerceIn(0f, 1f)
        val g0 = (c.green * factor).coerceIn(0f, 1f)
        val b0 = (c.blue * factor).coerceIn(0f, 1f)
        val r = ((r0 + (fog.red - r0) * fogT) * 255f).toInt().coerceIn(0, 255)
        val g = ((g0 + (fog.green - g0) * fogT) * 255f).toInt().coerceIn(0, 255)
        val b = ((b0 + (fog.blue - b0) * fogT) * 255f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}
