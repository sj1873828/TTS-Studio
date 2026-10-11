package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.TtsPlaybackState
import com.example.ui.MainViewModel

@Composable
fun GlobalTtsPlayer(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val isPlaylistPlaying by viewModel.isPlaylistPlaying.collectAsStateWithLifecycle()
    val currentArticleIndex by viewModel.currentPlaylistArticleIndex.collectAsStateWithLifecycle()
    val isHistoryPlaying by viewModel.isHistoryPlaying.collectAsStateWithLifecycle()
    val currentHistoryIndex by viewModel.currentHistoryIndex.collectAsStateWithLifecycle()
    val articles by viewModel.savedArticles.collectAsStateWithLifecycle()
    val historyItems by viewModel.playbackHistory.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()

    val isTtsActive = ttsState.playbackState != TtsPlaybackState.IDLE
    val isAudioPlayerActive = playerState.isPlaying || playerState.currentAudioId != null
    val showPlayer = isTtsActive || isPlaylistPlaying || isHistoryPlaying || isAudioPlayerActive

    var showSpeedMenu by remember { mutableStateOf(false) }

    val speedOptions = listOf(
        Pair("x1", 1.0f),
        Pair("x1.3", 1.3f),
        Pair("x1.5", 1.5f),
        Pair("x1.75", 1.75f),
        Pair("x2", 2.0f),
        Pair("x0.75", 0.75f)
    )

    AnimatedVisibility(
        visible = showPlayer,
        enter = fadeIn() + slideInVertically { it },
        exit = fadeOut() + slideOutVertically { it },
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .testTag("global_tts_player"),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 6.dp,
            shadowElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                // Row 1: Info and Speed selector
                val currentTitle = when {
                    isPlaylistPlaying && articles.isNotEmpty() -> {
                        articles.getOrNull(currentArticleIndex)?.title ?: "Lista de reproducción"
                    }
                    isHistoryPlaying && historyItems.isNotEmpty() -> {
                        historyItems.getOrNull(currentHistoryIndex)?.title ?: "Historial"
                    }
                    playerState.currentAudioId != null -> {
                        playerState.currentAudioTitle.ifBlank { "Reproduciendo audio" }
                    }
                    else -> {
                        ttsState.fullText.lines().firstOrNull { it.isNotBlank() }?.take(40) ?: "Reproduciendo..."
                    }
                }

                val currentSub = when {
                    isPlaylistPlaying && articles.isNotEmpty() -> {
                        val sentInfo = if (ttsState.sentences.isNotEmpty()) " • Frase ${ttsState.currentSentenceIndex + 1}/${ttsState.sentences.size}" else ""
                        "Artículo ${currentArticleIndex + 1} de ${articles.size}$sentInfo"
                    }
                    isHistoryPlaying && historyItems.isNotEmpty() -> {
                        val sentInfo = if (ttsState.sentences.isNotEmpty()) " • Frase ${ttsState.currentSentenceIndex + 1}/${ttsState.sentences.size}" else ""
                        "Historial ${currentHistoryIndex + 1} de ${historyItems.size}$sentInfo"
                    }
                    playerState.currentAudioId != null -> {
                        "Grabación de audio"
                    }
                    else -> {
                        val sentCount = ttsState.sentences.size.coerceAtLeast(1)
                        val sentIdx = (ttsState.currentSentenceIndex + 1).coerceIn(1, sentCount)
                        val paraCount = ttsState.paragraphs.size.coerceAtLeast(1)
                        val paraIdx = (ttsState.currentParagraphIndex + 1).coerceIn(1, paraCount)
                        "Frase $sentIdx de $sentCount • Párrafo $paraIdx de $paraCount"
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.VolumeUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                fontSize = 11.sp
                            )
                        }
                    }

                    // Speed selector button
                    Box {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showSpeedMenu = true }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Speed,
                                    contentDescription = "Velocidad",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "x${if (ttsState.speechRate == 1.0f) "1" else if (ttsState.speechRate == 1.3f) "1.3" else if (ttsState.speechRate == 1.5f) "1.5" else if (ttsState.speechRate == 1.75f) "1.75" else if (ttsState.speechRate == 2.0f) "2" else if (ttsState.speechRate == 0.75f) "0.75" else String.format("%.2f", ttsState.speechRate)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showSpeedMenu,
                            onDismissRequest = { showSpeedMenu = false }
                        ) {
                            speedOptions.forEach { (label, rate) ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = label,
                                            fontWeight = if (Math.abs(ttsState.speechRate - rate) < 0.05f) FontWeight.Bold else FontWeight.Normal,
                                            color = if (Math.abs(ttsState.speechRate - rate) < 0.05f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = {
                                        viewModel.setSpeechRate(rate)
                                        showSpeedMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Row 2: Comprehensive Player Controls
                // [Texto Anterior] [Frase Anterior] [Play/Pause] [Frase Siguiente] [Texto Siguiente] [Stop]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // 1. Saltar a Texto Anterior (Lista / Historial)
                    IconButton(
                        onClick = { viewModel.playPreviousItem() },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("player_prev_item_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipPrevious,
                            contentDescription = "Texto anterior (Lista / Historial)",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // 2. Retroceder Frase Atrás
                    IconButton(
                        onClick = { viewModel.previousSentence() },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("player_prev_sentence_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FastRewind,
                            contentDescription = "Frase anterior",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // 3. Play / Pause (Reanudar exactamente donde se pausó)
                    val isPlaying = ttsState.playbackState == TtsPlaybackState.PLAYING || (playerState.isPlaying && playerState.currentAudioId != null)
                    FilledIconButton(
                        onClick = {
                            if (isPlaylistPlaying) {
                                viewModel.togglePlaylistPlayPause()
                            } else if (playerState.currentAudioId != null) {
                                viewModel.togglePlayPauseAudio()
                            } else {
                                viewModel.togglePlayPauseTts()
                            }
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("player_play_pause_button"),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pausar" else "Reanudar",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // 4. Adelantar Frase Adelante
                    IconButton(
                        onClick = { viewModel.nextSentence() },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("player_next_sentence_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FastForward,
                            contentDescription = "Frase siguiente",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // 5. Saltar a Texto Siguiente (Lista / Historial)
                    IconButton(
                        onClick = { viewModel.playNextItem() },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("player_next_item_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = "Texto siguiente (Lista / Historial)",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // 6. Detener Reproducción
                    IconButton(
                        onClick = { viewModel.stopAllPlayback() },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("player_stop_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = "Detener",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
