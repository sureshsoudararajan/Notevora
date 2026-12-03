package com.notevora.notely.domain.repository

import com.notevora.notely.core.common.AppResult
import com.notevora.notely.domain.model.NoteReminder
import com.notevora.notely.domain.model.SearchQuery
import com.notevora.notely.domain.model.SearchResultItem
import com.notevora.notely.domain.model.StorageBreakdown
import kotlinx.coroutines.flow.Flow

interface ProductivityRepository {
    fun observeReminders(includeCompleted: Boolean = true): Flow<List<NoteReminder>>
    fun observeRemindersForNote(noteId: String): Flow<List<NoteReminder>>
    suspend fun saveReminder(reminder: NoteReminder): AppResult<NoteReminder>
    suspend fun markReminderCompleted(reminderId: String, completed: Boolean): AppResult<Unit>
    suspend fun deleteReminder(reminderId: String): AppResult<Unit>

    suspend fun search(query: SearchQuery): List<SearchResultItem>
    fun observeRecentSearches(): Flow<List<String>>
    suspend fun recordSearchQuery(queryText: String)
    suspend fun clearSearchHistory()

    suspend fun getStorageBreakdown(): StorageBreakdown
    suspend fun clearSafeCache(): AppResult<Long>
}
