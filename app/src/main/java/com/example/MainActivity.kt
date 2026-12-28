package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppScreen
import com.example.ui.screens.AppLoadingScreen
import com.example.ui.screens.CommandsOverlay
import com.example.ui.screens.CreateWorldScreen
import com.example.ui.screens.GameplayHudScreen
import com.example.ui.screens.InventoryOverlay
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.PauseMenuScreen
import com.example.ui.screens.SavingWorldScreen
import com.example.ui.screens.SettingsOverlay
import com.example.ui.screens.WorldLoadingScreen
import com.example.ui.screens.WorldsScreen
import com.example.ui.theme.YcpeTheme

class MainActivity : ComponentActivity() {

    private val viewModel: YcpeViewModel by viewModels {
        val app = application as YcpeApplication
        YcpeViewModel.factory(app.worldRepository, app.soundManager)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Immersive sticky landscape game bars
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())

        setContent {
            YcpeTheme {
                val screen by viewModel.screen.collectAsStateWithLifecycle()
                val worlds by viewModel.worlds.collectAsStateWithLifecycle()
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val activeWorld by viewModel.activeWorld.collectAsStateWithLifecycle()
                val voxelWorld by viewModel.voxelWorld.collectAsStateWithLifecycle()
                val kinematics by viewModel.kinematics.collectAsStateWithLifecycle()
                val showSavedToast by viewModel.showSavedToast.collectAsStateWithLifecycle()
                val showSettings by viewModel.showSettings.collectAsStateWithLifecycle()
                val showInventory by viewModel.showInventory.collectAsStateWithLifecycle()
                val inventoryCraftingTab by viewModel.inventoryCraftingTab.collectAsStateWithLifecycle()
                val showCommands by viewModel.showCommands.collectAsStateWithLifecycle()
                val isRaining by viewModel.isRaining.collectAsStateWithLifecycle()
                val hotbar by viewModel.hotbar.collectAsStateWithLifecycle()
                val selectedSlot by viewModel.selectedSlot.collectAsStateWithLifecycle()
                val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
                val deathReason by viewModel.deathReason.collectAsStateWithLifecycle()
                val summonRequest by viewModel.summonRequest.collectAsStateWithLifecycle()
                val teleportNonce by viewModel.teleportNonce.collectAsStateWithLifecycle()

                Box(modifier = Modifier.fillMaxSize()) {
                    when (screen) {
                        AppScreen.APP_LOADING -> {
                            AppLoadingScreen(onLoaded = viewModel::onAppLoaded)
                        }

                        AppScreen.MAIN_MENU -> {
                            MainMenuScreen(
                                showSavedToast = showSavedToast,
                                onDismissSavedToast = viewModel::dismissSavedToast,
                                onPlayClick = viewModel::navigateToWorlds,
                                onSettingsClick = viewModel::openSettings
                            )
                        }

                        AppScreen.WORLDS -> {
                            WorldsScreen(
                                worlds = worlds,
                                onBack = viewModel::navigateToMainMenu,
                                onCreateWorld = viewModel::navigateToCreateWorld,
                                onPlayWorld = viewModel::startExistingWorld,
                                onDeleteWorld = viewModel::deleteWorld
                            )
                        }

                        AppScreen.CREATE_WORLD -> {
                            CreateWorldScreen(
                                onCancel = viewModel::navigateToWorlds,
                                onCreate = viewModel::createAndStartWorld
                            )
                        }

                        AppScreen.WORLD_LOADING -> {
                            WorldLoadingScreen(
                                worldName = activeWorld?.name ?: "World",
                                onLoadComplete = viewModel::onWorldLoaded
                            )
                        }

                        AppScreen.GAMEPLAY, AppScreen.PAUSE_MENU -> {
                            val currentWorld = activeWorld
                            val currentVoxel = voxelWorld
                            if (currentWorld != null && currentVoxel != null) {
                                GameplayHudScreen(
                                    world = currentWorld,
                                    voxelWorld = currentVoxel,
                                    settings = settings,
                                    hotbar = hotbar,
                                    selectedSlotIndex = selectedSlot,
                                    onSelectSlot = viewModel::selectHotbarSlot,
                                    onOpenInventory = { viewModel.openInventory(false) },
                                    onOpenCrafting = { viewModel.openInventory(true) },
                                    onOpenCommands = viewModel::openCommands,
                                    onPause = viewModel::pauseGame,
                                    isPaused = screen == AppScreen.PAUSE_MENU || showSettings || showInventory || showCommands,
                                    isRaining = isRaining,
                                    soundManager = viewModel.soundManager,
                                    statusMessage = statusMessage,
                                    deathReason = deathReason,
                                    summonRequest = summonRequest,
                                    onConsumeSummon = viewModel::acknowledgeSummon,
                                    externalKinematics = kinematics,
                                    teleportNonce = teleportNonce,
                                    onSyncKinematics = viewModel::syncKinematics,
                                    onTakeDamage = viewModel::applyDamage,
                                    onCollectDroppedBlock = viewModel::collectDroppedBlock,
                                    onCollectDroppedFood = viewModel::collectDroppedFood,
                                    onPlaceBlockSuccess = viewModel::consumePlacedBlock,
                                    onEatFood = viewModel::eatActiveFood,
                                    onSleepInBed = viewModel::sleepInBed,
                                    onMobKilled = viewModel::onMobKilled,
                                    onHungerTick = viewModel::onHungerTick,
                                    onCycleDayNight = viewModel::setDayNight,
                                    onRespawn = viewModel::respawnPlayer,
                                    onExitToMenu = viewModel::triggerSaveAndExit
                                )

                                if (screen == AppScreen.PAUSE_MENU) {
                                    PauseMenuScreen(
                                        world = currentWorld,
                                        settings = settings,
                                        onContinue = viewModel::resumeGame,
                                        onOpenSettings = viewModel::openSettings,
                                        onSaveAndExit = viewModel::triggerSaveAndExit,
                                        onToggleDayNight = viewModel::toggleDayNight,
                                        onToggleSound = viewModel::toggleSoundQuick,
                                        onToggleGameMode = viewModel::toggleGameModeQuick
                                    )
                                }
                            }
                        }

                        AppScreen.SAVING_WORLD -> {
                            SavingWorldScreen(
                                onPerformSave = viewModel::performSaveWorld,
                                onSaveComplete = viewModel::onSaveComplete
                            )
                        }
                    }

                    // Global Settings Overlay
                    if (showSettings) {
                        SettingsOverlay(
                            settings = settings,
                            onUpdateSettings = viewModel::updateSettings,
                            onDismiss = viewModel::closeSettings
                        )
                    }

                    // Block, Item & Crafting Overlay
                    if (showInventory) {
                        InventoryOverlay(
                            hotbar = hotbar,
                            isCreative = activeWorld?.gameMode == com.example.data.GameMode.CREATIVE,
                            initialCraftingTab = inventoryCraftingTab,
                            onPickBlock = viewModel::equipBlockInActiveSlot,
                            onPickTool = viewModel::equipToolInActiveSlot,
                            onPickFood = viewModel::equipFoodInActiveSlot,
                            onCraftRecipe = viewModel::craftRecipe,
                            onDismiss = viewModel::closeInventory
                        )
                    }

                    // Commands Console Overlay
                    if (showCommands && activeWorld != null) {
                        CommandsOverlay(
                            commandsEnabled = activeWorld!!.commandsEnabled,
                            onRunCommand = viewModel::executeCommand,
                            onDismiss = viewModel::closeCommands
                        )
                    }
                }
            }
        }
    }
}
