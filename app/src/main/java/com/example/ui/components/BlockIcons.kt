package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.BlockType
import com.example.data.FoodType
import com.example.data.ToolType
import com.example.data.WorldTemplate
import com.example.ui.theme.HeartDark
import com.example.ui.theme.HeartHighlight
import com.example.ui.theme.HeartRed
import com.example.ui.theme.HungerBone
import com.example.ui.theme.HungerDark
import com.example.ui.theme.HungerOrange
import com.example.ui.theme.SkyTop
import com.example.ui.theme.YcpeBorder

/**
 * Crisp isometric voxel cube icon for hotbar slots, inventory palette, crafting, and block previews.
 */
@Composable
fun VoxelBlockIcon(
    block: BlockType,
    modifier: Modifier = Modifier,
    iconSize: Dp = 28.dp
) {
    Canvas(modifier = modifier.size(iconSize)) {
        val w = size.width
        val h = size.height

        if (block == BlockType.RED_FLOWER) {
            drawRect(Color(0xFF3E8E27), Offset(w * 0.45f, h * 0.46f), Size(w * 0.10f, h * 0.44f))
            drawRect(Color(0xFF3E8E27), Offset(w * 0.28f, h * 0.60f), Size(w * 0.18f, h * 0.10f))
            drawRect(Color(0xFFE53935), Offset(w * 0.26f, h * 0.16f), Size(w * 0.48f, h * 0.34f))
            drawRect(Color(0xFF212121), Offset(w * 0.42f, h * 0.26f), Size(w * 0.16f, h * 0.14f))
            return@Canvas
        }
        if (block == BlockType.TALL_GRASS) {
            drawRect(Color(0xFF479A2C), Offset(w * 0.18f, h * 0.34f), Size(w * 0.14f, h * 0.56f))
            drawRect(Color(0xFF60C042), Offset(w * 0.42f, h * 0.18f), Size(w * 0.16f, h * 0.72f))
            drawRect(Color(0xFF479A2C), Offset(w * 0.68f, h * 0.38f), Size(w * 0.14f, h * 0.52f))
            return@Canvas
        }

        val top = Path().apply {
            moveTo(w * 0.5f, h * 0.08f)
            lineTo(w * 0.90f, h * 0.28f)
            lineTo(w * 0.5f, h * 0.48f)
            lineTo(w * 0.10f, h * 0.28f)
            close()
        }
        val left = Path().apply {
            moveTo(w * 0.10f, h * 0.28f)
            lineTo(w * 0.5f, h * 0.48f)
            lineTo(w * 0.5f, h * 0.92f)
            lineTo(w * 0.10f, h * 0.72f)
            close()
        }
        val right = Path().apply {
            moveTo(w * 0.5f, h * 0.48f)
            lineTo(w * 0.90f, h * 0.28f)
            lineTo(w * 0.90f, h * 0.72f)
            lineTo(w * 0.5f, h * 0.92f)
            close()
        }
        val darkRight = Color(
            red = (block.sideColor.red * 0.74f).coerceIn(0f, 1f),
            green = (block.sideColor.green * 0.74f).coerceIn(0f, 1f),
            blue = (block.sideColor.blue * 0.74f).coerceIn(0f, 1f),
            alpha = block.sideColor.alpha
        )
        drawPath(top, color = block.topColor)
        drawPath(left, color = block.sideColor)
        drawPath(right, color = darkRight)

        when (block) {
            BlockType.GRASS -> {
                val lipL = Path().apply {
                    moveTo(w * 0.10f, h * 0.28f)
                    lineTo(w * 0.5f, h * 0.48f)
                    lineTo(w * 0.5f, h * 0.58f)
                    lineTo(w * 0.10f, h * 0.38f)
                    close()
                }
                val lipR = Path().apply {
                    moveTo(w * 0.5f, h * 0.48f)
                    lineTo(w * 0.90f, h * 0.28f)
                    lineTo(w * 0.90f, h * 0.38f)
                    lineTo(w * 0.5f, h * 0.58f)
                    close()
                }
                drawPath(lipL, color = block.sideAccent)
                drawPath(lipR, color = Color(0xFF478F2B))
            }
            BlockType.EMERALD_ORE, BlockType.DIAMOND_ORE, BlockType.IRON_ORE, BlockType.COAL_ORE -> {
                drawRect(color = block.sideAccent, topLeft = Offset(w * 0.22f, h * 0.52f), size = Size(w * 0.14f, h * 0.14f))
                drawRect(color = block.sideAccent, topLeft = Offset(w * 0.62f, h * 0.58f), size = Size(w * 0.14f, h * 0.14f))
            }
            BlockType.TNT -> {
                drawRect(color = Color(0xFFF0EDE6), topLeft = Offset(w * 0.10f, h * 0.44f), size = Size(w * 0.80f, h * 0.22f))
            }
            BlockType.TORCH_BLOCK, BlockType.GLOWSTONE, BlockType.LAVA -> {
                drawRect(color = Color(0xFFFFF9C4), topLeft = Offset(w * 0.36f, h * 0.18f), size = Size(w * 0.28f, h * 0.22f))
            }
            BlockType.CHEST -> {
                drawRect(color = Color(0xFFDADEE2), topLeft = Offset(w * 0.24f, h * 0.46f), size = Size(w * 0.12f, h * 0.16f))
            }
            BlockType.FURNACE -> {
                drawRect(color = Color(0xFF232528), topLeft = Offset(w * 0.18f, h * 0.46f), size = Size(w * 0.22f, h * 0.16f))
                drawRect(color = Color(0xFFFF7043), topLeft = Offset(w * 0.18f, h * 0.64f), size = Size(w * 0.22f, h * 0.14f))
            }
            BlockType.BOOKSHELF -> {
                drawRect(color = Color(0xFFC63E38), topLeft = Offset(w * 0.16f, h * 0.44f), size = Size(w * 0.10f, h * 0.18f))
                drawRect(color = Color(0xFF3E82C6), topLeft = Offset(w * 0.28f, h * 0.48f), size = Size(w * 0.10f, h * 0.18f))
                drawRect(color = Color(0xFFD4AC3D), topLeft = Offset(w * 0.58f, h * 0.44f), size = Size(w * 0.10f, h * 0.18f))
            }
            BlockType.BED -> {
                drawRect(color = Color(0xFFF4F4F4), topLeft = Offset(w * 0.38f, h * 0.16f), size = Size(w * 0.24f, h * 0.14f))
            }
            BlockType.REDSTONE_ORE -> {
                drawRect(color = Color(0xFFE52222), topLeft = Offset(w * 0.22f, h * 0.52f), size = Size(w * 0.14f, h * 0.14f))
                drawRect(color = Color(0xFFFF5252), topLeft = Offset(w * 0.62f, h * 0.58f), size = Size(w * 0.14f, h * 0.14f))
            }
            BlockType.REDSTONE_WIRE -> {
                drawRect(color = Color(0xFFFF2424), topLeft = Offset(w * 0.24f, h * 0.24f), size = Size(w * 0.52f, h * 0.12f))
                drawRect(color = Color(0xFFFF6E6E), topLeft = Offset(w * 0.44f, h * 0.14f), size = Size(w * 0.12f, h * 0.32f))
            }
            BlockType.REDSTONE_TORCH, BlockType.LEVER, BlockType.LEVER_ON -> {
                drawRect(color = Color(0xFF6B4B2B), topLeft = Offset(w * 0.43f, h * 0.32f), size = Size(w * 0.14f, h * 0.42f))
                drawRect(color = Color(0xFFFF3030), topLeft = Offset(w * 0.38f, h * 0.14f), size = Size(w * 0.24f, h * 0.20f))
            }
            BlockType.REDSTONE_BLOCK -> {
                drawRect(color = Color(0xFFFF6B6B), topLeft = Offset(w * 0.24f, h * 0.20f), size = Size(w * 0.20f, h * 0.12f))
            }
            BlockType.REDSTONE_LAMP -> {
                drawRect(color = Color(0xFFFFE57F), topLeft = Offset(w * 0.24f, h * 0.48f), size = Size(w * 0.22f, h * 0.24f))
                drawRect(color = Color(0xFFFFD54F), topLeft = Offset(w * 0.56f, h * 0.48f), size = Size(w * 0.22f, h * 0.24f))
            }
            BlockType.PISTON -> {
                drawRect(color = Color(0xFFB58A52), topLeft = Offset(w * 0.18f, h * 0.20f), size = Size(w * 0.64f, h * 0.14f))
                drawRect(color = Color(0xFF454A50), topLeft = Offset(w * 0.20f, h * 0.50f), size = Size(w * 0.22f, h * 0.20f))
            }
            BlockType.REDSTONE_ENGINE -> {
                drawRect(color = Color(0xFFD9A434), topLeft = Offset(w * 0.20f, h * 0.48f), size = Size(w * 0.22f, h * 0.24f))
                drawRect(color = Color(0xFFFF3333), topLeft = Offset(w * 0.58f, h * 0.48f), size = Size(w * 0.22f, h * 0.24f))
                drawRect(color = Color(0xFF4FC3F7), topLeft = Offset(w * 0.40f, h * 0.20f), size = Size(w * 0.20f, h * 0.14f))
            }
            else -> Unit
        }

        drawPath(top, color = Color.Black.copy(alpha = 0.25f), style = Stroke(1.2f))
        drawPath(left, color = Color.Black.copy(alpha = 0.25f), style = Stroke(1.2f))
        drawPath(right, color = Color.Black.copy(alpha = 0.25f), style = Stroke(1.2f))
    }
}

@Composable
fun PixelFoodIcon(
    foodType: FoodType,
    modifier: Modifier = Modifier,
    iconSize: Dp = 24.dp
) {
    Canvas(modifier = modifier.size(iconSize)) {
        val u = size.width / 8f
        when (foodType) {
            FoodType.COOKED_BEEF -> {
                drawRect(Color(0xFF5D2614), Offset(u, 2 * u), Size(6 * u, 4 * u))
                drawRect(Color(0xFFA94D2B), Offset(1.5f * u, 2.5f * u), Size(5 * u, 3 * u))
                drawRect(Color(0xFFF2D6B3), Offset(2 * u, 3 * u), Size(1.5f * u, 1.5f * u))
            }
            FoodType.APPLE -> {
                drawRect(Color(0xFF4F341D), Offset(3.5f * u, u), Size(u, 1.5f * u))
                drawRect(Color(0xFFE53935), Offset(1.5f * u, 2 * u), Size(5 * u, 4.5f * u))
                drawRect(Color(0xFFFF8A80), Offset(2 * u, 2.5f * u), Size(1.2f * u, 1.5f * u))
            }
            FoodType.GOLDEN_APPLE -> {
                drawRect(Color(0xFF4F341D), Offset(3.5f * u, u), Size(u, 1.5f * u))
                drawRect(Color(0xFFEAB308), Offset(1.5f * u, 2 * u), Size(5 * u, 4.5f * u))
                drawRect(Color(0xFFFFF59D), Offset(2 * u, 2.5f * u), Size(1.4f * u, 1.6f * u))
            }
        }
    }
}

@Composable
fun PixelToolIcon(
    toolType: ToolType,
    modifier: Modifier = Modifier,
    iconSize: Dp = 26.dp
) {
    Canvas(modifier = modifier.size(iconSize)) {
        val u = size.width / 8f
        val wood = Color(0xFF8C5B32)
        val metal = if (toolType == ToolType.SWORD) Color(0xFF42E5EA) else Color(0xFFD5DCE2)
        val metalDark = if (toolType == ToolType.SWORD) Color(0xFF1A9BA3) else Color(0xFF8D969E)

        when (toolType) {
            ToolType.PICKAXE -> {
                for (i in 1..5) {
                    drawRect(color = wood, topLeft = Offset((i) * u, (7 - i) * u), size = Size(u, u))
                }
                drawRect(color = metal, topLeft = Offset(2 * u, 1 * u), size = Size(4 * u, u))
                drawRect(color = metal, topLeft = Offset(5 * u, 2 * u), size = Size(u, 2 * u))
                drawRect(color = metalDark, topLeft = Offset(6 * u, 3 * u), size = Size(u, 2 * u))
                drawRect(color = metalDark, topLeft = Offset(1 * u, 1 * u), size = Size(u, u))
            }
            ToolType.SWORD -> {
                drawRect(color = wood, topLeft = Offset(1 * u, 6 * u), size = Size(u, u))
                drawRect(color = Color(0xFFB58616), topLeft = Offset(2 * u, 5 * u), size = Size(u, u))
                drawRect(color = Color(0xFFE8BC2B), topLeft = Offset(1.5f * u, 4 * u), size = Size(u, u))
                drawRect(color = Color(0xFFE8BC2B), topLeft = Offset(3 * u, 5.5f * u), size = Size(u, u))
                for (i in 0..3) {
                    drawRect(color = metal, topLeft = Offset((3 + i) * u, (4 - i) * u), size = Size(u * 1.15f, u * 1.15f))
                    drawRect(color = metalDark, topLeft = Offset((3.4f + i) * u, (4.3f - i) * u), size = Size(u * 0.55f, u * 0.55f))
                }
            }
            ToolType.BOW -> {
                // Curved bow wood
                drawRect(color = wood, topLeft = Offset(4.5f * u, 1 * u), size = Size(1.5f * u, u))
                drawRect(color = wood, topLeft = Offset(5.5f * u, 2 * u), size = Size(u, 4 * u))
                drawRect(color = wood, topLeft = Offset(4.5f * u, 6 * u), size = Size(1.5f * u, u))
                // Bowstring
                drawLine(Color(0xFFE0E0E0), Offset(4.5f * u, 1.5f * u), Offset(4.5f * u, 6.5f * u), strokeWidth = 1.6f)
                // Arrow shaft + flint tip
                drawLine(Color(0xFFB98B52), Offset(1.5f * u, 4 * u), Offset(6.5f * u, 4 * u), strokeWidth = 2.2f)
                drawRect(color = Color(0xFFD5DCE2), topLeft = Offset(1 * u, 3.3f * u), size = Size(1.2f * u, 1.4f * u))
            }
        }
    }
}

/**
 * Pixel-art world preview thumbnail for the Worlds List screen.
 */
@Composable
fun WorldThumbnail(
    template: WorldTemplate,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(3.dp))
            .background(Color(0xFF181C20))
            .border(1.dp, YcpeBorder, RoundedCornerShape(3.dp))
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = this.size.width
            val h = this.size.height
            when (template) {
                WorldTemplate.VALLEY, WorldTemplate.PLAINS -> {
                    drawRect(color = SkyTop, size = Size(w, h * 0.45f))
                    drawRect(color = Color(0xFF5BB837), topLeft = Offset(0f, h * 0.36f), size = Size(w, h * 0.22f))
                    drawRect(color = Color(0xFF7D5333), topLeft = Offset(0f, h * 0.56f), size = Size(w, h * 0.44f))
                    drawRect(color = Color(0xFF5C3B1E), topLeft = Offset(w * 0.65f, h * 0.24f), size = Size(w * 0.1f, h * 0.16f))
                    drawRect(color = Color(0xFF3A8526), topLeft = Offset(w * 0.54f, h * 0.08f), size = Size(w * 0.32f, h * 0.18f))
                }
                WorldTemplate.CASTLE -> {
                    drawRect(color = Color(0xFF3D4550), size = Size(w, h))
                    drawRect(color = Color(0xFF838991), topLeft = Offset(w * 0.14f, h * 0.30f), size = Size(w * 0.72f, h * 0.70f))
                    drawRect(color = Color(0xFF6B7078), topLeft = Offset(w * 0.14f, h * 0.16f), size = Size(w * 0.20f, h * 0.20f))
                    drawRect(color = Color(0xFF6B7078), topLeft = Offset(w * 0.66f, h * 0.16f), size = Size(w * 0.20f, h * 0.20f))
                    drawRect(color = Color(0xFF282C30), topLeft = Offset(w * 0.40f, h * 0.62f), size = Size(w * 0.20f, h * 0.38f))
                    drawRect(color = Color(0xFFFFD54F), topLeft = Offset(w * 0.22f, h * 0.42f), size = Size(w * 0.10f, h * 0.10f))
                    drawRect(color = Color(0xFFFFD54F), topLeft = Offset(w * 0.68f, h * 0.42f), size = Size(w * 0.10f, h * 0.10f))
                }
                WorldTemplate.SKYBLOCK -> {
                    drawRect(color = Color(0xFF3C8AE6), size = Size(w, h))
                    drawRect(color = Color.White.copy(alpha = 0.7f), topLeft = Offset(w * 0.08f, h * 0.12f), size = Size(w * 0.34f, h * 0.12f))
                    drawRect(color = Color(0xFF5DC03B), topLeft = Offset(w * 0.18f, h * 0.50f), size = Size(w * 0.64f, h * 0.16f))
                    drawRect(color = Color(0xFF835836), topLeft = Offset(w * 0.24f, h * 0.66f), size = Size(w * 0.52f, h * 0.16f))
                    drawRect(color = Color(0xFF7B8187), topLeft = Offset(w * 0.38f, h * 0.82f), size = Size(w * 0.24f, h * 0.10f))
                    drawRect(color = Color(0xFF6B4626), topLeft = Offset(w * 0.48f, h * 0.34f), size = Size(w * 0.09f, h * 0.16f))
                    drawRect(color = Color(0xFF42962C), topLeft = Offset(w * 0.36f, h * 0.18f), size = Size(w * 0.33f, h * 0.18f))
                }
            }
        }
    }
}

@Composable
fun PixelHeartsRow(health: Int, maxHearts: Int = 10, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (i in 0 until maxHearts) {
            val state = (health - i * 2).coerceIn(0, 2)
            Canvas(modifier = Modifier.size(11.dp)) {
                val u = size.width / 7f
                drawRect(Color.Black, Offset(u, 0f), Size(2 * u, u))
                drawRect(Color.Black, Offset(4 * u, 0f), Size(2 * u, u))
                drawRect(Color.Black, Offset(0f, u), Size(7 * u, 3 * u))
                drawRect(Color.Black, Offset(u, 4 * u), Size(5 * u, u))
                drawRect(Color.Black, Offset(2 * u, 5 * u), Size(3 * u, u))
                drawRect(Color.Black, Offset(3 * u, 6 * u), Size(u, u))

                if (state >= 1) {
                    drawRect(HeartRed, Offset(u, u), Size(2 * u, 3 * u))
                    drawRect(HeartRed, Offset(2 * u, 4 * u), Size(u, u))
                    drawRect(HeartHighlight, Offset(u, u), Size(u, u))
                }
                if (state == 2) {
                    drawRect(HeartRed, Offset(3 * u, 2 * u), Size(u, 3 * u))
                    drawRect(HeartRed, Offset(4 * u, u), Size(2 * u, 3 * u))
                    drawRect(HeartDark, Offset(5 * u, 3 * u), Size(u, u))
                }
            }
        }
    }
}

@Composable
fun PixelHungerRow(hunger: Int, maxIcons: Int = 10, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (i in 0 until maxIcons) {
            val state = (hunger - i * 2).coerceIn(0, 2)
            Canvas(modifier = Modifier.size(11.dp)) {
                val u = size.width / 6f
                drawRect(Color.Black, Offset(0f, 3 * u), Size(3 * u, 3 * u))
                drawRect(Color.Black, Offset(u, u), Size(4 * u, 4 * u))
                if (state >= 1) {
                    drawRect(HungerOrange, Offset(u, 2 * u), Size(3 * u, 2 * u))
                    drawRect(HungerDark, Offset(u, 4 * u), Size(2 * u, u))
                }
                if (state == 2) {
                    drawRect(HungerBone, Offset(4 * u, u), Size(u, u))
                    drawRect(HungerBone, Offset(4 * u, 2 * u), Size(u, u))
                }
            }
        }
    }
}

@Composable
fun PixelBubblesRow(oxygen: Int, maxBubbles: Int = 10, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (i in 0 until maxBubbles) {
            val full = i < oxygen
            Canvas(modifier = Modifier.size(10.dp)) {
                val u = size.width / 5f
                if (full) {
                    drawRect(Color(0xFF1565C0), Offset(u, 0f), Size(3 * u, 5 * u))
                    drawRect(Color(0xFF1565C0), Offset(0f, u), Size(5 * u, 3 * u))
                    drawRect(Color(0xFF81D4FA), Offset(u, u), Size(3 * u, 3 * u))
                    drawRect(Color.White, Offset(u, u), Size(u, u))
                } else {
                    drawRect(Color(0xFF37474F), Offset(u, u), Size(3 * u, 3 * u))
                }
            }
        }
    }
}
