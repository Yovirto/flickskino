package io.github.yovirto.kinokino.data.network

import io.github.yovirto.kinokino.data.model.MovieItem

object MirrorUrlBuilder {
    fun normalizeMediaType(rawType: String?): String {
        return when (rawType?.trim()?.lowercase()) {
            MovieItem.MEDIA_TYPE_SERIES,
            "tv_series",
            "tv-series",
            "tvseries",
            -> MovieItem.MEDIA_TYPE_SERIES

            else -> MovieItem.MEDIA_TYPE_MOVIE
        }
    }

    fun buildUrl(
        kpId: Long,
        mediaType: String,
        baseUrl: String = NetworkConfig.MIRROR_BASE_URL,
    ): String {
        val normalizedBase = baseUrl.trimEnd('/')
        val segment = if (normalizeMediaType(mediaType) == MovieItem.MEDIA_TYPE_SERIES) {
            "series"
        } else {
            "film"
        }
        return "$normalizedBase/$segment/$kpId/"
    }

    fun alternateMediaType(currentMediaType: String): String {
        return if (normalizeMediaType(currentMediaType) == MovieItem.MEDIA_TYPE_SERIES) {
            MovieItem.MEDIA_TYPE_MOVIE
        } else {
            MovieItem.MEDIA_TYPE_SERIES
        }
    }
}
