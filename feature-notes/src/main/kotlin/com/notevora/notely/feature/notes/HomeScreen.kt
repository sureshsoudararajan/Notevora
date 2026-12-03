package com.notevora.notely.feature.notes

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notevora.notely.core.common.AppResult
import com.notevora.notely.core.ui.components.NotelyEmptyState
import com.notevora.notely.core.ui.components.NotelyNoteCard
import com.notevora.notely.domain.model.Note
import com.notevora.notely.domain.model.NoteSortOrder
import com.notevora.notely.domain.model.NoteType
import com.notevora.notely.domain.model.UrlPreviewMetadata
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    viewModel: NotesViewModel,
    isTabletExpanded: Boolean,
    onOpenNote: (String) -> Unit,
    onCreateNote: (NoteType) -> Unit,
    onOpenVoiceRecorder: () -> Unit,
    onOpenDrawing: () -> Unit,
    onOpenOcrScanner: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenTimeline: () -> Unit,
    onOpenReminders: () -> Unit,
    onExportSelectedNotes: (Set<String>) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var fabExpanded by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showMoveFolderDialog by remember { mutableStateOf(false) }
    var showImportUrlDialog by remember { mutableStateOf(false) }
    var importUrlInput by remember { mutableStateOf("https://") }
    var urlPreviewLoading by remember { mutableStateOf(false) }
    var urlPreviewError by remember { mutableStateOf<String?>(null) }
    var urlPreviewMeta by remember { mutableStateOf<UrlPreviewMetadata?>(null) }

    LaunchedEffect(statusMsg) {
        statusMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    val folderNamesById = remember(state.folders) { state.folders.associate { it.id to it.name } }
    val tagNamesById = remember(state.tags) { state.tags.associate { it.id to it.name } }
    val columns = if (isTabletExpanded) 2 else 1

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (state.selectedNoteIds.isNotEmpty()) {
                val selectedNotes = state.activeNotes.filter { it.id in state.selectedNoteIds }
                val allPinned = selectedNotes.isNotEmpty() && selectedNotes.all { it.isPinned }
                val allFavorited = selectedNotes.isNotEmpty() && selectedNotes.all { it.isFavorite }
                val allArchived = selectedNotes.isNotEmpty() && selectedNotes.all { it.isArchived }
                TopAppBar(
                    title = { Text("${state.selectedNoteIds.size} selected") },
                    navigationIcon = {
                        IconButton(onClick = viewModel::clearSelection) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear selection")
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.bulkPin(!allPinned) }) {
                            Icon(
                                imageVector = if (allPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                contentDescription = if (allPinned) "Unpin selected" else "Pin selected",
                                tint = if (allPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        IconButton(onClick = { viewModel.bulkFavorite(!allFavorited) }) {
                            Icon(
                                imageVector = if (allFavorited) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = if (allFavorited) "Remove from favorites" else "Add to favorites",
                                tint = if (allFavorited) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        IconButton(onClick = { showMoveFolderDialog = true }) {
                            Icon(Icons.Outlined.DriveFileMove, contentDescription = "Move to folder")
                        }
                        IconButton(onClick = { viewModel.bulkArchive(!allArchived) }) {
                            Icon(
                                imageVector = if (allArchived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                                contentDescription = if (allArchived) "Unarchive selected" else "Archive selected",
                            )
                        }
                        IconButton(onClick = {
                            onExportSelectedNotes(state.selectedNoteIds)
                            viewModel.clearSelection()
                        }) {
                            Icon(Icons.Outlined.UploadFile, contentDescription = "Export selected")
                        }
                        IconButton(onClick = viewModel::bulkTrash) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Move selected to trash")
                        }
                    },
                )
            } else {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = "Notevora encrypted vault",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(6.dp).size(18.dp),
                                )
                            }
                            Column {
                                Text("Notevora", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    "Notely Encrypted Workspace",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    actions = {
                        Box {
                            IconButton(onClick = { showSortMenu = true }) {
                                Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = "Sort notes")
                            }
                            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                NoteSortOrder.entries.forEach { order ->
                                    DropdownMenuItem(
                                        text = { Text(order.displayLabel()) },
                                        onClick = {
                                            viewModel.setSortOrder(order)
                                            showSortMenu = false
                                        },
                                    )
                                }
                            }
                        }
                        IconButton(onClick = onOpenSearch) {
                            Icon(Icons.Outlined.Search, contentDescription = "Search")
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AnimatedVisibility(visible = fabExpanded) {
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SpeedDialRow("Import URL", Icons.Outlined.Language) {
                            fabExpanded = false
                            importUrlInput = "https://"
                            urlPreviewError = null
                            urlPreviewMeta = null
                            showImportUrlDialog = true
                        }
                        SpeedDialRow("Scan Document", Icons.Outlined.DocumentScanner) {
                            fabExpanded = false; onOpenOcrScanner()
                        }
                        SpeedDialRow("New Drawing", Icons.Outlined.Brush) {
                            fabExpanded = false; onOpenDrawing()
                        }
                        SpeedDialRow("New Voice Note", Icons.Outlined.Mic) {
                            fabExpanded = false; onOpenVoiceRecorder()
                        }
                        SpeedDialRow("New Checklist", Icons.Outlined.CheckBox) {
                            fabExpanded = false; onCreateNote(NoteType.CHECKLIST)
                        }
                        SpeedDialRow("New Text Note", Icons.Outlined.EditNote) {
                            fabExpanded = false; onCreateNote(NoteType.TEXT)
                        }
                    }
                }
                ExtendedFloatingActionButton(
                    onClick = { fabExpanded = !fabExpanded },
                    icon = { Icon(if (fabExpanded) Icons.Outlined.Close else Icons.Outlined.Add, contentDescription = null) },
                    text = { Text(if (fabExpanded) "Close" else "Create") },
                )
            }
        },
    ) { padding ->
        if (state.activeNotes.isEmpty()) {
            NotelyEmptyState(
                icon = Icons.Outlined.EditNote,
                title = "Your encrypted vault is ready",
                subtitle = "Create a rich-text note, checklist, voice recording with offline Whisper transcription, drawing, or OCR scan.",
                actionLabel = "Create First Note",
                onAction = { onCreateNote(NoteType.TEXT) },
                modifier = Modifier.padding(padding),
            )
        } else {
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(columns),
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalItemSpacing = 12.dp,
            ) {
                if (state.showProductivityOverview) {
                    item(span = StaggeredGridItemSpan.FullLine) {
                        ProductivityOverviewCard(
                            totalNotes = state.activeNotes.size,
                            pinnedCount = state.pinnedNotes.size,
                            pendingReminders = state.reminders.count { !it.isCompleted },
                            onDailyNote = { viewModel.createOrOpenDailyNote(onOpenNote) },
                            onWeeklyNote = { viewModel.createOrOpenWeeklyNote(onOpenNote) },
                            onOpenCalendar = onOpenCalendar,
                            onOpenTimeline = onOpenTimeline,
                            onOpenReminders = onOpenReminders,
                        )
                    }
                }

                if (state.folders.isNotEmpty()) {
                    item(span = StaggeredGridItemSpan.FullLine) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Folders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(state.folders.take(10), key = { it.id }) { folder ->
                                    AssistChip(
                                        onClick = { onOpenFolder(folder.id) },
                                        leadingIcon = { Icon(Icons.Outlined.Folder, null, modifier = Modifier.size(16.dp)) },
                                        label = { Text("${folder.name} (${folder.noteCount})") },
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.pinnedNotes.isNotEmpty()) {
                    item(span = StaggeredGridItemSpan.FullLine) {
                        Text("Pinned", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    items(state.pinnedNotes, key = { "pin_${it.id}" }) { note ->
                        NotelyNoteCard(
                            note = note,
                            isSelected = note.id in state.selectedNoteIds,
                            folderName = note.folderId?.let { folderNamesById[it] },
                            tagNames = note.tagIds.mapNotNull { tagNamesById[it] },
                            onClick = {
                                if (state.selectedNoteIds.isNotEmpty()) viewModel.toggleSelection(note.id)
                                else onOpenNote(note.id)
                            },
                            onLongClick = { viewModel.toggleSelection(note.id) },
                        )
                    }
                }

                if (state.recentNotes.isNotEmpty()) {
                    item(span = StaggeredGridItemSpan.FullLine) {
                        Text("Recently Edited", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    item(span = StaggeredGridItemSpan.FullLine) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(state.recentNotes.take(6), key = { "rec_${it.id}" }) { note ->
                                Box(modifier = Modifier.width(240.dp)) {
                                    NotelyNoteCard(
                                        note = note,
                                        isSelected = note.id in state.selectedNoteIds,
                                        folderName = note.folderId?.let { folderNamesById[it] },
                                        tagNames = note.tagIds.mapNotNull { tagNamesById[it] },
                                        onClick = {
                                            if (state.selectedNoteIds.isNotEmpty()) viewModel.toggleSelection(note.id)
                                            else onOpenNote(note.id)
                                        },
                                        onLongClick = { viewModel.toggleSelection(note.id) },
                                    )
                                }
                            }
                        }
                    }
                }

                item(span = StaggeredGridItemSpan.FullLine) {
                    Text(
                        "All Notes (${state.activeNotes.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                items(state.activeNotes, key = { it.id }) { note ->
                    NotelyNoteCard(
                        note = note,
                        isSelected = note.id in state.selectedNoteIds,
                        folderName = note.folderId?.let { folderNamesById[it] },
                        tagNames = note.tagIds.mapNotNull { tagNamesById[it] },
                        onClick = {
                            if (state.selectedNoteIds.isNotEmpty()) viewModel.toggleSelection(note.id)
                            else onOpenNote(note.id)
                        },
                        onLongClick = { viewModel.toggleSelection(note.id) },
                    )
                }

                item(span = StaggeredGridItemSpan.FullLine) {
                    Spacer(Modifier.height(72.dp))
                }
            }
        }
    }

    if (showMoveFolderDialog) {
        AlertDialog(
            onDismissRequest = { showMoveFolderDialog = false },
            title = { Text("Move to Folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = {
                        viewModel.bulkMoveToFolder(null)
                        showMoveFolderDialog = false
                    }) { Text("Root (No Folder)") }
                    state.folders.forEach { folder ->
                        TextButton(onClick = {
                            viewModel.bulkMoveToFolder(folder.id)
                            showMoveFolderDialog = false
                        }) { Text("${folder.name} (${folder.noteCount})") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMoveFolderDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showImportUrlDialog) {
        val previewThumbBitmap = remember(urlPreviewMeta?.thumbnailBytes) {
            urlPreviewMeta?.thumbnailBytes?.let { bytes ->
                runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
            }
        }
        AlertDialog(
            onDismissRequest = { if (!urlPreviewLoading) showImportUrlDialog = false },
            title = { Text("Import URL with Open Graph") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = importUrlInput,
                        onValueChange = { importUrlInput = it },
                        label = { Text("Web URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            enabled = !urlPreviewLoading && importUrlInput.isNotBlank(),
                            onClick = {
                                urlPreviewLoading = true
                                urlPreviewError = null
                                coroutineScope.launch {
                                    when (val res = viewModel.fetchUrlMetadata(importUrlInput)) {
                                        is AppResult.Success -> urlPreviewMeta = res.data
                                        is AppResult.Error -> urlPreviewError = res.error.message
                                    }
                                    urlPreviewLoading = false
                                }
                            },
                        ) {
                            Text(if (urlPreviewLoading) "Fetching…" else "Fetch OG Preview")
                        }
                        if (urlPreviewLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        }
                    }
                    urlPreviewError?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    urlPreviewMeta?.let { meta ->
                        Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                previewThumbBitmap?.let { bmp ->
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = "Open Graph thumbnail",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(10.dp)),
                                    )
                                }
                                if (meta.siteName.isNotBlank()) {
                                    Text(meta.siteName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Text(meta.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                if (meta.description.isNotBlank()) {
                                    Text(meta.description, style = MaterialTheme.typography.bodySmall, maxLines = 3)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !urlPreviewLoading && importUrlInput.isNotBlank(),
                    onClick = {
                        val existing = urlPreviewMeta
                        if (existing != null) {
                            showImportUrlDialog = false
                            viewModel.createNoteFromUrl(existing, onOpenNote)
                        } else {
                            urlPreviewLoading = true
                            urlPreviewError = null
                            coroutineScope.launch {
                                when (val res = viewModel.fetchUrlMetadata(importUrlInput)) {
                                    is AppResult.Success -> {
                                        urlPreviewMeta = res.data
                                        showImportUrlDialog = false
                                        viewModel.createNoteFromUrl(res.data, onOpenNote)
                                    }
                                    is AppResult.Error -> {
                                        urlPreviewError = res.error.message
                                    }
                                }
                                urlPreviewLoading = false
                            }
                        }
                    },
                ) { Text("Import Note") }
            },
            dismissButton = {
                TextButton(onClick = { showImportUrlDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ProductivityOverviewCard(
    totalNotes: Int,
    pinnedCount: Int,
    pendingReminders: Int,
    onDailyNote: () -> Unit,
    onWeeklyNote: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenTimeline: () -> Unit,
    onOpenReminders: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Productivity Hub", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("$totalNotes notes · $pinnedCount pinned · $pendingReminders reminders", style = MaterialTheme.typography.labelSmall)
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    AssistChip(
                        onClick = onDailyNote,
                        leadingIcon = { Icon(Icons.Outlined.Today, null, Modifier.size(16.dp)) },
                        label = { Text("Daily Note") },
                    )
                }
                item {
                    AssistChip(
                        onClick = onWeeklyNote,
                        leadingIcon = { Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(16.dp)) },
                        label = { Text("Weekly Note") },
                    )
                }
                item {
                    AssistChip(
                        onClick = onOpenCalendar,
                        leadingIcon = { Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(16.dp)) },
                        label = { Text("Calendar") },
                    )
                }
                item {
                    AssistChip(
                        onClick = onOpenTimeline,
                        leadingIcon = { Icon(Icons.Outlined.Timeline, null, Modifier.size(16.dp)) },
                        label = { Text("Timeline") },
                    )
                }
                item {
                    AssistChip(
                        onClick = onOpenReminders,
                        leadingIcon = { Icon(Icons.Outlined.Alarm, null, Modifier.size(16.dp)) },
                        label = { Text("Reminders ($pendingReminders)") },
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeedDialRow(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(shape = RoundedCornerShape(10.dp), tonalElevation = 3.dp) {
            Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
        }
        SmallFloatingActionButton(onClick = onClick) {
            Icon(icon, contentDescription = label)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesFilterListScreen(
    title: String,
    notes: List<Note>,
    emptyTitle: String,
    emptySubtitle: String,
    isTrashMode: Boolean = false,
    isArchiveMode: Boolean = false,
    viewModel: NotesViewModel,
    isTabletExpanded: Boolean,
    onOpenNote: (String) -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val folderNames = remember(state.folders, state.trashedFolders) {
        (state.folders + state.trashedFolders).associate { it.id to it.name }
    }
    val tagNames = remember(state.tags) { state.tags.associate { it.id to it.name } }
    val columns = if (isTabletExpanded) 2 else 1
    val trashedFolders = if (isTrashMode) state.trashedFolders else emptyList()
    val totalCount = notes.size + trashedFolders.size
    val selectedInList = notes.filter { it.id in state.selectedNoteIds }

    Scaffold(
        topBar = {
            if (!isTrashMode && selectedInList.isNotEmpty()) {
                val allPinned = selectedInList.all { it.isPinned }
                val allFavorited = selectedInList.all { it.isFavorite }
                val allArchived = selectedInList.all { it.isArchived }
                TopAppBar(
                    title = { Text("${selectedInList.size} selected") },
                    navigationIcon = {
                        IconButton(onClick = viewModel::clearSelection) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear selection")
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.bulkPin(!allPinned) }) {
                            Icon(
                                imageVector = if (allPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                contentDescription = if (allPinned) "Unpin selected" else "Pin selected",
                                tint = if (allPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        IconButton(onClick = { viewModel.bulkFavorite(!allFavorited) }) {
                            Icon(
                                imageVector = if (allFavorited) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = if (allFavorited) "Remove from favorites" else "Add to favorites",
                                tint = if (allFavorited) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        IconButton(onClick = { viewModel.bulkArchive(!allArchived) }) {
                            Icon(
                                imageVector = if (allArchived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                                contentDescription = if (allArchived) "Unarchive selected" else "Archive selected",
                            )
                        }
                        IconButton(onClick = viewModel::bulkTrash) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Move selected to trash")
                        }
                    },
                )
            } else {
                TopAppBar(
                    title = { Text("$title ($totalCount)") },
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.Outlined.Close, contentDescription = "Back")
                            }
                        }
                    },
                    actions = {
                        if (isTrashMode && totalCount > 0) {
                            TextButton(onClick = viewModel::emptyTrash) {
                                Text("Empty Trash")
                            }
                        }
                    },
                )
            }
        },
    ) { padding ->
        if (totalCount == 0) {
            NotelyEmptyState(
                icon = if (isTrashMode) Icons.Outlined.Delete else Icons.Outlined.EditNote,
                title = emptyTitle,
                subtitle = emptySubtitle,
                modifier = Modifier.padding(padding),
            )
        } else {
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(columns),
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalItemSpacing = 12.dp,
            ) {
                if (trashedFolders.isNotEmpty()) {
                    item(span = StaggeredGridItemSpan.FullLine) {
                        Text(
                            "Deleted Folders (${trashedFolders.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    items(trashedFolders, key = { "tr_folder_${it.id}" }) { folder ->
                        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Outlined.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(folder.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                        Text("${folder.noteCount} note(s) inside", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { viewModel.restoreFolderFromTrash(folder.id) }) {
                                        Icon(Icons.Outlined.RestoreFromTrash, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Restore Folder")
                                    }
                                    TextButton(onClick = { viewModel.deleteFolderPermanently(folder.id) }) {
                                        Icon(Icons.Outlined.DeleteForever, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Delete Forever")
                                    }
                                }
                            }
                        }
                    }
                }

                if (notes.isNotEmpty() && trashedFolders.isNotEmpty()) {
                    item(span = StaggeredGridItemSpan.FullLine) {
                        Text(
                            "Deleted Notes (${notes.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                items(notes, key = { it.id }) { note ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        NotelyNoteCard(
                            note = note,
                            isSelected = !isTrashMode && note.id in state.selectedNoteIds,
                            folderName = note.folderId?.let { folderNames[it] },
                            tagNames = note.tagIds.mapNotNull { tagNames[it] },
                            onClick = {
                                if (!isTrashMode && state.selectedNoteIds.isNotEmpty()) {
                                    viewModel.toggleSelection(note.id)
                                } else {
                                    onOpenNote(note.id)
                                }
                            },
                            onLongClick = {
                                if (!isTrashMode) {
                                    viewModel.toggleSelection(note.id)
                                }
                            },
                        )
                        if (isTrashMode) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { viewModel.restoreFromTrash(setOf(note.id)) }) {
                                    Icon(Icons.Outlined.RestoreFromTrash, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Restore")
                                }
                                TextButton(onClick = { viewModel.deletePermanently(setOf(note.id)) }) {
                                    Icon(Icons.Outlined.DeleteForever, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Delete Forever")
                                }
                            }
                        } else if (isArchiveMode) {
                            TextButton(onClick = { viewModel.unarchiveNote(note.id) }) {
                                Icon(Icons.Outlined.Unarchive, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Unarchive")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun NoteSortOrder.displayLabel(): String = when (this) {
    NoteSortOrder.UPDATED_DESC -> "Recently Updated"
    NoteSortOrder.UPDATED_ASC -> "Oldest Updated"
    NoteSortOrder.CREATED_DESC -> "Newest Created"
    NoteSortOrder.CREATED_ASC -> "Oldest Created"
    NoteSortOrder.TITLE_ASC -> "Title A → Z"
    NoteSortOrder.TITLE_DESC -> "Title Z → A"
}
