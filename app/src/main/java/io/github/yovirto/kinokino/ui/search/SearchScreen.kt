package io.github.yovirto.kinokino.ui.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yovirto.kinokino.BuildConfig
import io.github.yovirto.kinokino.R
import io.github.yovirto.kinokino.data.model.MovieItem
import io.github.yovirto.kinokino.ui.components.MovieGridCard
import io.github.yovirto.kinokino.ui.theme.KinoAccent
import io.github.yovirto.kinokino.ui.theme.KinoBackground
import io.github.yovirto.kinokino.ui.theme.KinoOutline
import io.github.yovirto.kinokino.ui.theme.KinoSurface
import io.github.yovirto.kinokino.ui.theme.KinoSurfaceElevated
import io.github.yovirto.kinokino.ui.theme.KinoTextMuted
import io.github.yovirto.kinokino.ui.theme.KinoTextPrimary
import io.github.yovirto.kinokino.ui.theme.KinoTextSecondary

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onMovieClick: (MovieItem) -> Unit,
    onWatchlistClick: () -> Unit,
    onAboutClick: () -> Unit,
    onDiagnosticsClick: () -> Unit,
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val watchlistIds by viewModel.watchlistIds.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current

    Scaffold(
        containerColor = KinoBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            SearchTopHeader(
                watchlistCount = watchlistIds.size,
                onWatchlistClick = onWatchlistClick,
                onAboutClick = onAboutClick,
                onDiagnosticsClick = onDiagnosticsClick,
            )

            OutlinedTextField(
                value = query,
                onValueChange = viewModel::onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("search_input"),
                placeholder = {
                    Text(
                        text = stringResource(R.string.search_placeholder),
                        color = KinoTextMuted,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = KinoAccent,
                    )
                },
                trailingIcon = {
                    AnimatedVisibility(
                        visible = query.isNotEmpty(),
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        IconButton(
                            onClick = viewModel::clearQuery,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("clear_search_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = stringResource(R.string.clear_search_cd),
                                tint = KinoTextSecondary,
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = KinoSurface,
                    unfocusedContainerColor = KinoSurface,
                    focusedBorderColor = KinoAccent,
                    unfocusedBorderColor = KinoOutline,
                    focusedTextColor = KinoTextPrimary,
                    unfocusedTextColor = KinoTextPrimary,
                    cursorColor = KinoAccent,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = { focusManager.clearFocus() },
                ),
            )

            when (val state = uiState) {
                is SearchUiState.Idle -> {
                    IdleSearchContent(
                        onQuickQuery = { sample ->
                            viewModel.onQueryChange(sample)
                            focusManager.clearFocus()
                        },
                    )
                }

                is SearchUiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = KinoAccent,
                            strokeWidth = 3.dp,
                        )
                    }
                }

                is SearchUiState.Empty -> {
                    EmptySearchContent(query = state.query)
                }

                is SearchUiState.Error -> {
                    ErrorSearchContent(
                        message = state.message,
                        onRetry = viewModel::retry,
                    )
                }

                is SearchUiState.Success -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 140.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("search_results_grid"),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(
                            items = state.items,
                            key = { it.id },
                        ) { item ->
                            MovieGridCard(
                                item = item,
                                isInWatchlist = item.id in watchlistIds,
                                onClick = {
                                    focusManager.clearFocus()
                                    onMovieClick(item)
                                },
                                onToggleWatchlist = {
                                    viewModel.toggleWatchlist(item)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchTopHeader(
    watchlistCount: Int,
    onWatchlistClick: () -> Unit,
    onAboutClick: () -> Unit,
    onDiagnosticsClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(KinoAccent),
            )
            Text(
                text = "KinoKino",
                style = MaterialTheme.typography.headlineMedium,
                color = KinoTextPrimary,
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onWatchlistClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("watchlist_button"),
            ) {
                BadgedBox(
                    badge = {
                        if (watchlistCount > 0) {
                            Badge(
                                containerColor = KinoAccent,
                                contentColor = KinoTextPrimary,
                            ) {
                                Text(
                                    text = if (watchlistCount > 99) "99+" else watchlistCount.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Bookmarks,
                        contentDescription = stringResource(R.string.watchlist_title),
                        tint = if (watchlistCount > 0) KinoAccent else KinoTextSecondary,
                    )
                }
            }
            if (BuildConfig.DEBUG) {
                IconButton(
                    onClick = onDiagnosticsClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("diagnostics_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BugReport,
                        contentDescription = stringResource(R.string.diagnostics_cd),
                        tint = KinoTextSecondary,
                    )
                }
            }
            IconButton(
                onClick = onAboutClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("about_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = stringResource(R.string.about_cd),
                    tint = KinoTextSecondary,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IdleSearchContent(
    onQuickQuery: (String) -> Unit,
) {
    val suggestions = listOf("Большой куш", "Интерстеллар", "Начало", "Матрица", "Дюна")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = KinoSurface),
            border = BorderStroke(1.dp, KinoOutline),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_cinema_backdrop),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0xD9111111),
                                    KinoSurface,
                                ),
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(20.dp),
                ) {
                    Text(
                        text = stringResource(R.string.search_hint_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = KinoTextPrimary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.search_hint_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = KinoTextSecondary,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
        ) {
            Text(
                text = "Популярные запросы",
                style = MaterialTheme.typography.labelLarge,
                color = KinoTextSecondary,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                suggestions.forEach { title ->
                    SuggestionChip(
                        onClick = { onQuickQuery(title) },
                        label = {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = KinoTextPrimary,
                            )
                        },
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = KinoSurfaceElevated,
                        ),
                        border = BorderStroke(1.dp, KinoOutline),
                        shape = RoundedCornerShape(12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptySearchContent(query: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.widthIn(max = 360.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                tint = KinoTextMuted,
                modifier = Modifier.size(56.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.search_empty_title),
                style = MaterialTheme.typography.titleLarge,
                color = KinoTextPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "По запросу «$query» ничего не найдено. ${stringResource(R.string.search_empty_subtitle)}",
                style = MaterialTheme.typography.bodyMedium,
                color = KinoTextSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ErrorSearchContent(
    message: String,
    onRetry: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.widthIn(max = 360.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.WifiOff,
                contentDescription = null,
                tint = KinoAccent,
                modifier = Modifier.size(52.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.search_error_title),
                style = MaterialTheme.typography.titleLarge,
                color = KinoTextPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = KinoTextSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(
                    containerColor = KinoAccent,
                    contentColor = KinoTextPrimary,
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("search_retry_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.retry_button))
            }
        }
    }
}


