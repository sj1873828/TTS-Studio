package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NavigateBefore
import androidx.compose.material.icons.filled.NavigateNext
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.TtsPlaybackState
import com.example.data.local.SavedArticleEntity
import com.example.ui.MainViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SavedArticlesScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val articles by viewModel.savedArticles.collectAsStateWithLifecycle()
    val searchQuery by viewModel.articleSearchQuery.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val isPlaylistPlaying by viewModel.isPlaylistPlaying.collectAsStateWithLifecycle()
    val currentArticleIndex by viewModel.currentPlaylistArticleIndex.collectAsStateWithLifecycle()
    val isSyncingListas by viewModel.isSyncingListas.collectAsStateWithLifecycle()
    val isTtsPlaying = ttsState.playbackState == TtsPlaybackState.PLAYING
    val viewingArticleSummaryMap by viewModel.viewingArticleSummaryMap.collectAsStateWithLifecycle()
    val articlesFilterMode by viewModel.articlesFilterMode.collectAsStateWithLifecycle()
    val activeFullscreenArticle by viewModel.activeFullscreenArticle.collectAsStateWithLifecycle()

    if (activeFullscreenArticle != null) {
        ArticleFullscreenReaderScreen(
            article = activeFullscreenArticle!!,
            viewModel = viewModel,
            onClose = { viewModel.closeFullscreenArticle() }
        )
        return
    }

    LaunchedEffect(Unit) {
        viewModel.checkAndSyncWebDavListasOnOpen()
    }

    var articleToDelete by remember { mutableStateOf<SavedArticleEntity?>(null) }
    var summaryToDeleteFromArticle by remember { mutableStateOf<SavedArticleEntity?>(null) }
    var showDeleteAllArticlesConfirm by remember { mutableStateOf(false) }
    var showListasMenu by remember { mutableStateOf(false) }
    var showSummarizeAllDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    // Summarize ALL Articles Confirmation Dialog
    if (showSummarizeAllDialog) {
        val unsummarizedCount = articles.count { it.aiSummary.isNullOrBlank() }
        AlertDialog(
            onDismissRequest = { showSummarizeAllDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = { Text("Resumir con IA") },
            text = {
                Text(
                    if (unsummarizedCount > 0)
                        "¿Deseas resumir automáticamente $unsummarizedCount artículos pendientes con tu modelo de IA? Se ejecutará en segundo plano con notificación activa aunque bloquees la pantalla."
                    else
                        "Todos los artículos de tu lista ya cuentan con un resumen generado por IA."
                )
            },
            confirmButton = {
                if (unsummarizedCount > 0) {
                    Button(
                        onClick = {
                            viewModel.summarizeAllArticlesWithAi()
                            showSummarizeAllDialog = false
                        }
                    ) {
                        Text("Iniciar ($unsummarizedCount)")
                    }
                } else {
                    Button(onClick = { showSummarizeAllDialog = false }) {
                        Text("Aceptar")
                    }
                }
            },
            dismissButton = {
                if (unsummarizedCount > 0) {
                    TextButton(onClick = { showSummarizeAllDialog = false }) {
                        Text("Cancelar")
                    }
                }
            }
        )
    }

    // Delete AI Summary Confirmation Dialog
    if (summaryToDeleteFromArticle != null) {
        AlertDialog(
            onDismissRequest = { summaryToDeleteFromArticle = null },
            title = { Text("Eliminar Resumen IA") },
            text = { Text("¿Deseas eliminar el resumen de IA generado para '${summaryToDeleteFromArticle?.title}'?") },
            confirmButton = {
                Button(
                    onClick = {
                        summaryToDeleteFromArticle?.let { viewModel.deleteArticleAiSummary(it.id) }
                        summaryToDeleteFromArticle = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Eliminar Resumen")
                }
            },
            dismissButton = {
                TextButton(onClick = { summaryToDeleteFromArticle = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Delete Confirmation Dialog
    if (articleToDelete != null) {
        AlertDialog(
            onDismissRequest = { articleToDelete = null },
            title = { Text("Eliminar Artículo") },
            text = { Text("¿Deseas eliminar '${articleToDelete?.title}' de tu lista de lectura?") },
            confirmButton = {
                Button(
                    onClick = {
                        articleToDelete?.let { viewModel.deleteArticle(it.id) }
                        articleToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { articleToDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Delete ALL Articles Confirmation Dialog
    if (showDeleteAllArticlesConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteAllArticlesConfirm = false },
            title = { Text("Eliminar todos los artículos") },
            text = { Text("¿Estás seguro de que deseas vaciar tu lista de lectura y eliminar todos los artículos? Esta acción no se puede deshacer.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteAllArticles()
                        showDeleteAllArticlesConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Eliminar Todos")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllArticlesConfirm = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(modifier = Modifier.height(4.dp))

        // Header Title
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.LibraryBooks,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Listas de Lectura",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(
                    onClick = { viewModel.syncWebDavListas(showToast = true) },
                    modifier = Modifier.size(32.dp).testTag("listas_sync_button")
                ) {
                    if (isSyncingListas) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = "Sincronizar WebDAV (/Listas)",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Play / Pause sequential playback icon button
                IconButton(
                    onClick = { viewModel.togglePlaylistPlayPause() },
                    enabled = articles.isNotEmpty(),
                    modifier = Modifier.size(32.dp).testTag("listas_play_sequential_button")
                ) {
                    Icon(
                        imageVector = if (isTtsPlaying && isPlaylistPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Reproducción secuencial de artículos",
                        tint = if (isPlaylistPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // 3-dots vertical menu icon
                Box {
                    IconButton(
                        onClick = { showListasMenu = true },
                        modifier = Modifier.size(32.dp).testTag("listas_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Opciones de lista",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showListasMenu,
                        onDismissRequest = { showListasMenu = false }
                    ) {
                        // 1. Reproducción secuencial
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (isPlaylistPlaying) "Pausar reproducción secuencial"
                                    else "Reproducir toda la lista secuencialmente"
                                )
                            },
                            onClick = {
                                showListasMenu = false
                                viewModel.togglePlaylistPlayPause()
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isTtsPlaying && isPlaylistPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            enabled = articles.isNotEmpty()
                        )

                        // 2. Exportar todos los artículos a audio
                        DropdownMenuItem(
                            text = { Text("Exportar toda la lista a audio") },
                            onClick = {
                                showListasMenu = false
                                viewModel.exportAllArticlesToAudio()
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.AudioFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            },
                            enabled = articles.isNotEmpty()
                        )

                        // 3. Filtrar por resúmenes hechos por IA
                        val aiCount = articles.count { !it.aiSummary.isNullOrBlank() }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (articlesFilterMode == "AI_SUMMARY") "Mostrar todos los artículos"
                                    else "Filtrar por resumen IA ($aiCount)"
                                )
                            },
                            onClick = {
                                showListasMenu = false
                                viewModel.articlesFilterMode.value = if (articlesFilterMode == "AI_SUMMARY") "ALL" else "AI_SUMMARY"
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        )

                        // 4. Resumir artículos pendientes con IA
                        DropdownMenuItem(
                            text = { Text("Resumir artículos con IA") },
                            onClick = {
                                showListasMenu = false
                                showSummarizeAllDialog = true
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            enabled = articles.isNotEmpty()
                        )

                        // 5. Eliminar todos los artículos
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "Eliminar todos los artículos",
                                    color = if (articles.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                )
                            },
                            onClick = {
                                showListasMenu = false
                                showDeleteAllArticlesConfirm = true
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = null,
                                    tint = if (articles.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                )
                            },
                            enabled = articles.isNotEmpty()
                        )
                    }
                }
            }
        }

        // 1. Search Filter Field
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { viewModel.articleSearchQuery.value = it },
            placeholder = { Text("Buscar artículos guardados...") },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("article_search_input"),
            shape = RoundedCornerShape(16.dp),
            singleLine = true,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.articleSearchQuery.value = "" }) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Limpiar búsqueda"
                        )
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
        )

        // 2. Compact Actions & Sequential Controls Card (Reduced space for maximum article visibility)
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                // Top sub-row: Sequential controls & Export button side by side
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Left: Sequential Playback indicator and mini controls
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Previous (<)
                        IconButton(
                            onClick = { viewModel.playPreviousArticleInPlaylist() },
                            enabled = articles.isNotEmpty(),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NavigateBefore,
                                contentDescription = "Artículo anterior",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Play / Pause
                        FilledIconButton(
                            onClick = { viewModel.togglePlaylistPlayPause() },
                            enabled = articles.isNotEmpty(),
                            modifier = Modifier.size(34.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Icon(
                                imageVector = if (isTtsPlaying && isPlaylistPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Reproducir / Pausar Lista",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Next (>)
                        IconButton(
                            onClick = { viewModel.playNextArticleInPlaylist() },
                            enabled = articles.isNotEmpty(),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NavigateNext,
                                contentDescription = "Siguiente artículo",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (articles.isNotEmpty() && isPlaylistPlaying) "Leyendo ${currentArticleIndex + 1}/${articles.size}" else "Secuencial",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isPlaylistPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Right: Compact Export Audio button & Summarize all
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Summarize All pending articles with AI
                        IconButton(
                            onClick = { showSummarizeAllDialog = true },
                            modifier = Modifier.size(32.dp).testTag("summarize_all_articles_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Resumir artículos con IA",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Export Audio List button
                        FilledTonalButton(
                            onClick = { viewModel.exportAllArticlesToAudio() },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp).testTag("export_all_articles_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AudioFile,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Exportar audio",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Bottom sub-row: View tabs / filter chips ("Todos" vs "Resumidos IA")
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val aiCount = articles.count { !it.aiSummary.isNullOrBlank() }

                    FilterChip(
                        selected = articlesFilterMode == "ALL",
                        onClick = { viewModel.articlesFilterMode.value = "ALL" },
                        label = { Text("Todos (${articles.size})", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.height(28.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )

                    FilterChip(
                        selected = articlesFilterMode == "AI_SUMMARY",
                        onClick = { viewModel.articlesFilterMode.value = "AI_SUMMARY" },
                        label = { Text("Resumen IA ($aiCount)", style = MaterialTheme.typography.labelSmall) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp)
                            )
                        },
                        modifier = Modifier.height(28.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    )
                }
            }
        }

        // 4. Articles List
        val displayedArticles = remember(articles, articlesFilterMode) {
            if (articlesFilterMode == "AI_SUMMARY") {
                articles.filter { !it.aiSummary.isNullOrBlank() }
            } else {
                articles
            }
        }

        if (displayedArticles.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (articlesFilterMode == "AI_SUMMARY") Icons.Default.AutoAwesome else Icons.Default.Bookmark,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.outlineVariant
                    )
                    Text(
                        text = if (articlesFilterMode == "AI_SUMMARY") "No hay artículos con resumen IA" else if (searchQuery.isNotEmpty()) "No se encontraron artículos" else "Tu lista está vacía",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (articlesFilterMode == "AI_SUMMARY") "Toca el icono de varita mágica o estrella IA en cualquier artículo para resumirlo." else if (searchQuery.isNotEmpty()) "Prueba con otra palabra clave" else "Guarda artículos desde el Navegador o comparte enlaces desde otras apps.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(horizontal = 32.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                itemsIndexed(displayedArticles, key = { _, art -> art.id }) { index, article ->
                    val isCurrentlyPlaying = isTtsPlaying && isPlaylistPlaying && currentArticleIndex == index
                    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }
                    val formattedDate = remember(article.dateAdded) { dateFormat.format(Date(article.dateAdded)) }
                    val hasSummary = !article.aiSummary.isNullOrBlank()
                    val isShowingSummary = viewingArticleSummaryMap[article.id] ?: (articlesFilterMode == "AI_SUMMARY" && hasSummary)
                    val activeText = if (isShowingSummary && hasSummary) article.aiSummary!! else article.cleanText
                    val paragraphCount = remember(activeText) {
                        activeText.split(Regex("\n{2,}")).filter { it.isNotBlank() }.size.coerceAtLeast(1)
                    }

                    LaunchedEffect(article.id, article.imageUrl, article.url) {
                        if (article.imageUrl.isBlank() && article.url.isNotBlank()) {
                            viewModel.loadArticleImageIfMissing(article)
                        }
                    }

                    ElevatedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("article_card_${article.id}"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = if (isCurrentlyPlaying) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            // Site Name & Date badge
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Language,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = article.siteName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Text(
                                    text = formattedDate,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Article Title
                            Text(
                                text = article.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.openFullscreenArticle(article) }
                                    .testTag("article_title_click_${article.id}")
                            )

                            // Article Image (debajo del título)
                            if (article.imageUrl.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                AsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current)
                                        .data(article.imageUrl)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = article.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                        .clickable { viewModel.openFullscreenArticle(article) }
                                        .testTag("article_image_${article.id}")
                                )
                            }

                            // Article URL Hyperlink
                            if (article.url.isNotBlank()) {
                                Spacer(modifier = Modifier.height(if (article.imageUrl.isNotBlank()) 8.dp else 4.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            viewModel.openNewTab(article.url)
                                            viewModel.currentTab.value = 4
                                        }
                                        .padding(vertical = 2.dp)
                                        .testTag("article_url_link_${article.id}"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Language,
                                        contentDescription = "Abrir URL en nueva pestaña",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = article.url,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = MaterialTheme.colorScheme.primary,
                                            textDecoration = TextDecoration.Underline,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Toggle between original text and AI summary (if summary exists)
                            if (hasSummary) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = !isShowingSummary,
                                        onClick = { viewModel.toggleArticleAiView(article.id, false) },
                                        label = { Text("Texto Completo", style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.height(28.dp)
                                    )
                                    FilterChip(
                                        selected = isShowingSummary,
                                        onClick = { viewModel.toggleArticleAiView(article.id, true) },
                                        label = { Text("Resumen IA", style = MaterialTheme.typography.labelSmall) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.AutoAwesome,
                                                contentDescription = null,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        },
                                        modifier = Modifier.height(28.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                    )
                                    Spacer(modifier = Modifier.weight(1f))
                                    IconButton(
                                        onClick = { summaryToDeleteFromArticle = article },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Eliminar solo resumen IA",
                                            tint = MaterialTheme.colorScheme.outline,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }

                            // Article Snippet / Summary text
                            Text(
                                text = activeText.take(200).replace("\n", " "),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isShowingSummary && hasSummary) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            // Stats & Action Buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isShowingSummary && hasSummary) "Resumen IA • $paragraphCount párrafos" else "$paragraphCount párrafos • ~${(article.cleanText.length / 900).coerceAtLeast(1)} min",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    // 0. Fullscreen Text File / RSS Reader Icon
                                    IconButton(
                                        onClick = { viewModel.openFullscreenArticle(article) },
                                        modifier = Modifier.size(36.dp).testTag("read_fullscreen_article_${article.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Description,
                                            contentDescription = "Leer artículo completo en pantalla completa (Modo RSS)",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    // AI Summarize Icon Button
                                    IconButton(
                                        onClick = { viewModel.summarizeArticleWithAi(article.id) },
                                        modifier = Modifier.size(36.dp).testTag("summarize_article_${article.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = "Resumir con IA",
                                            tint = if (hasSummary) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline
                                        )
                                    }

                                    // 1. Play / Listen (uses summary if selected)
                                    IconButton(
                                        onClick = { viewModel.playSingleSavedArticle(article, useSummary = isShowingSummary && hasSummary) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Escuchar artículo",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    // 2. Grabar a audio (Export) (uses summary if selected)
                                    IconButton(
                                        onClick = { viewModel.exportSingleArticle(article, useSummary = isShowingSummary && hasSummary) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AudioFile,
                                            contentDescription = "Grabar a audio",
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                    }

                                    // 3. Compartir (Share)
                                    IconButton(
                                        onClick = {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                val prefix = if (isShowingSummary && hasSummary) "${article.title} (Resumen IA)" else article.title
                                                putExtra(Intent.EXTRA_SUBJECT, prefix)
                                                val shareBody = if (article.url.isNotBlank()) "$prefix\n\n${article.url}\n\n$activeText" else "$prefix\n\n$activeText"
                                                putExtra(Intent.EXTRA_TEXT, shareBody)
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, "Compartir artículo"))
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Share,
                                            contentDescription = "Compartir artículo",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    // 4. Borrar (Delete)
                                    IconButton(
                                        onClick = { articleToDelete = article },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Eliminar artículo",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
