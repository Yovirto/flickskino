package com.example.data.model

import kotlinx.serialization.Serializable

@Serializable
data class MovieItem(
    val id: Long,
    val title: String,
    val originalTitle: String?,
    val year: Int?,
    val rating: Double?,
    val posterUrl: String?,
    val mediaType: String = MEDIA_TYPE_MOVIE,
) {
    companion object {
        const val MEDIA_TYPE_MOVIE = "movie"
        const val MEDIA_TYPE_SERIES = "series"
    }
}
