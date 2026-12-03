package com.notevora.notely.feature.settings

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notevora.notely.core.common.Formatters
import com.notevora.notely.core.ui.ProjectMetadata
import com.notevora.notely.core.ui.components.InteractiveColorPicker
import com.notevora.notely.core.ui.components.NotelyDivider
import com.notevora.notely.core.ui.components.SupportDeveloperCard
import com.notevora.notely.core.ui.theme.NotevoraTheme
import com.notevora.notely.domain.model.ModelDownloadStatus
import com.notevora.notely.domain.model.NoteSortOrder
import com.notevora.notely.domain.model.ThemeColorPreset
import com.notevora.notely.domain.model.ThemeConfig
import com.notevora.notely.domain.model.ThemeMode
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeneralSettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenAppLock: () -> Unit,
    onOpenRecovery: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenImportExport: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenLanguageManager: () -> Unit,
    onOpenFolders: () -> Unit,
    onOpenTags: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenAttachments: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showResetDialog by remember { mutableStateOf(false) }
    var showDiagnosticsDialog by remember { mutableStateOf(false) }

    val pkgInfo = remember(context) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0L),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
        }.getOrNull()
    }
    val appVersionName = pkgInfo?.versionName ?: "1.0.0"
    val appVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        pkgInfo?.longVersionCode ?: 1L
    } else {
        @Suppress("DEPRECATION")
        pkgInfo?.versionCode?.toLong() ?: 1L
    }

    LaunchedEffect(Unit) {
        viewModel.refreshStorage()
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // 1. Appearance & Theme Navigation Card (Yaazh style)
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenTheme),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Appearance & Theme", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${state.themeConfig.themeMode.displayLabel()} • ${state.themeConfig.colorPreset.displayName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                    }
                }
            }

            // 2. Security, Encryption & Backup Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp),
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Security, Encryption & Backups",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        SettingsGroupedRow(Icons.Outlined.Security, "Security & Encryption", "AES-256-GCM, Argon2id, Keystore & recovery status", onOpenSecurity)
                        NotelyDivider()
                        SettingsGroupedRow(Icons.Outlined.Lock, "App Lock Settings", "PIN, password, biometrics & FLAG_SECURE", onOpenAppLock)
                        NotelyDivider()
                        SettingsGroupedRow(Icons.Outlined.Key, "Recovery Key Manager", "View, confirm & export .notelyrecovery", onOpenRecovery)
                        NotelyDivider()
                        SettingsGroupedRow(Icons.Outlined.Backup, "Backup & Restore", "Portable encrypted .notelybackup archives", onOpenBackup)
                        NotelyDivider()
                        SettingsGroupedRow(Icons.Outlined.UploadFile, "Import & Export", "Markdown, TXT, PDF, Audio, PNG & Backup", onOpenImportExport)
                    }
                }
            }

            // 3. Voice, Speech & Storage Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Voice, Speech & Storage",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        SettingSwitchRow(
                            title = "Auto-Transcribe After Recording",
                            subtitle = "Run offline Whisper transcription automatically when recording stops",
                            checked = state.appSettings.autoTranscribeAfterRecording,
                            onCheckedChange = { v -> viewModel.updateAppSettings { it.copy(autoTranscribeAfterRecording = v) } },
                        )
                        SettingSwitchRow(
                            title = "Prefer Offline Speech Recognition",
                            subtitle = "Keep all voice processing strictly on-device",
                            checked = state.appSettings.preferOfflineTranscription,
                            onCheckedChange = { v -> viewModel.updateAppSettings { it.copy(preferOfflineTranscription = v) } },
                        )
                        SettingSwitchRow(
                            title = "Allow Online Speech Consent",
                            subtitle = "Disabled by default; never upload audio without explicit consent",
                            checked = state.appSettings.allowOnlineSpeechConsent,
                            onCheckedChange = { v -> viewModel.updateAppSettings { it.copy(allowOnlineSpeechConsent = v) } },
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = onOpenLanguageManager,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Outlined.Language, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Models")
                            }
                            OutlinedButton(
                                onClick = onOpenStorage,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Storage, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Storage")
                            }
                        }
                        NotelyDivider()
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Cache Management", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = Formatters.formatBytes(state.storageBreakdown.cacheBytes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = viewModel::clearSafeCache) {
                                Text("Clear Cache")
                            }
                        }
                    }
                }
            }

            // 4. Notes & Organization Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Notes & Organization",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        SettingSwitchRow(
                            title = "Auto-save Notes",
                            subtitle = "Encrypt and persist edits automatically",
                            checked = state.appSettings.autoSaveEnabled,
                            onCheckedChange = { v -> viewModel.updateAppSettings { it.copy(autoSaveEnabled = v) } },
                        )
                        SettingSwitchRow(
                            title = "Show Productivity Hub on Home",
                            subtitle = "Quick daily/weekly notes, calendar, timeline & reminders",
                            checked = state.appSettings.showProductivityOverviewOnHome,
                            onCheckedChange = { v -> viewModel.updateAppSettings { it.copy(showProductivityOverviewOnHome = v) } },
                        )
                        Text("Default Sort Order", style = MaterialTheme.typography.labelMedium)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NoteSortOrder.entries.forEach { order ->
                                FilterChip(
                                    selected = state.appSettings.defaultSortOrder == order,
                                    onClick = { viewModel.updateAppSettings { it.copy(defaultSortOrder = order) } },
                                    label = { Text(order.name.replace('_', ' ')) },
                                )
                            }
                        }
                    }
                    NotelyDivider()
                    SettingsGroupedRow(Icons.Outlined.Folder, "Folders", "Nested folders & note counts", onOpenFolders)
                    NotelyDivider()
                    SettingsGroupedRow(Icons.Outlined.Label, "Tags & Labels", "Manage cross-folder tags", onOpenTags)
                    NotelyDivider()
                    SettingsGroupedRow(Icons.Outlined.AttachFile, "Attachments", "Encrypted files imported via SAF", onOpenAttachments)
                    NotelyDivider()
                    SettingsGroupedRow(Icons.Outlined.Archive, "Archive", "View archived encrypted notes", onOpenArchive)
                    NotelyDivider()
                    SettingsGroupedRow(Icons.Outlined.DeleteOutline, "Recycle Bin / Trash", "Restore deleted folders & notes", onOpenTrash)
                }
            }

            // 5. Support the Developer (UPI QR + GitHub Sponsors, matching Yaazh)
            item {
                SupportDeveloperCard(
                    onStatusMessage = { msg ->
                        scope.launch { snackbarHostState.showSnackbar(msg) }
                    },
                )
            }

            // 6. Diagnostics, Reset & About Card (matching Yaazh)
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showDiagnosticsDialog = true }
                                .padding(16.dp),
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Vault & Speech Diagnostics", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${state.diagnostics.cipher} • Whisper ${if (state.diagnostics.whisperNativeLoaded) "Ready" else "Unavailable"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                        }
                        NotelyDivider()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showResetDialog = true }
                                .padding(16.dp),
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Reset Preferences", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Restore default theme and editor/speech settings",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        NotelyDivider()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenAbout)
                                .padding(16.dp),
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("About Notevora", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${ProjectMetadata.DEVELOPER_NAME} • v$appVersionName ($appVersionCode)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                        }
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset preferences?") },
            text = { Text("All appearance and editor/speech preferences will be restored to defaults. Encrypted notes and keys will not be affected.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.resetPreferences()
                        showResetDialog = false
                    },
                ) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showDiagnosticsDialog) {
        EngineDiagnosticsDialog(
            diagnostics = state.diagnostics,
            onDismiss = { showDiagnosticsDialog = false },
        )
    }
}

@Composable
private fun SettingsGroupedRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun EngineDiagnosticsDialog(
    diagnostics: EngineDiagnostics,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Vault & Speech Diagnostics") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Data Cipher: ${diagnostics.cipher}")
                Text("KDF: ${diagnostics.kdf}")
                Text("Keystore: ${diagnostics.keyProtection}")
                Text("Whisper.cpp Native: ${if (diagnostics.whisperNativeLoaded) "Loaded (libnotely_whisper.so)" else "Unavailable"}")
                Text("Downloaded Offline Models: ${diagnostics.downloadedModelCount}")
                Text("OCR Engine: ${diagnostics.mlKitOcrMode}")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ThemeCustomizationScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var draftConfig by remember(state.themeConfig) { mutableStateOf(state.themeConfig) }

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
                title = { Text("Theme Customization") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 4.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { draftConfig = ThemeConfig() },
                        modifier = Modifier.weight(1f),
                    ) { Text("Reset") }
                    Button(
                        onClick = { viewModel.applyThemeConfig(draftConfig) },
                        modifier = Modifier.weight(1f),
                    ) { Text("Apply Theme") }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Live Theme Preview", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            NotevoraTheme(themeConfig = draftConfig) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.background,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Sample Encrypted Note", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        Text(
                            "Preview how cards, buttons, and surfaces look in ${draftConfig.themeMode.displayLabel()} before applying.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {}) { Text("Primary") }
                            FilledTonalButton(onClick = {}) { Text("Tonal") }
                        }
                    }
                }
            }

            Text("Theme Mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = draftConfig.themeMode == mode,
                        onClick = { draftConfig = draftConfig.copy(themeMode = mode) },
                        label = { Text(mode.displayLabel()) },
                    )
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(modifier = Modifier.padding(14.dp)) {
                        SettingSwitchRow(
                            title = "Material You Dynamic Color",
                            subtitle = "Adapt accent palette from your Android wallpaper",
                            checked = draftConfig.useDynamicColor,
                            onCheckedChange = { draftConfig = draftConfig.copy(useDynamicColor = it) },
                        )
                    }
                }
            }

            Text("11 Accent Palettes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ThemeColorPreset.entries.forEach { preset ->
                    val selected = draftConfig.colorPreset == preset
                    val swatchColor = if (preset == ThemeColorPreset.CUSTOM) Color(draftConfig.customAccentArgb) else Color(preset.seedColorArgb)
                    FilterChip(
                        selected = selected,
                        onClick = { draftConfig = draftConfig.copy(colorPreset = preset, useDynamicColor = false) },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor),
                            )
                        },
                        label = { Text(preset.displayName) },
                    )
                }
            }

            if (draftConfig.colorPreset == ThemeColorPreset.CUSTOM) {
                Text("Custom Color Wheel, HEX & RGB", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                InteractiveColorPicker(
                    selectedColorArgb = draftConfig.customAccentArgb,
                    onColorSelected = { argb ->
                        draftConfig = draftConfig.copy(customAccentArgb = argb, colorPreset = ThemeColorPreset.CUSTOM, useDynamicColor = false)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageDashboardScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenLanguageManager: () -> Unit,
    onOpenBackupRestore: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val b = state.storageBreakdown
    val total = b.totalBytes.coerceAtLeast(1L)

    LaunchedEffect(Unit) {
        viewModel.refreshStorage()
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
                title = { Text("Storage Dashboard") },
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Total Vault & App Storage", style = MaterialTheme.typography.labelLarge)
                    Text(Formatters.formatBytes(b.totalBytes), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
            }

            StorageBarRow("Encrypted Notes & Metadata DB", b.notesDbBytes, total)
            StorageBarRow("Encrypted Voice Recordings", b.audioBytes, total)
            StorageBarRow("Encrypted Attachments", b.attachmentsBytes, total)
            StorageBarRow("Encrypted Drawings", b.drawingsBytes, total)
            StorageBarRow("Encrypted OCR Document Images", b.ocrImagesBytes, total)
            StorageBarRow("Offline Speech Language Models", b.speechModelsBytes, total)
            StorageBarRow("Local Backups", b.backupsBytes, total)
            StorageBarRow("Safe Temporary Cache", b.cacheBytes, total)

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = viewModel::clearSafeCache, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.CleaningServices, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Clear Safe Cache")
                }
                FilledTonalButton(onClick = onOpenLanguageManager, modifier = Modifier.weight(1f)) {
                    Text("Speech Models")
                }
            }

            val downloadedModels = state.languageModels.filter { it.status == ModelDownloadStatus.DOWNLOADED }
            if (downloadedModels.isNotEmpty()) {
                Text("Downloaded Speech Models", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                downloadedModels.forEach { m ->
                    Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("${m.displayName} (${m.modelTierName})", style = MaterialTheme.typography.bodyMedium)
                                Text(Formatters.formatBytes(m.sizeBytes), style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(onClick = { viewModel.deleteUnusedSpeechModel(m.code) }) {
                                Text("Remove")
                            }
                        }
                    }
                }
            }

            OutlinedButton(onClick = onOpenBackupRestore, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Backup, null)
                Spacer(Modifier.width(8.dp))
                Text("Backup, Restore & Verify Integrity")
            }
        }
    }
}

@Composable
private fun StorageBarRow(label: String, bytes: Long, totalBytes: Long) {
    Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, style = MaterialTheme.typography.bodyMedium)
                Text(Formatters.formatBytes(bytes), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
            LinearProgressIndicator(
                progress = { (bytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutApplicationScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val pkgInfo = remember(context) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0L),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
        }.getOrNull()
    }
    val versionName = pkgInfo?.versionName ?: "1.0.0"
    val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        pkgInfo?.longVersionCode ?: 1L
    } else {
        @Suppress("DEPRECATION")
        pkgInfo?.versionCode?.toLong() ?: 1L
    }
    val isDebug = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    val buildType = if (isDebug) "debug" else "release"
    val buildDate = (pkgInfo?.lastUpdateTime ?: 0L).let { ts ->
        if (ts > 0L) DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(ts)) else "—"
    }

    var licensesExpanded by remember { mutableStateOf(false) }
    var showDiagnosticsDialog by remember { mutableStateOf(false) }

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("About Notevora") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Header Card (Yaazh style)
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(40.dp),
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text("Notevora (Notely)", style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Privacy-first, encrypted, offline-first open-source Android notes, voice, Whisper.cpp speech-to-text, handwriting & OCR app.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // Vault & Speech Engine Diagnostic Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDiagnosticsDialog = true },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Encryption & Speech Engine",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = "Inspect AES-256-GCM, Argon2id, Keystore, Whisper.cpp & ML Kit OCR",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            // Build & Metadata Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetadataLine("Version", versionName)
                        MetadataLine("Build Number", versionCode.toString(), mono = true)
                        MetadataLine("Build Type", buildType, mono = true)
                        MetadataLine("Build Date", buildDate)
                        MetadataLine("Package Name", context.packageName, mono = true)
                        MetadataLine("Developer", ProjectMetadata.DEVELOPER_NAME)
                        MetadataLine("License", ProjectMetadata.LICENSE_NAME)
                    }
                }
            }

            // Privacy Policy & Changelog Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Security, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Privacy Policy", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "Notevora works 100% locally with zero mandatory accounts, zero ads, and zero telemetry. Every note, recording, transcript, drawing, OCR scan, and attachment is encrypted at rest with AES-256-GCM; INTERNET permission is used only when you explicitly download an offline Whisper speech model.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        NotelyDivider()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Changelog", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "v$versionName ($buildType): AES-256-GCM + Argon2id + Android Keystore vault, Media3 encrypted audio playback, native Whisper.cpp offline transcription across 13+ languages, synchronized transcript player, multi-page stylus canvas, CameraX + ML Kit OCR, portable .notelybackup archives, and UPI sponsor support.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Project Links Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        AboutLinkRow(Icons.Rounded.Code, "Source Code", ProjectMetadata.REPOSITORY_GIT_URL) {
                            openUrl(ProjectMetadata.REPOSITORY_URL)
                        }
                        NotelyDivider()
                        AboutLinkRow(Icons.Rounded.Gavel, "License (${ProjectMetadata.LICENSE_NAME})", ProjectMetadata.LICENSE_URL) {
                            openUrl(ProjectMetadata.LICENSE_URL)
                        }
                        NotelyDivider()
                        AboutLinkRow(Icons.Rounded.BugReport, "Report a Bug", ProjectMetadata.BUG_REPORT_URL) {
                            openUrl(ProjectMetadata.BUG_REPORT_URL)
                        }
                        NotelyDivider()
                        AboutLinkRow(Icons.Rounded.Lightbulb, "Request a Feature", ProjectMetadata.FEATURE_REQUEST_URL) {
                            openUrl(ProjectMetadata.FEATURE_REQUEST_URL)
                        }
                        NotelyDivider()
                        AboutLinkRow(Icons.Rounded.VolunteerActivism, "Contribute", ProjectMetadata.CONTRIBUTE_URL) {
                            openUrl(ProjectMetadata.CONTRIBUTE_URL)
                        }
                    }
                }
            }

            // Third-Party Licenses & Acknowledgements Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { licensesExpanded = !licensesExpanded },
                        ) {
                            Icon(Icons.Rounded.Favorite, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Open-Source Libraries & Acknowledgements",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = if (licensesExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                            )
                        }
                        AnimatedVisibility(visible = licensesExpanded) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 12.dp),
                            ) {
                                val libs = listOf(
                                    "whisper.cpp & ggml (MIT License) — Offline multilingual speech recognition",
                                    "BouncyCastle Crypto APIs (MIT License) — Argon2id KDF",
                                    "AndroidX Media3 ExoPlayer & MediaSession (Apache 2.0)",
                                    "Jetpack Compose, Material 3 & Navigation (Apache 2.0)",
                                    "AndroidX Room, DataStore, WorkManager, Biometric & CameraX (Apache 2.0)",
                                    "Dagger Hilt (Apache 2.0)",
                                    "Google ML Kit Text Recognition — On-device OCR",
                                    "OkHttp & Kotlinx Serialization / Coroutines (Apache 2.0)",
                                )
                                libs.forEach { lib ->
                                    Text(
                                        text = "• $lib",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Support the Developer (UPI QR + GitHub Sponsors)
            item {
                SupportDeveloperCard(
                    onStatusMessage = { msg ->
                        scope.launch { snackbarHostState.showSnackbar(msg) }
                    },
                )
            }
        }
    }

    if (showDiagnosticsDialog) {
        EngineDiagnosticsDialog(
            diagnostics = state.diagnostics,
            onDismiss = { showDiagnosticsDialog = false },
        )
    }
}

@Composable
private fun MetadataLine(label: String, value: String, mono: Boolean = false) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun AboutLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
    }
}

private fun ThemeMode.displayLabel(): String = when (this) {
    ThemeMode.SYSTEM -> "System"
    ThemeMode.LIGHT -> "Light"
    ThemeMode.DARK -> "Dark"
    ThemeMode.AMOLED_BLACK -> "AMOLED Black"
}
