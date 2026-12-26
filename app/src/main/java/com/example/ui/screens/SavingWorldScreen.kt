package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.DirtBlockBackground
import com.example.ui.components.YcpeLogo
import com.example.ui.components.YcpePanel
import com.example.ui.components.YcpeProgressBar
import com.example.ui.theme.PixelDisplayFamily
import com.example.ui.theme.YcpeTextPrimary
import com.example.ui.theme.YcpeTextSecondary
import kotlinx.coroutines.delay

/**
 * Screen 9: Saving World screen (dark dirt background, centered card, smooth green bar).
 */
@Composable
fun SavingWorldScreen(
    onPerformSave: suspend () -> Unit,
    onSaveComplete: () -> Unit
) {
    var progress by remember { mutableFloatStateOf(0.18f) }
    var caption by remember { mutableStateOf("Serializing block changes...") }
    val animated by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 320),
        label = "saving_progress"
    )

    LaunchedEffect(Unit) {
        delay(220)
        progress = 0.52f
        caption = "Writing chunks to device..."
        onPerformSave()
        delay(320)
        progress = 0.86f
        caption = "Updating world metadata..."
        delay(260)
        progress = 1.0f
        delay(240)
        onSaveComplete()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        DirtBlockBackground()

        YcpePanel(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(min = 320.dp, max = 460.dp)
                .padding(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                YcpeLogo(fontSize = 40.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.saving_world_title),
                    color = YcpeTextPrimary,
                    fontFamily = PixelDisplayFamily,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(20.dp))
                YcpeProgressBar(
                    progress = animated,
                    segmented = false,
                    height = 18.dp,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                val pct = (animated * 100).toInt().coerceIn(0, 100)
                Text(
                    text = "$caption $pct%",
                    color = YcpeTextSecondary,
                    fontFamily = PixelDisplayFamily,
                    fontSize = 10.sp
                )
            }
        }
    }
}
