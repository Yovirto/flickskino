package io.github.yovirto.kinokino.ui.diagnostics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yovirto.kinokino.BuildConfig
import io.github.yovirto.kinokino.R
import io.github.yovirto.kinokino.gecko.GeckoManager
import io.github.yovirto.kinokino.ui.theme.KinoAccent
import io.github.yovirto.kinokino.ui.theme.KinoBackground
import io.github.yovirto.kinokino.ui.theme.KinoError
import io.github.yovirto.kinokino.ui.theme.KinoOutline
import io.github.yovirto.kinokino.ui.theme.KinoSuccess
import io.github.yovirto.kinokino.ui.theme.KinoSurface
import io.github.yovirto.kinokino.ui.theme.KinoSurfaceElevated
import io.github.yovirto.kinokino.ui.theme.KinoTextPrimary
import io.github.yovirto.kinokino.ui.theme.KinoTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticsScreen(
    geckoManager: GeckoManager,
    onBack: () -> Unit,
) {
    val state by geckoManager.diagnostics.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        geckoManager.refreshExtensions()
    }

    Scaffold(
        containerColor = KinoBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.diagnostics_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = KinoTextPrimary,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("diagnostics_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back_cd),
                            tint = KinoTextPrimary,
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = geckoManager::refreshExtensions,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("diagnostics_refresh_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.retry_button),
                            tint = KinoAccent,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = KinoBackground),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    DiagnosticsCard(title = "Версии и среда") {
                        DiagRow("Приложение", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                        DiagRow("Application ID", BuildConfig.APPLICATION_ID)
                        DiagRow("GeckoView", state.geckoViewVersion)
                        DiagRow(
                            "GeckoRuntime",
                            if (state.runtimeInitialized) "Инициализирован" else "Не инициализирован",
                        )
                        DiagRow(
                            "ublock_origin.xpi в assets",
                            if (state.uboAssetPresent) "Присутствует" else "Отсутствует",
                        )
                        DiagRow("Статус uBO", state.uboStatus)
                    }
                }

                item {
                    Text(
                        text = "Установленные WebExtensions (${state.extensions.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = KinoTextPrimary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }

                if (state.extensions.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = KinoSurface),
                            border = BorderStroke(1.dp, KinoOutline),
                        ) {
                            Text(
                                text = "Нет установленных расширений",
                                style = MaterialTheme.typography.bodyMedium,
                                color = KinoTextSecondary,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                } else {
                    items(state.extensions, key = { it.id }) { ext ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("diag_extension_${ext.id}"),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = KinoSurface),
                            border = BorderStroke(1.dp, KinoOutline),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ext.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = KinoTextPrimary,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "id: ${ext.id}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = KinoTextSecondary,
                                    )
                                    Text(
                                        text = "version: ${ext.version}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = KinoTextSecondary,
                                    )
                                }

                                Surface(
                                    color = KinoSurfaceElevated,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (ext.enabled) KinoSuccess else KinoError,
                                    ),
                                ) {
                                    Text(
                                        text = if (ext.enabled) "enabled" else "disabled",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (ext.enabled) KinoSuccess else KinoError,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = KinoSurface),
        border = BorderStroke(1.dp, KinoOutline),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = KinoAccent,
            )
            content()
        }
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = KinoTextSecondary,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = KinoTextPrimary,
        )
    }
}
