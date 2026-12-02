package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.KinoAccent
import com.example.ui.theme.KinoAccentSoft
import com.example.ui.theme.KinoOutline
import com.example.ui.theme.KinoSurface
import com.example.ui.theme.KinoSurfaceElevated
import com.example.ui.theme.KinoTextPrimary
import com.example.ui.theme.KinoTextSecondary

private val PLAYBACK_SPEEDS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExoTrackSettingsSheet(
    tracksSnapshot: ExoTracksSnapshot,
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onSelectQuality: (VideoQualityOption) -> Unit,
    onSelectAudio: (MediaTrackOption) -> Unit,
    onSelectSubtitle: (MediaTrackOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = KinoSurface,
        contentColor = KinoTextPrimary,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Параметры плеера",
                    style = MaterialTheme.typography.titleLarge,
                    color = KinoTextPrimary,
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Закрыть",
                        tint = KinoTextSecondary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            SectionLabel(text = "Скорость воспроизведения")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                PLAYBACK_SPEEDS.forEach { speed ->
                    val isSelected = kotlin.math.abs(speed - currentSpeed) < 0.05f
                    SelectablePill(
                        label = "${speed}x",
                        selected = isSelected,
                        onClick = { onSelectSpeed(speed) },
                    )
                }
            }

            if (tracksSnapshot.videoQualities.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = KinoOutline)
                Spacer(modifier = Modifier.height(12.dp))
                SectionLabel(text = "Качество видео")
                tracksSnapshot.videoQualities.forEach { option ->
                    TrackOptionRow(
                        label = option.label,
                        selected = option.selected,
                        onClick = { onSelectQuality(option) },
                    )
                }
            }

            if (tracksSnapshot.audioTracks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = KinoOutline)
                Spacer(modifier = Modifier.height(12.dp))
                SectionLabel(text = "Аудиодорожка")
                tracksSnapshot.audioTracks.forEach { option ->
                    TrackOptionRow(
                        label = option.label,
                        selected = option.selected,
                        onClick = { onSelectAudio(option) },
                    )
                }
            }

            if (tracksSnapshot.subtitleTracks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = KinoOutline)
                Spacer(modifier = Modifier.height(12.dp))
                SectionLabel(text = "Субтитры")
                tracksSnapshot.subtitleTracks.forEach { option ->
                    TrackOptionRow(
                        label = option.label,
                        selected = option.selected,
                        onClick = { onSelectSubtitle(option) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = KinoTextSecondary,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

@Composable
private fun SelectablePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = if (selected) KinoAccentSoft else KinoSurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (selected) KinoAccent else KinoOutline),
        modifier = Modifier.heightIn(min = 40.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) KinoTextPrimary else KinoTextSecondary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun TrackOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) KinoTextPrimary else KinoTextSecondary,
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = KinoAccent,
            )
        }
    }
}
