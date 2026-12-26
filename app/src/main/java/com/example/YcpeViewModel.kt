package com.example

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppScreen
import com.example.data.BlockType
import com.example.data.Difficulty
import com.example.data.GameMode
import com.example.data.GameSettings
import com.example.data.HotbarSlot
import com.example.data.SavedWorld
import com.example.data.ToolType
import com.example.data.WorldRepository
import com.example.engine.PlayerKinematics
import com.example.engine.SoundManager
import com.example.engine.VoxelWorld
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class YcpeViewModel(
    private val repository: WorldRepository,
    val soundManager: SoundManager
) : ViewModel() {

    val worlds: StateFlow<List<SavedWorld>> = repository.worlds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<GameSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GameSettings())

    private val _screen = MutableStateFlow(AppScreen.APP_LOADING)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _activeWorld = MutableStateFlow<SavedWorld?>(null)
    val activeWorld: StateFlow<SavedWorld?> = _activeWorld.asStateFlow()

    private val _voxelWorld = MutableStateFlow<VoxelWorld?>(null)
    val voxelWorld: StateFlow<VoxelWorld?> = _voxelWorld.asStateFlow()

    private val _kinematics = MutableStateFlow(
        PlayerKinematics(0.5f, 6.2f, 6.8f, 0f, 0f, -0.15f, false)
    )
    val kinematics: StateFlow<PlayerKinematics> = _kinematics.asStateFlow()

    private val _showSavedToast = MutableStateFlow(false)
    val showSavedToast: StateFlow<Boolean> = _showSavedToast.asStateFlow()

    private val _showSettings = MutableStateFlow(false)
    val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

    private val _showInventory = MutableStateFlow(false)
    val showInventory: StateFlow<Boolean> = _showInventory.asStateFlow()

    private val _showCommands = MutableStateFlow(false)
    val showCommands: StateFlow<Boolean> = _showCommands.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _teleportNonce = MutableStateFlow(0)
    val teleportNonce: StateFlow<Int> = _teleportNonce.asStateFlow()

    private val _selectedSlot = MutableStateFlow(0)
    val selectedSlot: StateFlow<Int> = _selectedSlot.asStateFlow()

    private val _hotbar = MutableStateFlow<List<HotbarSlot>>(defaultHotbar())
    val hotbar: StateFlow<List<HotbarSlot>> = _hotbar.asStateFlow()

    init {
        viewModelScope.launch {
            repository.removeLegacySeededWorlds()
        }
        viewModelScope.launch {
            settings.collect { s ->
                soundManager.enabled = s.soundEnabled
            }
        }
    }

    fun onAppLoaded() {
        _screen.value = AppScreen.MAIN_MENU
    }

    fun dismissSavedToast() {
        _showSavedToast.value = false
    }

    fun navigateToWorlds() {
        soundManager.playClick()
        _showSavedToast.value = false
        _screen.value = AppScreen.WORLDS
    }

    fun navigateToMainMenu() {
        soundManager.playClick()
        _screen.value = AppScreen.MAIN_MENU
    }

    fun navigateToCreateWorld() {
        soundManager.playClick()
        _screen.value = AppScreen.CREATE_WORLD
    }

    fun openSettings() {
        soundManager.playClick()
        _showSettings.value = true
    }

    fun closeSettings() {
        soundManager.playClick()
        _showSettings.value = false
    }

    fun updateSettings(newSettings: GameSettings) {
        soundManager.enabled = newSettings.soundEnabled
        viewModelScope.launch {
            repository.saveSettings(newSettings)
        }
    }

    fun startExistingWorld(world: SavedWorld) {
        soundManager.playClick()
        prepareWorldSession(world)
        _screen.value = AppScreen.WORLD_LOADING
    }

    fun createAndStartWorld(
        name: String,
        seed: String,
        mode: GameMode,
        difficulty: Difficulty,
        commandsEnabled: Boolean
    ) {
        soundManager.playClick()
        viewModelScope.launch {
            val world = repository.createWorld(name, seed, mode, difficulty, commandsEnabled)
            prepareWorldSession(world)
            _screen.value = AppScreen.WORLD_LOADING
        }
    }

    private fun prepareWorldSession(world: SavedWorld) {
        val vWorld = VoxelWorld(
            seed = world.seed,
            template = world.template,
            initialDeltasRaw = world.modifiedBlocksRaw
        )
        _activeWorld.value = world
        _voxelWorld.value = vWorld
        val safeY = maxOf(world.playerY, vWorld.findSurfaceY(world.playerX.toInt(), world.playerZ.toInt()) + 1.1f)
        _kinematics.value = PlayerKinematics(
            x = world.playerX,
            y = safeY,
            z = world.playerZ,
            vy = 0f,
            yaw = world.playerYaw,
            pitch = world.playerPitch,
            onGround = false
        )
        _selectedSlot.value = 0
        _showInventory.value = false
        _showCommands.value = false
        _statusMessage.value = null
    }

    fun onWorldLoaded() {
        soundManager.playWorldReady()
        _screen.value = AppScreen.GAMEPLAY
    }

    fun deleteWorld(world: SavedWorld) {
        soundManager.playClick()
        viewModelScope.launch {
            repository.deleteWorld(world.id)
        }
    }

    fun syncKinematics(k: PlayerKinematics) {
        _kinematics.value = k
    }

    fun pauseGame(k: PlayerKinematics) {
        soundManager.playClick()
        _kinematics.value = k
        _showInventory.value = false
        _showCommands.value = false
        _screen.value = AppScreen.PAUSE_MENU
    }

    fun resumeGame() {
        soundManager.playClick()
        _screen.value = AppScreen.GAMEPLAY
    }

    fun triggerSaveAndExit() {
        soundManager.playClick()
        _screen.value = AppScreen.SAVING_WORLD
    }

    suspend fun performSaveWorld() {
        val world = _activeWorld.value ?: return
        val vWorld = _voxelWorld.value ?: return
        val k = _kinematics.value
        val updated = world.copy(
            playerX = k.x,
            playerY = k.y,
            playerZ = k.z,
            playerYaw = k.yaw,
            playerPitch = k.pitch,
            modifiedBlocksRaw = vWorld.serializeDeltas()
        )
        _activeWorld.value = updated
        repository.saveWorld(updated, vWorld.getDeltaCount())
    }

    fun onSaveComplete() {
        soundManager.playWorldReady()
        _showSavedToast.value = true
        _screen.value = AppScreen.MAIN_MENU
    }

    fun selectHotbarSlot(index: Int) {
        if (index in 0..7) {
            _selectedSlot.value = index
        }
    }

    fun openInventory() {
        soundManager.playClick()
        _showInventory.value = true
    }

    fun closeInventory() {
        soundManager.playClick()
        _showInventory.value = false
    }

    fun equipBlockInActiveSlot(block: BlockType) {
        soundManager.playClick()
        val list = _hotbar.value.toMutableList()
        val targetSlot = _selectedSlot.value.coerceIn(0, 7)
        list[targetSlot] = HotbarSlot.Block(block, 64)
        _hotbar.value = list
        _showInventory.value = false
        showTransientStatus("Equipped ${block.displayName}")
    }

    fun openCommands() {
        soundManager.playClick()
        _showCommands.value = true
    }

    fun closeCommands() {
        soundManager.playClick()
        _showCommands.value = false
    }

    fun toggleDayNight() {
        soundManager.playClick()
        val w = _activeWorld.value ?: return
        val nextIsDay = !w.isDay
        _activeWorld.value = w.copy(
            isDay = nextIsDay,
            dayCount = if (nextIsDay) w.dayCount + 1 else w.dayCount
        )
    }

    fun toggleSoundQuick() {
        val current = settings.value
        updateSettings(current.copy(soundEnabled = !current.soundEnabled))
    }

    fun toggleGameModeQuick() {
        soundManager.playClick()
        val w = _activeWorld.value ?: return
        val nextMode = if (w.gameMode == GameMode.SURVIVAL) GameMode.CREATIVE else GameMode.SURVIVAL
        _activeWorld.value = w.copy(gameMode = nextMode)
    }

    fun applyDamage(amount: Int) {
        if (amount <= 0) return
        val w = _activeWorld.value ?: return
        if (w.gameMode != GameMode.SURVIVAL || w.difficulty == Difficulty.PEACEFUL) return
        val nextHealth = (w.health - amount).coerceAtLeast(0)
        soundManager.playHurt()
        _activeWorld.value = w.copy(health = nextHealth)
    }

    fun respawnPlayer() {
        soundManager.playClick()
        val w = _activeWorld.value ?: return
        val vWorld = _voxelWorld.value ?: return
        val safeY = vWorld.findSurfaceY(0, 4) + 1.2f
        _activeWorld.value = w.copy(health = 20, hunger = 20)
        _kinematics.value = _kinematics.value.copy(
            x = 0.5f,
            y = safeY,
            z = 4.5f,
            vy = 0f,
            yaw = 0f,
            pitch = -0.14f,
            onGround = false,
            fallPeakY = safeY,
            lastFallDamage = 0
        )
        _teleportNonce.value++
        showTransientStatus("Respawned at spawn")
    }

    fun executeCommand(raw: String) {
        soundManager.playClick()
        val cmd = raw.trim().lowercase()
        val w = _activeWorld.value ?: return
        val vWorld = _voxelWorld.value ?: return

        val reply = when {
            cmd.contains("time set day") || cmd == "/day" -> {
                _activeWorld.value = w.copy(isDay = true)
                "Time set to Day"
            }
            cmd.contains("time set night") || cmd == "/night" -> {
                _activeWorld.value = w.copy(isDay = false)
                "Time set to Night"
            }
            cmd.contains("gamemode creative") -> {
                _activeWorld.value = w.copy(gameMode = GameMode.CREATIVE)
                "Mode: Creative"
            }
            cmd.contains("gamemode survival") -> {
                _activeWorld.value = w.copy(gameMode = GameMode.SURVIVAL)
                "Mode: Survival"
            }
            cmd.startsWith("/heal") -> {
                _activeWorld.value = w.copy(health = 20, hunger = 20)
                "Health & Hunger restored"
            }
            cmd.startsWith("/spawn") || cmd.startsWith("/tp") -> {
                val safeY = vWorld.findSurfaceY(0, 4) + 1.2f
                _kinematics.value = _kinematics.value.copy(x = 0.5f, y = safeY, z = 4.5f, vy = 0f, yaw = 0f)
                _teleportNonce.value++
                "Teleported to spawn"
            }
            else -> "Unknown command: $raw"
        }
        _showCommands.value = false
        showTransientStatus(reply)
    }

    private fun showTransientStatus(message: String) {
        _statusMessage.value = message
        viewModelScope.launch {
            delay(2600)
            if (_statusMessage.value == message) {
                _statusMessage.value = null
            }
        }
    }

    companion object {
        private fun defaultHotbar(): List<HotbarSlot> = listOf(
            HotbarSlot.Block(BlockType.GRASS, 64),
            HotbarSlot.Block(BlockType.STONE, 64),
            HotbarSlot.Block(BlockType.PLANKS, 48),
            HotbarSlot.Block(BlockType.BRICK, 32),
            HotbarSlot.Tool(ToolType.PICKAXE),
            HotbarSlot.Tool(ToolType.SWORD),
            HotbarSlot.Block(BlockType.GLASS, 24),
            HotbarSlot.Block(BlockType.TORCH_BLOCK, 16),
            HotbarSlot.InventoryMore
        )

        fun factory(repository: WorldRepository, soundManager: SoundManager): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return YcpeViewModel(repository, soundManager) as T
                }
            }
        }
    }
}
