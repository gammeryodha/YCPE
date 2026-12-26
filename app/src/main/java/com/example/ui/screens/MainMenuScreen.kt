package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.VoxelLandscapeBackground
import com.example.ui.components.YcpeBeveledButton
import com.example.ui.components.YcpeButtonVariant
import com.example.ui.components.YcpeCubeBadge
import com.example.ui.components.YcpeLogo
import com.example.ui.theme.PixelDisplayFamily
import com.example.ui.theme.YcpeGreen
import com.example.ui.theme.YcpePanelBg
import com.example.ui.theme.YcpeSplashYellow
import com.example.ui.theme.YcpeTextPrimary
import kotlinx.coroutines.delay

/**
 * Screen 3 (Main Menu) and Screen 10 (Main Menu Return with saved toast & splash text).
 */
@Composable
fun MainMenuScreen(
    showSavedToast: Boolean,
    onDismissSavedToast: () -> Unit,
    onPlayClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    LaunchedEffect(showSavedToast) {
        if (showSavedToast) {
            delay(4200)
            onDismissSavedToast()
        }
    }

    val splashTransition = rememberInfiniteTransition(label = "splash")
    val splashScale by splashTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "splash_scale"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        VoxelLandscapeBackground()

        // Safe-area HUD chrome
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            // Top-left status pill
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .clip(RoundedCornerShape(4.dp))
                    .background(YcpePanelBg.copy(alpha = 0.85f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showSavedToast) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(YcpeGreen)
                    )
                    Text(
                        text = stringResource(R.string.online_status),
                        color = YcpeTextPrimary,
                        fontFamily = PixelDisplayFamily,
                        fontSize = 10.sp
                    )
                } else {
                    YcpeCubeBadge(size = 18.dp, showBorder = false)
                    Text(
                        text = "YCPE",
                        color = YcpeTextPrimary,
                        fontFamily = PixelDisplayFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }

            // Top-right "World saved successfully!" toast (Screen 10)
            AnimatedVisibility(
                visible = showSavedToast,
                enter = fadeIn() + slideInVertically { -it },
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(YcpePanelBg.copy(alpha = 0.92f))
                        .border(1.5.dp, YcpeGreen, RoundedCornerShape(4.dp))
                        .clickable { onDismissSavedToast() }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = YcpeGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.world_saved_toast),
                        color = YcpeTextPrimary,
                        fontFamily = PixelDisplayFamily,
                        fontSize = 10.sp
                    )
                }
            }

            // Center Logo + PLAY + SETTINGS buttons
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(contentAlignment = Alignment.Center) {
                    YcpeLogo(fontSize = 58.sp)
                    // Tilted yellow voxel splash text (featured prominently on Return screen)
                    Text(
                        text = if (showSavedToast) "Saved on device!" else "Build your world!",
                        style = TextStyle(
                            fontFamily = PixelDisplayFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = YcpeSplashYellow,
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.8f),
                                offset = Offset(2f, 2f),
                                blurRadius = 1f
                            )
                        ),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 24.dp, y = 4.dp)
                            .rotate(-14f)
                            .scale(splashScale)
                    )
                }
                Spacer(modifier = Modifier.height(26.dp))
                YcpeBeveledButton(
                    text = stringResource(R.string.btn_play),
                    onClick = onPlayClick,
                    variant = YcpeButtonVariant.PRIMARY_GREEN,
                    fontSize = 16.sp,
                    height = 52.dp,
                    modifier = Modifier.width(236.dp),
                    tag = "main_menu_play_button"
                )
                Spacer(modifier = Modifier.height(10.dp))
                YcpeBeveledButton(
                    text = stringResource(R.string.btn_settings),
                    onClick = onSettingsClick,
                    variant = YcpeButtonVariant.SECONDARY_SLATE,
                    fontSize = 13.sp,
                    height = 48.dp,
                    modifier = Modifier.width(196.dp),
                    tag = "main_menu_settings_button"
                )
            }

            // Bottom version & author credit matching Figma
            Text(
                text = stringResource(R.string.version_label),
                color = YcpeTextPrimary.copy(alpha = 0.82f),
                style = TextStyle(
                    fontFamily = PixelDisplayFamily,
                    fontSize = 10.sp,
                    shadow = Shadow(Color.Black, Offset(1f, 1f))
                ),
                modifier = Modifier.align(Alignment.BottomStart)
            )
            Text(
                text = stringResource(R.string.by_yodha),
                color = YcpeTextPrimary.copy(alpha = 0.9f),
                style = TextStyle(
                    fontFamily = PixelDisplayFamily,
                    fontSize = 11.sp,
                    shadow = Shadow(Color.Black, Offset(1f, 1f))
                ),
                modifier = Modifier.align(Alignment.BottomEnd)
            )
        }
    }
}
