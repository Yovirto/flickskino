package com.example.ui.player

import android.app.Activity
import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.Rect as AndroidRect
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import android.view.ViewGroup
import android.view.WindowManager
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAndroidRectF
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.toRect
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.network.NetworkConfig
import com.example.gecko.DetectedStream
import com.example.ui.theme.KinoAccent
import com.example.ui.theme.KinoOutline
import com.example.ui.theme.KinoTextPrimary
import com.example.ui.theme.KinoTextSecondary
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

private sealed interface GestureHudState {
    data class Brightness(val percent: Int) : GestureHudState
    data class Volume(val percent: Int) : GestureHudState
}

@OptIn(UnstableApi::class)
@Composable
fun NativeExoPlayerView(
    stream: DetectedStream,
    movieTitle: String,
    activity: Activity?,
    isFullScreen: Boolean,
    isInPipMode: Boolean,
    isPipSupported: Boolean,
    onBackClick: () -> Unit,
    onSwitchToWebClick: () -> Unit,
    onToggleFullScreen: () -> Unit,
    onPipClick: () -> Unit,
    onVideoSizeChanged: (width: Int, height: Int) -> Unit,
    onSourceRectChanged: (AndroidRect) -> Unit,
    onPlaybackError: (String) -> Unit,
) {
    val context = LocalContext.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    var isPlaying by remember(stream.url) { mutableStateOf(true) }
    var isBuffering by remember(stream.url) { mutableStateOf(true) }
    var currentPositionMs by remember(stream.url) { mutableLongStateOf(0L) }
    var durationMs by remember(stream.url) { mutableLongStateOf(0L) }
    var isSeeking by remember { mutableStateOf(false) }
    var seekPreviewMs by remember { mutableLongStateOf(0L) }

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var unlockHintVisible by remember { mutableStateOf(false) }
    var isZoomed by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var playbackSpeed by remember(stream.url) { mutableFloatStateOf(1.0f) }
    var tracksSnapshot by remember(stream.url) { mutableStateOf(ExoTracksSnapshot()) }

    var containerWidthPx by remember { mutableIntStateOf(1) }
    var containerHeightPx by remember { mutableIntStateOf(1) }
    var gestureHud by remember { mutableStateOf<GestureHudState?>(null) }
    var doubleTapSeekDelta by remember { mutableIntStateOf(0) }
    var doubleTapCounter by remember { mutableIntStateOf(0) }

    val okHttpClient = remember {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    val exoPlayer = remember(stream.url) {
        val headers = LinkedHashMap<String, String>()
        stream.headers.forEach { (k, v) ->
            if (k.isNotBlank() && v.isNotBlank()) headers[k] = v
        }
        val hasUserAgent = headers.keys.any { it.equals("User-Agent", ignoreCase = true) }
        val userAgent = headers.entries.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value
            ?: NetworkConfig.MOBILE_USER_AGENT
        if (!hasUserAgent) {
            headers["User-Agent"] = userAgent
        }

        val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent(userAgent)
            .setDefaultRequestProperties(headers)

        val subtitleConfigs = stream.subtitles.map { sub ->
            val subMime = when {
                sub.url.lowercase().contains(".srt") -> MimeTypes.APPLICATION_SUBRIP
                sub.url.lowercase().contains(".ass") || sub.url.lowercase().contains(".ssa") -> MimeTypes.TEXT_SSA
                else -> MimeTypes.TEXT_VTT
            }
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                .setMimeType(subMime)
                .setLanguage(sub.language)
                .setLabel(sub.label)
                .build()
        }

        val mediaItem = MediaItem.Builder()
            .setUri(stream.url)
            .setMimeType(stream.mimeType)
            .setSubtitleConfigurations(subtitleConfigs)
            .build()

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .apply {
                setMediaItem(mediaItem)
                playWhenReady = true
                prepare()
            }
    }

    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    tracksSnapshot = ExoTrackMapper.extractSnapshot(exoPlayer)
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                tracksSnapshot = ExoTrackMapper.extractSnapshot(exoPlayer)
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    onVideoSizeChanged(videoSize.width, videoSize.height)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                onPlaybackError(error.localizedMessage ?: error.errorCodeName)
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer, isPlaying, isSeeking) {
        while (true) {
            if (!isSeeking) {
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration
                if (dur > 0L) durationMs = dur
            }
            delay(250L)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, showSettingsSheet, isLocked) {
        if (controlsVisible && isPlaying && !showSettingsSheet && !isLocked) {
            delay(3500L)
            controlsVisible = false
        }
    }

    LaunchedEffect(unlockHintVisible, isLocked) {
        if (unlockHintVisible && isLocked) {
            delay(2800L)
            unlockHintVisible = false
        }
    }

    LaunchedEffect(doubleTapCounter) {
        if (doubleTapCounter > 0) {
            delay(750L)
            doubleTapSeekDelta = 0
        }
    }

    val topInsets = if (isInPipMode) {
        WindowInsets(0, 0, 0, 0)
    } else {
        WindowInsets.statusBars.union(
            WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
        )
    }
    val bottomInsets = if (isInPipMode) {
        WindowInsets(0, 0, 0, 0)
    } else {
        WindowInsets.navigationBars.union(
            WindowInsets.displayCutout.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { size ->
                containerWidthPx = size.width.coerceAtLeast(1)
                containerHeightPx = size.height.coerceAtLeast(1)
            }
            .onGloballyPositioned { coordinates ->
                val bounds = coordinates.boundsInWindow()
                if (bounds.width > 0f && bounds.height > 0f) {
                    onSourceRectChanged(bounds.toAndroidRectF().toRect())
                }
            }
            .pointerInput(isLocked, isInPipMode) {
                if (isInPipMode) return@pointerInput
                detectTapGestures(
                    onTap = {
                        if (isLocked) {
                            unlockHintVisible = !unlockHintVisible
                        } else {
                            controlsVisible = !controlsVisible
                        }
                    },
                    onDoubleTap = { offset ->
                        if (isLocked) return@detectTapGestures
                        val width = containerWidthPx.toFloat()
                        when {
                            offset.x < width * 0.42f -> {
                                val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                exoPlayer.seekTo(target)
                                currentPositionMs = target
                                doubleTapSeekDelta = -10
                                doubleTapCounter++
                            }

                            offset.x > width * 0.58f -> {
                                val maxDur = exoPlayer.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                                val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(maxDur)
                                exoPlayer.seekTo(target)
                                currentPositionMs = target
                                doubleTapSeekDelta = 10
                                doubleTapCounter++
                            }

                            else -> {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            }
                        }
                    },
                )
            }
            .pointerInput(isLocked, isInPipMode, activity, audioManager) {
                if (isLocked || isInPipMode) return@pointerInput
                var isLeftSide = true
                var currentBrightness = 0.5f
                var volumeFloat = 0f
                var maxVolume = 15

                detectVerticalDragGestures(
                    onDragStart = { startOffset ->
                        isLeftSide = startOffset.x < containerWidthPx * 0.5f
                        if (isLeftSide) {
                            currentBrightness = readWindowBrightness(activity, context)
                        } else if (audioManager != null) {
                            maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                .coerceAtLeast(1)
                            volumeFloat = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                        }
                    },
                    onVerticalDrag = { _, dragAmount ->
                        val deltaRatio = -dragAmount / containerHeightPx.toFloat()
                        if (isLeftSide) {
                            currentBrightness = (currentBrightness + deltaRatio * 1.35f)
                                .coerceIn(0.02f, 1.0f)
                            activity?.window?.let { w ->
                                val lp = w.attributes
                                lp.screenBrightness = currentBrightness
                                w.attributes = lp
                            }
                            gestureHud = GestureHudState.Brightness(
                                percent = (currentBrightness * 100f).roundToInt().coerceIn(0, 100)
                            )
                        } else if (audioManager != null) {
                            volumeFloat = (volumeFloat + deltaRatio * maxVolume * 1.35f)
                                .coerceIn(0f, maxVolume.toFloat())
                            val targetVol = volumeFloat.roundToInt().coerceIn(0, maxVolume)
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                            gestureHud = GestureHudState.Volume(
                                percent = ((targetVol.toFloat() / maxVolume.toFloat()) * 100f)
                                    .roundToInt()
                                    .coerceIn(0, 100)
                            )
                        }
                    },
                    onDragEnd = { gestureHud = null },
                    onDragCancel = { gestureHud = null },
                )
            },
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    setBackgroundColor(AndroidColor.BLACK)
                    subtitleView?.setStyle(
                        CaptionStyleCompat(
                            AndroidColor.WHITE,
                            AndroidColor.argb(175, 17, 17, 17),
                            AndroidColor.TRANSPARENT,
                            CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                            AndroidColor.BLACK,
                            null,
                        )
                    )
                    player = exoPlayer
                }
            },
            update = { playerView ->
                if (playerView.player !== exoPlayer) {
                    playerView.player = exoPlayer
                }
                playerView.resizeMode = if (isZoomed) {
                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                } else {
                    AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .testTag("native_exo_player_view"),
        )

        if (isBuffering && !isInPipMode) {
            CircularProgressIndicator(
                color = KinoAccent,
                strokeWidth = 3.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(44.dp),
            )
        }

        AnimatedVisibility(
            visible = doubleTapSeekDelta != 0 && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(if (doubleTapSeekDelta < 0) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(horizontal = 36.dp),
        ) {
            Surface(
                color = Color(0xBB111111),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, KinoOutline),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = if (doubleTapSeekDelta < 0) {
                            Icons.Rounded.Replay10
                        } else {
                            Icons.Rounded.Forward10
                        },
                        contentDescription = null,
                        tint = KinoTextPrimary,
                    )
                    Text(
                        text = if (doubleTapSeekDelta < 0) "-10 сек" else "+10 сек",
                        style = MaterialTheme.typography.labelLarge,
                        color = KinoTextPrimary,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = gestureHud != null && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 48.dp),
        ) {
            gestureHud?.let { hud ->
                Surface(
                    color = Color(0xCC111111),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, KinoOutline),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val icon = when (hud) {
                            is GestureHudState.Brightness -> Icons.Rounded.BrightnessHigh
                            is GestureHudState.Volume -> if (hud.percent == 0) {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            }
                        }
                        val pct = when (hud) {
                            is GestureHudState.Brightness -> hud.percent
                            is GestureHudState.Volume -> hud.percent
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = KinoAccent,
                        )
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = MonoFontFamily,
                            color = KinoTextPrimary,
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !isInPipMode && !isLocked && controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top gradient bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xD9111111), Color.Transparent),
                            )
                        )
                        .windowInsetsPadding(topInsets)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("exo_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back_cd),
                            tint = KinoTextPrimary,
                        )
                    }

                    Text(
                        text = movieTitle.ifBlank { stringResource(R.string.app_name) },
                        style = MaterialTheme.typography.titleMedium,
                        color = KinoTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp),
                    )

                    Surface(
                        onClick = onSwitchToWebClick,
                        color = Color(0x99222229),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, KinoOutline),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("exo_web_mode_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                tint = KinoTextPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.player_web_mode_button),
                                style = MaterialTheme.typography.labelMedium,
                                color = KinoTextPrimary,
                            )
                        }
                    }

                    if (isPipSupported) {
                        IconButton(
                            onClick = onPipClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("exo_pip_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureInPictureAlt,
                                contentDescription = stringResource(R.string.player_pip_cd),
                                tint = KinoTextPrimary,
                            )
                        }
                    }
                }

                // Center playback buttons
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                ) {
                    Surface(
                        onClick = {
                            val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                            exoPlayer.seekTo(target)
                            currentPositionMs = target
                        },
                        color = Color(0x88111111),
                        shape = CircleShape,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Replay10,
                            contentDescription = stringResource(R.string.player_seek_back_cd),
                            tint = KinoTextPrimary,
                            modifier = Modifier
                                .padding(12.dp)
                                .size(28.dp),
                        )
                    }

                    if (!isBuffering) {
                        Surface(
                            onClick = {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            },
                            color = Color(0xBB111111),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, KinoOutline),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("exo_play_pause_button"),
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(
                                    if (isPlaying) R.string.player_pause_cd else R.string.player_play_cd
                                ),
                                tint = KinoTextPrimary,
                                modifier = Modifier
                                    .padding(16.dp)
                                    .size(36.dp),
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.size(68.dp))
                    }

                    Surface(
                        onClick = {
                            val maxDur = exoPlayer.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                            val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(maxDur)
                            exoPlayer.seekTo(target)
                            currentPositionMs = target
                        },
                        color = Color(0x88111111),
                        shape = CircleShape,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Forward10,
                            contentDescription = stringResource(R.string.player_seek_forward_cd),
                            tint = KinoTextPrimary,
                            modifier = Modifier
                                .padding(12.dp)
                                .size(28.dp),
                        )
                    }
                }

                // Bottom seekbar and action bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0xE6111111)),
                            )
                        )
                        .windowInsetsPadding(bottomInsets)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    val displayedPos = if (isSeeking) seekPreviewMs else currentPositionMs
                    val maxSlider = durationMs.coerceAtLeast(1L).toFloat()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = formatMediaTimeMs(displayedPos),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = MonoFontFamily,
                            color = KinoTextPrimary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Slider(
                            value = displayedPos.toFloat().coerceIn(0f, maxSlider),
                            onValueChange = { value ->
                                isSeeking = true
                                seekPreviewMs = value.toLong()
                            },
                            onValueChangeFinished = {
                                exoPlayer.seekTo(seekPreviewMs)
                                currentPositionMs = seekPreviewMs
                                isSeeking = false
                            },
                            valueRange = 0f..maxSlider,
                            enabled = durationMs > 0L,
                            colors = SliderDefaults.colors(
                                thumbColor = KinoAccent,
                                activeTrackColor = KinoAccent,
                                inactiveTrackColor = Color(0x55EEEEEE),
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formatMediaTimeMs(durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = MonoFontFamily,
                            color = KinoTextSecondary,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    isLocked = true
                                    controlsVisible = false
                                    unlockHintVisible = true
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("exo_lock_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LockOpen,
                                    contentDescription = stringResource(R.string.player_lock_cd),
                                    tint = KinoTextPrimary,
                                )
                            }

                            Surface(
                                onClick = { showSettingsSheet = true },
                                color = Color(0x99222229),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, KinoOutline),
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Text(
                                    text = "${playbackSpeed}x",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KinoTextPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    tracksSnapshot = ExoTrackMapper.extractSnapshot(exoPlayer)
                                    showSettingsSheet = true
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("exo_settings_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = stringResource(R.string.player_settings_cd),
                                    tint = KinoTextPrimary,
                                )
                            }

                            IconButton(
                                onClick = { isZoomed = !isZoomed },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("exo_resize_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AspectRatio,
                                    contentDescription = stringResource(R.string.player_resize_cd),
                                    tint = if (isZoomed) KinoAccent else KinoTextPrimary,
                                )
                            }

                            IconButton(
                                onClick = onToggleFullScreen,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("exo_fullscreen_button"),
                            ) {
                                Icon(
                                    imageVector = if (isFullScreen) {
                                        Icons.Rounded.FullscreenExit
                                    } else {
                                        Icons.Rounded.Fullscreen
                                    },
                                    contentDescription = stringResource(R.string.player_fullscreen_cd),
                                    tint = KinoTextPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Lock mode unlock pill
        AnimatedVisibility(
            visible = isLocked && unlockHintVisible && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(bottomInsets)
                .padding(bottom = 24.dp),
        ) {
            Surface(
                onClick = {
                    isLocked = false
                    unlockHintVisible = false
                    controlsVisible = true
                },
                color = Color(0xCC18181D),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, KinoOutline),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("exo_unlock_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = KinoAccent,
                    )
                    Text(
                        text = stringResource(R.string.player_unlock_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = KinoTextPrimary,
                    )
                }
            }
        }

        if (showSettingsSheet) {
            ExoTrackSettingsSheet(
                tracksSnapshot = tracksSnapshot,
                currentSpeed = playbackSpeed,
                onSelectSpeed = { speed ->
                    playbackSpeed = speed
                    exoPlayer.playbackParameters = PlaybackParameters(speed)
                },
                onSelectQuality = { option ->
                    ExoTrackMapper.selectVideoQuality(exoPlayer, option)
                    tracksSnapshot = ExoTrackMapper.extractSnapshot(exoPlayer)
                },
                onSelectAudio = { option ->
                    ExoTrackMapper.selectAudioTrack(exoPlayer, option)
                    tracksSnapshot = ExoTrackMapper.extractSnapshot(exoPlayer)
                },
                onSelectSubtitle = { option ->
                    ExoTrackMapper.selectSubtitleTrack(exoPlayer, option)
                    tracksSnapshot = ExoTrackMapper.extractSnapshot(exoPlayer)
                },
                onDismiss = { showSettingsSheet = false },
            )
        }
    }
}

private fun readWindowBrightness(activity: Activity?, context: Context): Float {
    val windowValue = activity?.window?.attributes?.screenBrightness ?: -1f
    if (windowValue in 0f..1f) return windowValue
    val sys = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
    }.getOrDefault(128)
    return (sys / 255f).coerceIn(0.05f, 1.0f)
}
