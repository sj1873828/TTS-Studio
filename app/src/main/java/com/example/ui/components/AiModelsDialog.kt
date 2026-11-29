package com.example.ui.components

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.OpenAiCompatibleClient
import com.example.data.repository.AiModelEntry
import com.example.ui.MainViewModel
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiModelsDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val aiConfig by viewModel.aiConfig.collectAsStateWithLifecycle()
    val isFetchingModels by viewModel.isFetchingAiModels.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Modelos, 1 = Prompts de Resumen

    // Model editing state
    var isEditingModel by remember { mutableStateOf(false) }
    var editingModelId by remember { mutableStateOf<String?>(null) }
    var editModelName by remember { mutableStateOf("") }
    var editProviderName by remember { mutableStateOf("OpenAI") }
    var editBaseUrl by remember { mutableStateOf("https://api.openai.com/v1") }
    var editApiKey by remember { mutableStateOf("") }
    var editSelectedModel by remember { mutableStateOf("gpt-4o-mini") }
    var editAvailableModels by remember { mutableStateOf(listOf("gpt-4o-mini", "gpt-4o", "gpt-3.5-turbo")) }
    var showApiKey by remember { mutableStateOf(false) }
    var showModelDropdown by remember { mutableStateOf(false) }

    // System prompt editing
    var newPromptText by remember { mutableStateOf("") }
    var editingPromptIndex by remember { mutableStateOf<Int?>(null) }
    var editingPromptText by remember { mutableStateOf("") }

    // Interactive Model Testing Area State
    var testPromptInput by remember {
        mutableStateOf("Hola, ¿cómo estás? Responde en una frase breve para confirmar que este modelo de IA funciona correctamente.")
    }
    var testResponseOutput by remember { mutableStateOf<String?>(null) }
    var isTestingModel by remember { mutableStateOf(false) }
    var testErrorOutput by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.94f),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Modelos de Inteligencia Artificial",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Configuración multi-modelo con OpenAI, Groq, DeepSeek, etc.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Cerrar")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Tab Row: Modelos vs Prompts
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Modelos (${aiConfig.models.size})", fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Prompts de Resumen (${aiConfig.prompts.size})", fontWeight = FontWeight.Bold) },
                        icon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Scrollable Content
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    if (selectedTab == 0) {
                        // TAB 0: MODELOS DE IA

                        // 1. Header & Add Model Button
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Modelos Guardados",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Marca el check del que quieras usar o reordena con las flechas",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                FilledTonalButton(
                                    onClick = {
                                        editingModelId = null
                                        editModelName = "Nuevo Modelo"
                                        editProviderName = "OpenAI"
                                        editBaseUrl = "https://api.openai.com/v1"
                                        editApiKey = ""
                                        editSelectedModel = "gpt-4o-mini"
                                        editAvailableModels = listOf("gpt-4o-mini", "gpt-4o")
                                        isEditingModel = true
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Agregar Modelo", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        // 2. Editor Card (if adding or editing a model)
                        if (isEditingModel) {
                            item {
                                ElevatedCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.elevatedCardColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (editingModelId != null) "Editar Modelo de IA" else "Configurar Nuevo Modelo",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            IconButton(
                                                onClick = { isEditingModel = false },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(Icons.Default.Close, contentDescription = "Cerrar edición", modifier = Modifier.size(18.dp))
                                            }
                                        }

                                        // Presets
                                        Text("Preajustes rápidos:", style = MaterialTheme.typography.labelSmall)
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            FilterChip(
                                                selected = editProviderName.equals("OpenAI", true),
                                                onClick = {
                                                    editProviderName = "OpenAI"
                                                    editBaseUrl = "https://api.openai.com/v1"
                                                    editSelectedModel = "gpt-4o-mini"
                                                    if (editModelName.isBlank() || editModelName == "Nuevo Modelo") editModelName = "OpenAI (GPT-4o Mini)"
                                                },
                                                label = { Text("OpenAI", style = MaterialTheme.typography.labelSmall) }
                                            )
                                            FilterChip(
                                                selected = editProviderName.equals("Groq", true),
                                                onClick = {
                                                    editProviderName = "Groq"
                                                    editBaseUrl = "https://api.groq.com/openai/v1"
                                                    editSelectedModel = "llama-3.3-70b-versatile"
                                                    editModelName = "Groq (Llama 3.3)"
                                                },
                                                label = { Text("Groq", style = MaterialTheme.typography.labelSmall) }
                                            )
                                            FilterChip(
                                                selected = editProviderName.equals("DeepSeek", true),
                                                onClick = {
                                                    editProviderName = "DeepSeek"
                                                    editBaseUrl = "https://api.deepseek.com/v1"
                                                    editSelectedModel = "deepseek-chat"
                                                    editModelName = "DeepSeek"
                                                },
                                                label = { Text("DeepSeek", style = MaterialTheme.typography.labelSmall) }
                                            )
                                            FilterChip(
                                                selected = editProviderName.equals("OpenRouter", true),
                                                onClick = {
                                                    editProviderName = "OpenRouter"
                                                    editBaseUrl = "https://openrouter.ai/api/v1"
                                                    editSelectedModel = "openai/gpt-4o-mini"
                                                    editModelName = "OpenRouter"
                                                },
                                                label = { Text("OpenRouter", style = MaterialTheme.typography.labelSmall) }
                                            )
                                            FilterChip(
                                                selected = editProviderName.equals("Ollama", true),
                                                onClick = {
                                                    editProviderName = "Ollama"
                                                    editBaseUrl = "http://10.0.2.2:11434/v1"
                                                    editSelectedModel = "llama3.2:latest"
                                                    editModelName = "Ollama Local"
                                                },
                                                label = { Text("Ollama Local", style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }

                                        OutlinedTextField(
                                            value = editModelName,
                                            onValueChange = { editModelName = it },
                                            label = { Text("Nombre para mostrar") },
                                            placeholder = { Text("Ej: Mi OpenAI o Groq Rápido") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp)
                                        )

                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = editProviderName,
                                                onValueChange = { editProviderName = it },
                                                label = { Text("Proveedor") },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f),
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            OutlinedTextField(
                                                value = editBaseUrl,
                                                onValueChange = { editBaseUrl = it },
                                                label = { Text("URL Base Endpoint") },
                                                singleLine = true,
                                                modifier = Modifier.weight(1.5f),
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                        }

                                        OutlinedTextField(
                                            value = editApiKey,
                                            onValueChange = { editApiKey = it },
                                            label = { Text("API Key (Clave Secreta)") },
                                            placeholder = { Text("sk-...") },
                                            singleLine = true,
                                            visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                                            trailingIcon = {
                                                IconButton(onClick = { showApiKey = !showApiKey }) {
                                                    Icon(
                                                        imageVector = if (showApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                        contentDescription = null
                                                    )
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp)
                                        )

                                        // Model Identifier & Fetch Models Button
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(modifier = Modifier.weight(1f)) {
                                                OutlinedTextField(
                                                    value = editSelectedModel,
                                                    onValueChange = { editSelectedModel = it },
                                                    label = { Text("Identificador del Modelo") },
                                                    singleLine = true,
                                                    modifier = Modifier.fillMaxWidth(),
                                                    shape = RoundedCornerShape(12.dp)
                                                )

                                                if (editAvailableModels.isNotEmpty()) {
                                                    DropdownMenu(
                                                        expanded = showModelDropdown,
                                                        onDismissRequest = { showModelDropdown = false }
                                                    ) {
                                                        editAvailableModels.forEach { m ->
                                                            DropdownMenuItem(
                                                                text = { Text(m) },
                                                                onClick = {
                                                                    editSelectedModel = m
                                                                    showModelDropdown = false
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            OutlinedButton(
                                                onClick = {
                                                    if (editBaseUrl.isBlank()) {
                                                        Toast.makeText(context, "Ingresa una URL base", Toast.LENGTH_SHORT).show()
                                                        return@OutlinedButton
                                                    }
                                                    viewModel.isFetchingAiModels.value = true
                                                    coroutineScope.launch {
                                                        val res = OpenAiCompatibleClient.fetchModels(editBaseUrl.trim(), editApiKey.trim())
                                                        viewModel.isFetchingAiModels.value = false
                                                        res.fold(
                                                            onSuccess = { list ->
                                                                editAvailableModels = list
                                                                showModelDropdown = true
                                                                Toast.makeText(context, "Se encontraron ${list.size} modelos", Toast.LENGTH_SHORT).show()
                                                            },
                                                            onFailure = { err ->
                                                                Toast.makeText(context, "Error al consultar: ${err.message}", Toast.LENGTH_LONG).show()
                                                            }
                                                        )
                                                    }
                                                },
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                if (isFetchingModels) {
                                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                                } else {
                                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Consultar")
                                                }
                                            }
                                        }

                                        // Actions: Cancel / Save
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            TextButton(onClick = { isEditingModel = false }) {
                                                Text("Cancelar")
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Button(
                                                onClick = {
                                                    if (editBaseUrl.isBlank() || editSelectedModel.isBlank()) {
                                                        Toast.makeText(context, "Completa la URL y el modelo", Toast.LENGTH_SHORT).show()
                                                        return@Button
                                                    }
                                                    val entry = AiModelEntry(
                                                        id = editingModelId ?: UUID.randomUUID().toString(),
                                                        name = editModelName.trim().ifBlank { editProviderName + " (" + editSelectedModel + ")" },
                                                        providerName = editProviderName.trim(),
                                                        baseUrl = editBaseUrl.trim(),
                                                        apiKey = editApiKey.trim(),
                                                        selectedModel = editSelectedModel.trim(),
                                                        availableModels = editAvailableModels
                                                    )
                                                    viewModel.saveOrUpdateAiModel(entry, makeActive = editingModelId == null)
                                                    isEditingModel = false
                                                },
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Guardar Modelo")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 3. Saved Models List
                        itemsIndexed(aiConfig.models, key = { _, m -> m.id }) { index, model ->
                            val isActive = aiConfig.activeModelId == model.id

                            ElevatedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_model_item_${model.id}"),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.elevatedCardColors(
                                    containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        // Left: Active Checkbox / Radio
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { viewModel.setActiveAiModel(model.id) }
                                        ) {
                                            Icon(
                                                imageVector = if (isActive) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                                contentDescription = if (isActive) "Modelo activo" else "Seleccionar como activo",
                                                tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                                modifier = Modifier.size(24.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = model.name.ifBlank { "${model.providerName} (${model.selectedModel})" },
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                    )
                                                    if (isActive) {
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Surface(
                                                            color = MaterialTheme.colorScheme.primary,
                                                            shape = RoundedCornerShape(6.dp)
                                                        ) {
                                                            Text(
                                                                text = "ACTIVO",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onPrimary,
                                                                fontWeight = FontWeight.Black,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = "${model.providerName} • ${model.selectedModel}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = model.baseUrl,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.outline,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        // Right: Reorder & Edit Buttons
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            // Up Arrow
                                            IconButton(
                                                onClick = { viewModel.moveAiModelUp(index) },
                                                enabled = index > 0,
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.ArrowUpward,
                                                    contentDescription = "Subir orden",
                                                    tint = if (index > 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }

                                            // Down Arrow
                                            IconButton(
                                                onClick = { viewModel.moveAiModelDown(index) },
                                                enabled = index < aiConfig.models.size - 1,
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.ArrowDownward,
                                                    contentDescription = "Bajar orden",
                                                    tint = if (index < aiConfig.models.size - 1) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }

                                            // Edit
                                            IconButton(
                                                onClick = {
                                                    editingModelId = model.id
                                                    editModelName = model.name
                                                    editProviderName = model.providerName
                                                    editBaseUrl = model.baseUrl
                                                    editApiKey = model.apiKey
                                                    editSelectedModel = model.selectedModel
                                                    editAvailableModels = model.availableModels
                                                    isEditingModel = true
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Edit,
                                                    contentDescription = "Editar modelo",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }

                                            // Delete (if more than 1)
                                            if (aiConfig.models.size > 1) {
                                                IconButton(
                                                    onClick = { viewModel.deleteAiModel(model.id) },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Delete,
                                                        contentDescription = "Eliminar modelo",
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 4. Interactive Model Testing Area (Prompt verification)
                        item {
                            Spacer(modifier = Modifier.height(10.dp))
                            val activeEntry = aiConfig.activeModelEntry

                            ElevatedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_test_model_card"),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.elevatedCardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Psychology,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "Comprobar Funcionamiento de la IA",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = "Probando modelo activo: ${activeEntry.providerName} • ${activeEntry.selectedModel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Text(
                                        text = "Escribe un prompt a continuación y envíalo para verificar que la URL, clave API y modelo responden correctamente.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    OutlinedTextField(
                                        value = testPromptInput,
                                        onValueChange = { testPromptInput = it },
                                        label = { Text("Prompt de prueba") },
                                        placeholder = { Text("Escribe una pregunta o instrucción...") },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("ai_test_prompt_input"),
                                        shape = RoundedCornerShape(12.dp),
                                        minLines = 2,
                                        maxLines = 4
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Button(
                                            onClick = {
                                                if (activeEntry.baseUrl.isBlank()) {
                                                    Toast.makeText(context, "La URL base del modelo está vacía", Toast.LENGTH_SHORT).show()
                                                    return@Button
                                                }
                                                if (activeEntry.selectedModel.isBlank()) {
                                                    Toast.makeText(context, "No hay modelo seleccionado", Toast.LENGTH_SHORT).show()
                                                    return@Button
                                                }
                                                if (testPromptInput.isBlank()) {
                                                    Toast.makeText(context, "Escribe un prompt para enviar", Toast.LENGTH_SHORT).show()
                                                    return@Button
                                                }

                                                isTestingModel = true
                                                testErrorOutput = null
                                                testResponseOutput = null

                                                coroutineScope.launch {
                                                    val result = OpenAiCompatibleClient.generateSummary(
                                                        baseUrl = activeEntry.baseUrl.trim(),
                                                        apiKey = activeEntry.apiKey.trim(),
                                                        model = activeEntry.selectedModel.trim(),
                                                        prompt = "Eres un asistente de inteligencia artificial conciso y preciso.",
                                                        textToProcess = testPromptInput.trim()
                                                    )
                                                    isTestingModel = false
                                                    result.fold(
                                                        onSuccess = { answer ->
                                                            testResponseOutput = answer
                                                            Toast.makeText(context, "¡Respuesta de IA recibida correctamente!", Toast.LENGTH_SHORT).show()
                                                        },
                                                        onFailure = { err ->
                                                            testErrorOutput = err.message ?: "Error al conectar con el modelo"
                                                            Toast.makeText(context, "Error: ${err.message}", Toast.LENGTH_LONG).show()
                                                        }
                                                    )
                                                }
                                            },
                                            enabled = !isTestingModel,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.testTag("ai_test_send_button")
                                        ) {
                                            if (isTestingModel) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                    color = MaterialTheme.colorScheme.onPrimary
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Consultando IA...")
                                            } else {
                                                Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Enviar Prompt")
                                            }
                                        }
                                    }

                                    // Output Response Box
                                    AnimatedVisibility(visible = testResponseOutput != null) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = "Respuesta de la IA:",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = testResponseOutput ?: "",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }

                                    // Output Error Box
                                    AnimatedVisibility(visible = testErrorOutput != null) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = "Error de conexión:",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.error
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = testErrorOutput ?: "",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onErrorContainer
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                    } else {
                        // TAB 1: PROMPTS DE SISTEMA
                        item {
                            Text(
                                text = "Instrucciones y Prompts del Sistema",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "El prompt marcado con estrella será el utilizado para generar los resúmenes automáticos.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Add Prompt Input
                        item {
                            OutlinedCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    OutlinedTextField(
                                        value = newPromptText,
                                        onValueChange = { newPromptText = it },
                                        placeholder = { Text("Escribe un nuevo prompt de sistema...") },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                        minLines = 2
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        Button(
                                            onClick = {
                                                if (newPromptText.isNotBlank()) {
                                                    viewModel.addAiPrompt(newPromptText.trim())
                                                    newPromptText = ""
                                                }
                                            },
                                            enabled = newPromptText.isNotBlank(),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Añadir Prompt")
                                        }
                                    }
                                }
                            }
                        }

                        // Prompts List
                        itemsIndexed(aiConfig.prompts) { index, prompt ->
                            val isFirst = index == 0
                            ElevatedCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.elevatedCardColors(
                                    containerColor = if (isFirst) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        if (isFirst) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primary,
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(Icons.Default.Star, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(12.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Activo (Principal)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        } else {
                                            Text("Prompt #${index + 1}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            if (!isFirst) {
                                                IconButton(
                                                    onClick = { viewModel.setFirstAiPrompt(index) },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Poner de primero", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                            IconButton(
                                                onClick = {
                                                    editingPromptIndex = index
                                                    editingPromptText = prompt
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = "Editar prompt", modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(
                                                onClick = { viewModel.removeAiPrompt(index) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = "Eliminar prompt", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }

                                    if (editingPromptIndex == index) {
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            OutlinedTextField(
                                                value = editingPromptText,
                                                onValueChange = { editingPromptText = it },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.align(Alignment.End)) {
                                                TextButton(onClick = { editingPromptIndex = null }) { Text("Cancelar") }
                                                Button(
                                                    onClick = {
                                                        viewModel.updateAiPrompt(index, editingPromptText)
                                                        editingPromptIndex = null
                                                    }
                                                ) { Text("Guardar") }
                                            }
                                        }
                                    } else {
                                        Text(text = prompt, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                    }
                }

                // Footer
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Aceptar y Salir")
                    }
                }
            }
        }
    }
}
