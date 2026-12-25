package io.github.yovirto.kinokino.data.watchlist

import android.content.Context
import io.github.yovirto.kinokino.data.model.MovieItem

interface WatchlistStorage {
    fun load(): List<MovieItem>
    fun save(items: List<MovieItem>)
}

class SharedPreferencesWatchlistStorage(
    context: Context,
) : WatchlistStorage {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): List<MovieItem> =
        WatchlistJsonCodec.decode(prefs.getString(KEY_ITEMS, null))

    override fun save(items: List<MovieItem>) {
        prefs.edit()
            .putString(KEY_ITEMS, WatchlistJsonCodec.encode(items))
            .apply()
    }

    companion object {
        const val PREFS_NAME = "watchlist"
        internal const val KEY_ITEMS = "planned_movies_v1"
    }
}
