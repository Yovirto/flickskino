package io.github.yovirto.kinokino.di

import android.content.Context
import io.github.yovirto.kinokino.data.network.KinopoiskSuggestApi
import io.github.yovirto.kinokino.data.network.NetworkConfig
import io.github.yovirto.kinokino.data.watchlist.SharedPreferencesWatchlistStorage
import io.github.yovirto.kinokino.data.watchlist.WatchlistRepository
import io.github.yovirto.kinokino.data.watchlist.WatchlistStorage
import io.github.yovirto.kinokino.gecko.GeckoManager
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
