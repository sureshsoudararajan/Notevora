package com.notevora.notely.feature.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notevora.notely.core.common.Formatters
import com.notevora.notely.core.ui.components.InteractiveColorPicker
import com.notevora.notely.core.ui.theme.NotevoraTheme
import com.notevora.notely.domain.model.ModelDownloadStatus
import com.notevora.notely.domain.model.NoteSortOrder
import com.notevora.notely.domain.model.ThemeColorPreset
import com.notevora.notely.domain.model.ThemeConfig
import com.notevora.notely.domain.model.ThemeMode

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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings & Tools") },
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Security, Backup & Privacy", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            SettingsNavRow(Icons.Outlined.Security, "Security & Encryption", "Cipher status, Keystore & recovery overview", onOpenSecurity)
            SettingsNavRow(Icons.Outlined.Lock, "App Lock Settings", "PIN, password, biometric & FLAG_SECURE", onOpenAppLock)
            SettingsNavRow(Icons.Outlined.Key, "Recovery Key Manager", "View, confirm & export .notelyrecovery", onOpenRecovery)
            SettingsNavRow(Icons.Outlined.Backup, "Backup & Restore", "Portable encrypted .notelybackup archives", onOpenBackup)
            SettingsNavRow(Icons.Outlined.UploadFile, "Import & Export", "Markdown, TXT, PDF, Audio, PNG & Backup", onOpenImportExport)

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text("Personalization, Voice & Storage", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            SettingsNavRow(Icons.Outlined.Palette, "Theme Customization", "Material You, AMOLED black, 11 palettes & color wheel", onOpenTheme)
            SettingsNavRow(Icons.Outlined.Language, "Speech Language Manager", "Download offline Whisper models (13+ languages)", onOpenLanguageManager)
            SettingsNavRow(Icons.Outlined.Storage, "Storage Dashboard", "Storage breakdown & safe cache cleanup", onOpenStorage)

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text("Organization", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            SettingsNavRow(Icons.Outlined.Folder, "Folders", "Manage folders & nested hierarchy", onOpenFolders)
            SettingsNavRow(Icons.Outlined.Label, "Tags & Labels", "Manage cross-folder tags", onOpenTags)
            SettingsNavRow(Icons.Outlined.AttachFile, "Attachments", "Encrypted files imported via SAF", onOpenAttachments)
            SettingsNavRow(Icons.Outlined.Archive, "Archive", "View archived notes", onOpenArchive)
            SettingsNavRow(Icons.Outlined.DeleteOutline, "Trash", "Restore or permanently delete notes", onOpenTrash)

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text("Editor & Speech Preferences", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            SettingSwitchRow(
                title = "Auto-save Notes",
                subtitle = "Encrypt and persist edits automatically",
                checked = state.appSettings.autoSaveEnabled,
                onCheckedChange = { v -> viewModel.updateAppSettings { it.copy(autoSaveEnabled = v) } },
            )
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
                title = "Allow Online Speech Recognition Consent",
                subtitle = "Disabled by default. Never upload audio without explicit consent.",
                checked = state.appSettings.allowOnlineSpeechConsent,
                onCheckedChange = { v -> viewModel.updateAppSettings { it.copy(allowOnlineSpeechConsent = v) } },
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

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            SettingsNavRow(Icons.Outlined.Info, "About Notevora (Notely)", "GPL-3.0 license, privacy policy & security docs", onOpenAbout)
        }
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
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
            // Live Theme Preview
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
                            "Preview how cards, buttons, and surfaces look in ${draftConfig.themeMode.name} before applying.",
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
                        label = {
                            Text(
                                when (mode) {
                                    ThemeMode.SYSTEM -> "System"
                                    ThemeMode.LIGHT -> "Light"
                                    ThemeMode.DARK -> "Dark"
                                    ThemeMode.AMOLED_BLACK -> "AMOLED Black"
                                },
                            )
                        },
                    )
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SettingSwitchRow(
                    title = "Material You Dynamic Color",
                    subtitle = "Adapt accent palette from your Android wallpaper",
                    checked = draftConfig.useDynamicColor,
                    onCheckedChange = { draftConfig = draftConfig.copy(useDynamicColor = it) },
                )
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
    appVersionName: String = "1.0.0",
    onBack: () -> Unit,
) {
    Scaffold(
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
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Notevora (Project Notely)", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Version $appVersionName · Open-Source GPL-3.0", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(
                        "Privacy-first, local-first, offline-capable encrypted notes, voice recorder, Whisper.cpp speech-to-text, handwriting, and on-device OCR productivity platform.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            DocSectionCard(
                title = "Privacy Policy",
                body = "• Zero mandatory accounts or cloud sign-in.\n" +
                    "• Zero advertising SDKs, trackers, or hidden analytics.\n" +
                    "• Zero background recording or automatic audio uploads.\n" +
                    "• Network access is used exclusively when you explicitly download an offline Whisper speech model.",
            )

            DocSectionCard(
                title = "Encryption & Security Design",
                body = "• Data Encryption: AES-256-GCM with unique 12-byte random IVs and AAD binding.\n" +
                    "• Key Separation: 256-bit DEK wrapped separately by Android Keystore KEK, Argon2id user PIN/Password KEK, and Argon2id 256-bit Recovery Secret.\n" +
                    "• Media Streaming: Chunked AES-256-GCM (64 KB blocks) allows O(1) random-access audio seeking in memory with zero plaintext temp files.\n" +
                    "• Portable Backups: .notelybackup archives are encrypted independently of device Keystore using Argon2id + AES-256-GCM + SHA-256.",
            )

            DocSectionCard(
                title = "Third-Party Open-Source Acknowledgements",
                body = "• whisper.cpp & ggml (MIT License) — Offline speech recognition\n" +
                    "• BouncyCastle Crypto APIs (MIT License) — Argon2id KDF\n" +
                    "• Jetpack Compose, Material 3, Room, Hilt, Media3, CameraX, DataStore, WorkManager (Apache 2.0)\n" +
                    "• Google ML Kit Text Recognition — On-device OCR\n" +
                    "• OkHttp & Kotlinx Serialization / Coroutines (Apache 2.0)",
            )

            DocSectionCard(
                title = "Repository & License",
                body = "License: GNU General Public License v3.0 (GPL-3.0)\n" +
                    "Package ID: com.notevora.notely\n" +
                    "Developer: Notevora Open-Source Contributors\n" +
                    "Repository: https://github.com/notevora/notely",
            )
        }
    }
}

@Composable
private fun DocSectionCard(title: String, body: String) {
    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
