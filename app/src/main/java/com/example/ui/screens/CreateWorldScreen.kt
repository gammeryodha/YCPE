package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.Difficulty
import com.example.data.GameMode
import com.example.ui.components.YcpeBeveledButton
import com.example.ui.components.YcpeButtonVariant
import com.example.ui.components.YcpeCubeBadge
import com.example.ui.components.YcpeSegmentedSelector
import com.example.ui.components.YcpeTogglePair
import com.example.ui.theme.CleanBodyFamily
import com.example.ui.theme.PixelDisplayFamily
import com.example.ui.theme.YcpeBgDeep
import com.example.ui.theme.YcpeBorder
import com.example.ui.theme.YcpeGreen
import com.example.ui.theme.YcpeGreenHighlight
import com.example.ui.theme.YcpeInputBg
import com.example.ui.theme.YcpePanelBg
import com.example.ui.theme.YcpePanelBgAlt
import com.example.ui.theme.YcpeTextMuted
import com.example.ui.theme.YcpeTextPrimary
import com.example.ui.theme.YcpeTextSecondary

/**
 * Screen 5: Create New World (two-column split matching the Figma layout).
 */
@Composable
fun CreateWorldScreen(
    onCancel: () -> Unit,
    onCreate: (
        name: String,
        seed: String,
        mode: GameMode,
        difficulty: Difficulty,
        commandsEnabled: Boolean
    ) -> Unit
) {
    BackHandler(onBack = onCancel)

    var worldName by remember { mutableStateOf("") }
    var seedText by remember { mutableStateOf("") }
    var commandsEnabled by remember { mutableStateOf(true) }
    var gameMode by remember { mutableStateOf(GameMode.SURVIVAL) }
    var difficulty by remember { mutableStateOf(Difficulty.NORMAL) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(YcpeBgDeep)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(6.dp))
                .background(YcpePanelBg)
                .border(1.5.dp, YcpeBorder, RoundedCornerShape(6.dp))
        ) {
            // Left sidebar panel with icon, CREATE, and CANCEL buttons
            Column(
                modifier = Modifier
                    .width(208.dp)
                    .fillMaxHeight()
                    .background(YcpePanelBgAlt)
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        YcpeCubeBadge(size = 28.dp)
                        Text(
                            text = stringResource(R.string.new_world_title),
                            color = YcpeTextPrimary,
                            fontFamily = PixelDisplayFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(22.dp))
                    YcpeBeveledButton(
                        text = stringResource(R.string.btn_create_world),
                        onClick = {
                            onCreate(worldName, seedText, gameMode, difficulty, commandsEnabled)
                        },
                        variant = YcpeButtonVariant.PRIMARY_GREEN,
                        fontSize = 13.sp,
                        height = 50.dp,
                        modifier = Modifier.fillMaxWidth(),
                        tag = "create_world_confirm_button"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    YcpeBeveledButton(
                        text = stringResource(R.string.btn_cancel),
                        onClick = onCancel,
                        variant = YcpeButtonVariant.SECONDARY_SLATE,
                        fontSize = 12.sp,
                        height = 48.dp,
                        modifier = Modifier.fillMaxWidth(),
                        tag = "create_world_cancel_button"
                    )
                }

                Text(
                    text = stringResource(R.string.local_save_note),
                    color = YcpeTextMuted,
                    fontFamily = CleanBodyFamily,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }

            // Divider line
            Box(
                modifier = Modifier
                    .width(1.5.dp)
                    .fillMaxHeight()
                    .background(YcpeBorder)
            )

            // Right form fields matching Figma
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // World Name field (green outline focus style matching Figma)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.world_name_label),
                        color = YcpeTextSecondary,
                        fontFamily = CleanBodyFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(YcpeInputBg)
                            .border(1.5.dp, YcpeGreen, RoundedCornerShape(3.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (worldName.isEmpty()) {
                            Text(
                                text = "Enter world name…",
                                color = YcpeTextMuted,
                                fontFamily = CleanBodyFamily,
                                fontSize = 13.sp
                            )
                        }
                        BasicTextField(
                            value = worldName,
                            onValueChange = { if (it.length <= 32) worldName = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = YcpeTextPrimary,
                                fontFamily = CleanBodyFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp
                            ),
                            cursorBrush = SolidColor(YcpeGreenHighlight),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_world_name_input")
                        )
                    }
                }

                // Commands toggle row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.commands_label),
                            color = YcpeTextPrimary,
                            fontFamily = CleanBodyFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = stringResource(R.string.commands_subtitle),
                            color = YcpeTextMuted,
                            fontFamily = CleanBodyFamily,
                            fontSize = 11.sp
                        )
                    }
                    YcpeTogglePair(
                        enabled = commandsEnabled,
                        onToggle = { commandsEnabled = it },
                        tagPrefix = "create_commands_toggle"
                    )
                }

                // Default Mode selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.default_mode_label),
                        color = YcpeTextSecondary,
                        fontFamily = CleanBodyFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.width(100.dp)
                    )
                    YcpeSegmentedSelector(
                        options = GameMode.entries.map { it.label },
                        selectedIndex = gameMode.ordinal,
                        onSelected = { gameMode = GameMode.entries[it] },
                        modifier = Modifier.weight(1f),
                        tagPrefix = "create_mode"
                    )
                }

                // Difficulty selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.difficulty_label),
                        color = YcpeTextSecondary,
                        fontFamily = CleanBodyFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.width(100.dp)
                    )
                    YcpeSegmentedSelector(
                        options = Difficulty.entries.map { it.label },
                        selectedIndex = difficulty.ordinal,
                        onSelected = { difficulty = Difficulty.entries[it] },
                        modifier = Modifier.weight(1f),
                        tagPrefix = "create_difficulty"
                    )
                }

                // Seed optional input
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.seed_label),
                        color = YcpeTextSecondary,
                        fontFamily = CleanBodyFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.width(100.dp)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(YcpeInputBg)
                            .border(1.dp, YcpeBorder, RoundedCornerShape(3.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (seedText.isEmpty()) {
                            Text(
                                text = stringResource(R.string.seed_placeholder),
                                color = YcpeTextMuted,
                                fontFamily = CleanBodyFamily,
                                fontSize = 12.sp
                            )
                        }
                        BasicTextField(
                            value = seedText,
                            onValueChange = { if (it.length <= 24) seedText = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = YcpeTextPrimary,
                                fontFamily = CleanBodyFamily,
                                fontSize = 13.sp
                            ),
                            cursorBrush = SolidColor(YcpeGreenHighlight),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_world_seed_input")
                        )
                    }
                }
            }
        }
    }
}
