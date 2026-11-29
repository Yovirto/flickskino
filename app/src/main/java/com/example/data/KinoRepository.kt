package com.example.data

import com.example.data.model.MovieItem
import com.example.data.network.KinopoiskSuggestApi

class KinoRepository(
    private val suggestApi: KinopoiskSuggestApi,
) {
    suspend fun searchMovies(query: String): List<MovieItem> {
        return suggestApi.search(query)
    }
}
