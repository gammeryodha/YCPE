package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GameMode
import com.example.data.GameSettings
import com.example.data.SavedWorld
import com.example.ui.components.YcpeBeveledButton
import com.example.ui.components.YcpeButtonVariant
import com.example.ui.components.YcpeCubeBadge
import com.example.ui.components.YcpePanel
import com.example.ui.theme.CleanBodyFamily
import com.example.ui.theme.PixelDisplayFamily
import com.example.ui.theme.YcpeBorder
import com.example.ui.theme.YcpeCardBg
import com.example.ui.theme.YcpeGreen
import com.example.ui.theme.YcpeGreenHighlight
import com.example.ui.theme.YcpeTextMuted
import com.example.ui.theme.YcpeTextPrimary
import com.example.ui.theme.YcpeTextSecondary

/**
 * Screen 8: Pause Menu overlay matching Figma (left action card + right world info card).
 */
@Composable
fun PauseMenuScreen(
    world: SavedWorld,
    settings: GameSettings,
    onContinue: () -> Unit,
    onOpenSettings: () -> Unit,
    onSaveAndExit: () -> Unit,
    onToggleDayNight: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleGameMode: () -> Unit
) {
    BackHandler(onBack = onContinue)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.58f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: GAME PAUSED action panel
            YcpePanel(
                modifier = Modifier.width(250.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        YcpeCubeBadge(size = 24.dp)
                        Text(
                            text = stringResource(R.string.game_paused),
                            color = YcpeTextPrimary,
                            fontFamily = PixelDisplayFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    YcpeBeveledButton(
                        text = stringResource(R.string.btn_continue),
                        onClick = onContinue,
                        variant = YcpeButtonVariant.PRIMARY_GREEN,
                        fontSize = 13.sp,
                        height = 48.dp,
                        modifier = Modifier.fillMaxWidth(),
                        tag = "pause_continue_button"
                    )
                    YcpeBeveledButton(
                        text = stringResource(R.string.btn_settings),
                        onClick = onOpenSettings,
                        variant = YcpeButtonVariant.SECONDARY_SLATE,
                        fontSize = 12.sp,
                        height = 48.dp,
                        modifier = Modifier.fillMaxWidth(),
                        tag = "pause_settings_button"
                    )
                    YcpeBeveledButton(
                        text = stringResource(R.string.btn_save_exit),
                        onClick = onSaveAndExit,
                        variant = YcpeButtonVariant.DANGER_RED,
                        fontSize = 12.sp,
                        height = 48.dp,
                        modifier = Modifier.fillMaxWidth(),
                        tag = "pause_save_exit_button"
                    )
                }
            }

            // Right: Active World Info & Quick Toggles
            YcpePanel(
                backgroundColor = YcpeCardBg.copy(alpha = 0.92f),
                modifier = Modifier.width(300.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = world.name,
                        color = YcpeTextPrimary,
                        fontFamily = CleanBodyFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                    Text(
                        text = "${world.gameMode.displayName} · ${world.difficulty.displayName} · Day ${world.dayCount}",
                        color = YcpeGreenHighlight,
                        fontFamily = PixelDisplayFamily,
                        fontSize = 9.5.sp
                    )
                    Text(
                        text = "Seed: ${world.seed}",
                        color = YcpeTextMuted,
                        fontFamily = CleanBodyFamily,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "QUICK WORLD CONTROLS",
                        color = YcpeTextSecondary,
                        fontFamily = PixelDisplayFamily,
                        fontSize = 9.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickChip(
                            icon = if (world.isDay) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            label = if (world.isDay) "DAY" else "NIGHT",
                            active = world.isDay,
                            onClick = onToggleDayNight,
                            modifier = Modifier.weight(1f),
                            tag = "pause_toggle_day"
                        )
                        QuickChip(
                            icon = if (settings.soundEnabled) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                            label = if (settings.soundEnabled) "SFX ON" else "MUTED",
                            active = settings.soundEnabled,
                            onClick = onToggleSound,
                            modifier = Modifier.weight(1f),
                            tag = "pause_toggle_sound"
                        )
                    }
                    QuickChip(
                        icon = Icons.Filled.SwapHoriz,
                        label = "MODE: ${if (world.gameMode == GameMode.SURVIVAL) "SURVIVAL" else "CREATIVE"}",
                        active = world.gameMode == GameMode.CREATIVE,
                        onClick = onToggleGameMode,
                        modifier = Modifier.fillMaxWidth(),
                        tag = "pause_toggle_mode"
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (active) YcpeGreen.copy(alpha = 0.2f) else Color(0xFF171B1F))
            .border(1.dp, if (active) YcpeGreen else YcpeBorder, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) YcpeGreenHighlight else YcpeTextSecondary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = YcpeTextPrimary,
            fontFamily = PixelDisplayFamily,
            fontSize = 9.5.sp,
            maxLines = 1
        )
    }
}
