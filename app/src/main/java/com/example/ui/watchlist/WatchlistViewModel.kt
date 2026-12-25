package com.example.ui.watchlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.data.model.MovieItem
import com.example.data.watchlist.WatchlistRepository
import kotlinx.coroutines.flow.StateFlow

class WatchlistViewModel(
    private val watchlistRepository: WatchlistRepository,
) : ViewModel() {

    val items: StateFlow<List<MovieItem>> = watchlistRepository.items

    fun toggle(item: MovieItem) {
        watchlistRepository.toggle(item)
    }

    fun remove(item: MovieItem) {
        watchlistRepository.remove(item.id)
    }

    class Factory(
        private val watchlistRepository: WatchlistRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WatchlistViewModel(watchlistRepository) as T
        }
    }
}
