package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.DirtBlockBackground
import com.example.ui.components.YcpeCubeBadge
import com.example.ui.components.YcpeLogo
import com.example.ui.components.YcpeProgressBar
import com.example.ui.theme.PixelDisplayFamily
import com.example.ui.theme.YcpeTextSecondary
import kotlinx.coroutines.delay

/**
 * Screen 2: App Loading Screen (dark dirt background, cube badge, YCPE logo, smooth green bar).
 */
@Composable
fun AppLoadingScreen(onLoaded: () -> Unit) {
    var targetProgress by remember { mutableFloatStateOf(0.12f) }
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 360),
        label = "app_load_progress"
    )

    LaunchedEffect(Unit) {
        delay(220)
        targetProgress = 0.42f
        delay(320)
        targetProgress = 0.65f
        delay(340)
        targetProgress = 0.90f
        delay(260)
        targetProgress = 1.0f
        delay(260)
        onLoaded()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        DirtBlockBackground()

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            YcpeCubeBadge(size = 54.dp)
            Spacer(modifier = Modifier.height(14.dp))
            YcpeLogo(fontSize = 52.sp)
            Text(
                text = stringResource(R.string.pocket_edition),
                color = YcpeTextSecondary,
                fontFamily = PixelDisplayFamily,
                fontSize = 11.sp,
                letterSpacing = 3.sp
            )
            Spacer(modifier = Modifier.height(28.dp))
            YcpeProgressBar(
                progress = animatedProgress,
                segmented = false,
                height = 18.dp,
                modifier = Modifier.widthIn(min = 240.dp, max = 380.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            val pct = (animatedProgress * 100).toInt().coerceIn(0, 100)
            Text(
                text = stringResource(R.string.loading_resources, pct),
                color = YcpeTextSecondary,
                fontFamily = PixelDisplayFamily,
                fontSize = 11.sp
            )
        }
    }
}
