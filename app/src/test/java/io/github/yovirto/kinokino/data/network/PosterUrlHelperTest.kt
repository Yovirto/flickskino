package io.github.yovirto.kinokino.data.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PosterUrlHelperTest {

    @Test
    fun `protocol-relative url gets https scheme, target host, and orig suffix`() {
        val input = "//avatars.kp.yandex.net/get-kinopoisk-image/1777765/abc123"
        val actual = PosterUrlHelper.normalize(input)
        assertEquals(
            "https://avatars.mds.yandex.net/get-kinopoisk-image/1777765/abc123/orig",
            actual,
        )
    }

    @Test
    fun `url with existing orig suffix does not duplicate orig`() {
        val input = "https://st.kp.yandex.net/get-kinopoisk-image/1599028/def456/orig"
        val actual = PosterUrlHelper.normalize(input)
        assertEquals(
            "https://avatars.mds.yandex.net/get-kinopoisk-image/1599028/def456/orig",
            actual,
        )
    }

    @Test
    fun `blank or null poster returns null`() {
        assertNull(PosterUrlHelper.normalize(null))
        assertNull(PosterUrlHelper.normalize("   "))
    }
}
