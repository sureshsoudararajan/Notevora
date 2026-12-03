package com.notevora.notely.feature.notes

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notevora.notely.core.ui.components.NoteColorSelectorRow
import com.notevora.notely.core.ui.components.NotelyEmptyState
import com.notevora.notely.core.ui.components.NotelyNoteCard
import com.notevora.notely.domain.model.Folder
import com.notevora.notely.domain.model.Tag

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FoldersScreen(
    viewModel: NotesViewModel,
    parentFolderId: String? = null,
    onOpenNestedFolder: (String) -> Unit,
    onOpenNote: (String) -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentFolder = remember(state.folders, parentFolderId) {
        parentFolderId?.let { id -> state.folders.firstOrNull { it.id == id } }
    }
    val childFolders = remember(state.folders, parentFolderId) {
        state.folders.filter { it.parentId == parentFolderId }
    }
    val folderNotes = remember(state.activeNotes, parentFolderId) {
        if (parentFolderId == null) emptyList() else state.activeNotes.filter { it.folderId == parentFolderId }
    }

    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var optionFolder by remember { mutableStateOf<Folder?>(null) }
    var renamingFolder by remember { mutableStateOf<Folder?>(null) }
    var renameFolderInput by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(currentFolder?.name ?: "Folders") },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showNewFolderDialog = true }) {
                Icon(Icons.Outlined.CreateNewFolder, contentDescription = "Create folder")
            }
        },
    ) { padding ->
        if (childFolders.isEmpty() && folderNotes.isEmpty()) {
            NotelyEmptyState(
                icon = Icons.Outlined.FolderOpen,
                title = if (currentFolder == null) "No folders yet" else "Empty folder",
                subtitle = "Organize notes into nested folders and keep counts automatically updated.",
                actionLabel = "Create Folder",
                onAction = { showNewFolderDialog = true },
                modifier = Modifier.padding(padding),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (childFolders.isNotEmpty()) {
                    item {
                        Text(
                            if (parentFolderId == null) "Root Folders" else "Subfolders",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    items(childFolders, key = { it.id }) { folder ->
                        val subfolderCount = state.folders.count { it.parentId == folder.id }
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = { onOpenNestedFolder(folder.id) },
                                    onLongClick = { optionFolder = folder },
                                ),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(folder.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${folder.noteCount} notes · $subfolderCount subfolders",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                IconButton(onClick = { viewModel.deleteFolder(folder.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete folder")
                                }
                            }
                        }
                    }
                }

                if (folderNotes.isNotEmpty()) {
                    item {
                        Text("Notes in ${currentFolder?.name ?: "Folder"}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    items(folderNotes, key = { it.id }) { note ->
                        NotelyNoteCard(
                            note = note,
                            isSelected = false,
                            folderName = currentFolder?.name,
                            onClick = { onOpenNote(note.id) },
                        )
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text(if (parentFolderId == null) "New Folder" else "New Subfolder") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createFolder(newFolderName, parentFolderId)
                        newFolderName = ""
                        showNewFolderDialog = false
                    },
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") }
            },
        )
    }

    optionFolder?.let { folder ->
        ModalBottomSheet(onDismissRequest = { optionFolder = null }) {
            Column(modifier = Modifier.padding(bottom = 20.dp)) {
                Text(
                    folder.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                ListItem(
                    headlineContent = { Text("Open Folder") },
                    leadingContent = { Icon(Icons.Outlined.FolderOpen, null) },
                    modifier = Modifier.clickable {
                        optionFolder = null
                        onOpenNestedFolder(folder.id)
                    },
                )
                ListItem(
                    headlineContent = { Text("Rename Folder") },
                    leadingContent = { Icon(Icons.Outlined.Edit, null) },
                    modifier = Modifier.clickable {
                        optionFolder = null
                        renamingFolder = folder
                        renameFolderInput = folder.name
                    },
                )
                ListItem(
                    headlineContent = { Text("Move to Recycle Bin") },
                    leadingContent = { Icon(Icons.Outlined.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                    modifier = Modifier.clickable {
                        optionFolder = null
                        viewModel.deleteFolder(folder.id)
                    },
                )
            }
        }
    }

    renamingFolder?.let { folder ->
        AlertDialog(
            onDismissRequest = { renamingFolder = null },
            title = { Text("Rename Folder") },
            text = {
                OutlinedTextField(
                    value = renameFolderInput,
                    onValueChange = { renameFolderInput = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renameFolder(folder, renameFolderInput)
                    renamingFolder = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingFolder = null }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TagsScreen(
    viewModel: NotesViewModel,
    onOpenNote: (String) -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTagId by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var tagName by remember { mutableStateOf("") }
    var optionTag by remember { mutableStateOf<Tag?>(null) }
    var renamingTag by remember { mutableStateOf<Tag?>(null) }
    var renameTagInput by remember { mutableStateOf("") }
    var coloringTag by remember { mutableStateOf<Tag?>(null) }

    val matchingNotes = remember(state.activeNotes, selectedTagId) {
        selectedTagId?.let { tid -> state.activeNotes.filter { tid in it.tagIds } } ?: emptyList()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tags & Labels") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreateDialog = true }) {
                Icon(Icons.Outlined.Add, contentDescription = "Create tag")
            }
        },
    ) { padding ->
        if (state.tags.isEmpty()) {
            NotelyEmptyState(
                icon = Icons.Outlined.Label,
                title = "No tags created",
                subtitle = "Tags help you cross-reference notes across folders and topics.",
                actionLabel = "Create Tag",
                onAction = { showCreateDialog = true },
                modifier = Modifier.padding(padding),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.tags, key = { it.id }) { tag ->
                    val isSelected = selectedTagId == tag.id
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { selectedTagId = if (isSelected) null else tag.id },
                                onLongClick = { optionTag = tag },
                            ),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val badgeTint = tag.colorArgb?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(badgeTint.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Outlined.Label, contentDescription = null, tint = badgeTint, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("#${tag.name}", style = MaterialTheme.typography.titleMedium)
                                    Text("${tag.noteCount} notes · Long press for options", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            IconButton(onClick = { viewModel.deleteTag(tag.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete tag")
                            }
                        }
                    }
                }
                if (selectedTagId != null) {
                    item {
                        Text("Tagged Notes (${matchingNotes.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    items(matchingNotes, key = { it.id }) { note ->
                        NotelyNoteCard(note = note, isSelected = false, onClick = { onOpenNote(note.id) })
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New Tag") },
            text = {
                OutlinedTextField(
                    value = tagName,
                    onValueChange = { tagName = it },
                    label = { Text("Tag name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createTag(tagName)
                        tagName = ""
                        showCreateDialog = false
                    },
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            },
        )
    }

    optionTag?.let { tag ->
        ModalBottomSheet(onDismissRequest = { optionTag = null }) {
            Column(modifier = Modifier.padding(bottom = 20.dp)) {
                Text(
                    "#${tag.name}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                ListItem(
                    headlineContent = { Text("Filter Notes with #${tag.name}") },
                    leadingContent = { Icon(Icons.Outlined.Label, null) },
                    modifier = Modifier.clickable {
                        selectedTagId = tag.id
                        optionTag = null
                    },
                )
                ListItem(
                    headlineContent = { Text("Rename Tag") },
                    leadingContent = { Icon(Icons.Outlined.Edit, null) },
                    modifier = Modifier.clickable {
                        optionTag = null
                        renamingTag = tag
                        renameTagInput = tag.name
                    },
                )
                ListItem(
                    headlineContent = { Text("Change Tag Color") },
                    leadingContent = { Icon(Icons.Outlined.Palette, null) },
                    modifier = Modifier.clickable {
                        optionTag = null
                        coloringTag = tag
                    },
                )
                ListItem(
                    headlineContent = { Text("Delete Tag") },
                    leadingContent = { Icon(Icons.Outlined.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                    modifier = Modifier.clickable {
                        if (selectedTagId == tag.id) selectedTagId = null
                        optionTag = null
                        viewModel.deleteTag(tag.id)
                    },
                )
            }
        }
    }

    renamingTag?.let { tag ->
        AlertDialog(
            onDismissRequest = { renamingTag = null },
            title = { Text("Rename Tag") },
            text = {
                OutlinedTextField(
                    value = renameTagInput,
                    onValueChange = { renameTagInput = it },
                    label = { Text("Tag name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renameTag(tag, renameTagInput)
                    renamingTag = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingTag = null }) { Text("Cancel") }
            },
        )
    }

    coloringTag?.let { tag ->
        AlertDialog(
            onDismissRequest = { coloringTag = null },
            title = { Text("Select Color for #${tag.name}") },
            text = {
                NoteColorSelectorRow(
                    selectedColorArgb = tag.colorArgb,
                    onSelectColor = { color ->
                        viewModel.updateTagColor(tag, color)
                        coloringTag = null
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = { coloringTag = null }) { Text("Close") }
            },
        )
    }
}
