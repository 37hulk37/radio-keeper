package com.hulk.radio

import android.net.Uri
import com.hulk.radio.export.writeStationsExport
import com.hulk.radio.station.EXAMPLE_STATION_URL
import com.hulk.radio.station.Station
import org.junit.Assert.assertEquals
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class StationsExportTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Ignore("Экспорт станций временно убран из интерфейса")
    @Test
    fun writesUtf8WithOriginalLinksAndSeparatedEntries() {
        val chillUrl = "https://music.apple.com/tr/station/apple-music-chill/ra.1740614260?l=tr&at=example"
        val personalUrl = "https://music.apple.com/us/station/discovery-station/ra.example"
        val text = export(listOf(
            Station(1, chillUrl, "Вечерний эфир"),
            Station(2, personalUrl, "Открытия")
        ))

        assertEquals("Вечерний эфир\n$chillUrl\n\nОткрытия\n$personalUrl\n", text)
    }

    @Ignore("Экспорт станций временно убран из интерфейса")
    @Test
    fun prefersSavedNameThenMetadataThenReadableUrl() {
        val chillUrl = "https://music.apple.com/tr/station/apple-music-chill/ra.1740614260"
        val discoveryUrl = "https://music.apple.com/us/station/discovery-station/ra.example"
        val idOnlyUrl = "https://music.apple.com/us/station/ra.100"
        val text = export(
            listOf(
                Station(1, chillUrl, "Моё радио"),
                Station(2, EXAMPLE_STATION_URL, ""),
                Station(3, discoveryUrl, ""),
                Station(4, idOnlyUrl, "")
            ),
            mapOf(chillUrl to "Apple Music Chill", EXAMPLE_STATION_URL to "Live on Apple Music 1")
        )

        assertEquals(
            "Моё радио\n$chillUrl\n\nLive on Apple Music 1\n${EXAMPLE_STATION_URL}\n\n" +
                "Discovery Station\n$discoveryUrl\n\n$idOnlyUrl\n",
            text
        )
    }

    private fun export(stations: List<Station>, cachedTitles: Map<String, String> = emptyMap()): String {
        val file = temporaryFolder.newFile("stations.txt")
        val resolver = RuntimeEnvironment.getApplication().contentResolver
        writeStationsExport(resolver, Uri.fromFile(file), stations, cachedTitles::get)
        return file.readText(Charsets.UTF_8)
    }
}
