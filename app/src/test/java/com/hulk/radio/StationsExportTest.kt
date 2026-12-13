package com.hulk.radio

import android.net.Uri
import com.hulk.radio.export.writeStationsExport
import com.hulk.radio.station.EXAMPLE_STATION_URL
import com.hulk.radio.station.Station
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test
    fun writesVersionedUtf8JsonWithOriginalLinksAndNames() {
        val chillUrl = "https://music.apple.com/tr/station/apple-music-chill/ra.1740614260?l=tr&at=example"
        val personalUrl = "https://music.apple.com/us/station/discovery-station/ra.example"
        val text = export(listOf(
            Station(1, chillUrl, "Вечерний эфир"),
            Station(2, personalUrl, "Открытия: \"ночной эфир\"")
        ))

        val json = JSONObject(text)
        val entries = json.getJSONArray("stations")
        assertEquals(1, json.getInt("version"))
        assertEquals(2, entries.length())
        assertEquals(chillUrl, entries.getJSONObject(0).getString("url"))
        assertEquals("Вечерний эфир", entries.getJSONObject(0).getString("name"))
        assertEquals(personalUrl, entries.getJSONObject(1).getString("url"))
        assertEquals("Открытия: \"ночной эфир\"", entries.getJSONObject(1).getString("name"))
    }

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

        val entries = JSONObject(text).getJSONArray("stations")
        assertEquals("Моё радио", entries.getJSONObject(0).getString("name"))
        assertEquals("Live on Apple Music 1", entries.getJSONObject(1).getString("name"))
        assertEquals("Discovery Station", entries.getJSONObject(2).getString("name"))
        assertEquals(idOnlyUrl, entries.getJSONObject(3).getString("url"))
        assertFalse(entries.getJSONObject(3).has("name"))
    }

    private fun export(stations: List<Station>, cachedTitles: Map<String, String> = emptyMap()): String {
        val file = temporaryFolder.newFile("stations.json")
        val resolver = RuntimeEnvironment.getApplication().contentResolver
        writeStationsExport(resolver, Uri.fromFile(file), stations, cachedTitles::get)
        return file.readText(Charsets.UTF_8)
    }
}
