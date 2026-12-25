package io.github.yovirto.kinokino.data.network

import io.github.yovirto.kinokino.data.model.MovieItem
import org.junit.Assert.assertEquals
import org.junit.Test

class MirrorUrlBuilderTest {

    @Test
    fun `builds movie and series mirror urls with trailing slash`() {
        assertEquals(
            "https://fixtyflux.cfd/film/526/",
            MirrorUrlBuilder.buildUrl(526L, MovieItem.MEDIA_TYPE_MOVIE),
        )
        assertEquals(
            "https://fixtyflux.cfd/series/404900/",
            MirrorUrlBuilder.buildUrl(404900L, MovieItem.MEDIA_TYPE_SERIES),
        )
    }

    @Test
    fun `normalizes unknown or film type to film path`() {
        assertEquals(
            "https://fixtyflux.cfd/film/100/",
            MirrorUrlBuilder.buildUrl(100L, "unknown"),
        )
        assertEquals(
            "https://fixtyflux.cfd/series/200/",
            MirrorUrlBuilder.buildUrl(200L, "TvSeries"),
        )
    }

    @Test
    fun `alternateMediaType toggles between movie and series`() {
        assertEquals(
            MovieItem.MEDIA_TYPE_SERIES,
            MirrorUrlBuilder.alternateMediaType(MovieItem.MEDIA_TYPE_MOVIE),
        )
        assertEquals(
            MovieItem.MEDIA_TYPE_MOVIE,
            MirrorUrlBuilder.alternateMediaType(MovieItem.MEDIA_TYPE_SERIES),
        )
    }
}
