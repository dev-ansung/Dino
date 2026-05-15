package dev.ansung.dino.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.ansung.dino.data.local.entities.ExpertEntity
import dev.ansung.dino.engine.EngineStatus

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = viewModel()) {
    val experts by viewModel.experts.collectAsStateWithLifecycle()
    val engineStatus by viewModel.engineStatus.collectAsStateWithLifecycle()
    val isDownloading by viewModel.isDownloading.collectAsStateWithLifecycle()
    val logLines by viewModel.logLines.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }
    var editingExpert by remember { mutableStateOf<ExpertEntity?>(null) }

    LaunchedEffect(Unit) { viewModel.checkEngineStatus() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            DinoStatusCard(
                status = engineStatus,
                isDownloading = isDownloading,
                onRefresh = { viewModel.checkEngineStatus() },
                onDownload = { viewModel.downloadModel() }
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Experts", style = MaterialTheme.typography.titleMedium)
                FilledTonalIconButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Add Expert")
                }
            }
        }

        if (experts.isEmpty()) {
            item {
                Text(
                    "No experts yet. Add one to get started.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(experts, key = { it.id }) { expert ->
                ExpertCard(
                    expert = expert,
                    onEdit = { editingExpert = expert },
                    onDelete = { viewModel.deleteExpert(expert) }
                )
            }
        }

        item {
            LogConsoleCard(lines = logLines, onClear = { viewModel.clearLog() })
        }
    }

    if (showAddDialog) {
        ExpertDialog(
            title = "Add Expert",
            onDismiss = { showAddDialog = false },
            onConfirm = { name, prompt, memoryEnabled, memoryLimit ->
                viewModel.addExpert(name, prompt, memoryEnabled, memoryLimit)
                showAddDialog = false
            }
        )
    }

    editingExpert?.let { expert ->
        ExpertDialog(
            title = "Edit Expert",
            initialName = expert.name,
            initialPrompt = expert.systemPrompt,
            initialMemoryEnabled = expert.memoryEnabled,
            initialMemoryLimit = expert.memoryLimit,
            onDismiss = { editingExpert = null },
            onConfirm = { name, prompt, memoryEnabled, memoryLimit ->
                viewModel.updateExpert(expert.copy(name = name, systemPrompt = prompt, memoryEnabled = memoryEnabled, memoryLimit = memoryLimit))
                editingExpert = null
            }
        )
    }
}

@Composable
private fun DinoStatusCard(
    status: EngineStatus?,
    isDownloading: Boolean,
    onRefresh: () -> Unit,
    onDownload: () -> Unit
) {
    val (statusText, statusColor) = when {
        isDownloading -> "Downloading model..." to MaterialTheme.colorScheme.secondary
        status == EngineStatus.AVAILABLE -> "Gemini Nano ready" to MaterialTheme.colorScheme.primary
        status == EngineStatus.DOWNLOADING -> "Downloading..." to MaterialTheme.colorScheme.secondary
        status == EngineStatus.DOWNLOADABLE -> "Model available to download" to MaterialTheme.colorScheme.tertiary
        status == EngineStatus.UNAVAILABLE -> "Incompatible device" to MaterialTheme.colorScheme.error
        else -> "Checking status..." to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Dino Engine Status", style = MaterialTheme.typography.titleSmall)
            Text(statusText, style = MaterialTheme.typography.bodyMedium, color = statusColor)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onRefresh, enabled = !isDownloading) {
                    Text("Refresh")
                }
                if (status == EngineStatus.DOWNLOADABLE) {
                    Button(onClick = onDownload) {
                        Text("Download Model")
                    }
                }
            }

            if (status == EngineStatus.UNAVAILABLE) {
                Text(
                    "This device does not support Gemini Nano. A Pixel 9 or newer with AICore is required.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ExpertCard(
    expert: ExpertEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var showDeleteDialog by remember { mutableStateOf(false) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(expert.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Row {
                    TextButton(onClick = onEdit) { Text("Edit") }
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
            Text(
                expert.systemPrompt,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
            if (expert.memoryEnabled) {
                val limitLabel = if (expert.memoryLimit > 0) "last ${expert.memoryLimit}" else "all"
                Text(
                    "Memory on ($limitLabel messages)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Expert") },
            text = { Text("Are you sure you want to delete \"${expert.name}\"?") },
            confirmButton = {
                TextButton(onClick = { onDelete(); showDeleteDialog = false }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun LogConsoleCard(lines: List<String>, onClear: () -> Unit) {
    val listState = rememberLazyListState()

    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) listState.animateScrollToItem(lines.size - 1)
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Log Console", style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = onClear) { Text("Clear") }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small)
            ) {
                if (lines.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "No logs yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    SelectionContainer {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            items(lines) { line ->
                                Text(
                                    line,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    softWrap = true
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpertDialog(
    title: String,
    initialName: String = "",
    initialPrompt: String = "",
    initialMemoryEnabled: Boolean = false,
    initialMemoryLimit: Int = 0,
    onDismiss: () -> Unit,
    onConfirm: (name: String, prompt: String, memoryEnabled: Boolean, memoryLimit: Int) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var prompt by remember { mutableStateOf(initialPrompt) }
    var memoryEnabled by remember { mutableStateOf(initialMemoryEnabled) }
    var memoryLimitText by remember { mutableStateOf(if (initialMemoryLimit > 0) initialMemoryLimit.toString() else "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("System Prompt") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Memory", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Include past responses as context",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = memoryEnabled, onCheckedChange = { memoryEnabled = it })
                }

                if (memoryEnabled) {
                    OutlinedTextField(
                        value = memoryLimitText,
                        onValueChange = { memoryLimitText = it.filter { c -> c.isDigit() } },
                        label = { Text("Last N messages (0 = all)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val limit = memoryLimitText.toIntOrNull() ?: 0
                    onConfirm(name.trim(), prompt.trim(), memoryEnabled, limit)
                },
                enabled = name.isNotBlank() && prompt.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
