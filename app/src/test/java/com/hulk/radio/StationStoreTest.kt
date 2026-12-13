package com.hulk.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
