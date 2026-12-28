package com.example.engine

import androidx.compose.ui.graphics.Color
import com.example.data.BlockType
import com.example.data.Difficulty
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class MobKind(
    val displayName: String,
    val isHostile: Boolean,
    val maxHealth: Int,
    val moveSpeed: Float,
    val hitRadius: Float,
    val height: Float
) {
    PIG("Pig", false, 10, 1.55f, 0.45f, 0.95f),
    COW("Cow", false, 12, 1.35f, 0.52f, 1.35f),
    SHEEP("Sheep", false, 10, 1.45f, 0.48f, 1.15f),
    CHICKEN("Chicken", false, 6, 1.75f, 0.36f, 0.78f),
    ZOMBIE("Zombie", true, 20, 2.05f, 0.46f, 1.85f),
    CREEPER("Creeper", true, 18, 1.95f, 0.46f, 1.65f),
    SKELETON("Skeleton", true, 18, 1.85f, 0.45f, 1.85f),
    SPIDER("Spider", true, 14, 2.45f, 0.60f, 0.92f)
}

data class MobEntity(
    val id: Int,
    val kind: MobKind,
    val x: Float,
    val y: Float,
    val z: Float,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val vz: Float = 0f,
    val yaw: Float = 0f,
    val health: Int = kind.maxHealth,
    val walkPhase: Float = 0f,
    val hurtTimer: Float = 0f,
    val attackCooldown: Float = 0f,
    val aiTimer: Float = 1.5f,
    val wanderYaw: Float = 0f,
    val isMoving: Boolean = false,
    val fuseTimer: Float = 0f // Creeper hiss fuse (0..1.35s)
)

data class MobProjectile(
    val x: Float,
    val y: Float,
    val z: Float,
    val vx: Float,
    val vy: Float,
    val vz: Float,
    val life: Float = 3.0f,
    val fromPlayer: Boolean = false
)

data class MobRaycastHit(
    val mobId: Int,
    val kind: MobKind,
    val distance: Float
)

data class KilledMobEvent(
    val kind: MobKind,
    val x: Float,
    val y: Float,
    val z: Float
)

data class MobStepEvents(
    val playerDamage: Int = 0,
    val knockbackX: Float = 0f,
    val knockbackZ: Float = 0f,
    val creeperHissed: Boolean = false,
    val mobHitByArrow: Boolean = false,
    val killedMobs: List<KilledMobEvent> = emptyList(),
    val explosions: List<Triple<Int, Int, Int>> = emptyList(),
    val particles: List<BlockParticle> = emptyList()
)

object MobEngine {
    private var nextMobId = 1

    fun spawnInitialMobs(world: VoxelWorld, difficulty: Difficulty): List<MobEntity> {
        val list = mutableListOf<MobEntity>()
        val rng = Random(world.seed.hashCode() + 911)
        val passiveKinds = listOf(MobKind.PIG, MobKind.COW, MobKind.SHEEP, MobKind.CHICKEN)

        // Spawn 7 friendly animals across valid grass/sand surface spots
        var attempts = 0
        while (list.size < 7 && attempts < 95) {
            attempts++
            val mx = rng.nextInt(WORLD_MIN_X + 3, WORLD_MAX_X - 2) + 0.5f
            val mz = rng.nextInt(WORLD_MIN_Z + 3, WORLD_MAX_Z - 2) + 0.5f
            if (mx * mx + (mz - 5f) * (mz - 5f) < 9f) continue
            val groundY = world.findSurfaceY(floor(mx.toDouble()).toInt(), floor(mz.toDouble()).toInt())
            val groundBlock = world.getBlock(floor(mx.toDouble()).toInt(), groundY, floor(mz.toDouble()).toInt())
            if (groundBlock == BlockType.GRASS || groundBlock == BlockType.SAND || groundBlock == BlockType.PLANKS) {
                val kind = passiveKinds[list.size % passiveKinds.size]
                list.add(
                    MobEntity(
                        id = nextMobId++,
                        kind = kind,
                        x = mx,
                        y = groundY + 1.01f,
                        z = mz,
                        yaw = rng.nextFloat() * 6.28f,
                        wanderYaw = rng.nextFloat() * 6.28f,
                        aiTimer = 1.0f + rng.nextFloat() * 2.5f
                    )
                )
            }
        }

        if (difficulty != Difficulty.PEACEFUL) {
            spawnMobNearPerimeter(world, MobKind.ZOMBIE, rng)?.let { list.add(it) }
            spawnMobNearPerimeter(world, MobKind.CREEPER, rng)?.let { list.add(it) }
            spawnMobNearPerimeter(world, MobKind.SPIDER, rng)?.let { list.add(it) }
        }
        return list
    }

    fun createMob(kind: MobKind, x: Float, y: Float, z: Float): MobEntity {
        return MobEntity(
            id = nextMobId++,
            kind = kind,
            x = x,
            y = y,
            z = z,
            yaw = 0f,
            wanderYaw = 0f,
            aiTimer = 1.5f
        )
    }

    private fun spawnMobNearPerimeter(world: VoxelWorld, kind: MobKind, rng: Random): MobEntity? {
        for (i in 0..30) {
            val mx = (if (rng.nextBoolean()) 1 else -1) * rng.nextInt(7, 12) + 0.5f
            val mz = rng.nextInt(-11, -3) + 0.5f
            val bx = floor(mx.toDouble()).toInt()
            val bz = floor(mz.toDouble()).toInt()
            val gy = world.findSurfaceY(bx, bz)
            val block = world.getBlock(bx, gy, bz)
            if (block.isSolid && block != BlockType.WATER && block != BlockType.LAVA) {
                return MobEntity(
                    id = nextMobId++,
                    kind = kind,
                    x = mx,
                    y = gy + 1.01f,
                    z = mz,
                    yaw = rng.nextFloat() * 6.28f,
                    wanderYaw = rng.nextFloat() * 6.28f
                )
            }
        }
        return null
    }

    fun raycastMobs(
        mobs: List<MobEntity>,
        originX: Float,
        originY: Float,
        originZ: Float,
        yaw: Float,
        pitch: Float,
        maxDistance: Float = 5.0f
    ): MobRaycastHit? {
        val cosPitch = cos(pitch)
        val dirX = -sin(yaw) * cosPitch
        val dirY = sin(pitch)
        val dirZ = -cos(yaw) * cosPitch

        var bestHit: MobRaycastHit? = null
        var bestDist = maxDistance

        for (mob in mobs) {
            val dx = mob.x - originX
            val dy = (mob.y + mob.kind.height * 0.55f) - originY
            val dz = mob.z - originZ
            val proj = dx * dirX + dy * dirY + dz * dirZ
            if (proj <= 0.1f || proj >= bestDist) continue

            val closestX = originX + dirX * proj
            val closestY = originY + dirY * proj
            val closestZ = originZ + dirZ * proj

            val horizDistSq = (closestX - mob.x) * (closestX - mob.x) + (closestZ - mob.z) * (closestZ - mob.z)
            val inY = closestY >= mob.y - 0.15f && closestY <= mob.y + mob.kind.height + 0.25f
            if (inY && horizDistSq <= (mob.kind.hitRadius + 0.24f) * (mob.kind.hitRadius + 0.24f)) {
                bestDist = proj
                bestHit = MobRaycastHit(mob.id, mob.kind, proj)
            }
        }
        return bestHit
    }

    fun stepMobs(
        world: VoxelWorld,
        mobs: MutableList<MobEntity>,
        projectiles: MutableList<MobProjectile>,
        playerX: Float,
        playerY: Float,
        playerZ: Float,
        isDay: Boolean,
        isSurvival: Boolean,
        difficulty: Difficulty,
        dt: Float
    ): MobStepEvents {
        val cDt = dt.coerceIn(0f, 0.05f)
        val rng = Random((playerX * 100f + playerZ * 37f + mobs.size).toInt())

        // Ambient passive wildlife & hostile spawns
        val passiveCount = mobs.count { !it.kind.isHostile }
        if (passiveCount < 6 && rng.nextFloat() < cDt * 0.35f) {
            val kind = listOf(MobKind.PIG, MobKind.COW, MobKind.SHEEP, MobKind.CHICKEN)[rng.nextInt(4)]
            val mx = rng.nextInt(WORLD_MIN_X + 3, WORLD_MAX_X - 2) + 0.5f
            val mz = rng.nextInt(WORLD_MIN_Z + 3, WORLD_MAX_Z - 2) + 0.5f
            val gy = world.findSurfaceY(floor(mx.toDouble()).toInt(), floor(mz.toDouble()).toInt())
            if (world.getBlock(floor(mx.toDouble()).toInt(), gy, floor(mz.toDouble()).toInt()) == BlockType.GRASS) {
                mobs.add(createMob(kind, mx, gy + 1.01f, mz))
            }
        }

        val hostileCap = when {
            difficulty == Difficulty.PEACEFUL -> 0
            isDay -> 3
            difficulty == Difficulty.HARD -> 7
            else -> 5
        }
        if (difficulty == Difficulty.PEACEFUL) {
            mobs.removeAll { it.kind.isHostile }
        } else if (mobs.count { it.kind.isHostile } < hostileCap && rng.nextFloat() < cDt * (if (isDay) 0.14f else 0.58f)) {
            val hostiles = listOf(MobKind.ZOMBIE, MobKind.CREEPER, MobKind.SKELETON, MobKind.SPIDER)
            spawnMobNearPerimeter(world, hostiles[rng.nextInt(hostiles.size)], rng)?.let { candidate ->
                val distSq = (candidate.x - playerX) * (candidate.x - playerX) + (candidate.z - playerZ) * (candidate.z - playerZ)
                if (distSq > 36f) mobs.add(candidate)
            }
        }

        var playerDmg = 0
        var kbX = 0f
        var kbZ = 0f
        var creeperHissed = false
        var mobHitByArrow = false
        val killedMobs = mutableListOf<KilledMobEvent>()
        val explosions = mutableListOf<Triple<Int, Int, Int>>()
        val spawnedParticles = mutableListOf<BlockParticle>()

        val diffMultiplier = when (difficulty) {
            Difficulty.PEACEFUL -> 0f
            Difficulty.EASY -> 0.7f
            Difficulty.NORMAL -> 1.0f
            Difficulty.HARD -> 1.4f
        }

        val iter = mobs.listIterator()
        while (iter.hasNext()) {
            var mob = iter.next()
            val hurtTimer = (mob.hurtTimer - cDt).coerceAtLeast(0f)
            val atkCd = (mob.attackCooldown - cDt).coerceAtLeast(0f)
            var aiTimer = mob.aiTimer - cDt
            var wanderYaw = mob.wanderYaw

            val toPx = playerX - mob.x
            val toPy = playerY - mob.y
            val toPz = playerZ - mob.z
            val distHoriz = sqrt(toPx * toPx + toPz * toPz)
            val distTotal = sqrt(toPx * toPx + toPy * toPy + toPz * toPz)

            var wishSpeed = 0f
            var targetYaw = mob.yaw
            var fuseTimer = mob.fuseTimer
            var vy = mob.vy

            if (mob.kind.isHostile && isSurvival && difficulty != Difficulty.PEACEFUL && distTotal < 14f) {
                val lookAtPlayerYaw = atan2(-toPx, -toPz)
                targetYaw = lookAtPlayerYaw

                when (mob.kind) {
                    MobKind.ZOMBIE, MobKind.SPIDER -> {
                        if (distHoriz > 1.05f) {
                            wishSpeed = mob.kind.moveSpeed
                            if (mob.kind == MobKind.SPIDER && distHoriz < 3.6f && rng.nextFloat() < cDt * 1.6f && vy == 0f) {
                                // Spider pounce leap!
                                vy = 4.6f
                            }
                        } else if (atkCd <= 0f && abs(toPy) < 1.8f) {
                            playerDmg += ((if (mob.kind == MobKind.SPIDER) 2.5f else 3f) * diffMultiplier).toInt().coerceAtLeast(1)
                            val inv = 1f / distHoriz.coerceAtLeast(0.1f)
                            kbX += toPx * inv * 3.8f
                            kbZ += toPz * inv * 3.8f
                            mob = mob.copy(attackCooldown = if (mob.kind == MobKind.SPIDER) 0.9f else 1.1f)
                        }
                    }
                    MobKind.CREEPER -> {
                        if (distTotal < 2.65f) {
                            if (fuseTimer == 0f) creeperHissed = true
                            fuseTimer += cDt
                            wishSpeed = 0.25f
                            if (fuseTimer >= 1.35f) {
                                val ex = floor(mob.x.toDouble()).toInt()
                                val ey = floor(mob.y.toDouble()).toInt()
                                val ez = floor(mob.z.toDouble()).toInt()
                                explosions.add(Triple(ex, ey, ez))
                                val blastDmg = ((1f - (distTotal / 5.5f)).coerceAtLeast(0f) * 12f * diffMultiplier).toInt()
                                playerDmg += blastDmg
                                val inv = 1f / distHoriz.coerceAtLeast(0.1f)
                                kbX += toPx * inv * 6.5f
                                kbZ += toPz * inv * 6.5f
                                repeat(18) {
                                    spawnedParticles.add(
                                        BlockParticle(
                                            x = mob.x + (rng.nextFloat() - 0.5f) * 0.8f,
                                            y = mob.y + 0.8f,
                                            z = mob.z + (rng.nextFloat() - 0.5f) * 0.8f,
                                            vx = (rng.nextFloat() - 0.5f) * 6f,
                                            vy = 2f + rng.nextFloat() * 5f,
                                            vz = (rng.nextFloat() - 0.5f) * 6f,
                                            color = if (it % 2 == 0) Color(0xFFECEFF1) else Color(0xFF54B948),
                                            life = 1.1f,
                                            size = 0.14f
                                        )
                                    )
                                }
                                iter.remove()
                                continue
                            }
                        } else {
                            fuseTimer = (fuseTimer - cDt * 1.5f).coerceAtLeast(0f)
                            wishSpeed = mob.kind.moveSpeed
                        }
                    }
                    MobKind.SKELETON -> {
                        if (distHoriz > 6.5f) {
                            wishSpeed = mob.kind.moveSpeed
                        } else if (distHoriz < 3.5f) {
                            wishSpeed = -mob.kind.moveSpeed * 0.7f
                        }
                        if (atkCd <= 0f && distTotal < 12.5f) {
                            val inv = 1f / distTotal.coerceAtLeast(0.1f)
                            val arrowSpeed = 9.5f
                            projectiles.add(
                                MobProjectile(
                                    x = mob.x,
                                    y = mob.y + 1.45f,
                                    z = mob.z,
                                    vx = toPx * inv * arrowSpeed,
                                    vy = (toPy + 0.5f) * inv * arrowSpeed + 0.8f,
                                    vz = toPz * inv * arrowSpeed,
                                    fromPlayer = false
                                )
                            )
                            mob = mob.copy(attackCooldown = 2.1f)
                        }
                    }
                    else -> Unit
                }
            } else {
                fuseTimer = 0f
                if (aiTimer <= 0f) {
                    aiTimer = 1.4f + rng.nextFloat() * 2.8f
                    wanderYaw = if (rng.nextFloat() < 0.35f) Float.NaN else rng.nextFloat() * (PI.toFloat() * 2f)
                }
                if (hurtTimer > 0f && !mob.kind.isHostile) {
                    targetYaw = atan2(toPx, toPz)
                    wishSpeed = mob.kind.moveSpeed * 1.7f
                } else if (!wanderYaw.isNaN()) {
                    targetYaw = wanderYaw
                    wishSpeed = mob.kind.moveSpeed * 0.75f
                }
            }

            val moveVx = (-sin(targetYaw) * wishSpeed) + mob.vx
            val moveVz = (-cos(targetYaw) * wishSpeed) + mob.vz
            val stepX = moveVx * cDt
            val stepZ = moveVz * cDt

            var nx = mob.x
            var ny = mob.y
            var nz = mob.z

            val tryX = (nx + stepX).coerceIn(WORLD_MIN_X + 1f, WORLD_MAX_X.toFloat())
            if (!collidesMob(world, tryX, ny, nz, mob.kind)) {
                nx = tryX
            } else if (!collidesMob(world, tryX, ny + 1.05f, nz, mob.kind)) {
                nx = tryX
                ny += 1.02f
            } else {
                wanderYaw = (targetYaw + 2.1f) % (PI.toFloat() * 2f)
            }

            val tryZ = (nz + stepZ).coerceIn(WORLD_MIN_Z + 1f, WORLD_MAX_Z.toFloat())
            if (!collidesMob(world, nx, ny, tryZ, mob.kind)) {
                nz = tryZ
            } else if (!collidesMob(world, nx, ny + 1.05f, tryZ, mob.kind)) {
                nz = tryZ
                ny += 1.02f
            } else {
                wanderYaw = (targetYaw + 2.1f) % (PI.toFloat() * 2f)
            }

            vy -= 18f * cDt
            val tryY = ny + vy * cDt
            if (vy <= 0f) {
                if (collidesMob(world, nx, tryY, nz, mob.kind)) {
                    ny = floor(ny.toDouble()).toFloat() + 0.01f
                    while (collidesMob(world, nx, ny, nz, mob.kind) && ny < WORLD_MAX_Y + 2f) {
                        ny += 0.1f
                    }
                    vy = 0f
                } else {
                    ny = tryY
                }
            } else if (!collidesMob(world, nx, tryY, nz, mob.kind)) {
                ny = tryY
            } else {
                vy = 0f
            }

            if (ny < -3f) {
                iter.remove()
                continue
            }

            val moving = abs(wishSpeed) > 0.1f
            val nextWalkPhase = if (moving) mob.walkPhase + cDt * 7.5f else mob.walkPhase * 0.9f

            iter.set(
                mob.copy(
                    x = nx,
                    y = ny,
                    z = nz,
                    vx = mob.vx * 0.82f,
                    vy = vy,
                    vz = mob.vz * 0.82f,
                    yaw = targetYaw,
                    walkPhase = nextWalkPhase,
                    hurtTimer = hurtTimer,
                    attackCooldown = if (mob.attackCooldown > atkCd) mob.attackCooldown else atkCd,
                    aiTimer = aiTimer,
                    wanderYaw = wanderYaw,
                    isMoving = moving,
                    fuseTimer = fuseTimer
                )
            )
        }

        // Step flying Arrows (both Skeleton arrows and Player Bow arrows!)
        val pIter = projectiles.listIterator()
        while (pIter.hasNext()) {
            val p = pIter.next()
            val nextLife = p.life - cDt
            if (nextLife <= 0f) {
                pIter.remove()
                continue
            }
            val nx = p.x + p.vx * cDt
            val ny = p.y + p.vy * cDt
            val nz = p.z + p.vz * cDt
            val nvy = p.vy - 4.5f * cDt

            if (world.getBlock(floor(nx.toDouble()).toInt(), floor(ny.toDouble()).toInt(), floor(nz.toDouble()).toInt()).isSolid) {
                pIter.remove()
                continue
            }

            if (p.fromPlayer) {
                var hitMobIndex = -1
                for (mi in mobs.indices) {
                    val m = mobs[mi]
                    val dx = nx - m.x
                    val dz = nz - m.z
                    if (dx * dx + dz * dz <= (m.kind.hitRadius + 0.25f) * (m.kind.hitRadius + 0.25f) &&
                        ny >= m.y - 0.1f && ny <= m.y + m.kind.height + 0.25f
                    ) {
                        hitMobIndex = mi
                        break
                    }
                }
                if (hitMobIndex >= 0) {
                    val target = mobs[hitMobIndex]
                    mobHitByArrow = true
                    repeat(6) {
                        spawnedParticles.add(
                            BlockParticle(
                                x = target.x,
                                y = target.y + target.kind.height * 0.6f,
                                z = target.z,
                                vx = (rng.nextFloat() - 0.5f) * 3f,
                                vy = 1.8f + rng.nextFloat() * 1.5f,
                                vz = (rng.nextFloat() - 0.5f) * 3f,
                                color = if (target.kind.isHostile) Color(0xFF8BE867) else Color(0xFFF37165),
                                life = 0.75f,
                                size = 0.09f
                            )
                        )
                    }
                    val dmg = 6
                    if (target.health - dmg <= 0) {
                        killedMobs.add(KilledMobEvent(target.kind, target.x, target.y, target.z))
                        mobs.removeAt(hitMobIndex)
                    } else {
                        mobs[hitMobIndex] = target.copy(
                            health = target.health - dmg,
                            hurtTimer = 0.35f,
                            vx = p.vx * 0.28f,
                            vy = 2.8f,
                            vz = p.vz * 0.28f
                        )
                    }
                    pIter.remove()
                    continue
                }
            } else {
                val hitPlayer = isSurvival && difficulty != Difficulty.PEACEFUL &&
                    (nx - playerX) * (nx - playerX) + (nz - playerZ) * (nz - playerZ) < 0.45f &&
                    ny >= playerY && ny <= playerY + 1.8f
                if (hitPlayer) {
                    playerDmg += (2 * diffMultiplier).toInt().coerceAtLeast(1)
                    kbX += p.vx * 0.25f
                    kbZ += p.vz * 0.25f
                    pIter.remove()
                    continue
                }
            }
            pIter.set(p.copy(x = nx, y = ny, z = nz, vy = nvy, life = nextLife))
        }

        return MobStepEvents(
            playerDamage = playerDmg,
            knockbackX = kbX,
            knockbackZ = kbZ,
            creeperHissed = creeperHissed,
            mobHitByArrow = mobHitByArrow,
            killedMobs = killedMobs,
            explosions = explosions,
            particles = spawnedParticles
        )
    }

    private fun collidesMob(world: VoxelWorld, px: Float, py: Float, pz: Float, kind: MobKind): Boolean {
        val hw = kind.hitRadius * 0.6f
        val minX = floor((px - hw).toDouble()).toInt()
        val maxX = floor((px + hw).toDouble()).toInt()
        val minY = floor(py.toDouble()).toInt()
        val maxY = floor((py + kind.height - 0.1f).toDouble()).toInt()
        val minZ = floor((pz - hw).toDouble()).toInt()
        val maxZ = floor((pz + hw).toDouble()).toInt()
        for (x in minX..maxX) {
            for (y in minY..maxY) {
                for (z in minZ..maxZ) {
                    if (world.getBlock(x, y, z).isSolid) return true
                }
            }
        }
        return false
    }
}
