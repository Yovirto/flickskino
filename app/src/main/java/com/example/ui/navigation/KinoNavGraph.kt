package com.example.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.BuildConfig
import com.example.data.model.MovieItem
import com.example.di.AppContainer
import com.example.ui.about.AboutScreen
import com.example.ui.diagnostics.DiagnosticsScreen
import com.example.ui.player.PlayerScreen
import com.example.ui.search.SearchScreen
import com.example.ui.search.SearchViewModel

object KinoRoutes {
    const val SEARCH = "search"
    const val PLAYER_PATTERN = "player/{kpId}?type={type}&title={title}"
    const val ABOUT = "about"
    const val DIAGNOSTICS = "diagnostics"

    fun player(
        kpId: Long,
        mediaType: String,
        movieTitle: String,
    ): String {
        return "player/$kpId" +
            "?type=${Uri.encode(mediaType)}" +
            "&title=${Uri.encode(movieTitle)}"
    }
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
                factory = SearchViewModel.Factory(container.repository),
            )
            SearchScreen(
                viewModel = searchViewModel,
                onMovieClick = { movie ->
                    navController.navigate(
                        KinoRoutes.player(
                            kpId = movie.id,
                            mediaType = movie.mediaType,
                            movieTitle = movie.title,
                        )
                    )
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
            ),
        ) { backStackEntry ->
            val args = backStackEntry.arguments
            val kpId = args?.getLong("kpId") ?: 0L
            val mediaType = args?.getString("type").orEmpty().ifBlank {
                MovieItem.MEDIA_TYPE_MOVIE
            }
            val title = args?.getString("title").orEmpty()

            PlayerScreen(
                kpId = kpId,
                initialMediaType = mediaType,
                movieTitle = title,
                geckoManager = container.geckoManager,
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
