package io.github.yovirto.kinokino.ui.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.graphics.Rect as AndroidRect
import android.os.Build
import android.util.Rational
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAndroidRectF
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.graphics.toRect
import androidx.core.util.Consumer
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yovirto.kinokino.R
import io.github.yovirto.kinokino.data.model.MovieItem
import io.github.yovirto.kinokino.data.network.MirrorUrlBuilder
import io.github.yovirto.kinokino.data.watchlist.WatchlistRepository
import io.github.yovirto.kinokino.gecko.GeckoManager
import io.github.yovirto.kinokino.ui.theme.KinoAccent
import io.github.yovirto.kinokino.ui.theme.KinoBackground
import io.github.yovirto.kinokino.ui.theme.KinoOutline
import io.github.yovirto.kinokino.ui.theme.KinoSurface
import io.github.yovirto.kinokino.ui.theme.KinoTextPrimary
import io.github.yovirto.kinokino.ui.theme.KinoTextSecondary
import kotlinx.coroutines.delay
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebRequestError

private val PlayerHeaderRowHeight = 52.dp
private val PlayerHeaderBottomHeight = 3.dp
private const val HEADER_AUTO_HIDE_DELAY_MS = 3_000L

private class ReloadHandle {
    var action: (() -> Unit)? = null
}

@Composable
fun PlayerScreen(
    kpId: Long,
    initialMediaType: String,
    movieTitle: String,
    geckoManager: GeckoManager,
    watchlistRepository: WatchlistRepository,
    onNavigateBack: () -> Unit,
    movieYear: Int? = null,
    movieRating: Double? = null,
    moviePosterUrl: String? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context) { context.findComponentActivity() }
    val isPipSupported = remember(context) {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }
    val runtime = remember(geckoManager) {
        geckoManager.initializeRuntime()
        geckoManager.runtime
    }

    val normalizedInitialType = remember(initialMediaType) {
        MirrorUrlBuilder.normalizeMediaType(initialMediaType)
    }

    val watchlistItems by watchlistRepository.items.collectAsStateWithLifecycle()
    val isInWatchlist = watchlistItems.any { it.id == kpId }
    val showWatchlistButton = kpId > 0L && movieTitle.isNotBlank()
    val onToggleWatchlist: () -> Unit = {
        if (isInWatchlist) {
            watchlistRepository.remove(kpId)
        } else if (showWatchlistButton) {
            watchlistRepository.add(
                MovieItem(
                    id = kpId,
                    title = movieTitle,
                    year = movieYear,
                    rating = movieRating,
                    posterUrl = moviePosterUrl,
                    mediaType = normalizedInitialType,
                )
            )
        }
    }

    var canGoBack by remember(kpId, normalizedInitialType) { mutableStateOf(false) }
    var siteFullScreen by remember(kpId, normalizedInitialType) { mutableStateOf(false) }
    var manualFullScreen by remember(kpId, normalizedInitialType) { mutableStateOf(false) }
    var isInPipMode by remember {
        mutableStateOf(activity?.isInPictureInPictureMode == true)
    }
    var loadProgress by remember(kpId, normalizedInitialType) { mutableIntStateOf(0) }
    var isLoading by remember(kpId, normalizedInitialType) { mutableStateOf(true) }
    var hasLoadError by remember(kpId, normalizedInitialType) { mutableStateOf(false) }
    var playerSourceRect by remember { mutableStateOf<AndroidRect?>(null) }
    var headerVisible by remember(kpId, normalizedInitialType) { mutableStateOf(true) }
    var headerRevealTick by remember(kpId, normalizedInitialType) { mutableIntStateOf(0) }

    val isFullScreen = siteFullScreen || manualFullScreen

    val session = remember(runtime, kpId, normalizedInitialType) {
        if (runtime != null) GeckoSession() else null
    }

    val reloadHandle = remember(session, runtime, kpId, normalizedInitialType) {
        ReloadHandle()
    }

    val handleBack = {
        val activeSession = session
        when {
            isFullScreen -> {
                manualFullScreen = false
                if (activeSession != null && siteFullScreen) {
                    activeSession.exitFullScreen()
                } else {
                    siteFullScreen = false
                }
            }

            activeSession != null && canGoBack -> activeSession.goBack()
            else -> onNavigateBack()
        }
    }

    BackHandler(onBack = handleBack)

    LaunchedEffect(activity, isFullScreen) {
        val act = activity ?: return@LaunchedEffect
        act.requestedOrientation = if (isFullScreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        setImmersiveMode(act, view, isFullScreen)
    }

    DisposableEffect(activity) {
        val act = activity ?: return@DisposableEffect onDispose {}
        val listener = Consumer<PictureInPictureModeChangedInfo> { info ->
            isInPipMode = info.isInPictureInPictureMode
        }
        act.addOnPictureInPictureModeChangedListener(listener)
        onDispose {
            act.removeOnPictureInPictureModeChangedListener(listener)
        }
    }

    val shouldAllowPip = isPipSupported && session != null && !hasLoadError

    DisposableEffect(activity, shouldAllowPip, playerSourceRect) {
        val act = activity ?: return@DisposableEffect onDispose {}
        if (isPipSupported && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                act.setPictureInPictureParams(
                    buildPipParams(
                        sourceRect = playerSourceRect,
                        autoEnterEnabled = shouldAllowPip,
                    )
                )
            }
        }
        onDispose {
            if (isPipSupported && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching {
                    act.setPictureInPictureParams(
                        buildPipParams(
                            sourceRect = null,
                            autoEnterEnabled = false,
                        )
                    )
                }
            }
        }
    }

    DisposableEffect(activity, shouldAllowPip, playerSourceRect) {
        val act = activity ?: return@DisposableEffect onDispose {}
        if (!shouldAllowPip || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return@DisposableEffect onDispose {}
        }
        val onUserLeaveListener = Runnable {
            runCatching {
                act.enterPictureInPictureMode(
                    buildPipParams(
                        sourceRect = playerSourceRect,
                        autoEnterEnabled = false,
                    )
                )
            }
        }
        act.addOnUserLeaveHintListener(onUserLeaveListener)
        onDispose {
            act.removeOnUserLeaveHintListener(onUserLeaveListener)
        }
    }

    DisposableEffect(session, runtime, kpId, normalizedInitialType) {
        if (session == null || runtime == null || kpId <= 0L) {
            hasLoadError = true
            isLoading = false
            return@DisposableEffect onDispose {}
        }

        var disposed = false
        var currentMediaType = normalizedInitialType
        var fallbackTried = false
        var handledFailureForCurrentAttempt = false

        fun startLoad(uri: String) {
            loadProgress = 0
            isLoading = true
            hasLoadError = false
            session.loadUri(uri)
        }

        fun handleLoadFailure() {
            if (disposed || handledFailureForCurrentAttempt) return
            handledFailureForCurrentAttempt = true

            if (!fallbackTried) {
                fallbackTried = true
                currentMediaType = MirrorUrlBuilder.alternateMediaType(currentMediaType)
                handledFailureForCurrentAttempt = false
                startLoad(MirrorUrlBuilder.buildUrl(kpId, currentMediaType))
            } else {
                isLoading = false
                hasLoadError = true
                siteFullScreen = false
                manualFullScreen = false
            }
        }

        reloadHandle.action = {
            if (!disposed) {
                handledFailureForCurrentAttempt = false
                if (hasLoadError) {
                    fallbackTried = false
                    currentMediaType = normalizedInitialType
                    startLoad(MirrorUrlBuilder.buildUrl(kpId, currentMediaType))
                } else {
                    loadProgress = 0
                    isLoading = true
                    hasLoadError = false
                    runCatching { session.reload() }.onFailure {
                        handledFailureForCurrentAttempt = false
                        fallbackTried = false
                        currentMediaType = normalizedInitialType
                        startLoad(MirrorUrlBuilder.buildUrl(kpId, currentMediaType))
                    }
                }
            }
        }

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                if (disposed) return
                handledFailureForCurrentAttempt = false
                isLoading = true
                hasLoadError = false
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                if (disposed) return
                isLoading = false
                if (!success) {
                    val lastProgress = loadProgress
                    loadProgress = 0
                    if (lastProgress == 0) {
                        handleLoadFailure()
                    }
                }
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                if (disposed) return
                loadProgress = progress
            }
        }

        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onCanGoBack(session: GeckoSession, canGoBackValue: Boolean) {
                if (disposed) return
                canGoBack = canGoBackValue
            }

            override fun onLoadError(
                session: GeckoSession,
                uri: String?,
                error: WebRequestError,
            ): GeckoResult<String>? {
                handleLoadFailure()
                return null
            }
        }

        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
                if (disposed) return
                siteFullScreen = fullScreen
            }
        }

        session.permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onContentPermissionRequest(
                session: GeckoSession,
                perm: GeckoSession.PermissionDelegate.ContentPermission,
            ): GeckoResult<Int>? {
                return when (perm.permission) {
                    GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE,
                    GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE -> {
                        GeckoResult.fromValue(
                            GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                        )
                    }

                    else -> super.onContentPermissionRequest(session, perm)
                }
            }
        }

        val initialUrl = MirrorUrlBuilder.buildUrl(kpId, currentMediaType)
        session.open(runtime)
        startLoad(initialUrl)

        onDispose {
            disposed = true
            reloadHandle.action = null
            activity?.let { act ->
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                setImmersiveMode(act, view, false)
            }
            session.close()
        }
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val density = LocalDensity.current
    val showChrome = !isFullScreen && !isInPipMode

    val headerInsets = WindowInsets.statusBars.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    )
    val viewportInsets = if (showChrome) {
        WindowInsets.navigationBars.union(
            WindowInsets.displayCutout.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
        )
    } else {
        WindowInsets(0, 0, 0, 0)
    }

    val headerStatusBarHeight = with(density) { headerInsets.getTop(this).toDp() }
    val contentTopPadding = if (showChrome && !isLandscape) {
        headerStatusBarHeight + PlayerHeaderRowHeight + PlayerHeaderBottomHeight
    } else {
        0.dp
    }

    LaunchedEffect(isLandscape, showChrome) {
        if (showChrome) {
            headerVisible = true
            headerRevealTick++
        }
    }

    LaunchedEffect(
        isLandscape,
        showChrome,
        headerVisible,
        headerRevealTick,
        isLoading,
        hasLoadError,
    ) {
        if (isLandscape && showChrome && headerVisible && !isLoading && !hasLoadError) {
            delay(HEADER_AUTO_HIDE_DELAY_MS)
            headerVisible = false
        }
    }

    val enterPip: () -> Unit = {
        activity?.let { act ->
            runCatching {
                act.enterPictureInPictureMode(
                    buildPipParams(
                        sourceRect = playerSourceRect,
                        autoEnterEnabled = shouldAllowPip,
                    )
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = contentTopPadding)
                .windowInsetsPadding(viewportInsets),
        ) {
            if (session != null) {
                AndroidView(
                    factory = { ctx ->
                        GeckoView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            setBackgroundColor(AndroidColor.BLACK)
                            setSession(session)
                        }
                    },
                    update = { geckoView ->
                        if (geckoView.session !== session) {
                            geckoView.setSession(session)
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coordinates ->
                            val bounds = coordinates.boundsInWindow()
                            if (bounds.width > 0f && bounds.height > 0f) {
                                playerSourceRect = bounds.toAndroidRectF().toRect()
                            }
                        }
                        .testTag("gecko_player_view"),
                )
            }

            if (hasLoadError) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(KinoBackground)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.widthIn(max = 360.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = KinoAccent,
                            modifier = Modifier.size(56.dp),
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.player_error_message),
                            style = MaterialTheme.typography.titleLarge,
                            color = KinoTextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = onNavigateBack,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KinoAccent,
                                contentColor = KinoTextPrimary,
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("player_error_back_button"),
                        ) {
                            Text(stringResource(R.string.player_back_to_search))
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showChrome && headerVisible,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
        ) {
            PlayerHeader(
                title = movieTitle,
                isOverlay = isLandscape,
                showWatchlistButton = showWatchlistButton,
                isInWatchlist = isInWatchlist,
                showPipButton = shouldAllowPip,
                showRefreshButton = session != null,
                showFullscreenButton = session != null && !hasLoadError,
                showProgress = (isLoading || loadProgress in 1..99) && !hasLoadError,
                progress = loadProgress,
                insets = headerInsets,
                onBackClick = handleBack,
                onWatchlistClick = onToggleWatchlist,
                onRefreshClick = { reloadHandle.action?.invoke() },
                onFullscreenClick = { manualFullScreen = true },
                onPipClick = enterPip,
            )
        }

        if (isLandscape && showChrome && !headerVisible) {
            IconButton(
                onClick = {
                    headerVisible = true
                    headerRevealTick++
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(headerInsets)
                    .padding(top = 4.dp)
                    .background(Color(0x99000000), CircleShape)
                    .testTag("player_header_reveal_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.player_show_controls_cd),
                    tint = KinoTextPrimary,
                )
            }
        }
    }
}

@Composable
private fun PlayerHeader(
    title: String,
    isOverlay: Boolean,
    showWatchlistButton: Boolean,
    isInWatchlist: Boolean,
    showPipButton: Boolean,
    showRefreshButton: Boolean,
    showFullscreenButton: Boolean,
    showProgress: Boolean,
    progress: Int,
    insets: WindowInsets,
    onBackClick: () -> Unit,
    onWatchlistClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onFullscreenClick: () -> Unit,
    onPipClick: () -> Unit,
) {
    Surface(
        color = if (isOverlay) KinoSurface.copy(alpha = 0.88f) else KinoSurface,
        contentColor = KinoTextPrimary,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(insets)
                    .height(PlayerHeaderRowHeight)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back_cd),
                        tint = KinoTextPrimary,
                    )
                }

                Text(
                    text = title.ifBlank { stringResource(R.string.app_name) },
                    style = MaterialTheme.typography.titleMedium,
                    color = KinoTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                        .testTag("player_title_text"),
                )

                if (showWatchlistButton) {
                    IconButton(
                        onClick = onWatchlistClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("player_watchlist_button"),
                    ) {
                        Icon(
                            imageVector = if (isInWatchlist) {
                                Icons.Rounded.Bookmark
                            } else {
                                Icons.Rounded.BookmarkBorder
                            },
                            contentDescription = stringResource(
                                if (isInWatchlist) {
                                    R.string.watchlist_remove_cd
                                } else {
                                    R.string.watchlist_add_cd
                                },
                            ),
                            tint = if (isInWatchlist) KinoAccent else KinoTextSecondary,
                        )
                    }
                }

                if (showRefreshButton) {
                    IconButton(
                        onClick = onRefreshClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("player_refresh_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.player_refresh_cd),
                            tint = KinoTextSecondary,
                        )
                    }
                }

                if (showFullscreenButton) {
                    IconButton(
                        onClick = onFullscreenClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("player_fullscreen_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = stringResource(R.string.player_fullscreen_cd),
                            tint = KinoTextSecondary,
                        )
                    }
                }

                if (showPipButton) {
                    IconButton(
                        onClick = onPipClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("player_pip_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureInPictureAlt,
                            contentDescription = stringResource(R.string.player_pip_cd),
                            tint = KinoTextSecondary,
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PlayerHeaderBottomHeight),
                contentAlignment = Alignment.Center,
            ) {
                if (showProgress) {
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0, 100) / 100f },
                        color = KinoAccent,
                        trackColor = KinoOutline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(PlayerHeaderBottomHeight)
                            .testTag("player_progress_indicator"),
                    )
                } else {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = KinoOutline,
                    )
                }
            }
        }
    }
}

private fun buildPipParams(
    sourceRect: AndroidRect?,
    autoEnterEnabled: Boolean,
): PictureInPictureParams {
    val builder = PictureInPictureParams.Builder()
        .setAspectRatio(Rational(16, 9))
    if (sourceRect != null && !sourceRect.isEmpty) {
        builder.setSourceRectHint(sourceRect)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        builder.setAutoEnterEnabled(autoEnterEnabled)
    }
    return builder.build()
}

private fun setImmersiveMode(
    activity: Activity,
    view: android.view.View,
    enabled: Boolean,
) {
    val window = activity.window ?: return
    val controller = WindowCompat.getInsetsController(window, view)
    if (enabled) {
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    } else {
        controller.show(WindowInsetsCompat.Type.systemBars())
    }
}

private tailrec fun Context.findComponentActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findComponentActivity()
    else -> null
}
