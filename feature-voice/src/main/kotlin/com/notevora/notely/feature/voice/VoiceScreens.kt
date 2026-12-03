package com.notevora.notely.feature.voice

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notevora.notely.core.common.ExternalPickerLockGuard
import com.notevora.notely.core.common.Formatters
import com.notevora.notely.domain.model.RecordingStatus
import com.notevora.notely.domain.model.TranscriptionStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceRecordingScreen(
    noteId: String?,
    viewModel: VoiceViewModel,
    onBack: () -> Unit,
    onOpenAudioPlayer: (String) -> Unit,
    onOpenTranscription: (String) -> Unit,
) {
    LaunchedEffect(noteId) {
        viewModel.bindNote(noteId)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var selectedLang by remember(state.appSettings.defaultSpeechLanguageCode) {
        mutableStateOf(state.appSettings.defaultSpeechLanguageCode)
    }
    var permissionDeniedMsg by remember { mutableStateOf(false) }
    var renameId by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }
    var showUnsavedLeaveDialog by remember { mutableStateOf(false) }

    val isRecordingActive = state.activeRecording.status == RecordingStatus.RECORDING ||
        state.activeRecording.status == RecordingStatus.PAUSED
    val isTranscribingActive = state.transcriptionProgress.isNotEmpty() ||
        state.noteRecordings.any { it.transcriptionStatus == TranscriptionStatus.PROCESSING }
    val shouldWarnOnLeave = isRecordingActive || isTranscribingActive

    BackHandler(enabled = shouldWarnOnLeave) {
        showUnsavedLeaveDialog = true
    }

    val attemptBack: () -> Unit = {
        if (shouldWarnOnLeave) showUnsavedLeaveDialog = true else onBack()
    }

    LaunchedEffect(statusMsg) {
        statusMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        val micGranted = granted[Manifest.permission.RECORD_AUDIO] == true
        if (micGranted) {
            permissionDeniedMsg = false
            viewModel.startRecording()
        } else {
            permissionDeniedMsg = true
        }
    }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            viewModel.attachExternalAudio(uri.toString())
        }
    }

    fun requestAndStart() {
        val perms = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        val micOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (micOk) {
            permissionDeniedMsg = false
            viewModel.startRecording()
        } else {
            permLauncher.launch(perms.toTypedArray())
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Voice Recording") },
                navigationIcon = {
                    IconButton(onClick = attemptBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        ExternalPickerLockGuard.markLaunchingPicker()
                        audioPicker.launch(arrayOf("audio/*"))
                    }) {
                        Icon(Icons.Outlined.AttachFile, contentDescription = "Attach audio file")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (state.activeRecording.hasRecoverableInterruptedRecording) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Interrupted Recording Detected", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("A previous recording session was interrupted before encrypting. Recover or discard it?")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = viewModel::recoverInterruptedRecording) { Text("Recover & Encrypt") }
                                OutlinedButton(onClick = viewModel::discardInterruptedRecording) { Text("Discard") }
                            }
                        }
                    }
                }
            }

            if (permissionDeniedMsg) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Text(
                            text = "Microphone permission is required to record voice notes. Grant permission in Android Settings or attach an existing audio file.",
                            modifier = Modifier.padding(12.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            item {
                Card(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = state.activeRecording.status.name,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = Formatters.formatDurationMs(state.activeRecording.elapsedMs),
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.Bold,
                        )

                        WaveformVisualizer(
                            amplitudes = state.activeRecording.amplitudes,
                            modifier = Modifier.fillMaxWidth().height(90.dp),
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            when (state.activeRecording.status) {
                                RecordingStatus.IDLE, RecordingStatus.INTERRUPTED -> {
                                    FloatingActionButton(
                                        onClick = ::requestAndStart,
                                        shape = CircleShape,
                                    ) {
                                        Icon(Icons.Outlined.Mic, contentDescription = "Start recording")
                                    }
                                }
                                RecordingStatus.RECORDING -> {
                                    FilledTonalButton(onClick = viewModel::pauseRecording) {
                                        Icon(Icons.Outlined.Pause, null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Pause")
                                    }
                                    Button(onClick = { viewModel.stopRecording(selectedLang) }) {
                                        Icon(Icons.Outlined.Stop, null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Stop & Encrypt")
                                    }
                                }
                                RecordingStatus.PAUSED -> {
                                    FilledTonalButton(onClick = viewModel::resumeRecording) {
                                        Icon(Icons.Outlined.PlayArrow, null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Resume")
                                    }
                                    Button(onClick = { viewModel.stopRecording(selectedLang) }) {
                                        Icon(Icons.Outlined.Stop, null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Stop & Encrypt")
                                    }
                                }
                            }
                        }

                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Transcription Language", style = MaterialTheme.typography.labelMedium)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                state.languages.forEach { lang ->
                                    FilterChip(
                                        selected = selectedLang == lang.code,
                                        onClick = { selectedLang = lang.code },
                                        label = { Text(lang.displayName) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.transcriptionProgress.isNotEmpty()) {
                item {
                    val activeProg = state.transcriptionProgress.values.first()
                    val pct = (activeProg.fraction * 100).toInt().coerceIn(0, 100)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(activeProg.stageLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("$pct%", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            LinearProgressIndicator(
                                progress = { activeProg.fraction.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            item {
                Text("Encrypted Recordings (${state.noteRecordings.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }

            items(state.noteRecordings, key = { it.id }) { rec ->
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${Formatters.formatDurationMs(rec.durationMs)} · ${Formatters.formatBytes(rec.fileSizeBytes)} · ${rec.transcriptionStatus.name}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { renameId = rec.id; renameText = rec.title }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Rename recording")
                            }
                            IconButton(onClick = { viewModel.deleteRecording(rec.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete recording")
                            }
                        }
                        val recProg = state.transcriptionProgress[rec.id]
                        if (recProg != null || rec.transcriptionStatus == TranscriptionStatus.PROCESSING) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        text = recProg?.stageLabel ?: "Processing transcription…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = "${((recProg?.fraction ?: 0f) * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                if (recProg != null && recProg.fraction > 0f) {
                                    LinearProgressIndicator(
                                        progress = { recProg.fraction.coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = { onOpenAudioPlayer(rec.id) }) {
                                Icon(Icons.Outlined.PlayArrow, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Player")
                            }
                            OutlinedButton(onClick = { onOpenTranscription(rec.id) }) {
                                Icon(Icons.Outlined.Subtitles, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Transcribe & Sync")
                            }
                        }
                    }
                }
            }
        }
    }

    if (renameId != null) {
        AlertDialog(
            onDismissRequest = { renameId = null },
            title = { Text("Rename Recording") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Title") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    renameId?.let { viewModel.renameRecording(it, renameText) }
                    renameId = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameId = null }) { Text("Cancel") } },
        )
    }

    if (showUnsavedLeaveDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedLeaveDialog = false },
            title = { Text("Your Note Is Not Saved") },
            text = {
                Text(
                    if (isRecordingActive) {
                        "Recording is still active. Save & encrypt your recording before leaving, or leave anyway?"
                    } else {
                        "Speech-to-text transcription is still running. Your transcript has not finished saving into the note. Are you sure you want to leave?"
                    },
                )
            },
            confirmButton = {
                if (isRecordingActive) {
                    TextButton(onClick = {
                        showUnsavedLeaveDialog = false
                        viewModel.stopRecording(selectedLang)
                    }) { Text("Stop & Save") }
                } else {
                    TextButton(onClick = {
                        showUnsavedLeaveDialog = false
                        onBack()
                    }) { Text("Leave") }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isRecordingActive) {
                        TextButton(onClick = {
                            showUnsavedLeaveDialog = false
                            viewModel.stopRecording(selectedLang)
                            onBack()
                        }) { Text("Leave") }
                    }
                    TextButton(onClick = { showUnsavedLeaveDialog = false }) { Text("Stay") }
                }
            },
        )
    }
}

@Composable
fun WaveformVisualizer(
    amplitudes: List<Float>,
    modifier: Modifier = Modifier,
) {
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier = modifier) {
        val count = 48
        val step = size.width / count
        val barWidth = (step * 0.6f).coerceAtLeast(3f)
        val centerY = size.height / 2f
        val samples = if (amplitudes.isEmpty()) List(count) { 0.08f } else {
            val padded = List((count - amplitudes.size).coerceAtLeast(0)) { 0.08f } + amplitudes.takeLast(count)
            padded
        }
        for (i in 0 until count) {
            val amp = samples[i].coerceIn(0.06f, 1f)
            val barH = amp * size.height * 0.9f
            drawRoundRect(
                color = if (amplitudes.isEmpty()) trackColor else barColor,
                topLeft = Offset(i * step, centerY - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(4f, 4f),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioPlayerScreen(
    recordingId: String,
    viewModel: VoiceViewModel,
    onBack: () -> Unit,
    onOpenSyncedTranscript: (String) -> Unit,
) {
    LaunchedEffect(recordingId) {
        viewModel.bindRecording(recordingId)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val rec = state.currentRecording
    val isThisPlaying = state.playback.recordingId == recordingId && state.playback.isPlaying
    val posMs = if (state.playback.recordingId == recordingId) state.playback.positionMs else 0L
    val durMs = maxOf(rec?.durationMs ?: 0L, if (state.playback.recordingId == recordingId) state.playback.durationMs else 0L).coerceAtLeast(1L)

    var showBookmarkDialog by remember { mutableStateOf(false) }
    var bmTitle by remember { mutableStateOf("") }
    var bmDesc by remember { mutableStateOf("") }

    val exportAudioLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/wav")) { uri ->
        if (uri != null) viewModel.exportDecryptedAudio(uri.toString())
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
                title = { Text(rec?.title ?: "Audio Player") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showBookmarkDialog = true }) {
                        Icon(Icons.Outlined.BookmarkAdd, contentDescription = "Add bookmark")
                    }
                    IconButton(onClick = {
                        ExternalPickerLockGuard.markLaunchingPicker()
                        exportAudioLauncher.launch("${rec?.title ?: "recording"}.wav")
                    }) {
                        Icon(Icons.Outlined.Download, contentDescription = "Export audio")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Card(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Outlined.GraphicEq, contentDescription = null, modifier = Modifier.size(44.dp), tint = MaterialTheme.colorScheme.primary)
                        if (rec != null) {
                            WaveformVisualizer(
                                amplitudes = rec.waveformAmplitudes,
                                modifier = Modifier.fillMaxWidth().height(72.dp),
                            )
                            Text(
                                "${Formatters.formatBytes(rec.fileSizeBytes)} · Encrypted AES-256-GCM stream",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Slider(
                            value = posMs.toFloat().coerceIn(0f, durMs.toFloat()),
                            onValueChange = { viewModel.seekTo(it.toLong()) },
                            valueRange = 0f..durMs.toFloat(),
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(Formatters.formatDurationMs(posMs), style = MaterialTheme.typography.labelMedium)
                            Text(Formatters.formatDurationMs(durMs), style = MaterialTheme.typography.labelMedium)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { viewModel.skipBy(-10_000L) }) {
                                Icon(Icons.Outlined.Replay10, contentDescription = "Rewind 10 seconds")
                            }
                            FloatingActionButton(
                                onClick = {
                                    if (state.playback.recordingId == recordingId) viewModel.togglePlayPause()
                                    else viewModel.playCurrentRecording()
                                },
                                shape = CircleShape,
                            ) {
                                Icon(
                                    if (isThisPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                    contentDescription = if (isThisPlaying) "Pause" else "Play",
                                )
                            }
                            IconButton(onClick = { viewModel.skipBy(10_000L) }) {
                                Icon(Icons.Outlined.Forward10, contentDescription = "Forward 10 seconds")
                            }
                        }

                        // Playback speeds
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                                FilterChip(
                                    selected = state.playback.speed == spd,
                                    onClick = { viewModel.setSpeed(spd) },
                                    label = { Text("${spd}x") },
                                )
                            }
                        }

                        FilledTonalButton(
                            onClick = { onOpenSyncedTranscript(recordingId) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Outlined.Subtitles, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Open Synchronized Transcript Player")
                        }
                    }
                }
            }

            item {
                Text("Voice Bookmarks (${state.bookmarks.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }

            items(state.bookmarks, key = { it.id }) { bm ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().clickable {
                        if (state.playback.recordingId != recordingId) viewModel.playCurrentRecording()
                        viewModel.seekTo(bm.timestampMs)
                    },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                            Text(
                                Formatters.formatDurationMs(bm.timestampMs),
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bm.title, style = MaterialTheme.typography.titleSmall)
                            if (bm.description.isNotBlank()) {
                                Text(bm.description, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        IconButton(onClick = { viewModel.deleteBookmark(bm.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete bookmark")
                        }
                    }
                }
            }
        }
    }

    if (showBookmarkDialog) {
        AlertDialog(
            onDismissRequest = { showBookmarkDialog = false },
            title = { Text("Add Voice Bookmark") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Timestamp: ${Formatters.formatDurationMs(posMs)}", style = MaterialTheme.typography.labelMedium)
                    OutlinedTextField(value = bmTitle, onValueChange = { bmTitle = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = bmDesc, onValueChange = { bmDesc = it }, label = { Text("Description (optional)") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.addBookmark(bmTitle, bmDesc)
                    bmTitle = ""
                    bmDesc = ""
                    showBookmarkDialog = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showBookmarkDialog = false }) { Text("Cancel") } },
        )
    }
}
