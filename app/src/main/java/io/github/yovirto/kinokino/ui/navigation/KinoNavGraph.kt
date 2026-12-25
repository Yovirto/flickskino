package io.github.yovirto.kinokino.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.yovirto.kinokino.BuildConfig
import io.github.yovirto.kinokino.data.model.MovieItem
import io.github.yovirto.kinokino.di.AppContainer
import io.github.yovirto.kinokino.ui.about.AboutScreen
import io.github.yovirto.kinokino.ui.diagnostics.DiagnosticsScreen
import io.github.yovirto.kinokino.ui.player.PlayerScreen
import io.github.yovirto.kinokino.ui.search.SearchScreen
import io.github.yovirto.kinokino.ui.search.SearchViewModel
import io.github.yovirto.kinokino.ui.watchlist.WatchlistScreen
import io.github.yovirto.kinokino.ui.watchlist.WatchlistViewModel

object KinoRoutes {
    const val SEARCH = "search"
    const val WATCHLIST = "watchlist"
    const val PLAYER_PATTERN =
        "player/{kpId}?type={type}&title={title}&year={year}&rating={rating}&poster={poster}"
    const val ABOUT = "about"
    const val DIAGNOSTICS = "diagnostics"

    fun player(
        kpId: Long,
        mediaType: String,
        movieTitle: String,
        year: Int? = null,
        rating: Double? = null,
        posterUrl: String? = null,
    ): String {
        return "player/$kpId" +
            "?type=${Uri.encode(mediaType)}" +
            "&title=${Uri.encode(movieTitle)}" +
            "&year=${year ?: -1}" +
            "&rating=${rating ?: -1.0}" +
            "&poster=${Uri.encode(posterUrl.orEmpty())}"
    }

    fun player(movie: MovieItem): String = player(
        kpId = movie.id,
        mediaType = movie.mediaType,
        movieTitle = movie.title,
        year = movie.year,
        rating = movie.rating,
        posterUrl = movie.posterUrl,
    )
}

@Composable
fun KinoNavGraph(container: AppContainer) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = KinoRoutes.SEARCH,
    ) {
        composable(KinoRoutes.SEARCH) {
            val searchViewModel: SearchViewModel = viewModel(
                factory = SearchViewModel.Factory(
                    suggestApi = container.suggestApi,
                    watchlistRepository = container.watchlistRepository,
                ),
            )
            SearchScreen(
                viewModel = searchViewModel,
                onMovieClick = { movie ->
                    navController.navigate(KinoRoutes.player(movie))
                },
                onWatchlistClick = {
                    navController.navigate(KinoRoutes.WATCHLIST)
                },
                onAboutClick = {
                    navController.navigate(KinoRoutes.ABOUT)
                },
                onDiagnosticsClick = {
                    if (BuildConfig.DEBUG) {
                        navController.navigate(KinoRoutes.DIAGNOSTICS)
                    }
                },
            )
        }

        composable(KinoRoutes.WATCHLIST) {
            val watchlistViewModel: WatchlistViewModel = viewModel(
                factory = WatchlistViewModel.Factory(
                    watchlistRepository = container.watchlistRepository,
                ),
            )
            WatchlistScreen(
                viewModel = watchlistViewModel,
                onMovieClick = { movie ->
                    navController.navigate(KinoRoutes.player(movie))
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = KinoRoutes.PLAYER_PATTERN,
            arguments = listOf(
                navArgument("kpId") { type = NavType.LongType },
                navArgument("type") {
                    type = NavType.StringType
                    defaultValue = MovieItem.MEDIA_TYPE_MOVIE
                },
                navArgument("title") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("year") {
                    type = NavType.IntType
                    defaultValue = -1
                },
                navArgument("rating") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("poster") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { backStackEntry ->
            val args = backStackEntry.arguments
            val kpId = args?.getLong("kpId") ?: 0L
            val mediaType = args?.getString("type").orEmpty().ifBlank {
                MovieItem.MEDIA_TYPE_MOVIE
            }
            val title = args?.getString("title").orEmpty()
            val year = args?.getInt("year")?.takeIf { it > 0 }
            val rating = args?.getString("rating")?.toDoubleOrNull()?.takeIf { it > 0.0 }
            val posterUrl = args?.getString("poster").orEmpty().ifBlank { null }

            PlayerScreen(
                kpId = kpId,
                initialMediaType = mediaType,
                movieTitle = title,
                movieYear = year,
                movieRating = rating,
                moviePosterUrl = posterUrl,
                geckoManager = container.geckoManager,
                watchlistRepository = container.watchlistRepository,
                onNavigateBack = { navController.popBackStack() },
            )
        }

        composable(KinoRoutes.ABOUT) {
            AboutScreen(onBack = { navController.popBackStack() })
        }

        if (BuildConfig.DEBUG) {
            composable(KinoRoutes.DIAGNOSTICS) {
                DiagnosticsScreen(
                    geckoManager = container.geckoManager,
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
}
