package com.notevora.notely.feature.notes

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notevora.notely.core.common.ExternalPickerLockGuard
import com.notevora.notely.core.common.Formatters
import com.notevora.notely.core.ui.components.NotelyEmptyState
import com.notevora.notely.core.ui.components.NotelyNoteCard
import com.notevora.notely.domain.model.RepeatInterval
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarViewScreen(
    viewModel: NotesViewModel,
    onOpenNote: (String) -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var monthOffset by remember { mutableIntStateOf(0) }
    var selectedDayKey by remember { mutableStateOf(Formatters.formatDayKey(System.currentTimeMillis())) }

    val calendar = remember(monthOffset) {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, monthOffset)
        }
    }
    val year = calendar.get(Calendar.YEAR)
    val month = calendar.get(Calendar.MONTH)
    val daysInMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDayOfWeek = calendar.get(Calendar.DAY_OF_WEEK) - 1

    val notesByDay = remember(state.activeNotes) {
        state.activeNotes.groupBy { Formatters.formatDayKey(it.updatedAtMs) }
    }
    val monthTitle = remember(year, month) {
        java.text.SimpleDateFormat("MMMM yyyy", java.util.Locale.getDefault()).format(calendar.time)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Calendar") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { viewModel.createNoteForDayKey(selectedDayKey, onOpenNote) },
            ) {
                Icon(Icons.Outlined.EditNote, contentDescription = "Create note for $selectedDayKey")
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = { monthOffset-- }) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous month")
                    }
                    Text(monthTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    IconButton(onClick = { monthOffset++ }) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next month")
                    }
                }
            }

            item {
                val headers = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
                Row(modifier = Modifier.fillMaxWidth()) {
                    headers.forEach { h ->
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Text(h, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            val totalCells = firstDayOfWeek + daysInMonth
            val rows = (totalCells + 6) / 7
            items(rows) { rowIdx ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (col in 0 until 7) {
                        val dayNum = rowIdx * 7 + col - firstDayOfWeek + 1
                        if (dayNum in 1..daysInMonth) {
                            val key = String.format(java.util.Locale.US, "%04d-%02d-%02d", year, month + 1, dayNum)
                            val count = notesByDay[key]?.size ?: 0
                            val isSelected = key == selectedDayKey
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerLow,
                                    )
                                    .clickable { selectedDayKey = key }
                                    .padding(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text("$dayNum", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                if (count > 0) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                    )
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            val dayNotes = notesByDay[selectedDayKey].orEmpty()
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Notes on $selectedDayKey (${dayNotes.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    FilledTonalButton(onClick = { viewModel.createNoteForDayKey(selectedDayKey, onOpenNote) }) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Create Note")
                    }
                }
            }
            if (dayNotes.isEmpty()) {
                item {
                    Text("No notes on this date. Tap Create Note to add one.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                items(dayNotes, key = { it.id }) { note ->
                    NotelyNoteCard(note = note, isSelected = false, onClick = { onOpenNote(note.id) })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimelineViewScreen(
    viewModel: NotesViewModel,
    onOpenNote: (String) -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val grouped = remember(state.activeNotes) {
        state.activeNotes.sortedByDescending { it.updatedAtMs }.groupBy { Formatters.formatDateShort(it.updatedAtMs) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Timeline") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        if (grouped.isEmpty()) {
            NotelyEmptyState(
                icon = Icons.Outlined.Timeline,
                title = "No timeline entries",
                subtitle = "Your chronologically ordered notes will appear here.",
                modifier = Modifier.padding(padding),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                grouped.forEach { (dateLabel, notes) ->
                    item(key = "hdr_$dateLabel") {
                        Text(dateLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    items(notes, key = { it.id }) { note ->
                        NotelyNoteCard(note = note, isSelected = false, onClick = { onOpenNote(note.id) })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersScreen(
    viewModel: NotesViewModel,
    onOpenNote: (String) -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showCreateDialog by remember { mutableStateOf(false) }
    var reminderTitle by remember { mutableStateOf("") }
    var selectedNoteId by remember { mutableStateOf<String?>(null) }
    var delayHours by remember { mutableLongStateOf(1L) }
    var repeatInterval by remember { mutableStateOf(RepeatInterval.NONE) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Reminders") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                selectedNoteId = state.activeNotes.firstOrNull()?.id
                showCreateDialog = true
            }) {
                Icon(Icons.Outlined.Add, contentDescription = "Add reminder")
            }
        },
    ) { padding ->
        if (state.reminders.isEmpty()) {
            NotelyEmptyState(
                icon = Icons.Outlined.Alarm,
                title = "No reminders scheduled",
                subtitle = "Create one-time or repeating reminders linked to any encrypted note.",
                actionLabel = "Add Reminder",
                onAction = {
                    selectedNoteId = state.activeNotes.firstOrNull()?.id
                    showCreateDialog = true
                },
                modifier = Modifier.padding(padding),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.reminders, key = { it.id }) { rem ->
                    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().clickable { onOpenNote(rem.noteId) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = rem.isCompleted,
                                onCheckedChange = { viewModel.toggleReminderCompleted(rem.id, it) },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rem.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    textDecoration = if (rem.isCompleted) TextDecoration.LineThrough else null,
                                )
                                Text(
                                    text = "${Formatters.formatDateTime(rem.triggerAtMs)} · ${rem.repeatInterval.name}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { viewModel.deleteReminder(rem.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete reminder")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Schedule Reminder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = reminderTitle,
                        onValueChange = { reminderTitle = it },
                        label = { Text("Reminder title") },
                        singleLine = true,
                    )
                    Text("Trigger in:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1L to "1h", 3L to "3h", 24L to "Tomorrow").forEach { (hrs, lbl) ->
                            OutlinedButton(onClick = { delayHours = hrs }) {
                                Text(if (delayHours == hrs) "✓ $lbl" else lbl)
                            }
                        }
                    }
                    Text("Repeat:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RepeatInterval.entries.forEach { rep ->
                            OutlinedButton(onClick = { repeatInterval = rep }) {
                                Text(if (repeatInterval == rep) "✓ ${rep.name}" else rep.name)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val targetNote = selectedNoteId ?: state.activeNotes.firstOrNull()?.id ?: "standalone"
                        val titleText = reminderTitle.ifBlank { "Review encrypted note" }
                        viewModel.createReminder(
                            noteId = targetNote,
                            title = titleText,
                            triggerAtMs = System.currentTimeMillis() + delayHours * 3_600_000L,
                            repeat = repeatInterval,
                        )
                        reminderTitle = ""
                        showCreateDialog = false
                    },
                ) { Text("Schedule") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttachmentsScreen(
    viewModel: NotesViewModel,
    onOpenNote: (String) -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingExportId by remember { mutableStateOf<String?>(null) }
    var renameTargetId by remember { mutableStateOf<String?>(null) }
    var renameInput by remember { mutableStateOf("") }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val targetNoteId = state.activeNotes.firstOrNull()?.id ?: return@rememberLauncherForActivityResult
            viewModel.importAttachment(targetNoteId, uri.toString())
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri: Uri? ->
        val attId = pendingExportId
        if (uri != null && attId != null) {
            viewModel.exportAttachment(attId, uri.toString())
        }
        pendingExportId = null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Encrypted Attachments (${state.attachments.size})") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                ExternalPickerLockGuard.markLaunchingPicker()
                importLauncher.launch(arrayOf("*/*"))
            }) {
                Icon(Icons.Outlined.Add, contentDescription = "Attach file")
            }
        },
    ) { padding ->
        if (state.attachments.isEmpty()) {
            NotelyEmptyState(
                icon = Icons.Outlined.AttachFile,
                title = "No encrypted attachments",
                subtitle = "Import images, PDFs, documents, or audio files via Storage Access Framework. All files are encrypted with AES-256-GCM.",
                actionLabel = "Import File",
                onAction = {
                    ExternalPickerLockGuard.markLaunchingPicker()
                    importLauncher.launch(arrayOf("*/*"))
                },
                modifier = Modifier.padding(padding),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.attachments, key = { it.id }) { item ->
                    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().clickable { onOpenNote(item.noteId) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.AttachFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.displayName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${item.category.name} · ${Formatters.formatBytes(item.sizeBytes)} · ${item.mimeType}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = {
                                renameTargetId = item.id
                                renameInput = item.displayName
                            }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Rename attachment")
                            }
                            IconButton(onClick = {
                                pendingExportId = item.id
                                ExternalPickerLockGuard.markLaunchingPicker()
                                exportLauncher.launch(item.displayName)
                            }) {
                                Icon(Icons.Outlined.Download, contentDescription = "Export attachment")
                            }
                            IconButton(onClick = { viewModel.deleteAttachment(item.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete attachment")
                            }
                        }
                    }
                }
            }
        }
    }

    if (renameTargetId != null) {
        AlertDialog(
            onDismissRequest = { renameTargetId = null },
            title = { Text("Rename Attachment") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("File name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        renameTargetId?.let { viewModel.renameAttachment(it, renameInput) }
                        renameTargetId = null
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTargetId = null }) { Text("Cancel") }
            },
        )
    }
}
