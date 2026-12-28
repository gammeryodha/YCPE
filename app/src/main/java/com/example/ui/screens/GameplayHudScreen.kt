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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Hardware
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Security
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
import androidx.compose.ui.draw.alpha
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
import com.example.SummonRequest
import com.example.data.BlockType
import com.example.data.FoodType
import com.example.data.GameMode
import com.example.data.GameSettings
import com.example.data.HotbarSlot
import com.example.data.SavedWorld
import com.example.data.ToolType
import com.example.engine.BlockParticle
import com.example.engine.DroppedItem
import com.example.engine.LootDropTable
import com.example.engine.MobEngine
import com.example.engine.MobEntity
import com.example.engine.MobKind
import com.example.engine.MobProjectile
import com.example.engine.PlayerKinematics
import com.example.engine.RedstoneCircuit
import com.example.engine.SoundManager
import com.example.engine.VoxelPhysics
import com.example.engine.VoxelRenderer
import com.example.engine.VoxelWorld
import com.example.engine.WORLD_MAX_X
import com.example.engine.WORLD_MAX_Z
import com.example.engine.WORLD_MIN_X
import com.example.engine.WORLD_MIN_Z
import com.example.ui.components.PixelBubblesRow
import com.example.ui.components.PixelFoodIcon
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
import com.example.ui.theme.HungerOrange
import com.example.ui.theme.PixelDisplayFamily
import com.example.ui.theme.SkyMid
import com.example.ui.theme.YcpeGreen
import com.example.ui.theme.YcpeGreenDark
import com.example.ui.theme.YcpeGreenHighlight
import com.example.ui.theme.YcpePanelBg
import com.example.ui.theme.YcpeRed
import com.example.ui.theme.YcpeRedHighlight
import com.example.ui.theme.YcpeSplashYellow
import com.example.ui.theme.YcpeTextPrimary
import com.example.ui.theme.YcpeTextSecondary
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Full Interactive 3D Voxel Gameplay HUD with AO lighting, water swimming & oxygen bubbles,
 * lava hazards, sprint, articulated Minecraft mobs, Bow & Sword combat, Crafting & Bed use,
 * TNT explosions, rain weather, hunger/XP, and mini-map radar.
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
    onOpenCrafting: () -> Unit,
    onOpenCommands: () -> Unit,
    onPause: (PlayerKinematics) -> Unit,
    isPaused: Boolean,
    isRaining: Boolean,
    soundManager: SoundManager,
    statusMessage: String?,
    deathReason: String,
    summonRequest: SummonRequest?,
    onConsumeSummon: () -> Unit,
    externalKinematics: PlayerKinematics,
    teleportNonce: Int,
    onSyncKinematics: (PlayerKinematics) -> Unit,
    onTakeDamage: (Int, String) -> Unit,
    onCollectDroppedBlock: (BlockType, Int, BlockType?) -> Int,
    onCollectDroppedFood: (FoodType, Int) -> Int,
    onPlaceBlockSuccess: () -> Unit,
    onEatFood: () -> Unit,
    onSleepInBed: () -> Unit,
    onMobKilled: (MobKind) -> Unit,
    onHungerTick: () -> Unit,
    onCycleDayNight: (Boolean) -> Unit,
    onRespawn: () -> Unit,
    onExitToMenu: () -> Unit
) {
    var kinematics by remember(world.id, teleportNonce) {
        mutableStateOf(externalKinematics)
    }
    val isDead = world.gameMode == GameMode.SURVIVAL && world.health <= 0

    BackHandler(enabled = !isPaused && !isDead) { onPause(kinematics) }

    var moveForward by remember { mutableStateOf(false) }
    var moveBack by remember { mutableStateOf(false) }
    var moveLeft by remember { mutableStateOf(false) }
    var moveRight by remember { mutableStateOf(false) }
    var jumpHeld by remember { mutableStateOf(false) }
    var descendHeld by remember { mutableStateOf(false) }
    var sprintActive by remember { mutableStateOf(false) }

    var cloudTime by remember { mutableFloatStateOf(0f) }
    var walkBob by remember { mutableFloatStateOf(0f) }
    var swingProgress by remember { mutableFloatStateOf(0f) }
    var hurtFlash by remember { mutableFloatStateOf(0f) }
    var knockbackVx by remember { mutableFloatStateOf(0f) }
    var knockbackVz by remember { mutableFloatStateOf(0f) }
    var hungerAccumulator by remember { mutableFloatStateOf(0f) }
    var dayCycleTimer by remember { mutableFloatStateOf(0f) }
    var oxygen by remember(world.id, teleportNonce) { mutableIntStateOf(10) }
    var oxygenTimer by remember { mutableFloatStateOf(0f) }
    var lavaTimer by remember { mutableFloatStateOf(0f) }
    var frameTick by remember { mutableIntStateOf(0) }
    val particles = remember { mutableStateListOf<BlockParticle>() }
    val droppedItems = remember(world.id) { mutableStateListOf<DroppedItem>() }
    var nextDropId by remember(world.id) { mutableIntStateOf(1) }

    val mobs = remember(world.id) {
        mutableStateListOf<MobEntity>().apply {
            addAll(MobEngine.spawnInitialMobs(voxelWorld, world.difficulty))
        }
    }
    val projectiles = remember(world.id) { mutableStateListOf<MobProjectile>() }
    val redstoneCircuit = remember(world.id, voxelWorld) {
        RedstoneCircuit().apply { recompute(voxelWorld) }
    }

    LaunchedEffect(summonRequest?.nonce) {
        val req = summonRequest ?: return@LaunchedEffect
        val fx = -sin(kinematics.yaw)
        val fz = -cos(kinematics.yaw)
        val sx = (kinematics.x + fx * 2.6f).coerceIn(-12f, 11f)
        val sz = (kinematics.z + fz * 2.6f).coerceIn(-12f, 11f)
        val sy = voxelWorld.findSurfaceY(floor(sx.toDouble()).toInt(), floor(sz.toDouble()).toInt()) + 1.05f
        mobs.add(MobEngine.createMob(req.kind, sx, sy, sz))
        repeat(6) { idx ->
            particles.add(
                BlockParticle(
                    x = sx + (idx % 3 - 1) * 0.25f,
                    y = sy + 0.7f,
                    z = sz + ((idx / 3) - 0.5f) * 0.25f,
                    vx = (idx % 3 - 1) * 1.2f,
                    vy = 1.8f,
                    vz = ((idx / 3) - 0.5f) * 1.2f,
                    color = Color.White,
                    life = 0.8f,
                    size = 0.10f
                )
            )
        }
        onConsumeSummon()
    }

    LaunchedEffect(kinematics) {
        onSyncKinematics(kinematics)
    }

    val spawnParticles: (Int, Int, Int, BlockType, Int) -> Unit = { bx, by, bz, block, count ->
        val rng = Random(bx * 73 + by * 31 + bz * 17 + frameTick)
        repeat(count) {
            particles.add(
                BlockParticle(
                    x = bx + 0.2f + rng.nextFloat() * 0.6f,
                    y = by + 0.2f + rng.nextFloat() * 0.6f,
                    z = bz + 0.2f + rng.nextFloat() * 0.6f,
                    vx = (rng.nextFloat() - 0.5f) * 3.5f,
                    vy = 1.8f + rng.nextFloat() * 3.2f,
                    vz = (rng.nextFloat() - 0.5f) * 3.5f,
                    color = if (it % 2 == 0) block.topColor else block.sideColor,
                    life = 1f,
                    size = 0.08f + rng.nextFloat() * 0.07f
                )
            )
        }
    }

    val spawnLootForBlock: (Int, Int, Int, BlockType, Float) -> Unit = { bx, by, bz, block, upwardBoost ->
        val rng = Random(bx * 197 + by * 41 + bz * 67 + frameTick + nextDropId)
        val entries = LootDropTable.dropsForBlock(block, rng)
        val cxB = bx + 0.5f
        val cyB = by + 0.42f
        val czB = bz + 0.5f
        // Gently bias toss slightly toward the player so loot springs naturally out of mined faces
        val toPx = kinematics.x - cxB
        val toPz = kinematics.z - czB
        val toPLen = sqrt(toPx * toPx + toPz * toPz).coerceAtLeast(0.4f)
        val biasX = (toPx / toPLen) * 0.75f
        val biasZ = (toPz / toPLen) * 0.75f

        entries.forEach { entry ->
            if (droppedItems.size >= 96) {
                droppedItems.removeAt(0)
            }
            val vx = biasX + (rng.nextFloat() - 0.5f) * 2.1f
            val vz = biasZ + (rng.nextFloat() - 0.5f) * 2.1f
            droppedItems.add(
                DroppedItem(
                    id = nextDropId++,
                    x = cxB + (rng.nextFloat() - 0.5f) * 0.16f,
                    y = cyB,
                    z = czB + (rng.nextFloat() - 0.5f) * 0.16f,
                    vx = vx,
                    vy = 3.1f + rng.nextFloat() * 1.15f + upwardBoost,
                    vz = vz,
                    blockType = entry.blockType,
                    foodType = entry.foodType,
                    count = entry.count,
                    sourceBlock = block,
                    pickupDelay = 0.30f,
                    spinPhase = rng.nextFloat() * 6.283f,
                    rotX = (rng.nextFloat() - 0.5f) * 0.6f,
                    rotZ = (rng.nextFloat() - 0.5f) * 0.6f,
                    angularX = (rng.nextFloat() - 0.5f) * 7.5f,
                    angularZ = (rng.nextFloat() - 0.5f) * 7.5f
                )
            )
        }
    }

    val spawnMobLoot: (MobKind, Float, Float, Float) -> Unit = { kind, mx, my, mz ->
        if (!kind.isHostile) {
            val rng = Random(nextDropId * 31 + frameTick)
            if (droppedItems.size >= 96) {
                droppedItems.removeAt(0)
            }
            droppedItems.add(
                DroppedItem(
                    id = nextDropId++,
                    x = mx,
                    y = my + 0.42f,
                    z = mz,
                    vx = (rng.nextFloat() - 0.5f) * 2.1f,
                    vy = 3.7f,
                    vz = (rng.nextFloat() - 0.5f) * 2.1f,
                    foodType = FoodType.COOKED_BEEF,
                    count = 1,
                    pickupDelay = 0.30f,
                    spinPhase = rng.nextFloat() * 6.283f,
                    angularX = (rng.nextFloat() - 0.5f) * 6.5f,
                    angularZ = (rng.nextFloat() - 0.5f) * 6.5f
                )
            )
        }
    }

    fun itemSupportHeight(block: BlockType): Float = when (block) {
        BlockType.BED -> 0.56f
        BlockType.REDSTONE_WIRE -> 0.08f
        BlockType.REDSTONE_TORCH -> 0.68f
        BlockType.LEVER, BlockType.LEVER_ON -> 0.58f
        BlockType.REDSTONE_ENGINE -> 0.78f
        else -> 1f
    }

    // Real-time game loop driven by vsync frames
    LaunchedEffect(isPaused, voxelWorld, world.gameMode, world.difficulty, world.isDay, settings.autoJump, sprintActive) {
        if (isPaused) return@LaunchedEffect
        var lastNanos = 0L
        var lastLandSoundAt = -1f
        while (true) {
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) 0.016f else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = nanos
                cloudTime += dt

                val fwd = (if (moveForward) 1f else 0f) - (if (moveBack) 1f else 0f)
                val strafe = (if (moveRight) 1f else 0f) - (if (moveLeft) 1f else 0f)
                if (fwd != 0f || strafe != 0f) {
                    walkBob += dt * (if (sprintActive) 6.4f else 4.5f)
                }
                if (swingProgress > 0f) {
                    swingProgress = (swingProgress + dt * 5.2f).let { if (it >= 1f) 0f else it }
                }

                dayCycleTimer += dt
                if (dayCycleTimer >= 95f) {
                    dayCycleTimer = 0f
                    onCycleDayNight(!world.isDay)
                }

                // Ground-bouncing break & debris particles
                if (particles.isNotEmpty()) {
                    val iter = particles.listIterator()
                    while (iter.hasNext()) {
                        val p = iter.next()
                        val nextLife = p.life - dt * 1.85f
                        if (nextLife <= 0f) {
                            iter.remove()
                        } else {
                            var pvx = p.vx
                            var pvy = p.vy - 11.2f * dt
                            var pvz = p.vz
                            val nx = p.x + pvx * dt
                            var ny = p.y + pvy * dt
                            val nz = p.z + pvz * dt
                            if (pvy < 0f) {
                                val fY = floor((ny - 0.02f).toDouble()).toInt()
                                val bUnder = voxelWorld.getBlock(floor(nx.toDouble()).toInt(), fY, floor(nz.toDouble()).toInt())
                                if (bUnder.isSolid) {
                                    val surfY = fY + itemSupportHeight(bUnder) + 0.02f
                                    if (ny < surfY) {
                                        ny = surfY
                                        pvy = -pvy * 0.32f
                                        pvx *= 0.62f
                                        pvz *= 0.62f
                                    }
                                }
                            }
                            iter.set(
                                p.copy(
                                    x = nx,
                                    y = ny,
                                    z = nz,
                                    vx = pvx,
                                    vy = pvy,
                                    vz = pvz,
                                    life = nextLife
                                )
                            )
                        }
                    }
                }

                if (hurtFlash > 0f) {
                    hurtFlash = (hurtFlash - dt * 2.6f).coerceAtLeast(0f)
                }

                // Realistic physics, tumbling, water buoyancy, lava burn, merging, parabolic pickup
                if (droppedItems.isNotEmpty()) {
                    val pxCenter = kinematics.x
                    val pyCenter = kinematics.y + 0.72f
                    val pzCenter = kinematics.z
                    val dIter = droppedItems.listIterator()
                    while (dIter.hasNext()) {
                        val item = dIter.next()
                        val nextAge = item.age + dt
                        if (nextAge > 60f) {
                            dIter.remove()
                            continue
                        }
                        val nextDelay = (item.pickupDelay - dt).coerceAtLeast(0f)
                        val dx = pxCenter - item.x
                        val dy = pyCenter - item.y
                        val dz = pzCenter - item.z
                        val distSq = dx * dx + dy * dy + dz * dz

                        if (!isDead && nextDelay <= 0f && distSq < 2.75f * 2.75f) {
                            val dist = sqrt(distSq).coerceAtLeast(0.05f)
                            if (dist < 1.18f) {
                                val collected = when {
                                    item.blockType != null -> onCollectDroppedBlock(item.blockType, item.count, item.sourceBlock)
                                    item.foodType != null -> onCollectDroppedFood(item.foodType, item.count)
                                    else -> 0
                                }
                                if (collected > 0) {
                                    soundManager.playPickup()
                                    repeat(3) { sIdx ->
                                        particles.add(
                                            BlockParticle(
                                                x = item.x + (sIdx - 1) * 0.1f,
                                                y = item.y + 0.18f,
                                                z = item.z + (if (sIdx == 1) 0.1f else -0.06f),
                                                vx = (sIdx - 1) * 0.8f,
                                                vy = 1.6f,
                                                vz = (if (sIdx == 1) 0.8f else -0.5f),
                                                color = Color(0xFFFFF59D),
                                                life = 0.45f,
                                                size = 0.065f
                                            )
                                        )
                                    }
                                    if (collected >= item.count) {
                                        dIter.remove()
                                    } else {
                                        dIter.set(item.copy(count = item.count - collected, age = nextAge, pickupDelay = 0.6f))
                                    }
                                } else {
                                    dIter.set(item.copy(age = nextAge, pickupDelay = 0.75f))
                                }
                                continue
                            } else {
                                // Smooth parabolic fly-in arc toward the player's hands
                                val pull = (7.4f * (1f - dist / 3.3f) + 2.4f) * dt
                                val arcLift = if (dist > 1.35f) 1.15f * dt else 0f
                                dIter.set(
                                    item.copy(
                                        x = item.x + (dx / dist) * pull,
                                        y = item.y + (dy / dist) * pull + arcLift,
                                        z = item.z + (dz / dist) * pull,
                                        vx = 0f,
                                        vy = 0f,
                                        vz = 0f,
                                        age = nextAge,
                                        pickupDelay = nextDelay,
                                        onGround = false,
                                        inWater = false,
                                        rotX = item.rotX * 0.85f,
                                        rotZ = item.rotZ * 0.85f
                                    )
                                )
                                continue
                            }
                        }

                        var ix = item.x
                        var iy = item.y
                        var iz = item.z
                        var ivx = item.vx
                        var ivy = item.vy
                        var ivz = item.vz
                        var ground = item.onGround
                        var inWater = item.inWater
                        var rotX = item.rotX
                        var rotZ = item.rotZ
                        var angX = item.angularX
                        var angZ = item.angularZ
                        var landedSnd = item.landedSoundPlayed

                        val curBx = floor(ix.toDouble()).toInt()
                        val curBy = floor((iy + 0.06f).toDouble()).toInt()
                        val curBz = floor(iz.toDouble()).toInt()
                        val curBlock = voxelWorld.getBlock(curBx, curBy, curBz)

                        // Lava sizzle & destruction
                        if (curBlock == BlockType.LAVA) {
                            if (cloudTime - lastLandSoundAt > 0.14f) {
                                lastLandSoundAt = cloudTime
                                soundManager.playSizzle()
                            }
                            repeat(6) { eIdx ->
                                particles.add(
                                    BlockParticle(
                                        x = ix + (eIdx % 3 - 1) * 0.12f,
                                        y = iy + 0.15f,
                                        z = iz + (if (eIdx < 3) 0.08f else -0.08f),
                                        vx = (eIdx % 3 - 1) * 0.9f,
                                        vy = 1.8f + (eIdx % 2) * 1.1f,
                                        vz = (if (eIdx % 2 == 0) 0.6f else -0.6f),
                                        color = if (eIdx % 2 == 0) Color(0xFFFF8A2B) else Color(0xFF424242),
                                        life = 0.72f,
                                        size = 0.085f
                                    )
                                )
                            }
                            dIter.remove()
                            continue
                        }

                        // Water buoyancy & splash droplets
                        val nowInWater = curBlock == BlockType.WATER
                        if (nowInWater && !inWater) {
                            repeat(4) { wIdx ->
                                particles.add(
                                    BlockParticle(
                                        x = ix + (wIdx % 2 - 0.5f) * 0.18f,
                                        y = curBy + 0.95f,
                                        z = iz + ((wIdx / 2) - 0.5f) * 0.18f,
                                        vx = (wIdx % 2 - 0.5f) * 1.4f,
                                        vy = 1.9f,
                                        vz = ((wIdx / 2) - 0.5f) * 1.4f,
                                        color = Color(0xFFCDE9FF),
                                        life = 0.45f,
                                        size = 0.06f
                                    )
                                )
                            }
                            if (cloudTime - lastLandSoundAt > 0.12f) {
                                lastLandSoundAt = cloudTime
                                soundManager.playItemLand()
                            }
                            ivy *= 0.25f
                            ivx *= 0.45f
                            ivz *= 0.45f
                        }
                        inWater = nowInWater

                        if (inWater) {
                            ground = false
                            val aboveIsWater = voxelWorld.getBlock(curBx, curBy + 1, curBz) == BlockType.WATER
                            val targetSurfaceY = if (aboveIsWater) curBy + 1.4f else curBy + 0.80f
                            val buoyancy = ((targetSurfaceY - iy) * 4.5f).coerceIn(-1.2f, 2.4f)
                            ivy = (ivy + buoyancy * dt).coerceIn(-1.5f, 1.4f) * 0.92f
                            // Subtle surface drift
                            ivx = ivx * 0.92f + sin(cloudTime * 1.3f + item.spinPhase) * 0.06f * dt
                            ivz = ivz * 0.92f + cos(cloudTime * 1.1f + item.spinPhase) * 0.06f * dt
                            angX *= 0.86f
                            angZ *= 0.86f
                            rotX *= 0.88f
                            rotZ *= 0.88f
                        } else {
                            val belowBy = floor((iy - 0.06f).toDouble()).toInt()
                            val belowBlock = voxelWorld.getBlock(curBx, belowBy, curBz)
                            val supportY = if (belowBlock.isSolid) belowBy + itemSupportHeight(belowBlock) + 0.04f else Float.NaN
                            if (ground && (!supportY.isFinite() || abs(iy - supportY) > 0.14f)) {
                                ground = false
                            }

                            if (!ground) {
                                ivy = (ivy - 15.2f * dt).coerceAtLeast(-11.5f)
                                // Airborne 3D tumbling
                                rotX += angX * dt
                                rotZ += angZ * dt
                                angX *= 0.992f
                                angZ *= 0.992f
                            } else {
                                // Smoothly settle upright once resting on the ground
                                rotX *= 0.78f
                                rotZ *= 0.78f
                                angX = 0f
                                angZ = 0f
                            }
                        }

                        val nextX = (ix + ivx * dt).coerceIn(WORLD_MIN_X + 0.25f, WORLD_MAX_X + 0.75f)
                        if (voxelWorld.getBlock(floor(nextX.toDouble()).toInt(), floor((iy + 0.1f).toDouble()).toInt(), floor(iz.toDouble()).toInt()).isSolid) {
                            ivx *= -0.38f
                            angZ = -angZ * 0.6f
                        } else {
                            ix = nextX
                        }

                        val nextZ = (iz + ivz * dt).coerceIn(WORLD_MIN_Z + 0.25f, WORLD_MAX_Z + 0.75f)
                        if (voxelWorld.getBlock(floor(ix.toDouble()).toInt(), floor((iy + 0.1f).toDouble()).toInt(), floor(nextZ.toDouble()).toInt()).isSolid) {
                            ivz *= -0.38f
                            angX = -angX * 0.6f
                        } else {
                            iz = nextZ
                        }

                        if (!ground && !inWater) {
                            val nextY = iy + ivy * dt
                            if (ivy <= 0f) {
                                val checkFloorY = floor((nextY - 0.04f).toDouble()).toInt()
                                val fBlock = voxelWorld.getBlock(floor(ix.toDouble()).toInt(), checkFloorY, floor(iz.toDouble()).toInt())
                                if (fBlock.isSolid) {
                                    val surfY = checkFloorY + itemSupportHeight(fBlock) + 0.04f
                                    if (nextY <= surfY) {
                                        iy = surfY
                                        if (abs(ivy) > 1.75f) {
                                            if (!landedSnd && cloudTime - lastLandSoundAt > 0.09f) {
                                                lastLandSoundAt = cloudTime
                                                soundManager.playItemLand()
                                                landedSnd = true
                                            }
                                            ivy = -ivy * 0.34f
                                            ivx *= 0.72f
                                            ivz *= 0.72f
                                            angX *= 0.45f
                                            angZ *= 0.45f
                                        } else {
                                            ivy = 0f
                                            ground = true
                                            angX = 0f
                                            angZ = 0f
                                        }
                                    } else {
                                        iy = nextY
                                    }
                                } else {
                                    iy = nextY.coerceAtLeast(1.04f)
                                }
                            } else {
                                val checkCeilY = floor((nextY + 0.30f).toDouble()).toInt()
                                if (voxelWorld.getBlock(floor(ix.toDouble()).toInt(), checkCeilY, floor(iz.toDouble()).toInt()).isSolid) {
                                    ivy = 0f
                                } else {
                                    iy = nextY
                                }
                            }
                        } else if (inWater) {
                            iy += ivy * dt
                        } else {
                            ivx *= 0.78f
                            ivz *= 0.78f
                            if (abs(ivx) < 0.02f) ivx = 0f
                            if (abs(ivz) < 0.02f) ivz = 0f
                        }

                        dIter.set(
                            item.copy(
                                x = ix, y = iy, z = iz,
                                vx = ivx, vy = ivy, vz = ivz,
                                age = nextAge,
                                pickupDelay = nextDelay,
                                onGround = ground,
                                inWater = inWater,
                                rotX = rotX,
                                rotZ = rotZ,
                                angularX = angX,
                                angularZ = angZ,
                                landedSoundPlayed = landedSnd
                            )
                        )
                    }

                    // Natural merging of nearby identical dropped items into stacks
                    var i = 0
                    while (i < droppedItems.size) {
                        val a = droppedItems[i]
                        val maxStack = if (a.blockType != null) 99 else 64
                        if (a.count >= maxStack || a.age < 0.35f) {
                            i++
                            continue
                        }
                        var j = i + 1
                        while (j < droppedItems.size) {
                            val b = droppedItems[j]
                            val sameKind = a.blockType == b.blockType && a.foodType == b.foodType
                            if (sameKind && b.age >= 0.35f && a.count + b.count <= maxStack) {
                                val mdx = a.x - b.x
                                val mdy = a.y - b.y
                                val mdz = a.z - b.z
                                if (mdx * mdx + mdy * mdy + mdz * mdz < 0.85f * 0.85f) {
                                    droppedItems[i] = a.copy(
                                        count = a.count + b.count,
                                        age = minOf(a.age, b.age),
                                        vy = maxOf(a.vy, 1.35f),
                                        onGround = false
                                    )
                                    droppedItems.removeAt(j)
                                    particles.add(
                                        BlockParticle(
                                            x = a.x, y = a.y + 0.16f, z = a.z,
                                            vx = 0f, vy = 1.2f, vz = 0f,
                                            color = Color.White, life = 0.32f, size = 0.06f
                                        )
                                    )
                                    break
                                }
                            }
                            j++
                        }
                        i++
                    }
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
                        isSprinting = sprintActive,
                        autoJump = settings.autoJump,
                        dt = dt,
                        impulseX = knockbackVx,
                        impulseZ = knockbackVz
                    )
                    knockbackVx *= 0.84f
                    knockbackVz *= 0.84f

                    if (stepped.lastFallDamage > 0) {
                        hurtFlash = 0.65f
                        onTakeDamage(stepped.lastFallDamage, "Fell from a high place.")
                        kinematics = stepped.copy(lastFallDamage = 0)
                    } else {
                        kinematics = stepped
                    }

                    // Survival oxygen, lava hazard, hunger drain & regen
                    if (world.gameMode == GameMode.SURVIVAL) {
                        val moveActivity = abs(fwd) * (if (sprintActive) 1.8f else 1.0f) + abs(strafe) + (if (jumpHeld) 0.4f else 0f)
                        hungerAccumulator += (0.14f + moveActivity) * dt
                        if (hungerAccumulator >= 14f) {
                            hungerAccumulator = 0f
                            onHungerTick()
                        }

                        if (stepped.eyeInWater) {
                            oxygenTimer += dt
                            if (oxygenTimer >= 1.15f) {
                                oxygenTimer = 0f
                                if (oxygen > 0) {
                                    oxygen--
                                } else {
                                    hurtFlash = 0.55f
                                    onTakeDamage(2, "Drowned underwater.")
                                }
                            }
                        } else {
                            oxygen = 10
                            oxygenTimer = 0f
                        }

                        if (stepped.isInLava) {
                            lavaTimer += dt
                            if (lavaTimer >= 0.65f) {
                                lavaTimer = 0f
                                hurtFlash = 0.75f
                                onTakeDamage(3, "Tried to swim in lava.")
                            }
                        } else {
                            lavaTimer = 0.4f
                        }
                    }

                    val mobEvents = MobEngine.stepMobs(
                        world = voxelWorld,
                        mobs = mobs,
                        projectiles = projectiles,
                        playerX = kinematics.x,
                        playerY = kinematics.y,
                        playerZ = kinematics.z,
                        isDay = world.isDay,
                        isSurvival = world.gameMode == GameMode.SURVIVAL,
                        difficulty = world.difficulty,
                        dt = dt
                    )
                    if (mobEvents.creeperHissed) {
                        soundManager.playHiss()
                    }
                    if (mobEvents.mobHitByArrow) {
                        soundManager.playMobHit()
                    }
                    mobEvents.killedMobs.forEach { killed ->
                        spawnMobLoot(killed.kind, killed.x, killed.y, killed.z)
                        onMobKilled(killed.kind)
                    }
                    if (mobEvents.explosions.isNotEmpty()) {
                        soundManager.playExplosion()
                        mobEvents.explosions.forEach { (ex, ey, ez) ->
                            val destroyed = voxelWorld.explodeAt(ex, ey, ez, radius = 2)
                            destroyed.take(12).forEach { (blockType, pos) ->
                                spawnParticles(pos.first, pos.second, pos.third, blockType, 2)
                                if (blockType != BlockType.TNT) {
                                    spawnLootForBlock(pos.first, pos.second, pos.third, blockType, 0.9f)
                                }
                            }
                        }
                    }
                    if (mobEvents.particles.isNotEmpty()) {
                        particles.addAll(mobEvents.particles)
                    }
                    knockbackVx += mobEvents.knockbackX
                    knockbackVz += mobEvents.knockbackZ
                    if (mobEvents.playerDamage > 0) {
                        hurtFlash = 0.72f
                        val reason = if (mobEvents.explosions.isNotEmpty()) {
                            "Blown up by a Creeper."
                        } else {
                            "Slain by a hostile mob."
                        }
                        onTakeDamage(mobEvents.playerDamage, reason)
                    }

                    val rsEvents = redstoneCircuit.step(voxelWorld, dt)
                    if (rsEvents.pistonMoved) {
                        soundManager.playPiston()
                    }
                    if (rsEvents.enginePulsed) {
                        soundManager.playEnginePulse()
                    }
                    rsEvents.extractedBlocks.forEach { ext ->
                        spawnLootForBlock(ext.x, ext.y, ext.z, ext.block, 1.1f)
                    }
                    if (rsEvents.particles.isNotEmpty()) {
                        particles.addAll(rsEvents.particles)
                    }
                    rsEvents.tntIgnitions.forEach { (tx, ty, tz) ->
                        if (voxelWorld.getBlock(tx, ty, tz) == BlockType.TNT) {
                            soundManager.playExplosion()
                            val destroyed = voxelWorld.explodeAt(tx, ty, tz, radius = 2)
                            destroyed.take(10).forEach { (b, pos) ->
                                spawnParticles(pos.first, pos.second, pos.third, b, 2)
                                if (b != BlockType.TNT) {
                                    spawnLootForBlock(pos.first, pos.second, pos.third, b, 0.9f)
                                }
                            }
                        }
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
    val targetedBlock = remember(targetedHit, voxelWorld.version) {
        targetedHit?.let { voxelWorld.getBlock(it.blockX, it.blockY, it.blockZ) }
    }
    val rawTargetedMob = remember(frameTick, eyeX, eyeY, eyeZ, kinematics.yaw, kinematics.pitch, mobs.size) {
        MobEngine.raycastMobs(mobs, eyeX, eyeY, eyeZ, kinematics.yaw, kinematics.pitch, maxDistance = 4.8f)
    }
    val targetedMob = remember(rawTargetedMob, targetedHit) {
        if (rawTargetedMob != null && (targetedHit == null || rawTargetedMob.distance <= targetedHit.distance + 0.25f)) {
            rawTargetedMob
        } else null
    }

    val activeHotbarSlot = hotbar.getOrNull(selectedSlotIndex) ?: HotbarSlot.Empty

    val detonateTnt: (Int, Int, Int) -> Unit = { tx, ty, tz ->
        soundManager.playExplosion()
        val destroyed = voxelWorld.explodeAt(tx, ty, tz, radius = 2)
        spawnParticles(tx, ty, tz, BlockType.TNT, 12)
        destroyed.take(10).forEach { (b, pos) ->
            spawnParticles(pos.first, pos.second, pos.third, b, 2)
            if (b != BlockType.TNT) {
                spawnLootForBlock(pos.first, pos.second, pos.third, b, 0.9f)
            }
        }
        val mIter = mobs.listIterator()
        while (mIter.hasNext()) {
            val m = mIter.next()
            val dx = m.x - (tx + 0.5f)
            val dy = m.y - (ty + 0.5f)
            val dz = m.z - (tz + 0.5f)
            val dist = sqrt(dx * dx + dy * dy + dz * dz)
            if (dist < 4.2f) {
                val dmg = ((1f - dist / 4.2f) * 16f).toInt().coerceAtLeast(3)
                if (m.health - dmg <= 0) {
                    mIter.remove()
                    spawnMobLoot(m.kind, m.x, m.y, m.z)
                    onMobKilled(m.kind)
                } else {
                    val inv = 1f / dist.coerceAtLeast(0.2f)
                    mIter.set(
                        m.copy(
                            health = m.health - dmg,
                            hurtTimer = 0.35f,
                            vx = dx * inv * 5f,
                            vy = 4.5f,
                            vz = dz * inv * 5f
                        )
                    )
                }
            }
        }
        val pdx = kinematics.x - (tx + 0.5f)
        val pdy = kinematics.y - (ty + 0.5f)
        val pdz = kinematics.z - (tz + 0.5f)
        val pDist = sqrt(pdx * pdx + pdy * pdy + pdz * pdz)
        if (pDist < 4.5f) {
            val inv = 1f / pDist.coerceAtLeast(0.2f)
            knockbackVx += pdx * inv * 6.5f
            knockbackVz += pdz * inv * 6.5f
            val dmg = ((1f - pDist / 4.5f) * 10f).toInt().coerceAtLeast(1)
            hurtFlash = 0.7f
            onTakeDamage(dmg, "Blown up by TNT.")
        }
    }

    val breakOrAttackAction: () -> Unit = {
        swingProgress = 0.02f
        val mobHit = targetedMob
        if (mobHit != null) {
            val idx = mobs.indexOfFirst { it.id == mobHit.mobId }
            if (idx >= 0) {
                val target = mobs[idx]
                val dmg = when (activeHotbarSlot) {
                    is HotbarSlot.Tool -> if (activeHotbarSlot.toolType == ToolType.SWORD) 7 else 4
                    else -> 2
                }
                soundManager.playMobHit()
                val dx = target.x - kinematics.x
                val dz = target.z - kinematics.z
                val inv = 1f / sqrt(dx * dx + dz * dz).coerceAtLeast(0.2f)
                repeat(6) { pIdx ->
                    particles.add(
                        BlockParticle(
                            x = target.x + (pIdx % 3 - 1) * 0.18f,
                            y = target.y + target.kind.height * 0.65f,
                            z = target.z + ((pIdx / 3) - 0.5f) * 0.18f,
                            vx = (pIdx % 3 - 1) * 1.8f,
                            vy = 2.0f,
                            vz = ((pIdx / 3) - 0.5f) * 1.8f,
                            color = if (target.kind.isHostile) YcpeGreenHighlight else YcpeRedHighlight,
                            life = 0.75f,
                            size = 0.09f
                        )
                    )
                }
                val remaining = target.health - dmg
                if (remaining <= 0) {
                    mobs.removeAt(idx)
                    spawnMobLoot(target.kind, target.x, target.y, target.z)
                    onMobKilled(target.kind)
                } else {
                    mobs[idx] = target.copy(
                        health = remaining,
                        hurtTimer = 0.32f,
                        vx = dx * inv * 4.2f,
                        vy = 3.2f,
                        vz = dz * inv * 4.2f
                    )
                }
            }
        } else {
            val hit = targetedHit
            if (hit != null) {
                val targetBlock = voxelWorld.getBlock(hit.blockX, hit.blockY, hit.blockZ)
                if (targetBlock == BlockType.TNT) {
                    detonateTnt(hit.blockX, hit.blockY, hit.blockZ)
                } else if (targetBlock != BlockType.BEDROCK && targetBlock != BlockType.AIR) {
                    if (voxelWorld.setBlock(hit.blockX, hit.blockY, hit.blockZ, BlockType.AIR)) {
                        spawnParticles(hit.blockX, hit.blockY, hit.blockZ, targetBlock, 8)
                        soundManager.playBreakBlock()
                        spawnLootForBlock(hit.blockX, hit.blockY, hit.blockZ, targetBlock, 0f)
                    }
                }
            }
        }
    }

    val placeOrInteractAction: () -> Unit = {
        swingProgress = 0.02f
        val activeSlot = hotbar.getOrNull(selectedSlotIndex)
        when {
            activeSlot is HotbarSlot.Tool && activeSlot.toolType == ToolType.BOW -> {
                val cosP = cos(kinematics.pitch)
                val dirX = -sin(kinematics.yaw) * cosP
                val dirY = sin(kinematics.pitch)
                val dirZ = -cos(kinematics.yaw) * cosP
                val speed = 15.0f
                soundManager.playBowShoot()
                projectiles.add(
                    MobProjectile(
                        x = eyeX + dirX * 0.6f,
                        y = eyeY - 0.1f + dirY * 0.6f,
                        z = eyeZ + dirZ * 0.6f,
                        vx = dirX * speed,
                        vy = dirY * speed + 1.1f,
                        vz = dirZ * speed,
                        life = 3.0f,
                        fromPlayer = true
                    )
                )
            }
            activeSlot is HotbarSlot.Food -> {
                onEatFood()
            }
            targetedBlock == BlockType.LEVER || targetedBlock == BlockType.LEVER_ON -> {
                val hit = targetedHit
                if (hit != null) {
                    val nextBlock = if (targetedBlock == BlockType.LEVER) BlockType.LEVER_ON else BlockType.LEVER
                    voxelWorld.setBlock(hit.blockX, hit.blockY, hit.blockZ, nextBlock)
                    redstoneCircuit.recompute(voxelWorld)
                    soundManager.playLeverFlip()
                }
            }
            targetedBlock == BlockType.CRAFTING_TABLE -> {
                onOpenCrafting()
            }
            targetedBlock == BlockType.BED -> {
                onSleepInBed()
            }
            else -> {
                val hit = targetedHit
                val hasStock = world.gameMode == GameMode.CREATIVE ||
                    (activeSlot is HotbarSlot.Block && activeSlot.count > 0)
                if (activeSlot is HotbarSlot.Block && hasStock && activeSlot.blockType.placeable && hit != null) {
                    val ax = hit.adjacentX
                    val ay = hit.adjacentY
                    val az = hit.adjacentZ
                    val overlapsPlayer = ax == floor(kinematics.x.toDouble()).toInt() &&
                        az == floor(kinematics.z.toDouble()).toInt() &&
                        (ay == floor(kinematics.y.toDouble()).toInt() || ay == floor((kinematics.y + 1f).toDouble()).toInt())
                    if (!overlapsPlayer && voxelWorld.getBlock(ax, ay, az) == BlockType.AIR) {
                        if (voxelWorld.setBlock(ax, ay, az, activeSlot.blockType)) {
                            spawnParticles(ax, ay, az, activeSlot.blockType, 6)
                            soundManager.playPlaceBlock()
                            onPlaceBlockSuccess()
                        }
                    }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Live 3D Voxel & Articulated Mob Viewport + Drag-to-Look gesture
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
            val _tick = frameTick
            VoxelRenderer.render(
                drawScope = this,
                world = voxelWorld,
                mobs = mobs,
                projectiles = projectiles,
                camX = eyeX,
                camY = eyeY,
                camZ = eyeZ,
                yaw = kinematics.yaw,
                pitch = kinematics.pitch,
                isDay = world.isDay,
                isInWater = kinematics.isInWater,
                isInLava = kinematics.isInLava,
                isRaining = isRaining,
                renderDistance = settings.renderDistance,
                targetedHit = targetedHit,
                targetedMob = targetedMob,
                particles = particles,
                heldSlot = activeHotbarSlot,
                swingProgress = swingProgress,
                walkBob = walkBob,
                cloudTime = cloudTime + _tick * 0f,
                redstoneCircuit = redstoneCircuit,
                droppedItems = droppedItems
            )
        }

        // 2. Crisp Center Crosshair
        Canvas(
            modifier = Modifier
                .align(Alignment.Center)
                .size(22.dp)
        ) {
            val c = center
            val tint = if (targetedMob != null) YcpeRedHighlight else Color.White.copy(alpha = 0.95f)
            drawLine(Color.Black.copy(alpha = 0.65f), Offset(c.x - 9f, c.y), Offset(c.x + 9f, c.y), strokeWidth = 4.2f)
            drawLine(Color.Black.copy(alpha = 0.65f), Offset(c.x, c.y - 9f), Offset(c.x, c.y + 9f), strokeWidth = 4.2f)
            drawLine(tint, Offset(c.x - 8f, c.y), Offset(c.x + 8f, c.y), strokeWidth = 2.2f)
            drawLine(tint, Offset(c.x, c.y - 8f), Offset(c.x, c.y + 8f), strokeWidth = 2.2f)
        }

        // 3. Safe-area HUD Overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // TOP-LEFT: Coordinates, Health/Hunger/Oxygen, Target Mob badge & Status
            Column(
                modifier = Modifier.align(Alignment.TopStart),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (settings.showCoordinates) {
                    val px = floor(kinematics.x.toDouble()).toInt()
                    val py = floor(kinematics.y.toDouble()).toInt()
                    val pz = floor(kinematics.z.toDouble()).toInt()
                    val dir = VoxelRenderer.facingLabel(kinematics.yaw)
                    val timeTag = if (world.isDay) "Day ${world.dayCount}" else "Night ${world.dayCount}"
                    Text(
                        text = "POS: $px, $py, $pz ($dir) · $timeTag",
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
                    if (kinematics.eyeInWater) {
                        PixelBubblesRow(oxygen = oxygen)
                    }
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

                if (kinematics.isInWater) {
                    Text(
                        text = "IN WATER · HOLD JUMP TO SWIM",
                        color = SkyMid,
                        fontFamily = PixelDisplayFamily,
                        fontSize = 8.5.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color.Black.copy(alpha = 0.50f))
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }

                if (targetedMob != null) {
                    val mob = mobs.firstOrNull { it.id == targetedMob.mobId }
                    if (mob != null) {
                        Text(
                            text = "${mob.kind.displayName.uppercase()} · HP ${mob.health}/${mob.kind.maxHealth}",
                            color = if (mob.kind.isHostile) YcpeRedHighlight else YcpeGreenHighlight,
                            fontFamily = PixelDisplayFamily,
                            fontSize = 9.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                } else if (targetedBlock != null && targetedBlock != BlockType.AIR) {
                    val hit = targetedHit
                    val isPow = hit != null && redstoneCircuit.isPowered(hit.blockX, hit.blockY, hit.blockZ)
                    val actionHint = when (targetedBlock) {
                        BlockType.CRAFTING_TABLE -> " · TAP CRAFT"
                        BlockType.BED -> " · TAP SLEEP"
                        BlockType.LEVER, BlockType.LEVER_ON -> " · TAP FLIP"
                        BlockType.REDSTONE_ENGINE -> {
                            val heatPct = if (hit != null) (redstoneCircuit.getEngineHeat(hit.blockX, hit.blockY, hit.blockZ) * 100).toInt() else 0
                            if (isPow) " · RUNNING ($heatPct%)" else " · IDLE (NEEDS SIGNAL)"
                        }
                        BlockType.REDSTONE_LAMP -> if (isPow) " · LIT" else " · UNLIT"
                        BlockType.PISTON -> if (isPow) " · EXTENDED" else " · RETRACTED"
                        BlockType.REDSTONE_WIRE -> {
                            val p = if (hit != null) redstoneCircuit.getPower(hit.blockX, hit.blockY, hit.blockZ) else 0
                            " · PWR $p"
                        }
                        BlockType.TNT -> " · HIT OR POWER TO IGNITE"
                        else -> ""
                    }
                    Text(
                        text = "${targetedBlock.displayName.uppercase()}$actionHint",
                        color = if (isPow) YcpeSplashYellow else YcpeTextPrimary,
                        fontFamily = PixelDisplayFamily,
                        fontSize = 8.5.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color.Black.copy(alpha = 0.50f))
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                            .testTag("hud_target_block_badge")
                    )
                }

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

            // TOP-CENTER: Chat/Commands + Pause buttons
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

            // TOP-RIGHT: Live Top-Down Mini-Map with Mob Radar Dots
            LiveMiniMap(
                voxelWorld = voxelWorld,
                mobs = mobs,
                playerX = kinematics.x,
                playerZ = kinematics.z,
                playerYaw = kinematics.yaw,
                modifier = Modifier.align(Alignment.TopEnd)
            )

            // BOTTOM-LEFT: Sprint Toggle + D-Pad Directional Controls
            Column(
                modifier = Modifier.align(Alignment.BottomStart),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 48.dp, height = 48.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (sprintActive) YcpeGreen.copy(alpha = 0.72f)
                                else YcpePanelBg.copy(alpha = 0.62f)
                            )
                            .border(
                                1.5.dp,
                                if (sprintActive) YcpeGreenHighlight else Color.White.copy(alpha = 0.3f),
                                RoundedCornerShape(4.dp)
                            )
                            .clickable {
                                soundManager.playClick()
                                sprintActive = !sprintActive
                            }
                            .testTag("hud_sprint_toggle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Filled.DirectionsRun,
                                contentDescription = "Toggle sprint",
                                tint = YcpeTextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (sprintActive) "RUN" else "WALK",
                                color = YcpeTextPrimary,
                                fontFamily = PixelDisplayFamily,
                                fontSize = 6.5.sp
                            )
                        }
                    }
                    HoldablePadButton(
                        icon = Icons.Filled.KeyboardArrowUp,
                        contentDescription = stringResource(R.string.cd_move_forward),
                        onPressChange = { moveForward = it },
                        tag = "dpad_up"
                    )
                    Spacer(modifier = Modifier.width(48.dp))
                }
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

            // BOTTOM-CENTER: Minecraft Green XP Bar (Survival) + 9-Slot Hotbar
            Column(
                modifier = Modifier.align(Alignment.BottomCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (world.gameMode == GameMode.SURVIVAL) {
                    val xpLevel = world.xpPoints / 25
                    val xpProgress = (world.xpPoints % 25) / 25f
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        if (xpLevel > 0) {
                            Text(
                                text = xpLevel.toString(),
                                color = YcpeGreenHighlight,
                                fontFamily = PixelDisplayFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(260.dp)
                                .height(5.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.Black.copy(alpha = 0.72f))
                                .border(1.dp, YcpeGreenDark, RoundedCornerShape(2.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(xpProgress.coerceIn(0.03f, 1f))
                                    .height(5.dp)
                                    .background(YcpeGreenHighlight)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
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
                                    val dim = if (world.gameMode == GameMode.SURVIVAL && slot.count <= 0) 0.32f else 1f
                                    VoxelBlockIcon(
                                        block = slot.blockType,
                                        iconSize = 28.dp,
                                        modifier = Modifier.alpha(dim)
                                    )
                                    if (world.gameMode == GameMode.SURVIVAL) {
                                        Text(
                                            text = slot.count.toString(),
                                            color = if (slot.count > 0) Color.White else YcpeRedHighlight,
                                            fontFamily = PixelDisplayFamily,
                                            fontSize = 8.sp,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(end = 3.dp, bottom = 1.dp)
                                        )
                                    }
                                }
                                is HotbarSlot.Tool -> PixelToolIcon(toolType = slot.toolType, iconSize = 26.dp)
                                is HotbarSlot.Food -> {
                                    val dim = if (world.gameMode == GameMode.SURVIVAL && slot.count <= 0) 0.32f else 1f
                                    PixelFoodIcon(
                                        foodType = slot.foodType,
                                        iconSize = 24.dp,
                                        modifier = Modifier.alpha(dim)
                                    )
                                    if (world.gameMode == GameMode.SURVIVAL) {
                                        Text(
                                            text = slot.count.toString(),
                                            color = if (slot.count > 0) Color.White else YcpeRedHighlight,
                                            fontFamily = PixelDisplayFamily,
                                            fontSize = 8.sp,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(end = 3.dp, bottom = 1.dp)
                                        )
                                    }
                                }
                                HotbarSlot.Empty -> Unit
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
            }

            // BOTTOM-RIGHT: Attack/Mine, Shoot/Eat/Craft/Sleep/Place & Jump/Fly Action Buttons
            Column(
                modifier = Modifier.align(Alignment.BottomEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val isAttackingMob = targetedMob != null
                    ActionSquareButton(
                        icon = if (isAttackingMob) Icons.Filled.Security else Icons.Filled.Hardware,
                        label = if (isAttackingMob) "HIT" else "MINE",
                        contentDescription = if (isAttackingMob) "Attack mob" else stringResource(R.string.cd_break_block),
                        accent = if (isAttackingMob) YcpeRedHighlight else Color(0xFFF37165),
                        onClick = breakOrAttackAction,
                        tag = "hud_mine_button"
                    )

                    val (placeIcon, placeLabel, placeDesc, placeAccent) = when {
                        targetedBlock == BlockType.LEVER || targetedBlock == BlockType.LEVER_ON ->
                            Quad(Icons.Filled.PowerSettingsNew, "FLIP", "Flip Redstone Lever", YcpeSplashYellow)
                        activeHotbarSlot is HotbarSlot.Tool && activeHotbarSlot.toolType == ToolType.BOW ->
                            Quad(Icons.Filled.MyLocation, "SHOOT", "Shoot arrow", YcpeSplashYellow)
                        activeHotbarSlot is HotbarSlot.Food ->
                            Quad(Icons.Filled.Restaurant, "EAT", "Eat food", HungerOrange)
                        targetedBlock == BlockType.CRAFTING_TABLE ->
                            Quad(Icons.Filled.Build, "CRAFT", "Open Crafting Table", YcpeGreenHighlight)
                        targetedBlock == BlockType.BED ->
                            Quad(Icons.Filled.Hotel, "SLEEP", "Sleep in Bed", YcpeSplashYellow)
                        else ->
                            Quad(Icons.Filled.AddBox, "PLACE", stringResource(R.string.cd_place_block), YcpeGreenHighlight)
                    }
                    ActionSquareButton(
                        icon = placeIcon,
                        label = placeLabel,
                        contentDescription = placeDesc,
                        accent = placeAccent,
                        onClick = placeOrInteractAction,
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
                        label = if (kinematics.isInWater) "SWIM" else "JUMP",
                        contentDescription = stringResource(R.string.cd_jump),
                        onPressChange = { jumpHeld = it },
                        widthDp = 102,
                        tag = "hud_jump_button"
                    )
                }
            }
        }

        // Red hurt vignette flash on damage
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
                            text = deathReason,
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

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun Spacer(modifier: Modifier) {
    androidx.compose.foundation.layout.Spacer(modifier = modifier)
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
    mobs: List<MobEntity>,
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

            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            for (mob in mobs) {
                val mdx = mob.x - playerX
                val mdz = mob.z - playerZ
                if (abs(mdx) <= radius + 0.5f && abs(mdz) <= radius + 0.5f) {
                    val mx = cx + mdx * cellSize
                    val my = cy + mdz * cellSize
                    drawCircle(color = Color.Black, radius = 3.2f, center = Offset(mx, my))
                    drawCircle(
                        color = if (mob.kind.isHostile) YcpeRedHighlight else YcpeGreenHighlight,
                        radius = 2.2f,
                        center = Offset(mx, my)
                    )
                }
            }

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
