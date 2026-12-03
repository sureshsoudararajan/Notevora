package com.notevora.notely.feature.search

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notevora.notely.core.ui.components.NotelyEmptyState
import com.notevora.notely.core.ui.components.NotelyNoteCard

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onOpenNote: (String) -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Search Vault") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            OutlinedTextField(
                value = state.query.text,
                onValueChange = viewModel::updateText,
                placeholder = { Text("Search notes, transcripts, OCR text, tags, checklists…") },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = {
                    if (state.query.text.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateText("") }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Clear search")
                        }
                    } else {
                        IconButton(onClick = viewModel::submitSearch) {
                            Icon(Icons.Outlined.Search, contentDescription = "Run search")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )

            if (state.isSearching) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(selected = state.query.onlyFavorites, onClick = viewModel::toggleOnlyFavorites, label = { Text("Favorites") })
                FilterChip(selected = state.query.onlyPinned, onClick = viewModel::toggleOnlyPinned, label = { Text("Pinned") })
                FilterChip(selected = state.query.hasAudio, onClick = viewModel::toggleHasAudio, label = { Text("Voice") })
                FilterChip(selected = state.query.hasDrawing, onClick = viewModel::toggleHasDrawing, label = { Text("Drawing") })
                FilterChip(selected = state.query.hasOcr, onClick = viewModel::toggleHasOcr, label = { Text("OCR") })
            }

            if (state.recentSearches.isNotEmpty() && state.query.text.isBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Recent Searches", style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = viewModel::clearHistory) { Text("Clear") }
                }
                FlowRow(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.recentSearches.forEach { term ->
                        AssistChip(
                            onClick = { viewModel.updateText(term) },
                            leadingIcon = { Icon(Icons.Outlined.History, null) },
                            label = { Text(term) },
                        )
                    }
                }
            }

            if (state.results.isEmpty()) {
                NotelyEmptyState(
                    icon = Icons.Outlined.Search,
                    title = "No matching notes",
                    subtitle = "Search decrypts and matches titles, content, voice transcripts, OCR text, and checklists locally in memory.",
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.results, key = { it.note.id }) { item ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            NotelyNoteCard(
                                note = item.note,
                                isSelected = false,
                                onClick = {
                                    viewModel.submitSearch()
                                    onOpenNote(item.note.id)
                                },
                            )
                            if (item.snippet.isNotBlank()) {
                                val sources = buildList {
                                    if (item.matchedInTitle) add("Title")
                                    if (item.matchedInContent) add("Content")
                                    if (item.matchedInTranscript) add("Transcript")
                                    if (item.matchedInOcr) add("OCR")
                                    if (item.matchedInChecklist) add("Checklist")
                                    if (item.matchedInTagsOrFolder) add("Tags/Folder")
                                }.joinToString(" · ")
                                if (sources.isNotEmpty()) {
                                    Text(
                                        text = "Matched in $sources: ${item.snippet}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
