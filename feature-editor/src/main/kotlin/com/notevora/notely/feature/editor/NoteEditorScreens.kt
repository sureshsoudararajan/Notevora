package com.notevora.notely.feature.editor

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.FormatColorText
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notevora.notely.core.common.Formatters
import com.notevora.notely.core.ui.components.NoteColorSelectorRow
import com.notevora.notely.domain.model.NoteType
import com.notevora.notely.domain.model.RichSpanType

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoteEditorScreen(
    noteId: String?,
    initialNoteType: NoteType = NoteType.TEXT,
    startInRichTextMode: Boolean = false,
    startInChecklistMode: Boolean = false,
    viewModel: NoteEditorViewModel,
    onBack: () -> Unit,
    onOpenVoiceRecorder: (String) -> Unit,
    onOpenAudioPlayer: (String, String) -> Unit,
    onOpenSyncedTranscript: (String) -> Unit,
    onOpenDrawing: (String, String?) -> Unit,
    onOpenOcrScanner: (String) -> Unit,
    onOpenExport: (Set<String>) -> Unit,
    onOpenDuplicatedNote: (String) -> Unit,
) {
    LaunchedEffect(noteId, initialNoteType) {
        viewModel.loadNote(noteId, initialNoteType)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showPreviewMode by remember { mutableStateOf(false) }
    var showRichToolbar by remember { mutableStateOf(startInRichTextMode || initialNoteType == NoteType.TEXT) }
    var showChecklistSection by remember { mutableStateOf(startInChecklistMode || initialNoteType == NoteType.CHECKLIST) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showColorSheet by remember { mutableStateOf(false) }
    var showFolderTagSheet by remember { mutableStateOf(false) }
    var showRevisionsDialog by remember { mutableStateOf(false) }
    var showFindBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var showLinkDialog by remember { mutableStateOf(false) }
    var linkLabel by remember { mutableStateOf("") }
    var linkUrl by remember { mutableStateOf("https://") }
    var showColorMenu by remember { mutableStateOf(false) }

    var contentField by remember(state.noteId) {
        mutableStateOf(TextFieldValue(state.content))
    }
    LaunchedEffect(state.content) {
        if (contentField.text != state.content) {
            contentField = contentField.copy(text = state.content)
        }
    }

    // Ensure pending edits are saved even on system back gesture
    DisposableEffect(state.noteId) {
        onDispose {
            viewModel.saveImmediately(recordRevision = false)
        }
    }

    fun applyLinePrefix(prefix: String) {
        val text = contentField.text
        val cursor = contentField.selection.start.coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
        val lineEnd = text.indexOf('\n', cursor).let { if (it < 0) text.length else it }
        val line = text.substring(lineStart, lineEnd)

        val knownPrefixes = listOf("### ", "## ", "# ", "- ", "> ")
        val numberedRegex = Regex("^\\d+\\. ")
        val existingNumMatch = numberedRegex.find(line)

        val (updatedLine, delta) = when {
            line.startsWith(prefix) -> line.removePrefix(prefix) to -prefix.length
            prefix == "1. " && existingNumMatch != null -> {
                line.removeRange(0, existingNumMatch.value.length) to -existingNumMatch.value.length
            }
            knownPrefixes.any { line.startsWith(it) } -> {
                val old = knownPrefixes.first { line.startsWith(it) }
                (prefix + line.removePrefix(old)) to (prefix.length - old.length)
            }
            existingNumMatch != null -> {
                (prefix + line.removeRange(0, existingNumMatch.value.length)) to (prefix.length - existingNumMatch.value.length)
            }
            else -> (prefix + line) to prefix.length
        }

        val nextText = text.substring(0, lineStart) + updatedLine + text.substring(lineEnd)
        val nextCursor = (cursor + delta).coerceIn(lineStart, nextText.length)
        contentField = TextFieldValue(nextText, TextRange(nextCursor))
        viewModel.onContentChanged(nextText)
    }

    fun wrapOrInsertInline(markerLeft: String, markerRight: String = markerLeft, placeholder: String, spanType: RichSpanType? = null) {
        val text = contentField.text
        val s = contentField.selection.min.coerceIn(0, text.length)
        val e = contentField.selection.max.coerceIn(s, text.length)
        if (s < e) {
            if (spanType != null && (spanType == RichSpanType.UNDERLINE || spanType == RichSpanType.FONT_SIZE)) {
                viewModel.applyRichSpan(s, e, spanType, if (spanType == RichSpanType.FONT_SIZE) "20" else null)
            } else {
                val selected = text.substring(s, e)
                val nextText = text.substring(0, s) + markerLeft + selected + markerRight + text.substring(e)
                contentField = TextFieldValue(nextText, TextRange(s + markerLeft.length, e + markerLeft.length))
                viewModel.onContentChanged(nextText)
            }
        } else {
            val inserted = "$markerLeft$placeholder$markerRight"
            val nextText = text.substring(0, s) + inserted + text.substring(s)
            contentField = TextFieldValue(nextText, TextRange(s + markerLeft.length, s + markerLeft.length + placeholder.length))
            viewModel.onContentChanged(nextText)
        }
    }

    fun handleContentValueChange(next: TextFieldValue) {
        val prevText = contentField.text
        val newText = next.text
        // Smart Enter continuation for bullet lists ("- ") and numbered lists ("1. ")
        if (newText.length == prevText.length + 1 && next.selection.collapsed) {
            val cursor = next.selection.start
            if (cursor > 0 && newText[cursor - 1] == '\n') {
                val prevLineStart = newText.lastIndexOf('\n', (cursor - 2).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
                val prevLine = newText.substring(prevLineStart, cursor - 1)
                val numMatch = Regex("^(\\d+)\\. (.*)$").matchEntire(prevLine)
                when {
                    prevLine == "- " || prevLine == "* " -> {
                        val cleaned = newText.removeRange(prevLineStart, cursor)
                        contentField = TextFieldValue(cleaned, TextRange(prevLineStart))
                        viewModel.onContentChanged(cleaned)
                        return
                    }
                    prevLine.startsWith("- ") || prevLine.startsWith("* ") -> {
                        val bullet = prevLine.take(2)
                        val continued = newText.substring(0, cursor) + bullet + newText.substring(cursor)
                        contentField = TextFieldValue(continued, TextRange(cursor + bullet.length))
                        viewModel.onContentChanged(continued)
                        return
                    }
                    numMatch != null -> {
                        val num = numMatch.groupValues[1].toIntOrNull() ?: 1
                        val body = numMatch.groupValues[2]
                        if (body.isEmpty()) {
                            val cleaned = newText.removeRange(prevLineStart, cursor)
                            contentField = TextFieldValue(cleaned, TextRange(prevLineStart))
                            viewModel.onContentChanged(cleaned)
                        } else {
                            val nextPrefix = "${num + 1}. "
                            val continued = newText.substring(0, cursor) + nextPrefix + newText.substring(cursor)
                            contentField = TextFieldValue(continued, TextRange(cursor + nextPrefix.length))
                            viewModel.onContentChanged(continued)
                        }
                        return
                    }
                }
            }
        }
        contentField = next
        if (newText != state.content) {
            viewModel.onContentChanged(newText)
        }
    }

    val attachLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.importAttachment(uri.toString())
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = when {
                                startInChecklistMode -> "Checklist Editor"
                                startInRichTextMode -> "Rich Text Editor"
                                else -> "Note Editor"
                            },
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "${state.lastSavedLabel} · ${state.wordCount}w · ${state.characterCount}c · ${state.readingTimeMinutes.coerceAtLeast(1)}m read",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.saveImmediately(recordRevision = true)
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Save and go back")
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::undo, enabled = state.canUndo) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo")
                    }
                    IconButton(onClick = viewModel::redo, enabled = state.canRedo) {
                        Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Redo")
                    }
                    IconButton(onClick = { viewModel.saveImmediately(recordRevision = true) }) {
                        Icon(Icons.Outlined.Save, contentDescription = "Save checkpoint")
                    }
                    IconButton(onClick = { showOverflowMenu = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "More options")
                    }
                    DropdownMenu(expanded = showOverflowMenu, onDismissRequest = { showOverflowMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(if (state.isPinned) "Unpin" else "Pin") },
                            leadingIcon = { Icon(Icons.Outlined.PushPin, null) },
                            onClick = { showOverflowMenu = false; viewModel.togglePinned() },
                        )
                        DropdownMenuItem(
                            text = { Text(if (state.isFavorite) "Remove Favorite" else "Favorite") },
                            leadingIcon = { Icon(if (state.isFavorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder, null) },
                            onClick = { showOverflowMenu = false; viewModel.toggleFavorite() },
                        )
                        DropdownMenuItem(
                            text = { Text("Note Color") },
                            leadingIcon = { Icon(Icons.Outlined.Palette, null) },
                            onClick = { showOverflowMenu = false; showColorSheet = true },
                        )
                        DropdownMenuItem(
                            text = { Text("Folder & Tags") },
                            leadingIcon = { Icon(Icons.Outlined.Folder, null) },
                            onClick = { showOverflowMenu = false; showFolderTagSheet = true },
                        )
                        DropdownMenuItem(
                            text = { Text("Find in Note") },
                            leadingIcon = { Icon(Icons.Outlined.Search, null) },
                            onClick = { showOverflowMenu = false; showFindBar = !showFindBar },
                        )
                        DropdownMenuItem(
                            text = { Text("Revision History (${state.revisions.size})") },
                            leadingIcon = { Icon(Icons.Outlined.History, null) },
                            onClick = { showOverflowMenu = false; showRevisionsDialog = true },
                        )
                        DropdownMenuItem(
                            text = { Text("Duplicate Note") },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                            onClick = { showOverflowMenu = false; viewModel.duplicateNote(onOpenDuplicatedNote) },
                        )
                        DropdownMenuItem(
                            text = { Text("Share Plaintext") },
                            leadingIcon = { Icon(Icons.Outlined.Share, null) },
                            onClick = {
                                showOverflowMenu = false
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, state.title)
                                    putExtra(Intent.EXTRA_TEXT, "${state.title}\n\n${state.content}")
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share note"))
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Export Note") },
                            leadingIcon = { Icon(Icons.Outlined.UploadFile, null) },
                            onClick = { showOverflowMenu = false; onOpenExport(setOf(state.noteId)) },
                        )
                        DropdownMenuItem(
                            text = { Text(if (state.isArchived) "Unarchive" else "Archive") },
                            leadingIcon = { Icon(Icons.Outlined.Archive, null) },
                            onClick = { showOverflowMenu = false; viewModel.toggleArchived() },
                        )
                        DropdownMenuItem(
                            text = { Text("Move to Trash") },
                            leadingIcon = { Icon(Icons.Outlined.Delete, null) },
                            onClick = { showOverflowMenu = false; viewModel.moveToTrash(onBack) },
                        )
                    }
                },
            )
        },
        bottomBar = {
            if (showRichToolbar) {
                RichTextFormattingBar(
                    selection = contentField.selection,
                    onBold = { wrapOrInsertInline("**", "**", "bold") },
                    onItalic = { wrapOrInsertInline("*", "*", "italic") },
                    onUnderline = {
                        if (!contentField.selection.collapsed) {
                            viewModel.applyRichSpan(contentField.selection.min, contentField.selection.max, RichSpanType.UNDERLINE)
                        } else {
                            wrapOrInsertInline("__", "__", "underline")
                        }
                    },
                    onStrike = { wrapOrInsertInline("~~", "~~", "strikethrough") },
                    onHeading = { level -> applyLinePrefix("#".repeat(level) + " ") },
                    onBulletList = { applyLinePrefix("- ") },
                    onNumberedList = { applyLinePrefix("1. ") },
                    onBlockquote = { applyLinePrefix("> ") },
                    onCode = {
                        if (contentField.selection.collapsed) {
                            wrapOrInsertInline("```\n", "\n```", "code")
                        } else {
                            wrapOrInsertInline("`", "`", "code")
                        }
                    },
                    onDivider = {
                        val pos = contentField.selection.start.coerceIn(0, contentField.text.length)
                        val snippet = "\n---\n"
                        val nextText = contentField.text.substring(0, pos) + snippet + contentField.text.substring(pos)
                        contentField = TextFieldValue(nextText, TextRange(pos + snippet.length))
                        viewModel.onContentChanged(nextText)
                    },
                    onFontSize = {
                        if (!contentField.selection.collapsed) {
                            viewModel.applyRichSpan(contentField.selection.min, contentField.selection.max, RichSpanType.FONT_SIZE, "20")
                        } else {
                            applyLinePrefix("## ")
                        }
                    },
                    onTextColor = { showColorMenu = true },
                    onHighlight = {
                        if (!contentField.selection.collapsed) {
                            viewModel.applyRichSpan(contentField.selection.min, contentField.selection.max, RichSpanType.HIGHLIGHT, "66FFEE58")
                        } else {
                            wrapOrInsertInline("==", "==", "highlight")
                        }
                    },
                    onLink = {
                        val s = contentField.selection.min.coerceIn(0, contentField.text.length)
                        val e = contentField.selection.max.coerceIn(s, contentField.text.length)
                        linkLabel = if (s < e) contentField.text.substring(s, e) else ""
                        linkUrl = "https://"
                        showLinkDialog = true
                    },
                    onToggleChecklist = { showChecklistSection = !showChecklistSection },
                    onTogglePreview = { showPreviewMode = !showPreviewMode },
                    isPreview = showPreviewMode,
                )
            }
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
            if (showFindBar) {
                val matchCount = remember(state.content, findQuery) {
                    if (findQuery.isBlank()) 0
                    else Regex(Regex.escape(findQuery), RegexOption.IGNORE_CASE).findAll(state.content).count()
                }
                OutlinedTextField(
                    value = findQuery,
                    onValueChange = { findQuery = it },
                    label = {
                        Text(
                            if (findQuery.isBlank()) "Find inside note"
                            else "Find inside note ($matchCount match${if (matchCount == 1) "" else "es"})",
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Quick Media & Productivity Actions Row
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AssistChip(
                    onClick = { onOpenVoiceRecorder(state.noteId) },
                    leadingIcon = { Icon(Icons.Outlined.Mic, null, Modifier.size(16.dp)) },
                    label = { Text("Record Voice") },
                )
                AssistChip(
                    onClick = { onOpenDrawing(state.noteId, null) },
                    leadingIcon = { Icon(Icons.Outlined.Brush, null, Modifier.size(16.dp)) },
                    label = { Text("Draw") },
                )
                AssistChip(
                    onClick = { onOpenOcrScanner(state.noteId) },
                    leadingIcon = { Icon(Icons.Outlined.DocumentScanner, null, Modifier.size(16.dp)) },
                    label = { Text("Scan OCR") },
                )
                AssistChip(
                    onClick = { attachLauncher.launch(arrayOf("*/*")) },
                    leadingIcon = { Icon(Icons.Outlined.AttachFile, null, Modifier.size(16.dp)) },
                    label = { Text("Attach File") },
                )
                AssistChip(
                    onClick = { showChecklistSection = !showChecklistSection },
                    leadingIcon = { Icon(Icons.Outlined.CheckBox, null, Modifier.size(16.dp)) },
                    label = { Text("Checklist") },
                )
            }

            // Title input
            BasicTextField(
                value = state.title,
                onValueChange = viewModel::onTitleChanged,
                textStyle = MaterialTheme.typography.headlineMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                decorationBox = { inner ->
                    if (state.title.isEmpty()) {
                        Text("Note title…", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    inner()
                },
                modifier = Modifier.fillMaxWidth(),
            )

            // Checklist Section
            if (showChecklistSection || state.checklistItems.isNotEmpty()) {
                val total = state.checklistItems.size
                val done = state.checklistItems.count { it.isChecked }
                val pct = if (total == 0) 0 else (done * 100) / total
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Checklist ($done/$total · $pct%)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            TextButton(onClick = { viewModel.addChecklistItem() }) {
                                Icon(Icons.Outlined.Add, null, Modifier.size(16.dp))
                                Text("Add Item")
                            }
                        }
                        if (total > 0) {
                            LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth())
                        }
                        state.checklistItems.forEach { item ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Checkbox(
                                    checked = item.isChecked,
                                    onCheckedChange = { viewModel.updateChecklistItem(item.id, checked = it) },
                                )
                                OutlinedTextField(
                                    value = item.text,
                                    onValueChange = { viewModel.updateChecklistItem(item.id, text = it) },
                                    placeholder = { Text("Task item…") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = { viewModel.removeChecklistItem(item.id) }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Remove task")
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            // Rich-Text Preview or Editable Body
            if (showPreviewMode) {
                Text(
                    text = RichTextRenderer.buildAnnotatedPreview(state.content, state.richSpans, findQuery),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                )
            } else {
                BasicTextField(
                    value = contentField,
                    onValueChange = ::handleContentValueChange,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    visualTransformation = remember(state.richSpans, findQuery) {
                        RichTextVisualTransformation(state.richSpans, findQuery)
                    },
                    decorationBox = { inner ->
                        if (contentField.text.isEmpty()) {
                            Text(
                                "Start writing in plain text or Markdown… Tap the toolbar above the keyboard for H1/H2/H3, Bullets, Numbered Lists, Bold, Italic, Links, and Code.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        inner()
                    },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 320.dp),
                )
            }

            // Linked Voice Recordings
            if (state.recordings.isNotEmpty()) {
                Text("Voice Recordings (${state.recordings.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                state.recordings.forEach { rec ->
                    Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${Formatters.formatDurationMs(rec.durationMs)} · ${rec.languageCode.uppercase()} · ${rec.transcriptionStatus.name}",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                            TextButton(onClick = { onOpenAudioPlayer(state.noteId, rec.id) }) { Text("Play") }
                            TextButton(onClick = { onOpenSyncedTranscript(rec.id) }) { Text("Transcript") }
                        }
                    }
                }
            }

            // Linked Drawings
            if (state.drawings.isNotEmpty()) {
                Text("Drawings (${state.drawings.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                state.drawings.forEach { drw ->
                    Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("${drw.title} (${drw.pages.size} page(s))", style = MaterialTheme.typography.titleSmall)
                            TextButton(onClick = { onOpenDrawing(state.noteId, drw.id) }) { Text("Open Canvas") }
                        }
                    }
                }
            }

            // Linked OCR results
            if (state.ocrResults.isNotEmpty()) {
                Text("OCR Scans (${state.ocrResults.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                state.ocrResults.forEach { ocr ->
                    Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(ocr.title, style = MaterialTheme.typography.titleSmall)
                            Text(ocr.combinedText.take(180), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // Linked Attachments
            if (state.attachments.isNotEmpty()) {
                Text("Attachments (${state.attachments.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                state.attachments.forEach { att ->
                    Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.AttachFile, null)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(att.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(Formatters.formatBytes(att.sizeBytes), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showColorSheet) {
        ModalBottomSheet(onDismissRequest = { showColorSheet = false }) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Note Card Color", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                NoteColorSelectorRow(
                    selectedColorArgb = state.noteColorArgb,
                    onSelectColor = {
                        viewModel.setNoteColor(it)
                        showColorSheet = false
                    },
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showFolderTagSheet) {
        ModalBottomSheet(onDismissRequest = { showFolderTagSheet = false }) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Folder", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.folderId == null,
                        onClick = { viewModel.setFolder(null) },
                        label = { Text("No Folder") },
                    )
                    state.folders.forEach { f ->
                        FilterChip(
                            selected = state.folderId == f.id,
                            onClick = { viewModel.setFolder(f.id) },
                            label = { Text(f.name) },
                        )
                    }
                }
                Text("Tags", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.tags.forEach { t ->
                        FilterChip(
                            selected = t.id in state.tagIds,
                            onClick = { viewModel.toggleTag(t.id) },
                            label = { Text("#${t.name}") },
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showLinkDialog) {
        AlertDialog(
            onDismissRequest = { showLinkDialog = false },
            title = { Text("Insert Hyperlink") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = linkLabel,
                        onValueChange = { linkLabel = it },
                        label = { Text("Display text") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = linkUrl,
                        onValueChange = { linkUrl = it },
                        label = { Text("URL (https://...)") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val label = linkLabel.ifBlank { linkUrl }
                    val md = "[$label]($linkUrl)"
                    val s = contentField.selection.min.coerceIn(0, contentField.text.length)
                    val e = contentField.selection.max.coerceIn(s, contentField.text.length)
                    val nextText = contentField.text.substring(0, s) + md + contentField.text.substring(e)
                    contentField = TextFieldValue(nextText, TextRange(s + md.length))
                    viewModel.onContentChanged(nextText)
                    showLinkDialog = false
                }) { Text("Insert") }
            },
            dismissButton = { TextButton(onClick = { showLinkDialog = false }) { Text("Cancel") } },
        )
    }

    if (showColorMenu) {
        AlertDialog(
            onDismissRequest = { showColorMenu = false },
            title = { Text("Apply Text Color") },
            text = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "Blue" to "FF1E63E9",
                        "Crimson" to "FFC62828",
                        "Green" to "FF2E7D32",
                        "Purple" to "FF7C4DFF",
                        "Orange" to "FFE65100",
                    ).forEach { (name, hex) ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                val s = contentField.selection.min.coerceIn(0, contentField.text.length)
                                val e = contentField.selection.max.coerceIn(s, contentField.text.length)
                                if (s < e) {
                                    viewModel.applyRichSpan(s, e, RichSpanType.TEXT_COLOR, hex)
                                }
                                showColorMenu = false
                            },
                            label = { Text(name) },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showColorMenu = false }) { Text("Close") }
            },
        )
    }

    if (showRevisionsDialog) {
        AlertDialog(
            onDismissRequest = { showRevisionsDialog = false },
            title = { Text("Note Revision History") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    if (state.revisions.isEmpty()) {
                        Text("No saved revisions yet. Tap Save to record a revision checkpoint.")
                    } else {
                        state.revisions.forEach { rev ->
                            Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(Formatters.formatDateTime(rev.createdAtMs), style = MaterialTheme.typography.labelMedium)
                                        Text(rev.changeSummary, style = MaterialTheme.typography.bodySmall)
                                    }
                                    TextButton(onClick = {
                                        viewModel.restoreRevision(rev.id)
                                        showRevisionsDialog = false
                                    }) { Text("Restore") }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRevisionsDialog = false }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun RichTextFormattingBar(
    selection: TextRange,
    onBold: () -> Unit,
    onItalic: () -> Unit,
    onUnderline: () -> Unit,
    onStrike: () -> Unit,
    onHeading: (Int) -> Unit,
    onBulletList: () -> Unit,
    onNumberedList: () -> Unit,
    onBlockquote: () -> Unit,
    onCode: () -> Unit,
    onDivider: () -> Unit,
    onFontSize: () -> Unit,
    onTextColor: () -> Unit,
    onHighlight: () -> Unit,
    onLink: () -> Unit,
    onToggleChecklist: () -> Unit,
    onTogglePreview: () -> Unit,
    isPreview: Boolean,
) {
    Surface(
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onTogglePreview) {
                Icon(Icons.Outlined.Visibility, contentDescription = if (isPreview) "Edit mode" else "Preview rich text")
            }
            TextButton(onClick = { onHeading(1) }) { Text("H1", fontWeight = FontWeight.Bold) }
            TextButton(onClick = { onHeading(2) }) { Text("H2", fontWeight = FontWeight.Bold) }
            TextButton(onClick = { onHeading(3) }) { Text("H3", fontWeight = FontWeight.Bold) }
            IconButton(onClick = onBulletList) {
                Icon(Icons.AutoMirrored.Outlined.FormatListBulleted, contentDescription = "Bullet list")
            }
            IconButton(onClick = onNumberedList) {
                Icon(Icons.Outlined.FormatListNumbered, contentDescription = "Numbered list")
            }
            IconButton(onClick = onToggleChecklist) {
                Icon(Icons.Outlined.CheckBox, contentDescription = "Checklist")
            }
            IconButton(onClick = onBold) {
                Icon(Icons.Outlined.FormatBold, contentDescription = "Bold")
            }
            IconButton(onClick = onItalic) {
                Icon(Icons.Outlined.FormatItalic, contentDescription = "Italic")
            }
            IconButton(onClick = onUnderline) {
                Icon(Icons.Outlined.FormatUnderlined, contentDescription = "Underline")
            }
            IconButton(onClick = onStrike) {
                Icon(Icons.Outlined.FormatStrikethrough, contentDescription = "Strikethrough")
            }
            IconButton(onClick = onFontSize) {
                Icon(Icons.Outlined.FormatSize, contentDescription = "Larger font")
            }
            IconButton(onClick = onTextColor) {
                Icon(Icons.Outlined.FormatColorText, contentDescription = "Text color")
            }
            IconButton(onClick = onHighlight) {
                Icon(Icons.Outlined.FormatColorFill, contentDescription = "Highlight")
            }
            IconButton(onClick = onLink) {
                Icon(Icons.Outlined.Link, contentDescription = "Hyperlink")
            }
            IconButton(onClick = onCode) {
                Icon(Icons.Outlined.Code, contentDescription = "Code block")
            }
            IconButton(onClick = onBlockquote) {
                Icon(Icons.Outlined.FormatQuote, contentDescription = "Blockquote")
            }
            IconButton(onClick = onDivider) {
                Icon(Icons.Outlined.HorizontalRule, contentDescription = "Divider")
            }
        }
    }
}
