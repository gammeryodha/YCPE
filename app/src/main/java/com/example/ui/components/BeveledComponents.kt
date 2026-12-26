package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.DirtTileA
import com.example.ui.theme.DirtTileB
import com.example.ui.theme.DirtTileC
import com.example.ui.theme.DirtTileSpeck
import com.example.ui.theme.PixelDisplayFamily
import com.example.ui.theme.SkyHorizon
import com.example.ui.theme.SkyMid
import com.example.ui.theme.SkyTop
import com.example.ui.theme.SunGlow
import com.example.ui.theme.SunYellow
import com.example.ui.theme.YcpeBorder
import com.example.ui.theme.YcpeBorderDark
import com.example.ui.theme.YcpeGreen
import com.example.ui.theme.YcpeGreenHighlight
import com.example.ui.theme.YcpeGreenShadow
import com.example.ui.theme.YcpeInputBg
import com.example.ui.theme.YcpePanelBg
import com.example.ui.theme.YcpeRed
import com.example.ui.theme.YcpeRedHighlight
import com.example.ui.theme.YcpeRedShadow
import com.example.ui.theme.YcpeSlate
import com.example.ui.theme.YcpeSlateHighlight
import com.example.ui.theme.YcpeSlateShadow
import com.example.ui.theme.YcpeTextMuted
import com.example.ui.theme.YcpeTextPrimary
import kotlin.math.sin

enum class YcpeButtonVariant {
    PRIMARY_GREEN,
    SECONDARY_SLATE,
    DANGER_RED
}

/**
 * 3D-beveled voxel-styled button matching the YCPE Figma Design System.
 */
@Composable
fun YcpeBeveledButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: YcpeButtonVariant = YcpeButtonVariant.PRIMARY_GREEN,
    fontSize: TextUnit = 14.sp,
    height: Dp = 48.dp,
    enabled: Boolean = true,
    tag: String? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val (body, topBevel, bottomBevel) = when (variant) {
        YcpeButtonVariant.PRIMARY_GREEN -> Triple(YcpeGreen, YcpeGreenHighlight, YcpeGreenShadow)
        YcpeButtonVariant.SECONDARY_SLATE -> Triple(YcpeSlate, YcpeSlateHighlight, YcpeSlateShadow)
        YcpeButtonVariant.DANGER_RED -> Triple(YcpeRed, YcpeRedHighlight, YcpeRedShadow)
    }

    val appliedModifier = if (tag != null) modifier.testTag(tag) else modifier

    Box(
        modifier = appliedModifier
            .heightIn(min = 48.dp)
            .height(height)
            .clip(RoundedCornerShape(3.dp))
            .background(YcpeBorderDark)
            .padding(2.dp)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = Color.White.copy(alpha = 0.3f)),
                onClick = onClick
            )
            .drawBehind {
                val alpha = if (enabled) 1f else 0.5f
                drawRect(color = body.copy(alpha = alpha))
                val bevelH = if (pressed) 2.dp.toPx() else 3.dp.toPx()
                val shadowH = if (pressed) 2.dp.toPx() else 4.dp.toPx()
                // Top & left bright bevel
                drawRect(
                    color = (if (pressed) bottomBevel else topBevel).copy(alpha = alpha),
                    topLeft = Offset.Zero,
                    size = Size(size.width, bevelH)
                )
                drawRect(
                    color = topBevel.copy(alpha = alpha * 0.55f),
                    topLeft = Offset.Zero,
                    size = Size(2.dp.toPx(), size.height - shadowH)
                )
                // Bottom & right dark bevel
                drawRect(
                    color = bottomBevel.copy(alpha = alpha),
                    topLeft = Offset(0f, size.height - shadowH),
                    size = Size(size.width, shadowH)
                )
                drawRect(
                    color = bottomBevel.copy(alpha = alpha * 0.7f),
                    topLeft = Offset(size.width - 2.dp.toPx(), bevelH),
                    size = Size(2.dp.toPx(), size.height - bevelH)
                )
            }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = YcpeTextPrimary.copy(alpha = if (enabled) 1f else 0.6f),
            style = TextStyle(
                fontFamily = PixelDisplayFamily,
                fontWeight = FontWeight.Bold,
                fontSize = fontSize,
                letterSpacing = 1.sp,
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.65f),
                    offset = Offset(2f, 2f),
                    blurRadius = 1f
                )
            ),
            maxLines = 1
        )
    }
}

@Composable
fun YcpePanel(
    modifier: Modifier = Modifier,
    backgroundColor: Color = YcpePanelBg,
    borderColor: Color = YcpeBorder,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(backgroundColor)
            .border(1.5.dp, borderColor, RoundedCornerShape(4.dp))
            .drawBehind {
                // Subtle top inner sheen
                drawLine(
                    color = Color.White.copy(alpha = 0.08f),
                    start = Offset(0f, 1.5f),
                    end = Offset(size.width, 1.5f),
                    strokeWidth = 2f
                )
            },
        content = content
    )
}

/**
 * Segmented voxel toggle pair matching Figma's ENABLED / OFF switches.
 */
@Composable
fun YcpeTogglePair(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onLabel: String = stringResource(R.string.toggle_enabled),
    offLabel: String = stringResource(R.string.toggle_off),
    tagPrefix: String = "toggle"
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .background(YcpeInputBg)
            .border(1.dp, YcpeBorder, RoundedCornerShape(3.dp))
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ToggleSegment(
            label = onLabel,
            active = enabled,
            activeColor = YcpeGreen,
            activeShadow = YcpeGreenShadow,
            onClick = { onToggle(true) },
            modifier = Modifier.testTag("${tagPrefix}_on")
        )
        ToggleSegment(
            label = offLabel,
            active = !enabled,
            activeColor = YcpeSlate,
            activeShadow = YcpeSlateShadow,
            onClick = { onToggle(false) },
            modifier = Modifier.testTag("${tagPrefix}_off")
        )
    }
}

@Composable
private fun ToggleSegment(
    label: String,
    active: Boolean,
    activeColor: Color,
    activeShadow: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(if (active) activeColor else Color.Transparent)
            .clickable(onClick = onClick)
            .drawBehind {
                if (active) {
                    drawRect(
                        color = activeShadow,
                        topLeft = Offset(0f, size.height - 2.dp.toPx()),
                        size = Size(size.width, 2.dp.toPx())
                    )
                }
            }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (active) YcpeTextPrimary else YcpeTextMuted,
            fontFamily = PixelDisplayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            maxLines = 1
        )
    }
}

/**
 * Multi-option segmented selector for Game Mode / Difficulty matching Create New World screen.
 */
@Composable
fun YcpeSegmentedSelector(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "segment"
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (selected) YcpeGreen.copy(alpha = 0.22f) else YcpeInputBg)
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) YcpeGreen else YcpeBorder,
                        shape = RoundedCornerShape(3.dp)
                    )
                    .clickable { onSelected(idx) }
                    .testTag("${tagPrefix}_$idx")
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (selected) YcpeGreenHighlight else YcpeTextMuted,
                    fontFamily = PixelDisplayFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Glowing YCPE voxel cube badge using the custom generated emerald-grass block icon.
 */
@Composable
fun YcpeCubeBadge(
    size: Dp,
    modifier: Modifier = Modifier,
    showBorder: Boolean = true
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.2f))
            .background(Color(0xFF172319))
            .then(
                if (showBorder) Modifier.border(1.5.dp, YcpeGreen.copy(alpha = 0.45f), RoundedCornerShape(size * 0.2f))
                else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ycpe_app_icon_fg_1798297134596),
            contentDescription = stringResource(R.string.cd_ycpe_logo),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Chunky pixelated YCPE wordmark with deep 3D block shadow.
 */
@Composable
fun YcpeLogo(
    fontSize: TextUnit = 52.sp,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        // Hard bottom extrusion shadow
        Text(
            text = "YCPE",
            style = TextStyle(
                fontFamily = PixelDisplayFamily,
                fontWeight = FontWeight.Bold,
                fontSize = fontSize,
                letterSpacing = 4.sp,
                color = Color(0xFF141914)
            ),
            modifier = Modifier.padding(top = 6.dp, start = 4.dp)
        )
        Text(
            text = "YCPE",
            style = TextStyle(
                fontFamily = PixelDisplayFamily,
                fontWeight = FontWeight.Bold,
                fontSize = fontSize,
                letterSpacing = 4.sp,
                color = Color(0xFFEFF5EF),
                shadow = Shadow(
                    color = Color(0xFF2B352C),
                    offset = Offset(2f, 3f),
                    blurRadius = 2f
                )
            )
        )
    }
}

/**
 * Chunky green progress bar (smooth or segmented 10-block style matching Figma screens).
 */
@Composable
fun YcpeProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    segmented: Boolean = false,
    segments: Int = 10,
    height: Dp = 18.dp
) {
    val clamped = progress.coerceIn(0f, 1f)
    if (segmented) {
        Row(
            modifier = modifier
                .height(height)
                .clip(RoundedCornerShape(2.dp))
                .background(YcpeBorderDark)
                .border(1.5.dp, YcpeBorder, RoundedCornerShape(2.dp))
                .padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val filledCount = (clamped * segments).toInt()
            for (i in 0 until segments) {
                val active = i < filledCount
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(if (active) YcpeGreen else Color(0xFF1A1E22))
                        .drawBehind {
                            if (active) {
                                drawRect(
                                    color = YcpeGreenHighlight,
                                    size = Size(size.width, 3.dp.toPx())
                                )
                                drawRect(
                                    color = YcpeGreenShadow,
                                    topLeft = Offset(0f, size.height - 3.dp.toPx()),
                                    size = Size(size.width, 3.dp.toPx())
                                )
                            }
                        }
                )
            }
        }
    } else {
        Box(
            modifier = modifier
                .height(height)
                .clip(RoundedCornerShape(2.dp))
                .background(YcpeBorderDark)
                .border(1.5.dp, YcpeBorder, RoundedCornerShape(2.dp))
                .padding(2.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .background(YcpeGreen)
                    .drawBehind {
                        drawRect(
                            color = YcpeGreenHighlight,
                            size = Size(size.width, 3.dp.toPx())
                        )
                        drawRect(
                            color = YcpeGreenShadow,
                            topLeft = Offset(0f, size.height - 3.dp.toPx()),
                            size = Size(size.width, 3.dp.toPx())
                        )
                    }
            )
        }
    }
}

/**
 * Authentic dark dirt/deepslate tiled block background used in Loading & Saving screens.
 */
@Composable
fun DirtBlockBackground(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val tile = 44.dp.toPx()
        val cols = (size.width / tile).toInt() + 2
        val rows = (size.height / tile).toInt() + 2
        for (r in 0..rows) {
            for (c in 0..cols) {
                val h = ((c * 73856093) xor (r * 19349663)) and 0xFF
                val base = when {
                    h % 3 == 0 -> DirtTileA
                    h % 3 == 1 -> DirtTileB
                    else -> DirtTileC
                }
                val x = c * tile
                val y = r * tile
                drawRect(color = base, topLeft = Offset(x, y), size = Size(tile + 1f, tile + 1f))
                // Pixel speckles inside tile
                val s = tile * 0.16f
                drawRect(
                    color = DirtTileSpeck.copy(alpha = 0.45f),
                    topLeft = Offset(x + (h % 5) * s, y + ((h / 5) % 4) * s),
                    size = Size(s, s)
                )
                drawRect(
                    color = Color.Black.copy(alpha = 0.25f),
                    topLeft = Offset(x + ((h + 2) % 5) * s, y + ((h / 3) % 5) * s),
                    size = Size(s * 0.9f, s * 0.9f)
                )
                // Tile seam
                drawRect(
                    color = Color.Black.copy(alpha = 0.2f),
                    topLeft = Offset(x, y),
                    size = Size(tile, 1.5f)
                )
                drawRect(
                    color = Color.Black.copy(alpha = 0.16f),
                    topLeft = Offset(x, y),
                    size = Size(1.5f, tile)
                )
            }
        }
        // Soft atmospheric vignette
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f)),
                center = center,
                radius = maxOf(size.width, size.height) * 0.68f
            ),
            size = size
        )
    }
}

/**
 * Animated full-bleed voxel landscape hero background matching Main Menu in Figma.
 */
@Composable
fun VoxelLandscapeBackground(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "sky_drift")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 28000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "cloud_drift"
    )
    val sunPulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sun_pulse"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val unit = (h / 18f).coerceAtLeast(18f)

        // Sky gradient
        drawRect(
            brush = Brush.verticalGradient(listOf(SkyTop, SkyMid, SkyHorizon)),
            size = size
        )

        // Square voxel sun upper-right
        val sunSize = unit * 2.8f
        val sunX = w * 0.82f
        val sunY = h * 0.12f
        drawRect(
            color = SunGlow.copy(alpha = 0.25f),
            topLeft = Offset(sunX - sunSize * (sunPulse - 0.82f), sunY - sunSize * (sunPulse - 0.82f)),
            size = Size(sunSize * (sunPulse + 0.36f), sunSize * (sunPulse + 0.36f))
        )
        drawRect(color = SunYellow, topLeft = Offset(sunX, sunY), size = Size(sunSize, sunSize))
        drawRect(
            color = Color.White.copy(alpha = 0.85f),
            topLeft = Offset(sunX + sunSize * 0.16f, sunY + sunSize * 0.16f),
            size = Size(sunSize * 0.68f, sunSize * 0.68f)
        )

        // Drifting blocky clouds
        val cloudSpecs = listOf(
            Triple(0.08f, 0.14f, 4.8f),
            Triple(0.38f, 0.22f, 3.6f),
            Triple(0.66f, 0.18f, 4.2f),
            Triple(0.92f, 0.28f, 3.4f)
        )
        for ((bx, by, cwUnits) in cloudSpecs) {
            val cw = unit * cwUnits
            val ch = unit * 0.95f
            val x = ((bx * (w + cw * 1.4f) + drift * (w + cw * 1.4f)) % (w + cw * 1.4f)) - cw * 0.7f
            val y = by * h
            drawRect(color = Color(0xFFD5E9FC), topLeft = Offset(x, y + ch * 0.6f), size = Size(cw, ch * 0.45f))
            drawRect(color = Color.White.copy(alpha = 0.92f), topLeft = Offset(x, y), size = Size(cw, ch * 0.7f))
            drawRect(
                color = Color.White.copy(alpha = 0.92f),
                topLeft = Offset(x + cw * 0.22f, y - ch * 0.35f),
                size = Size(cw * 0.52f, ch * 0.4f)
            )
        }

        // Distant soft blue-green voxel hills
        val cols = (w / unit).toInt() + 2
        for (c in 0..cols) {
            val hillH = 5.5f + sin(c * 0.28f) * 1.6f
            val topY = h - hillH * unit
            drawRect(
                color = Color(0xFF4F8E47),
                topLeft = Offset(c * unit, topY),
                size = Size(unit + 1f, h - topY)
            )
            drawRect(
                color = Color(0xFF69B24F),
                topLeft = Offset(c * unit, topY),
                size = Size(unit + 1f, unit * 0.55f)
            )
        }

        // Oak trees sitting on hills
        val treeCols = listOf(0.08f, 0.20f, 0.76f, 0.90f)
        for ((idx, frac) in treeCols.withIndex()) {
            val tx = (frac * w / unit).toInt() * unit
            val baseY = h - unit * (if (idx % 2 == 0) 6.2f else 5.0f)
            // Trunk
            drawRect(
                color = Color(0xFF6C4B2C),
                topLeft = Offset(tx, baseY - unit * 2.8f),
                size = Size(unit * 0.9f, unit * 3.1f)
            )
            drawRect(
                color = Color(0xFF51371E),
                topLeft = Offset(tx + unit * 0.58f, baseY - unit * 2.8f),
                size = Size(unit * 0.32f, unit * 3.1f)
            )
            // Layered blocky canopy
            drawRect(
                color = Color(0xFF2E6F20),
                topLeft = Offset(tx - unit * 1.4f, baseY - unit * 4.4f),
                size = Size(unit * 3.7f, unit * 2.0f)
            )
            drawRect(
                color = Color(0xFF44992E),
                topLeft = Offset(tx - unit * 1.1f, baseY - unit * 5.0f),
                size = Size(unit * 3.1f, unit * 1.7f)
            )
            drawRect(
                color = Color(0xFF5EC23D),
                topLeft = Offset(tx - unit * 0.7f, baseY - unit * 5.5f),
                size = Size(unit * 2.1f, unit * 0.85f)
            )
        }

        // Foreground voxel grass, dirt, and stone strata
        val groundY = h - unit * 3.2f
        for (c in 0..cols) {
            val step = if (c % 7 in 2..4) unit * 0.4f else 0f
            val y = groundY - step
            val x = c * unit
            // Grass top
            drawRect(color = Color(0xFF5AB836), topLeft = Offset(x, y), size = Size(unit + 1f, unit * 0.72f))
            drawRect(color = Color(0xFF72D44A), topLeft = Offset(x, y), size = Size(unit + 1f, unit * 0.25f))
            // Dirt body
            drawRect(color = Color(0xFF7A5234), topLeft = Offset(x, y + unit * 0.7f), size = Size(unit + 1f, unit * 1.6f))
            if ((c * 17) % 3 == 0) {
                drawRect(color = Color(0xFF5E3E25), topLeft = Offset(x + unit * 0.2f, y + unit * 1.1f), size = Size(unit * 0.4f, unit * 0.4f))
            }
            // Deep stone bottom row
            drawRect(color = Color(0xFF4F5459), topLeft = Offset(x, y + unit * 2.3f), size = Size(unit + 1f, h - y))
            // Tiny yellow/red flowers
            if (c % 9 == 4) {
                drawRect(color = Color(0xFF3E8E28), topLeft = Offset(x + unit * 0.45f, y - unit * 0.35f), size = Size(unit * 0.14f, unit * 0.35f))
                drawRect(color = SunYellow, topLeft = Offset(x + unit * 0.32f, y - unit * 0.55f), size = Size(unit * 0.4f, unit * 0.3f))
            } else if (c % 11 == 2) {
                drawRect(color = Color(0xFF3E8E28), topLeft = Offset(x + unit * 0.45f, y - unit * 0.3f), size = Size(unit * 0.14f, unit * 0.3f))
                drawRect(color = Color(0xFFE94E43), topLeft = Offset(x + unit * 0.34f, y - unit * 0.5f), size = Size(unit * 0.35f, unit * 0.28f))
            }
        }
    }
}
