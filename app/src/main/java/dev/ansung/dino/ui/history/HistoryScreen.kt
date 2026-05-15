package dev.ansung.dino.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Send
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import dev.ansung.dino.data.local.entities.FollowUpEntity
import dev.ansung.dino.data.local.entities.TaskStatus
import dev.jeziellago.compose.markdowntext.MarkdownText
import coil3.request.ImageRequest
import dev.ansung.dino.util.saveImageToGallery
import dev.ansung.dino.util.shareImage
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(viewModel: HistoryViewModel = viewModel()) {
    val fossilItems by viewModel.fossilItems.collectAsState()
    val continuingFossilId by viewModel.continuingFossilId.collectAsStateWithLifecycle()
    val busyFollowUpId by viewModel.busyFollowUpId.collectAsStateWithLifecycle()
    var selectedFossilId by remember { mutableStateOf<Long?>(null) }

    // Always derive the live item from the current flow state so streaming updates are reflected
    val selectedItem = selectedFossilId?.let { id -> fossilItems.find { it.fossil.id == id } }

    // Pop back if the selected item was deleted
    if (selectedFossilId != null && selectedItem == null) {
        selectedFossilId = null
    }

    if (selectedItem != null) {
        val followUps by viewModel.followUpsForFossil(selectedItem.fossil.id)
            .collectAsStateWithLifecycle(emptyList())

        FossilDetailScreen(
            item = selectedItem,
            followUps = followUps,
            isContinuing = continuingFossilId == selectedItem.fossil.id,
            busyFollowUpId = busyFollowUpId,
            onBack = { selectedFossilId = null },
            onDelete = { viewModel.deleteFossil(selectedItem); selectedFossilId = null },
            onContinue = { viewModel.continueResponse(selectedItem) },
            onAskFollowUp = { question -> viewModel.askFollowUp(selectedItem, question, followUps) },
            onContinueFollowUp = { fu -> viewModel.continueFollowUp(selectedItem, fu, followUps) }
        )
    } else {
        FossilListScreen(
            items = fossilItems,
            onItemClick = { selectedFossilId = it.fossil.id },
            onDelete = { viewModel.deleteFossil(it) }
        )
    }
}

@Composable
private fun FossilListScreen(
    items: List<FossilItem>,
    onItemClick: (FossilItem) -> Unit,
    onDelete: (FossilItem) -> Unit
) {
    if (items.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "No fossils yet.\nCapture an image to get started.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items, key = { it.fossil.id }) { item ->
            FossilCard(item = item, onClick = { onItemClick(item) }, onDelete = { onDelete(item) })
        }
    }
}

@Composable
private fun FossilCard(item: FossilItem, onClick: () -> Unit, onDelete: () -> Unit) {
    val dateStr = remember(item.fossil.timestamp) {
        SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date(item.fossil.timestamp))
    }
    var showDeleteDialog by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FossilThumbnail(path = item.task?.imagePath)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(dateStr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                // Always plain text in list — markdown in a clipped 3-line preview is unreadable
                Text(
                    item.fossil.responseContent.replace(Regex("^#+\\s+", RegexOption.MULTILINE), "").trim(),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = { showDeleteDialog = true }) {
                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (showDeleteDialog) {
        DeleteConfirmDialog(onConfirm = { onDelete(); showDeleteDialog = false }, onDismiss = { showDeleteDialog = false })
    }
}

@Composable
private fun FossilThumbnail(path: String?) {
    val file = path?.let { File(it) }
    if (file != null && file.exists()) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current).data(file).build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(72.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
        )
    } else {
        Box(
            modifier = Modifier.size(72.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text("🦕", style = MaterialTheme.typography.headlineMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FossilDetailScreen(
    item: FossilItem,
    followUps: List<FollowUpEntity>,
    isContinuing: Boolean,
    busyFollowUpId: Long?,
    onBack: () -> Unit,
    onDelete: () -> Unit,
    onContinue: () -> Unit,
    onAskFollowUp: (String) -> Unit,
    onContinueFollowUp: (FollowUpEntity) -> Unit
) {
    val context = LocalContext.current
    val dateStr = remember(item.fossil.timestamp) {
        SimpleDateFormat("MMMM dd, yyyy  HH:mm", Locale.getDefault()).format(Date(item.fossil.timestamp))
    }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showFullscreen by remember { mutableStateOf(false) }
    var saveSnackbar by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val imageFile = item.task?.imagePath?.let { File(it) }?.takeIf { it.exists() }

    LaunchedEffect(saveSnackbar) {
        saveSnackbar?.let {
            snackbarHostState.showSnackbar(it)
            saveSnackbar = null
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Fossil Detail") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (imageFile != null) {
                        IconButton(onClick = {
                            val ok = saveImageToGallery(context, imageFile)
                            saveSnackbar = if (ok) "Image saved to gallery" else "Failed to save image"
                        }) {
                            Icon(Icons.Default.Download, contentDescription = "Save to gallery")
                        }
                        IconButton(onClick = { shareImage(context, imageFile) }) {
                            Icon(Icons.Default.Share, contentDescription = "Share image")
                        }
                    }
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (imageFile != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(imageFile).build(),
                    contentDescription = "Captured image",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { showFullscreen = true }
                )
                Text(
                    "Tap image to fullscreen",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }

            Text(dateStr, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            val isComplete = item.task?.status == TaskStatus.COMPLETED
            Card(modifier = Modifier.fillMaxWidth()) {
                if (isComplete) {
                    MarkdownText(
                        markdown = item.fossil.responseContent,
                        modifier = Modifier.padding(16.dp)
                    )
                } else {
                    Text(
                        item.fossil.responseContent,
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }

            if (isComplete && (item.fossil.truncated || isContinuing)) {
                Button(
                    onClick = onContinue,
                    enabled = !isContinuing,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    if (isContinuing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Continuing...")
                    } else {
                        Text("Continue")
                    }
                }
            }

            if (followUps.isNotEmpty()) {
                HorizontalDivider()
            }

            followUps.forEach { fu ->
                FollowUpCard(
                    followUp = fu,
                    isBusy = busyFollowUpId == fu.id,
                    onContinue = { onContinueFollowUp(fu) },
                    busyFollowUpId = busyFollowUpId
                )
            }

            if (isComplete) {
                FollowUpInputRow(
                    busy = busyFollowUpId != null || isContinuing,
                    onSend = onAskFollowUp
                )
            }
        }
    }

    if (showFullscreen && imageFile != null) {
        FullscreenImageViewer(file = imageFile, onDismiss = { showFullscreen = false })
    }

    if (showDeleteDialog) {
        DeleteConfirmDialog(onConfirm = { onDelete(); showDeleteDialog = false }, onDismiss = { showDeleteDialog = false })
    }
}

@Composable
private fun FollowUpCard(
    followUp: FollowUpEntity,
    isBusy: Boolean,
    busyFollowUpId: Long?,
    onContinue: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Question bubble
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Surface(
                shape = RoundedCornerShape(12.dp, 4.dp, 12.dp, 12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.widthIn(max = 280.dp)
            ) {
                Text(
                    followUp.question,
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        // Answer bubble
        if (followUp.answer.isNotEmpty() || isBusy) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                Surface(
                    shape = RoundedCornerShape(4.dp, 12.dp, 12.dp, 12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.widthIn(max = 300.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (followUp.answer.isNotEmpty()) {
                            MarkdownText(markdown = followUp.answer)
                        }
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        }
                        if (!isBusy && followUp.truncated && busyFollowUpId == null) {
                            TextButton(onClick = onContinue, contentPadding = PaddingValues(0.dp)) {
                                Text("Continue", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FollowUpInputRow(busy: Boolean, onSend: (String) -> Unit) {
    var text by remember { mutableStateOf("") }

    fun submit() {
        val q = text.trim()
        if (q.isNotEmpty() && !busy) {
            onSend(q)
            text = ""
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f),
            placeholder = { Text("Ask a follow-up question...") },
            enabled = !busy,
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { submit() })
        )
        IconButton(onClick = { submit() }, enabled = text.isNotBlank() && !busy) {
            if (busy) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Default.Send, contentDescription = "Send")
            }
        }
    }
}

@Composable
private fun FullscreenImageViewer(file: File, onDismiss: () -> Unit) {
    var scale by remember { mutableStateOf(1f) }
    var offsetX by remember { mutableStateOf(0f) }
    var offsetY by remember { mutableStateOf(0f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(file).build(),
                contentDescription = "Fullscreen image",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offsetX,
                        translationY = offsetY
                    )
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 5f)
                            offsetX += pan.x * scale
                            offsetY += pan.y * scale
                        }
                    }
            )
        }
    }
}

@Composable
private fun DeleteConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete Fossil") },
        text = { Text("This will permanently delete the image and response.") },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Delete", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
