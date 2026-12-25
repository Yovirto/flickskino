package io.github.yovirto.kinokino.data.network

import io.github.yovirto.kinokino.data.model.MovieItem
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

class KinopoiskSuggestApiTest {

    private lateinit var server: MockWebServer
    private lateinit var api: KinopoiskSuggestApi

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        api = KinopoiskSuggestApi(
            client = OkHttpClient(),
            baseUrl = server.url("/").toString(),
            delayFn = {},
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `parses topResult, movies, series in order, resolves mediaType, deduplicates, and filters people`() = runTest {
        val sampleJson = """
            {
              "suggest": {
                "top": {
                  "topResult": {
                    "global": {
                      "id": 526,
                      "title": { "russian": "Большой куш", "original": "Snatch" },
                      "rating": { "kinopoisk": { "value": 8.555 } },
                      "productionYear": 2000,
                      "gallery": {
                        "posters": {
                          "kpVertical": {
                            "avatarsUrl": "//avatars.kp.yandex.net/get-kinopoisk-image/1777765/snatch526",
                            "fallbackUrl": "//st.kp.yandex.net/images/film_iphone/iphone360_526.jpg"
                          }
                        }
                      }
                    }
                  },
                  "movies": [
                    {
                      "id": 526,
                      "title": { "russian": "Большой куш", "original": "Snatch" },
                      "rating": { "kinopoisk": { "value": 8.555 } },
                      "productionYear": 2000
                    },
                    {
                      "id": 326,
                      "type": "movie",
                      "title": { "russian": "", "original": "The Shawshank Redemption" },
                      "rating": { "kinopoisk": { "value": 9.1 } },
                      "productionYear": 1994,
                      "gallery": {
                        "posters": {
                          "hdVertical": {
                            "fallbackUrl": "https://st.kp.yandex.net/get-kinopoisk-image/123/shawshank/orig"
                          }
                        }
                      }
                    },
                    {
                      "movie": {
                        "__typename": "TvSeries",
                        "id": 1291108,
                        "title": { "russian": "Кухня. Война за отель" },
                        "releaseYears": [{ "start": 2019, "end": 2020 }]
                      }
                    }
                  ],
                  "series": [
                    {
                      "id": 404900,
                      "title": { "russian": "Во все тяжкие", "original": "Breaking Bad" },
                      "rating": { "kinopoisk": { "value": 8.9 } },
                      "productionYear": 2008,
                      "gallery": {
                        "posters": {
                          "kpVertical": {
                            "avatarsUrl": "//avatars.mds.yandex.net/get-kinopoisk-image/999/bb"
                          }
                        }
                      }
                    }
                  ],
                  "people": [
                    { "id": 1001, "name": "Гай Ричи" },
                    { "id": 1002, "name": "Джейсон Стэйтем" }
                  ]
                }
              }
            }
        """.trimIndent()

        server.enqueue(MockResponse().setResponseCode(200).setBody(sampleJson))

        val results = api.search("Большой куш")

        val recorded = server.takeRequest()
        assertEquals("XMLHttpRequest", recorded.getHeader("X-Requested-With"))
        assertEquals("https://www.kinopoisk.ru/", recorded.getHeader("Referer"))
        assertEquals("https://www.kinopoisk.ru", recorded.getHeader("Origin"))
        assertEquals("ru-RU,ru;q=0.9", recorded.getHeader("Accept-Language"))
        assertEquals("/api/suggest/v2/?query=%D0%91%D0%BE%D0%BB%D1%8C%D1%88%D0%BE%D0%B9%20%D0%BA%D1%83%D1%88", recorded.path)

        assertEquals(4, results.size)
        assertEquals(listOf(526L, 326L, 1291108L, 404900L), results.map { it.id })
        assertFalse(results.any { it.id == 1001L || it.id == 1002L })

        val snatch = results[0]
        assertEquals("Большой куш", snatch.title)
        assertEquals(2000, snatch.year)
        assertEquals(MovieItem.MEDIA_TYPE_MOVIE, snatch.mediaType)
        assertEquals(8.555, snatch.rating ?: 0.0, 0.0001)
        assertEquals(
            "https://avatars.mds.yandex.net/get-kinopoisk-image/1777765/snatch526/orig",
            snatch.posterUrl,
        )

        val shawshank = results[1]
        assertEquals("The Shawshank Redemption", shawshank.title)
        assertEquals(MovieItem.MEDIA_TYPE_MOVIE, shawshank.mediaType)
        assertEquals(
            "https://avatars.mds.yandex.net/get-kinopoisk-image/123/shawshank/orig",
            shawshank.posterUrl,
        )

        val wrappedSeries = results[2]
        assertEquals("Кухня. Война за отель", wrappedSeries.title)
        assertEquals(2019, wrappedSeries.year)
        assertEquals(MovieItem.MEDIA_TYPE_SERIES, wrappedSeries.mediaType)

        val breakingBad = results[3]
        assertEquals("Во все тяжкие", breakingBad.title)
        assertEquals(MovieItem.MEDIA_TYPE_SERIES, breakingBad.mediaType)
        assertEquals(
            "https://avatars.mds.yandex.net/get-kinopoisk-image/999/bb/orig",
            breakingBad.posterUrl,
        )
    }

    @Test
    fun `explicit type series on topResult global overrides default movie`() = runTest {
        val sampleJson = """
            {
              "suggest": {
                "top": {
                  "topResult": {
                    "global": {
                      "id": 404900,
                      "type": "series",
                      "title": { "russian": "Во все тяжкие" }
                    }
                  }
                }
              }
            }
        """.trimIndent()

        server.enqueue(MockResponse().setResponseCode(200).setBody(sampleJson))

        val results = api.search("Во все тяжкие")
        assertEquals(1, results.size)
        assertEquals(MovieItem.MEDIA_TYPE_SERIES, results[0].mediaType)
    }
}
