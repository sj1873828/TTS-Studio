package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.MainViewModel
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TtsSettingsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null
) {
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    var testText by remember { mutableStateOf("Hola, esta es una prueba de reproducción con la voz y el motor seleccionados.") }
    var voiceSearchQuery by remember { mutableStateOf("") }
    var showFullVoiceList by remember { mutableStateOf(false) }

    val filteredVoices = remember(ttsState.availableVoices, voiceSearchQuery, showFullVoiceList, ttsState.selectedLanguage) {
        if (ttsState.availableVoices.isEmpty()) {
            emptyList()
        } else if (voiceSearchQuery.isNotBlank()) {
            // Al buscar manualmente, busca en todo el listado completo
            val q = voiceSearchQuery.trim().lowercase()
            ttsState.availableVoices.filter {
                it.name.lowercase().contains(q) ||
                        it.displayLabel.lowercase().contains(q) ||
                        it.locale.displayLanguage.lowercase().contains(q) ||
                        it.locale.country.lowercase().contains(q) ||
                        it.locale.language.lowercase().contains(q)
            }
        } else if (showFullVoiceList) {
            // Check activado: mostrar listado completo
            ttsState.availableVoices
        } else {
            // Por defecto: listar únicamente las voces que correspondan al idioma seleccionado
            // Por ejemplo, para español, aquellas que tengan "es" o "spa" en su nombre o locale (mayúsculas o minúsculas)
            val targetLang = ttsState.selectedLanguage.language.lowercase().trim().ifBlank { "es" }
            ttsState.availableVoices.filter { voice ->
                val vName = voice.name.lowercase()
                val vLang = voice.locale.language.lowercase()
                val vTag = voice.locale.toLanguageTag().lowercase()
                val vCountry = voice.locale.country.lowercase()
                val vLabel = voice.displayLabel.lowercase()

                vName.contains(targetLang) ||
                        vLang == targetLang ||
                        vTag.contains(targetLang) ||
                        vCountry.contains(targetLang) ||
                        (targetLang == "es" && (
                            vName.contains("es") ||
                            vName.contains("spa") ||
                            vLabel.contains("español") ||
                            vLabel.contains("spanish") ||
                            vTag.contains("es-") ||
                            vTag.contains("-es")
                        ))
            }
        }
    }

    // Seleccionar una de las voces por defecto si ninguna está seleccionada
    LaunchedEffect(filteredVoices) {
        if (ttsState.selectedVoiceName.isEmpty() && filteredVoices.isNotEmpty()) {
            viewModel.selectVoice(filteredVoices.first().name)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Cerrar",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                } else {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Text(
                    text = "Ajustes de Motores y Voz TTS",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // 1. Available TTS Engines
        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.SettingsSuggest,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Motores de Síntesis del Sistema",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Selecciona el motor TTS instalado en tu dispositivo Android para sintetizar la voz.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // 1. First option: Motor de Voz del Sistema (System Default)
                        val isSystemDefaultSelected = ttsState.currentEngine.isBlank() || ttsState.currentEngine == "system_default"
                        val sysBorder = if (isSystemDefaultSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        val sysBg = if (isSystemDefaultSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(sysBg)
                                .border(if (isSystemDefaultSelected) 2.dp else 1.dp, sysBorder, RoundedCornerShape(12.dp))
                                .clickable { viewModel.selectTtsEngine("") }
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    RadioButton(
                                        selected = isSystemDefaultSelected,
                                        onClick = { viewModel.selectTtsEngine("") }
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Motor de Voz del Sistema",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSystemDefaultSelected) FontWeight.Bold else FontWeight.Normal
                                        )
                                        Text(
                                            text = "Utiliza el motor de voz por defecto configurado en Android",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                if (isSystemDefaultSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Activo",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        // Specific Engines installed
                        ttsState.availableEngines.forEach { engine ->
                            val isSelected = !isSystemDefaultSelected && engine.name == ttsState.currentEngine

                            val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            val bg = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(bg)
                                    .border(if (isSelected) 2.dp else 1.dp, borderColor, RoundedCornerShape(12.dp))
                                    .clickable { viewModel.selectTtsEngine(engine.name) }
                                    .padding(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        RadioButton(
                                            selected = isSelected,
                                            onClick = { viewModel.selectTtsEngine(engine.name) }
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = engine.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                            Text(
                                                text = engine.name,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Activo",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Caracteres y Sintaxis a Excluir al Leer en Voz Alta
        item {
            val excludedPatterns by viewModel.excludedTtsPatterns.collectAsStateWithLifecycle()
            var showImportDialog by remember { mutableStateOf(false) }
            var importJsonInput by remember { mutableStateOf("") }

            if (showImportDialog) {
                AlertDialog(
                    onDismissRequest = { showImportDialog = false },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.FileUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Importar Configuración")
                        }
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Pega aquí el JSON de configuración para restaurar todas tus preferencias, motores y reglas de exclusión:",
                                style = MaterialTheme.typography.bodySmall
                            )
                            OutlinedTextField(
                                value = importJsonInput,
                                onValueChange = { importJsonInput = it },
                                placeholder = { Text("{\"version\": 1, ...}") },
                                modifier = Modifier.fillMaxWidth().height(150.dp),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (importJsonInput.isNotBlank()) {
                                    viewModel.importConfiguration(importJsonInput.trim())
                                    showImportDialog = false
                                    importJsonInput = ""
                                }
                            }
                        ) {
                            Text("Restaurar")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showImportDialog = false }) {
                            Text("Cancelar")
                        }
                    }
                )
            }

            ElevatedCard(
                modifier = Modifier.fillMaxWidth().testTag("excluded_patterns_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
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
                                imageVector = Icons.Default.Block,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Caracteres a Excluir al Leer",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        IconButton(
                            onClick = { viewModel.addExcludedPattern("") },
                            modifier = Modifier.size(32.dp).testTag("add_excluded_pattern_icon_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Agregar campo de exclusión",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Agrega caracteres o sintaxis (como '**', '###', etc.) que se omitirán por completo al leer en voz alta. Esta lista se incluye automáticamente al exportar la configuración.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Sugerencias rápidas (Chips)
                    Text(
                        text = "Sugerencias habituales:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf("**", "*", "###", "---", "__", "~~", ">").forEach { suggestion ->
                            val alreadyAdded = excludedPatterns.contains(suggestion)
                            FilterChip(
                                selected = alreadyAdded,
                                onClick = {
                                    if (!alreadyAdded) {
                                        viewModel.addExcludedPattern(suggestion)
                                    } else {
                                        viewModel.removeExcludedPattern(suggestion)
                                    }
                                },
                                label = { Text(suggestion, fontWeight = FontWeight.Bold) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Dynamic inputs list
                    if (excludedPatterns.isEmpty()) {
                        Text(
                            text = "No hay sintaxis de exclusión configurada.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            excludedPatterns.forEachIndexed { index, pattern ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = pattern,
                                        onValueChange = { newVal ->
                                            viewModel.updateExcludedPattern(index, newVal)
                                        },
                                        placeholder = { Text("Ej: ** o ###") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("excluded_pattern_input_$index"),
                                        shape = RoundedCornerShape(12.dp),
                                        trailingIcon = {
                                            IconButton(
                                                onClick = { viewModel.removeExcludedPattern(pattern) },
                                                modifier = Modifier.testTag("delete_excluded_pattern_$index")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Eliminar exclusión",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = { viewModel.addExcludedPattern("") },
                        modifier = Modifier.fillMaxWidth().testTag("add_excluded_pattern_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Agregar otra sintaxis a excluir")
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Export / Import Configuration Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.shareConfiguration() },
                            modifier = Modifier.weight(1f).testTag("export_config_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Exportar Config")
                        }

                        OutlinedButton(
                            onClick = { showImportDialog = true },
                            modifier = Modifier.weight(1f).testTag("import_config_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(imageVector = Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Importar Config")
                        }
                    }
                }
            }
        }

        // 3. TTS Chunking & Block Size Limits (División de bloques para textos grandes)
        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.FormatListNumbered,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "División de Textos en Bloques",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Divide automáticamente textos extensos en bloques pequeños respetando párrafos y signos de puntuación para evitar cortes o fallos en el motor TTS.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tamaño de bloque:",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "${ttsState.minBlockChars} – ${ttsState.maxBlockChars} caracteres (~150-300 palabras)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Preset buttons
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = (ttsState.minBlockChars == 1000 && ttsState.maxBlockChars == 2000),
                            onClick = { viewModel.setBlockSizeLimits(1000, 2000) },
                            label = { Text("Recomendado (1000-2000)") }
                        )
                        FilterChip(
                            selected = (ttsState.minBlockChars == 500 && ttsState.maxBlockChars == 1000),
                            onClick = { viewModel.setBlockSizeLimits(500, 1000) },
                            label = { Text("Compacto (500-1000)") }
                        )
                        FilterChip(
                            selected = (ttsState.minBlockChars == 1500 && ttsState.maxBlockChars == 3000),
                            onClick = { viewModel.setBlockSizeLimits(1500, 3000) },
                            label = { Text("Grande (1500-3000)") }
                        )
                    }
                }
            }
        }

        // 3. Language Selection (Selector de Idiomas)
        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Idioma del Motor de Voz",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Selecciona el idioma con el que sintetizará la voz.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    val standardLanguages = listOf(
                        Locale.getDefault() to "Automático (Sistema)",
                        Locale("es", "ES") to "Español (España)",
                        Locale("es", "MX") to "Español (Latinoamérica)",
                        Locale("ca", "ES") to "Català (Catalán)",
                        Locale.US to "English (US)",
                        Locale.UK to "English (UK)",
                        Locale.FRENCH to "Français (Francés)",
                        Locale.GERMAN to "Deutsch (Alemán)",
                        Locale.ITALIAN to "Italiano",
                        Locale("pt", "PT") to "Português"
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        standardLanguages.forEach { (loc, label) ->
                            val isSelected = (ttsState.selectedLanguage.language == loc.language &&
                                    (loc.country.isEmpty() || ttsState.selectedLanguage.country == loc.country))

                            FilterChip(
                                selected = isSelected,
                                onClick = { viewModel.selectLanguage(loc) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        // 4. Voice Selection (Selector de Voces del Motor)
        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.VolumeUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Voces del Motor TTS",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Selecciona una variante de voz específica soportada por el motor actual.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Input de búsqueda / filtrado de voces
                    OutlinedTextField(
                        value = voiceSearchQuery,
                        onValueChange = { voiceSearchQuery = it },
                        placeholder = { Text("Filtrar voces por nombre o idioma...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_search_input"),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        trailingIcon = {
                            if (voiceSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { voiceSearchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.RestartAlt,
                                        contentDescription = "Limpiar filtro"
                                    )
                                }
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    // Checkbox para alternar entre voces del idioma o listado completo
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showFullVoiceList = !showFullVoiceList }
                            .padding(vertical = 4.dp, horizontal = 2.dp)
                    ) {
                        Checkbox(
                            checked = showFullVoiceList,
                            onCheckedChange = { showFullVoiceList = it },
                            modifier = Modifier.testTag("show_full_voice_list_checkbox")
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Mostrar listado completo",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (ttsState.availableVoices.isEmpty()) {
                        Text(
                            text = "Voz predeterminada del sistema activa.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (filteredVoices.isEmpty()) {
                        Text(
                            text = "No se encontraron voces que coincidan con '$voiceSearchQuery'.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (voiceSearchQuery.isBlank()) {
                                FilterChip(
                                    selected = ttsState.selectedVoiceName.isEmpty(),
                                    onClick = { viewModel.selectVoice("") },
                                    label = { Text("Predeterminada") }
                                )
                            }
                            filteredVoices.forEach { voice ->
                                val isSelected = ttsState.selectedVoiceName == voice.name
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { viewModel.selectVoice(voice.name) },
                                    label = { Text(voice.displayLabel) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Speech Rate (Velocidad)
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
                                imageVector = Icons.Default.Speed,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Velocidad de Lectura (Speech Rate)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Text(
                            text = "${String.format("%.2f", ttsState.speechRate)}x",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Slider(
                        value = ttsState.speechRate,
                        onValueChange = { viewModel.setSpeechRate(it) },
                        valueRange = 0.25f..3.0f,
                        steps = 27,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("speech_rate_slider")
                    )

                    // Presets
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { rate ->
                            FilterChip(
                                selected = (Math.abs(ttsState.speechRate - rate) < 0.05f),
                                onClick = { viewModel.setSpeechRate(rate) },
                                label = { Text("${rate}x") }
                            )
                        }
                    }
                }
            }
        }

        // 6. Voice Pitch (Tono)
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
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Tono de Voz (Pitch)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${String.format("%.2f", ttsState.pitch)}x",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(onClick = { viewModel.setPitch(1.0f) }) {
                                Icon(
                                    imageVector = Icons.Default.RestartAlt,
                                    contentDescription = "Restablecer tono",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Slider(
                        value = ttsState.pitch,
                        onValueChange = { viewModel.setPitch(it) },
                        valueRange = 0.5f..2.0f,
                        steps = 15,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("pitch_slider")
                    )

                    // Presets for Pitch
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            0.75f to "Grave",
                            1.0f to "Normal",
                            1.25f to "Agudo",
                            1.5f to "Muy Agudo"
                        ).forEach { (p, label) ->
                            FilterChip(
                                selected = (Math.abs(ttsState.pitch - p) < 0.05f),
                                onClick = { viewModel.setPitch(p) },
                                label = { Text("$label (${p}x)") }
                            )
                        }
                    }
                }
            }
        }

        // 7. Interactive Voice Tester Card
        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Probador de Voz en Tiempo Real",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = testText,
                        onValueChange = { testText = it },
                        label = { Text("Frase de prueba") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = { viewModel.testVoiceSpeech(testText) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("test_voice_button")
                    ) {
                        Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Probar Voz Ahora")
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
