package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.BlockType
import com.example.data.FoodType
import com.example.data.GameSettings
import com.example.ui.components.PixelFoodIcon
import com.example.ui.components.VoxelBlockIcon
import com.example.ui.components.YcpeBeveledButton
import com.example.ui.components.YcpeButtonVariant
import com.example.ui.components.YcpePanel
import com.example.ui.components.YcpeTogglePair
import com.example.ui.theme.CleanBodyFamily
import com.example.ui.theme.PixelDisplayFamily
import com.example.ui.theme.YcpeBorder
import com.example.ui.theme.YcpeCardBg
import com.example.ui.theme.YcpeGreen
import com.example.ui.theme.YcpeGreenHighlight
import com.example.ui.theme.YcpeInputBg
import com.example.ui.theme.YcpeTextMuted
import com.example.ui.theme.YcpeTextPrimary
import com.example.ui.theme.YcpeTextSecondary
import kotlin.math.roundToInt

/**
 * Settings Overlay accessible from Main Menu & Pause Menu using YCPE design system controls.
 */
@Composable
fun SettingsOverlay(
    settings: GameSettings,
    onUpdateSettings: (GameSettings) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(onClick = onDismiss)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        YcpePanel(
            modifier = Modifier
                .widthIn(min = 340.dp, max = 500.dp)
                .clickable(enabled = false) {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "SETTINGS",
                        color = YcpeTextPrimary,
                        fontFamily = PixelDisplayFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("settings_close_button")) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = YcpeTextSecondary
                        )
                    }
                }

                SettingToggleRow(
                    title = "Sound Effects",
                    value = settings.soundEnabled,
                    onToggle = { onUpdateSettings(settings.copy(soundEnabled = it)) },
                    tagPrefix = "settings_sfx"
                )
                SettingToggleRow(
                    title = "Show Coordinates",
                    value = settings.showCoordinates,
                    onToggle = { onUpdateSettings(settings.copy(showCoordinates = it)) },
                    tagPrefix = "settings_coords"
                )
                SettingToggleRow(
                    title = "Auto-Jump",
                    value = settings.autoJump,
                    onToggle = { onUpdateSettings(settings.copy(autoJump = it)) },
                    tagPrefix = "settings_autojump"
                )

                // Green beveled slider matching YCPE Design System
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Render Distance",
                            color = YcpeTextPrimary,
                            fontFamily = CleanBodyFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "${settings.renderDistance} blocks",
                            color = YcpeGreenHighlight,
                            fontFamily = PixelDisplayFamily,
                            fontSize = 10.sp
                        )
                    }
                    Slider(
                        value = settings.renderDistance.toFloat(),
                        onValueChange = {
                            onUpdateSettings(settings.copy(renderDistance = it.roundToInt().coerceIn(7, 16)))
                        },
                        valueRange = 7f..16f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = YcpeGreen,
                            inactiveTrackColor = YcpeInputBg
                        ),
                        modifier = Modifier.testTag("settings_render_slider")
                    )
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Look Sensitivity",
                            color = YcpeTextPrimary,
                            fontFamily = CleanBodyFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "${(settings.touchSensitivity * 100).roundToInt()}%",
                            color = YcpeGreenHighlight,
                            fontFamily = PixelDisplayFamily,
                            fontSize = 10.sp
                        )
                    }
                    Slider(
                        value = settings.touchSensitivity,
                        onValueChange = {
                            onUpdateSettings(settings.copy(touchSensitivity = it.coerceIn(0.5f, 2.0f)))
                        },
                        valueRange = 0.5f..2.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = YcpeGreen,
                            inactiveTrackColor = YcpeInputBg
                        ),
                        modifier = Modifier.testTag("settings_sens_slider")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "YCPE Pocket Edition · By Yodha",
                        color = YcpeTextMuted,
                        fontFamily = CleanBodyFamily,
                        fontSize = 11.sp
                    )
                    YcpeBeveledButton(
                        text = "DONE",
                        onClick = onDismiss,
                        variant = YcpeButtonVariant.PRIMARY_GREEN,
                        fontSize = 11.sp,
                        height = 48.dp,
                        tag = "settings_done_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    value: Boolean,
    onToggle: (Boolean) -> Unit,
    tagPrefix: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            color = YcpeTextPrimary,
            fontFamily = CleanBodyFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
        YcpeTogglePair(
            enabled = value,
            onToggle = onToggle,
            tagPrefix = tagPrefix
        )
    }
}

/**
 * Full Block Inventory Palette opened from the '...' hotbar slot.
 */
@Composable
fun InventoryOverlay(
    onPickBlock: (BlockType) -> Unit,
    onPickFood: (FoodType) -> Unit,
    onDismiss: () -> Unit
) {
    val placeableBlocks = remember {
        BlockType.entries.filter { it.placeable && it != BlockType.AIR }
    }
    val foods = remember { FoodType.entries }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(onClick = onDismiss)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        YcpePanel(
            modifier = Modifier
                .widthIn(min = 360.dp, max = 560.dp)
                .clickable(enabled = false) {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "BLOCK & ITEM INVENTORY",
                        color = YcpeTextPrimary,
                        fontFamily = PixelDisplayFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("inventory_close_button")) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = YcpeTextSecondary
                        )
                    }
                }
                Text(
                    text = "Tap any block or food to equip it in your active hotbar slot.",
                    color = YcpeTextMuted,
                    fontFamily = CleanBodyFamily,
                    fontSize = 12.sp
                )

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 84.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                ) {
                    items(placeableBlocks) { block ->
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(YcpeCardBg)
                                .border(1.dp, YcpeBorder, RoundedCornerShape(4.dp))
                                .clickable { onPickBlock(block) }
                                .padding(horizontal = 6.dp, vertical = 10.dp)
                                .testTag("inventory_block_${block.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            VoxelBlockIcon(block = block, iconSize = 32.dp)
                            Text(
                                text = block.displayName,
                                color = YcpeTextPrimary,
                                fontFamily = CleanBodyFamily,
                                fontSize = 10.5.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                    items(foods) { food ->
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(YcpeCardBg)
                                .border(1.dp, YcpeBorder, RoundedCornerShape(4.dp))
                                .clickable { onPickFood(food) }
                                .padding(horizontal = 6.dp, vertical = 10.dp)
                                .testTag("inventory_food_${food.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PixelFoodIcon(foodType = food, iconSize = 32.dp)
                            Text(
                                text = food.displayName,
                                color = YcpeTextPrimary,
                                fontFamily = CleanBodyFamily,
                                fontSize = 10.5.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Quick Commands Console overlay opened via the HUD chat icon.
 */
@Composable
fun CommandsOverlay(
    commandsEnabled: Boolean,
    onRunCommand: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    val presets = listOf(
        "/summon pig",
        "/summon cow",
        "/summon sheep",
        "/summon zombie",
        "/summon creeper",
        "/summon skeleton",
        "/give tnt",
        "/give glowstone",
        "/time set day",
        "/time set night",
        "/gamemode creative",
        "/gamemode survival",
        "/heal",
        "/spawn"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(onClick = onDismiss)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        YcpePanel(
            modifier = Modifier
                .widthIn(min = 340.dp, max = 500.dp)
                .clickable(enabled = false) {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "COMMANDS CONSOLE",
                        color = YcpeTextPrimary,
                        fontFamily = PixelDisplayFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = YcpeTextSecondary
                        )
                    }
                }

                if (!commandsEnabled) {
                    Text(
                        text = "Commands are disabled for this world. Enable them when creating a new world.",
                        color = YcpeTextMuted,
                        fontFamily = CleanBodyFamily,
                        fontSize = 12.sp
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(YcpeInputBg)
                                .border(1.5.dp, YcpeGreen, RoundedCornerShape(3.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (input.isEmpty()) {
                                Text(
                                    text = "/time set day",
                                    color = YcpeTextMuted,
                                    fontFamily = PixelDisplayFamily,
                                    fontSize = 10.sp
                                )
                            }
                            BasicTextField(
                                value = input,
                                onValueChange = { input = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = YcpeTextPrimary,
                                    fontFamily = PixelDisplayFamily,
                                    fontSize = 11.sp
                                ),
                                cursorBrush = SolidColor(YcpeGreenHighlight),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("commands_input")
                            )
                        }
                        YcpeBeveledButton(
                            text = "RUN",
                            onClick = {
                                if (input.isNotBlank()) onRunCommand(input.trim())
                            },
                            variant = YcpeButtonVariant.PRIMARY_GREEN,
                            fontSize = 11.sp,
                            height = 48.dp,
                            tag = "commands_run_button"
                        )
                    }

                    Text(
                        text = "QUICK PRESETS",
                        color = YcpeTextSecondary,
                        fontFamily = PixelDisplayFamily,
                        fontSize = 9.sp
                    )
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 156.dp)
                    ) {
                        items(presets) { cmd ->
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(YcpeCardBg)
                                    .border(1.dp, YcpeBorder, RoundedCornerShape(3.dp))
                                    .clickable { onRunCommand(cmd) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = cmd,
                                    color = YcpeGreenHighlight,
                                    fontFamily = PixelDisplayFamily,
                                    fontSize = 9.5.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
