package com.example.gecko

import org.json.JSONObject

data class SubtitleTrackHint(
    val url: String,
    val language: String?,
    val label: String?,
)

data class DetectedStream(
    val url: String,
    val mimeType: String,
    val headers: Map<String, String>,
    val subtitles: List<SubtitleTrackHint> = emptyList(),
    val detectedAtMs: Long = System.currentTimeMillis(),
)

object StreamUrlClassifier {
    private val IGNORED_EXTENSIONS = listOf(
        ".ts",
        ".m4s",
        ".aac",
        ".vtt",
        ".srt",
        ".ass",
        ".jpg",
        ".jpeg",
        ".png",
        ".webp",
        ".gif",
        ".woff",
        ".woff2",
        ".css",
        ".js",
    )

    private val IGNORED_HOSTS_OR_TOKENS = listOf(
        "doubleclick.net",
        "googlesyndication",
        "mc.yandex.ru",
        "preroll",
        "/vast",
        "/vpaid",
    )

    fun inferMimeType(url: String, explicitMimeType: String? = null): String? {
        val trimmed = url.trim()
        val lower = trimmed.lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            return null
        }

        val pathOnly = lower.substringBefore('?').substringBefore('#')
        if (IGNORED_EXTENSIONS.any { pathOnly.endsWith(it) }) {
            return null
        }
        if (IGNORED_HOSTS_OR_TOKENS.any { lower.contains(it) }) {
            return null
        }

        return when {
            pathOnly.endsWith(".m3u8") || lower.contains(".m3u8?") -> MIME_HLS
            pathOnly.endsWith(".mpd") || lower.contains(".mpd?") -> MIME_DASH
            pathOnly.endsWith(".mp4") || lower.contains(".mp4?") -> MIME_MP4
            explicitMimeType != null -> normalizeExplicitMime(explicitMimeType)
            else -> null
        }
    }

    private fun normalizeExplicitMime(raw: String): String? {
        val lower = raw.lowercase()
        return when {
            lower.contains("mpegurl") -> MIME_HLS
            lower.contains("dash+xml") -> MIME_DASH
            lower.contains("video/mp4") -> MIME_MP4
            else -> null
        }
    }

    fun parseFromJson(json: JSONObject): DetectedStream? {
        if (json.optString("type") != "stream_detected") return null
        val url = json.optString("url").trim()
        val rawMime = json.optString("mimeType").takeIf { it.isNotBlank() }
        val resolvedMime = inferMimeType(url, rawMime) ?: return null

        val headersMap = buildMap {
            val headersObj = json.optJSONObject("headers")
            if (headersObj != null) {
                val keys = headersObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = headersObj.optString(key)
                    if (key.isNotBlank() && value.isNotBlank()) {
                        put(key, value)
                    }
                }
            }
        }

        val subtitles = buildList {
            val subArray = json.optJSONArray("subtitles")
            if (subArray != null) {
                for (i in 0 until subArray.length()) {
                    val item = subArray.optJSONObject(i) ?: continue
                    val subUrl = item.optString("url").trim()
                    if (subUrl.startsWith("http://") || subUrl.startsWith("https://")) {
                        add(
                            SubtitleTrackHint(
                                url = subUrl,
                                language = item.optString("language").takeIf { it.isNotBlank() },
                                label = item.optString("label").takeIf { it.isNotBlank() },
                            )
                        )
                    }
                }
            }
        }

        return DetectedStream(
            url = url,
            mimeType = resolvedMime,
            headers = headersMap,
            subtitles = subtitles,
        )
    }

    const val MIME_HLS = "application/x-mpegURL"
    const val MIME_DASH = "application/dash+xml"
    const val MIME_MP4 = "video/mp4"
}
