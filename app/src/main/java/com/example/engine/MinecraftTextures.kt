package com.example.engine

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import com.example.data.BlockType
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

data class BlockFaceBitmaps(
    val top: Bitmap,
    val side: Bitmap,
    val bottom: Bitmap
)

data class PbrSpecInfo(
    val roughness: Float,
    val metallic: Float,
    val specularColor: Color,
    val isGlossyOrMetallic: Boolean
)

/**
 * Generates 32x32 HD Physically Based Rendering (PBR) textures from classic 16x16 voxel art
 * enhanced with 2x2 micro-bevel heightfields, 3x3 Sobel tangent-space normal maps,
 * micro-ambient occlusion, roughness, metallic reflectance, emissive bloom, and hemisphere
 * ambient + GGX specular + Schlick Fresnel shading in linear color space.
 */
object MinecraftTextures {

    const val TEX_SIZE = 32
    private const val TEX_COUNT = TEX_SIZE * TEX_SIZE

    private class PbrSurfaceData(
        val albedo: IntArray,
        val height: FloatArray,
        val roughness: FloatArray,
        val metallic: FloatArray,
        val emissive: FloatArray,
        val relief: Float
    )

    private val surfaceCache = HashMap<Long, PbrSurfaceData>(192)
    private val litBitmapCache = HashMap<Long, Bitmap>(512)
    private val legacyCache = HashMap<BlockType, BlockFaceBitmaps>(48)
    private val engineCache = HashMap<Int, BlockFaceBitmaps>(8)
    private var wireOnBmp: Bitmap? = null
    private var lampOnBmp: Bitmap? = null

    fun get(block: BlockType): BlockFaceBitmaps {
        return legacyCache.getOrPut(block) {
            BlockFaceBitmaps(
                top = getPbr(block, cardinalFace = 0, faceKind = 0, isDay = true, isPowered = false, engineStage = 0, variant = 0),
                side = getPbr(block, cardinalFace = 3, faceKind = 1, isDay = true, isPowered = false, engineStage = 0, variant = 0),
                bottom = getPbr(block, cardinalFace = 1, faceKind = 2, isDay = true, isPowered = false, engineStage = 0, variant = 0)
            )
        }
    }

    fun getRedstoneWire(powered: Boolean): Bitmap {
        if (!powered) return get(BlockType.REDSTONE_WIRE).top
        return wireOnBmp ?: getPbr(
            BlockType.REDSTONE_WIRE, cardinalFace = 0, faceKind = 0,
            isDay = true, isPowered = true, engineStage = 0, variant = 0
        ).also { wireOnBmp = it }
    }

    fun getRedstoneLamp(powered: Boolean): Bitmap {
        if (!powered) return get(BlockType.REDSTONE_LAMP).side
        return lampOnBmp ?: getPbr(
            BlockType.REDSTONE_LAMP, cardinalFace = 3, faceKind = 1,
            isDay = true, isPowered = true, engineStage = 0, variant = 0
        ).also { lampOnBmp = it }
    }

    fun getRedstoneEngine(heatStage: Int): BlockFaceBitmaps {
        val stage = heatStage.coerceIn(0, 3)
        return engineCache.getOrPut(stage) {
            BlockFaceBitmaps(
                top = getPbr(BlockType.REDSTONE_ENGINE, 0, 0, isDay = true, isPowered = stage > 0, engineStage = stage, variant = 0),
                side = getPbr(BlockType.REDSTONE_ENGINE, 3, 1, isDay = true, isPowered = stage > 0, engineStage = stage, variant = 0),
                bottom = getPbr(BlockType.REDSTONE_ENGINE, 1, 2, isDay = true, isPowered = stage > 0, engineStage = stage, variant = 0)
            )
        }
    }

    /**
     * Returns a cached 32x32 HD PBR-lit bitmap for a specific block face, cardinal normal,
     * day/night lighting regime, powered state, engine stage, and procedural variant.
     */
    fun getPbr(
        block: BlockType,
        cardinalFace: Int,
        faceKind: Int,
        isDay: Boolean,
        isPowered: Boolean,
        engineStage: Int,
        variant: Int
    ): Bitmap {
        val v = if (supportsVariants(block)) (variant and 3) else 0
        val stage = if (block == BlockType.REDSTONE_ENGINE) engineStage.coerceIn(0, 3) else 0
        val powBit = if (isPowered && (block == BlockType.REDSTONE_WIRE || block == BlockType.REDSTONE_LAMP || block == BlockType.REDSTONE_ENGINE)) 1 else 0
        val key = (block.id.toLong() shl 20) or
            ((cardinalFace.toLong() and 7L) shl 16) or
            ((faceKind.toLong() and 3L) shl 14) or
            ((if (isDay) 1L else 0L) shl 13) or
            ((powBit.toLong() and 1L) shl 12) or
            ((stage.toLong() and 3L) shl 8) or
            (v.toLong() and 3L)

        return litBitmapCache.getOrPut(key) {
            val surfKey = (block.id.toLong() shl 16) or
                ((faceKind.toLong() and 3L) shl 14) or
                ((powBit.toLong() and 1L) shl 12) or
                ((stage.toLong() and 3L) shl 8) or
                (v.toLong() and 3L)
            val surface = surfaceCache.getOrPut(surfKey) {
                buildHdPbrSurface(block, faceKind, powBit == 1, stage, v)
            }
            bakePbrBitmap(surface, cardinalFace, isDay)
        }
    }

    fun getSpecularity(block: BlockType, isPowered: Boolean): PbrSpecInfo {
        return when (block) {
            BlockType.GOLD_BLOCK -> PbrSpecInfo(0.12f, 0.98f, Color(0xFFFFE57F), true)
            BlockType.DIAMOND_ORE -> PbrSpecInfo(0.14f, 0.28f, Color(0xFFA8FCFE), true)
            BlockType.EMERALD_ORE -> PbrSpecInfo(0.16f, 0.24f, Color(0xFF90FFB8), true)
            BlockType.IRON_ORE -> PbrSpecInfo(0.28f, 0.65f, Color(0xFFF3D7C0), true)
            BlockType.REDSTONE_BLOCK -> PbrSpecInfo(0.16f, 0.18f, Color(0xFFFF8A8A), true)
            BlockType.REDSTONE_ENGINE -> PbrSpecInfo(0.20f, 0.88f, Color(0xFFFFD56B), true)
            BlockType.PISTON -> PbrSpecInfo(0.28f, 0.52f, Color(0xFFDDE3EA), true)
            BlockType.CHEST -> PbrSpecInfo(0.38f, 0.32f, Color(0xFFFFE29A), true)
            BlockType.GLASS -> PbrSpecInfo(0.05f, 0.08f, Color(0xFFE8FAFF), true)
            BlockType.WATER -> PbrSpecInfo(0.04f, 0.04f, Color(0xFFD6F1FF), true)
            BlockType.GLOWSTONE -> PbrSpecInfo(0.22f, 0.12f, Color(0xFFFFF4B8), true)
            BlockType.REDSTONE_LAMP -> if (isPowered) {
                PbrSpecInfo(0.14f, 0.12f, Color(0xFFFFF2B0), true)
            } else {
                PbrSpecInfo(0.34f, 0.20f, Color(0xFFD8B070), true)
            }
            BlockType.COBBLESTONE, BlockType.BRICK -> PbrSpecInfo(0.68f, 0.0f, Color.White, false)
            else -> PbrSpecInfo(0.84f, 0.0f, Color.White, false)
        }
    }

    private fun supportsVariants(block: BlockType): Boolean {
        return when (block) {
            BlockType.GRASS, BlockType.DIRT, BlockType.STONE, BlockType.COBBLESTONE,
            BlockType.WOOD_LOG, BlockType.PLANKS, BlockType.LEAVES, BlockType.SAND,
            BlockType.SNOW, BlockType.COAL_ORE, BlockType.IRON_ORE,
            BlockType.DIAMOND_ORE, BlockType.EMERALD_ORE, BlockType.REDSTONE_ORE -> true
            else -> false
        }
    }

    /**
     * Bakes a 32x32 HD PBR bitmap using 3x3 Sobel normal estimation, micro-AO cavity darkening,
     * hemisphere sky/ground ambient bounce, GGX specular, and Schlick Fresnel reflectance.
     */
    private fun bakePbrBitmap(surface: PbrSurfaceData, cardinalFace: Int, isDay: Boolean): Bitmap {
        val lxW: Float
        val lyW: Float
        val lzW: Float
        if (isDay) {
            val inv = 1f / sqrt(0.46f * 0.46f + 0.80f * 0.80f + 0.38f * 0.38f)
            lxW = 0.46f * inv; lyW = 0.80f * inv; lzW = 0.38f * inv
        } else {
            val inv = 1f / sqrt(0.32f * 0.32f + 0.82f * 0.82f + 0.46f * 0.46f)
            lxW = -0.32f * inv; lyW = 0.82f * inv; lzW = -0.46f * inv
        }

        // World light vector in tangent space (+X = bmp right, +Y = bmp down, +Z = outward normal)
        val ltx: Float
        val lty: Float
        val ltz: Float
        val upx: Float
        val upy: Float
        val upz: Float
        when (cardinalFace) {
            0 -> { ltx = lxW; lty = lzW; ltz = lyW; upx = 0f; upy = 0f; upz = 1f }   // Top (+Y)
            1 -> { ltx = lxW; lty = -lzW; ltz = -lyW; upx = 0f; upy = 0f; upz = -1f } // Bottom (-Y)
            2 -> { ltx = -lxW; lty = -lyW; ltz = -lzW; upx = 0f; upy = -1f; upz = 0f } // North (-Z)
            3 -> { ltx = lxW; lty = -lyW; ltz = lzW; upx = 0f; upy = -1f; upz = 0f }   // South (+Z)
            4 -> { ltx = -lzW; lty = -lyW; ltz = lxW; upx = 0f; upy = -1f; upz = 0f }  // East (+X)
            else -> { ltx = lzW; lty = -lyW; ltz = -lxW; upx = 0f; upy = -1f; upz = 0f } // West (-X)
        }

        val hLen = sqrt(ltx * ltx + lty * lty + (ltz + 1f) * (ltz + 1f)).coerceAtLeast(0.001f)
        val htx = ltx / hLen
        val hty = lty / hLen
        val htz = (ltz + 1f) / hLen

        // Hemisphere sky & ground bounce tint in linear-ish space
        val skyR = if (isDay) 0.90f else 0.56f
        val skyG = if (isDay) 0.96f else 0.68f
        val skyB = if (isDay) 1.08f else 0.95f
        val gndR = if (isDay) 0.78f else 0.36f
        val gndG = if (isDay) 0.74f else 0.38f
        val gndB = if (isDay) 0.66f else 0.44f

        val out = IntArray(TEX_COUNT)
        val H = surface.height
        val relief = surface.relief
        val last = TEX_SIZE - 1

        for (y in 0 until TEX_SIZE) {
            val ym = (y - 1).coerceAtLeast(0)
            val yp = (y + 1).coerceAtMost(last)
            for (x in 0 until TEX_SIZE) {
                val xm = (x - 1).coerceAtLeast(0)
                val xp = (x + 1).coerceAtMost(last)
                val i = y * TEX_SIZE + x

                val c = surface.albedo[i]
                val a = (c ushr 24) and 0xFF
                if (a == 0) {
                    out[i] = 0
                    continue
                }
                val rSrgb = ((c ushr 16) and 0xFF) / 255f
                val gSrgb = ((c ushr 8) and 0xFF) / 255f
                val bSrgb = (c and 0xFF) / 255f
                // Approximate sRGB -> linear
                val rLin = rSrgb * rSrgb
                val gLin = gSrgb * gSrgb
                val bLin = bSrgb * bSrgb

                // 3x3 Sobel normal gradient from 32x32 heightfield
                val tl = H[ym * TEX_SIZE + xm]; val tc = H[ym * TEX_SIZE + x]; val tr = H[ym * TEX_SIZE + xp]
                val ml = H[y * TEX_SIZE + xm];  val mc = H[i];                  val mr = H[y * TEX_SIZE + xp]
                val bl = H[yp * TEX_SIZE + xm]; val bc = H[yp * TEX_SIZE + x]; val br = H[yp * TEX_SIZE + xp]

                val gx = (tr + 2f * mr + br - tl - 2f * ml - bl) * relief * 0.25f
                val gy = (bl + 2f * bc + br - tl - 2f * tc - tr) * relief * 0.25f
                val nLen = sqrt(gx * gx + gy * gy + 1f)
                val nx = -gx / nLen
                val ny = -gy / nLen
                val nz = 1f / nLen

                // Multi-sample cavity Micro-AO for deep mortar/groove/bark shadows
                val avgN = (tl + tc + tr + ml + mr + bl + bc + br) * 0.125f
                val cavity = (avgN - mc).coerceIn(0f, 0.45f)
                val microAo = (1f - cavity * 1.45f).coerceIn(0.46f, 1.0f)

                val rough = surface.roughness[i].coerceIn(0.05f, 0.98f)
                val metal = surface.metallic[i].coerceIn(0f, 1f)
                val emis = surface.emissive[i].coerceIn(0f, 1f)

                // Hemisphere ambient bounce oriented along Sobel normal
                val upDot = ((nx * upx + ny * upy + nz * upz) * 0.5f + 0.5f).coerceIn(0f, 1f)
                val ambR = gndR + (skyR - gndR) * upDot
                val ambG = gndG + (skyG - gndG) * upDot
                val ambB = gndB + (skyB - gndB) * upDot

                // Directional micro-relief diffuse contrast relative to flat face
                val flatNdotL = ltz.coerceIn(0.18f, 1f)
                val microNdotL = (nx * ltx + ny * lty + nz * ltz).coerceIn(0.04f, 1f)
                val sunRatio = (microNdotL / flatNdotL).coerceIn(0.35f, 1.65f)
                val diffuseScale = (0.58f + 0.52f * sunRatio) * microAo * (1f - metal * 0.34f)

                // GGX-inspired specular lobe + Schlick Fresnel metallic reflection
                val ndoth = (nx * htx + ny * hty + nz * htz).coerceIn(0f, 1f)
                val alphaG = (rough * rough).coerceIn(0.02f, 0.96f)
                val alpha2 = alphaG * alphaG
                val denom = ndoth * ndoth * (alpha2 - 1f) + 1f
                val ggx = (alpha2 / (3.14159f * denom * denom + 0.0001f)).coerceAtMost(2.8f)

                val ndotv = nz.coerceIn(0.05f, 1f)
                val fresnelBase = 0.04f + metal * 0.88f
                val fresnel = fresnelBase + (1f - fresnelBase) * (1f - ndotv).pow(5f)
                val daySpec = if (isDay) 1.0f else 0.48f
                val specAmt = (ggx * fresnel * (0.65f - rough * 0.35f) * daySpec).coerceIn(0f, 1.35f)

                // Metallic reflections tint by albedo; dielectric reflections stay crisp sky-white
                val f0R = 0.95f * (1f - metal) + rLin * metal
                val f0G = 0.98f * (1f - metal) + gLin * metal
                val f0B = 1.04f * (1f - metal) + bLin * metal

                // Subtle environment sky sheen on tilted bevels of metals/glass
                val envSheen = ((1f - rough) * (0.12f + metal * 0.28f) * (0.5f + 0.5f * upDot) * daySpec)

                var rOut = rLin * (diffuseScale * ambR) + specAmt * f0R + envSheen * skyR * f0R
                var gOut = gLin * (diffuseScale * ambG) + specAmt * f0G + envSheen * skyG * f0G
                var bOut = bLin * (diffuseScale * ambB) + specAmt * f0B + envSheen * skyB * f0B

                if (emis > 0.01f) {
                    val glowBoost = 1.15f + emis * 0.35f
                    rOut = rOut * (1f - emis) + (rLin * glowBoost) * emis
                    gOut = gOut * (1f - emis) + (gLin * glowBoost) * emis
                    bOut = bOut * (1f - emis) + (bLin * glowBoost) * emis
                }

                // Soft ACES-lite filmic highlight rolloff & linear -> sRGB
                rOut = sqrt((rOut / (1f + rOut * 0.22f)).coerceIn(0f, 1f))
                gOut = sqrt((gOut / (1f + gOut * 0.22f)).coerceIn(0f, 1f))
                bOut = sqrt((bOut / (1f + bOut * 0.22f)).coerceIn(0f, 1f))

                val ri = (rOut * 255f).toInt().coerceIn(0, 255)
                val gi = (gOut * 255f).toInt().coerceIn(0, 255)
                val bi = (bOut * 255f).toInt().coerceIn(0, 255)
                out[i] = (a shl 24) or (ri shl 16) or (gi shl 8) or bi
            }
        }
        return Bitmap.createBitmap(out, TEX_SIZE, TEX_SIZE, Bitmap.Config.ARGB_8888)
    }

    /**
     * Builds the base 16x16 Minecraft PBR surface, then procedurally upscales it to 32x32 HD
     * with micro-bevel edge chamfers, fine surface grain, and brushed metallic streaks.
     */
    private fun buildHdPbrSurface(
        block: BlockType,
        faceKind: Int,
        isPowered: Boolean,
        engineStage: Int,
        variant: Int
    ): PbrSurfaceData {
        val base = buildBase16Surface(block, faceKind, isPowered, engineStage, variant)
        val hdAlbedo = IntArray(TEX_COUNT)
        val hdHeight = FloatArray(TEX_COUNT)
        val hdRough = FloatArray(TEX_COUNT)
        val hdMetal = FloatArray(TEX_COUNT)
        val hdEmis = FloatArray(TEX_COUNT)

        val isMetalBlock = block == BlockType.GOLD_BLOCK || block == BlockType.IRON_ORE ||
            block == BlockType.REDSTONE_ENGINE || block == BlockType.PISTON || block == BlockType.CHEST
        val isSmoothBlock = block == BlockType.GLASS || block == BlockType.WATER

        for (hy in 0 until TEX_SIZE) {
            val by = hy shr 1
            val subY = hy and 1
            for (hx in 0 until TEX_SIZE) {
                val bx = hx shr 1
                val subX = hx and 1
                val bi = by * 16 + bx
                val hi = hy * TEX_SIZE + hx

                val col = base.albedo[bi]
                val hBase = base.height[bi]
                val rBase = base.roughness[bi]
                val mBase = base.metallic[bi]
                val eBase = base.emissive[bi]

                hdAlbedo[hi] = col
                hdEmis[hi] = eBase
                hdMetal[hi] = mBase

                if ((col ushr 24) == 0) {
                    hdHeight[hi] = 0f
                    hdRough[hi] = 1f
                    continue
                }

                // 32x32 micro-bevel chamfering where adjacent 16x16 texels differ in height
                val nBx = (bx + (if (subX == 0) -1 else 1)).coerceIn(0, 15)
                val nBy = (by + (if (subY == 0) -1 else 1)).coerceIn(0, 15)
                val hSideX = base.height[by * 16 + nBx]
                val hSideY = base.height[nBy * 16 + bx]
                var chamfer = 0f
                if (hSideX < hBase - 0.08f) chamfer -= (hBase - hSideX) * 0.28f
                if (hSideY < hBase - 0.08f) chamfer -= (hBase - hSideY) * 0.28f
                if (hSideX > hBase + 0.08f) chamfer += (hSideX - hBase) * 0.14f
                if (hSideY > hBase + 0.08f) chamfer += (hSideY - hBase) * 0.14f

                // High-frequency micro-grain / brushed anisotropic metal streaks
                val microNoise = ((hash(hx, hy, 97 + variant * 17) and 0xFF) / 255f - 0.5f)
                val hGrain = when {
                    isSmoothBlock -> microNoise * 0.01f
                    isMetalBlock && mBase > 0.4f -> ((hash(hx, by, 73) and 0xFF) / 255f - 0.5f) * 0.055f // brushed metal lines
                    else -> microNoise * 0.085f
                }
                val rGrain = when {
                    isSmoothBlock -> 0f
                    mBase > 0.4f -> microNoise * 0.06f
                    else -> microNoise * 0.10f
                }

                hdHeight[hi] = (hBase + chamfer + hGrain).coerceIn(0f, 1f)
                hdRough[hi] = (rBase + rGrain).coerceIn(0.04f, 0.98f)
            }
        }

        return PbrSurfaceData(hdAlbedo, hdHeight, hdRough, hdMetal, hdEmis, base.relief * 1.45f)
    }

    private fun buildBase16Surface(
        block: BlockType,
        faceKind: Int,
        isPowered: Boolean,
        engineStage: Int,
        variant: Int
    ): PbrSurfaceData {
        val albedo = IntArray(256)
        val height = FloatArray(256) { 0.5f }
        val roughness = FloatArray(256) { 0.85f }
        val metallic = FloatArray(256) { 0f }
        val emissive = FloatArray(256) { 0f }
        var relief = 2.8f

        fun setTex(
            x: Int, y: Int,
            color: Int,
            h: Float = 0.5f,
            r: Float = 0.85f,
            m: Float = 0f,
            e: Float = 0f
        ) {
            val i = y * 16 + x
            albedo[i] = color
            height[i] = h
            roughness[i] = r
            metallic[i] = m
            emissive[i] = e
        }

        fun vx(x: Int): Int = when (variant) {
            1 -> 15 - x
            2 -> (x + 5) and 15
            3 -> (15 - x + 7) and 15
            else -> x
        }
        fun vy(y: Int): Int = when (variant) {
            2 -> (y + 3) and 15
            3 -> 15 - y
            else -> y
        }

        when (block) {
            BlockType.GRASS -> {
                relief = 2.7f
                for (y in 0 until 16) for (x in 0 until 16) {
                    val sx = vx(x); val sy = if (faceKind == 1) y else vy(y)
                    when (faceKind) {
                        0 -> {
                            val h = hash(sx, sy, 1 + variant * 13) % 8
                            val blade = (h >= 6)
                            val col = grassTopPixel(sx, sy, variant)
                            setTex(x, y, col, h = if (blade) 0.78f else if (h == 0) 0.28f else 0.50f, r = if (blade) 0.62f else 0.86f)
                        }
                        1 -> {
                            val lipDepth = 3 + (hash(sx, 0, 11 + variant * 7) % 3)
                            when {
                                y == 0 -> setTex(x, y, rgb(0x79D058), h = 0.86f, r = 0.65f)
                                y < lipDepth -> setTex(x, y, grassTopPixel(sx, y, variant), h = 0.76f, r = 0.72f)
                                y == lipDepth -> setTex(x, y, rgb(0x46902D), h = 0.30f, r = 0.88f)
                                else -> {
                                    val dh = hash(sx, y, 2 + variant * 5) % 10
                                    val pebble = dh == 9
                                    setTex(x, y, dirtPixel(sx, y, variant), h = if (pebble) 0.78f else if (dh == 0) 0.26f else 0.48f, r = if (pebble) 0.55f else 0.92f)
                                }
                            }
                        }
                        else -> {
                            val dh = hash(sx, sy, 2 + variant * 5) % 10
                            setTex(x, y, dirtPixel(sx, sy, variant), h = if (dh == 9) 0.74f else if (dh == 0) 0.26f else 0.48f, r = 0.92f)
                        }
                    }
                }
            }

            BlockType.DIRT -> {
                relief = 2.6f
                for (y in 0 until 16) for (x in 0 until 16) {
                    val sx = vx(x); val sy = vy(y)
                    val h = hash(sx, sy, 2 + variant * 7) % 10
                    setTex(x, y, dirtPixel(sx, sy, variant), h = if (h == 9) 0.78f else if (h == 0) 0.25f else 0.50f, r = if (h == 9) 0.56f else 0.92f)
                }
            }

            BlockType.STONE -> {
                relief = 2.8f
                for (y in 0 until 16) for (x in 0 until 16) {
                    val sx = vx(x); val sy = vy(y)
                    val h = hash(sx, sy, 3 + variant * 11) % 10
                    val crack = ((sy == 3 || sy == 11) && (sx + sy) % 5 < 3)
                    val col = stonePixel(sx, sy, variant)
                    setTex(x, y, col, h = if (crack) 0.18f else if (h >= 8) 0.78f else 0.54f, r = if (h >= 8) 0.50f else 0.72f)
                }
            }

            BlockType.COBBLESTONE -> {
                relief = 3.8f
                for (y in 0 until 16) for (x in 0 until 16) {
                    val sx = vx(x); val sy = vy(y)
                    val row = sy / 4
                    val off = (row % 2) * 4
                    val lx = (sx + off) % 8
                    val ly = sy % 4
                    val isSeam = ly == 0 || lx == 0 || (row == 2 && sx == 11)
                    val col = cobblePixel(sx, sy, variant)
                    val h = when {
                        isSeam -> 0.08f
                        ly == 1 && lx in 1..6 -> 0.90f
                        else -> 0.62f + (hash(sx, sy, 4 + variant) % 3) * 0.08f
                    }
                    setTex(x, y, col, h = h, r = if (isSeam) 0.96f else 0.58f)
                }
            }

            BlockType.WOOD_LOG -> {
                relief = 3.4f
                for (y in 0 until 16) for (x in 0 until 16) {
                    if (faceKind != 1) {
                        val dx = abs(x - 7.5f); val dy = abs(y - 7.5f)
                        val rRing = maxOf(dx, dy).toInt()
                        val col = when {
                            rRing >= 7 -> rgb(0x5B3D20)
                            rRing == 5 || rRing == 2 -> rgb(0x8E683D)
                            rRing == 0 -> rgb(0x75532E)
                            else -> rgb(0xB48A55)
                        }
                        val h = if (rRing >= 7) 0.84f else if (rRing == 5 || rRing == 2) 0.28f else 0.66f
                        setTex(x, y, col, h = h, r = 0.78f)
                    } else {
                        val sx = (x + variant * 2) and 15
                        val hHash = hash(sx, y, 5 + variant * 3) % 5
                        val ridge = sx % 4 == 0 && (y + sx) % 3 != 0
                        val col = when {
                            ridge -> rgb(0x483018)
                            sx % 4 == 2 && hHash < 2 -> rgb(0x7D5935)
                            hHash == 0 -> rgb(0x593C20)
                            else -> rgb(0x6B4B2B)
                        }
                        setTex(x, y, col, h = if (ridge) 0.12f else if (sx % 4 == 2) 0.84f else 0.52f, r = 0.86f)
                    }
                }
            }

            BlockType.PLANKS -> {
                relief = 3.3f
                for (y in 0 until 16) for (x in 0 until 16) {
                    val sx = (x + variant * 3) and 15
                    val py = y % 4
                    val row = y / 4
                    val jointX = when (row) { 0 -> 10; 1 -> 3; 2 -> 13; else -> 6 }
                    val seam = py == 0 || sx == jointX
                    val col = planksPixel(sx, y, variant)
                    val h = when {
                        seam -> 0.10f
                        py == 1 -> 0.82f
                        else -> 0.60f + (hash(sx, y, 6) % 3) * 0.05f
                    }
                    setTex(x, y, col, h = h, r = if (seam) 0.92f else 0.56f)
                }
            }

            BlockType.LEAVES -> {
                relief = 3.6f
                for (y in 0 until 16) for (x in 0 until 16) {
                    val sx = vx(x); val sy = vy(y)
                    val h = hash(sx, sy, 7 + variant * 9) % 10
                    val col = when {
                        h in 0..1 -> rgb(0x215014)
                        h in 2..4 -> rgb(0x367B22)
                        h in 5..7 -> rgb(0x4A9B32)
                        else -> rgb(0x64BB44)
                    }
                    setTex(x, y, col, h = if (h <= 1) 0.12f else if (h >= 8) 0.90f else 0.54f, r = 0.66f)
                }
            }

            BlockType.SAND -> {
                relief = 2.2f
                for (y in 0 until 16) for (x in 0 until 16) {
                    val sx = vx(x); val sy = vy(y)
                    val h = hash(sx, sy, 8 + variant * 5) % 8
                    val ripple = ((sx + sy * 2) % 7 == 0)
                    val col = when {
                        h == 0 -> rgb(0xC5B475)
                        h in 1..3 -> rgb(0xD8C789)
                        h in 4..6 -> rgb(0xE3D499)
                        else -> rgb(0xEFE2AE)
                    }
                    setTex(x, y, col, h = if (ripple) 0.72f else 0.44f, r = 0.72f)
                }
            }

            BlockType.WATER -> {
                relief = 2.0f
                for (y in 0 until 16) for (x in 0 until 16) {
                    val wave = (x + y * 2) % 8 == 0 || (x - y + 16) % 9 == 0
                    val col = if (wave) argb(198, 128, 206, 255) else argb(182, 42, 124, 212)
                    setTex(x, y, col, h = if (wave) 0.76f else 0.40f, r = 0.05f, m = 0.08f)
                }
            }

            BlockType.GLASS -> {
                relief = 2.8f
                for (y in 0 until 16) for (x in 0 until 16) {
                    val border = x == 0 || y == 0 || x == 15 || y == 15
                    val glare = (x + y == 5 && x in 2..4) || (x + y == 6 && x in 2..3) || (x + y == 21 && x in 10..12)
                    when {
                        border -> setTex(x, y, argb(242, 200, 240, 254), h = 0.90f, r = 0.12f, m = 0.14f)
                        glare -> setTex(x, y, argb(235, 250, 255, 255), h = 0.62f, r = 0.04f, m = 0.18f)
                        else -> setTex(x, y, argb(98, 152, 216, 244), h = 0.44f, r = 0.05f, m = 0.06f)
                    }
                }
            }

            BlockType.BRICK -> {
                relief = 4.0f
                for (y in 0 until 16) for (x in 0 until 16) {
                    val row = y / 4; val ly = y % 4
                    val off = if (row % 2 == 0) 0 else 4
                    val lx = (x + off) % 8
                    if (ly == 0 || lx == 0) {
                        setTex(x, y, rgb(0xCFC8BD), h = 0.08f, r = 0.96f)
                    } else {
                        val hHash = hash(x, y, 11) % 5
                        val col = when {
                            ly == 1 -> rgb(0xC05E4C)
                            hHash == 0 -> rgb(0x8E3B2E)
                            else -> rgb(0xAA4B3B)
                        }
                        setTex(x, y, col, h = if (ly == 1) 0.86f else 0.72f, r = 0.64f)
                    }
                }
            }

            BlockType.COAL_ORE, BlockType.IRON_ORE, BlockType.DIAMOND_ORE, BlockType.EMERALD_ORE, BlockType.REDSTONE_ORE -> {
                relief = 3.5f
                val style = when (block) {
                    BlockType.COAL_ORE -> OreStyle(rgb(0x1E2024), rgb(0x3B4048), 17, 0.44f, 0.08f, 0f)
                    BlockType.IRON_ORE -> OreStyle(rgb(0xD4AC8E), rgb(0xF6D9BE), 18, 0.22f, 0.86f, 0f)
                    BlockType.DIAMOND_ORE -> OreStyle(rgb(0x31DCE3), rgb(0xC4FEFF), 19, 0.08f, 0.30f, 0.36f)
                    BlockType.EMERALD_ORE -> OreStyle(rgb(0x28D86B), rgb(0xB4FFD8), 12, 0.10f, 0.24f, 0.28f)
                    else -> OreStyle(rgb(0xCF1919), rgb(0xFF7272), 31, 0.18f, 0.18f, 0.46f)
                }
                for (y in 0 until 16) for (x in 0 until 16) {
                    val sx = vx(x); val sy = vy(y)
                    val base = stonePixel(sx, sy, variant)
                    if (isOreCluster(sx, sy, style.seed)) {
                        val isHi = (sx + sy) % 3 == 0
                        setTex(x, y, if (isHi) style.gemHi else style.gemCol, h = if (isHi) 0.96f else 0.82f, r = style.rough, m = style.metal, e = style.emis)
                    } else {
                        setTex(x, y, base, h = 0.38f, r = 0.78f)
                    }
                }
            }

            BlockType.GOLD_BLOCK -> {
                relief = 3.4f
                for (y in 0 until 16) for (x in 0 until 16) {
                    val outer = x == 0 || y == 0 || x == 15 || y == 15
                    val inner = x == 1 || y == 1 || x == 14 || y == 14
                    val shine = x + y in 7..9 && x in 3..8
                    val col = when {
                        outer -> rgb(0xC9981B)
                        inner -> if (x == 1 || y == 1) rgb(0xFFF394) else rgb(0xD9A921)
                        shine -> rgb(0xFFF9C4)
                        else -> rgb(0xF5CE42)
                    }
                    val h = when {
                        outer -> 0.24f
                        inner -> 0.88f
                        else -> 0.68f
                    }
                    setTex(x, y, col, h = h, r = 0.12f, m = 0.98f)
                }
            }

            BlockType.TORCH_BLOCK -> {
                relief = 2.6f
                for (y in 0 until 16) for (x in 0 until 16) {
                    val frame = x <= 1 || x >= 14 || y <= 1 || y >= 14
                    val dist = abs(x - 7.5f) + abs(y - 7.5f)
                    when {
                        frame -> setTex(x, y, rgb(0x6D4A2A), h = 0.80f, r = 0.76f)
                        dist < 3.5f -> setTex(x, y, rgb(0xFFFCE0), h = 0.50f, r = 0.20f, e = 1.0f)
                        dist < 6.5f -> setTex(x, y, rgb(0xFFDC64), h = 0.52f, r = 0.30f, e = 0.92f)
                        else -> setTex(x, y, rgb(0xFFA726), h = 0.56f, r = 0.42f, e = 0.78f)
                    }
                }
            }

            BlockType.SNOW -> {
                relief = 2.0f
                for (y in 0 until 16) for (x in 0 until 16) {
                    val sx = vx(x); val sy = vy(y)
                    val hHash = hash(sx, sy, 15 + variant * 5) % 6
                    val col = when (hHash) {
                        0 -> rgb(0xD9E8F5)
                        1, 2 -> rgb(0xE9F1F8)
                        else -> rgb(0xF7FAFD)
                    }
                    setTex(x, y, col, h = if (hHash >= 3) 0.66f else 0.42f, r = if (hHash == 5) 0.22f else 0.48f)
                }
            }

            BlockType.BEDROCK -> {
                relief = 3.8f
                for (y in 0 until 16) for (x in 0 until 16) {
                    val hHash = hash(x, y, 16) % 5
                    val col = when (hHash) {
                        0 -> rgb(0x141618)
                        1, 2 -> rgb(0x2D3035)
                        3 -> rgb(0x454A51)
                        else -> rgb(0x575D66)
                    }
                    setTex(x, y, col, h = 0.16f + hHash * 0.18f, r = 0.78f)
                }
            }

            BlockType.CRAFTING_TABLE -> {
                relief = 3.2f
                for (y in 0 until 16) for (x in 0 until 16) {
                    when (faceKind) {
                        0 -> {
                            val border = x <= 1 || x >= 14 || y <= 1 || y >= 14
                            val grid = x == 5 || x == 10 || y == 5 || y == 10
                            when {
                                border -> setTex(x, y, planksPixel(x, y, 0), h = 0.72f, r = 0.62f)
                                grid -> setTex(x, y, rgb(0x54371B), h = 0.12f, r = 0.90f)
                                else -> setTex(x, y, rgb(0xBA8E54), h = 0.64f, r = 0.58f)
                            }
                        }
                        1 -> {
                            val rim = y <= 2 || x == 0 || x == 15
                            val hammer = (x in 3..6 && y in 5..6) || (x == 4 && y in 7..12)
                            val saw = x in 10..12 && y in 5..11
                            when {
                                y == 3 -> setTex(x, y, rgb(0x52351A), h = 0.12f, r = 0.90f)
                                rim -> setTex(x, y, planksPixel(x, y, 0), h = 0.74f, r = 0.62f)
                                hammer -> if (y <= 6) setTex(x, y, rgb(0x8B9198), h = 0.92f, r = 0.22f, m = 0.90f)
                                else setTex(x, y, rgb(0x5D3E20), h = 0.76f, r = 0.70f)
                                saw -> setTex(x, y, rgb(0xC2C8CE), h = 0.92f, r = 0.18f, m = 0.92f)
                                else -> setTex(x, y, planksPixel(x, y, 0), h = 0.50f, r = 0.66f)
                            }
                        }
                        else -> setTex(x, y, planksPixel(x, y, 0), h = 0.52f, r = 0.68f)
                    }
                }
            }

            BlockType.TNT -> {
                relief = 3.2f
                for (y in 0 until 16) for (x in 0 until 16) {
                    if (faceKind != 1) {
                        val ring = x in 6..9 && y in 6..9
                        val wick = x in 7..8 && y in 7..8
                        val col = when {
                            wick -> rgb(0x1F1F1F)
                            ring -> rgb(0xDEDBD2)
                            x % 3 == 0 -> rgb(0x9E261C)
                            else -> rgb(0xCF3E30)
                        }
                        setTex(x, y, col, h = if (wick) 0.90f else if (ring) 0.28f else 0.62f, r = 0.74f)
                    } else if (y in 5..10) {
                        val isT1 = (y == 6 && x in 2..4) || (x == 3 && y in 6..9)
                        val isN = (x == 6 && y in 6..9) || (x == 9 && y in 6..9) || (x == 7 && y == 7) || (x == 8 && y == 8)
                        val isT2 = (y == 6 && x in 11..13) || (x == 12 && y in 6..9)
                        val letter = isT1 || isN || isT2
                        setTex(x, y, if (letter) rgb(0x181818) else rgb(0xF2EFE8), h = if (letter) 0.74f else 0.68f, r = 0.58f)
                    } else {
                        val ridge = x % 3 == 0
                        setTex(x, y, if (ridge) rgb(0x9D281D) else rgb(0xCE3E30), h = if (ridge) 0.22f else 0.60f, r = 0.72f)
                    }
                }
            }

            BlockType.GLOWSTONE -> {
                relief = 3.0f
                for (y in 0 until 16) for (x in 0 until 16) {
                    val vein = (x + y * 2) % 7 == 0 || (x * 2 - y + 16) % 9 == 0
                    val core = (x in 3..5 && y in 3..5) || (x in 10..12 && y in 9..11)
                    when {
                        vein -> setTex(x, y, rgb(0x9E6B1E), h = 0.20f, r = 0.72f, e = 0.35f)
                        core -> setTex(x, y, rgb(0xFFFAD1), h = 0.88f, r = 0.14f, e = 1.0f)
                        else -> setTex(x, y, rgb(0xF6CF5D), h = 0.68f, r = 0.24f, e = 0.85f)
                    }
                }
            }

            BlockType.CHEST -> {
                relief = 3.6f
                for (y in 0 until 16) for (x in 0 until 16) {
                    if (faceKind != 1) {
                        val edge = x == 0 || y == 0 || x == 15 || y == 15
                        val col = if (edge) rgb(0x523414) else if (x == 1 || y == 1) rgb(0xB88240) else rgb(0x9C6B2F)
                        setTex(x, y, col, h = if (edge) 0.18f else 0.66f, r = 0.60f)
                    } else {
                        val edge = x == 0 || y == 0 || x == 15 || y == 15
                        val latch = x in 6..9 && y in 4..7
                        when {
                            latch -> setTex(x, y, if (y == 7) rgb(0x6D7278) else rgb(0xE8ECEF), h = 0.96f, r = 0.14f, m = 0.95f)
                            y == 5 -> setTex(x, y, rgb(0x2E1C0A), h = 0.08f, r = 0.92f)
                            edge -> setTex(x, y, rgb(0x523414), h = 0.22f, r = 0.78f)
                            else -> setTex(x, y, rgb(0x9C6B2F), h = 0.60f, r = 0.62f)
                        }
                    }
                }
            }

            BlockType.FURNACE -> {
                relief = 3.6f
                for (y in 0 until 16) for (x in 0 until 16) {
                    if (faceKind != 1) {
                        val edge = x == 0 || y == 0 || x == 15 || y == 15
                        setTex(x, y, if (edge) rgb(0x50555B) else stonePixel(x, y, 0), h = if (edge) 0.24f else 0.64f, r = 0.72f)
                    } else {
                        val upperVent = x in 3..12 && y in 3..6
                        val firebox = x in 4..11 && y in 10..13
                        val ember = x in 5..10 && y in 11..12
                        when {
                            ember -> setTex(x, y, if ((x + y) % 2 == 0) rgb(0xFFD54F) else rgb(0xFF6D1F), h = 0.14f, r = 0.35f, e = 0.98f)
                            upperVent || firebox -> setTex(x, y, rgb(0x242629), h = 0.08f, r = 0.92f)
                            else -> setTex(x, y, cobblePixel(x, y, 0), h = 0.72f, r = 0.62f)
                        }
                    }
                }
            }

            BlockType.BOOKSHELF -> {
                relief = 3.4f
                for (y in 0 until 16) for (x in 0 until 16) {
                    if (faceKind != 1 || y <= 1 || y in 7..8 || y >= 14) {
                        setTex(x, y, planksPixel(x, y, 0), h = if (y == 1 || y == 8) 0.78f else 0.56f, r = 0.62f)
                    } else {
                        val bookIdx = x / 3
                        val seam = x % 3 == 0
                        if (seam) {
                            setTex(x, y, rgb(0x52351A), h = 0.12f, r = 0.90f)
                        } else {
                            val colors = intArrayOf(
                                rgb(0xC63E38), rgb(0x3D7EC4), rgb(0xD4A838),
                                rgb(0x3D9B4A), rgb(0x9B4DCA), rgb(0xD96D2E)
                            )
                            val base = colors[(bookIdx + (y / 7) * 2) % colors.size]
                            val goldBand = (y == 3 || y == 10)
                            setTex(
                                x, y,
                                if (goldBand) rgb(0xF6E4A8) else base,
                                h = if (goldBand) 0.80f else 0.62f,
                                r = if (goldBand) 0.18f else 0.56f,
                                m = if (goldBand) 0.78f else 0f
                            )
                        }
                    }
                }
            }

            BlockType.BED -> {
                relief = 3.0f
                for (y in 0 until 16) for (x in 0 until 16) {
                    when (faceKind) {
                        0 -> when {
                            y <= 5 -> setTex(x, y, if (x == 0 || x == 15 || y == 0) rgb(0xD8D8D8) else rgb(0xF5F5F5), h = 0.86f, r = 0.74f)
                            y == 6 -> setTex(x, y, rgb(0xEAEAEA), h = 0.36f, r = 0.80f)
                            else -> setTex(x, y, if ((x + y) % 4 == 0) rgb(0xB92B23) else rgb(0xD63B32), h = 0.62f, r = 0.72f)
                        }
                        1 -> when {
                            y <= 6 -> setTex(x, y, rgb(0xD23830), h = 0.70f, r = 0.74f)
                            y <= 10 -> setTex(x, y, rgb(0x9B6E3A), h = 0.60f, r = 0.64f)
                            x <= 2 || x >= 13 -> setTex(x, y, rgb(0x785227), h = 0.54f, r = 0.70f)
                            else -> setTex(x, y, 0, h = 0f, r = 1f)
                        }
                        else -> setTex(x, y, planksPixel(x, y, 0), h = 0.50f, r = 0.66f)
                    }
                }
            }

            BlockType.LAVA -> {
                relief = 2.0f
                for (y in 0 until 16) for (x in 0 until 16) {
                    val hHash = hash(x, y, 29) % 8
                    val col = when {
                        hHash == 0 -> rgb(0xFFF176)
                        hHash in 1..2 -> rgb(0xFFA726)
                        hHash in 3..5 -> rgb(0xEE5814)
                        else -> rgb(0xC8370B)
                    }
                    setTex(x, y, col, h = if (hHash <= 2) 0.72f else 0.32f, r = 0.30f, e = 1.0f)
                }
            }

            BlockType.REDSTONE_WIRE -> {
                relief = 2.8f
                val core = if (isPowered) rgb(0xFF2B2B) else rgb(0x6E0D0D)
                val bright = if (isPowered) rgb(0xFF8C8C) else rgb(0x921919)
                for (y in 0 until 16) for (x in 0 until 16) {
                    val cross = x in 6..9 || y in 6..9
                    val center = x in 5..10 && y in 5..10
                    val speck = hash(x, y, 41) % 3 == 0
                    when {
                        center && x in 7..8 && y in 7..8 ->
                            setTex(x, y, bright, h = 0.90f, r = 0.20f, e = if (isPowered) 1f else 0.14f)
                        center || (cross && x in 2..13 && y in 2..13) ->
                            setTex(x, y, if (speck) bright else core, h = 0.72f, r = 0.32f, e = if (isPowered) 0.90f else 0.08f)
                        else -> setTex(x, y, 0, h = 0f)
                    }
                }
            }

            BlockType.REDSTONE_TORCH -> {
                relief = 2.8f
                for (y in 0 until 16) for (x in 0 until 16) {
                    if (faceKind != 1) {
                        val center = x in 6..9 && y in 6..9
                        val glow = x in 5..10 && y in 5..10
                        when {
                            center -> setTex(x, y, rgb(0xFFFFA8), h = 0.90f, r = 0.18f, e = 1f)
                            glow -> setTex(x, y, rgb(0xFF2B2B), h = 0.74f, r = 0.28f, e = 0.92f)
                            else -> setTex(x, y, 0, h = 0f)
                        }
                    } else {
                        val tip = x in 6..9 && y in 2..5
                        val core = x in 7..8 && y in 3..4
                        val stick = x in 7..8 && y in 6..15
                        when {
                            core -> setTex(x, y, rgb(0xFFFFA8), h = 0.92f, r = 0.18f, e = 1f)
                            tip -> setTex(x, y, rgb(0xFF2424), h = 0.78f, r = 0.28f, e = 0.92f)
                            stick -> setTex(x, y, rgb(0x704B27), h = 0.56f, r = 0.76f)
                            else -> setTex(x, y, 0, h = 0f)
                        }
                    }
                }
            }

            BlockType.LEVER, BlockType.LEVER_ON -> {
                relief = 3.2f
                val powered = block == BlockType.LEVER_ON
                val tipColor = if (powered) rgb(0xFF2B2B) else rgb(0x7E1717)
                val tipEmis = if (powered) 0.94f else 0.10f
                for (y in 0 until 16) for (x in 0 until 16) {
                    if (faceKind != 1) {
                        val base = x in 3..12 && y in 3..12
                        val handle = if (powered) (x in 9..11 && y in 6..9) else (x in 4..6 && y in 6..9)
                        when {
                            handle -> setTex(x, y, tipColor, h = 0.94f, r = 0.20f, e = tipEmis)
                            base -> setTex(x, y, cobblePixel(x, y, 0), h = 0.56f, r = 0.72f)
                            else -> setTex(x, y, 0, h = 0f)
                        }
                    } else {
                        val base = x in 3..12 && y >= 12
                        val stick = if (powered) (x in 8..10 && y in 6..11) else (x in 5..7 && y in 6..11)
                        val knob = if (powered) (x in 9..11 && y in 4..6) else (x in 4..6 && y in 4..6)
                        when {
                            knob -> setTex(x, y, tipColor, h = 0.94f, r = 0.20f, e = tipEmis)
                            stick -> setTex(x, y, rgb(0x704B27), h = 0.68f, r = 0.74f)
                            base -> setTex(x, y, cobblePixel(x, y, 0), h = 0.52f, r = 0.74f)
                            else -> setTex(x, y, 0, h = 0f)
                        }
                    }
                }
            }

            BlockType.REDSTONE_BLOCK -> {
                relief = 3.4f
                for (y in 0 until 16) for (x in 0 until 16) {
                    val border = x == 0 || y == 0 || x == 15 || y == 15
                    val facet = (x + y) % 5 == 0 || (x - y + 16) % 7 == 0
                    val glint = (x in 3..6 && y in 3..5) || (x in 10..12 && y in 10..12)
                    when {
                        border -> setTex(x, y, rgb(0x780A0A), h = 0.20f, r = 0.44f, e = 0.16f)
                        glint -> setTex(x, y, rgb(0xFF7272), h = 0.94f, r = 0.08f, m = 0.30f, e = 0.80f)
                        facet -> setTex(x, y, rgb(0x9E1111), h = 0.44f, r = 0.20f, e = 0.48f)
                        else -> setTex(x, y, rgb(0xCF1B1B), h = 0.68f, r = 0.14f, e = 0.60f)
                    }
                }
            }

            BlockType.REDSTONE_LAMP -> {
                relief = 3.2f
                for (y in 0 until 16) for (x in 0 until 16) {
                    val outer = x == 0 || y == 0 || x == 15 || y == 15
                    val crossBar = x == 7 || x == 8 || y == 7 || y == 8
                    val diagFrame = (x <= 2 || x >= 13) && (y <= 2 || y >= 13)
                    when {
                        outer || diagFrame -> setTex(
                            x, y,
                            if (isPowered) rgb(0x6B4E23) else rgb(0x3D2A13),
                            h = 0.90f, r = 0.34f, m = 0.45f
                        )
                        crossBar -> setTex(
                            x, y,
                            if (isPowered) rgb(0x8D672D) else rgb(0x4F381C),
                            h = 0.82f, r = 0.30f, m = 0.42f
                        )
                        isPowered -> setTex(
                            x, y,
                            if (x in 4..11 && y in 4..11) rgb(0xFFF3B0) else rgb(0xFFD56B),
                            h = 0.44f, r = 0.12f, e = 1.0f
                        )
                        else -> setTex(
                            x, y,
                            if ((x + y) % 3 == 0) rgb(0x6E4C24) else rgb(0x8A6332),
                            h = 0.42f, r = 0.28f
                        )
                    }
                }
            }

            BlockType.PISTON -> {
                relief = 3.6f
                for (y in 0 until 16) for (x in 0 until 16) {
                    when (faceKind) {
                        0 -> {
                            val rim = x <= 1 || y <= 1 || x >= 14 || y >= 14
                            val corner = (x in 2..3 || x in 12..13) && (y in 2..3 || y in 12..13)
                            when {
                                rim -> setTex(x, y, rgb(0x8D6333), h = 0.84f, r = 0.62f)
                                corner -> setTex(x, y, rgb(0x858C94), h = 0.94f, r = 0.18f, m = 0.92f)
                                else -> setTex(x, y, planksPixel(x, y, 0), h = 0.56f, r = 0.64f)
                            }
                        }
                        1 -> when {
                            y <= 3 -> setTex(x, y, planksPixel(x, y, 0), h = 0.84f, r = 0.62f)
                            y == 4 -> setTex(x, y, rgb(0x303438), h = 0.08f, r = 0.90f)
                            y == 5 || y == 6 -> setTex(x, y, if (x % 4 == 0) rgb(0x6D7278) else rgb(0x9AA0A8), h = 0.90f, r = 0.18f, m = 0.94f)
                            else -> setTex(x, y, cobblePixel(x, y, 0), h = 0.54f, r = 0.72f)
                        }
                        else -> setTex(x, y, cobblePixel(x, y, 0), h = 0.52f, r = 0.74f)
                    }
                }
            }

            BlockType.REDSTONE_ENGINE -> {
                relief = 3.8f
                val coreColor = when (engineStage) {
                    1 -> rgb(0x46D946)
                    2 -> rgb(0xFF9800)
                    3 -> rgb(0xFF2929)
                    else -> rgb(0x3DBBFF)
                }
                val coreGlow = when (engineStage) {
                    1 -> rgb(0xB9FFB9)
                    2 -> rgb(0xFFE082)
                    3 -> rgb(0xFFA8A8)
                    else -> rgb(0xB3E5FC)
                }
                val coreEmis = 0.50f + engineStage * 0.16f
                for (y in 0 until 16) for (x in 0 until 16) {
                    when (faceKind) {
                        0 -> {
                            val rim = x <= 1 || y <= 1 || x >= 14 || y >= 14
                            val redCoil = x == 2 || y == 2 || x == 13 || y == 13
                            val piston = x in 4..11 && y in 4..11
                            when {
                                rim -> setTex(x, y, rgb(0x3A3E44), h = 0.88f, r = 0.22f, m = 0.90f)
                                redCoil -> setTex(x, y, if (engineStage >= 2) rgb(0xFF3333) else rgb(0xAA1818), h = 0.36f, r = 0.26f, e = if (engineStage >= 2) 0.85f else 0.28f)
                                piston && x in 6..9 && y in 6..9 -> setTex(x, y, coreGlow, h = 0.94f, r = 0.12f, e = coreEmis)
                                piston -> setTex(x, y, coreColor, h = 0.78f, r = 0.18f, e = coreEmis * 0.78f)
                                else -> setTex(x, y, rgb(0xDDA634), h = 0.80f, r = 0.14f, m = 0.96f)
                            }
                        }
                        1 -> {
                            val frame = x <= 1 || x >= 14 || y == 0 || y >= 14
                            val brass = y in 2..3 || y in 12..13
                            val window = x in 4..11 && y in 5..10
                            val core = x in 6..9 && y in 6..9
                            when {
                                frame -> setTex(x, y, cobblePixel(x, y, 0), h = 0.82f, r = 0.64f)
                                brass -> setTex(x, y, rgb(0xD49D2F), h = 0.90f, r = 0.14f, m = 0.96f)
                                core -> setTex(x, y, coreGlow, h = 0.26f, r = 0.12f, e = coreEmis)
                                window -> setTex(x, y, coreColor, h = 0.20f, r = 0.18f, e = coreEmis * 0.82f)
                                x in 2..3 || x in 12..13 -> setTex(x, y, rgb(0x9E1919), h = 0.64f, r = 0.34f, m = 0.42f)
                                else -> setTex(x, y, rgb(0x525860), h = 0.54f, r = 0.26f, m = 0.82f)
                            }
                        }
                        else -> setTex(x, y, cobblePixel(x, y, 0), h = 0.52f, r = 0.72f)
                    }
                }
            }

            BlockType.RED_FLOWER, BlockType.TALL_GRASS, BlockType.AIR -> {
                for (y in 0 until 16) for (x in 0 until 16) {
                    setTex(x, y, argb(255, 95, 181, 66), h = 0.5f, r = 0.8f)
                }
            }
        }

        return PbrSurfaceData(albedo, height, roughness, metallic, emissive, relief)
    }

    private data class OreStyle(
        val gemCol: Int,
        val gemHi: Int,
        val seed: Int,
        val rough: Float,
        val metal: Float,
        val emis: Float
    )

    private fun isOreCluster(x: Int, y: Int, seed: Int): Boolean {
        val c1 = x in 3..5 && y in 3..5 && (x != 3 || y != 3)
        val c2 = x in 10..12 && y in 5..7 && (x != 12 || y != 7)
        val c3 = x in 5..7 && y in 10..12 && (x != 7 || y != 10)
        val c4 = x in 11..13 && y in 11..13 && hash(x, y, seed) % 2 == 0
        return c1 || c2 || c3 || c4
    }

    private fun rgb(hex: Int): Int = hex or (0xFF shl 24)
    private fun argb(a: Int, r: Int, g: Int, b: Int): Int =
        ((a and 0xFF) shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)

    private fun hash(x: Int, y: Int, seed: Int): Int {
        var h = (x * 374761393) xor (y * 668265263) xor (seed * 1442695041)
        h = (h xor (h ushr 13)) * 1274126177
        return (h xor (h ushr 16)) and 0x7FFFFFFF
    }

    private fun dirtPixel(x: Int, y: Int, variant: Int): Int {
        val h = hash(x, y, 2 + variant * 5) % 10
        return when {
            h == 0 -> rgb(0x523620)
            h in 1..2 -> rgb(0x634229)
            h in 3..6 -> rgb(0x795437)
            h in 7..8 -> rgb(0x886142)
            else -> rgb(0x917357)
        }
    }

    private fun grassTopPixel(x: Int, y: Int, variant: Int): Int {
        val h = hash(x, y, 1 + variant * 7) % 8
        return when {
            variant == 1 && h == 0 -> rgb(0x418C2A)
            variant == 2 && h >= 6 -> rgb(0x88DA64)
            h == 0 -> rgb(0x46922E)
            h in 1..2 -> rgb(0x52A538)
            h in 3..5 -> rgb(0x60B842)
            h == 6 -> rgb(0x71C850)
            else -> rgb(0x7FD45C)
        }
    }

    private fun stonePixel(x: Int, y: Int, variant: Int): Int {
        val h = hash(x, y, 3 + variant * 11) % 10
        val band = if ((y == 3 || y == 11) && (x + y) % 5 < 3) 1 else 0
        return when {
            band == 1 || h == 0 -> rgb(0x62686E)
            h in 1..3 -> rgb(0x72787E)
            h in 4..7 -> rgb(0x7E848A)
            else -> rgb(0x8D9399)
        }
    }

    private fun cobblePixel(x: Int, y: Int, variant: Int): Int {
        val row = y / 4
        val off = (row % 2) * 4
        val lx = (x + off) % 8
        val ly = y % 4
        val isSeam = ly == 0 || lx == 0 || (row == 2 && x == 11)
        if (isSeam) return rgb(0x4B5056)
        if (ly == 1 && lx in 1..6) return rgb(0x8C9298)
        val h = hash(x, y, 4 + variant * 3) % 5
        return when (h) {
            0 -> rgb(0x5D6268)
            1, 2 -> rgb(0x72787E)
            else -> rgb(0x80868C)
        }
    }

    private fun planksPixel(x: Int, y: Int, variant: Int): Int {
        val py = y % 4
        if (py == 0) return rgb(0x7C562C)
        val row = y / 4
        val jointX = when (row) { 0 -> 10; 1 -> 3; 2 -> 13; else -> 6 }
        if (x == jointX) return rgb(0x7C562C)
        val h = hash(x, y, 6 + variant * 3) % 6
        return when {
            py == 1 -> if (h == 0) rgb(0xB88B52) else rgb(0xC99E64)
            h in 0..1 -> rgb(0xA67B43)
            h in 2..4 -> rgb(0xB88B52)
            else -> rgb(0x9C723B)
        }
    }
}
