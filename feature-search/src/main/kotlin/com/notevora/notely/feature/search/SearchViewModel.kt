package com.notevora.notely.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notevora.notely.domain.model.Folder
import com.notevora.notely.domain.model.NoteSortOrder
import com.notevora.notely.domain.model.SearchQuery
import com.notevora.notely.domain.model.SearchResultItem
import com.notevora.notely.domain.model.Tag
import com.notevora.notely.domain.repository.NoteRepository
import com.notevora.notely.domain.repository.ProductivityRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchUiState(
    val query: SearchQuery = SearchQuery(),
    val results: List<SearchResultItem> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val folders: List<Folder> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val isSearching: Boolean = false,
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val productivityRepository: ProductivityRepository,
    noteRepository: NoteRepository,
) : ViewModel() {

    private val _query = MutableStateFlow(SearchQuery())
    private val _results = MutableStateFlow<List<SearchResultItem>>(emptyList())
    private val _isSearching = MutableStateFlow(false)
    private var searchJob: Job? = null

    val uiState: StateFlow<SearchUiState> = combine(
        _query,
        _results,
        productivityRepository.observeRecentSearches(),
        noteRepository.observeFolders(),
        noteRepository.observeTags(),
        _isSearching,
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        SearchUiState(
            query = arr[0] as SearchQuery,
            results = arr[1] as List<SearchResultItem>,
            recentSearches = arr[2] as List<String>,
            folders = arr[3] as List<Folder>,
            tags = arr[4] as List<Tag>,
            isSearching = arr[5] as Boolean,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchUiState())

    init {
        executeSearch()
    }

    fun updateText(text: String) {
        _query.update { it.copy(text = text) }
        executeSearch(debounce = true)
    }

    fun submitSearch() {
        val text = _query.value.text.trim()
        if (text.isNotEmpty()) {
            viewModelScope.launch { productivityRepository.recordSearchQuery(text) }
        }
        executeSearch(debounce = false)
    }

    fun toggleOnlyFavorites() {
        _query.update { it.copy(onlyFavorites = !it.onlyFavorites) }
        executeSearch()
    }

    fun toggleOnlyPinned() {
        _query.update { it.copy(onlyPinned = !it.onlyPinned) }
        executeSearch()
    }

    fun toggleHasAudio() {
        _query.update { it.copy(hasAudio = !it.hasAudio) }
        executeSearch()
    }

    fun toggleHasDrawing() {
        _query.update { it.copy(hasDrawing = !it.hasDrawing) }
        executeSearch()
    }

    fun toggleHasOcr() {
        _query.update { it.copy(hasOcr = !it.hasOcr) }
        executeSearch()
    }

    fun selectFolder(folderId: String?) {
        _query.update { it.copy(folderId = folderId) }
        executeSearch()
    }

    fun toggleTag(tagId: String) {
        _query.update { q ->
            val next = if (tagId in q.tagIds) q.tagIds - tagId else q.tagIds + tagId
            q.copy(tagIds = next)
        }
        executeSearch()
    }

    fun setSortOrder(order: NoteSortOrder) {
        _query.update { it.copy(sortOrder = order) }
        executeSearch()
    }

    fun clearHistory() = viewModelScope.launch {
        productivityRepository.clearSearchHistory()
    }

    private fun executeSearch(debounce: Boolean = false) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (debounce) delay(200L)
            _isSearching.value = true
            _results.value = productivityRepository.search(_query.value)
            _isSearching.value = false
        }
    }
}
