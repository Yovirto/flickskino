package com.example.di

import android.content.Context
import com.example.data.KinoRepository
import com.example.data.network.KinopoiskSuggestApi
import com.example.data.network.NetworkConfig
import com.example.data.watchlist.SharedPreferencesWatchlistStorage
import com.example.data.watchlist.WatchlistRepository
import com.example.data.watchlist.WatchlistStorage
import com.example.gecko.GeckoManager
import okhttp3.OkHttpClient

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val okHttpClient: OkHttpClient by lazy {
        NetworkConfig.createOkHttpClient()
    }

    val suggestApi: KinopoiskSuggestApi by lazy {
        KinopoiskSuggestApi(
            client = okHttpClient,
            json = NetworkConfig.json,
        )
    }

    val repository: KinoRepository by lazy {
        KinoRepository(suggestApi = suggestApi)
    }

    private val watchlistStorage: WatchlistStorage by lazy {
        SharedPreferencesWatchlistStorage(appContext)
    }

    val watchlistRepository: WatchlistRepository by lazy {
        WatchlistRepository(watchlistStorage)
    }

    val geckoManager: GeckoManager by lazy {
        GeckoManager(appContext)
    }
}
