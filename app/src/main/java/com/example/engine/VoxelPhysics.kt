package com.example.engine

import com.example.data.BlockType
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

data class RaycastHit(
    val blockX: Int,
    val blockY: Int,
    val blockZ: Int,
    val adjacentX: Int,
    val adjacentY: Int,
    val adjacentZ: Int,
    val distance: Float
)

data class PlayerKinematics(
    val x: Float,
    val y: Float,
    val z: Float,
    val vy: Float,
    val yaw: Float,
    val pitch: Float,
    val onGround: Boolean,
    val fallPeakY: Float = y,
    val lastFallDamage: Int = 0,
    val isInWater: Boolean = false,
    val eyeInWater: Boolean = false,
    val isInLava: Boolean = false
)

object VoxelPhysics {
    const val EYE_HEIGHT = 1.52f
    const val PLAYER_HEIGHT = 1.72f
    const val PLAYER_HALF_WIDTH = 0.28f
    private const val GRAVITY = -19.5f
    private const val JUMP_VELOCITY = 7.4f
    private const val MOVE_SPEED = 4.6f

    /**
     * Step camera movement, sprinting, swimming buoyancy, lava detection, gravity, auto-jump, and AABB collision.
     */
    fun stepPlayer(
        world: VoxelWorld,
        state: PlayerKinematics,
        forwardInput: Float, // -1..1
        strafeInput: Float,  // -1..1
        jumpPressed: Boolean,
        descendPressed: Boolean = false,
        isCreative: Boolean,
        isSprinting: Boolean = false,
        autoJump: Boolean,
        dt: Float,
        impulseX: Float = 0f,
        impulseZ: Float = 0f
    ): PlayerKinematics {
        val clampedDt = dt.coerceIn(0f, 0.05f)
        val sinYaw = sin(state.yaw)
        val cosYaw = cos(state.yaw)

        val feetBlock = world.getBlock(
            floor(state.x.toDouble()).toInt(),
            floor(state.y.toDouble()).toInt(),
            floor(state.z.toDouble()).toInt()
        )
        val inWater = feetBlock == BlockType.WATER
        val inLava = feetBlock == BlockType.LAVA

        val sprintBoost = if (isSprinting && forwardInput > 0.1f) 1.45f else 1.0f
        val speedScale = (if (inWater && !isCreative) 0.62f else if (inLava && !isCreative) 0.45f else 1.0f) * sprintBoost

        // Forward points toward (-sinYaw, 0, -cosYaw)
        val wishX = (-sinYaw * forwardInput + cosYaw * strafeInput)
        val wishZ = (-cosYaw * forwardInput - sinYaw * strafeInput)
        val moveX = wishX * MOVE_SPEED * speedScale * clampedDt + impulseX * clampedDt
        val moveZ = wishZ * MOVE_SPEED * speedScale * clampedDt + impulseZ * clampedDt

        var nx = state.x
        var ny = state.y
        var nz = state.z
        var vy = state.vy
        var onGround = state.onGround

        val tryX = (nx + moveX).coerceIn(WORLD_MIN_X + 0.6f, WORLD_MAX_X + 0.4f)
        if (!collides(world, tryX, ny, nz)) {
            nx = tryX
        } else if (autoJump && onGround && !collides(world, tryX, ny + 1.05f, nz)) {
            nx = tryX
            ny += 1.02f
        }

        val tryZ = (nz + moveZ).coerceIn(WORLD_MIN_Z + 0.6f, WORLD_MAX_Z + 0.4f)
        if (!collides(world, nx, ny, tryZ)) {
            nz = tryZ
        } else if (autoJump && onGround && !collides(world, nx, ny + 1.05f, tryZ)) {
            nz = tryZ
            ny += 1.02f
        }

        var fallPeakY = state.fallPeakY
        var fallDamage = 0

        if (isCreative) {
            vy = when {
                jumpPressed && !descendPressed -> 5.4f
                descendPressed && !jumpPressed -> -5.4f
                else -> 0f
            }
            val tryY = (ny + vy * clampedDt).coerceIn(1.0f, WORLD_MAX_Y + 4.0f)
            if (vy > 0f && !collides(world, nx, tryY, nz)) {
                ny = tryY
            } else if (vy < 0f) {
                if (!collides(world, nx, tryY, nz)) {
                    ny = tryY
                } else {
                    ny = floor(ny.toDouble()).toFloat() + 0.001f
                    while (collides(world, nx, ny, nz) && ny < WORLD_MAX_Y + 2f) {
                        ny += 0.05f
                    }
                    vy = 0f
                }
            }
            onGround = collides(world, nx, ny - 0.08f, nz)
            fallPeakY = ny
        } else {
            val wasOnGround = state.onGround
            fallPeakY = if (wasOnGround) ny else maxOf(fallPeakY, ny)

            if (inWater || inLava) {
                vy = if (jumpPressed) 3.8f else (vy - 5.5f * clampedDt).coerceAtLeast(-2.2f)
                fallPeakY = ny
            } else {
                if (jumpPressed && onGround) {
                    vy = JUMP_VELOCITY
                    onGround = false
                    fallPeakY = ny
                }
                vy += GRAVITY * clampedDt
            }
            val tryY = ny + vy * clampedDt

            if (vy <= 0f) {
                if (collides(world, nx, tryY, nz)) {
                    ny = floor(ny.toDouble()).toFloat() + 0.001f
                    while (collides(world, nx, ny, nz) && ny < WORLD_MAX_Y + 2f) {
                        ny += 0.1f
                    }
                    val dropDistance = fallPeakY - ny
                    if (!wasOnGround && !inWater && dropDistance > 3.2f) {
                        fallDamage = ((dropDistance - 3.0f) * 2.0f).toInt().coerceAtLeast(1)
                    }
                    vy = 0f
                    onGround = true
                    fallPeakY = ny
                } else {
                    ny = tryY
                    onGround = false
                    if (inWater || inLava) fallPeakY = ny
                }
            } else {
                if (!collides(world, nx, tryY, nz)) {
                    ny = tryY
                    fallPeakY = maxOf(fallPeakY, ny)
                } else {
                    vy = 0f
                }
            }
            if (ny < -4f) {
                val safeY = world.findSurfaceY(0, 0) + 1.2f
                return state.copy(
                    x = 0.5f,
                    y = safeY,
                    z = 2.5f,
                    vy = 0f,
                    onGround = false,
                    fallPeakY = safeY,
                    lastFallDamage = 8,
                    isInWater = false,
                    eyeInWater = false,
                    isInLava = false
                )
            }
        }

        val eyeInWater = world.getBlock(
            floor(nx.toDouble()).toInt(),
            floor((ny + EYE_HEIGHT - 0.15f).toDouble()).toInt(),
            floor(nz.toDouble()).toInt()
        ) == BlockType.WATER

        val bodyInLava = inLava || world.getBlock(
            floor(nx.toDouble()).toInt(),
            floor((ny + 0.5f).toDouble()).toInt(),
            floor(nz.toDouble()).toInt()
        ) == BlockType.LAVA

        return state.copy(
            x = nx,
            y = ny,
            z = nz,
            vy = vy,
            onGround = onGround,
            fallPeakY = fallPeakY,
            lastFallDamage = fallDamage,
            isInWater = eyeInWater || inWater,
            eyeInWater = eyeInWater,
            isInLava = bodyInLava
        )
    }

    fun collides(world: VoxelWorld, px: Float, py: Float, pz: Float): Boolean {
        val minX = floor((px - PLAYER_HALF_WIDTH).toDouble()).toInt()
        val maxX = floor((px + PLAYER_HALF_WIDTH).toDouble()).toInt()
        val minY = floor(py.toDouble()).toInt()
        val maxY = floor((py + PLAYER_HEIGHT - 0.05f).toDouble()).toInt()
        val minZ = floor((pz - PLAYER_HALF_WIDTH).toDouble()).toInt()
        val maxZ = floor((pz + PLAYER_HALF_WIDTH).toDouble()).toInt()
        for (x in minX..maxX) {
            for (y in minY..maxY) {
                for (z in minZ..maxZ) {
                    if (world.getBlock(x, y, z).isSolid) return true
                }
            }
        }
        return false
    }

    /**
     * Precise stepping raycast from eye position along look vector to target solid blocks and foliage.
     */
    fun raycast(
        world: VoxelWorld,
        originX: Float,
        originY: Float,
        originZ: Float,
        yaw: Float,
        pitch: Float,
        maxDistance: Float = 6.5f
    ): RaycastHit? {
        val cosPitch = cos(pitch)
        val dirX = -sin(yaw) * cosPitch
        val dirY = sin(pitch)
        val dirZ = -cos(yaw) * cosPitch

        var lastX = floor(originX.toDouble()).toInt()
        var lastY = floor(originY.toDouble()).toInt()
        var lastZ = floor(originZ.toDouble()).toInt()

        val step = 0.06f
        var d = 0.15f
        while (d <= maxDistance) {
            val px = originX + dirX * d
            val py = originY + dirY * d
            val pz = originZ + dirZ * d
            val bx = floor(px.toDouble()).toInt()
            val by = floor(py.toDouble()).toInt()
            val bz = floor(pz.toDouble()).toInt()

            if (bx != lastX || by != lastY || bz != lastZ) {
                val block = world.getBlock(bx, by, bz)
                if (block.id != 0 && block != BlockType.WATER && block != BlockType.LAVA) {
                    return RaycastHit(
                        blockX = bx,
                        blockY = by,
                        blockZ = bz,
                        adjacentX = lastX,
                        adjacentY = lastY,
                        adjacentZ = lastZ,
                        distance = d
                    )
                }
                lastX = bx
                lastY = by
                lastZ = bz
            }
            d += step
        }
        return null
    }
}
