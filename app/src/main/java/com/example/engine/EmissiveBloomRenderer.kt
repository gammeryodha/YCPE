package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.data.BlockType
import kotlin.math.sin

/**
 * Multi-pass additive HDR Emissive Bloom engine.
 * Collects glowing screen-space sources during frame rendering (Glowstone, Glow Lanterns,
 * Lava, Redstone circuits, heat-staged Redstone Engines, Furnace embers, precious ores,
 * spider eyes, fireflies, sun & moon), renders smooth Gaussian halos into a reusable
 * quarter-resolution offscreen buffer with zero per-frame allocations, and composites
 * both a tight inner core and a wide soft atmospheric bloom pass via PorterDuff.Mode.ADD.
 */
object EmissiveBloomRenderer {

    const val TINT_TORCH = 0
    const val TINT_GLOWSTONE = 1
    const val TINT_LAVA = 2
    const val TINT_REDSTONE = 3
    const val TINT_LAMP = 4
    const val TINT_ENG_BLUE = 5
    const val TINT_ENG_GREEN = 6
    const val TINT_ENG_ORANGE = 7
    const val TINT_ENG_RED = 8
    const val TINT_DIAMOND = 9
    const val TINT_EMERALD = 10
    const val TINT_FIREFLY = 11
    const val TINT_SUN = 12
    const val TINT_MOON = 13
    const val TINT_FURNACE = 14

    private val TINT_COLORS = intArrayOf(
        0xFFFFB74D.toInt(), // TORCH
        0xFFFFE07A.toInt(), // GLOWSTONE
        0xFFFF6B1A.toInt(), // LAVA
        0xFFFF2A2A.toInt(), // REDSTONE
        0xFFFFEA9E.toInt(), // LAMP
        0xFF3DBBFF.toInt(), // ENG_BLUE
        0xFF46E646.toInt(), // ENG_GREEN
        0xFFFF9800.toInt(), // ENG_ORANGE
        0xFFFF2424.toInt(), // ENG_RED
        0xFF3CF0F8.toInt(), // DIAMOND
        0xFF2EFF80.toInt(), // EMERALD
        0xFFD4FF54.toInt(), // FIREFLY
        0xFFFFE88A.toInt(), // SUN
        0xFF9EC5FF.toInt(), // MOON
        0xFFFF7A2E.toInt()  // FURNACE
    )

    private val addXfer = PorterDuffXfermode(PorterDuff.Mode.ADD)
    private val radialPaints: Array<Paint> by lazy {
        Array(TINT_COLORS.size) { idx ->
            val col = TINT_COLORS[idx]
            val r = AndroidColor.red(col)
            val g = AndroidColor.green(col)
            val b = AndroidColor.blue(col)
            Paint().apply {
                isAntiAlias = true
                xfermode = addXfer
                shader = RadialGradient(
                    0f, 0f, 1f,
                    intArrayOf(
                        AndroidColor.argb(255, r, g, b),
                        AndroidColor.argb(145, r, g, b),
                        AndroidColor.argb(46, r, g, b),
                        AndroidColor.argb(0, r, g, b)
                    ),
                    floatArrayOf(0f, 0.22f, 0.56f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        }
    }

    private val compositePaint = Paint().apply {
        isFilterBitmap = true
        isAntiAlias = true
        xfermode = addXfer
    }

    private var bloomBitmap: Bitmap? = null
    private var bloomCanvas: Canvas? = null
    private var bufW: Int = 0
    private var bufH: Int = 0
    private val dstRect = RectF()

    private const val MAX_SOURCES = 160
    private val srcX = FloatArray(MAX_SOURCES)
    private val srcY = FloatArray(MAX_SOURCES)
    private val srcR = FloatArray(MAX_SOURCES)
    private val srcTint = IntArray(MAX_SOURCES)
    private val srcAlpha = FloatArray(MAX_SOURCES)
    private var sourceCount = 0

    fun beginFrame() {
        sourceCount = 0
    }

    fun addSource(x: Float, y: Float, radius: Float, tintIndex: Int, intensity: Float) {
        if (sourceCount >= MAX_SOURCES || radius <= 2f || intensity <= 0.02f) return
        if (!x.isFinite() || !y.isFinite() || !radius.isFinite()) return
        val i = sourceCount++
        srcX[i] = x
        srcY[i] = y
        srcR[i] = radius
        srcTint[i] = tintIndex.coerceIn(0, TINT_COLORS.lastIndex)
        srcAlpha[i] = intensity.coerceIn(0f, 1f)
    }

    fun addBlockGlow(
        block: BlockType,
        faceX0: Float, faceY0: Float,
        faceX1: Float, faceY1: Float,
        faceX2: Float, faceY2: Float,
        faceX3: Float, faceY3: Float,
        spanX: Float,
        spanY: Float,
        depth: Float,
        isDay: Boolean,
        isPowered: Boolean,
        engineStage: Int,
        time: Float
    ) {
        if (sourceCount >= MAX_SOURCES || depth > 17f) return

        val dayScale = if (isDay) 0.56f else 1.0f
        val distFade = (1f / (1f + depth * 0.10f)).coerceIn(0.18f, 1f)
        val cx = (faceX0 + faceX1 + faceX2 + faceX3) * 0.25f
        val cy = (faceY0 + faceY1 + faceY2 + faceY3) * 0.25f
        val faceSize = maxOf(spanX, spanY).coerceAtLeast(10f)
        val flicker = 0.92f + 0.08f * sin(time * 7.2f + cx * 0.05f + cy * 0.05f)

        val tint: Int
        val mult: Float
        val baseIntensity: Float
        when (block) {
            BlockType.GLOWSTONE -> {
                tint = TINT_GLOWSTONE; mult = 1.65f; baseIntensity = 0.62f
            }
            BlockType.TORCH_BLOCK -> {
                tint = TINT_TORCH; mult = 1.85f; baseIntensity = 0.72f * flicker
            }
            BlockType.LAVA -> {
                tint = TINT_LAVA; mult = 1.55f; baseIntensity = 0.60f * (0.94f + 0.06f * sin(time * 3.8f + depth))
            }
            BlockType.REDSTONE_LAMP -> {
                if (!isPowered) return
                tint = TINT_LAMP; mult = 1.80f; baseIntensity = 0.70f
            }
            BlockType.REDSTONE_BLOCK -> {
                tint = TINT_REDSTONE; mult = 1.35f; baseIntensity = 0.44f
            }
            BlockType.REDSTONE_TORCH -> {
                tint = TINT_REDSTONE; mult = 1.65f; baseIntensity = 0.62f * flicker
            }
            BlockType.REDSTONE_WIRE -> {
                if (!isPowered) return
                tint = TINT_REDSTONE; mult = 1.05f; baseIntensity = 0.34f
            }
            BlockType.LEVER_ON -> {
                tint = TINT_REDSTONE; mult = 1.0f; baseIntensity = 0.32f
            }
            BlockType.REDSTONE_ENGINE -> {
                if (!isPowered && engineStage == 0) return
                tint = when (engineStage) {
                    1 -> TINT_ENG_GREEN
                    2 -> TINT_ENG_ORANGE
                    3 -> TINT_ENG_RED
                    else -> TINT_ENG_BLUE
                }
                mult = 1.25f + engineStage * 0.25f
                baseIntensity = (0.34f + engineStage * 0.16f) * flicker
            }
            BlockType.FURNACE -> {
                tint = TINT_FURNACE; mult = 0.90f; baseIntensity = 0.26f * flicker
            }
            BlockType.DIAMOND_ORE -> {
                if (depth > 9.5f) return
                tint = TINT_DIAMOND; mult = 0.85f; baseIntensity = 0.22f
            }
            BlockType.EMERALD_ORE -> {
                if (depth > 9.5f) return
                tint = TINT_EMERALD; mult = 0.85f; baseIntensity = 0.20f
            }
            BlockType.REDSTONE_ORE -> {
                if (depth > 9.5f) return
                tint = TINT_REDSTONE; mult = 0.92f; baseIntensity = 0.28f
            }
            else -> return
        }

        addSource(
            x = cx,
            y = cy,
            radius = (faceSize * mult).coerceIn(18f, 260f),
            tintIndex = tint,
            intensity = (baseIntensity * dayScale * distFade).coerceIn(0f, 0.92f)
        )
    }

    fun renderComposite(nativeCanvas: Canvas, fullW: Float, fullH: Float) {
        if (sourceCount == 0 || fullW < 32f || fullH < 32f) return

        val scale = 0.25f
        val targetW = (fullW * scale).toInt().coerceIn(48, 480)
        val targetH = (fullH * scale).toInt().coerceIn(48, 300)
        if (bloomBitmap == null || bufW != targetW || bufH != targetH) {
            bloomBitmap?.recycle()
            bloomBitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            bloomCanvas = Canvas(bloomBitmap!!)
            bufW = targetW
            bufH = targetH
        }

        val bc = bloomCanvas ?: return
        val bmp = bloomBitmap ?: return
        bc.drawColor(0, PorterDuff.Mode.CLEAR)

        val sx = bufW / fullW
        val sy = bufH / fullH

        for (i in 0 until sourceCount) {
            val paint = radialPaints[srcTint[i]]
            paint.alpha = (srcAlpha[i] * 255f).toInt().coerceIn(0, 255)
            val rx = srcX[i] * sx
            val ry = srcY[i] * sy
            val rr = (srcR[i] * sx).coerceAtLeast(3f)
            bc.save()
            bc.translate(rx, ry)
            bc.scale(rr, rr)
            bc.drawCircle(0f, 0f, 1f, paint)
            bc.restore()
        }

        // Pass 1: Tight inner HDR core bloom
        compositePaint.alpha = 205
        dstRect.set(0f, 0f, fullW, fullH)
        nativeCanvas.drawBitmap(bmp, null, dstRect, compositePaint)

        // Pass 2: Expanded wide soft atmospheric bloom bleed
        compositePaint.alpha = 115
        val spreadX = fullW * 0.018f
        val spreadY = fullH * 0.018f
        dstRect.set(-spreadX, -spreadY, fullW + spreadX, fullH + spreadY)
        nativeCanvas.drawBitmap(bmp, null, dstRect, compositePaint)
    }

    /**
     * Draws a soft additive glow halo behind a held emissive block in first-person view.
     */
    fun drawHeldGlow(nativeCanvas: Canvas, block: BlockType, cx: Float, cy: Float, radius: Float) {
        val tint = when (block) {
            BlockType.GLOWSTONE -> TINT_GLOWSTONE
            BlockType.TORCH_BLOCK -> TINT_TORCH
            BlockType.LAVA -> TINT_LAVA
            BlockType.REDSTONE_BLOCK, BlockType.REDSTONE_TORCH -> TINT_REDSTONE
            BlockType.REDSTONE_LAMP -> TINT_LAMP
            BlockType.REDSTONE_ENGINE -> TINT_ENG_ORANGE
            else -> return
        }
        val paint = radialPaints[tint]
        paint.alpha = 120
        nativeCanvas.save()
        nativeCanvas.translate(cx, cy)
        nativeCanvas.scale(radius, radius)
        nativeCanvas.drawCircle(0f, 0f, 1f, paint)
        nativeCanvas.restore()
    }
}
