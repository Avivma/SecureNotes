package com.example.securenotes.shared.search.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.securenotes.core.di.IODispatcher
import com.example.securenotes.core.utils.L
import com.example.securenotes.shared.search.data.RecentSearchesManager
import com.example.securenotes.shared.search.domain.usecase.SearchNotesUseCase
import com.example.securenotes.shared.search.ui.state.SearchDialogIntention
import com.example.securenotes.shared.search.ui.state.SearchDialogState
import com.example.securenotes.shared.search.ui.state.SearchEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SearchDialogViewModel @Inject constructor(
    @IODispatcher private val ioDispatcher: CoroutineDispatcher,
    private val searchNotesUseCase: SearchNotesUseCase,
    private val recentSearchesManager: RecentSearchesManager,
) : ViewModel() {

    private val _state = MutableStateFlow<SearchDialogState>(SearchDialogState.Idle)
    val state: StateFlow<SearchDialogState> = _state.asStateFlow()

    private val _event = MutableSharedFlow<SearchEvent>(extraBufferCapacity = 1)
    val event: SharedFlow<SearchEvent> = _event.asSharedFlow()

    private val _recentSearches = MutableStateFlow<List<String>>(emptyList())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    private var searchQuery = ""
    private var hasSearchResult = false

    init {
        _recentSearches.value = recentSearchesManager.getRecentSearches()
    }

    fun action(intention: SearchDialogIntention) {
        viewModelScope.launch(ioDispatcher) {
            when (intention) {
                is SearchDialogIntention.TextChanged -> textChanged(intention.query)
                is SearchDialogIntention.NoteClicked -> noteClicked(intention.note)
                SearchDialogIntention.ClearSearch -> clearSearch()
                SearchDialogIntention.Search -> search()
                SearchDialogIntention.RefreshSearch -> refreshSearch()
                SearchDialogIntention.ClearRecentSearches -> clearRecentSearches()
            }
        }
    }

    private fun textChanged(query: String) {
        searchQuery = query
        if (query.isEmpty()) {
            hasSearchResult = false
            _state.value = SearchDialogState.Idle
        }
    }

    private fun clearSearch() {
        searchQuery = ""
        hasSearchResult = false
        _state.value = SearchDialogState.Idle
    }

    private suspend fun search() {
        hasSearchResult = false
        if (searchQuery.isEmpty()) {
            _event.emit(SearchEvent.ShowMessage("Please enter a search text"))
            return
        }
        L.i("$TAG - search: $searchQuery")
        val notes = searchNotesUseCase(searchQuery)
        if (notes.isEmpty()) {
            _event.emit(SearchEvent.ShowMessage("No results found"))
        } else {
            hasSearchResult = true
            _state.value = SearchDialogState.DisplayNotes(notes)
        }
        recentSearchesManager.addSearch(searchQuery)
        _recentSearches.value = recentSearchesManager.getRecentSearches()
    }

    private suspend fun refreshSearch() {
        if (hasSearchResult) search()
    }

    private suspend fun noteClicked(model: com.example.securenotes.shared.search.domain.model.SearchDialogNoteModel) {
        _event.emit(SearchEvent.NavigateToModifyNote(model.id, searchQuery))
    }

    private fun clearRecentSearches() {
        recentSearchesManager.clearAll()
        _recentSearches.value = emptyList()
    }

    companion object {
        private const val TAG = "SearchDialogViewModel"
    }
}
