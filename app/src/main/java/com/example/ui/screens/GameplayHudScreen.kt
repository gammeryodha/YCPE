package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Hardware
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.BlockType
import com.example.data.GameMode
import com.example.data.GameSettings
import com.example.data.HotbarSlot
import com.example.data.SavedWorld
import com.example.engine.BlockParticle
import com.example.engine.PlayerKinematics
import com.example.engine.SoundManager
import com.example.engine.VoxelPhysics
import com.example.engine.VoxelRenderer
import com.example.engine.VoxelWorld
import com.example.ui.components.PixelHeartsRow
import com.example.ui.components.PixelHungerRow
import com.example.ui.components.PixelToolIcon
import com.example.ui.components.VoxelBlockIcon
import com.example.ui.components.YcpeBeveledButton
import com.example.ui.components.YcpeButtonVariant
import com.example.ui.components.YcpePanel
import com.example.ui.theme.HotbarBg
import com.example.ui.theme.HotbarBorderActive
import com.example.ui.theme.HotbarBorderInactive
import com.example.ui.theme.HotbarSlotBg
import com.example.ui.theme.PixelDisplayFamily
import com.example.ui.theme.YcpeGreen
import com.example.ui.theme.YcpeGreenHighlight
import com.example.ui.theme.YcpePanelBg
import com.example.ui.theme.YcpeRed
import com.example.ui.theme.YcpeTextPrimary
import com.example.ui.theme.YcpeTextSecondary
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/**
 * Screen 7: Full Interactive 3D Voxel Gameplay HUD matching the YCPE Figma design.
 */
@Composable
fun GameplayHudScreen(
    world: SavedWorld,
    voxelWorld: VoxelWorld,
    settings: GameSettings,
    hotbar: List<HotbarSlot>,
    selectedSlotIndex: Int,
    onSelectSlot: (Int) -> Unit,
    onOpenInventory: () -> Unit,
    onOpenCommands: () -> Unit,
    onPause: (PlayerKinematics) -> Unit,
    isPaused: Boolean,
    soundManager: SoundManager,
    statusMessage: String?,
    externalKinematics: PlayerKinematics,
    teleportNonce: Int,
    onSyncKinematics: (PlayerKinematics) -> Unit,
    onFallDamage: (Int) -> Unit,
    onRespawn: () -> Unit,
    onExitToMenu: () -> Unit
) {
    var kinematics by remember(world.id, teleportNonce) {
        mutableStateOf(externalKinematics)
    }
    val isDead = world.gameMode == GameMode.SURVIVAL && world.health <= 0

    BackHandler(enabled = !isPaused && !isDead) { onPause(kinematics) }

    // Input flags held continuously while pressed
    var moveForward by remember { mutableStateOf(false) }
    var moveBack by remember { mutableStateOf(false) }
    var moveLeft by remember { mutableStateOf(false) }
    var moveRight by remember { mutableStateOf(false) }
    var jumpHeld by remember { mutableStateOf(false) }
    var descendHeld by remember { mutableStateOf(false) }

    // Visual animation state
    var cloudTime by remember { mutableFloatStateOf(0f) }
    var walkBob by remember { mutableFloatStateOf(0f) }
    var swingProgress by remember { mutableFloatStateOf(0f) }
    var hurtFlash by remember { mutableFloatStateOf(0f) }
    var frameTick by remember { mutableIntStateOf(0) }
    val particles = remember { mutableStateListOf<BlockParticle>() }

    // Keep reference to live kinematics for pause/save sync
    LaunchedEffect(kinematics) {
        onSyncKinematics(kinematics)
    }

    // Real-time game loop driven by vsync frames
    LaunchedEffect(isPaused, voxelWorld, world.gameMode, settings.autoJump) {
        if (isPaused) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) 0.016f else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = nanos
                cloudTime += dt

                val fwd = (if (moveForward) 1f else 0f) - (if (moveBack) 1f else 0f)
                val strafe = (if (moveRight) 1f else 0f) - (if (moveLeft) 1f else 0f)
                if (fwd != 0f || strafe != 0f) {
                    walkBob += dt * 4.5f
                }
                if (swingProgress > 0f) {
                    swingProgress = (swingProgress + dt * 5.2f).let { if (it >= 1f) 0f else it }
                }

                // Update particles
                if (particles.isNotEmpty()) {
                    val iter = particles.listIterator()
                    while (iter.hasNext()) {
                        val p = iter.next()
                        val nextLife = p.life - dt * 2.2f
                        if (nextLife <= 0f) {
                            iter.remove()
                        } else {
                            iter.set(
                                p.copy(
                                    x = p.x + p.vx * dt,
                                    y = p.y + p.vy * dt,
                                    z = p.z + p.vz * dt,
                                    vy = p.vy - 9.8f * dt,
                                    life = nextLife
                                )
                            )
                        }
                    }
                }

                if (hurtFlash > 0f) {
                    hurtFlash = (hurtFlash - dt * 2.6f).coerceAtLeast(0f)
                }

                if (!isDead) {
                    val stepped = VoxelPhysics.stepPlayer(
                        world = voxelWorld,
                        state = kinematics,
                        forwardInput = fwd,
                        strafeInput = strafe,
                        jumpPressed = jumpHeld,
                        descendPressed = descendHeld,
                        isCreative = world.gameMode == GameMode.CREATIVE,
                        autoJump = settings.autoJump,
                        dt = dt
                    )
                    if (stepped.lastFallDamage > 0) {
                        hurtFlash = 0.65f
                        onFallDamage(stepped.lastFallDamage)
                        kinematics = stepped.copy(lastFallDamage = 0)
                    } else {
                        kinematics = stepped
                    }
                }
                frameTick++
            }
        }
    }

    val eyeX = kinematics.x
    val eyeY = kinematics.y + VoxelPhysics.EYE_HEIGHT
    val eyeZ = kinematics.z
    val targetedHit = remember(frameTick, voxelWorld.version, eyeX, eyeY, eyeZ, kinematics.yaw, kinematics.pitch) {
        VoxelPhysics.raycast(voxelWorld, eyeX, eyeY, eyeZ, kinematics.yaw, kinematics.pitch, maxDistance = 6.5f)
    }

    val spawnParticles: (Int, Int, Int, BlockType) -> Unit = { bx, by, bz, block ->
        val rng = Random(bx * 73 + by * 31 + bz * 17 + frameTick)
        repeat(8) {
            particles.add(
                BlockParticle(
                    x = bx + 0.2f + rng.nextFloat() * 0.6f,
                    y = by + 0.2f + rng.nextFloat() * 0.6f,
                    z = bz + 0.2f + rng.nextFloat() * 0.6f,
                    vx = (rng.nextFloat() - 0.5f) * 3.0f,
                    vy = 1.6f + rng.nextFloat() * 2.8f,
                    vz = (rng.nextFloat() - 0.5f) * 3.0f,
                    color = if (it % 2 == 0) block.topColor else block.sideColor,
                    life = 1f,
                    size = 0.08f + rng.nextFloat() * 0.06f
                )
            )
        }
    }

    val breakTargetedBlock: () -> Unit = {
        swingProgress = 0.02f
        val hit = targetedHit
        if (hit != null) {
            val targetBlock = voxelWorld.getBlock(hit.blockX, hit.blockY, hit.blockZ)
            if (targetBlock != BlockType.BEDROCK && targetBlock != BlockType.AIR) {
                if (voxelWorld.setBlock(hit.blockX, hit.blockY, hit.blockZ, BlockType.AIR)) {
                    spawnParticles(hit.blockX, hit.blockY, hit.blockZ, targetBlock)
                    soundManager.playBreakBlock()
                }
            }
        }
    }

    val placeSelectedBlock: () -> Unit = {
        swingProgress = 0.02f
        val activeSlot = hotbar.getOrNull(selectedSlotIndex)
        val hit = targetedHit
        if (activeSlot is HotbarSlot.Block && activeSlot.blockType.placeable && hit != null) {
            val ax = hit.adjacentX
            val ay = hit.adjacentY
            val az = hit.adjacentZ
            // Prevent trapping the player inside the newly placed block
            val overlapsPlayer = ax == floor(kinematics.x.toDouble()).toInt() &&
                az == floor(kinematics.z.toDouble()).toInt() &&
                (ay == floor(kinematics.y.toDouble()).toInt() || ay == floor((kinematics.y + 1f).toDouble()).toInt())
            if (!overlapsPlayer && voxelWorld.getBlock(ax, ay, az) == BlockType.AIR) {
                if (voxelWorld.setBlock(ax, ay, az, activeSlot.blockType)) {
                    spawnParticles(ax, ay, az, activeSlot.blockType)
                    soundManager.playPlaceBlock()
                }
            }
        }
    }

    val activeHotbarSlot = hotbar.getOrNull(selectedSlotIndex) ?: HotbarSlot.Block(BlockType.GRASS)

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Live 3D Voxel Viewport + Drag-to-Look gesture
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isPaused, settings.touchSensitivity) {
                    if (isPaused) return@pointerInput
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val sens = 0.0058f * settings.touchSensitivity
                        val nextYaw = VoxelRenderer.normalizeYaw(kinematics.yaw - dragAmount.x * sens)
                        val nextPitch = (kinematics.pitch - dragAmount.y * sens).coerceIn(-1.55f, 1.55f)
                        kinematics = kinematics.copy(yaw = nextYaw, pitch = nextPitch)
                    }
                }
        ) {
            // Touch frameTick to ensure reactive redraw every animation frame
            val _tick = frameTick
            VoxelRenderer.render(
                drawScope = this,
                world = voxelWorld,
                camX = eyeX,
                camY = eyeY,
                camZ = eyeZ,
                yaw = kinematics.yaw,
                pitch = kinematics.pitch,
                isDay = world.isDay,
                renderDistance = settings.renderDistance,
                targetedHit = targetedHit,
                particles = particles,
                heldSlot = activeHotbarSlot,
                swingProgress = swingProgress,
                walkBob = walkBob,
                cloudTime = cloudTime + _tick * 0f
            )
        }

        // 2. Crisp Center Crosshair
        Canvas(
            modifier = Modifier
                .align(Alignment.Center)
                .size(22.dp)
        ) {
            val c = center
            drawLine(Color.Black.copy(alpha = 0.65f), Offset(c.x - 9f, c.y), Offset(c.x + 9f, c.y), strokeWidth = 4.2f)
            drawLine(Color.Black.copy(alpha = 0.65f), Offset(c.x, c.y - 9f), Offset(c.x, c.y + 9f), strokeWidth = 4.2f)
            drawLine(Color.White.copy(alpha = 0.95f), Offset(c.x - 8f, c.y), Offset(c.x + 8f, c.y), strokeWidth = 2.2f)
            drawLine(Color.White.copy(alpha = 0.95f), Offset(c.x, c.y - 8f), Offset(c.x, c.y + 8f), strokeWidth = 2.2f)
        }

        // 3. Safe-area HUD Overlay (exact Figma layout!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // TOP-LEFT: Coordinates & Health/Hunger
            Column(
                modifier = Modifier.align(Alignment.TopStart),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (settings.showCoordinates) {
                    val px = floor(kinematics.x.toDouble()).toInt()
                    val py = floor(kinematics.y.toDouble()).toInt()
                    val pz = floor(kinematics.z.toDouble()).toInt()
                    val dir = VoxelRenderer.facingLabel(kinematics.yaw)
                    Text(
                        text = "POS: $px, $py, $pz ($dir) · Day ${world.dayCount}",
                        color = YcpeTextPrimary,
                        fontFamily = PixelDisplayFamily,
                        fontSize = 9.5.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                if (world.gameMode == GameMode.SURVIVAL) {
                    PixelHeartsRow(health = world.health)
                    PixelHungerRow(hunger = world.hunger)
                } else {
                    Text(
                        text = "CREATIVE · FLY",
                        color = YcpeGreenHighlight,
                        fontFamily = PixelDisplayFamily,
                        fontSize = 9.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                // Status toast (e.g., command result)
                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        text = statusMessage,
                        color = YcpeGreenHighlight,
                        fontFamily = PixelDisplayFamily,
                        fontSize = 9.5.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(YcpePanelBg.copy(alpha = 0.85f))
                            .border(1.dp, YcpeGreen, RoundedCornerShape(3.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // TOP-CENTER: Chat/Commands + Pause buttons (exact Figma icons!)
            Row(
                modifier = Modifier.align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HudTopSquareButton(
                    icon = Icons.AutoMirrored.Filled.Chat,
                    contentDescription = stringResource(R.string.cd_chat),
                    onClick = onOpenCommands,
                    tag = "hud_chat_button"
                )
                HudTopSquareButton(
                    icon = Icons.Filled.Pause,
                    contentDescription = stringResource(R.string.cd_pause),
                    onClick = { onPause(kinematics) },
                    tag = "hud_pause_button"
                )
            }

            // TOP-RIGHT: Live Top-Down Mini-Map
            LiveMiniMap(
                voxelWorld = voxelWorld,
                playerX = kinematics.x,
                playerZ = kinematics.z,
                playerYaw = kinematics.yaw,
                modifier = Modifier.align(Alignment.TopEnd)
            )

            // BOTTOM-LEFT: D-Pad Directional Controls
            Column(
                modifier = Modifier.align(Alignment.BottomStart),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                HoldablePadButton(
                    icon = Icons.Filled.KeyboardArrowUp,
                    contentDescription = stringResource(R.string.cd_move_forward),
                    onPressChange = { moveForward = it },
                    tag = "dpad_up"
                )
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    HoldablePadButton(
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.cd_move_left),
                        onPressChange = { moveLeft = it },
                        tag = "dpad_left"
                    )
                    HoldablePadButton(
                        icon = Icons.Filled.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.cd_move_back),
                        onPressChange = { moveBack = it },
                        tag = "dpad_down"
                    )
                    HoldablePadButton(
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.cd_move_right),
                        onPressChange = { moveRight = it },
                        tag = "dpad_right"
                    )
                }
            }

            // BOTTOM-CENTER: 9-Slot Voxel Hotbar
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .clip(RoundedCornerShape(4.dp))
                    .background(HotbarBg)
                    .border(1.5.dp, HotbarBorderInactive, RoundedCornerShape(4.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                hotbar.forEachIndexed { idx, slot ->
                    val selected = idx == selectedSlotIndex
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (selected) Color.White.copy(alpha = 0.16f) else HotbarSlotBg)
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) HotbarBorderActive else HotbarBorderInactive.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(2.dp)
                            )
                            .clickable {
                                soundManager.playClick()
                                if (slot is HotbarSlot.InventoryMore) {
                                    onOpenInventory()
                                } else {
                                    onSelectSlot(idx)
                                }
                            }
                            .testTag("hotbar_slot_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        when (slot) {
                            is HotbarSlot.Block -> {
                                VoxelBlockIcon(block = slot.blockType, iconSize = 28.dp)
                                if (world.gameMode == GameMode.SURVIVAL) {
                                    Text(
                                        text = slot.count.toString(),
                                        color = Color.White,
                                        fontFamily = PixelDisplayFamily,
                                        fontSize = 8.sp,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(end = 3.dp, bottom = 1.dp)
                                    )
                                }
                            }
                            is HotbarSlot.Tool -> PixelToolIcon(toolType = slot.toolType, iconSize = 26.dp)
                            HotbarSlot.InventoryMore -> Icon(
                                imageVector = Icons.Filled.MoreHoriz,
                                contentDescription = stringResource(R.string.cd_inventory),
                                tint = YcpeTextSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // BOTTOM-RIGHT: Mine, Place & Jump Action Buttons
            Column(
                modifier = Modifier.align(Alignment.BottomEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActionSquareButton(
                        icon = Icons.Filled.Hardware,
                        label = "MINE",
                        contentDescription = stringResource(R.string.cd_break_block),
                        accent = Color(0xFFF37165),
                        onClick = breakTargetedBlock,
                        tag = "hud_mine_button"
                    )
                    ActionSquareButton(
                        icon = Icons.Filled.AddBox,
                        label = "PLACE",
                        contentDescription = stringResource(R.string.cd_place_block),
                        accent = YcpeGreenHighlight,
                        onClick = placeSelectedBlock,
                        tag = "hud_place_button"
                    )
                }
                if (world.gameMode == GameMode.CREATIVE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HoldablePadButton(
                            icon = Icons.Filled.KeyboardArrowDown,
                            label = "DOWN",
                            contentDescription = "Fly down",
                            onPressChange = { descendHeld = it },
                            widthDp = 76,
                            tag = "hud_fly_down_button"
                        )
                        HoldablePadButton(
                            icon = Icons.Filled.KeyboardArrowUp,
                            label = "UP",
                            contentDescription = stringResource(R.string.cd_jump),
                            onPressChange = { jumpHeld = it },
                            widthDp = 76,
                            tag = "hud_jump_button"
                        )
                    }
                } else {
                    HoldablePadButton(
                        icon = Icons.Filled.KeyboardArrowUp,
                        label = "JUMP",
                        contentDescription = stringResource(R.string.cd_jump),
                        onPressChange = { jumpHeld = it },
                        widthDp = 102,
                        tag = "hud_jump_button"
                    )
                }
            }
        }

        // Red hurt vignette flash on fall damage
        if (hurtFlash > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(YcpeRed.copy(alpha = (hurtFlash * 0.55f).coerceIn(0f, 0.45f)))
            )
        }

        // YOU DIED! Respawn Overlay
        if (isDead) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xBB3B0909)),
                contentAlignment = Alignment.Center
            ) {
                YcpePanel(modifier = Modifier.width(300.dp)) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "YOU DIED!",
                            color = YcpeRed,
                            fontFamily = PixelDisplayFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp
                        )
                        Text(
                            text = "Fell from a high place.",
                            color = YcpeTextSecondary,
                            fontFamily = PixelDisplayFamily,
                            fontSize = 10.sp
                        )
                        YcpeBeveledButton(
                            text = "RESPAWN",
                            onClick = onRespawn,
                            variant = YcpeButtonVariant.PRIMARY_GREEN,
                            fontSize = 13.sp,
                            height = 48.dp,
                            modifier = Modifier.width(220.dp),
                            tag = "death_respawn_button"
                        )
                        YcpeBeveledButton(
                            text = "SAVE & EXIT",
                            onClick = onExitToMenu,
                            variant = YcpeButtonVariant.SECONDARY_SLATE,
                            fontSize = 11.sp,
                            height = 48.dp,
                            modifier = Modifier.width(220.dp),
                            tag = "death_exit_button"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HudTopSquareButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tag: String
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(YcpePanelBg.copy(alpha = 0.72f))
            .border(1.5.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = YcpeTextPrimary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun HoldablePadButton(
    icon: ImageVector,
    contentDescription: String,
    onPressChange: (Boolean) -> Unit,
    widthDp: Int = 48,
    label: String? = null,
    tag: String
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(width = widthDp.dp, height = 48.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(
                if (pressed) YcpeGreen.copy(alpha = 0.65f)
                else YcpePanelBg.copy(alpha = 0.62f)
            )
            .border(
                width = 1.5.dp,
                color = if (pressed) YcpeGreenHighlight else Color.White.copy(alpha = 0.3f),
                shape = RoundedCornerShape(4.dp)
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressChange(true)
                    try {
                        do {
                            val event = awaitPointerEvent()
                        } while (event.changes.any { it.pressed })
                    } finally {
                        pressed = false
                        onPressChange(false)
                    }
                }
            }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = YcpeTextPrimary,
                modifier = Modifier.size(22.dp)
            )
            if (label != null) {
                Text(
                    text = label,
                    color = YcpeTextPrimary,
                    fontFamily = PixelDisplayFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
private fun ActionSquareButton(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    accent: Color,
    onClick: () -> Unit,
    tag: String
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(YcpePanelBg.copy(alpha = 0.72f))
            .border(1.5.dp, accent.copy(alpha = 0.75f), RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                color = YcpeTextPrimary,
                fontFamily = PixelDisplayFamily,
                fontSize = 7.sp
            )
        }
    }
}

@Composable
private fun LiveMiniMap(
    voxelWorld: VoxelWorld,
    playerX: Float,
    playerZ: Float,
    playerYaw: Float,
    modifier: Modifier = Modifier
) {
    val mapVersion = voxelWorld.version
    Box(
        modifier = modifier
            .size(74.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xCC12171A))
            .border(1.5.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
            .padding(3.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val _v = mapVersion
            val radius = 7
            val cells = radius * 2 + 1
            val cellSize = size.width / cells
            val centerBx = floor(playerX.toDouble()).toInt()
            val centerBz = floor(playerZ.toDouble()).toInt()

            for (dx in -radius..radius) {
                for (dz in -radius..radius) {
                    val wx = centerBx + dx
                    val wz = centerBz + dz
                    val topBlock = if (voxelWorld.inBounds(wx, 0, wz)) {
                        var found = BlockType.AIR
                        for (y in 15 downTo 0) {
                            val b = voxelWorld.getBlock(wx, y, wz)
                            if (b != BlockType.AIR) {
                                found = b
                                break
                            }
                        }
                        found
                    } else BlockType.AIR
                    val c = if (topBlock == BlockType.AIR) Color(0xFF1F3859) else topBlock.topColor
                    drawRect(
                        color = c,
                        topLeft = Offset((dx + radius) * cellSize, (dz + radius) * cellSize),
                        size = Size(cellSize + 0.5f, cellSize + 0.5f)
                    )
                }
            }

            // Player directional chevron
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val fx = -sin(playerYaw)
            val fz = -cos(playerYaw)
            val rx = cos(playerYaw)
            val rz = -sin(playerYaw)
            val arrow = Path().apply {
                moveTo(cx + fx * 6f, cy + fz * 6f)
                lineTo(cx - fx * 4f + rx * 4f, cy - fz * 4f + rz * 4f)
                lineTo(cx - fx * 4f - rx * 4f, cy - fz * 4f - rz * 4f)
                close()
            }
            drawPath(arrow, color = Color.White)
            val _ignore = _v
        }
    }
}
