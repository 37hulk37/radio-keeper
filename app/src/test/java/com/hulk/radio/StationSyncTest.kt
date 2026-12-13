package com.hulk.radio

import android.net.Uri
import com.hulk.radio.station.Station
import com.hulk.radio.sync.StationSyncFile
import com.hulk.radio.sync.StationSyncStore
import com.hulk.radio.sync.SyncEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class StationSyncTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val chillUrl = "https://music.apple.com/tr/station/apple-music-chill/ra.1740614260"
    private val discoveryUrl = "https://music.apple.com/us/station/discovery-station/ra.example"

    @Test
    fun writesAndReadsStationsThroughFile() {
        val file = temporaryFolder.newFile(StationSyncFile.DEFAULT_NAME)
        val store = StationSyncStore(RuntimeEnvironment.getApplication())
        store.connect(Uri.fromFile(file))

        assertTrue(store.write(listOf(
            Station(1, chillUrl, "Вечерний эфир"),
            Station(2, discoveryUrl, "")
        )))

        assertEquals("apple-radio.json", store.fileName())
        assertEquals(
            listOf(SyncEntry(chillUrl, "Вечерний эфир"), SyncEntry(discoveryUrl, "")),
            store.read()
        )
    }

    @Test
    fun fileIsReadableJsonWithLinksAndNames() {
        val text = StationSyncFile.encode(listOf(Station(1, chillUrl, "Вечерний эфир")))

        assertTrue(text.contains("\"version\""))
        assertTrue(text.contains(chillUrl))
        assertTrue(text.contains("Вечерний эфир"))
        assertEquals(listOf(SyncEntry(chillUrl, "Вечерний эфир")), StationSyncFile.decode(text))
    }

    @Test
    fun readsPlainListOfLinksFromOldExport() {
        val text = "Вечерний эфир\n$chillUrl\n\n$discoveryUrl\n"

        assertEquals(
            listOf(SyncEntry(chillUrl, ""), SyncEntry(discoveryUrl, "")),
            StationSyncFile.decode(text)
        )
    }

    @Test
    fun skipsForeignLinksAndDuplicates() {
        val text = """
            {"version":1,"stations":[
              {"url":"https://example.com/station/love"},
              {"url":"$chillUrl","name":"Первый"},
              {"url":"$chillUrl","name":"Второй"}
            ]}
        """.trimIndent()

        assertEquals(listOf(SyncEntry(chillUrl, "Первый")), StationSyncFile.decode(text))
    }

    @Test
    fun remembersAutomaticSyncBetweenRuns() {
        val store = StationSyncStore(RuntimeEnvironment.getApplication())
        assertEquals(false, store.autoEnabled)

        store.autoEnabled = true

        assertEquals(true, StationSyncStore(RuntimeEnvironment.getApplication()).autoEnabled)
    }
}
