package io.github.yovirto.kinokino.data.watchlist

import io.github.yovirto.kinokino.data.model.MovieItem
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@OptIn(ExperimentalSerializationApi::class)
object WatchlistJsonCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }
    private val serializer = ListSerializer(MovieItem.serializer())

    fun encode(items: List<MovieItem>): String = json.encodeToString(serializer, items)

    fun decode(raw: String?): List<MovieItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString(serializer, raw) }
            .getOrElse { emptyList() }
            .filter { it.id > 0L && it.title.isNotBlank() }
            .distinctBy { it.id }
    }
}
