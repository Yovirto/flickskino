package com.example.data.watchlist

import com.example.data.model.MovieItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchlistRepositoryTest {

    private class InMemoryWatchlistStorage(
        initial: List<MovieItem> = emptyList(),
    ) : WatchlistStorage {
        var saved: List<MovieItem> = initial
            private set

        override fun load(): List<MovieItem> = saved

        override fun save(items: List<MovieItem>) {
            saved = items
        }
    }

    private fun movie(id: Long, title: String = "Movie $id"): MovieItem = MovieItem(
        id = id,
        title = title,
        originalTitle = null,
        year = 2000,
        rating = 8.0,
        posterUrl = "https://example.com/$id.jpg",
        mediaType = MovieItem.MEDIA_TYPE_MOVIE,
    )

    @Test
    fun `toggle adds new movie to the top and persists it`() {
        val storage = InMemoryWatchlistStorage()
        val repository = WatchlistRepository(storage)

        repository.toggle(movie(1))
        repository.toggle(movie(2))

        assertEquals(listOf(2L, 1L), repository.items.value.map { it.id })
        assertEquals(listOf(2L, 1L), storage.saved.map { it.id })
        assertTrue(repository.contains(2))
    }

    @Test
    fun `toggle removes already planned movie`() {
        val storage = InMemoryWatchlistStorage()
        val repository = WatchlistRepository(storage)

        repository.toggle(movie(1))
        repository.toggle(movie(1))

        assertTrue(repository.items.value.isEmpty())
        assertTrue(storage.saved.isEmpty())
        assertFalse(repository.contains(1))
    }

    @Test
    fun `add is idempotent and keeps the first saved entry`() {
        val storage = InMemoryWatchlistStorage()
        val repository = WatchlistRepository(storage)

        repository.add(movie(1, "Original"))
        repository.add(movie(1, "Duplicate"))

        assertEquals(1, repository.items.value.size)
        assertEquals("Original", repository.items.value.single().title)
    }

    @Test
    fun `restores previously saved items from storage`() {
        val saved = listOf(movie(10), movie(20))
        val repository = WatchlistRepository(InMemoryWatchlistStorage(saved))

        assertEquals(listOf(10L, 20L), repository.items.value.map { it.id })
    }

    @Test
    fun `remove deletes only matching id and clear empties the list`() {
        val storage = InMemoryWatchlistStorage()
        val repository = WatchlistRepository(storage)
        repository.add(movie(1))
        repository.add(movie(2))

        repository.remove(1)

        assertEquals(listOf(2L), repository.items.value.map { it.id })
        assertEquals(listOf(2L), storage.saved.map { it.id })

        repository.clear()
        assertTrue(repository.items.value.isEmpty())
        assertTrue(storage.saved.isEmpty())
    }

    @Test
    fun `toggle with same id removes existing entry regardless of other fields`() {
        val repository = WatchlistRepository(InMemoryWatchlistStorage())
        repository.add(movie(5))

        repository.toggle(
            movie(5, "Renamed").copy(mediaType = MovieItem.MEDIA_TYPE_SERIES),
        )

        assertTrue(repository.items.value.isEmpty())
    }
}
