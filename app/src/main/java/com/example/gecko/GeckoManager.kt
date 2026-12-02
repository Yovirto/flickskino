package com.example.gecko

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import com.example.BuildConfig
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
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

    private val _detectedStream = MutableStateFlow<DetectedStream?>(null)
    val detectedStream: StateFlow<DetectedStream?> = _detectedStream.asStateFlow()

    @Volatile
    private var bridgePort: WebExtension.Port? = null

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
            ensureStreamBridgeInstalled(geckoRuntime)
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

    private fun ensureStreamBridgeInstalled(geckoRuntime: GeckoRuntime) {
        try {
            geckoRuntime.webExtensionController
                .ensureBuiltIn(STREAM_BRIDGE_URI, STREAM_BRIDGE_ID)
                .accept(
                    { ext ->
                        if (ext != null) {
                            attachStreamBridgeDelegate(ext)
                            debugLog("stream_bridge installed: ${ext.id}")
                            refreshExtensions()
                        }
                    },
                    { error ->
                        debugLog("stream_bridge install failed: $error")
                    },
                )
        } catch (t: Throwable) {
            debugLog("ensureStreamBridgeInstalled failed: ${t.message}", t)
        }
    }

    private fun attachStreamBridgeDelegate(extension: WebExtension) {
        val messageDelegate = object : WebExtension.MessageDelegate {
            override fun onConnect(port: WebExtension.Port) {
                bridgePort = port
                port.setDelegate(object : WebExtension.PortDelegate {
                    override fun onPortMessage(
                        message: Any,
                        port: WebExtension.Port,
                    ) {
                        handleBridgeMessage(message)
                    }

                    override fun onDisconnect(port: WebExtension.Port) {
                        if (bridgePort === port) {
                            bridgePort = null
                        }
                    }
                })
            }

            override fun onMessage(
                nativeApp: String,
                message: Any,
                sender: WebExtension.MessageSender,
            ): GeckoResult<Any>? {
                handleBridgeMessage(message)
                return null
            }
        }
        extension.setMessageDelegate(messageDelegate, STREAM_BRIDGE_NATIVE_APP)
    }

    private fun handleBridgeMessage(message: Any) {
        val json = when (message) {
            is JSONObject -> message
            is Map<*, *> -> JSONObject(message)
            else -> return
        }
        val stream = StreamUrlClassifier.parseFromJson(json) ?: return
        debugLog("Detected stream (${stream.mimeType}): ${stream.url}")
        _detectedStream.value = stream
    }

    fun clearDetectedStream() {
        _detectedStream.value = null
    }

    fun pauseWebMedia() {
        runCatching {
            val payload = JSONObject().put("type", "pause_web_videos")
            bridgePort?.postMessage(payload)
        }.onFailure { t ->
            debugLog("Failed to pause web media: ${t.message}")
        }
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

    fun hasBundledUboAsset(): Boolean {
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
        private const val STREAM_BRIDGE_URI = "resource://android/assets/stream_bridge/"
        private const val STREAM_BRIDGE_ID = "stream-bridge@kinokino.app"
        private const val STREAM_BRIDGE_NATIVE_APP = "kinokino_bridge"
    }
}
