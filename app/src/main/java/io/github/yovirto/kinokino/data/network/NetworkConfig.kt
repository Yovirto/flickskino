package io.github.yovirto.kinokino.data.network

import io.github.yovirto.kinokino.BuildConfig
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

object NetworkConfig {
    const val MOBILE_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 13; RMX3370) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Mobile Safari/537.36"
    const val MIRROR_BASE_URL = "https://fixtyflux.cfd"

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun createOkHttpClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .apply {
                if (BuildConfig.DEBUG) {
                    addInterceptor { chain ->
                        val request = chain.request()
                        android.util.Log.d("KinoHttp", "--> ${request.method} ${request.url}")
                        val response = chain.proceed(request)
                        android.util.Log.d("KinoHttp", "<-- ${response.code} ${request.url}")
                        response
                    }
                }
            }
            .build()
    }
}
