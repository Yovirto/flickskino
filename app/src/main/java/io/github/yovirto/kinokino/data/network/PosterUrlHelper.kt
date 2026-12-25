package io.github.yovirto.kinokino.data.network

import java.net.URI

object PosterUrlHelper {
    private const val TARGET_HOST = "avatars.mds.yandex.net"

    fun normalize(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val withScheme = if (trimmed.startsWith("//")) "https:$trimmed" else trimmed

        val parsed = runCatching { URI(withScheme) }.getOrNull() ?: return null
        val scheme = parsed.scheme?.takeIf { it.equals("http", true) || it.equals("https", true) }
            ?: "https"
        val rawPath = parsed.rawPath?.takeIf { it.isNotEmpty() } ?: return null
        val normalizedPath = if (rawPath.endsWith("/orig")) {
            rawPath
        } else {
            "${rawPath.trimEnd('/')}/orig"
        }

        val queryPart = parsed.rawQuery?.let { "?$it" }.orEmpty()
        return "$scheme://$TARGET_HOST$normalizedPath$queryPart"
    }
}
