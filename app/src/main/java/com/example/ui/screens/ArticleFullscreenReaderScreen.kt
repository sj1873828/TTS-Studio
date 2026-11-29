package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.audio.TtsPlaybackState
import com.example.data.local.SavedArticleEntity
import com.example.ui.MainViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArticleFullscreenReaderScreen(
    article: SavedArticleEntity,
    viewModel: MainViewModel,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val isRedownloading by viewModel.isRedownloadingReadability.collectAsStateWithLifecycle()
    val currentPlayingArticleId by viewModel.currentPlayingArticleId.collectAsStateWithLifecycle()

    val isThisArticlePlaying = (currentPlayingArticleId == article.id && ttsState.playbackState != TtsPlaybackState.IDLE)
    val isThisArticlePlayingActive = (isThisArticlePlaying && ttsState.playbackState == TtsPlaybackState.PLAYING)

    val paragraphs = remember(article.cleanText) {
        val list = article.cleanText.split(Regex("\n{2,}")).map { it.trim() }.filter { it.isNotEmpty() }
        if (list.isEmpty()) listOf(article.cleanText) else list
    }

    val listState = rememberLazyListState()



    val dateFormat = remember { SimpleDateFormat("dd 'de' MMMM, yyyy", Locale.getDefault()) }
    val formattedDate = remember(article.dateAdded) { dateFormat.format(Date(article.dateAdded)) }
    val wordCount = remember(article.cleanText) { article.cleanText.split(Regex("\\s+")).count { it.isNotBlank() } }
    val readMinutes = (wordCount / 180).coerceAtLeast(1)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = article.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${article.siteName} • Lector RSS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("fullscreen_reader_back_btn")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver a listas"
                        )
                    }
                },
                actions = {
                    // Readability Re-Download Icon
                    if (isRedownloading) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .size(24.dp)
                                .padding(end = 8.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        IconButton(
                            onClick = { viewModel.redownloadArticleWithReadability(article) },
                            modifier = Modifier.testTag("readability_redownload_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Volver a descargar con Readability",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // TTS Play / Pause
                    IconButton(
                        onClick = {
                            if (isThisArticlePlaying) {
                                viewModel.togglePlayPauseTts()
                            } else {
                                viewModel.playArticleFromParagraph(article, if (ttsState.currentParagraphIndex >= 0 && isThisArticlePlaying) ttsState.currentParagraphIndex else 0)
                            }
                        },
                        modifier = Modifier.testTag("fullscreen_reader_play_btn")
                    ) {
                        Icon(
                            imageVector = if (isThisArticlePlayingActive) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Reproducir o pausar artículo",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    // Audio Export
                    IconButton(onClick = { viewModel.exportSingleArticle(article) }) {
                        Icon(
                            imageVector = Icons.Default.AudioFile,
                            contentDescription = "Exportar a archivo de audio",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }

                    // Share
                    IconButton(
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, article.title)
                                val body = if (article.url.isNotBlank()) "${article.title}\n\n${article.url}\n\n${article.cleanText}" else "${article.title}\n\n${article.cleanText}"
                                putExtra(Intent.EXTRA_TEXT, body)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Compartir artículo"))
                        }
                    ) {
                        Icon(imageVector = Icons.Default.Share, contentDescription = "Compartir")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
    ) { paddingValues ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 18.dp),
            contentPadding = PaddingValues(top = 10.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. AI Summary Section (Top of the article if available)
            if (!article.aiSummary.isNullOrBlank()) {
                item {
                    ElevatedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fullscreen_ai_summary_card"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Resumen Inteligente de IA",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(
                                        onClick = {
                                            clipboardManager.setText(AnnotatedString(article.aiSummary!!))
                                            viewModel.showSnackbar("Resumen copiado al portapapeles")
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = "Copiar resumen",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            viewModel.playSingleSavedArticle(article, useSummary = true)
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Escuchar resumen",
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = article.aiSummary!!,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                lineHeight = 22.sp
                            )
                        }
                    }
                }
            }

            // 2. Article Title & Metadata Header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Language,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = article.siteName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Text(
                            text = "$formattedDate • ~$readMinutes min",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Main Headline Title
                    Text(
                        text = article.title,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 32.sp
                    )

                    // Hero Image if present
                    if (article.imageUrl.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(article.imageUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = article.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        )
                    }

                    // URL link
                    if (article.url.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    viewModel.openNewTab(article.url)
                                    viewModel.currentTab.value = 4
                                    onClose()
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.OpenInBrowser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = article.url,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.primary,
                                    textDecoration = TextDecoration.Underline
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Reading guidance badge
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.VolumeUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Toca cualquier párrafo para reproducirlo de inmediato desde ese punto.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 3. Paragraph by Paragraph Content (Interactive, SPA-style highlighting & tap-to-play)
            itemsIndexed(paragraphs) { pIndex, paragraphText ->
                val isCurrentlyReadingThis = (isThisArticlePlaying && ttsState.currentParagraphIndex == pIndex)
                val isPaused = (isCurrentlyReadingThis && ttsState.playbackState == TtsPlaybackState.PAUSED)

                val cardBg by animateColorAsState(
                    targetValue = if (isCurrentlyReadingThis) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    label = "p_bg"
                )

                val borderColor by animateColorAsState(
                    targetValue = if (isCurrentlyReadingThis) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    },
                    label = "p_border"
                )

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .border(
                            width = if (isCurrentlyReadingThis) 2.dp else 1.dp,
                            color = borderColor,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable {
                            // Tap on any paragraph plays starting exactly from this paragraph!
                            viewModel.playArticleFromParagraph(article, pIndex)
                        }
                        .testTag("article_paragraph_$pIndex"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        // Paragraph indicator badge
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .background(
                                    if (isCurrentlyReadingThis) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isCurrentlyReadingThis) {
                                Icon(
                                    imageVector = if (isPaused) Icons.Default.Pause else Icons.Default.VolumeUp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Text(
                                    text = "${pIndex + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        // Paragraph Text with Sentence Highlighting if active
                        Column(modifier = Modifier.weight(1f)) {
                            if (isCurrentlyReadingThis && ttsState.currentSentenceText.isNotBlank() && paragraphText.contains(ttsState.currentSentenceText)) {
                                val sIdx = paragraphText.indexOf(ttsState.currentSentenceText)
                                val before = paragraphText.substring(0, sIdx)
                                val sentence = paragraphText.substring(sIdx, sIdx + ttsState.currentSentenceText.length)
                                val after = paragraphText.substring(sIdx + ttsState.currentSentenceText.length)

                                val annotated = buildAnnotatedString {
                                    append(before)
                                    withStyle(
                                        SpanStyle(
                                            fontWeight = FontWeight.Bold,
                                            background = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    ) {
                                        append(sentence)
                                    }
                                    append(after)
                                }

                                Text(
                                    text = annotated,
                                    style = MaterialTheme.typography.bodyLarge,
                                    lineHeight = 26.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            } else {
                                Text(
                                    text = paragraphText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    lineHeight = 26.sp,
                                    fontWeight = if (isCurrentlyReadingThis) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isCurrentlyReadingThis) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
