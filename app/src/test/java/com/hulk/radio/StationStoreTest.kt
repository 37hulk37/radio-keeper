package com.hulk.radio

import android.database.sqlite.SQLiteDatabase
import com.hulk.radio.station.EXAMPLE_STATION_URL
import com.hulk.radio.station.Station
import com.hulk.radio.station.StationPreview
import com.hulk.radio.station.StationStore
import com.hulk.radio.station.readableStationName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class StationStoreTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val chillUrl = "https://music.apple.com/tr/station/apple-music-chill/ra.1740614260"

    @Test
    fun reopensDatabaseWithSameStation() {
        val saved = StationStore(context).use { store ->
            assertTrue(store.save(0, chillUrl, "Вечерний эфир"))
            store.list().single()
        }

        assertEquals(chillUrl, saved.url)
        assertEquals("Вечерний эфир", saved.name)
        assertEquals(listOf(saved), StationStore(context).use { it.list() })
    }

    @Test
    fun duplicateKeepsOriginalStationAndName() {
        StationStore(context).use { store ->
            assertTrue(store.save(0, chillUrl, "Первое название"))
            val original = store.list().single()

            assertFalse(store.save(0, chillUrl, "Другое название"))
            assertEquals(listOf(original), store.list())
        }
    }

    @Test
    fun changesUrlOnSameRecordAndPersistsEdit() {
        val expected = StationStore(context).use { store ->
            assertTrue(store.save(0, chillUrl, "Старое название"))
            val original = store.list().single()

            assertTrue(store.save(original.id, EXAMPLE_STATION_URL, ""))
            Station(original.id, EXAMPLE_STATION_URL, "")
        }

        assertEquals(listOf(expected), StationStore(context).use { it.list() })
    }

    @Test
    fun conflictingEditKeepsBothRecordsUnchanged() {
        StationStore(context).use { store ->
            assertTrue(store.save(0, chillUrl, "Chill"))
            assertTrue(store.save(0, EXAMPLE_STATION_URL, "Apple Music 1"))
            val original = store.list()
            val chill = original.single { it.url == chillUrl }

            assertFalse(store.save(chill.id, EXAMPLE_STATION_URL, ""))
            assertEquals(original, store.list())
        }
    }

    @Test
    fun reopensDatabaseWithSavedPreview() {
        val preview = StationPreview(
            title = "Apple Music Chill",
            imageUrl = "https://is1-ssl.mzstatic.com/image/thumb/512x512sr.webp",
            fallbackImageUrl = "https://is1-ssl.mzstatic.com/image/thumb/wp-60.jpg"
        )
        StationStore(context).use { store ->
            assertTrue(store.save(0, chillUrl, "", preview, fetchedAt = 100))
        }

        val station = StationStore(context).use { it.list().single() }
        assertEquals(preview, station.preview)
        assertEquals(100, station.previewFetchedAt)
    }

    @Test
    fun savesPreviewForExistingStation() {
        StationStore(context).use { store ->
            assertTrue(store.save(0, chillUrl, "Вечерний эфир"))
            val id = store.list().single().id
            val preview = StationPreview("Apple Music Chill", null, null)

            assertTrue(store.savePreview(id, preview, fetchedAt = 300))

            val refreshed = store.list().single()
            assertEquals(preview, refreshed.preview)
            assertEquals(300, refreshed.previewFetchedAt)
            assertEquals("Вечерний эфир", refreshed.name)
        }
    }

    @Test
    fun readsStationNameFromUrl() {
        assertEquals("Apple Music Chill", readableStationName(chillUrl))
        assertEquals(
            "Discovery Station",
            readableStationName("https://music.apple.com/us/station/discovery-station/ra.example")
        )
        assertEquals("", readableStationName("https://music.apple.com/us/station/ra.100"))
    }

    @Test
    fun upgradesLegacyDatabaseAndKeepsStations() {
        val database = context.getDatabasePath("stations.db")
        database.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(database, null).use { legacy ->
            legacy.execSQL(
                "CREATE TABLE stations (id INTEGER PRIMARY KEY, url TEXT NOT NULL UNIQUE, name TEXT NOT NULL)"
            )
            legacy.execSQL(
                "INSERT INTO stations (url, name) VALUES (?, ?)",
                arrayOf(chillUrl, "Вечерний эфир")
            )
            legacy.version = 1
        }

        val station = StationStore(context).use { it.list().single() }
        assertEquals(chillUrl, station.url)
        assertEquals("Вечерний эфир", station.name)
        assertNull(station.preview)
    }
}
