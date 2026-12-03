package com.notevora.notely.feature.security

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notevora.notely.core.common.Formatters
import com.notevora.notely.domain.model.LockMethod
import com.notevora.notely.domain.model.LockTimeout
import java.nio.charset.StandardCharsets

@Composable
fun AppLockGateScreen(
    viewModel: SecurityViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalContext.current as? FragmentActivity
    var inputSecret by remember { mutableStateOf("") }
    var showRecoveryDialog by remember { mutableStateOf(false) }
    var recoveryInput by remember { mutableStateOf("") }
    var recoveryNewSecret by remember { mutableStateOf("") }

    LaunchedEffect(state.isLocked, state.lockConfig.biometricEnabled) {
        if (state.isLocked && state.lockConfig.biometricEnabled && activity != null) {
            viewModel.triggerBiometricUnlock(activity)
        }
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.size(16.dp))
            Text("Notevora Vault Locked", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            val isPin = state.lockConfig.lockMethod == LockMethod.PIN
            val targetPinLength = state.lockConfig.pinLength
            Text(
                text = if (isPin) {
                    "Enter your $targetPinLength-digit PIN to decrypt your local notes and recordings."
                } else {
                    "Enter your password to decrypt your local notes and recordings."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.size(20.dp))

            if (isPin) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(bottom = 14.dp),
                ) {
                    repeat(targetPinLength) { idx ->
                        val filled = idx < inputSecret.length
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                )
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = inputSecret,
                onValueChange = { raw ->
                    inputSecret = if (isPin) {
                        raw.filter { it.isDigit() }.take(targetPinLength)
                    } else {
                        raw
                    }
                },
                label = { Text(if (isPin) "$targetPinLength-digit PIN" else "Password") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (isPin) KeyboardType.NumberPassword else KeyboardType.Password,
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            state.authError?.let { err ->
                Spacer(Modifier.size(8.dp))
                Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.size(16.dp))
            Button(
                onClick = {
                    viewModel.unlockWithSecret(inputSecret)
                    inputSecret = ""
                },
                enabled = inputSecret.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Unlock Vault")
            }

            if (state.lockConfig.biometricEnabled && activity != null) {
                Spacer(Modifier.size(10.dp))
                FilledTonalButton(
                    onClick = { viewModel.triggerBiometricUnlock(activity) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.Fingerprint, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Unlock with Biometrics")
                }
            }

            Spacer(Modifier.size(12.dp))
            TextButton(onClick = { showRecoveryDialog = true }) {
                Text("Forgot PIN / Password? Use Recovery Secret")
            }
        }
    }

    if (showRecoveryDialog) {
        AlertDialog(
            onDismissRequest = { showRecoveryDialog = false },
            title = { Text("Recover Vault Access") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = recoveryInput,
                        onValueChange = { recoveryInput = it },
                        label = { Text("Recovery Secret (XXXX-XXXX-...)") },
                    )
                    OutlinedTextField(
                        value = recoveryNewSecret,
                        onValueChange = { recoveryNewSecret = it },
                        label = { Text("New PIN or Password") },
                        visualTransformation = PasswordVisualTransformation(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.recoverWithSecret(
                        recoveryInput,
                        recoveryNewSecret,
                        usePassword = recoveryNewSecret.any { !it.isDigit() },
                    )
                    showRecoveryDialog = false
                }) { Text("Recover") }
            },
            dismissButton = { TextButton(onClick = { showRecoveryDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun InitialRecoverySecretDialog(
    secret: String,
    onConfirmedSaved: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var savedStatus by remember { mutableStateOf<String?>(null) }

    val saveTxtLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val payload = buildString {
                    appendLine("NOTEVORA (NOTELY) - ENCRYPTED VAULT RECOVERY KEY")
                    appendLine("Created: ${Formatters.formatDateTime(System.currentTimeMillis())}")
                    appendLine()
                    appendLine("Recovery Secret:")
                    appendLine(secret)
                    appendLine()
                    appendLine("IMPORTANT:")
                    appendLine("Store this file in a secure offline location (e.g. USB drive or password manager).")
                    appendLine("Losing both your app PIN/password and this recovery secret makes encrypted data permanently unrecoverable.")
                }
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(payload.toByteArray(StandardCharsets.UTF_8))
                } ?: error("Unable to open chosen file location")
                savedStatus = "Saved recovery key .txt file successfully!"
            }.onFailure { err ->
                savedStatus = "Save failed: ${err.message}"
            }
        }
    }

    AlertDialog(
        onDismissRequest = {},
        title = { Text("Save Your Recovery Secret") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Notevora created your local 256-bit encrypted vault. Screenshots are blocked for security—save this recovery secret as a .txt file to your chosen folder or copy it safely offline.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Text(
                        text = secret,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(12.dp),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = { saveTxtLauncher.launch("notevora_recovery_key.txt") },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Download, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save .txt")
                    }
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(secret))
                            savedStatus = "Copied recovery secret to clipboard"
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.ContentCopy, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy")
                    }
                }
                savedStatus?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onConfirmedSaved) {
                Text("I Have Saved It Safely")
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityEncryptionScreen(
    viewModel: SecurityViewModel,
    onBack: () -> Unit,
    onOpenAppLockSettings: () -> Unit,
    onOpenRecoveryManager: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Security & Encryption") },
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
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Outlined.Shield, null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Zero-Knowledge Local Encryption Active", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Keys are hardware-protected and never displayed or transmitted.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            StatusRowCard("Data Encryption Cipher", state.status.encryptionAlgorithm)
            StatusRowCard("Key Derivation Function", state.status.kdfAlgorithm)
            StatusRowCard("Keystore Protection", state.status.keyProtectionStatus)
            StatusRowCard("Database & Metadata", if (state.status.isDatabaseEncrypted) "Field-Level AES-256-GCM + AAD" else "Unencrypted")
            StatusRowCard("Audio, Drawings & Attachments", if (state.status.isMediaEncrypted) "Chunked AES-256-GCM Streaming" else "Unencrypted")
            StatusRowCard("Portable Backup Encryption", if (state.status.isBackupEncryptionSupported) "Argon2id + AES-256-GCM (.notelybackup)" else "Unavailable")
            StatusRowCard(
                "Recovery Secret",
                if (state.status.isRecoveryKeyConfigured) {
                    state.status.recoveryKeyConfirmedAtMs?.let { "Configured & Confirmed (${Formatters.formatDateShort(it)})" } ?: "Configured"
                } else "Not Configured",
            )
            StatusRowCard(
                "Last Backup",
                state.status.lastBackupAtMs?.let {
                    "${Formatters.formatDateTime(it)} (${if (state.status.lastBackupEncrypted) "Encrypted" else "Plain"})"
                } ?: "No backups created yet",
            )
            StatusRowCard("App Lock", if (state.status.appLockEnabled) "Enabled (${state.lockConfig.lockMethod.name})" else "Disabled")

            Button(onClick = onOpenAppLockSettings, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Lock, null)
                Spacer(Modifier.width(8.dp))
                Text("Configure App Lock & Biometrics")
            }
            OutlinedButton(onClick = onOpenRecoveryManager, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Key, null)
                Spacer(Modifier.width(8.dp))
                Text("Recovery Key Manager")
            }
        }
    }
}

@Composable
private fun StatusRowCard(label: String, value: String) {
    Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
            }
            Icon(Icons.Outlined.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppLockSettingsScreen(
    viewModel: SecurityViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showSetupDialog by remember { mutableStateOf(false) }
    var showChangeDialog by remember { mutableStateOf(false) }
    var showDisableDialog by remember { mutableStateOf(false) }

    var selectedMethod by remember(state.lockConfig.lockMethod) {
        mutableStateOf(
            if (state.lockConfig.lockMethod == LockMethod.PASSWORD) LockMethod.PASSWORD else LockMethod.PIN,
        )
    }
    var selectedPinLen by remember(state.lockConfig.pinLength) {
        mutableIntStateOf(state.lockConfig.pinLength)
    }
    var newSecret by remember { mutableStateOf("") }
    var currentSecret by remember { mutableStateOf("") }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("App Lock Settings") },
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
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("App Lock", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (state.lockConfig.isEnabled) {
                                if (state.lockConfig.lockMethod == LockMethod.PIN) {
                                    "Active (PIN · ${state.lockConfig.pinLength} digits)"
                                } else {
                                    "Active (Password)"
                                }
                            } else {
                                "Disabled"
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Switch(
                        checked = state.lockConfig.isEnabled,
                        onCheckedChange = { enable ->
                            if (enable) showSetupDialog = true else showDisableDialog = true
                        },
                    )
                }
            }

            if (state.lockConfig.isEnabled) {
                Button(onClick = { showChangeDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Security, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Change PIN / Password")
                }

                FilledTonalButton(onClick = viewModel::lockNow, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Lock, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Lock Vault Now")
                }
            }

            ToggleSettingCard(
                title = "Biometric Unlock",
                subtitle = if (state.biometricHardwareAvailable) "Unlock using fingerprint / face biometrics" else "No biometric hardware enrolled",
                checked = state.lockConfig.biometricEnabled,
                enabled = state.lockConfig.isEnabled && state.biometricHardwareAvailable,
                onCheckedChange = { v -> viewModel.updateLockConfig { it.copy(biometricEnabled = v) } },
            )

            ToggleSettingCard(
                title = "Device Credential Fallback",
                subtitle = "Allow device lockscreen PIN/pattern as biometric fallback",
                checked = state.lockConfig.deviceCredentialFallback,
                enabled = state.lockConfig.isEnabled,
                onCheckedChange = { v -> viewModel.updateLockConfig { it.copy(deviceCredentialFallback = v) } },
            )

            ToggleSettingCard(
                title = "Lock on Screen Off",
                subtitle = "Zeroize DEK immediately when screen locks",
                checked = state.lockConfig.lockOnScreenOff,
                enabled = state.lockConfig.isEnabled,
                onCheckedChange = { v -> viewModel.updateLockConfig { it.copy(lockOnScreenOff = v) } },
            )

            ToggleSettingCard(
                title = "Protect Recents & Screenshots",
                subtitle = "Applies FLAG_SECURE to hide vault previews and block screenshots",
                checked = state.lockConfig.protectRecentsAndScreenshots,
                enabled = true,
                onCheckedChange = { v -> viewModel.updateLockConfig { it.copy(protectRecentsAndScreenshots = v) } },
            )

            ToggleSettingCard(
                title = "Hide Sensitive Notification Content",
                subtitle = "Redact note titles & audio titles in lock-screen notifications",
                checked = state.lockConfig.hideSensitiveNotifications,
                enabled = true,
                onCheckedChange = { v -> viewModel.updateLockConfig { it.copy(hideSensitiveNotifications = v) } },
            )

            Text("Auto-Lock Timeout", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LockTimeout.entries.forEach { timeout ->
                    FilterChip(
                        selected = state.lockConfig.lockTimeout == timeout,
                        onClick = { viewModel.updateLockConfig { it.copy(lockTimeout = timeout) } },
                        label = { Text(timeout.label) },
                    )
                }
            }
        }
    }

    if (showSetupDialog) {
        AlertDialog(
            onDismissRequest = { showSetupDialog = false },
            title = { Text("Enable App Lock") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = selectedMethod == LockMethod.PIN, onClick = { selectedMethod = LockMethod.PIN }, label = { Text("PIN") })
                        FilterChip(selected = selectedMethod == LockMethod.PASSWORD, onClick = { selectedMethod = LockMethod.PASSWORD }, label = { Text("Password") })
                    }
                    if (selectedMethod == LockMethod.PIN) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(4, 6, 8).forEach { len ->
                                FilterChip(
                                    selected = selectedPinLen == len,
                                    onClick = {
                                        selectedPinLen = len
                                        newSecret = newSecret.filter { it.isDigit() }.take(len)
                                    },
                                    label = { Text("$len digits") },
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = newSecret,
                        onValueChange = { raw ->
                            newSecret = if (selectedMethod == LockMethod.PIN) {
                                raw.filter { it.isDigit() }.take(selectedPinLen)
                            } else {
                                raw
                            }
                        },
                        label = { Text(if (selectedMethod == LockMethod.PIN) "Enter $selectedPinLen-digit PIN" else "Enter Password (min 6 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (selectedMethod == LockMethod.PIN) KeyboardType.NumberPassword else KeyboardType.Password,
                        ),
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.enablePinOrPassword(selectedMethod, newSecret, selectedPinLen)
                        newSecret = ""
                        showSetupDialog = false
                    },
                    enabled = (selectedMethod == LockMethod.PIN && newSecret.length == selectedPinLen) ||
                        (selectedMethod == LockMethod.PASSWORD && newSecret.length >= 6),
                ) { Text("Enable") }
            },
            dismissButton = { TextButton(onClick = { showSetupDialog = false }) { Text("Cancel") } },
        )
    }

    if (showChangeDialog) {
        AlertDialog(
            onDismissRequest = { showChangeDialog = false },
            title = { Text("Change PIN / Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = currentSecret,
                        onValueChange = { currentSecret = it },
                        label = { Text("Current PIN / Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (state.lockConfig.lockMethod == LockMethod.PIN) KeyboardType.NumberPassword else KeyboardType.Password,
                        ),
                        singleLine = true,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = selectedMethod == LockMethod.PIN, onClick = { selectedMethod = LockMethod.PIN; newSecret = "" }, label = { Text("PIN") })
                        FilterChip(selected = selectedMethod == LockMethod.PASSWORD, onClick = { selectedMethod = LockMethod.PASSWORD; newSecret = "" }, label = { Text("Password") })
                    }
                    if (selectedMethod == LockMethod.PIN) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(4, 6, 8).forEach { len ->
                                FilterChip(
                                    selected = selectedPinLen == len,
                                    onClick = {
                                        selectedPinLen = len
                                        newSecret = newSecret.filter { it.isDigit() }.take(len)
                                    },
                                    label = { Text("$len digits") },
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = newSecret,
                        onValueChange = { raw ->
                            newSecret = if (selectedMethod == LockMethod.PIN) {
                                raw.filter { it.isDigit() }.take(selectedPinLen)
                            } else {
                                raw
                            }
                        },
                        label = { Text(if (selectedMethod == LockMethod.PIN) "New $selectedPinLen-digit PIN" else "New Password (min 6 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (selectedMethod == LockMethod.PIN) KeyboardType.NumberPassword else KeyboardType.Password,
                        ),
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.changePassword(currentSecret, selectedMethod, newSecret, selectedPinLen)
                        currentSecret = ""; newSecret = ""
                        showChangeDialog = false
                    },
                    enabled = currentSecret.isNotEmpty() &&
                        ((selectedMethod == LockMethod.PIN && newSecret.length == selectedPinLen) ||
                            (selectedMethod == LockMethod.PASSWORD && newSecret.length >= 6)),
                ) { Text("Update") }
            },
            dismissButton = { TextButton(onClick = { showChangeDialog = false }) { Text("Cancel") } },
        )
    }

    if (showDisableDialog) {
        AlertDialog(
            onDismissRequest = { showDisableDialog = false },
            title = { Text("Disable App Lock") },
            text = {
                OutlinedTextField(
                    value = currentSecret,
                    onValueChange = { currentSecret = it },
                    label = { Text("Confirm current PIN / Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.disableAppLock(currentSecret)
                    currentSecret = ""
                    showDisableDialog = false
                }) { Text("Disable") }
            },
            dismissButton = { TextButton(onClick = { showDisableDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ToggleSettingCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
        }
    }
}
