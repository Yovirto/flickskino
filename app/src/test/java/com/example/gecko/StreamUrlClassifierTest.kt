package com.example.gecko

import com.example.ui.player.formatMediaTimeMs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StreamUrlClassifierTest {

    @Test
    fun `classifies hls dash and mp4 urls with query parameters`() {
        assertEquals(
            StreamUrlClassifier.MIME_HLS,
            StreamUrlClassifier.inferMimeType("https://cdn.example.com/hls/master.m3u8?token=abc"),
        )
        assertEquals(
            StreamUrlClassifier.MIME_DASH,
            StreamUrlClassifier.inferMimeType("https://cdn.example.com/dash/manifest.mpd"),
        )
        assertEquals(
            StreamUrlClassifier.MIME_MP4,
            StreamUrlClassifier.inferMimeType("https://cdn.example.com/video/movie_720p.mp4?expires=123"),
        )
    }

    @Test
    fun `ignores media segments subtitles images and ad trackers`() {
        assertNull(StreamUrlClassifier.inferMimeType("https://cdn.example.com/seg-12.ts"))
        assertNull(StreamUrlClassifier.inferMimeType("https://cdn.example.com/chunk.m4s"))
        assertNull(StreamUrlClassifier.inferMimeType("https://cdn.example.com/subs.vtt"))
        assertNull(StreamUrlClassifier.inferMimeType("https://doubleclick.net/preroll.mp4"))
        assertNull(StreamUrlClassifier.inferMimeType("blob:https://example.com/1234-5678"))
    }

    @Test
    fun `supports explicit mime types for extensionless manifest urls`() {
        assertEquals(
            StreamUrlClassifier.MIME_HLS,
            StreamUrlClassifier.inferMimeType(
                url = "https://cdn.example.com/stream/12345",
                explicitMimeType = "application/vnd.apple.mpegurl",
            ),
        )
    }

    @Test
    fun `formats media timestamps cleanly`() {
        assertEquals("00:00", formatMediaTimeMs(0L))
        assertEquals("01:05", formatMediaTimeMs(65_000L))
        assertEquals("1:02:03", formatMediaTimeMs(3_723_000L))
    }
}
