package io.github.yovirto.kinokino.data.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SuggestResponseDto(
    val suggest: SuggestContainerDto? = null,
)

@Serializable
data class SuggestContainerDto(
    val top: SuggestTopDto? = null,
)

@Serializable
data class SuggestTopDto(
    val topResult: SuggestTopResultDto? = null,
    val movies: List<SuggestItemDto> = emptyList(),
    val series: List<SuggestItemDto> = emptyList(),
    val people: List<SuggestPersonDto> = emptyList(),
)

@Serializable
data class SuggestTopResultDto(
    val global: SuggestItemDto? = null,
)

@Serializable
data class SuggestPersonDto(
    val id: Long? = null,
)

@Serializable
data class SuggestItemDto(
    val id: Long? = null,
    val type: String? = null,
    @SerialName("__typename")
    val typename: String? = null,
    val title: SuggestTitleDto? = null,
    val rating: SuggestRatingDto? = null,
    val productionYear: Int? = null,
    val releaseYears: List<SuggestYearsRangeDto> = emptyList(),
    val gallery: SuggestGalleryDto? = null,
    val movie: SuggestItemDto? = null,
    val series: SuggestItemDto? = null,
)

@Serializable
data class SuggestYearsRangeDto(
    val start: Int? = null,
    val end: Int? = null,
)

@Serializable
data class SuggestTitleDto(
    val russian: String? = null,
    val original: String? = null,
)

@Serializable
data class SuggestRatingDto(
    val kinopoisk: SuggestRatingValueDto? = null,
)

@Serializable
data class SuggestRatingValueDto(
    val value: Double? = null,
)

@Serializable
data class SuggestGalleryDto(
    val posters: SuggestPostersDto? = null,
)

@Serializable
data class SuggestPostersDto(
    val kpVertical: SuggestPosterUrlDto? = null,
    val hdVertical: SuggestPosterUrlDto? = null,
)

@Serializable
data class SuggestPosterUrlDto(
    val avatarsUrl: String? = null,
    val fallbackUrl: String? = null,
)
