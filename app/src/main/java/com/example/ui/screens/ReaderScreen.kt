package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.TtsPlaybackState
import com.example.ui.MainViewModel
import com.example.ui.theme.StatusPlaying
import com.example.ui.theme.StudioPrimary

@Composable
fun ReaderScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val inputText by viewModel.inputText.collectAsStateWithLifecycle()
    val isFloatingBubbleActive by viewModel.isFloatingBubbleActive.collectAsStateWithLifecycle()

    var showPermissionDialog by remember { mutableStateOf(false) }
    val paragraphListState = rememberLazyListState()

    var selectedParagraphIndex by remember { mutableStateOf(-1) }
    var lastClickTime by remember { mutableStateOf(0L) }
    var lastClickedIndex by remember { mutableStateOf(-1) }

    // Auto-scroll to currently playing paragraph
    LaunchedEffect(ttsState.currentParagraphIndex) {
        if (ttsState.currentParagraphIndex in ttsState.paragraphs.indices) {
            try {
                paragraphListState.animateScrollToItem(ttsState.currentParagraphIndex)
            } catch (ignored: Exception) {}
        }
    }

    // Overlay Permission Dialog
    if (showPermissionDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showPermissionDialog = false },
            title = { Text("Permiso de Superposición") },
            text = {
                Text("Para mostrar el círculo flotante sobre otras aplicaciones y leer el portapapeles con un toque, necesitas habilitar el permiso de superposición (Aparecer encima).")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPermissionDialog = false
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        ).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
                        context.startActivity(intent)
                    }
                ) {
                    Text("Abrir Ajustes")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    val paragraphs = if (ttsState.paragraphs.isNotEmpty()) {
        ttsState.paragraphs
    } else {
        inputText.split("\n+").map { it.trim() }.filter { it.isNotEmpty() }
    }

    LazyColumn(
        state = paragraphListState,
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
        }

        // 1. TOP: Lectura Párrafo a Párrafo Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = if (ttsState.playbackState == TtsPlaybackState.PLAYING) StatusPlaying else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Lectura Párrafo a Párrafo",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (paragraphs.isNotEmpty()) {
                    val currentIdx = if (ttsState.currentParagraphIndex >= 0) ttsState.currentParagraphIndex + 1 else if (selectedParagraphIndex >= 0) selectedParagraphIndex + 1 else 0
                    Box(
                        modifier = Modifier
                            .background(
                                MaterialTheme.colorScheme.primaryContainer,
                                RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (currentIdx > 0) "Párrafo $currentIdx / ${paragraphs.size}" else "${paragraphs.size} párrafos",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // 2. Paragraphs List Items
        if (paragraphs.isEmpty()) {
            item {
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No hay texto cargado. Escribe o pega texto en el área inferior para ver el desglose de párrafos.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            itemsIndexed(paragraphs) { index, paragraph ->
                val isCurrentlyPlaying = (ttsState.currentParagraphIndex == index && ttsState.playbackState != TtsPlaybackState.IDLE)
                val isSelected = (selectedParagraphIndex == index)

                ParagraphItemCard(
                    index = index,
                    text = paragraph,
                    isPlaying = isCurrentlyPlaying,
                    isSelected = isSelected,
                    isPaused = isCurrentlyPlaying && ttsState.playbackState == TtsPlaybackState.PAUSED,
                    currentSentenceText = if (isCurrentlyPlaying) ttsState.currentSentenceText else "",
                    onClick = {
                        val now = System.currentTimeMillis()
                        if (lastClickedIndex == index && (now - lastClickTime) < 1000L) {
                            // Double click in < 1 second: Play starting from this paragraph onwards!
                            selectedParagraphIndex = index
                            lastClickTime = 0L
                            lastClickedIndex = -1
                            viewModel.playStartingFromParagraph(index)
                        } else {
                            // Single click: select paragraph & highlight yellowish
                            selectedParagraphIndex = index
                            lastClickTime = now
                            lastClickedIndex = index
                        }
                    },
                    onDoubleClick = {
                        selectedParagraphIndex = index
                        lastClickTime = 0L
                        lastClickedIndex = -1
                        viewModel.playStartingFromParagraph(index)
                    }
                )
            }
        }

        // 3. Floating Bubble Activation Card
        item {
            FloatingBubbleCard(
                isActive = isFloatingBubbleActive,
                onToggle = { enable ->
                    viewModel.toggleFloatingBubble(enable) {
                        showPermissionDialog = true
                    }
                },
                onReadClipboard = {
                    viewModel.pasteFromClipboard()
                    viewModel.playCurrentText()
                }
            )
        }

        // 4. BOTTOM: Area Texto a Reproducir (al final de la página)
        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.RecordVoiceOver,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Texto a Reproducir",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilledTonalIconButton(
                                onClick = { viewModel.pasteFromClipboard() },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("paste_clipboard_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentPaste,
                                    contentDescription = "Pegar",
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    viewModel.clearInputText()
                                    selectedParagraphIndex = -1
                                },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("clear_text_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Limpiar",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { viewModel.onInputTextChanged(it) },
                        placeholder = { Text("Escribe o pega aquí el texto que deseas que el TTS lea en voz alta...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .testTag("tts_text_input"),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Character & Paragraph stats + Action buttons
                    val paragraphsCount = inputText.split("\n+").count { it.trim().isNotEmpty() }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${inputText.length} caracteres • $paragraphsCount párrafos",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            // "Leer todo" saves to history
                            FilledTonalButton(
                                onClick = {
                                    if (inputText.isNotBlank()) {
                                        viewModel.playCurrentText()
                                    }
                                },
                                enabled = inputText.isNotBlank(),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Leer Todo", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }

                            TextButton(
                                onClick = { viewModel.openExportDialog(inputText) },
                                enabled = inputText.isNotBlank(),
                                modifier = Modifier.testTag("export_audio_action_btn"),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Exportar", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}

@Composable
private fun FloatingBubbleCard(
    isActive: Boolean,
    onToggle: (Boolean) -> Unit,
    onReadClipboard: () -> Unit
) {
    val cardBg by animateColorAsState(
        targetValue = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        label = "card_bg"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(
                                if (isActive) StudioPrimary else MaterialTheme.colorScheme.surfaceVariant,
                                CircleShape
                            )
                            .border(
                                2.dp,
                                if (isActive) Color.White else Color.Transparent,
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.VolumeUp,
                            contentDescription = null,
                            tint = if (isActive) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = "Círculo Flotante TTS",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isActive) "Activo sobre otras apps" else "Desactivado",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Switch(
                    checked = isActive,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.primary,
                        checkedTrackColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    modifier = Modifier.testTag("floating_bubble_switch")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Al hacer clic en el círculo flotante en cualquier pantalla o app, leerá inmediatamente el texto copiado en el portapapeles.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            AnimatedVisibility(visible = isActive) {
                Column {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onReadClipboard,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("test_read_clipboard_btn")
                    ) {
                        Icon(imageVector = Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Probar Lectura de Portapapeles Ahora")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ParagraphItemCard(
    index: Int,
    text: String,
    isPlaying: Boolean,
    isSelected: Boolean,
    isPaused: Boolean,
    currentSentenceText: String = "",
    onClick: () -> Unit,
    onDoubleClick: () -> Unit = {}
) {
    val borderColor by animateColorAsState(
        targetValue = when {
            isPlaying -> StatusPlaying
            isSelected -> Color(0xFFFBC02D)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        },
        label = "border_color"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            isPlaying -> MaterialTheme.colorScheme.primary
            isSelected -> Color(0xFFFFEE58).copy(alpha = 0.35f) // Yellowish background on click
            else -> MaterialTheme.colorScheme.surface
        },
        label = "bg_color"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(if (isPlaying || isSelected) 2.dp else 1.dp, borderColor, RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onDoubleClick = onDoubleClick
            )
            .testTag("paragraph_card_$index"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Index & Status Badge
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(
                        when {
                            isPlaying -> StatusPlaying
                            isSelected -> Color(0xFFFBC02D)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isPlaying) {
                    Icon(
                        imageVector = if (isPaused) Icons.Default.Pause else Icons.Default.VolumeUp,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Text(
                        text = "${index + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                if (isPlaying && currentSentenceText.isNotBlank() && text.contains(currentSentenceText)) {
                    val sIdx = text.indexOf(currentSentenceText)
                    val before = text.substring(0, sIdx)
                    val sentence = text.substring(sIdx, sIdx + currentSentenceText.length)
                    val after = text.substring(sIdx + currentSentenceText.length)
                    val annotated = buildAnnotatedString {
                        append(before)
                        withStyle(SpanStyle(fontWeight = FontWeight.Black, color = Color.White, background = Color.White.copy(alpha = 0.25f))) {
                            append(sentence)
                        }
                        append(after)
                    }
                    Text(
                        text = annotated,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        lineHeight = 20.sp
                    )
                } else {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isPlaying || isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isPlaying) Color.White else MaterialTheme.colorScheme.onSurface,
                        lineHeight = 20.sp
                    )
                }
            }
        }
    }
}
