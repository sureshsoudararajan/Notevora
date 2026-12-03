package com.notevora.notely.feature.backup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notevora.notely.core.common.AppResult
import com.notevora.notely.domain.model.BackupPreview
import com.notevora.notely.domain.model.DuplicateResolution
import com.notevora.notely.domain.model.ExportFormat
import com.notevora.notely.domain.model.Folder
import com.notevora.notely.domain.model.LockMethod
import com.notevora.notely.domain.model.Note
import com.notevora.notely.domain.model.SecurityStatus
import com.notevora.notely.domain.repository.NoteRepository
import com.notevora.notely.domain.repository.SecurityAndBackupRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BackupUiState(
    val securityStatus: SecurityStatus = SecurityStatus(),
    val notes: List<Note> = emptyList(),
    val folders: List<Folder> = emptyList(),
    val backupPreview: BackupPreview? = null,
    val pendingRestoreUri: String? = null,
    val selectedRestoreNoteIds: Set<String> = emptySet(),
    val generatedRecoverySecret: String? = null,
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
)

@HiltViewModel
class BackupViewModel @Inject constructor(
    private val securityRepo: SecurityAndBackupRepository,
    noteRepo: NoteRepository,
) : ViewModel() {

    private val _preview = MutableStateFlow<BackupPreview?>(null)
    private val _pendingRestoreUri = MutableStateFlow<String?>(null)
    private val _selectedRestoreIds = MutableStateFlow<Set<String>>(emptySet())
    private val _recoverySecret = MutableStateFlow<String?>(null)
    private val _isBusy = MutableStateFlow(false)
    private val _statusMsg = MutableStateFlow<String?>(null)
    @Volatile
    private var pendingExportPassword: String = ""
    @Volatile
    private var pendingExportNoteIds: Set<String>? = null
    @Volatile
    private var pendingExportFolderId: String? = null

    val uiState: StateFlow<BackupUiState> = combine(
        securityRepo.observeSecurityStatus(),
        noteRepo.observeAllActiveNotes(),
        noteRepo.observeFolders(),
        _preview,
        _pendingRestoreUri,
        _selectedRestoreIds,
        _recoverySecret,
        _isBusy,
        _statusMsg,
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        BackupUiState(
            securityStatus = arr[0] as SecurityStatus,
            notes = arr[1] as List<Note>,
            folders = arr[2] as List<Folder>,
            backupPreview = arr[3] as BackupPreview?,
            pendingRestoreUri = arr[4] as String?,
            selectedRestoreNoteIds = arr[5] as Set<String>,
            generatedRecoverySecret = arr[6] as String?,
            isBusy = arr[7] as Boolean,
            statusMessage = arr[8] as String?,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BackupUiState())

    fun prepareEncryptedBackupExport(
        password: String,
        selectedNoteIds: Set<String>? = null,
        selectedFolderId: String? = null,
    ) {
        pendingExportPassword = password
        pendingExportNoteIds = selectedNoteIds
        pendingExportFolderId = selectedFolderId
    }

    fun exportPreparedEncryptedBackup(targetUriString: String, fallbackPassword: String = "") {
        val effectivePassword = pendingExportPassword.ifBlank { fallbackPassword }
        val noteIds = pendingExportNoteIds
        val folderId = pendingExportFolderId
        pendingExportPassword = ""
        pendingExportNoteIds = null
        pendingExportFolderId = null
        if (effectivePassword.isBlank()) {
            _statusMsg.value = "Backup password was missing; please re-enter password and try again."
            return
        }
        exportEncryptedBackup(targetUriString, effectivePassword, noteIds, folderId)
    }

    fun exportEncryptedBackup(
        targetUriString: String,
        password: String,
        selectedNoteIds: Set<String>? = null,
        selectedFolderId: String? = null,
    ) = viewModelScope.launch {
        _isBusy.value = true
        val chars = password.toCharArray()
        val res = securityRepo.exportEncryptedBackup(targetUriString, chars, selectedNoteIds, selectedFolderId)
        chars.fill('\u0000')
        _isBusy.value = false
        _statusMsg.value = when (res) {
            is AppResult.Success -> "Portable encrypted backup saved & verified"
            is AppResult.Error -> res.error.message
        }
    }

    fun inspectBackup(sourceUriString: String, password: String) = viewModelScope.launch {
        _isBusy.value = true
        val chars = password.toCharArray()
        val res = securityRepo.inspectEncryptedBackup(sourceUriString, chars)
        chars.fill('\u0000')
        _isBusy.value = false
        when (res) {
            is AppResult.Success -> {
                _preview.value = res.data
                _pendingRestoreUri.value = sourceUriString
                _selectedRestoreIds.value = res.data.noteTitlesById.keys
                _statusMsg.value = "Backup integrity verified (${res.data.manifest.noteCount} notes)"
            }
            is AppResult.Error -> {
                _preview.value = null
                _statusMsg.value = res.error.message
            }
        }
    }

    fun verifyBackupOnly(sourceUriString: String, password: String) = viewModelScope.launch {
        _isBusy.value = true
        val chars = password.toCharArray()
        val res = securityRepo.verifyBackupIntegrity(sourceUriString, chars)
        chars.fill('\u0000')
        _isBusy.value = false
        _statusMsg.value = when (res) {
            is AppResult.Success -> "Backup SHA-256 & AES-GCM tag verified successfully!"
            is AppResult.Error -> res.error.message
        }
    }

    fun toggleRestoreNoteSelection(noteId: String) {
        _selectedRestoreIds.update { cur ->
            if (noteId in cur) cur - noteId else cur + noteId
        }
    }

    fun cancelRestorePreview() {
        _preview.value = null
        _pendingRestoreUri.value = null
        _selectedRestoreIds.value = emptySet()
    }

    fun executeImport(password: String, resolution: DuplicateResolution) = viewModelScope.launch {
        val uri = _pendingRestoreUri.value ?: return@launch
        val selectedIds = _selectedRestoreIds.value
        _isBusy.value = true
        val chars = password.toCharArray()
        val res = securityRepo.importEncryptedBackup(uri, chars, selectedIds, resolution)
        chars.fill('\u0000')
        _isBusy.value = false
        when (res) {
            is AppResult.Success -> {
                _statusMsg.value = "Imported ${res.data} encrypted note(s)"
                cancelRestorePreview()
            }
            is AppResult.Error -> _statusMsg.value = res.error.message
        }
    }

    fun exportPlainDocument(noteIds: Set<String>, format: ExportFormat, targetUriString: String) = viewModelScope.launch {
        _isBusy.value = true
        val res = securityRepo.exportNotesDocument(noteIds, format, targetUriString)
        _isBusy.value = false
        _statusMsg.value = when (res) {
            is AppResult.Success -> "Exported ${format.name} successfully"
            is AppResult.Error -> res.error.message
        }
    }

    fun generateNewRecoverySecret() = viewModelScope.launch {
        when (val res = securityRepo.generateRecoverySecret()) {
            is AppResult.Success -> _recoverySecret.value = res.data
            is AppResult.Error -> _statusMsg.value = res.error.message
        }
    }

    fun confirmRecoverySaved() = viewModelScope.launch {
        securityRepo.confirmRecoverySecretSaved()
        _recoverySecret.value = null
        _statusMsg.value = "Recovery confirmation recorded"
    }

    fun exportRecoveryFile(targetUriString: String, protectionPassword: String) = viewModelScope.launch {
        _isBusy.value = true
        val chars = protectionPassword.toCharArray()
        val res = securityRepo.exportRecoveryFile(targetUriString, chars)
        chars.fill('\u0000')
        _isBusy.value = false
        _statusMsg.value = when (res) {
            is AppResult.Success -> "Encrypted recovery file exported"
            is AppResult.Error -> res.error.message
        }
    }

    fun recoverVaultWithSecret(secret: String, newPinOrPassword: String, usePassword: Boolean) = viewModelScope.launch {
        _isBusy.value = true
        val chars = newPinOrPassword.toCharArray()
        val res = securityRepo.recoverWithSecret(
            recoverySecret = secret,
            newMethod = if (usePassword) LockMethod.PASSWORD else LockMethod.PIN,
            newSecret = chars,
            newPinLength = newPinOrPassword.length,
        )
        chars.fill('\u0000')
        _isBusy.value = false
        _statusMsg.value = when (res) {
            is AppResult.Success -> "Vault recovered and new credentials configured!"
            is AppResult.Error -> res.error.message
        }
    }

    fun clearStatusMessage() {
        _statusMsg.value = null
    }
}
