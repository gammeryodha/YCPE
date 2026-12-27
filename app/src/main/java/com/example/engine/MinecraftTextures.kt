package com.example.engine

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import com.example.data.BlockType
import kotlin.math.abs

data class BlockFaceBitmaps(
    val top: Bitmap,
    val side: Bitmap,
    val bottom: Bitmap
)

/**
 * Generates crisp 16x16 Minecraft-style pixel-art Bitmaps for every BlockType face.
 * Cached once in memory for zero-allocation 60 FPS perspective rendering.
 */
object MinecraftTextures {

    private val cache = HashMap<BlockType, BlockFaceBitmaps>(48)
    private var wireOnBmp: Bitmap? = null
    private var lampOnBmp: Bitmap? = null
    private val engineCache = HashMap<Int, BlockFaceBitmaps>(8)

    fun get(block: BlockType): BlockFaceBitmaps {
        return cache.getOrPut(block) { buildFor(block) }
    }

    fun getRedstoneWire(powered: Boolean): Bitmap {
        if (!powered) return get(BlockType.REDSTONE_WIRE).top
        return wireOnBmp ?: makeRedstoneWireBmp(true).also { wireOnBmp = it }
    }

    fun getRedstoneLamp(powered: Boolean): Bitmap {
        if (!powered) return get(BlockType.REDSTONE_LAMP).side
        return lampOnBmp ?: makeRedstoneLampBmp(true).also { lampOnBmp = it }
    }

    fun getRedstoneEngine(heatStage: Int): BlockFaceBitmaps {
        val stage = heatStage.coerceIn(0, 3)
        return engineCache.getOrPut(stage) { buildEngineStage(stage) }
    }

    private fun rgb(hex: Int): Int = hex or (0xFF shl 24)
    private fun argb(a: Int, r: Int, g: Int, b: Int): Int =
        ((a and 0xFF) shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)

    private fun hash(x: Int, y: Int, seed: Int): Int {
        var h = (x * 374761393) xor (y * 668265263) xor (seed * 1442695041)
        h = (h xor (h ushr 13)) * 1274126177
        return (h xor (h ushr 16)) and 0x7FFFFFFF
    }

    private fun makeBmp(gen: (x: Int, y: Int) -> Int): Bitmap {
        val pixels = IntArray(16 * 16)
        for (y in 0 until 16) {
            for (x in 0 until 16) {
                pixels[y * 16 + x] = gen(x, y)
            }
        }
        return Bitmap.createBitmap(pixels, 16, 16, Bitmap.Config.ARGB_8888)
    }

    private fun dirtPixel(x: Int, y: Int): Int {
        val h = hash(x, y, 2) % 10
        return when {
            h == 0 -> rgb(0x523620)
            h in 1..2 -> rgb(0x634229)
            h in 3..6 -> rgb(0x795437)
            h in 7..8 -> rgb(0x886142)
            else -> rgb(0x917357) // tiny stone speck in dirt
        }
    }

    private fun grassTopPixel(x: Int, y: Int): Int {
        val h = hash(x, y, 1) % 8
        return when {
            h == 0 -> rgb(0x46922E)
            h in 1..2 -> rgb(0x52A538)
            h in 3..5 -> rgb(0x60B842)
            h == 6 -> rgb(0x71C850)
            else -> rgb(0x7FD45C)
        }
    }

    private fun stonePixel(x: Int, y: Int): Int {
        val h = hash(x, y, 3) % 10
        val band = if ((y == 3 || y == 11) && (x + y) % 5 < 3) 1 else 0
        return when {
            band == 1 || h == 0 -> rgb(0x62686E)
            h in 1..3 -> rgb(0x72787E)
            h in 4..7 -> rgb(0x7E848A)
            else -> rgb(0x8D9399)
        }
    }

    private fun cobblePixel(x: Int, y: Int): Int {
        val row = y / 4
        val off = (row % 2) * 4
        val lx = (x + off) % 8
        val ly = y % 4
        val isSeam = ly == 0 || lx == 0 || (row == 2 && x == 11)
        if (isSeam) return rgb(0x4B5056)
        if (ly == 1 && lx in 1..6) return rgb(0x8C9298)
        val h = hash(x, y, 4) % 5
        return when (h) {
            0 -> rgb(0x5D6268)
            1, 2 -> rgb(0x72787E)
            else -> rgb(0x80868C)
        }
    }

    private fun planksPixel(x: Int, y: Int): Int {
        val py = y % 4
        if (py == 0) return rgb(0x7C562C) // horizontal plank seam
        val row = y / 4
        val jointX = when (row) {
            0 -> 10
            1 -> 3
            2 -> 13
            else -> 6
        }
        if (x == jointX) return rgb(0x7C562C)
        val h = hash(x, y, 6) % 6
        return when {
            py == 1 -> if (h == 0) rgb(0xB88B52) else rgb(0xC99E64) // top highlight
            h in 0..1 -> rgb(0xA67B43)
            h in 2..4 -> rgb(0xB88B52)
            else -> rgb(0x9C723B)
        }
    }

    private fun oreOverlay(x: Int, y: Int, base: Int, gemColor: Int, gemHighlight: Int, seed: Int): Int {
        val inCluster1 = x in 3..5 && y in 3..5 && (x != 3 || y != 3)
        val inCluster2 = x in 10..12 && y in 5..7 && (x != 12 || y != 7)
        val inCluster3 = x in 5..7 && y in 10..12 && (x != 7 || y != 10)
        val inCluster4 = x in 11..13 && y in 11..13 && hash(x, y, seed) % 2 == 0
        if (inCluster1 || inCluster2 || inCluster3 || inCluster4) {
            return if ((x + y) % 3 == 0) gemHighlight else gemColor
        }
        return base
    }

    private fun buildFor(block: BlockType): BlockFaceBitmaps {
        return when (block) {
            BlockType.GRASS -> {
                val top = makeBmp(::grassTopPixel)
                val side = makeBmp { x, y ->
                    val lipDepth = 3 + (hash(x, 0, 11) % 3)
                    when {
                        y == 0 -> rgb(0x79D058)
                        y < lipDepth -> grassTopPixel(x, y)
                        y == lipDepth -> rgb(0x46902D)
                        else -> dirtPixel(x, y)
                    }
                }
                val bot = makeBmp(::dirtPixel)
                BlockFaceBitmaps(top, side, bot)
            }

            BlockType.DIRT -> {
                val bmp = makeBmp(::dirtPixel)
                BlockFaceBitmaps(bmp, bmp, bmp)
            }

            BlockType.STONE -> {
                val bmp = makeBmp(::stonePixel)
                BlockFaceBitmaps(bmp, bmp, bmp)
            }

            BlockType.COBBLESTONE -> {
                val bmp = makeBmp(::cobblePixel)
                BlockFaceBitmaps(bmp, bmp, bmp)
            }

            BlockType.WOOD_LOG -> {
                val rings = makeBmp { x, y ->
                    val dx = abs(x - 7.5f)
                    val dy = abs(y - 7.5f)
                    val r = maxOf(dx, dy).toInt()
                    when {
                        r >= 7 -> rgb(0x5B3D20)
                        r == 5 || r == 2 -> rgb(0x8E683D)
                        r == 0 -> rgb(0x75532E)
                        else -> rgb(0xB48A55)
                    }
                }
                val bark = makeBmp { x, y ->
                    val h = hash(x, y, 5) % 5
                    when {
                        x % 4 == 0 && (y + x) % 3 != 0 -> rgb(0x483018)
                        x % 4 == 2 && h < 2 -> rgb(0x7D5935)
                        h == 0 -> rgb(0x593C20)
                        else -> rgb(0x6B4B2B)
                    }
                }
                BlockFaceBitmaps(rings, bark, rings)
            }

            BlockType.PLANKS -> {
                val bmp = makeBmp(::planksPixel)
                BlockFaceBitmaps(bmp, bmp, bmp)
            }

            BlockType.LEAVES -> {
                val bmp = makeBmp { x, y ->
                    val h = hash(x, y, 7) % 10
                    when {
                        h in 0..1 -> rgb(0x215014) // deep leaf shadow pocket
                        h in 2..4 -> rgb(0x367B22)
                        h in 5..7 -> rgb(0x4A9B32)
                        else -> rgb(0x64BB44)
                    }
                }
                BlockFaceBitmaps(bmp, bmp, bmp)
            }

            BlockType.SAND -> {
                val bmp = makeBmp { x, y ->
                    val h = hash(x, y, 8) % 8
                    when {
                        h == 0 -> rgb(0xC5B475)
                        h in 1..3 -> rgb(0xD8C789)
                        h in 4..6 -> rgb(0xE3D499)
                        else -> rgb(0xEFE2AE)
                    }
                }
                BlockFaceBitmaps(bmp, bmp, bmp)
            }

            BlockType.WATER -> {
                val bmp = makeBmp { x, y ->
                    val wave = (x + y * 2) % 8 == 0 || (x - y + 16) % 9 == 0
                    if (wave) argb(190, 118, 194, 250) else argb(180, 44, 126, 212)
                }
                BlockFaceBitmaps(bmp, bmp, bmp)
            }

            BlockType.GLASS -> {
                val bmp = makeBmp { x, y ->
                    val border = x == 0 || y == 0 || x == 15 || y == 15
                    val glare = (x + y == 5 && x in 2..4) || (x + y == 6 && x in 2..3) || (x + y == 21 && x in 10..12)
                    when {
                        border -> argb(235, 190, 232, 248)
                        glare -> argb(220, 245, 253, 255)
                        else -> argb(95, 152, 214, 240)
                    }
                }
                BlockFaceBitmaps(bmp, bmp, bmp)
            }

            BlockType.BRICK -> {
                val bmp = makeBmp { x, y ->
                    val row = y / 4
                    val ly = y % 4
                    val off = if (row % 2 == 0) 0 else 4
                    val lx = (x + off) % 8
                    if (ly == 0 || lx == 0) return@makeBmp rgb(0xCFC8BD) // pale mortar
                    val h = hash(x, y, 11) % 5
                    when {
                        ly == 1 -> rgb(0xC05E4C)
                        h == 0 -> rgb(0x8E3B2E)
                        else -> rgb(0xAA4B3B)
                    }
                }
                BlockFaceBitmaps(bmp, bmp, bmp)
            }

            BlockType.COAL_ORE -> {
                val bmp = makeBmp { x, y -> oreOverlay(x, y, stonePixel(x, y), rgb(0x1E2024), rgb(0x363A40), 17) }
                BlockFaceBitmaps(bmp, bmp, bmp)
            }

            BlockType.IRON_ORE -> {
                val bmp = makeBmp { x, y -> oreOverlay(x, y, stonePixel(x, y), rgb(0xD4AC8E), rgb(0xEAC9AE), 18) }
                BlockFaceBitmaps(bmp, bmp, bmp)
            }

            BlockType.DIAMOND_ORE -> {
                val bmp = makeBmp { x, y -> oreOverlay(x, y, stonePixel(x, y), rgb(0x31DCE3), rgb(0xA4FAFD), 19) }
                BlockFaceBitmaps(bmp, bmp, bmp)
            }

            BlockType.EMERALD_ORE -> {
                val bmp = makeBmp { x, y -> oreOverlay(x, y, stonePixel(x, y), rgb(0x28D86B), rgb(0x98FCC0), 12) }
                BlockFaceBitmaps(bmp, bmp, bmp)
            }

            BlockType.GOLD_BLOCK -> {
                val bmp = makeBmp { x, y ->
                    val outer = x == 0 || y == 0 || x == 15 || y == 15
                    val inner = x == 1 || y == 1 || x == 14 || y == 14
                    val shine = x + y in 7..9 && x in 3..8
                    when {
                        outer -> rgb(0xC9981B)
                        inner -> if (x == 1 || y == 1) rgb(0xFFF394) else rgb(0xD9A921)
                        shine -> rgb(0xFFF7B2)
                        else -> rgb(0xF5CE42)
                    }
                }
                BlockFaceBitmaps(bmp, bmp, bmp)
            }

            BlockType.TORCH_BLOCK -> {
                val bmp = makeBmp { x, y ->
                    val frame = x <= 1 || x >= 14 || y <= 1 || y >= 14
                    val dist = abs(x - 7.5f) + abs(y - 7.5f)
                    when {
                        frame -> rgb(0x6D4A2A)
                        dist < 3.5f -> rgb(0xFFFCE0)
                        dist < 6.5f -> rgb(0xFFDC64)
                        else -> rgb(0xFFA726)
                    }
                }
                BlockFaceBitmaps(bmp, bmp, bmp)
            }

            BlockType.SNOW -> {
                val bmp = makeBmp { x, y ->
                    val h = hash(x, y, 15) % 6
                    when (h) {
                        0 -> rgb(0xD9E8F5)
                        1, 2 -> rgb(0xE9F1F8)
                        else -> rgb(0xF7FAFD)
                    }
                }
                BlockFaceBitmaps(bmp, bmp, bmp)
            }

            BlockType.BEDROCK -> {
                val bmp = makeBmp { x, y ->
                    val h = hash(x, y, 16) % 5
                    when (h) {
                        0 -> rgb(0x141618)
                        1, 2 -> rgb(0x2D3035)
                        3 -> rgb(0x454A51)
                        else -> rgb(0x575D66)
                    }
                }
                BlockFaceBitmaps(bmp, bmp, bmp)
            }

            BlockType.CRAFTING_TABLE -> {
                val top = makeBmp { x, y ->
                    val border = x <= 1 || x >= 14 || y <= 1 || y >= 14
                    val grid = x == 5 || x == 10 || y == 5 || y == 10
                    when {
                        border -> planksPixel(x, y)
                        grid -> rgb(0x54371B)
                        else -> rgb(0xBA8E54)
                    }
                }
                val side = makeBmp { x, y ->
                    val rim = y <= 2 || x == 0 || x == 15
                    val hammer = (x in 3..6 && y in 5..6) || (x == 4 && y in 7..12)
                    val saw = (x in 10..12 && y in 5..11)
                    when {
                        y == 3 -> rgb(0x52351A)
                        rim -> planksPixel(x, y)
                        hammer -> if (y <= 6) rgb(0x8B9198) else rgb(0x5D3E20)
                        saw -> rgb(0xC2C8CE)
                        else -> planksPixel(x, y)
                    }
                }
                val bot = makeBmp(::planksPixel)
                BlockFaceBitmaps(top, side, bot)
            }

            BlockType.TNT -> {
                val top = makeBmp { x, y ->
                    val ring = (x in 6..9 && y in 6..9)
                    val wick = x in 7..8 && y in 7..8
                    when {
                        wick -> rgb(0x1F1F1F)
                        ring -> rgb(0xDEDBD2)
                        x % 3 == 0 -> rgb(0x9E261C)
                        else -> rgb(0xCF3E30)
                    }
                }
                val side = makeBmp { x, y ->
                    if (y in 5..10) {
                        // Crisp white label band with black "TNT" pixel letters!
                        val isT1 = (y == 6 && x in 2..4) || (x == 3 && y in 6..9)
                        val isN = (x == 6 && y in 6..9) || (x == 9 && y in 6..9) || (x == 7 && y == 7) || (x == 8 && y == 8)
                        val isT2 = (y == 6 && x in 11..13) || (x == 12 && y in 6..9)
                        if (isT1 || isN || isT2) rgb(0x181818) else rgb(0xF2EFE8)
                    } else {
                        if (x % 3 == 0) rgb(0x9D281D) else rgb(0xCE3E30)
                    }
                }
                BlockFaceBitmaps(top, side, top)
            }

            BlockType.GLOWSTONE -> {
                val bmp = makeBmp { x, y ->
                    val vein = (x + y * 2) % 7 == 0 || (x * 2 - y + 16) % 9 == 0
                    val core = (x in 3..5 && y in 3..5) || (x in 10..12 && y in 9..11)
                    when {
                        vein -> rgb(0x9E6B1E)
                        core -> rgb(0xFFFAD1)
                        else -> rgb(0xF6CF5D)
                    }
                }
                BlockFaceBitmaps(bmp, bmp, bmp)
            }

            BlockType.CHEST -> {
                val top = makeBmp { x, y ->
                    val edge = x == 0 || y == 0 || x == 15 || y == 15
                    if (edge) rgb(0x523414) else if (x == 1 || y == 1) rgb(0xB88240) else rgb(0x9C6B2F)
                }
                val side = makeBmp { x, y ->
                    val edge = x == 0 || y == 0 || x == 15 || y == 15
                    val latch = x in 6..9 && y in 4..7
                    when {
                        latch -> if (y == 7) rgb(0x6D7278) else rgb(0xE2E6EA)
                        y == 5 -> rgb(0x2E1C0A)
                        edge -> rgb(0x523414)
                        else -> rgb(0x9C6B2F)
                    }
                }
                BlockFaceBitmaps(top, side, top)
            }

            BlockType.FURNACE -> {
                val top = makeBmp { x, y ->
                    val edge = x == 0 || y == 0 || x == 15 || y == 15
                    if (edge) rgb(0x50555B) else stonePixel(x, y)
                }
                val side = makeBmp { x, y ->
                    val upperVent = x in 3..12 && y in 3..6
                    val firebox = x in 4..11 && y in 10..13
                    val ember = x in 5..10 && y in 11..12
                    when {
                        ember -> if ((x + y) % 2 == 0) rgb(0xFFD54F) else rgb(0xFF6D1F)
                        upperVent || firebox -> rgb(0x242629)
                        else -> cobblePixel(x, y)
                    }
                }
                BlockFaceBitmaps(top, side, top)
            }

            BlockType.BOOKSHELF -> {
                val plank = makeBmp(::planksPixel)
                val side = makeBmp { x, y ->
                    if (y <= 1 || y in 7..8 || y >= 14) return@makeBmp planksPixel(x, y)
                    val bookIdx = x / 3
                    val seam = x % 3 == 0
                    if (seam) return@makeBmp rgb(0x52351A)
                    val colors = intArrayOf(
                        rgb(0xC63E38), rgb(0x3D7EC4), rgb(0xD4A838),
                        rgb(0x3D9B4A), rgb(0x9B4DCA), rgb(0xD96D2E)
                    )
                    val base = colors[(bookIdx + (y / 7) * 2) % colors.size]
                    if (y == 3 || y == 10) rgb(0xF0E6C8) else base
                }
                BlockFaceBitmaps(plank, side, plank)
            }

            BlockType.BED -> {
                val top = makeBmp { x, y ->
                    when {
                        y <= 5 -> if (x == 0 || x == 15 || y == 0) rgb(0xD8D8D8) else rgb(0xF5F5F5) // White pillow
                        y == 6 -> rgb(0xEAEAEA) // Sheet fold
                        else -> if ((x + y) % 4 == 0) rgb(0xB92B23) else rgb(0xD63B32) // Red quilt
                    }
                }
                val side = makeBmp { x, y ->
                    when {
                        y <= 6 -> rgb(0xD23830)
                        y <= 10 -> rgb(0x9B6E3A) // Oak wood frame
                        x <= 2 || x >= 13 -> rgb(0x785227) // Legs
                        else -> argb(0, 0, 0, 0)
                    }
                }
                BlockFaceBitmaps(top, side, makeBmp(::planksPixel))
            }

            BlockType.LAVA -> {
                val bmp = makeBmp { x, y ->
                    val h = hash(x, y, 29) % 8
                    when {
                        h == 0 -> rgb(0xFFF176)
                        h in 1..2 -> rgb(0xFFA726)
                        h in 3..5 -> rgb(0xEE5814)
                        else -> rgb(0xC8370B)
                    }
                }
                BlockFaceBitmaps(bmp, bmp, bmp)
            }

            BlockType.REDSTONE_ORE -> {
                val bmp = makeBmp { x, y -> oreOverlay(x, y, stonePixel(x, y), rgb(0xCF1919), rgb(0xFF5A5A), 31) }
                BlockFaceBitmaps(bmp, bmp, bmp)
            }

            BlockType.REDSTONE_WIRE -> {
                val bmp = makeRedstoneWireBmp(false)
                BlockFaceBitmaps(bmp, bmp, bmp)
            }

            BlockType.REDSTONE_TORCH -> {
                val top = makeBmp { x, y ->
                    val center = x in 6..9 && y in 6..9
                    val glow = x in 5..10 && y in 5..10
                    when {
                        center -> rgb(0xFFFFA8)
                        glow -> rgb(0xFF2B2B)
                        else -> argb(0, 0, 0, 0)
                    }
                }
                val side = makeBmp { x, y ->
                    val tip = x in 6..9 && y in 2..5
                    val core = x in 7..8 && y in 3..4
                    val stick = x in 7..8 && y in 6..15
                    when {
                        core -> rgb(0xFFFFA8)
                        tip -> rgb(0xFF2424)
                        stick -> rgb(0x704B27)
                        else -> argb(0, 0, 0, 0)
                    }
                }
                BlockFaceBitmaps(top, side, top)
            }

            BlockType.LEVER -> buildLeverBitmaps(powered = false)

            BlockType.LEVER_ON -> buildLeverBitmaps(powered = true)

            BlockType.REDSTONE_BLOCK -> {
                val bmp = makeBmp { x, y ->
                    val border = x == 0 || y == 0 || x == 15 || y == 15
                    val facet = (x + y) % 5 == 0 || (x - y + 16) % 7 == 0
                    val glint = (x in 3..6 && y in 3..5) || (x in 10..12 && y in 10..12)
                    when {
                        border -> rgb(0x780A0A)
                        glint -> rgb(0xFF5C5C)
                        facet -> rgb(0x9E1111)
                        else -> rgb(0xCF1B1B)
                    }
                }
                BlockFaceBitmaps(bmp, bmp, bmp)
            }

            BlockType.REDSTONE_LAMP -> {
                val unlit = makeRedstoneLampBmp(false)
                BlockFaceBitmaps(unlit, unlit, unlit)
            }

            BlockType.PISTON -> {
                val top = makeBmp { x, y ->
                    val rim = x <= 1 || y <= 1 || x >= 14 || y >= 14
                    val corner = (x in 2..3 || x in 12..13) && (y in 2..3 || y in 12..13)
                    when {
                        rim -> rgb(0x8D6333)
                        corner -> rgb(0x7A8087)
                        else -> planksPixel(x, y)
                    }
                }
                val side = makeBmp { x, y ->
                    when {
                        y <= 3 -> planksPixel(x, y) // oak push head
                        y == 4 -> rgb(0x303438) // neck gap
                        y == 5 || y == 6 -> if (x % 4 == 0) rgb(0x6D7278) else rgb(0x90969D) // iron collar
                        else -> cobblePixel(x, y)
                    }
                }
                BlockFaceBitmaps(top, side, makeBmp(::cobblePixel))
            }

            BlockType.REDSTONE_ENGINE -> buildEngineStage(0)

            BlockType.RED_FLOWER, BlockType.TALL_GRASS, BlockType.AIR -> {
                val bmp = makeBmp { _, _ -> argb(255, 95, 181, 66) }
                BlockFaceBitmaps(bmp, bmp, bmp)
            }
        }
    }

    private fun makeRedstoneWireBmp(powered: Boolean): Bitmap {
        val core = if (powered) rgb(0xFF2B2B) else rgb(0x6E0D0D)
        val bright = if (powered) rgb(0xFF8C8C) else rgb(0x921919)
        return makeBmp { x, y ->
            val cross = (x in 6..9 || y in 6..9)
            val center = x in 5..10 && y in 5..10
            val speck = hash(x, y, 41) % 3 == 0
            when {
                center && (x in 7..8 && y in 7..8) -> bright
                center || (cross && (x in 2..13 && y in 2..13)) -> if (speck) bright else core
                else -> argb(0, 0, 0, 0)
            }
        }
    }

    private fun makeRedstoneLampBmp(powered: Boolean): Bitmap {
        return makeBmp { x, y ->
            val outer = x == 0 || y == 0 || x == 15 || y == 15
            val crossBar = x == 7 || x == 8 || y == 7 || y == 8
            val diagFrame = (x <= 2 || x >= 13) && (y <= 2 || y >= 13)
            when {
                outer || diagFrame -> if (powered) rgb(0x6B4E23) else rgb(0x3D2A13)
                crossBar -> if (powered) rgb(0x8D672D) else rgb(0x4F381C)
                powered -> if (x in 4..11 && y in 4..11) rgb(0xFFF3B0) else rgb(0xFFD56B)
                else -> if ((x + y) % 3 == 0) rgb(0x6E4C24) else rgb(0x8A6332)
            }
        }
    }

    private fun buildLeverBitmaps(powered: Boolean): BlockFaceBitmaps {
        val tipColor = if (powered) rgb(0xFF2B2B) else rgb(0x7E1717)
        val top = makeBmp { x, y ->
            val base = x in 3..12 && y in 3..12
            val handle = if (powered) (x in 9..11 && y in 6..9) else (x in 4..6 && y in 6..9)
            when {
                handle -> tipColor
                base -> cobblePixel(x, y)
                else -> argb(0, 0, 0, 0)
            }
        }
        val side = makeBmp { x, y ->
            val base = x in 3..12 && y >= 12
            val stick = if (powered) {
                (x in 8..10 && y in 6..11)
            } else {
                (x in 5..7 && y in 6..11)
            }
            val knob = if (powered) (x in 9..11 && y in 4..6) else (x in 4..6 && y in 4..6)
            when {
                knob -> tipColor
                stick -> rgb(0x704B27)
                base -> cobblePixel(x, y)
                else -> argb(0, 0, 0, 0)
            }
        }
        return BlockFaceBitmaps(top, side, top)
    }

    private fun buildEngineStage(stage: Int): BlockFaceBitmaps {
        val coreColor = when (stage) {
            1 -> rgb(0x46D946) // Warm Green
            2 -> rgb(0xFF9800) // Fast Orange
            3 -> rgb(0xFF2929) // Overdrive Red
            else -> rgb(0x3DBBFF) // Cool Blue
        }
        val coreGlow = when (stage) {
            1 -> rgb(0xB9FFB9)
            2 -> rgb(0xFFE082)
            3 -> rgb(0xFFA8A8)
            else -> rgb(0xB3E5FC)
        }
        val top = makeBmp { x, y ->
            val rim = x <= 1 || y <= 1 || x >= 14 || y >= 14
            val redCoil = x == 2 || y == 2 || x == 13 || y == 13
            val piston = x in 4..11 && y in 4..11
            when {
                rim -> rgb(0x3A3E44)
                redCoil -> if (stage >= 2) rgb(0xFF3333) else rgb(0xAA1818)
                piston && (x in 6..9 && y in 6..9) -> coreGlow
                piston -> coreColor
                else -> rgb(0xD49E32) // Brass housing
            }
        }
        val side = makeBmp { x, y ->
            val frame = x <= 1 || x >= 14 || y == 0 || y >= 14
            val brass = y in 2..3 || y in 12..13
            val window = x in 4..11 && y in 5..10
            val core = x in 6..9 && y in 6..9
            when {
                frame -> cobblePixel(x, y)
                brass -> rgb(0xC9932B)
                core -> coreGlow
                window -> coreColor
                x in 2..3 || x in 12..13 -> rgb(0x9E1919)
                else -> rgb(0x4D5259)
            }
        }
        return BlockFaceBitmaps(top, side, makeBmp(::cobblePixel))
    }
}
