package io.github.yovirto.kinokino.gecko

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import io.github.yovirto.kinokino.BuildConfig
import io.github.yovirto.kinokino.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController
import java.util.concurrent.atomic.AtomicBoolean

data class InstalledExtensionInfo(
    val id: String,
    val name: String,
    val version: String,
    val enabled: Boolean,
)

data class GeckoDiagnosticsState(
    val runtimeInitialized: Boolean = false,
    val geckoViewVersion: String = org.mozilla.geckoview.BuildConfig.MOZILLA_VERSION,
    val uboAssetPresent: Boolean = false,
    val uboStatus: String = "Не проверено",
    val extensions: List<InstalledExtensionInfo> = emptyList(),
)

class GeckoManager(private val appContext: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val toastShown = AtomicBoolean(false)

    @Volatile
    private var _runtime: GeckoRuntime? = null
    val runtime: GeckoRuntime?
        get() = _runtime

    private val _diagnostics = MutableStateFlow(
        GeckoDiagnosticsState(uboAssetPresent = hasBundledUboAsset())
    )
    val diagnostics: StateFlow<GeckoDiagnosticsState> = _diagnostics.asStateFlow()

    fun initializeRuntime() {
        if (_runtime != null) return

        val assetPresent = hasBundledUboAsset()
        try {
            val contentBlocking = ContentBlocking.Settings.Builder()
                .enhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.STRICT)
                .build()

            val settings = GeckoRuntimeSettings.Builder()
                .contentBlocking(contentBlocking)
                .consoleOutput(BuildConfig.DEBUG)
                .build()

            val geckoRuntime = try {
                GeckoRuntime.create(appContext, settings)
            } catch (e: IllegalStateException) {
                debugLog("GeckoRuntime.create failed, falling back to getDefault: ${e.message}", e)
                GeckoRuntime.getDefault(appContext)
            }

            _runtime = geckoRuntime
            _diagnostics.value = _diagnostics.value.copy(
                runtimeInitialized = true,
                uboAssetPresent = assetPresent,
            )

            ensureUBlockInstalled(geckoRuntime, assetPresent)
        } catch (t: Throwable) {
            debugLog("GeckoRuntime initialization failed: ${t.message}", t)
            _diagnostics.value = _diagnostics.value.copy(
                runtimeInitialized = false,
                uboAssetPresent = assetPresent,
                uboStatus = "GeckoRuntime недоступен: ${t.javaClass.simpleName}",
            )
        }
    }

    private fun ensureUBlockInstalled(geckoRuntime: GeckoRuntime, assetPresent: Boolean) {
        try {
            val controller = geckoRuntime.webExtensionController
            controller.promptDelegate = object : WebExtensionController.PromptDelegate {
                override fun onInstallPromptRequest(
                    extension: WebExtension,
                    permissions: Array<out String>,
                    origins: Array<out String>,
                    dataCollectionPermissions: Array<out String>,
                ): GeckoResult<WebExtension.PermissionPromptResponse>? {
                    val isUbo = extension.id.contains("ublock", ignoreCase = true) ||
                        (extension.metaData?.name?.contains("uBlock", ignoreCase = true) == true)
                    return if (isUbo) {
                        GeckoResult.fromValue(
                            WebExtension.PermissionPromptResponse(
                                true,  // isPermissionsGranted
                                true,  // isPrivateModeGranted
                                false, // isTechnicalAndInteractionDataGranted
                            )
                        )
                    } else {
                        super.onInstallPromptRequest(
                            extension,
                            permissions,
                            origins,
                            dataCollectionPermissions,
                        )
                    }
                }
            }

            controller.list().accept(
                { installedList ->
                    try {
                        val list = installedList.orEmpty()
                        updateExtensionsList(list)

                        val existingUbo = list.firstOrNull { ext ->
                            ext.id.equals(UBO_EXTENSION_ID, ignoreCase = true) ||
                                ext.id.contains("ublock", ignoreCase = true)
                        }

                        when {
                            existingUbo != null && existingUbo.metaData?.enabled == true -> {
                                debugLog("uBlock Origin already installed and enabled: ${existingUbo.id}")
                                _diagnostics.value = _diagnostics.value.copy(
                                    uboStatus = "Установлен и активен (${existingUbo.id})",
                                )
                            }

                            existingUbo != null -> {
                                debugLog("uBlock Origin installed but disabled, enabling: ${existingUbo.id}")
                                controller.enable(existingUbo, WebExtensionController.EnableSource.APP)
                                    .accept(
                                        { enabledExt ->
                                            _diagnostics.value = _diagnostics.value.copy(
                                                uboStatus = "Включён (${enabledExt?.id ?: existingUbo.id})",
                                            )
                                            refreshExtensions()
                                        },
                                        { error ->
                                            debugLog("Failed to enable uBO: $error")
                                            onUboFailure("Ошибка включения uBO")
                                        },
                                    )
                            }

                            !assetPresent -> {
                                debugLog("Bundled ublock_origin.xpi is missing in assets")
                                onUboFailure("XPI-файл не найден в assets")
                            }

                            else -> {
                                installBundledUbo(controller)
                            }
                        }
                    } catch (t: Throwable) {
                        debugLog("Error processing extension list: ${t.message}", t)
                        onUboFailure("Ошибка проверки расширений")
                    }
                },
                { error ->
                    debugLog("webExtensionController.list() failed: $error")
                    if (assetPresent) {
                        installBundledUbo(controller)
                    } else {
                        onUboFailure("XPI-файл не найден в assets")
                    }
                },
            )
        } catch (t: Throwable) {
            debugLog("ensureUBlockInstalled failed: ${t.message}", t)
            onUboFailure("Ошибка инициализации uBO")
        }
    }

    private fun installBundledUbo(controller: WebExtensionController) {
        controller.install(UBO_ASSET_URI)
            .accept(
                { ext ->
                    debugLog("installed ${ext?.id}")
                    _diagnostics.value = _diagnostics.value.copy(
                        uboStatus = "Установлен (${ext?.id ?: UBO_EXTENSION_ID})",
                    )
                    refreshExtensions()
                },
                { t ->
                    debugLog("ubo install failed: $t")
                    onUboFailure("Ошибка установки: ${t?.message ?: "unknown"}")
                },
            )
    }

    fun refreshExtensions() {
        val controller = _runtime?.webExtensionController ?: return
        controller.list().accept(
            { list ->
                try {
                    updateExtensionsList(list.orEmpty())
                } catch (t: Throwable) {
                    debugLog("updateExtensionsList failed: ${t.message}", t)
                }
            },
            { error ->
                debugLog("refreshExtensions failed: $error")
            },
        )
    }

    private fun updateExtensionsList(extensions: List<WebExtension>) {
        val mapped = extensions.map { ext ->
            val meta = ext.metaData
            InstalledExtensionInfo(
                id = ext.id,
                name = meta?.name ?: ext.id,
                version = meta?.version?.ifBlank { "—" } ?: "—",
                enabled = meta?.enabled ?: false,
            )
        }
        _diagnostics.value = _diagnostics.value.copy(extensions = mapped)
    }

    private fun onUboFailure(reason: String) {
        _diagnostics.value = _diagnostics.value.copy(uboStatus = reason)
        if (toastShown.compareAndSet(false, true)) {
            mainHandler.post {
                Toast.makeText(
                    appContext,
                    appContext.getString(R.string.ubo_not_blocked_toast),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    private fun hasBundledUboAsset(): Boolean {
        return runCatching {
            appContext.assets.open(UBO_ASSET_NAME).use { true }
        }.getOrDefault(false)
    }

    private fun debugLog(message: String, throwable: Throwable? = null) {
        if (BuildConfig.DEBUG) {
            if (throwable != null) {
                Log.d(TAG, message, throwable)
            } else {
                Log.d(TAG, message)
            }
        }
    }

    companion object {
        private const val TAG = "KinoGecko"
        private const val UBO_ASSET_NAME = "ublock_origin.xpi"
        private const val UBO_ASSET_URI = "resource://android/assets/$UBO_ASSET_NAME"
        private const val UBO_EXTENSION_ID = "uBlock0@raymondhill.net"
    }
}
