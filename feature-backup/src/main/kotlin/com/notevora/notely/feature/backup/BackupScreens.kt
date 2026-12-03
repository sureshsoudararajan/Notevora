package com.notevora.notely.feature.backup

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notevora.notely.core.common.ExternalPickerLockGuard
import com.notevora.notely.core.common.Formatters
import com.notevora.notely.core.ui.components.RecoverySecretSaveDialog
import com.notevora.notely.domain.model.DuplicateResolution
import com.notevora.notely.domain.model.ExportFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupRestoreScreen(
    viewModel: BackupViewModel,
    onBack: () -> Unit,
    onOpenRecoveryManager: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var backupPassword by rememberSaveable { mutableStateOf("") }
    var verifyOnlyMode by rememberSaveable { mutableStateOf(false) }
    var restorePassword by rememberSaveable { mutableStateOf("") }
    var pendingSourceUri by rememberSaveable { mutableStateOf<String?>(null) }
    var showPasswordPromptForImport by rememberSaveable { mutableStateOf(false) }
    var duplicateResolution by rememberSaveable { mutableStateOf(DuplicateResolution.SKIP) }

    val createBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri: Uri? ->
        if (uri != null) {
            viewModel.exportPreparedEncryptedBackup(uri.toString(), backupPassword)
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            pendingSourceUri = uri.toString()
            showPasswordPromptForImport = true
        }
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Backup & Restore") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (state.isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(18.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Lock, null)
                        Text("Cross-Device Portable Encrypted Backups", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Backups use an independent Argon2id backup password + AES-256-GCM authenticated encryption + SHA-256 verification. They never depend on this device's Keystore and restore cleanly on any compatible Android device.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    state.securityStatus.lastBackupAtMs?.let { ts ->
                        Text("Last backup: ${Formatters.formatDateTime(ts)}", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Create Full Encrypted Backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = backupPassword,
                        onValueChange = { backupPassword = it },
                        label = { Text("Backup Password (min 6 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            viewModel.prepareEncryptedBackupExport(backupPassword)
                            val name = "notevora_backup_${Formatters.formatDayKey(System.currentTimeMillis())}.notelybackup"
                            ExternalPickerLockGuard.markLaunchingPicker()
                            createBackupLauncher.launch(name)
                        },
                        enabled = backupPassword.length >= 6 && !state.isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.Backup, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Export Encrypted .notelybackup")
                    }
                }
            }

            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Restore or Verify Backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(
                            onClick = {
                                verifyOnlyMode = false
                                ExternalPickerLockGuard.markLaunchingPicker()
                                openBackupLauncher.launch(arrayOf("*/*"))
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.FileOpen, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import Backup")
                        }
                        OutlinedButton(
                            onClick = {
                                verifyOnlyMode = true
                                ExternalPickerLockGuard.markLaunchingPicker()
                                openBackupLauncher.launch(arrayOf("*/*"))
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.VerifiedUser, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Verify File")
                        }
                    }
                }
            }

            state.backupPreview?.let { preview ->
                Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Backup Preview (v${preview.manifest.formatVersion})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${preview.manifest.noteCount} notes · ${preview.manifest.folderCount} folders · " +
                                "${preview.manifest.recordingCount} recordings · ${preview.manifest.drawingCount} drawings · " +
                                "${preview.manifest.attachmentCount} attachments",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text("Duplicate Handling:", style = MaterialTheme.typography.labelLarge)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DuplicateResolution.entries.forEach { res ->
                                FilterChip(
                                    selected = duplicateResolution == res,
                                    onClick = { duplicateResolution = res },
                                    label = { Text(res.name) },
                                )
                            }
                        }
                        Text("Select Notes to Restore (${state.selectedRestoreNoteIds.size}/${preview.noteTitlesById.size}):", style = MaterialTheme.typography.labelLarge)
                        preview.noteTitlesById.entries.take(25).forEach { (id, title) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = id in state.selectedRestoreNoteIds,
                                    onCheckedChange = { viewModel.toggleRestoreNoteSelection(id) },
                                )
                                Text(title, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = viewModel::cancelRestorePreview, modifier = Modifier.weight(1f)) {
                                Text("Cancel")
                            }
                            Button(
                                onClick = { viewModel.executeImport(restorePassword, duplicateResolution) },
                                enabled = state.selectedRestoreNoteIds.isNotEmpty() && !state.isBusy,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Restore Selected")
                            }
                        }
                    }
                }
            }

            OutlinedButton(onClick = onOpenRecoveryManager, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Key, null)
                Spacer(Modifier.width(8.dp))
                Text("Open Recovery Key Manager")
            }
        }
    }

    if (showPasswordPromptForImport) {
        AlertDialog(
            onDismissRequest = { showPasswordPromptForImport = false },
            title = { Text(if (verifyOnlyMode) "Verify Backup Integrity" else "Unlock & Preview Backup") },
            text = {
                OutlinedTextField(
                    value = restorePassword,
                    onValueChange = { restorePassword = it },
                    label = { Text("Backup password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val uri = pendingSourceUri
                    showPasswordPromptForImport = false
                    if (uri != null) {
                        if (verifyOnlyMode) viewModel.verifyBackupOnly(uri, restorePassword)
                        else viewModel.inspectBackup(uri, restorePassword)
                    }
                }) { Text(if (verifyOnlyMode) "Verify" else "Inspect") }
            },
            dismissButton = { TextButton(onClick = { showPasswordPromptForImport = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportExportScreen(
    preselectedNoteIds: Set<String>,
    viewModel: BackupViewModel,
    onBack: () -> Unit,
    onOpenBackupRestore: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedIds by remember(preselectedNoteIds, state.notes) {
        mutableStateOf(
            if (preselectedNoteIds.isNotEmpty()) preselectedNoteIds
            else state.notes.map { it.id }.toSet(),
        )
    }
    var selectedFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedFormat by rememberSaveable { mutableStateOf(ExportFormat.MARKDOWN) }
    var backupPassword by rememberSaveable { mutableStateOf("") }

    val createDocLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        if (uri != null) {
            if (selectedFormat == ExportFormat.ENCRYPTED_BACKUP) {
                viewModel.exportPreparedEncryptedBackup(uri.toString(), backupPassword)
            } else {
                viewModel.exportPlainDocument(selectedIds, selectedFormat, uri.toString())
            }
        }
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Import & Export") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (selectedFormat == ExportFormat.ENCRYPTED_BACKUP) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
                    },
                ),
                shape = RoundedCornerShape(16.dp),
            ) {
                Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(
                        if (selectedFormat == ExportFormat.ENCRYPTED_BACKUP) Icons.Outlined.Lock else Icons.Outlined.WarningAmber,
                        contentDescription = null,
                    )
                    Text(
                        text = if (selectedFormat == ExportFormat.ENCRYPTED_BACKUP) {
                            "Encrypted Backup (.notelybackup) protects notes, audio, transcripts, drawings, and attachments with Argon2id + AES-256-GCM."
                        } else {
                            "Plaintext Export (${selectedFormat.name}) creates an unencrypted readable document outside your private vault. Store exported plaintext files carefully."
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            Text("Export Format", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExportFormat.entries.forEach { fmt ->
                    FilterChip(
                        selected = selectedFormat == fmt,
                        onClick = { selectedFormat = fmt },
                        label = { Text(fmt.name.replace('_', ' ')) },
                    )
                }
            }

            if (selectedFormat == ExportFormat.ENCRYPTED_BACKUP) {
                OutlinedTextField(
                    value = backupPassword,
                    onValueChange = { backupPassword = it },
                    label = { Text("Backup Encryption Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (state.folders.isNotEmpty()) {
                Text("Filter by Folder (optional)", style = MaterialTheme.typography.titleSmall)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedFolderId == null,
                        onClick = {
                            selectedFolderId = null
                            selectedIds = state.notes.map { it.id }.toSet()
                        },
                        label = { Text("All Folders") },
                    )
                    state.folders.forEach { f ->
                        FilterChip(
                            selected = selectedFolderId == f.id,
                            onClick = {
                                selectedFolderId = f.id
                                selectedIds = state.notes.filter { it.folderId == f.id }.map { it.id }.toSet()
                            },
                            label = { Text("${f.name} (${f.noteCount})") },
                        )
                    }
                }
            }

            Text("Selected Notes (${selectedIds.size}/${state.notes.size})", style = MaterialTheme.typography.titleSmall)
            state.notes.take(20).forEach { note ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = note.id in selectedIds,
                        onCheckedChange = { checked ->
                            selectedIds = if (checked) selectedIds + note.id else selectedIds - note.id
                        },
                    )
                    Text(note.title.ifBlank { "Untitled Note" }, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Button(
                onClick = {
                    val ext = when (selectedFormat) {
                        ExportFormat.ENCRYPTED_BACKUP -> "notelybackup"
                        ExportFormat.MARKDOWN -> "md"
                        ExportFormat.PLAIN_TEXT -> "txt"
                        ExportFormat.PDF -> "pdf"
                        ExportFormat.ORIGINAL_AUDIO -> "wav"
                        ExportFormat.PNG_DRAWING -> "png"
                    }
                    if (selectedFormat == ExportFormat.ENCRYPTED_BACKUP) {
                        viewModel.prepareEncryptedBackupExport(backupPassword, selectedIds, selectedFolderId)
                    }
                    ExternalPickerLockGuard.markLaunchingPicker()
                    createDocLauncher.launch("notevora_export.$ext")
                },
                enabled = selectedIds.isNotEmpty() && (selectedFormat != ExportFormat.ENCRYPTED_BACKUP || backupPassword.length >= 6),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Export ${selectedIds.size} Note(s) as ${selectedFormat.name}")
            }

            OutlinedButton(onClick = onOpenBackupRestore, modifier = Modifier.fillMaxWidth()) {
                Text("Import Encrypted Backup Archive")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecoveryKeyManagerScreen(
    viewModel: BackupViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }

    var exportProtectionPass by remember { mutableStateOf("") }
    var recoverSecretInput by remember { mutableStateOf("") }
    var recoverNewPin by remember { mutableStateOf("") }

    val exportRecoveryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null && exportProtectionPass.length >= 6) {
            viewModel.exportRecoveryFile(uri.toString(), exportProtectionPass)
        }
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Recovery Key Manager") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            if (state.securityStatus.isRecoveryKeyConfigured) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                            null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            if (state.securityStatus.isRecoveryKeyConfigured) "Recovery Secret Configured" else "Recovery Secret Not Configured",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        "Losing both your app password and recovery secret makes encrypted data permanently unrecoverable. Notevora has NO master password or cloud recovery.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(onClick = viewModel::generateNewRecoverySecret, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Key, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Generate New 256-bit Recovery Secret")
                    }
                }
            }

            state.generatedRecoverySecret?.let { secret ->
                RecoverySecretSaveDialog(
                    secret = secret,
                    title = "Save Your New Recovery Secret",
                    description = "A new 256-bit recovery secret was generated. Save it as a .txt file or copy it safely offline before dismissing.",
                    onConfirmedSaved = viewModel::confirmRecoverySaved,
                )
            }

            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Export Encrypted Recovery File (.notelyrecovery)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Protects your recovery-wrapped vault key using Argon2id + AES-256-GCM and a separate protection password. Never exports raw Android Keystore keys.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = exportProtectionPass,
                        onValueChange = { exportProtectionPass = it },
                        label = { Text("Protection Password (min 6 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            ExternalPickerLockGuard.markLaunchingPicker()
                            exportRecoveryLauncher.launch("notevora.notelyrecovery")
                        },
                        enabled = exportProtectionPass.length >= 6,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Export .notelyrecovery File")
                    }
                }
            }

            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Recover Forgotten PIN / Password", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = recoverSecretInput,
                        onValueChange = { recoverSecretInput = it },
                        label = { Text("Recovery Secret (XXXX-XXXX-...)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = recoverNewPin,
                        onValueChange = { recoverNewPin = it },
                        label = { Text("New Password / PIN (min 4 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FilledTonalButton(
                        onClick = { viewModel.recoverVaultWithSecret(recoverSecretInput, recoverNewPin, usePassword = recoverNewPin.any { !it.isDigit() }) },
                        enabled = recoverSecretInput.isNotBlank() && recoverNewPin.length >= 4,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Verify Recovery Secret & Reset Credentials")
                    }
                }
            }
        }
    }
}
