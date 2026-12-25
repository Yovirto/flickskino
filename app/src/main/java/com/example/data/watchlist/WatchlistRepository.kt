package com.example.data.watchlist

import com.example.data.model.MovieItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class WatchlistRepository(
    private val storage: WatchlistStorage,
) {
    private val _items = MutableStateFlow(storage.load())
    val items: StateFlow<List<MovieItem>> = _items.asStateFlow()

    fun toggle(item: MovieItem) {
        update { current ->
            if (current.any { it.id == item.id }) {
                current.filterNot { it.id == item.id }
            } else {
                listOf(item) + current
            }
        }
    }

    fun add(item: MovieItem) {
        update { current ->
            if (current.any { it.id == item.id }) current else listOf(item) + current
        }
    }

    fun remove(id: Long) {
        update { current -> current.filterNot { it.id == id } }
    }

    fun clear() {
        update { emptyList() }
    }

    fun contains(id: Long): Boolean = _items.value.any { it.id == id }

    @Synchronized
    private fun update(transform: (List<MovieItem>) -> List<MovieItem>) {
        val current = _items.value
        val updated = transform(current)
        if (updated == current) return
        _items.value = updated
        storage.save(updated)
    }
}
