package com.example.engine

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.example.data.BlockType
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
    val block: BlockType,
    val faceKind: Int, // 0=top, 1=side, 2=bottom
    val isTargeted: Boolean
)

/**
 * Real-time 3D perspective voxel renderer on Compose Canvas.
 * Draws culled cube faces with directional sunlight shading, sky, clouds, sun/moon,
 * targeted block wireframe, particles, and held-item viewmodel.
 */
object VoxelRenderer {

    private val facePool = ArrayList<ProjectedFace>(2048)

    // Pre-allocated unit cube face definitions (CCW winding outward)
    // Top (+Y), Bottom (-Y), North (-Z), South (+Z), East (+X), West (-X)
    private val FACE_NORMALS = arrayOf(
        intArrayOf(0, 1, 0),
        intArrayOf(0, -1, 0),
        intArrayOf(0, 0, -1),
        intArrayOf(0, 0, 1),
        intArrayOf(1, 0, 0),
        intArrayOf(-1, 0, 0)
    )

    private val FACE_VERTS = arrayOf(
        // Top (+Y)
        floatArrayOf(0f, 1f, 0f, 1f, 1f, 0f, 1f, 1f, 1f, 0f, 1f, 1f),
        // Bottom (-Y)
        floatArrayOf(0f, 0f, 1f, 1f, 0f, 1f, 1f, 0f, 0f, 0f, 0f, 0f),
        // North (-Z)
        floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 1f, 1f, 0f),
        // South (+Z)
        floatArrayOf(0f, 0f, 1f, 1f, 0f, 1f, 1f, 1f, 1f, 0f, 1f, 1f),
        // East (+X)
        floatArrayOf(1f, 0f, 1f, 1f, 0f, 0f, 1f, 1f, 0f, 1f, 1f, 1f),
        // West (-X)
        floatArrayOf(0f, 0f, 0f, 0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f, 0f)
    )

    fun render(
        drawScope: DrawScope,
        world: VoxelWorld,
        camX: Float,
        camY: Float,
        camZ: Float,
        yaw: Float,
        pitch: Float,
        isDay: Boolean,
        renderDistance: Int,
        targetedHit: RaycastHit?,
        particles: List<BlockParticle>,
        heldSlot: HotbarSlot,
        swingProgress: Float,
        walkBob: Float,
        cloudTime: Float
    ) = with(drawScope) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@with

        // 1. Sky gradient + Sun/Moon + Blocky Clouds
        drawSky(w, h, yaw, pitch, isDay, cloudTime)

        val focal = (h * 0.92f).coerceAtLeast(240f)
        val cx = w * 0.5f
        val cy = h * 0.5f

        val sinY = sin(yaw)
        val cosY = cos(yaw)
        val sinP = sin(pitch)
        val cosP = cos(pitch)

        val fogColor = if (isDay) SkyHorizon else NightSkyHorizon
        val maxDist = renderDistance.toFloat().coerceIn(7f, 18f)
        val maxDistSq = maxDist * maxDist

        facePool.clear()
        val reusedPath = Path()

        val minX = (camX - maxDist).toInt().coerceAtLeast(WORLD_MIN_X)
        val maxX = (camX + maxDist).toInt().coerceAtMost(WORLD_MAX_X)
        val minZ = (camZ - maxDist).toInt().coerceAtLeast(WORLD_MIN_Z)
        val maxZ = (camZ + maxDist).toInt().coerceAtMost(WORLD_MAX_Z)

        // Transform helper: world -> camera space where +Z is forward!
        // Forward vector is (-sinY * cosP, sinP, -cosY * cosP)
        // Right vector is (cosY, 0, -sinY)
        // Up vector is (sinY * sinP, cosP, cosY * sinP)
        val fx = -sinY * cosP
        val fy = sinP
        val fz = -cosY * cosP

        val rx = cosY
        val rz = -sinY

        val ux = sinY * sinP
        val uy = cosP
        val uz = cosY * sinP

        for (bx in minX..maxX) {
            val dxC = (bx + 0.5f) - camX
            for (bz in minZ..maxZ) {
                val dzC = (bz + 0.5f) - camZ
                val horizDistSq = dxC * dxC + dzC * dzC
                if (horizDistSq > maxDistSq) continue

                for (by in WORLD_MIN_Y..WORLD_MAX_Y) {
                    val block = world.getBlock(bx, by, bz)
                    if (block == BlockType.AIR) continue

                    val isTargeted = targetedHit != null &&
                        targetedHit.blockX == bx &&
                        targetedHit.blockY == by &&
                        targetedHit.blockZ == bz

                    val dyC = (by + 0.5f) - camY
                    val dotCenter = dxC * fx + dyC * fy + dzC * fz
                    if (dotCenter < -1.5f) continue

                    for (f in 0..5) {
                        val n = FACE_NORMALS[f]
                        val nbX = bx + n[0]
                        val nbY = by + n[1]
                        val nbZ = bz + n[2]
                        val neighbor = world.getBlock(nbX, nbY, nbZ)

                        // Cull hidden internal faces
                        if (neighbor != BlockType.AIR && (!neighbor.isTransparent || neighbor == block)) {
                            continue
                        }

                        // Backface cull relative to camera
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

                        for (v in 0..3) {
                            val wx = bx + verts[v * 3] - camX
                            val wy = by + verts[v * 3 + 1] - camY
                            val wz = bz + verts[v * 3 + 2] - camZ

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

                        // Simple 2D screen bounds cull
                        val minSx = minOf(sx[0], sx[1], sx[2], sx[3])
                        val maxSx = maxOf(sx[0], sx[1], sx[2], sx[3])
                        val minSy = minOf(sy[0], sy[1], sy[2], sy[3])
                        val maxSy = maxOf(sy[0], sy[1], sy[2], sy[3])
                        if (maxSx < -40f || minSx > w + 40f || maxSy < -40f || minSy > h + 40f) continue

                        val avgDepth = depthSum * 0.25f
                        val shadeFactor = when (f) {
                            0 -> if (isDay) 1.0f else 0.56f
                            1 -> if (isDay) 0.52f else 0.28f
                            2, 3 -> if (isDay) 0.80f else 0.44f
                            else -> if (isDay) 0.68f else 0.36f
                        }
                        val baseColor = when (f) {
                            0 -> block.topColor
                            1 -> block.bottomColor
                            else -> block.sideColor
                        }
                        val shaded = shadeColor(baseColor, shadeFactor)
                        val fogT = ((avgDepth - (maxDist * 0.55f)) / (maxDist * 0.45f)).coerceIn(0f, 0.72f)
                        val finalColor = if (block == BlockType.TORCH_BLOCK) {
                            baseColor
                        } else {
                            lerp(shaded, fogColor, fogT)
                        }
                        val finalAccent = lerp(shadeColor(block.sideAccent, shadeFactor), fogColor, fogT)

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
                                isTargeted = isTargeted
                            )
                        )
                    }
                }
            }
        }

        // Painter's algorithm: farthest first
        facePool.sortByDescending { it.depth }

        val subtleEdge = Color.Black.copy(alpha = if (isDay) 0.16f else 0.28f)
        for (i in 0 until facePool.size) {
            val face = facePool[i]
            reusedPath.reset()
            reusedPath.moveTo(face.x0, face.y0)
            reusedPath.lineTo(face.x1, face.y1)
            reusedPath.lineTo(face.x2, face.y2)
            reusedPath.lineTo(face.x3, face.y3)
            reusedPath.close()

            drawPath(path = reusedPath, color = face.color)

            // Crisp voxel texture details on nearby faces
            if (face.depth < 12f) {
                drawFaceDetails(face, reusedPath)
            }

            if (face.isTargeted) {
                drawPath(path = reusedPath, color = Color.White.copy(alpha = 0.20f))
                drawPath(path = reusedPath, color = Color.Black.copy(alpha = 0.85f), style = Stroke(width = 3.2f))
                drawPath(path = reusedPath, color = Color.White.copy(alpha = 0.72f), style = Stroke(width = 1.4f))
            } else if (face.depth < 11f) {
                drawPath(path = reusedPath, color = subtleEdge, style = Stroke(width = 0.9f))
            }
        }

        // 2. Break / place particles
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

        // 3. Held block / tool viewmodel in bottom-right
        drawHeldItem(w, h, heldSlot, swingProgress, walkBob)
    }

    private fun DrawScope.drawSky(
        w: Float,
        h: Float,
        yaw: Float,
        pitch: Float,
        isDay: Boolean,
        cloudTime: Float
    ) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = if (isDay) listOf(SkyTop, SkyMid, SkyHorizon)
                else listOf(NightSkyTop, NightSkyMid, NightSkyHorizon)
            ),
            size = Size(w, h)
        )

        val horizonY = h * 0.54f + sin(pitch) * h * 0.6f

        // Square Sun or Moon drifting smoothly across yaw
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
        } else {
            // Stars
            for (i in 0..24) {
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
        }

        // Blocky white pixel clouds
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

    private fun DrawScope.drawFaceDetails(face: ProjectedFace, path: Path) {
        when (face.block) {
            BlockType.GRASS -> {
                if (face.faceKind == 1) {
                    // Grass lip hanging down top 24% of dirt side face
                    path.reset()
                    val t = 0.24f
                    path.moveTo(face.x3, face.y3)
                    path.lineTo(face.x2, face.y2)
                    path.lineTo(lerpF(face.x2, face.x1, t), lerpF(face.y2, face.y1, t))
                    path.lineTo(lerpF(face.x3, face.x0, t), lerpF(face.y3, face.y0, t))
                    path.close()
                    drawPath(path, color = face.accent)
                }
            }
            BlockType.EMERALD_ORE -> {
                if (face.faceKind == 1) {
                    drawQuadSub(path, face, 0.22f, 0.25f, 0.40f, 0.44f, face.accent)
                    drawQuadSub(path, face, 0.58f, 0.52f, 0.78f, 0.72f, face.accent)
                    drawQuadSub(path, face, 0.30f, 0.68f, 0.46f, 0.82f, face.accent)
                }
            }
            BlockType.GLASS -> {
                drawQuadSub(path, face, 0.16f, 0.16f, 0.32f, 0.40f, face.accent)
                drawQuadSub(path, face, 0.65f, 0.60f, 0.82f, 0.80f, face.accent)
            }
            BlockType.BRICK -> {
                if (face.faceKind == 1) {
                    drawLineSub(face, 0f, 0.5f, 1f, 0.5f, face.accent, 1.5f)
                    drawLineSub(face, 0.5f, 0f, 0.5f, 0.5f, face.accent, 1.5f)
                }
            }
            BlockType.WOOD_LOG -> {
                if (face.faceKind == 1) {
                    drawLineSub(face, 0.28f, 0f, 0.28f, 1f, face.accent, 1.6f)
                    drawLineSub(face, 0.72f, 0f, 0.72f, 1f, face.accent, 1.6f)
                }
            }
            BlockType.TORCH_BLOCK -> {
                drawQuadSub(path, face, 0.22f, 0.22f, 0.78f, 0.78f, Color(0xFFFFF8C5))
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
                val top = Path().apply {
                    moveTo(baseX, baseY + s * 0.22f)
                    lineTo(baseX + s * 0.45f, baseY)
                    lineTo(baseX + s * 0.90f, baseY + s * 0.22f)
                    lineTo(baseX + s * 0.45f, baseY + s * 0.44f)
                    close()
                }
                val left = Path().apply {
                    moveTo(baseX, baseY + s * 0.22f)
                    lineTo(baseX + s * 0.45f, baseY + s * 0.44f)
                    lineTo(baseX + s * 0.45f, baseY + s * 0.92f)
                    lineTo(baseX, baseY + s * 0.70f)
                    close()
                }
                val right = Path().apply {
                    moveTo(baseX + s * 0.45f, baseY + s * 0.44f)
                    lineTo(baseX + s * 0.90f, baseY + s * 0.22f)
                    lineTo(baseX + s * 0.90f, baseY + s * 0.70f)
                    lineTo(baseX + s * 0.45f, baseY + s * 0.92f)
                    close()
                }
                drawPath(top, color = b.topColor)
                drawPath(left, color = b.sideColor)
                drawPath(right, color = shadeColor(b.sideColor, 0.72f))
                drawPath(top, color = Color.Black.copy(alpha = 0.25f), style = Stroke(2f))
                drawPath(left, color = Color.Black.copy(alpha = 0.25f), style = Stroke(2f))
                drawPath(right, color = Color.Black.copy(alpha = 0.25f), style = Stroke(2f))
            }
            is HotbarSlot.Tool -> {
                val tx = baseX + s * 0.1f
                val ty = baseY + s * 0.1f
                val handleColor = Color(0xFF7D532B)
                val headColor = if (slot.toolType == ToolType.SWORD) Color(0xFF39E68B) else Color(0xFFD5DCE2)
                drawLine(handleColor, Offset(tx + s * 0.65f, ty + s * 0.85f), Offset(tx + s * 0.18f, ty + s * 0.28f), strokeWidth = 11f)
                if (slot.toolType == ToolType.PICKAXE) {
                    drawLine(headColor, Offset(tx, ty + s * 0.42f), Offset(tx + s * 0.50f, ty + s * 0.08f), strokeWidth = 12f)
                } else {
                    drawLine(headColor, Offset(tx + s * 0.35f, ty + s * 0.45f), Offset(tx - s * 0.05f, ty - s * 0.02f), strokeWidth = 14f)
                }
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

    private fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t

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
