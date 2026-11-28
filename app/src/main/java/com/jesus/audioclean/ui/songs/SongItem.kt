package com.jesus.audioclean.ui.songs

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jesus.audioclean.data.model.SongWithMetadata
import com.jesus.audioclean.ui.components.DefaultArtwork
import com.jesus.audioclean.ui.components.AnimatedEqualizerBars
import com.jesus.audioclean.ui.theme.ActiveTrackHighlight
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SongItem(
    songWithMetadata: SongWithMetadata,
    onClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onGenreEditClick: (() -> Unit)? = null,
    onTitleEditClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null,
    isCurrentSong: Boolean = false,
    isPlaying: Boolean = false,
    showPlayCount: Boolean = false,
    rank: Int? = null,
    modifier: Modifier = Modifier
) {
    val song = songWithMetadata.song
    var actionsExpanded by remember(song.path) { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    var heartPressed by remember { mutableStateOf(false) }
    val heartScale by animateFloatAsState(
        targetValue = if (heartPressed) 1.35f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "heartScale"
    )

    val itemShape = RoundedCornerShape(16.dp)
    val backgroundModifier = if (isCurrentSong) {
        Modifier
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(itemShape)
            .background(ActiveTrackHighlight)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                shape = itemShape
            )
    } else {
        Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(backgroundModifier)
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(modifier = Modifier.size(56.dp)) {
                DefaultArtwork(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                )

                if (isCurrentSong) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedEqualizerBars(
                            isPlaying = isPlaying,
                            barWidth = 3.5.dp,
                            maxHeight = 22.dp,
                            barColor = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (rank != null) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(2.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = rank.toString(),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.displayTitle,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isCurrentSong) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (isCurrentSong) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = song.displayArtist,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (showPlayCount) {
                    Text(
                        text = "${songWithMetadata.playCount} ${if (songWithMetadata.playCount == 1) "reproducción" else "reproducciones"}",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            IconButton(
                onClick = {
                    coroutineScope.launch {
                        heartPressed = true
                        delay(150)
                        heartPressed = false
                    }
                    onFavoriteClick()
                },
                modifier = Modifier.scale(heartScale)
            ) {
                Icon(
                    imageVector = if (songWithMetadata.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = if (songWithMetadata.isFavorite) "Quitar de favoritos" else "Añadir a favoritos",
                    tint = if (songWithMetadata.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onGenreEditClick != null || onTitleEditClick != null || onDeleteClick != null) {
                Box {
                    IconButton(onClick = { actionsExpanded = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Más opciones para ${song.displayTitle}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = actionsExpanded,
                        onDismissRequest = { actionsExpanded = false }
                    ) {
                        onTitleEditClick?.let { editTitle ->
                            DropdownMenuItem(
                                text = { Text("Renombrar título") },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = {
                                    actionsExpanded = false
                                    editTitle()
                                }
                            )
                        }
                        onGenreEditClick?.let { editGenre ->
                            DropdownMenuItem(
                                text = { Text("Cambiar género") },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = {
                                    actionsExpanded = false
                                    editGenre()
                                }
                            )
                        }
                        onDeleteClick?.let { deleteSong ->
                            DropdownMenuItem(
                                text = { Text("Eliminar del dispositivo") },
                                leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null) },
                                onClick = {
                                    actionsExpanded = false
                                    deleteSong()
                                }
                            )
                        }
                    }
                }
            }
        }
        if (!isCurrentSong) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 84.dp, end = 16.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)
            )
        }
    }
}
