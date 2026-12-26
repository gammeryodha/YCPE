package com.example.ui.screens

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
 * Screen 6: World Loading Screen with dark card & 10-segment chunky green bar.
 */
@Composable
fun WorldLoadingScreen(
    worldName: String,
    onLoadComplete: () -> Unit
) {
    var progress by remember { mutableFloatStateOf(0.1f) }
    var stageLabel by remember { mutableStateOf("Generating terrain...") }

    LaunchedEffect(worldName) {
        val stages = listOf(
            0.2f to "Generating seed chunks...",
            0.4f to "Building heightmap...",
            0.6f to "Growing oak forests...",
            0.8f to "Generating chunk meshes...",
            1.0f to "Spawning player..."
        )
        for ((p, label) in stages) {
            progress = p
            stageLabel = label
            delay(280)
        }
        delay(180)
        onLoadComplete()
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
                    text = worldName,
                    color = YcpeTextPrimary,
                    fontFamily = PixelDisplayFamily,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.loading_world_title),
                    color = YcpeTextSecondary,
                    fontFamily = PixelDisplayFamily,
                    fontSize = 10.sp
                )
                Spacer(modifier = Modifier.height(20.dp))
                YcpeProgressBar(
                    progress = progress,
                    segmented = true,
                    segments = 10,
                    height = 20.dp,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                val pct = (progress * 100).toInt().coerceIn(0, 100)
                Text(
                    text = "$stageLabel $pct%",
                    color = YcpeTextSecondary,
                    fontFamily = PixelDisplayFamily,
                    fontSize = 10.sp
                )
            }
        }
    }
}
