package com.example.data.network

import com.example.data.model.MovieItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

class KinopoiskSuggestApi(
    private val client: OkHttpClient,
    private val json: Json = NetworkConfig.json,
    private val baseUrl: String = "https://www.kinopoisk.ru",
    private val delayFn: suspend (Long) -> Unit = { kotlinx.coroutines.delay(it) },
) {
    suspend fun search(query: String): List<MovieItem> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()

        val url = baseUrl.toHttpUrl().newBuilder()
            .addPathSegments("api/suggest/v2/")
            .addQueryParameter("query", trimmed)
            .build()

        val request = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", NetworkConfig.MOBILE_USER_AGENT)
            .header("Accept-Language", "ru-RU,ru;q=0.9")
            .header("Referer", "https://www.kinopoisk.ru/")
            .header("Origin", "https://www.kinopoisk.ru")
            .header("X-Requested-With", "XMLHttpRequest")
            .build()

        val bodyString = RetryExecutor.execute(delayFn = delayFn) {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw HttpStatusException(response.code, "Kinopoisk suggest HTTP ${response.code}")
                }
                response.body?.string() ?: throw IOException("Empty response body")
            }
        }

        val dto = try {
            json.decodeFromString(SuggestResponseDto.serializer(), bodyString)
        } catch (e: SerializationException) {
            throw IOException("Invalid suggest payload", e)
        }

        mapSuggestResponse(dto)
    }

    internal fun mapSuggestResponse(dto: SuggestResponseDto): List<MovieItem> {
        val top = dto.suggest?.top ?: return emptyList()
        val orderedCandidates = buildList {
            top.topResult?.global?.let {
                add(CandidateEntry(it, MovieItem.MEDIA_TYPE_MOVIE))
            }
            top.movies.forEach {
                add(CandidateEntry(it, MovieItem.MEDIA_TYPE_MOVIE))
            }
            top.series.forEach {
                add(CandidateEntry(it, MovieItem.MEDIA_TYPE_SERIES))
            }
        }

        val seenIds = LinkedHashSet<Long>()
        val result = ArrayList<MovieItem>(orderedCandidates.size)

        for ((rawCandidate, sourceDefaultType) in orderedCandidates) {
            val candidate = rawCandidate.movie ?: rawCandidate.series ?: rawCandidate
            val id = candidate.id ?: continue
            val russianTitle = candidate.title?.russian?.trim()?.takeIf { it.isNotEmpty() }
            val originalTitle = candidate.title?.original?.trim()?.takeIf { it.isNotEmpty() }
            val displayTitle = russianTitle ?: originalTitle ?: continue

            if (!seenIds.add(id)) continue

            val posters = candidate.gallery?.posters
            val rawPosterUrl = posters?.kpVertical?.avatarsUrl?.takeIf { it.isNotBlank() }
                ?: posters?.hdVertical?.avatarsUrl?.takeIf { it.isNotBlank() }
                ?: posters?.kpVertical?.fallbackUrl?.takeIf { it.isNotBlank() }
                ?: posters?.hdVertical?.fallbackUrl?.takeIf { it.isNotBlank() }

            val resolvedMediaType = resolveMediaType(
                explicitType = candidate.type ?: rawCandidate.type,
                typename = candidate.typename ?: rawCandidate.typename,
                sourceDefaultType = sourceDefaultType,
            )

            result.add(
                MovieItem(
                    id = id,
                    title = displayTitle,
                    originalTitle = originalTitle,
                    year = candidate.productionYear ?: candidate.releaseYears.firstOrNull()?.start,
                    rating = candidate.rating?.kinopoisk?.value,
                    posterUrl = PosterUrlHelper.normalize(rawPosterUrl),
                    mediaType = resolvedMediaType,
                )
            )
        }

        return result
    }

    private fun resolveMediaType(
        explicitType: String?,
        typename: String?,
        sourceDefaultType: String,
    ): String {
        val normalizedType = explicitType?.trim()?.lowercase()
        when (normalizedType) {
            "series", "tv_series", "tv-series", "tvseries" -> return MovieItem.MEDIA_TYPE_SERIES
            "movie", "film" -> return MovieItem.MEDIA_TYPE_MOVIE
        }

        val normalizedTypename = typename?.trim()?.lowercase()
        if (normalizedTypename != null) {
            if (normalizedTypename.contains("series")) return MovieItem.MEDIA_TYPE_SERIES
            if (normalizedTypename == "film" || normalizedTypename == "movie") {
                return MovieItem.MEDIA_TYPE_MOVIE
            }
        }

        return sourceDefaultType
    }

    private data class CandidateEntry(
        val dto: SuggestItemDto,
        val sourceDefaultType: String,
    )
}
