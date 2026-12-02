package com.example.ui.player

import androidx.media3.common.C
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import java.util.Locale

data class VideoQualityOption(
    val label: String,
    val height: Int,
    val bitrate: Int,
    val group: TrackGroup?,
    val trackIndex: Int,
    val selected: Boolean,
)

data class MediaTrackOption(
    val label: String,
    val group: TrackGroup?,
    val trackIndex: Int,
    val selected: Boolean,
)

data class ExoTracksSnapshot(
    val videoQualities: List<VideoQualityOption> = emptyList(),
    val audioTracks: List<MediaTrackOption> = emptyList(),
    val subtitleTracks: List<MediaTrackOption> = emptyList(),
)

object ExoTrackMapper {
    fun extractSnapshot(player: ExoPlayer): ExoTracksSnapshot {
        val tracks = player.currentTracks
        val videoDisabled = player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_VIDEO)
        val audioDisabled = player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_AUDIO)
        val textDisabled = player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)

        val hasVideoOverride = tracks.groups.any { group ->
            group.type == C.TRACK_TYPE_VIDEO &&
                player.trackSelectionParameters.overrides.containsKey(group.mediaTrackGroup)
        }

        val qualities = mutableListOf<VideoQualityOption>()
        val audioList = mutableListOf<MediaTrackOption>()
        val subtitleList = mutableListOf<MediaTrackOption>()

        for (group in tracks.groups) {
            when (group.type) {
                C.TRACK_TYPE_VIDEO -> {
                    for (i in 0 until group.length) {
                        if (!group.isTrackSupported(i)) continue
                        val format = group.getTrackFormat(i)
                        val height = format.height
                        if (height <= 0) continue
                        val bitrate = format.bitrate
                        val bitrateLabel = if (bitrate > 0) {
                            " · ${String.format(Locale.US, "%.1f", bitrate / 1_000_000f)} Мбит/с"
                        } else {
                            ""
                        }
                        qualities.add(
                            VideoQualityOption(
                                label = "${height}p$bitrateLabel",
                                height = height,
                                bitrate = bitrate,
                                group = group.mediaTrackGroup,
                                trackIndex = i,
                                selected = !videoDisabled && hasVideoOverride && group.isTrackSelected(i),
                            )
                        )
                    }
                }

                C.TRACK_TYPE_AUDIO -> {
                    for (i in 0 until group.length) {
                        if (!group.isTrackSupported(i)) continue
                        val format = group.getTrackFormat(i)
                        val label = buildTrackLabel(
                            rawLabel = format.label,
                            language = format.language,
                            fallback = "Дорожка ${audioList.size + 1}",
                        )
                        audioList.add(
                            MediaTrackOption(
                                label = label,
                                group = group.mediaTrackGroup,
                                trackIndex = i,
                                selected = !audioDisabled && group.isTrackSelected(i),
                            )
                        )
                    }
                }

                C.TRACK_TYPE_TEXT -> {
                    for (i in 0 until group.length) {
                        if (!group.isTrackSupported(i)) continue
                        val format = group.getTrackFormat(i)
                        val label = buildTrackLabel(
                            rawLabel = format.label,
                            language = format.language,
                            fallback = "Субтитры ${subtitleList.size + 1}",
                        )
                        subtitleList.add(
                            MediaTrackOption(
                                label = label,
                                group = group.mediaTrackGroup,
                                trackIndex = i,
                                selected = !textDisabled && group.isTrackSelected(i),
                            )
                        )
                    }
                }
            }
        }

        val sortedQualities = qualities
            .distinctBy { "${it.height}_${it.bitrate}" }
            .sortedWith(compareByDescending<VideoQualityOption> { it.height }.thenByDescending { it.bitrate })

        val finalQualities = if (sortedQualities.isNotEmpty()) {
            listOf(
                VideoQualityOption(
                    label = "Авто",
                    height = 0,
                    bitrate = 0,
                    group = null,
                    trackIndex = -1,
                    selected = !videoDisabled && !hasVideoOverride,
                )
            ) + sortedQualities
        } else {
            emptyList()
        }

        val anySubtitleSelected = subtitleList.any { it.selected }
        val finalSubtitles = if (subtitleList.isNotEmpty()) {
            listOf(
                MediaTrackOption(
                    label = "Выкл",
                    group = null,
                    trackIndex = -1,
                    selected = textDisabled || !anySubtitleSelected,
                )
            ) + subtitleList
        } else {
            emptyList()
        }

        return ExoTracksSnapshot(
            videoQualities = finalQualities,
            audioTracks = audioList,
            subtitleTracks = finalSubtitles,
        )
    }

    fun selectVideoQuality(player: ExoPlayer, option: VideoQualityOption) {
        val builder = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
        if (option.group != null && option.trackIndex >= 0) {
            builder.addOverride(TrackSelectionOverride(option.group, option.trackIndex))
        }
        player.trackSelectionParameters = builder.build()
    }

    fun selectAudioTrack(player: ExoPlayer, option: MediaTrackOption) {
        val group = option.group ?: return
        val builder = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .addOverride(TrackSelectionOverride(group, option.trackIndex))
        player.trackSelectionParameters = builder.build()
    }

    fun selectSubtitleTrack(player: ExoPlayer, option: MediaTrackOption) {
        val builder = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
        if (option.group == null || option.trackIndex < 0) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .addOverride(TrackSelectionOverride(option.group, option.trackIndex))
        }
        player.trackSelectionParameters = builder.build()
    }

    private fun buildTrackLabel(
        rawLabel: String?,
        language: String?,
        fallback: String,
    ): String {
        val cleanLabel = rawLabel?.trim().orEmpty()
        val langName = language?.trim()?.takeIf { it.isNotEmpty() && it != "und" }?.let { tag ->
            Locale.forLanguageTag(tag).getDisplayLanguage(Locale("ru"))
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("ru")) else it.toString() }
                .ifBlank { tag.uppercase(Locale.ROOT) }
        }
        return when {
            cleanLabel.isNotBlank() && langName != null && !cleanLabel.contains(langName, ignoreCase = true) ->
                "$langName ($cleanLabel)"
            cleanLabel.isNotBlank() -> cleanLabel
            langName != null -> langName
            else -> fallback
        }
    }
}

fun formatMediaTimeMs(millis: Long): String {
    if (millis <= 0L) return "00:00"
    val totalSeconds = millis / 1000L
    val seconds = totalSeconds % 60L
    val minutes = (totalSeconds / 60L) % 60L
    val hours = totalSeconds / 3600L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
