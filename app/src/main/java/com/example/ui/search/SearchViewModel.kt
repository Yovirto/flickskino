package com.example.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.KinoRepository
import com.example.data.model.MovieItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

sealed interface SearchUiState {
    data object Idle : SearchUiState
    data object Loading : SearchUiState
    data class Success(val items: List<MovieItem>) : SearchUiState
    data class Empty(val query: String) : SearchUiState
    data class Error(val message: String) : SearchUiState
}

@OptIn(FlowPreview::class)
class SearchViewModel(
    private val repository: KinoRepository,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _uiState = MutableStateFlow<SearchUiState>(SearchUiState.Idle)
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private val retryTrigger = MutableSharedFlow<String>(extraBufferCapacity = 1)

    init {
        viewModelScope.launch {
            val debouncedQueries = _query
                .debounce(300L)
                .distinctUntilChanged()

            merge(debouncedQueries, retryTrigger)
                .collectLatest { rawQuery ->
                    val trimmed = rawQuery.trim()
                    if (trimmed.length < 2) {
                        _uiState.value = SearchUiState.Idle
                        return@collectLatest
                    }

                    _uiState.value = SearchUiState.Loading
                    try {
                        val results = repository.searchMovies(trimmed)
                        _uiState.value = if (results.isEmpty()) {
                            SearchUiState.Empty(trimmed)
                        } else {
                            SearchUiState.Success(results)
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        _uiState.value = SearchUiState.Error(
                            t.message?.takeIf { it.isNotBlank() } ?: "Не удалось выполнить поиск"
                        )
                    }
                }
        }
    }

    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
        if (newQuery.trim().length < 2) {
            _uiState.value = SearchUiState.Idle
        }
    }

    fun clearQuery() {
        _query.value = ""
        _uiState.value = SearchUiState.Idle
    }

    fun retry() {
        retryTrigger.tryEmit(_query.value)
    }

    class Factory(private val repository: KinoRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SearchViewModel(repository) as T
        }
    }
}
