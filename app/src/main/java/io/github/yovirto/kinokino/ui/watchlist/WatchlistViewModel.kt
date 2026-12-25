package io.github.yovirto.kinokino.ui.watchlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import io.github.yovirto.kinokino.data.model.MovieItem
import io.github.yovirto.kinokino.data.watchlist.WatchlistRepository
import kotlinx.coroutines.flow.StateFlow

class WatchlistViewModel(
    private val watchlistRepository: WatchlistRepository,
) : ViewModel() {

    val items: StateFlow<List<MovieItem>> = watchlistRepository.items

    fun toggle(item: MovieItem) {
        watchlistRepository.toggle(item)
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
