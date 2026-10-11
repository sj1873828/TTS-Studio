package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.HttpAuthHandler
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NavigateBefore
import androidx.compose.material.icons.filled.NavigateNext
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Segment
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.TtsPlaybackState
import com.example.browser.ArticleExtractor
import com.example.ui.MainViewModel
import com.example.ui.components.AudioRecordingsSettingsDialog
import com.example.ui.components.BrowserTabsManagerDialog
import com.example.ui.components.GlobalTtsPlayer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TtsWebAppInterface(
    private val onParagraphSelected: (Int, String) -> Unit,
    private val onParagraphDoubleClicked: (Int, String) -> Unit
) {
    @JavascriptInterface
    fun onParagraphSelected(index: Int, text: String?) {
        onParagraphSelected(index, text ?: "")
    }

    @JavascriptInterface
    fun onParagraphDoubleClicked(index: Int, text: String?) {
        onParagraphDoubleClicked(index, text ?: "")
    }

    @JavascriptInterface
    fun onParagraphClicked(index: Int, text: String?) {
        onParagraphDoubleClicked(index, text ?: "")
    }

    @JavascriptInterface
    fun onParagraphClicked(text: String?) {
        onParagraphDoubleClicked(0, text ?: "")
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val browserUrl by viewModel.browserUrl.collectAsStateWithLifecycle()
    val isParagraphReading by viewModel.isParagraphReadingActive.collectAsStateWithLifecycle()
    val isReadabilityActive by viewModel.isReadabilityActive.collectAsStateWithLifecycle()
    val currentParagraphIndex by viewModel.currentBrowserParagraphIndex.collectAsStateWithLifecycle()
    val currentArticle by viewModel.currentWebArticle.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val isTtsPlaying = ttsState.playbackState == TtsPlaybackState.PLAYING

    val browserTabs by viewModel.browserTabs.collectAsStateWithLifecycle()
    val activeTabIndex by viewModel.activeBrowserTabIndex.collectAsStateWithLifecycle()
    val defaultAudioFormat by viewModel.defaultAudioFormat.collectAsStateWithLifecycle()

    val isFloatingBubbleActive by viewModel.isFloatingBubbleActive.collectAsStateWithLifecycle()
    val webHistory by viewModel.webHistory.collectAsStateWithLifecycle()
    val isSyncingBrowserHistory by viewModel.isSyncingBrowserHistory.collectAsStateWithLifecycle()

    var showWebHistoryDialog by remember { mutableStateOf(false) }

    // HTTP Auth state
    var pendingHttpAuthHandler by remember { mutableStateOf<HttpAuthHandler?>(null) }
    var pendingHttpAuthHost by remember { mutableStateOf("") }
    var pendingHttpAuthRealm by remember { mutableStateOf("") }
    var authUsername by remember { mutableStateOf("") }
    var authPassword by remember { mutableStateOf("") }
    var authSaveInCache by remember { mutableStateOf(true) }
    var authPasswordVisible by remember { mutableStateOf(false) }

    var urlInputText by remember(browserUrl) { mutableStateOf(browserUrl) }
    var pageProgress by remember { mutableFloatStateOf(0f) }
    var isPageLoading by remember { mutableStateOf(false) }
    var showOptionsMenu by remember { mutableStateOf(false) }
    var showTabsMenu by remember { mutableStateOf(false) }
    var showHomeUrlDialog by remember { mutableStateOf(false) }
    var showTabsManagerDialog by remember { mutableStateOf(false) }
    var showAudioRecordingsSettingsDialog by remember { mutableStateOf(false) }

    var clipboardUrlToSuggest by remember { mutableStateOf<String?>(null) }
    var showClipboardSuggestion by remember { mutableStateOf(false) }
    var totalSwipeDrag by remember { mutableFloatStateOf(0f) }

    val defaultBrowserUrl by viewModel.defaultBrowserUrl.collectAsStateWithLifecycle()
    var homeUrlInput by remember(showHomeUrlDialog) { mutableStateOf(defaultBrowserUrl) }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    // Intercept back button in Browser: Go back in history if possible, otherwise stay on page (do not exit app)
    BackHandler(enabled = true) {
        if (webViewRef?.canGoBack() == true) {
            webViewRef?.goBack()
        }
    }

    val context = LocalContext.current

    fun checkClipboardForUrl() {
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            if (clipboard != null && clipboard.hasPrimaryClip() && (clipboard.primaryClip?.itemCount ?: 0) > 0) {
                val clipText = clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
                if (!clipText.isNullOrBlank() && (clipText.startsWith("http://", true) || clipText.startsWith("https://", true) || (clipText.contains(".") && !clipText.contains(" ")))) {
                    val formatted = if (clipText.startsWith("http://", true) || clipText.startsWith("https://", true)) clipText else "https://$clipText"
                    clipboardUrlToSuggest = formatted
                    showClipboardSuggestion = true
                    return
                }
            }
        } catch (_: Exception) {}
        showClipboardSuggestion = false
        clipboardUrlToSuggest = null
    }

    if (showTabsManagerDialog) {
        BrowserTabsManagerDialog(
            tabs = browserTabs,
            activeTabIndex = activeTabIndex,
            onSelectTab = { index ->
                viewModel.selectBrowserTab(index)
                webViewRef?.loadUrl(viewModel.browserUrl.value)
                showTabsManagerDialog = false
            },
            onCloseTab = { index ->
                viewModel.closeBrowserTab(index)
                webViewRef?.loadUrl(viewModel.browserUrl.value)
            },
            onCloseAllTabs = {
                viewModel.closeAllTabs()
                webViewRef?.loadUrl(viewModel.browserUrl.value)
            },
            onNewTab = {
                viewModel.openNewTab()
                webViewRef?.loadUrl(viewModel.browserUrl.value)
                showTabsManagerDialog = false
            },
            onDismiss = { showTabsManagerDialog = false }
        )
    }

    if (showAudioRecordingsSettingsDialog) {
        AudioRecordingsSettingsDialog(
            isOpen = true,
            currentDefaultFormat = defaultAudioFormat,
            onDismiss = { showAudioRecordingsSettingsDialog = false },
            onSaveDefaultFormat = { viewModel.setDefaultAudioFormat(it) }
        )
    }

    if (showHomeUrlDialog) {
        AlertDialog(
            onDismissRequest = { showHomeUrlDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Home, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Página de Inicio")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Introduce la URL que se cargará por defecto al abrir el navegador:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = homeUrlInput,
                        onValueChange = { homeUrlInput = it },
                        placeholder = { Text("https://search.brave.com/") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = homeUrlInput.trim().ifBlank { "https://search.brave.com/" }
                        viewModel.setDefaultBrowserUrl(clean)
                        showHomeUrlDialog = false
                    }
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showHomeUrlDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // ================= HTTP AUTH DIALOG =================
    if (pendingHttpAuthHandler != null) {
        val handler = pendingHttpAuthHandler!!
        val host = pendingHttpAuthHost
        val realm = pendingHttpAuthRealm
        AlertDialog(
            onDismissRequest = {
                handler.cancel()
                pendingHttpAuthHandler = null
            },
            icon = {
                Icon(
                    imageVector = Icons.Default.Language,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = "Autenticación HTTP",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "El servidor $host solicita autenticación${if (realm.isNotBlank()) " ($realm)" else ""}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = authUsername,
                        onValueChange = { authUsername = it },
                        label = { Text("Usuario") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = authPassword,
                        onValueChange = { authPassword = it },
                        label = { Text("Contraseña") },
                        singleLine = true,
                        visualTransformation = if (authPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { authPasswordVisible = !authPasswordVisible }) {
                                Icon(
                                    imageVector = if (authPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (authPasswordVisible) "Ocultar" else "Mostrar"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { authSaveInCache = !authSaveInCache }
                    ) {
                        Checkbox(
                            checked = authSaveInCache,
                            onCheckedChange = { authSaveInCache = it }
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Guardar credenciales en caché",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val user = authUsername.trim()
                        val pass = authPassword
                        if (authSaveInCache) {
                            viewModel.saveCachedHttpAuth(host, user, pass)
                        }
                        webViewRef?.setHttpAuthUsernamePassword(host, realm, user, pass)
                        handler.proceed(user, pass)
                        pendingHttpAuthHandler = null
                        authUsername = ""
                        authPassword = ""
                    }
                ) {
                    Text("Acceder")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        handler.cancel()
                        pendingHttpAuthHandler = null
                        authUsername = ""
                        authPassword = ""
                    }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    // ================= WEB HISTORY DIALOG =================
    if (showWebHistoryDialog) {
        var historySearchQuery by remember { mutableStateOf("") }
        var showConfirmClearHistory by remember { mutableStateOf(false) }

        val filteredHistory = remember(webHistory, historySearchQuery) {
            if (historySearchQuery.isBlank()) {
                webHistory
            } else {
                val q = historySearchQuery.lowercase().trim()
                webHistory.filter {
                    it.title.lowercase().contains(q) || it.url.lowercase().contains(q)
                }
            }
        }

        AlertDialog(
            onDismissRequest = { showWebHistoryDialog = false },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Historial",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Sincronizar con WebDAV
                        IconButton(
                            onClick = { viewModel.syncBrowserHistoryToWebDAV(showToast = true) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            if (isSyncingBrowserHistory) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = "Sincronizar historial con WebDAV",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        // Vaciar historial
                        if (webHistory.isNotEmpty()) {
                            IconButton(
                                onClick = { showConfirmClearHistory = true },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Vaciar Historial",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp)
                ) {
                    // Search bar
                    OutlinedTextField(
                        value = historySearchQuery,
                        onValueChange = { historySearchQuery = it },
                        placeholder = { Text("Buscar en historial...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            if (historySearchQuery.isNotBlank()) {
                                IconButton(onClick = { historySearchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Limpiar búsqueda",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    )

                    if (filteredHistory.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (historySearchQuery.isBlank()) "No hay páginas en el historial" else "Sin resultados",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(filteredHistory, key = { it.id }) { item ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            showWebHistoryDialog = false
                                            urlInputText = item.url
                                            showClipboardSuggestion = false
                                            viewModel.loadBrowserUrl(item.url)
                                            webViewRef?.loadUrl(item.url)
                                        },
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title.ifBlank { item.url },
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = item.url,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = dateFormat.format(Date(item.visitedAt)),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(
                                            onClick = { viewModel.deleteWebHistoryItem(item.id) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Clear,
                                                contentDescription = "Eliminar de historial",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showWebHistoryDialog = false }) {
                    Text("Cerrar")
                }
            }
        )

        if (showConfirmClearHistory) {
            AlertDialog(
                onDismissRequest = { showConfirmClearHistory = false },
                title = { Text("Vaciar Historial") },
                text = { Text("¿Deseas eliminar todas las páginas del historial local y del servidor WebDAV?") },
                confirmButton = {
                    Button(
                        onClick = {
                            showConfirmClearHistory = false
                            viewModel.clearWebHistory()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Vaciar")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showConfirmClearHistory = false }) {
                        Text("Cancelar")
                    }
                }
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Page Loading Progress Bar
        if (isPageLoading && pageProgress < 1.0f) {
            LinearProgressIndicator(
                progress = { pageProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.Transparent
            )
        }

        // =========================================================================
        // MAIN BROWSER CONTENT AREA
        // =========================================================================
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (isReadabilityActive && currentArticle != null) {
                // ================= READABILITY CLEAN VIEW =================
                val article = currentArticle!!
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Column {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.padding(bottom = 8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MenuBook,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Modo Lectura • ${article.siteName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Text(
                                text = article.title,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    itemsIndexed(article.paragraphs) { idx, para ->
                        val isCurrent = isTtsPlaying && ttsState.currentParagraphIndex == idx
                        val bg = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else Color.Transparent
                        val textColor = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface

                        @OptIn(ExperimentalFoundationApi::class)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(bg)
                                .combinedClickable(
                                    onClick = {
                                        viewModel.onParagraphSelectedFromWeb(idx, para)
                                    },
                                    onDoubleClick = {
                                        viewModel.onParagraphDoubleClickedFromWeb(idx, para)
                                    }
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = para,
                                style = MaterialTheme.typography.bodyLarge,
                                color = textColor,
                                lineHeight = MaterialTheme.typography.bodyLarge.lineHeight
                            )
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(30.dp))
                    }
                }
            } else {
                // ================= STANDARD WEBVIEW =================
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            settings.allowFileAccess = true
                            settings.allowContentAccess = true

                            addJavascriptInterface(
                                TtsWebAppInterface(
                                    onParagraphSelected = { idx, text ->
                                        viewModel.onParagraphSelectedFromWeb(idx, text)
                                    },
                                    onParagraphDoubleClicked = { idx, text ->
                                        viewModel.onParagraphDoubleClickedFromWeb(idx, text)
                                    }
                                ),
                                "AndroidTTS"
                            )

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    pageProgress = newProgress / 100f
                                    isPageLoading = newProgress < 100
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    val url = request?.url?.toString() ?: return false
                                    view?.loadUrl(url)
                                    viewModel.onBrowserUrlChanged(url)
                                    urlInputText = url
                                    return true
                                }

                                override fun onReceivedHttpAuthRequest(
                                    view: WebView?,
                                    handler: HttpAuthHandler?,
                                    host: String?,
                                    realm: String?
                                ) {
                                    val h = host ?: ""
                                    val r = realm ?: ""
                                    if (handler == null) return

                                    // 1. Check WebView's built-in credential cache
                                    val creds = view?.getHttpAuthUsernamePassword(h, r)
                                    if (creds != null && creds.size >= 2 && !creds[0].isNullOrBlank()) {
                                        handler.proceed(creds[0], creds[1])
                                        return
                                    }

                                    // 2. Check SharedPreferences cache in ViewModel
                                    val cached = viewModel.getCachedHttpAuth(h)
                                    if (cached != null && cached.first.isNotBlank()) {
                                        view?.setHttpAuthUsernamePassword(h, r, cached.first, cached.second)
                                        handler.proceed(cached.first, cached.second)
                                        return
                                    }

                                    // 3. Prompt user with dialog
                                    pendingHttpAuthHost = h
                                    pendingHttpAuthRealm = r
                                    authUsername = ""
                                    authPassword = ""
                                    authSaveInCache = true
                                    pendingHttpAuthHandler = handler
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    isPageLoading = true
                                    if (url != null) {
                                        viewModel.onBrowserUrlChanged(url)
                                        urlInputText = url
                                    }
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    isPageLoading = false
                                    // Inject reader script
                                    view?.evaluateJavascript(ArticleExtractor.getWebViewReaderScript(), null)

                                    // Record web visit in Room and WebDAV
                                    if (url != null && !url.startsWith("about:") && !url.startsWith("chrome:")) {
                                        val pageTitle = view?.title?.ifBlank { url } ?: url
                                        viewModel.recordWebVisit(url, pageTitle)
                                    }
                                }
                            }

                            loadUrl(browserUrl)
                            webViewRef = this
                        }
                    },
                    update = { view ->
                        webViewRef = view
                        if (view.url != browserUrl && browserUrl.isNotBlank()) {
                            view.loadUrl(browserUrl)
                        }
                    }
                )
            }
        }

        // =========================================================================
        // MINI-HEADER / COMPACT CONTROLS FOR "LECTURA POR PÁRRAFOS"
        // Shown just above the URL input bar
        // =========================================================================
        AnimatedVisibility(
            visible = isParagraphReading,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut()
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Segment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Lectura de Párrafos",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Previous Paragraph Button (<)
                        IconButton(
                            onClick = {
                                viewModel.playBrowserPreviousParagraph()
                                webViewRef?.evaluateJavascript(
                                    "window.__highlightParagraph && window.__highlightParagraph(${currentParagraphIndex - 1});",
                                    null
                                )
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NavigateBefore,
                                contentDescription = "Párrafo anterior",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Play / Pause Button
                        FilledIconButton(
                            onClick = { viewModel.togglePlayPauseTts() },
                            modifier = Modifier.size(36.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Icon(
                                imageVector = if (isTtsPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isTtsPlaying) "Pausar" else "Reproducir",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Next Paragraph Button (>)
                        IconButton(
                            onClick = {
                                viewModel.playBrowserNextParagraph()
                                webViewRef?.evaluateJavascript(
                                    "window.__highlightParagraph && window.__highlightParagraph(${currentParagraphIndex + 1});",
                                    null
                                )
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NavigateNext,
                                contentDescription = "Párrafo siguiente",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Readability Icon Button
                        IconButton(
                            onClick = { viewModel.toggleReadabilityMode() },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MenuBook,
                                contentDescription = "Modo Lectura Readability",
                                tint = if (isReadabilityActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // =========================================================================
        // URL INPUT & ACTIONS BAR WITH TAB SWIPE & CLIPBOARD SUGGESTION
        // =========================================================================
        // Floating Clipboard Suggestion Banner above URL Input
        AnimatedVisibility(
            visible = showClipboardSuggestion && !clipboardUrlToSuggest.isNullOrBlank(),
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 }
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clickable {
                        clipboardUrlToSuggest?.let { clipUrl ->
                            urlInputText = clipUrl
                            showClipboardSuggestion = false
                            viewModel.loadBrowserUrl(clipUrl)
                            webViewRef?.loadUrl(viewModel.browserUrl.value)
                        }
                    }
                    .testTag("clipboard_url_suggestion"),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                tonalElevation = 6.dp,
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentPaste,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pegar enlace del portapapeles:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                        Text(
                            text = clipboardUrlToSuggest ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = { showClipboardSuggestion = false },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Cerrar sugerencia",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (totalSwipeDrag > 50f) {
                                // Swiped right -> previous tab
                                viewModel.switchToPreviousTab()
                                webViewRef?.loadUrl(viewModel.browserUrl.value)
                            } else if (totalSwipeDrag < -50f) {
                                // Swiped left -> next tab
                                viewModel.switchToNextTab()
                                webViewRef?.loadUrl(viewModel.browserUrl.value)
                            }
                            totalSwipeDrag = 0f
                        },
                        onDragCancel = {
                            totalSwipeDrag = 0f
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            totalSwipeDrag += dragAmount
                        }
                    )
                },
            color = Color.Black,
            tonalElevation = 3.dp,
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Home Button to open default browser home page
                IconButton(
                    onClick = {
                        val home = defaultBrowserUrl.ifBlank { "https://search.brave.com/" }
                        urlInputText = home
                        showClipboardSuggestion = false
                        viewModel.loadBrowserUrl(home)
                        webViewRef?.loadUrl(home)
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("browser_home_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = "Página de inicio",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // URL Input Field (without leading icon, only shows URL)
                OutlinedTextField(
                    value = urlInputText,
                    onValueChange = { urlInputText = it },
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { focusState ->
                            if (focusState.isFocused) {
                                checkClipboardForUrl()
                            } else {
                                showClipboardSuggestion = false
                            }
                        }
                        .testTag("browser_url_input"),
                    placeholder = {
                        Text(
                            text = "Introduce URL...",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFAAAAAA),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    shape = RoundedCornerShape(24.dp),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.White),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            showClipboardSuggestion = false
                            viewModel.loadBrowserUrl(urlInputText)
                            webViewRef?.loadUrl(viewModel.browserUrl.value)
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF1E1E1E),
                        unfocusedContainerColor = Color(0xFF1E1E1E),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        cursorColor = Color.White,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = Color(0xFF444444)
                    )
                )

                Spacer(modifier = Modifier.width(2.dp))

                // 1. Button "X" (Clear URL input)
                IconButton(
                    onClick = {
                        urlInputText = ""
                        showClipboardSuggestion = false
                    },
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("browser_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = "Borrar URL",
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                // 2. Button "Actualizar" (Refresh)
                IconButton(
                    onClick = {
                        webViewRef?.reload()
                    },
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("browser_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Actualizar página",
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                // 3. Tab Counter Button
                IconButton(
                    onClick = {
                        showTabsManagerDialog = true
                    },
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("browser_tabs_counter_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF333333)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${browserTabs.size.coerceAtLeast(1)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                // 4. Button "Cambiar Pestaña" (a la izquierda de los 3 puntos verticales)
                Box {
                    IconButton(
                        onClick = { showTabsMenu = !showTabsMenu },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tab,
                            contentDescription = "Pestañas",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showTabsMenu,
                        onDismissRequest = { showTabsMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Lector") },
                            leadingIcon = {
                                Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            },
                            onClick = {
                                showTabsMenu = false
                                viewModel.currentTab.value = 0
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Historial") },
                            leadingIcon = {
                                Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            },
                            onClick = {
                                showTabsMenu = false
                                viewModel.currentTab.value = 1
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Listas") },
                            leadingIcon = {
                                Icon(Icons.Default.LibraryBooks, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            },
                            onClick = {
                                showTabsMenu = false
                                viewModel.currentTab.value = 2
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Audios") },
                            leadingIcon = {
                                Icon(Icons.Default.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            },
                            onClick = {
                                showTabsMenu = false
                                viewModel.currentTab.value = 3
                            }
                        )
                    }
                }

                // 5. 3-dot Vertical Menu (Options)
                Box {
                    IconButton(
                        onClick = { showOptionsMenu = !showOptionsMenu },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Opciones del Navegador",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showOptionsMenu,
                        onDismissRequest = { showOptionsMenu = false }
                    ) {
                        // Círculo Flotante TTS (como primera opción, encima de Motores de Voz)
                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Círculo Flotante TTS")
                                    Switch(
                                        checked = isFloatingBubbleActive,
                                        onCheckedChange = {
                                            showOptionsMenu = false
                                            viewModel.toggleFloatingBubble(context)
                                        }
                                    )
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.BubbleChart,
                                    contentDescription = null,
                                    tint = if (isFloatingBubbleActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            onClick = {
                                showOptionsMenu = false
                                viewModel.toggleFloatingBubble(context)
                            }
                        )

                        // Historial de páginas visitadas (sincronizado con WebDAV /navegador/historial.json)
                        DropdownMenuItem(
                            text = { Text("Historial") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            onClick = {
                                showOptionsMenu = false
                                showWebHistoryDialog = true
                            }
                        )

                        // Option 1: Lectura por párrafos
                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Lectura por párrafos")
                                    if (isParagraphReading) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Segment,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            onClick = {
                                showOptionsMenu = false
                                viewModel.toggleParagraphReading()
                            }
                        )

                        // Option 2: Leer toda la página
                        DropdownMenuItem(
                            text = { Text("Leer toda la página") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            onClick = {
                                showOptionsMenu = false
                                viewModel.readFullWebPage()
                            }
                        )

                        // Option 3: Guardar en Listas
                        DropdownMenuItem(
                            text = { Text("Guardar en Listas") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.BookmarkAdd,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            },
                            onClick = {
                                showOptionsMenu = false
                                viewModel.saveCurrentWebArticle()
                            }
                        )

                        // Option 4: Compartir enlace del navegador
                        DropdownMenuItem(
                            text = { Text("Compartir") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            onClick = {
                                showOptionsMenu = false
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, browserUrl)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Compartir enlace").apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                })
                            }
                        )

                        // Option 5: Cerrar Pestañas (encima de Tema Oscuro)
                        DropdownMenuItem(
                            text = { Text("Cerrar Pestañas") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                showOptionsMenu = false
                                viewModel.closeAllTabs()
                                webViewRef?.loadUrl(viewModel.browserUrl.value)
                            }
                        )

                        // Option 6: Cambiar Tema (Oscuro / Claro)
                        val isDarkModePref by viewModel.isDarkMode.collectAsStateWithLifecycle()
                        val isDark = isDarkModePref ?: false
                        DropdownMenuItem(
                            text = { Text(if (isDark) "Tema Claro" else "Tema Oscuro") },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            onClick = {
                                showOptionsMenu = false
                                viewModel.toggleDarkMode()
                            }
                        )

                        // Círculo Flotante TTS (encima de Motores de Voz)
                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Círculo Flotante TTS")
                                    Switch(
                                        checked = isFloatingBubbleActive,
                                        onCheckedChange = {
                                            showOptionsMenu = false
                                            viewModel.toggleFloatingBubble(context)
                                        }
                                    )
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.BubbleChart,
                                    contentDescription = null,
                                    tint = if (isFloatingBubbleActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            onClick = {
                                showOptionsMenu = false
                                viewModel.toggleFloatingBubble(context)
                            }
                        )

                        // Option 7: Motores de Voz
                        DropdownMenuItem(
                            text = { Text("Motores de Voz") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            onClick = {
                                showOptionsMenu = false
                                viewModel.showEnginesDialog.value = true
                            }
                        )

                        // Option 8: Audios (debajo de Motores de Voz)
                        DropdownMenuItem(
                            text = { Text("Audios") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.VolumeUp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            onClick = {
                                showOptionsMenu = false
                                showAudioRecordingsSettingsDialog = true
                            }
                        )

                        // Option 9: Sincronizar Pestañas WebDAV
                        DropdownMenuItem(
                            text = { Text("Sincronizar WebDAV") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            onClick = {
                                showOptionsMenu = false
                                viewModel.syncWebDavTabs(showToast = true)
                            }
                        )

                        // Option 10: Ajustes de la App
                        DropdownMenuItem(
                            text = { Text("Ajustes") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            onClick = {
                                showOptionsMenu = false
                                viewModel.showSettingsDialog.value = true
                            }
                        )

                        // Option 11: Página de Inicio
                        DropdownMenuItem(
                            text = { Text("Página de Inicio...") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Home,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            onClick = {
                                showOptionsMenu = false
                                showHomeUrlDialog = true
                            }
                        )
                    }
                }

                // 6. Círculo Flotante TTS (a la derecha del menú de los 3 puntos verticales)
                IconButton(
                    onClick = { viewModel.toggleFloatingBubble(context) },
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("browser_floating_bubble_toggle_button")
                ) {
                    if (isFloatingBubbleActive) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(26.dp)
                                .background(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = CircleShape
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Default.BubbleChart,
                                contentDescription = "Desactivar Círculo Flotante TTS",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Default.BubbleChart,
                            contentDescription = "Activar Círculo Flotante TTS",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
