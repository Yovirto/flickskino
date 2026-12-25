package com.example.data.watchlist

import com.example.data.model.MovieItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchlistJsonCodecTest {

    @Test
    fun `round trips movies including nullable fields`() {
        val items = listOf(
            MovieItem(
                id = 526,
                title = "Большой куш",
                originalTitle = "Snatch",
                year = 2000,
                rating = 8.555,
                posterUrl = "https://avatars.mds.yandex.net/get-kinopoisk-image/1777765/snatch526/orig",
                mediaType = MovieItem.MEDIA_TYPE_MOVIE,
            ),
            MovieItem(
                id = 404900,
                title = "Во все тяжкие",
                originalTitle = null,
                year = null,
                rating = null,
                posterUrl = null,
                mediaType = MovieItem.MEDIA_TYPE_SERIES,
            ),
        )

        val encoded = WatchlistJsonCodec.encode(items)
        val decoded = WatchlistJsonCodec.decode(encoded)

        assertEquals(items, decoded)
    }

    @Test
    fun `decode returns empty list for null, blank and corrupted payloads`() {
        assertTrue(WatchlistJsonCodec.decode(null).isEmpty())
        assertTrue(WatchlistJsonCodec.decode("").isEmpty())
        assertTrue(WatchlistJsonCodec.decode("   ").isEmpty())
        assertTrue(WatchlistJsonCodec.decode("not a json").isEmpty())
        assertTrue(WatchlistJsonCodec.decode("""{"unexpected": true}""").isEmpty())
    }

    @Test
    fun `decode tolerates missing optional fields and unknown keys`() {
        val raw = """
            [
              {"id": 1, "title": "Начало", "year": 2010, "extra": "ignored"},
              {"id": 2, "title": "Дюна", "mediaType": "series", "rating": null, "posterUrl": null}
            ]
        """.trimIndent()

        val decoded = WatchlistJsonCodec.decode(raw)

        assertEquals(2, decoded.size)
        assertEquals("Начало", decoded[0].title)
        assertEquals(2010, decoded[0].year)
        assertEquals(null, decoded[0].rating)
        assertEquals(null, decoded[0].posterUrl)
        assertEquals(MovieItem.MEDIA_TYPE_MOVIE, decoded[0].mediaType)
        assertEquals(MovieItem.MEDIA_TYPE_SERIES, decoded[1].mediaType)
    }

    @Test
    fun `decode drops invalid and duplicate entries`() {
        val raw = """
            [
              {"id": 7, "title": "Дюна"},
              {"id": 7, "title": "Дюна (дубль)"},
              {"id": 0, "title": "Без id"},
              {"id": 8, "title": "   "}
            ]
        """.trimIndent()

        val decoded = WatchlistJsonCodec.decode(raw)

        assertEquals(listOf(7L), decoded.map { it.id })
        assertEquals("Дюна", decoded.single().title)
    }
}
