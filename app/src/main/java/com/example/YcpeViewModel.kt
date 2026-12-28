package com.example

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppScreen
import com.example.data.BlockType
import com.example.data.CraftingRecipe
import com.example.data.Difficulty
import com.example.data.FoodType
import com.example.data.GameMode
import com.example.data.GameSettings
import com.example.data.HotbarSlot
import com.example.data.SavedWorld
import com.example.data.ToolType
import com.example.data.WorldRepository
import com.example.engine.LootDropTable
import com.example.engine.MobKind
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

data class SummonRequest(
    val nonce: Int,
    val kind: MobKind
)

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

    private val _inventoryCraftingTab = MutableStateFlow(false)
    val inventoryCraftingTab: StateFlow<Boolean> = _inventoryCraftingTab.asStateFlow()

    private val _showCommands = MutableStateFlow(false)
    val showCommands: StateFlow<Boolean> = _showCommands.asStateFlow()

    private val _isRaining = MutableStateFlow(false)
    val isRaining: StateFlow<Boolean> = _isRaining.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _deathReason = MutableStateFlow("Fell from a high place.")
    val deathReason: StateFlow<String> = _deathReason.asStateFlow()

    private val _summonRequest = MutableStateFlow<SummonRequest?>(null)
    val summonRequest: StateFlow<SummonRequest?> = _summonRequest.asStateFlow()
    private var summonCounter = 0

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
        _hotbar.value = defaultHotbar()
        _selectedSlot.value = 0
        _showInventory.value = false
        _inventoryCraftingTab.value = false
        _showCommands.value = false
        _isRaining.value = false
        _statusMessage.value = null
        _deathReason.value = "Fell from a high place."
        _summonRequest.value = null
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

    fun openInventory(craftingTab: Boolean = false) {
        soundManager.playClick()
        _inventoryCraftingTab.value = craftingTab
        _showInventory.value = true
    }

    fun closeInventory() {
        soundManager.playClick()
        _showInventory.value = false
    }

    fun equipBlockInActiveSlot(block: BlockType, count: Int = 64) {
        soundManager.playClick()
        val list = _hotbar.value.toMutableList()
        val targetSlot = _selectedSlot.value.coerceIn(0, 7)
        list[targetSlot] = HotbarSlot.Block(block, count)
        _hotbar.value = list
        _showInventory.value = false
        showTransientStatus("Equipped ${block.displayName}")
    }

    fun equipToolInActiveSlot(tool: ToolType) {
        soundManager.playClick()
        val list = _hotbar.value.toMutableList()
        val targetSlot = _selectedSlot.value.coerceIn(0, 7)
        list[targetSlot] = HotbarSlot.Tool(tool)
        _hotbar.value = list
        _showInventory.value = false
        showTransientStatus("Equipped ${tool.displayName}")
    }

    fun equipFoodInActiveSlot(food: FoodType, count: Int = 8) {
        soundManager.playClick()
        val list = _hotbar.value.toMutableList()
        val targetSlot = _selectedSlot.value.coerceIn(0, 7)
        list[targetSlot] = HotbarSlot.Food(food, count)
        _hotbar.value = list
        _showInventory.value = false
        showTransientStatus("Equipped ${food.displayName}")
    }

    fun craftRecipe(recipe: CraftingRecipe) {
        val w = _activeWorld.value ?: return
        val list = _hotbar.value.toMutableList()
        val isCreative = w.gameMode == GameMode.CREATIVE

        if (!isCreative) {
            // Verify all ingredients
            for (ing in recipe.ingredients) {
                val owned = if (ing.block != null) {
                    (0..7).sumOf { idx ->
                        val s = list[idx]
                        if (s is HotbarSlot.Block && s.blockType == ing.block) s.count else 0
                    }
                } else if (ing.food != null) {
                    (0..7).sumOf { idx ->
                        val s = list[idx]
                        if (s is HotbarSlot.Food && s.foodType == ing.food) s.count else 0
                    }
                } else 0
                if (owned < ing.count) {
                    showTransientStatus("Need ${ing.count}x ${ing.label}")
                    return
                }
            }
            // Deduct ingredients
            for (ing in recipe.ingredients) {
                var remaining = ing.count
                for (idx in 0..7) {
                    if (remaining <= 0) break
                    val s = list[idx]
                    if (ing.block != null && s is HotbarSlot.Block && s.blockType == ing.block && s.count > 0) {
                        val take = minOf(remaining, s.count)
                        val left = s.count - take
                        list[idx] = if (left > 0) s.copy(count = left) else HotbarSlot.Empty
                        remaining -= take
                    } else if (ing.food != null && s is HotbarSlot.Food && s.foodType == ing.food && s.count > 0) {
                        val take = minOf(remaining, s.count)
                        val left = s.count - take
                        list[idx] = if (left > 0) s.copy(count = left) else HotbarSlot.Empty
                        remaining -= take
                    }
                }
            }
        }

        // Grant output safely without silently overwriting unrelated items
        val targetSlot = _selectedSlot.value.coerceIn(0, 7)
        val granted = when {
            recipe.outputBlock != null -> addBlockToHotbarSafe(list, recipe.outputBlock, recipe.outputCount) >= recipe.outputCount
            recipe.outputFood != null -> addFoodToHotbarSafe(list, recipe.outputFood, recipe.outputCount) >= recipe.outputCount
            recipe.outputTool != null -> {
                val emptyIdx = (0..7).firstOrNull { list[it] is HotbarSlot.Empty }
                if (emptyIdx != null) {
                    list[emptyIdx] = HotbarSlot.Tool(recipe.outputTool)
                } else {
                    list[targetSlot] = HotbarSlot.Tool(recipe.outputTool)
                }
                true
            }
            else -> false
        }
        if (!granted) {
            showTransientStatus("Inventory full!")
            return
        }
        _hotbar.value = list
        soundManager.playCraft()
        awardXp(5)
        showTransientStatus("Crafted ${recipe.title}!")
    }

    /**
     * Adds a picked-up dropped block to the hotbar in Survival (never overwriting unrelated items).
     * Returns how many items were actually collected (in Creative, returns full count visually).
     */
    fun collectDroppedBlock(block: BlockType, count: Int, sourceBlock: BlockType? = null): Int {
        val w = _activeWorld.value ?: return 0
        if (w.gameMode != GameMode.SURVIVAL) {
            val xp = LootDropTable.xpForBlock(sourceBlock)
            if (xp > 0) awardXp(xp)
            return count
        }

        val list = _hotbar.value.toMutableList()
        val added = addBlockToHotbarSafe(list, block, count)
        if (added > 0) {
            _hotbar.value = list
            val xp = LootDropTable.xpForBlock(sourceBlock)
            if (xp > 0) awardXp(xp)
            val xpSuffix = if (xp > 1) " · +$xp XP" else ""
            showTransientStatus("+$added ${block.displayName}$xpSuffix")
        } else if (_statusMessage.value != "Inventory full!") {
            showTransientStatus("Inventory full!")
        }
        return added
    }

    /**
     * Adds a picked-up dropped food item to the hotbar in Survival (never overwriting unrelated items).
     * Returns how many items were actually collected.
     */
    fun collectDroppedFood(food: FoodType, count: Int): Int {
        val w = _activeWorld.value ?: return 0
        if (w.gameMode != GameMode.SURVIVAL) return count

        val list = _hotbar.value.toMutableList()
        val added = addFoodToHotbarSafe(list, food, count)
        if (added > 0) {
            _hotbar.value = list
            showTransientStatus("+$added ${food.displayName}")
        } else if (_statusMessage.value != "Inventory full!") {
            showTransientStatus("Inventory full!")
        }
        return added
    }

    private fun addBlockToHotbarSafe(list: MutableList<HotbarSlot>, block: BlockType, amount: Int): Int {
        var remaining = amount
        // 1. Top up existing matching stacks below 99
        for (idx in 0..7) {
            if (remaining <= 0) break
            val s = list[idx]
            if (s is HotbarSlot.Block && s.blockType == block && s.count in 1 until 99) {
                val space = 99 - s.count
                val put = minOf(remaining, space)
                list[idx] = s.copy(count = s.count + put)
                remaining -= put
            }
        }
        // 2. Fill empty or depleted slots
        for (idx in 0..7) {
            if (remaining <= 0) break
            val s = list[idx]
            if (s is HotbarSlot.Empty || (s is HotbarSlot.Block && s.count <= 0)) {
                val put = minOf(remaining, 99)
                list[idx] = HotbarSlot.Block(block, put)
                remaining -= put
            }
        }
        return amount - remaining
    }

    fun consumePlacedBlock() {
        val w = _activeWorld.value ?: return
        if (w.gameMode != GameMode.SURVIVAL) return
        val idx = _selectedSlot.value.coerceIn(0, 7)
        val list = _hotbar.value.toMutableList()
        val slot = list[idx]
        if (slot is HotbarSlot.Block) {
            val remaining = (slot.count - 1).coerceAtLeast(0)
            list[idx] = if (remaining > 0) slot.copy(count = remaining) else HotbarSlot.Empty
            _hotbar.value = list
        }
    }

    fun eatActiveFood() {
        val w = _activeWorld.value ?: return
        val idx = _selectedSlot.value.coerceIn(0, 7)
        val list = _hotbar.value.toMutableList()
        val slot = list[idx] as? HotbarSlot.Food ?: return
        if (slot.count <= 0) return

        if (w.gameMode == GameMode.SURVIVAL && w.hunger >= 20 && w.health >= 20) {
            showTransientStatus("Hunger already full")
            return
        }

        soundManager.playEat()
        val nextHunger = (w.hunger + slot.foodType.hungerRestore).coerceAtMost(20)
        val nextHealth = (w.health + slot.foodType.healthRestore).coerceAtMost(20)
        _activeWorld.value = w.copy(hunger = nextHunger, health = nextHealth)
        if (w.gameMode == GameMode.SURVIVAL) {
            val remaining = (slot.count - 1).coerceAtLeast(0)
            list[idx] = if (remaining > 0) slot.copy(count = remaining) else HotbarSlot.Empty
            _hotbar.value = list
        }
        showTransientStatus("Ate ${slot.foodType.displayName}")
    }

    fun sleepInBed() {
        val w = _activeWorld.value ?: return
        soundManager.playWorldReady()
        val nextDay = if (!w.isDay) w.dayCount + 1 else w.dayCount
        _activeWorld.value = w.copy(
            isDay = true,
            dayCount = nextDay,
            health = 20
        )
        _isRaining.value = false
        showTransientStatus(if (!w.isDay) "Slept till Day $nextDay!" else "Rested in Bed · HP Full")
    }

    fun onMobKilled(kind: MobKind) {
        val xp = if (kind.isHostile) 12 else 5
        awardXp(xp)
        showTransientStatus("Defeated ${kind.displayName} · +$xp XP")
    }

    private fun addFoodToHotbarSafe(list: MutableList<HotbarSlot>, food: FoodType, amount: Int): Int {
        var remaining = amount
        for (idx in 0..7) {
            if (remaining <= 0) break
            val s = list[idx]
            if (s is HotbarSlot.Food && s.foodType == food && s.count in 1 until 64) {
                val space = 64 - s.count
                val put = minOf(remaining, space)
                list[idx] = s.copy(count = s.count + put)
                remaining -= put
            }
        }
        for (idx in 0..7) {
            if (remaining <= 0) break
            val s = list[idx]
            if (s is HotbarSlot.Empty || (s is HotbarSlot.Food && s.count <= 0)) {
                val put = minOf(remaining, 64)
                list[idx] = HotbarSlot.Food(food, put)
                remaining -= put
            }
        }
        return amount - remaining
    }

    private fun awardXp(points: Int) {
        val w = _activeWorld.value ?: return
        _activeWorld.value = w.copy(xpPoints = (w.xpPoints + points).coerceAtMost(9999))
    }

    fun onHungerTick() {
        val w = _activeWorld.value ?: return
        if (w.gameMode != GameMode.SURVIVAL || w.difficulty == Difficulty.PEACEFUL) return
        if (w.hunger >= 18 && w.health < 20) {
            _activeWorld.value = w.copy(
                health = (w.health + 1).coerceAtMost(20),
                hunger = (w.hunger - 1).coerceAtLeast(0)
            )
        } else if (w.hunger > 0) {
            _activeWorld.value = w.copy(hunger = (w.hunger - 1).coerceAtLeast(0))
        } else if (w.difficulty == Difficulty.HARD && w.health > 1) {
            applyDamage(1, "Starved in Survival mode.")
        }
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

    fun setDayNight(isDay: Boolean) {
        val w = _activeWorld.value ?: return
        if (w.isDay == isDay) return
        _activeWorld.value = w.copy(
            isDay = isDay,
            dayCount = if (isDay) w.dayCount + 1 else w.dayCount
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
        if (nextMode == GameMode.SURVIVAL) {
            _hotbar.value = emptySurvivalHotbar()
            showTransientStatus("Switched to Survival · Inventory cleared")
        }
    }

    fun applyDamage(amount: Int, reason: String = "Fell from a high place.") {
        if (amount <= 0) return
        val w = _activeWorld.value ?: return
        if (w.gameMode != GameMode.SURVIVAL || w.difficulty == Difficulty.PEACEFUL) return
        val nextHealth = (w.health - amount).coerceAtLeast(0)
        soundManager.playHurt()
        _deathReason.value = reason
        _activeWorld.value = w.copy(health = nextHealth)
    }

    fun respawnPlayer() {
        soundManager.playClick()
        val w = _activeWorld.value ?: return
        val vWorld = _voxelWorld.value ?: return
        val safeY = vWorld.findSurfaceY(0, 4) + 1.2f
        _activeWorld.value = w.copy(health = 20, hunger = 20)
        _deathReason.value = "Fell from a high place."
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

    fun acknowledgeSummon() {
        _summonRequest.value = null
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
            cmd.contains("weather rain") -> {
                _isRaining.value = true
                "Weather: Rain"
            }
            cmd.contains("weather clear") -> {
                _isRaining.value = false
                "Weather: Clear"
            }
            cmd.contains("gamemode creative") -> {
                _activeWorld.value = w.copy(gameMode = GameMode.CREATIVE)
                "Mode: Creative"
            }
            cmd.contains("gamemode survival") -> {
                _activeWorld.value = w.copy(gameMode = GameMode.SURVIVAL)
                _hotbar.value = emptySurvivalHotbar()
                "Mode: Survival · Inventory cleared"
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
            cmd.startsWith("/summon") -> {
                val kind = when {
                    cmd.contains("pig") -> MobKind.PIG
                    cmd.contains("cow") -> MobKind.COW
                    cmd.contains("sheep") -> MobKind.SHEEP
                    cmd.contains("chicken") -> MobKind.CHICKEN
                    cmd.contains("zombie") -> MobKind.ZOMBIE
                    cmd.contains("creeper") -> MobKind.CREEPER
                    cmd.contains("skeleton") -> MobKind.SKELETON
                    cmd.contains("spider") -> MobKind.SPIDER
                    else -> null
                }
                if (kind != null) {
                    summonCounter++
                    _summonRequest.value = SummonRequest(summonCounter, kind)
                    "Summoned ${kind.displayName}"
                } else {
                    "Try: /summon pig|cow|sheep|chicken|zombie|creeper|skeleton|spider"
                }
            }
            cmd.startsWith("/give") -> {
                when {
                    cmd.contains("engine") -> {
                        equipBlockInActiveSlot(BlockType.REDSTONE_ENGINE, 4)
                        "Gave 4 Redstone Engines"
                    }
                    cmd.contains("lamp") -> {
                        equipBlockInActiveSlot(BlockType.REDSTONE_LAMP, 8)
                        "Gave 8 Redstone Lamps"
                    }
                    cmd.contains("redstone_block") -> {
                        equipBlockInActiveSlot(BlockType.REDSTONE_BLOCK, 8)
                        "Gave 8 Redstone Blocks"
                    }
                    cmd.contains("redstone_torch") -> {
                        equipBlockInActiveSlot(BlockType.REDSTONE_TORCH, 8)
                        "Gave 8 Redstone Torches"
                    }
                    cmd.contains("redstone") -> {
                        equipBlockInActiveSlot(BlockType.REDSTONE_WIRE, 32)
                        "Gave 32 Redstone Dust"
                    }
                    cmd.contains("lever") -> {
                        equipBlockInActiveSlot(BlockType.LEVER, 8)
                        "Gave 8 Levers"
                    }
                    cmd.contains("piston") -> {
                        equipBlockInActiveSlot(BlockType.PISTON, 8)
                        "Gave 8 Pistons"
                    }
                    cmd.contains("bow") -> {
                        equipToolInActiveSlot(ToolType.BOW)
                        "Gave Bow & Arrows"
                    }
                    cmd.contains("golden") -> {
                        equipFoodInActiveSlot(FoodType.GOLDEN_APPLE, 4)
                        "Gave 4 Golden Apples"
                    }
                    cmd.contains("tnt") -> {
                        equipBlockInActiveSlot(BlockType.TNT, 16)
                        "Gave 16 TNT"
                    }
                    cmd.contains("glow") -> {
                        equipBlockInActiveSlot(BlockType.GLOWSTONE, 16)
                        "Gave 16 Glowstone"
                    }
                    cmd.contains("diamond") -> {
                        equipBlockInActiveSlot(BlockType.DIAMOND_ORE, 16)
                        "Gave 16 Diamond Ore"
                    }
                    cmd.contains("bed") -> {
                        equipBlockInActiveSlot(BlockType.BED, 2)
                        "Gave 2 Red Beds"
                    }
                    cmd.contains("furnace") -> {
                        equipBlockInActiveSlot(BlockType.FURNACE, 4)
                        "Gave 4 Furnaces"
                    }
                    cmd.contains("chest") -> {
                        equipBlockInActiveSlot(BlockType.CHEST, 4)
                        "Gave 4 Chests"
                    }
                    cmd.contains("craft") -> {
                        equipBlockInActiveSlot(BlockType.CRAFTING_TABLE, 4)
                        "Gave 4 Crafting Tables"
                    }
                    cmd.contains("steak") || cmd.contains("beef") -> {
                        equipFoodInActiveSlot(FoodType.COOKED_BEEF, 12)
                        "Gave 12 Steak"
                    }
                    cmd.contains("apple") -> {
                        equipFoodInActiveSlot(FoodType.APPLE, 12)
                        "Gave 12 Apples"
                    }
                    else -> {
                        equipBlockInActiveSlot(BlockType.TORCH_BLOCK, 16)
                        "Gave 16 Glow Lanterns"
                    }
                }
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
            HotbarSlot.Block(BlockType.GRASS, 32),
            HotbarSlot.Block(BlockType.PLANKS, 24),
            HotbarSlot.Block(BlockType.TNT, 8),
            HotbarSlot.Tool(ToolType.PICKAXE),
            HotbarSlot.Tool(ToolType.SWORD),
            HotbarSlot.Tool(ToolType.BOW),
            HotbarSlot.Food(FoodType.COOKED_BEEF, 6),
            HotbarSlot.Block(BlockType.TORCH_BLOCK, 16),
            HotbarSlot.InventoryMore
        )

        private fun emptySurvivalHotbar(): List<HotbarSlot> = List(8) { HotbarSlot.Empty } + HotbarSlot.InventoryMore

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
