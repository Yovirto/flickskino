package com.example.ui.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.graphics.Rect as AndroidRect
import android.os.Build
import android.util.Rational
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.platform.LocalContext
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
import com.example.R
import com.example.data.network.MirrorUrlBuilder
import com.example.gecko.DetectedStream
import com.example.gecko.GeckoManager
import com.example.ui.theme.KinoAccent
import com.example.ui.theme.KinoAccentSoft
import com.example.ui.theme.KinoBackground
import com.example.ui.theme.KinoOutline
import com.example.ui.theme.KinoSurface
import com.example.ui.theme.KinoTextPrimary
import com.example.ui.theme.KinoTextSecondary
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebRequestError

@Composable
fun PlayerScreen(
    kpId: Long,
    initialMediaType: String,
    movieTitle: String,
    geckoManager: GeckoManager,
    onNavigateBack: () -> Unit,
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

    val detectedStream by geckoManager.detectedStream.collectAsStateWithLifecycle()

    var canGoBack by remember(kpId, normalizedInitialType) { mutableStateOf(false) }
    var webFullScreen by remember(kpId, normalizedInitialType) { mutableStateOf(false) }
    var nativeFullScreen by remember(kpId, normalizedInitialType) { mutableStateOf(false) }
    var isInPipMode by remember {
        mutableStateOf(activity?.isInPictureInPictureMode == true)
    }
    var loadProgress by remember(kpId, normalizedInitialType) { mutableIntStateOf(0) }
    var isLoading by remember(kpId, normalizedInitialType) { mutableStateOf(true) }
    var hasLoadError by remember(kpId, normalizedInitialType) { mutableStateOf(false) }
    var playerSourceRect by remember { mutableStateOf<AndroidRect?>(null) }
    var pipAspectRatio by remember(kpId, normalizedInitialType) { mutableStateOf(Rational(16, 9)) }

    var isNativeMode by remember(kpId, normalizedInitialType) { mutableStateOf(false) }
    var activeStream by remember(kpId, normalizedInitialType) { mutableStateOf<DetectedStream?>(null) }
    var dismissedStreamUrl by remember(kpId, normalizedInitialType) { mutableStateOf<String?>(null) }
    var failedStreamUrls by remember(kpId, normalizedInitialType) { mutableStateOf(emptySet<String>()) }

    val session = remember(runtime, kpId, normalizedInitialType) {
        if (runtime != null) GeckoSession() else null
    }

    val effectiveFullScreen = if (isNativeMode) nativeFullScreen else webFullScreen

    val handleBack = {
        val activeSession = session
        when {
            isNativeMode && nativeFullScreen -> {
                nativeFullScreen = false
            }

            isNativeMode -> {
                onNavigateBack()
            }

            activeSession != null && webFullScreen -> {
                activeSession.exitFullScreen()
            }

            activeSession != null && canGoBack -> {
                activeSession.goBack()
            }

            else -> {
                onNavigateBack()
            }
        }
    }

    BackHandler(onBack = handleBack)

    // Automatically switch to Media3 ExoPlayer when GeckoView intercepts a playable stream
    LaunchedEffect(detectedStream, failedStreamUrls, dismissedStreamUrl, hasLoadError) {
        val candidate = detectedStream ?: return@LaunchedEffect
        if (hasLoadError) return@LaunchedEffect
        if (candidate.url in failedStreamUrls) return@LaunchedEffect
        if (candidate.url == dismissedStreamUrl) return@LaunchedEffect

        val shouldCarryFullScreen = webFullScreen
        if (shouldCarryFullScreen) {
            nativeFullScreen = true
            session?.exitFullScreen()
        }
        activeStream = candidate
        isNativeMode = true
        geckoManager.pauseWebMedia()
    }

    // Apply orientation and immersive system bar state consistently across web and native modes
    LaunchedEffect(activity, effectiveFullScreen) {
        val act = activity ?: return@LaunchedEffect
        act.requestedOrientation = if (effectiveFullScreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        setImmersiveMode(act, view, effectiveFullScreen)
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

    DisposableEffect(activity, shouldAllowPip, playerSourceRect, pipAspectRatio) {
        val act = activity ?: return@DisposableEffect onDispose {}
        if (isPipSupported && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                act.setPictureInPictureParams(
                    buildPipParams(
                        sourceRect = playerSourceRect,
                        aspectRatio = pipAspectRatio,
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
                            aspectRatio = Rational(16, 9),
                            autoEnterEnabled = false,
                        )
                    )
                }
            }
        }
    }

    DisposableEffect(activity, shouldAllowPip, playerSourceRect, pipAspectRatio) {
        val act = activity ?: return@DisposableEffect onDispose {}
        if (!shouldAllowPip || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return@DisposableEffect onDispose {}
        }
        val onUserLeaveListener = Runnable {
            runCatching {
                act.enterPictureInPictureMode(
                    buildPipParams(
                        sourceRect = playerSourceRect,
                        aspectRatio = pipAspectRatio,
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
        geckoManager.clearDetectedStream()

        if (session == null || runtime == null || kpId <= 0L) {
            hasLoadError = true
            isLoading = false
            return@DisposableEffect onDispose {
                geckoManager.clearDetectedStream()
            }
        }

        var disposed = false
        var currentMediaType = normalizedInitialType
        var fallbackTried = false
        var handledFailureForCurrentAttempt = false

        fun handleLoadFailure() {
            if (disposed || handledFailureForCurrentAttempt) return
            handledFailureForCurrentAttempt = true

            if (!fallbackTried) {
                fallbackTried = true
                currentMediaType = MirrorUrlBuilder.alternateMediaType(currentMediaType)
                val fallbackUrl = MirrorUrlBuilder.buildUrl(kpId, currentMediaType)
                handledFailureForCurrentAttempt = false
                loadProgress = 0
                isLoading = true
                hasLoadError = false
                session.loadUri(fallbackUrl)
            } else {
                isLoading = false
                hasLoadError = true
                isNativeMode = false
                webFullScreen = false
                nativeFullScreen = false
            }
        }

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                if (disposed) return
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
                webFullScreen = fullScreen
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
        session.loadUri(initialUrl)

        onDispose {
            disposed = true
            geckoManager.clearDetectedStream()
            activity?.let { act ->
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                setImmersiveMode(act, view, false)
            }
            session.close()
        }
    }

    val enterPip: () -> Unit = {
        activity?.let { act ->
            runCatching {
                act.enterPictureInPictureMode(
                    buildPipParams(
                        sourceRect = playerSourceRect,
                        aspectRatio = pipAspectRatio,
                        autoEnterEnabled = shouldAllowPip,
                    )
                )
            }
        }
    }

    val canReturnToNative = !isNativeMode &&
        activeStream != null &&
        activeStream?.url !in failedStreamUrls &&
        !hasLoadError

    val showWebChrome = !isNativeMode && !webFullScreen && !isInPipMode
    val headerInsets = WindowInsets.statusBars.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    )
    val webViewportInsets = if (showWebChrome) {
        WindowInsets.navigationBars.union(
            WindowInsets.displayCutout.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
        )
    } else {
        WindowInsets(0, 0, 0, 0)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // Keep GeckoView session alive (hidden via View.GONE when native ExoPlayer is active)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            AnimatedVisibility(
                visible = showWebChrome,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                PlayerCompactHeader(
                    title = movieTitle,
                    showPipButton = shouldAllowPip,
                    showReturnToNativeButton = canReturnToNative,
                    showProgress = (isLoading || loadProgress in 1..99) && !hasLoadError,
                    progress = loadProgress,
                    insets = headerInsets,
                    onBackClick = handleBack,
                    onReturnToNativeClick = {
                        dismissedStreamUrl = null
                        isNativeMode = true
                        geckoManager.pauseWebMedia()
                    },
                    onPipClick = enterPip,
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color.Black)
                    .windowInsetsPadding(webViewportInsets),
            ) {
                if (session != null && !hasLoadError) {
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
                            geckoView.visibility = if (isNativeMode) View.GONE else View.VISIBLE
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { coordinates ->
                                if (!isNativeMode) {
                                    val bounds = coordinates.boundsInWindow()
                                    if (bounds.width > 0f && bounds.height > 0f) {
                                        playerSourceRect = bounds.toAndroidRectF().toRect()
                                    }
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
        }

        // Open-source Media3 ExoPlayer overlay when stream is active
        val currentNativeStream = activeStream
        if (isNativeMode && currentNativeStream != null && !hasLoadError) {
            NativeExoPlayerView(
                stream = currentNativeStream,
                movieTitle = movieTitle,
                activity = activity,
                isFullScreen = nativeFullScreen,
                isInPipMode = isInPipMode,
                isPipSupported = isPipSupported,
                onBackClick = handleBack,
                onSwitchToWebClick = {
                    dismissedStreamUrl = currentNativeStream.url
                    nativeFullScreen = false
                    isNativeMode = false
                },
                onToggleFullScreen = {
                    nativeFullScreen = !nativeFullScreen
                },
                onPipClick = enterPip,
                onVideoSizeChanged = { width, height ->
                    pipAspectRatio = clampPipAspectRatio(width, height)
                },
                onSourceRectChanged = { rect ->
                    playerSourceRect = rect
                },
                onPlaybackError = {
                    failedStreamUrls = failedStreamUrls + currentNativeStream.url
                    nativeFullScreen = false
                    isNativeMode = false
                    Toast.makeText(
                        context,
                        context.getString(R.string.player_fallback_to_web_toast),
                        Toast.LENGTH_SHORT,
                    ).show()
                },
            )
        }
    }
}

@Composable
private fun PlayerCompactHeader(
    title: String,
    showPipButton: Boolean,
    showReturnToNativeButton: Boolean,
    showProgress: Boolean,
    progress: Int,
    insets: WindowInsets,
    onBackClick: () -> Unit,
    onReturnToNativeClick: () -> Unit,
    onPipClick: () -> Unit,
) {
    Surface(
        color = KinoSurface,
        contentColor = KinoTextPrimary,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(insets)
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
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

                if (showReturnToNativeButton) {
                    Surface(
                        onClick = onReturnToNativeClick,
                        color = KinoAccentSoft,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, KinoAccent),
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("player_return_to_native_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = KinoTextPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.player_return_to_native),
                                style = MaterialTheme.typography.labelMedium,
                                color = KinoTextPrimary,
                            )
                        }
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

            if (showProgress) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0, 100) / 100f },
                    color = KinoAccent,
                    trackColor = KinoOutline,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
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

private fun clampPipAspectRatio(width: Int, height: Int): Rational {
    if (width <= 0 || height <= 0) return Rational(16, 9)
    val ratio = width.toDouble() / height.toDouble()
    return when {
        ratio > 2.35 -> Rational(235, 100)
        ratio < (1.0 / 2.35) -> Rational(100, 235)
        else -> Rational(width, height)
    }
}

private fun buildPipParams(
    sourceRect: AndroidRect?,
    aspectRatio: Rational,
    autoEnterEnabled: Boolean,
): PictureInPictureParams {
    val builder = PictureInPictureParams.Builder()
        .setAspectRatio(aspectRatio)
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
