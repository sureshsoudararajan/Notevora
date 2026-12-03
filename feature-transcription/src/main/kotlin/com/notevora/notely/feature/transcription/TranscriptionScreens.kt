package com.notevora.notely.feature.transcription

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notevora.notely.core.common.Formatters
import com.notevora.notely.core.ui.components.NotelyEmptyState
import com.notevora.notely.domain.model.ModelDownloadStatus
import com.notevora.notely.domain.model.TranscriptSegment

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SynchronizedTranscriptScreen(
    recordingId: String,
    viewModel: TranscriptionViewModel,
    onBack: () -> Unit,
    onOpenLanguageManager: () -> Unit,
    onOpenNote: ((String) -> Unit)? = null,
) {
    LaunchedEffect(recordingId) {
        viewModel.bindRecording(recordingId)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    val rec = state.recording
    var selectedLang by remember(rec?.languageCode) { mutableStateOf(rec?.languageCode ?: "en") }
    var searchText by remember { mutableStateOf("") }
    var editingSegment by remember { mutableStateOf<TranscriptSegment?>(null) }
    var editDraft by remember { mutableStateOf("") }
    var showUnsavedExitDialog by remember { mutableStateOf(false) }

    val hasUnsavedTranscriptWork = state.isTranscribing || (state.segments.isNotEmpty() && !state.hasInsertedIntoNote)
    val requestExit: () -> Unit = {
        if (hasUnsavedTranscriptWork) showUnsavedExitDialog = true else onBack()
    }

    BackHandler(enabled = hasUnsavedTranscriptWork) {
        showUnsavedExitDialog = true
    }

    val isThisPlaying = state.playback.recordingId == recordingId && state.playback.isPlaying
    val posMs = if (state.playback.recordingId == recordingId) state.playback.positionMs else 0L
    val durMs = maxOf(rec?.durationMs ?: 0L, if (state.playback.recordingId == recordingId) state.playback.durationMs else 0L).coerceAtLeast(1L)

    val filteredSegments = remember(state.segments, searchText) {
        if (searchText.isBlank()) state.segments
        else state.segments.filter { it.text.contains(searchText, ignoreCase = true) }
    }

    val activeIndex = remember(filteredSegments, posMs) {
        filteredSegments.indexOfFirst { posMs in it.startMs..it.endMs }
    }

    // Automatically scroll to the currently spoken paragraph during playback
    LaunchedEffect(activeIndex, isThisPlaying) {
        if (isThisPlaying && activeIndex >= 0) {
            listState.animateScrollToItem(activeIndex)
        }
    }

    LaunchedEffect(statusMsg) {
        statusMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Transcript Sync Player", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (rec?.isOfflineTranscription != false) "Offline Whisper.cpp Engine" else "Online Recognition",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = requestExit) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        val full = state.segments.joinToString("\n") { it.text }
                        clipboard.setText(AnnotatedString(full))
                    }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy transcript")
                    }
                    IconButton(onClick = {
                        val full = state.segments.joinToString("\n") { it.text }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, full)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share transcript"))
                    }) {
                        Icon(Icons.Outlined.Share, contentDescription = "Share transcript")
                    }
                    IconButton(onClick = { viewModel.saveTranscriptIntoNote() }) {
                        Icon(Icons.Outlined.NoteAdd, contentDescription = "Insert transcript into note")
                    }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 6.dp) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Slider(
                        value = posMs.toFloat().coerceIn(0f, durMs.toFloat()),
                        onValueChange = { viewModel.seekTo(it.toLong()) },
                        valueRange = 0f..durMs.toFloat(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("${Formatters.formatDurationMs(posMs)} / ${Formatters.formatDurationMs(durMs)}", style = MaterialTheme.typography.labelMedium)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { spd ->
                                TextButton(onClick = { viewModel.setSpeed(spd) }) {
                                    Text("${spd}x", fontWeight = if (state.playback.speed == spd) FontWeight.Bold else FontWeight.Normal)
                                }
                            }
                            FloatingActionButton(
                                onClick = viewModel::togglePlayOrLoad,
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(if (isThisPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, contentDescription = "Play or pause")
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (state.isTranscribing) {
                val prog = state.transcriptionProgress
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = prog?.stageLabel ?: "Transcribing audio offline…",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "${((prog?.fraction ?: 0f) * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (prog != null && prog.fraction > 0f) {
                            LinearProgressIndicator(
                                progress = { prog.fraction.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }

            // Language & Regenerate & Insert Note controls
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(onClick = { viewModel.transcribe(selectedLang) }, enabled = !state.isTranscribing) {
                    Icon(Icons.Outlined.Refresh, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.segments.isEmpty()) "Transcribe Offline" else "Regenerate")
                }
                if (state.segments.isNotEmpty()) {
                    FilledTonalButton(
                        onClick = {
                            viewModel.saveTranscriptIntoNote(onSaved = onOpenNote)
                        },
                    ) {
                        Icon(Icons.Outlined.NoteAdd, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Insert into Note")
                    }
                }
                AssistChip(
                    onClick = onOpenLanguageManager,
                    leadingIcon = { Icon(Icons.Outlined.Language, null, Modifier.size(16.dp)) },
                    label = { Text("Models") },
                )
                state.languages.forEach { lang ->
                    FilterChip(
                        selected = selectedLang == lang.code,
                        onClick = { selectedLang = lang.code },
                        label = {
                            val badge = if (lang.status == ModelDownloadStatus.DOWNLOADED) "✓" else "↓"
                            Text("${lang.displayName} $badge")
                        },
                    )
                }
            }

            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                placeholder = { Text("Search inside transcript…") },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )

            if (state.bookmarks.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.bookmarks.forEach { bm ->
                        AssistChip(
                            onClick = { viewModel.seekTo(bm.timestampMs) },
                            leadingIcon = { Icon(Icons.Outlined.Bookmark, null, Modifier.size(16.dp)) },
                            label = { Text("${Formatters.formatDurationMs(bm.timestampMs)} · ${bm.title}") },
                        )
                    }
                }
            }

            if (filteredSegments.isEmpty()) {
                NotelyEmptyState(
                    icon = Icons.Outlined.CloudOff,
                    title = "No transcript segments yet",
                    subtitle = "Download an offline Whisper language model in Language Manager and tap Transcribe Offline to generate timestamp-synchronized text.",
                    actionLabel = "Manage Speech Models",
                    onAction = onOpenLanguageManager,
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(filteredSegments, key = { _, seg -> seg.id }) { idx, seg ->
                        val isActive = idx == activeIndex
                        val linkedBookmarks = state.bookmarks.filter { it.timestampMs in seg.startMs..seg.endMs }

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            ),
                            border = if (isActive) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier.fillMaxWidth().clickable { viewModel.seekTo(seg.startMs) },
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${Formatters.formatDurationMs(seg.startMs)} → ${Formatters.formatDurationMs(seg.endMs)}" +
                                            if (seg.isEdited) " (edited)" else "",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    IconButton(
                                        onClick = {
                                            editingSegment = seg
                                            editDraft = seg.text
                                        },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit transcript segment", modifier = Modifier.size(16.dp))
                                    }
                                }
                                Text(
                                    text = seg.text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                                )
                                linkedBookmarks.forEach { bm ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(8.dp))
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                    ) {
                                        Icon(Icons.Outlined.Bookmark, null, Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(bm.title, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (editingSegment != null) {
        AlertDialog(
            onDismissRequest = { editingSegment = null },
            title = { Text("Edit Transcript Segment") },
            text = {
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = { editDraft = it },
                    label = { Text("Transcript text (timestamps preserved)") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    editingSegment?.let { viewModel.updateSegmentText(it.id, editDraft) }
                    editingSegment = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingSegment = null }) { Text("Cancel") } },
        )
    }

    if (showUnsavedExitDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedExitDialog = false },
            title = { Text(if (state.isTranscribing) "Transcription Still Running" else "Note Not Saved Yet") },
            text = {
                Text(
                    if (state.isTranscribing) {
                        "Speech transcription is still in progress. Are you sure you want to leave before saving the transcript into your note?"
                    } else {
                        "Your generated transcript has not been inserted into the note yet. Save it into the note before leaving?"
                    },
                )
            },
            confirmButton = {
                if (state.segments.isNotEmpty() && !state.isTranscribing) {
                    TextButton(onClick = {
                        showUnsavedExitDialog = false
                        viewModel.saveTranscriptIntoNote { onBack() }
                    }) { Text("Save & Leave") }
                } else {
                    TextButton(onClick = {
                        showUnsavedExitDialog = false
                        onBack()
                    }) { Text("Leave Anyway") }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.segments.isNotEmpty() && !state.isTranscribing) {
                        TextButton(onClick = {
                            showUnsavedExitDialog = false
                            onBack()
                        }) { Text("Leave") }
                    }
                    TextButton(onClick = { showUnsavedExitDialog = false }) { Text("Stay") }
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeechLanguageManagerScreen(
    viewModel: TranscriptionViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showCustomDialog by remember { mutableStateOf(false) }
    var customCode by remember { mutableStateOf("") }
    var customName by remember { mutableStateOf("") }
    var customUrl by remember { mutableStateOf("") }
    var customSha by remember { mutableStateOf("") }

    LaunchedEffect(statusMsg) {
        statusMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Speech Language Manager") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showCustomDialog = true }) {
                Icon(Icons.Outlined.Add, contentDescription = "Add extensible language")
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Offline Whisper.cpp Engine + Checksum Verification", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "System On-Device Recognizer: ${if (state.systemOnDeviceAvailable) "Available" else "Not installed on this device"}\n" +
                                "Audio is NEVER uploaded to external servers. Downloaded GGML models are SHA-256 verified before activation.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            itemsIndexed(state.languages, key = { _, m -> m.code }) { _, model ->
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("${model.displayName} (${model.nativeName})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    if (model.isDefault) {
                                        Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                                            Text("Default", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                    }
                                }
                                Text(
                                    "${model.modelTierName} · ${Formatters.formatBytes(model.sizeBytes)} · Offline",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Outlined.VerifiedUser, null, Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text("SHA-256: ${model.sha256Checksum.take(16)}…", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            IconButton(onClick = { viewModel.setDefaultLanguage(model.code) }) {
                                Icon(
                                    Icons.Outlined.Star,
                                    contentDescription = "Set default language",
                                    tint = if (model.isDefault) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (model.status == ModelDownloadStatus.DOWNLOADING || model.status == ModelDownloadStatus.PAUSED || model.status == ModelDownloadStatus.VERIFYING) {
                            LinearProgressIndicator(
                                progress = { model.progressFraction },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = when (model.status) {
                                    ModelDownloadStatus.VERIFYING -> "Verifying SHA-256 checksum…"
                                    ModelDownloadStatus.PAUSED -> "Paused (${(model.progressFraction * 100).toInt()}%)"
                                    else -> "Downloading ${(model.progressFraction * 100).toInt()}% (${Formatters.formatBytes(model.downloadedBytes)})"
                                },
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }

                        model.errorMessage?.let { err ->
                            Text(err, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            when (model.status) {
                                ModelDownloadStatus.NOT_DOWNLOADED, ModelDownloadStatus.FAILED -> {
                                    Button(onClick = { viewModel.downloadLanguage(model.code) }) {
                                        Icon(Icons.Outlined.Download, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Download Model")
                                    }
                                }
                                ModelDownloadStatus.DOWNLOADING -> {
                                    FilledTonalButton(onClick = { viewModel.pauseDownload(model.code) }) {
                                        Icon(Icons.Outlined.Pause, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Pause")
                                    }
                                    OutlinedButton(onClick = { viewModel.cancelDownload(model.code) }) {
                                        Icon(Icons.Outlined.Close, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Cancel")
                                    }
                                }
                                ModelDownloadStatus.PAUSED -> {
                                    Button(onClick = { viewModel.downloadLanguage(model.code) }) {
                                        Icon(Icons.Outlined.PlayArrow, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Resume")
                                    }
                                    OutlinedButton(onClick = { viewModel.cancelDownload(model.code) }) {
                                        Text("Cancel")
                                    }
                                }
                                ModelDownloadStatus.VERIFYING -> {
                                    Text("Verifying integrity…", style = MaterialTheme.typography.labelMedium)
                                }
                                ModelDownloadStatus.DOWNLOADED -> {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Outlined.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        Text("Ready Offline", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(8.dp))
                                        OutlinedButton(onClick = { viewModel.deleteModel(model.code) }) {
                                            Icon(Icons.Outlined.DeleteOutline, null, Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Delete")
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

    if (showCustomDialog) {
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            title = { Text("Add Custom Whisper Model") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = customCode, onValueChange = { customCode = it }, label = { Text("ISO Code (e.g. ko, ar, pt)") }, singleLine = true)
                    OutlinedTextField(value = customName, onValueChange = { customName = it }, label = { Text("Language Name") }, singleLine = true)
                    OutlinedTextField(value = customUrl, onValueChange = { customUrl = it }, label = { Text("GGML Model URL") }, singleLine = true)
                    OutlinedTextField(value = customSha, onValueChange = { customSha = it }, label = { Text("SHA-256 Checksum (optional)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (customCode.isNotBlank() && customName.isNotBlank() && customUrl.isNotBlank()) {
                        viewModel.addCustomLanguage(
                            code = customCode,
                            displayName = customName,
                            nativeName = customName,
                            modelFileName = "ggml-custom-${customCode.lowercase().trim()}.bin",
                            downloadUrl = customUrl,
                            sha256 = customSha,
                            sizeBytes = 147_951_465L,
                        )
                        customCode = ""; customName = ""; customUrl = ""; customSha = ""
                        showCustomDialog = false
                    }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showCustomDialog = false }) { Text("Cancel") } },
        )
    }
}
