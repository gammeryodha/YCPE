package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.SavedWorld
import com.example.ui.components.WorldThumbnail
import com.example.ui.components.YcpeBeveledButton
import com.example.ui.components.YcpeButtonVariant
import com.example.ui.components.YcpeCubeBadge
import com.example.ui.theme.CleanBodyFamily
import com.example.ui.theme.PixelDisplayFamily
import com.example.ui.theme.YcpeBgDeep
import com.example.ui.theme.YcpeBorder
import com.example.ui.theme.YcpeCardBg
import com.example.ui.theme.YcpeGreen
import com.example.ui.theme.YcpeGreenHighlight
import com.example.ui.theme.YcpeHeaderBg
import com.example.ui.theme.YcpeInputBg
import com.example.ui.theme.YcpePanelBg
import com.example.ui.theme.YcpeRed
import com.example.ui.theme.YcpeTextMuted
import com.example.ui.theme.YcpeTextPrimary
import com.example.ui.theme.YcpeTextSecondary
import java.util.concurrent.TimeUnit

/**
 * Screen 4: Worlds List Screen with search, saved worlds list, thumbnails, play, delete, and + CREATE.
 */
@Composable
fun WorldsScreen(
    worlds: List<SavedWorld>,
    onBack: () -> Unit,
    onCreateWorld: () -> Unit,
    onPlayWorld: (SavedWorld) -> Unit,
    onDeleteWorld: (SavedWorld) -> Unit
) {
    BackHandler(onBack = onBack)

    var searchQuery by remember { mutableStateOf("") }
    var worldToDelete by remember { mutableStateOf<SavedWorld?>(null) }

    val filtered = remember(worlds, searchQuery) {
        if (searchQuery.isBlank()) worlds
        else worlds.filter { it.name.contains(searchQuery.trim(), ignoreCase = true) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(YcpeBgDeep)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(YcpePanelBg)
                .border(1.5.dp, YcpeBorder, RoundedCornerShape(6.dp))
        ) {
            // Header bar matching Figma
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(YcpeHeaderBg)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("worlds_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = YcpeTextPrimary
                    )
                }
                YcpeCubeBadge(size = 26.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "YCPE",
                    color = YcpeTextPrimary,
                    fontFamily = PixelDisplayFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.worlds_title),
                    color = YcpeTextMuted,
                    fontFamily = PixelDisplayFamily,
                    fontSize = 11.sp
                )
                Spacer(modifier = Modifier.weight(1f))
                YcpeBeveledButton(
                    text = stringResource(R.string.btn_create),
                    onClick = onCreateWorld,
                    variant = YcpeButtonVariant.PRIMARY_GREEN,
                    fontSize = 11.sp,
                    height = 48.dp,
                    tag = "worlds_create_button"
                )
            }

            // Subheader: Saved Worlds count + Search input
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.saved_worlds_count, filtered.size),
                    color = YcpeTextSecondary,
                    fontFamily = PixelDisplayFamily,
                    fontSize = 10.sp
                )
                Row(
                    modifier = Modifier
                        .width(220.dp)
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(YcpeInputBg)
                        .border(1.dp, YcpeBorder, RoundedCornerShape(3.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = YcpeTextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_worlds_hint),
                                color = YcpeTextMuted,
                                fontFamily = CleanBodyFamily,
                                fontSize = 12.sp
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = YcpeTextPrimary,
                                fontFamily = CleanBodyFamily,
                                fontSize = 12.sp
                            ),
                            cursorBrush = SolidColor(YcpeGreenHighlight),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("worlds_search_input")
                        )
                    }
                }
            }

            // Saved worlds list
            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        YcpeCubeBadge(size = 44.dp)
                        Text(
                            text = if (searchQuery.isBlank()) "NO WORLDS YET" else "NO MATCHES",
                            color = YcpeTextPrimary,
                            fontFamily = PixelDisplayFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = if (searchQuery.isBlank()) "Create your first world to see it listed here with its name." else "No worlds match \"$searchQuery\".",
                            color = YcpeTextMuted,
                            fontFamily = CleanBodyFamily,
                            fontSize = 13.sp
                        )
                        if (searchQuery.isBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            YcpeBeveledButton(
                                text = "CREATE WORLD",
                                onClick = onCreateWorld,
                                variant = YcpeButtonVariant.PRIMARY_GREEN,
                                fontSize = 12.sp,
                                height = 48.dp,
                                tag = "worlds_empty_create_button"
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { world ->
                        WorldListRow(
                            world = world,
                            onPlay = { onPlayWorld(world) },
                            onDeleteRequest = { worldToDelete = world }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }

    worldToDelete?.let { pending ->
        AlertDialog(
            onDismissRequest = { worldToDelete = null },
            containerColor = YcpePanelBg,
            title = {
                Text(
                    text = "DELETE WORLD?",
                    fontFamily = PixelDisplayFamily,
                    color = YcpeTextPrimary,
                    fontSize = 14.sp
                )
            },
            text = {
                Text(
                    text = "Delete \"${pending.name}\" permanently from this device?",
                    fontFamily = CleanBodyFamily,
                    color = YcpeTextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteWorld(pending)
                        worldToDelete = null
                    }
                ) {
                    Text("DELETE", fontFamily = PixelDisplayFamily, color = YcpeRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { worldToDelete = null }) {
                    Text("CANCEL", fontFamily = PixelDisplayFamily, color = YcpeTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun WorldListRow(
    world: SavedWorld,
    onPlay: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(YcpeCardBg)
            .border(1.dp, YcpeBorder, RoundedCornerShape(4.dp))
            .clickable(onClick = onPlay)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("world_row_${world.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WorldThumbnail(template = world.template, size = 46.dp)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = world.name,
                color = YcpeTextPrimary,
                fontFamily = CleanBodyFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${world.gameMode.displayName} · Last played ${relativeTime(world.lastPlayedEpochMs)} · ${String.format(java.util.Locale.US, "%.1f", world.sizeMb)} MB",
                color = YcpeTextMuted,
                fontFamily = CleanBodyFamily,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onDeleteRequest,
            modifier = Modifier.testTag("delete_world_${world.id}")
        ) {
            Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription = stringResource(R.string.cd_delete_world),
                tint = YcpeTextMuted,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(YcpeGreen.copy(alpha = 0.14f))
                .border(1.5.dp, YcpeGreen, RoundedCornerShape(4.dp))
                .clickable(onClick = onPlay)
                .testTag("play_world_${world.id}"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = stringResource(R.string.cd_play_world),
                tint = YcpeGreenHighlight,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

private fun relativeTime(epochMs: Long): String {
    val diffMs = (System.currentTimeMillis() - epochMs).coerceAtLeast(0L)
    val mins = TimeUnit.MILLISECONDS.toMinutes(diffMs)
    val hours = TimeUnit.MILLISECONDS.toHours(diffMs)
    val days = TimeUnit.MILLISECONDS.toDays(diffMs)
    return when {
        mins < 2 -> "Just now"
        hours < 24 -> "Today"
        days == 1L -> "Yesterday"
        days < 7L -> "$days days ago"
        else -> "${(days / 7).coerceAtLeast(1)} week${if (days >= 14) "s" else ""} ago"
    }
}
