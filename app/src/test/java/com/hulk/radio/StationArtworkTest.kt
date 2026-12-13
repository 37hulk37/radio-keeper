package com.hulk.radio

import com.hulk.radio.station.StationArtwork
import com.hulk.radio.station.StationPreview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class StationArtworkTest {
    @Test
    fun parsesTitleAndArtworkWithQuotedOrUnquotedSchemaId() {
        val imageBase = "https://is1-ssl.mzstatic.com/image/thumb/Features/chill.png/"
        val preview = StationPreview(
            title = "Apple Music Chill",
            imageUrl = imageBase + "512x512sr.webp",
            fallbackImageUrl = imageBase + "216x216wp-60.jpg"
        )

        listOf("schema:radio-station", "'schema:radio-station'", "\"schema:radio-station\"").forEach { id ->
            val html = """
                <script type="application/ld+json" id=$id>
                    {"name":"Apple Music Chill","image":"${imageBase}216x216wp-60.jpg"}
                </script>
            """.trimIndent()
            assertEquals(id, preview, StationArtwork.parsePage(html))
        }
    }

    @Test
    fun returnsNoPreviewWhenSchemaIsMissingOrJsonIsBroken() {
        assertNull(StationArtwork.parsePage("<p>Station unavailable</p>"))
        assertNull(StationArtwork.parsePage(page("""{"name":""")))
    }

    @Test
    fun keepsTitleWhenArtworkIsMissingUnsafeOrMalformed() {
        val invalidImages = listOf(
            "",
            "https://mzstatic.com.example.org/cover.jpg",
            "http://is1-ssl.mzstatic.com/cover.jpg",
            "https://is1-ssl.mzstatic.com:444/cover.jpg",
            "https://is1-ssl.mzstatic.com/broken image.jpg"
        )
        val preview = StationPreview("Discovery Station", null, null)

        invalidImages.forEach { imageUrl ->
            assertEquals(preview, StationArtwork.parsePage(page("""{"name":"Discovery Station","image":"$imageUrl"}""")))
        }
    }

    private fun page(json: String): String =
        """<script id="schema:radio-station" type="application/ld+json">$json</script>"""
}
