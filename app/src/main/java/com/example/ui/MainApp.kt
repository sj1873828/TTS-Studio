package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ContentPasteGo
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.ManageHistory
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import com.example.ui.theme.AppTheme
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import com.example.ui.components.AudioExportProgressBar
import com.example.ui.components.GlobalTtsPlayer
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.TtsPlaybackState
import androidx.compose.material.icons.filled.AutoAwesome
import com.example.ui.components.AiModelsDialog
import com.example.ui.components.AudioRecordingsSettingsDialog
import com.example.ui.components.ExportAudioDialog
import com.example.ui.screens.AjustesScreen
import com.example.ui.screens.BrowserScreen
import com.example.ui.screens.HistorialScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ReaderScreen
import com.example.ui.screens.SavedArticlesScreen
import com.example.ui.screens.TtsSettingsScreen
import com.example.ui.theme.StatusPlaying

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainApp(viewModel: MainViewModel) {
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val exportedAudios by viewModel.exportedAudios.collectAsStateWithLifecycle()
    val playbackHistory by viewModel.playbackHistory.collectAsStateWithLifecycle()
    val savedArticles by viewModel.savedArticles.collectAsStateWithLifecycle()
    val exportDialogState by viewModel.exportDialogState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val showEnginesDialog by viewModel.showEnginesDialog.collectAsStateWithLifecycle()
    val showSettingsDialog by viewModel.showSettingsDialog.collectAsStateWithLifecycle()
    val showAiModelsDialog by viewModel.showAiModelsDialog.collectAsStateWithLifecycle()
    val showShareOptionsDialog by viewModel.showShareOptionsDialog.collectAsStateWithLifecycle()
    val incomingShareContent by viewModel.incomingShareContent.collectAsStateWithLifecycle()
    val isExtractingShare by viewModel.isExtractingShare.collectAsStateWithLifecycle()

    var showTopMenu by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showBrowserHomeDialog by remember { mutableStateOf(false) }
    var showAudioRecordingsSettingsDialog by remember { mutableStateOf(false) }
    var showTimerDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }

    val defaultBrowserUrl by viewModel.defaultBrowserUrl.collectAsStateWithLifecycle()
    val defaultAudioFormat by viewModel.defaultAudioFormat.collectAsStateWithLifecycle()
    val isFloatingBubbleActive by viewModel.isFloatingBubbleActive.collectAsStateWithLifecycle()
    val sleepTimerMinutes by viewModel.sleepTimerMinutes.collectAsStateWithLifecycle()
    val sleepTimerRemainingSeconds by viewModel.sleepTimerRemainingSeconds.collectAsStateWithLifecycle()
    val currentAppTheme by viewModel.appTheme.collectAsStateWithLifecycle()
    var homeUrlInput by remember(showBrowserHomeDialog) { mutableStateOf(defaultBrowserUrl) }

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val uriHandler = LocalUriHandler.current

    if (showBrowserHomeDialog) {
        AlertDialog(
            onDismissRequest = { showBrowserHomeDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Página de Inicio del Navegador")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Introduce la URL que se abrirá por defecto al acceder a la pestaña Navegador:",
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
                        showBrowserHomeDialog = false
                    }
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBrowserHomeDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    // Export Dialog
    ExportAudioDialog(
        state = exportDialogState,
        onDismiss = { viewModel.closeExportDialog() },
        onExport = { title, format -> viewModel.executeExport(title, format) },
        onFormatSelected = { format -> viewModel.setExportFormat(format) }
    )

    // Audio Recordings Settings Dialog
    if (showAudioRecordingsSettingsDialog) {
        AudioRecordingsSettingsDialog(
            isOpen = true,
            currentDefaultFormat = defaultAudioFormat,
            onDismiss = { showAudioRecordingsSettingsDialog = false },
            onSaveDefaultFormat = { viewModel.setDefaultAudioFormat(it) }
        )
    }

    // Timer Dialog (Temporizador de Apagado)
    if (showTimerDialog) {
        val timerOptions = listOf(15, 30, 45, 60, 90, 120)
        AlertDialog(
            onDismissRequest = { showTimerDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Temporizador de Apagado")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (sleepTimerMinutes != null)
                            "Tiempo restante: ${sleepTimerRemainingSeconds / 60}m ${sleepTimerRemainingSeconds % 60}s"
                        else
                            "Selecciona el tiempo tras el cual la aplicación se detendrá y cerrará automáticamente:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    if (sleepTimerMinutes != null) {
                        OutlinedButton(
                            onClick = {
                                viewModel.cancelSleepTimer()
                                showTimerDialog = false
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Desactivar Temporizador")
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    timerOptions.forEach { min ->
                        val isSelected = sleepTimerMinutes == min
                        FilledTonalButton(
                            onClick = {
                                viewModel.startSleepTimer(context, min)
                                showTimerDialog = false
                            },
                            colors = if (isSelected) ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ) else ButtonDefaults.filledTonalButtonColors(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("$min minutos")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTimerDialog = false }) {
                    Text("Cerrar")
                }
            }
        )
    }

    // Theme Selection Dialog (Selección de Tema)
    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Seleccionar Tema")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTheme.entries.forEach { theme ->
                        val isSelected = currentAppTheme == theme
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setAppTheme(theme)
                                    showThemeDialog = false
                                },
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = theme.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = theme.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text("Cerrar")
                }
            }
        )
    }

    // =========================================================================
    // MODAL: MODELOS DE IA (OpenAI compatible)
    // =========================================================================
    if (showAiModelsDialog) {
        AiModelsDialog(
            viewModel = viewModel,
            onDismiss = { viewModel.showAiModelsDialog.value = false }
        )
    }

    // =========================================================================
    // MODAL: MOTORES DE VOZ TTS
    // =========================================================================
    if (showEnginesDialog) {
        Dialog(
            onDismissRequest = { viewModel.showEnginesDialog.value = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Scaffold(
                    topBar = {
                        CenterAlignedTopAppBar(
                            title = {
                                Text(
                                    text = "Motores de Voz",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            navigationIcon = {
                                TextButton(onClick = { viewModel.showEnginesDialog.value = false }) {
                                    Text("Cerrar")
                                }
                            },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                    }
                ) { innerPadding ->
                    TtsSettingsScreen(
                        viewModel = viewModel,
                        modifier = Modifier.padding(innerPadding),
                        onBack = { viewModel.showEnginesDialog.value = false }
                    )
                }
            }
        }
    }

    // =========================================================================
    // MODAL: AJUSTES E INTEGRACIONES (Telegram, WebDAV, etc.)
    // =========================================================================
    if (showSettingsDialog) {
        Dialog(
            onDismissRequest = { viewModel.showSettingsDialog.value = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Scaffold(
                    topBar = {
                        CenterAlignedTopAppBar(
                            title = {
                                Text(
                                    text = "Ajustes",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            navigationIcon = {
                                TextButton(onClick = { viewModel.showSettingsDialog.value = false }) {
                                    Text("Cerrar")
                                }
                            },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                    }
                ) { innerPadding ->
                    AjustesScreen(
                        viewModel = viewModel,
                        modifier = Modifier.padding(innerPadding),
                        onBack = { viewModel.showSettingsDialog.value = false }
                    )
                }
            }
        }
    }

    // =========================================================================
    // DIALOG: ACERCA DE TTS STUDIO
    // =========================================================================
    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Acerca de TTS Studio")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "TTS Studio. uGeek 2026",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "https://github.com/uGeek/TTS-Studio",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier.clickable {
                            try {
                                uriHandler.openUri("https://github.com/uGeek/TTS-Studio")
                            } catch (_: Exception) {}
                        }
                    )
                    Text(
                        text = "Construido con Gemini 3.7 Flash",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showAboutDialog = false }) {
                    Text("Entendido")
                }
            }
        )
    }

    // =========================================================================
    // DIALOG: COMPARTIR EXTERNO (SHARE TARGET)
    // =========================================================================
    if (showShareOptionsDialog && incomingShareContent != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissShareOptions() },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.RecordVoiceOver,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Compartir con TTS Studio")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "¿Qué deseas hacer con el contenido compartido?",
                        style = MaterialTheme.typography.bodyMedium
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = incomingShareContent!!.take(240) + if (incomingShareContent!!.length > 240) "..." else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }

                    if (isExtractingShare) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Extrayendo con Readability...",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilledTonalButton(
                        onClick = { viewModel.handleShareSaveToList() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.BookmarkAdd,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Guardar")
                    }

                    Button(
                        onClick = { viewModel.handleShareReadAloud() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Leer")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissShareOptions() }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            if (currentTab != 4) {
                CenterAlignedTopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (ttsState.playbackState == TtsPlaybackState.PLAYING) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(StatusPlaying, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = "TTS Studio",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                actions = {
                    // 1. Círculo Flotante TTS Toggle Icon
                    IconButton(
                        onClick = { viewModel.toggleFloatingBubble(context) },
                        modifier = Modifier.testTag("floating_bubble_toggle_button")
                    ) {
                        if (isFloatingBubbleActive) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .background(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = CircleShape
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BubbleChart,
                                    contentDescription = "Desactivar Círculo Flotante TTS",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Default.BubbleChart,
                                contentDescription = "Activar Círculo Flotante TTS",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // 1.5 Clipboard Monitor Toggle Icon
                    val isClipboardMonitorActive by viewModel.isClipboardMonitorActive.collectAsStateWithLifecycle()
                    IconButton(
                        onClick = { viewModel.toggleClipboardMonitor(context) },
                        modifier = Modifier.testTag("clipboard_monitor_toggle_button")
                    ) {
                        if (isClipboardMonitorActive) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .background(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = CircleShape
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentPaste,
                                    contentDescription = "Desactivar Monitor de Portapapeles",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Default.ContentPaste,
                                contentDescription = "Activar Monitor de Portapapeles",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // 2. Paste & Play Icon (Pegar y Reproducir)
                    IconButton(
                        onClick = {
                            viewModel.pasteFromClipboard()
                            viewModel.currentTab.value = 0
                            viewModel.playCurrentText()
                        },
                        modifier = Modifier.testTag("top_paste_and_play_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentPasteGo,
                            contentDescription = "Pegar y Reproducir",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // 3. 3-dot Top Bar Menu (Far right)
                    Box {
                        IconButton(
                            onClick = { showTopMenu = !showTopMenu },
                            modifier = Modifier.testTag("top_more_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Más opciones"
                            )
                        }

                        DropdownMenu(
                            expanded = showTopMenu,
                            onDismissRequest = { showTopMenu = false }
                        ) {
                            // Círculo Flotante TTS
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Círculo Flotante TTS")
                                        Switch(
                                            checked = isFloatingBubbleActive,
                                            onCheckedChange = {
                                                showTopMenu = false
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
                                    showTopMenu = false
                                    viewModel.toggleFloatingBubble(context)
                                }
                            )

                            // Temporizador (Debajo de Círculo Flotante TTS)
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Temporizador")
                                        if (sleepTimerMinutes != null) {
                                            Text(
                                                text = "${sleepTimerRemainingSeconds / 60}m",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Timer,
                                        contentDescription = null,
                                        tint = if (sleepTimerMinutes != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = {
                                    showTopMenu = false
                                    showTimerDialog = true
                                }
                            )

                            // Motores de Voz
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
                                    showTopMenu = false
                                    viewModel.showEnginesDialog.value = true
                                }
                            )

                            // Modelos de IA
                            DropdownMenuItem(
                                text = { Text("Modelos de IA") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    showTopMenu = false
                                    viewModel.showAiModelsDialog.value = true
                                }
                            )

                            // Configuración de Audios
                            DropdownMenuItem(
                                text = { Text("Configuración de Audios") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.VolumeUp,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    showTopMenu = false
                                    showAudioRecordingsSettingsDialog = true
                                }
                            )

                            // Ajustes e Integraciones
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
                                    showTopMenu = false
                                    viewModel.showSettingsDialog.value = true
                                }
                            )

                            // Navegador (Página de inicio)
                            DropdownMenuItem(
                                text = { Text("Página de inicio navegador") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Language,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    showTopMenu = false
                                    showBrowserHomeDialog = true
                                }
                            )

                            // Tema (Sustituye la opción Tema Oscuro)
                            DropdownMenuItem(
                                text = { Text("Tema (${currentAppTheme.displayName})") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Palette,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    showTopMenu = false
                                    showThemeDialog = true
                                }
                            )

                            // Acerca de
                            DropdownMenuItem(
                                text = { Text("Acerca de TTS Studio") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                },
                                onClick = {
                                    showTopMenu = false
                                    showAboutDialog = true
                                }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
            }
        },
        bottomBar = {
            if (currentTab != 4) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    GlobalTtsPlayer(viewModel = viewModel)
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 8.dp
                    ) {
                        // Tab 0: Lector
                        NavigationBarItem(
                            selected = currentTab == 0,
                            onClick = { viewModel.currentTab.value = 0 },
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.RecordVoiceOver,
                                    contentDescription = "Lector"
                                )
                            },
                            label = { Text("Lector") },
                            modifier = Modifier.testTag("tab_reader")
                        )

                        // Tab 1: Historial
                        NavigationBarItem(
                            selected = currentTab == 1,
                            onClick = { viewModel.currentTab.value = 1 },
                            icon = {
                                if (playbackHistory.isNotEmpty()) {
                                    BadgedBox(
                                        badge = {
                                            Badge {
                                                Text("${playbackHistory.size}")
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ManageHistory,
                                            contentDescription = "Historial"
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.ManageHistory,
                                        contentDescription = "Historial"
                                    )
                                }
                            },
                            label = { Text("Historial") },
                            modifier = Modifier.testTag("tab_historial")
                        )

                        // Tab 2: Listas
                        NavigationBarItem(
                            selected = currentTab == 2,
                            onClick = { viewModel.currentTab.value = 2 },
                            icon = {
                                if (savedArticles.isNotEmpty()) {
                                    BadgedBox(
                                        badge = {
                                            Badge {
                                                Text("${savedArticles.size}")
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.LibraryBooks,
                                            contentDescription = "Listas"
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.LibraryBooks,
                                        contentDescription = "Listas"
                                    )
                                }
                            },
                            label = { Text("Listas") },
                            modifier = Modifier.testTag("tab_listas")
                        )

                        // Tab 3: Audios
                        NavigationBarItem(
                            selected = currentTab == 3,
                            onClick = { viewModel.currentTab.value = 3 },
                            icon = {
                                if (exportedAudios.isNotEmpty()) {
                                    BadgedBox(
                                        badge = {
                                            Badge {
                                                Text("${exportedAudios.size}")
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.History,
                                            contentDescription = "Audios"
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = "Audios"
                                    )
                                }
                            },
                            label = { Text("Audios") },
                            modifier = Modifier.testTag("tab_history")
                        )

                        // Tab 4: Navegador
                        NavigationBarItem(
                            selected = currentTab == 4,
                            onClick = { viewModel.currentTab.value = 4 },
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.Language,
                                    contentDescription = "Navegador"
                                )
                            },
                            label = { Text("Navegador") },
                            modifier = Modifier.testTag("tab_browser")
                        )
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (currentTab != 4) Modifier.padding(innerPadding) else Modifier
                )
        ) {
            AnimatedContent(
                targetState = currentTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier.fillMaxSize(),
                label = "tab_content_anim"
            ) { targetTab ->
                when (targetTab) {
                    0 -> ReaderScreen(viewModel = viewModel)
                    1 -> HistorialScreen(viewModel = viewModel)
                    2 -> SavedArticlesScreen(viewModel = viewModel)
                    3 -> HistoryScreen(viewModel = viewModel)
                    4 -> BrowserScreen(viewModel = viewModel)
                }
            }

            // Barra de progreso de generación de audio visible en cualquier pantalla
            AudioExportProgressBar(
                viewModel = viewModel,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (currentTab == 4) 48.dp else 6.dp)
            )
        }
    }
}
