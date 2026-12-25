package io.github.yovirto.kinokino.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.yovirto.kinokino.data.model.MovieItem
import io.github.yovirto.kinokino.data.network.KinopoiskSuggestApi
import io.github.yovirto.kinokino.data.watchlist.WatchlistRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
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
    private val suggestApi: KinopoiskSuggestApi,
    private val watchlistRepository: WatchlistRepository,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _uiState = MutableStateFlow<SearchUiState>(SearchUiState.Idle)
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    val watchlistIds: StateFlow<Set<Long>> = watchlistRepository.items
        .map { items -> items.mapTo(HashSet()) { it.id } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = watchlistRepository.items.value.mapTo(HashSet()) { it.id },
        )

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
                        val results = suggestApi.search(trimmed)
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

    fun toggleWatchlist(item: MovieItem) {
        watchlistRepository.toggle(item)
    }

    class Factory(
        private val suggestApi: KinopoiskSuggestApi,
        private val watchlistRepository: WatchlistRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SearchViewModel(suggestApi, watchlistRepository) as T
        }
    }
}
