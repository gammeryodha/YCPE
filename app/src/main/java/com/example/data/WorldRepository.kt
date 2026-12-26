package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class WorldRepository(
    private val worldDao: WorldDao,
    private val settingsDao: SettingsDao
) {
    val worlds: Flow<List<SavedWorld>> = worldDao.observeAllWorlds().map { list ->
        list.map { it.toDomain() }
    }

    val settings: Flow<GameSettings> = settingsDao.observeSettings().map { entity ->
        entity?.toDomain() ?: GameSettings()
    }

    suspend fun removeLegacySeededWorlds() {
        listOf(
            "world-survival-valley",
            "world-yodhas-castle",
            "world-skyblock-island"
        ).forEach { seededId ->
            worldDao.deleteWorld(seededId)
        }
    }

    suspend fun createWorld(
        name: String,
        seedInput: String,
        gameMode: GameMode,
        difficulty: Difficulty,
        commandsEnabled: Boolean
    ): SavedWorld {
        val cleanName = name.trim().ifEmpty { "My World" }
        val cleanSeed = seedInput.trim().ifEmpty {
            val a = (1000..9999).random()
            val b = (100000..999999).random()
            "$a-$b"
        }
        val world = SavedWorld(
            id = "world-${UUID.randomUUID()}",
            name = cleanName,
            seed = cleanSeed,
            gameMode = gameMode,
            difficulty = difficulty,
            commandsEnabled = commandsEnabled,
            template = if (gameMode == GameMode.CREATIVE) WorldTemplate.PLAINS else WorldTemplate.VALLEY,
            lastPlayedEpochMs = System.currentTimeMillis(),
            sizeMb = 4.6f,
            dayCount = 1,
            isDay = true,
            playerX = 0.5f,
            playerY = 6.2f,
            playerZ = 6.8f,
            playerYaw = 0f,
            playerPitch = -0.14f,
            health = 20,
            hunger = 20,
            modifiedBlocksRaw = ""
        )
        worldDao.upsertWorld(world.toEntity())
        return world
    }

    suspend fun saveWorld(world: SavedWorld, blockDeltaCount: Int) {
        val updatedSize = (world.sizeMb + (blockDeltaCount * 0.01f)).coerceAtLeast(world.sizeMb)
        val updated = world.copy(
            lastPlayedEpochMs = System.currentTimeMillis(),
            sizeMb = ((updatedSize * 10f).toInt() / 10f)
        )
        worldDao.upsertWorld(updated.toEntity())
    }

    suspend fun deleteWorld(id: String) {
        worldDao.deleteWorld(id)
    }

    suspend fun saveSettings(settings: GameSettings) {
        settingsDao.upsertSettings(
            SettingsEntity(
                id = 1,
                soundEnabled = settings.soundEnabled,
                renderDistance = settings.renderDistance,
                touchSensitivity = settings.touchSensitivity,
                showCoordinates = settings.showCoordinates,
                autoJump = settings.autoJump
            )
        )
    }

    private fun WorldEntity.toDomain(): SavedWorld = SavedWorld(
        id = id,
        name = name,
        seed = seed,
        gameMode = runCatching { GameMode.valueOf(gameMode) }.getOrDefault(GameMode.SURVIVAL),
        difficulty = runCatching { Difficulty.valueOf(difficulty) }.getOrDefault(Difficulty.NORMAL),
        commandsEnabled = commandsEnabled,
        template = WorldTemplate.entries.find { it.id == template } ?: WorldTemplate.VALLEY,
        lastPlayedEpochMs = lastPlayedEpochMs,
        sizeMb = sizeMb,
        dayCount = dayCount,
        isDay = isDay,
        playerX = playerX,
        playerY = playerY,
        playerZ = playerZ,
        playerYaw = playerYaw,
        playerPitch = playerPitch,
        health = health,
        hunger = hunger,
        modifiedBlocksRaw = modifiedBlocksRaw
    )

    private fun SavedWorld.toEntity(): WorldEntity = WorldEntity(
        id = id,
        name = name,
        seed = seed,
        gameMode = gameMode.name,
        difficulty = difficulty.name,
        commandsEnabled = commandsEnabled,
        template = template.id,
        lastPlayedEpochMs = lastPlayedEpochMs,
        sizeMb = sizeMb,
        dayCount = dayCount,
        isDay = isDay,
        playerX = playerX,
        playerY = playerY,
        playerZ = playerZ,
        playerYaw = playerYaw,
        playerPitch = playerPitch,
        health = health,
        hunger = hunger,
        modifiedBlocksRaw = modifiedBlocksRaw
    )

    private fun SettingsEntity.toDomain(): GameSettings = GameSettings(
        soundEnabled = soundEnabled,
        renderDistance = renderDistance,
        touchSensitivity = touchSensitivity,
        showCoordinates = showCoordinates,
        autoJump = autoJump
    )
}
