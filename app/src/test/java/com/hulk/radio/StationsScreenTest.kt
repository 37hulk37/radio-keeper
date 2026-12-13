package com.hulk.radio

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.ViewModelProvider
import com.hulk.radio.station.EXAMPLE_STATION_URL
import com.hulk.radio.station.Station
import com.hulk.radio.station.StationPreview
import com.hulk.radio.station.StationStore
import com.hulk.radio.station.StationsScreen
import com.hulk.radio.station.StationsViewModel
import com.hulk.radio.sync.StationSyncFile
import com.hulk.radio.sync.SyncEntry
import com.hulk.radio.ui.theme.AppleradioTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StationsScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val restoration by lazy { StateRestorationTester(compose) }
    private val metadata: suspend (String) -> StationPreview? = { url ->
        when (url) {
            CHILL_URL -> StationPreview(CHILL_TITLE, null, null)
            EXAMPLE_STATION_URL -> StationPreview(APPLE_MUSIC_1_TITLE, null, null)
            else -> null
        }
    }

    @Test
    fun rejectsInvalidLinkThenPreviewsAndSavesValidStation() {
        showScreen()
        waitForText(R.string.empty_stations_title)
        node(R.string.add_station).performClick()

        compose.onNode(hasSetTextAction()).performTextReplacement("https://example.com/station")
        node(R.string.save_station).performClick()
        node(R.string.invalid_station_url).assertIsDisplayed()

        compose.onNode(hasSetTextAction()).performTextReplacement(CHILL_URL)
        waitForText(CHILL_TITLE)
        node(R.string.invalid_station_url).assertDoesNotExist()
        node(R.string.save_station).performClick()
        waitUntilEditorCloses(R.string.add_station_title)

        compose.onNodeWithText(CHILL_TITLE).assertIsDisplayed()
        assertEquals(CHILL_URL, savedStations().single().url)
    }

    @Test
    fun duplicateKeepsEditorOpenAndPreservesExistingStation() {
        showScreen(existingUrl = CHILL_URL)
        waitForText(CHILL_TITLE)
        node(R.string.add_station).performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement(CHILL_URL)
        node(R.string.save_station).performClick()

        waitForText(R.string.station_already_saved)
        node(R.string.add_station_title).assertIsDisplayed()
        node(R.string.cancel).performClick()

        compose.onAllNodesWithText(CHILL_TITLE).assertCountEquals(1)
        assertEquals(CHILL_URL, savedStations().single().url)
    }

    @Test
    fun changingLinkUpdatesPreviewAndSameSavedRecord() {
        showScreen(existingUrl = CHILL_URL)
        waitForText(CHILL_TITLE)
        val originalId = savedStations().single().id
        node(R.string.edit_station_action).performClick()

        compose.onNode(hasSetTextAction()).performTextReplacement(EXAMPLE_STATION_URL)
        waitForText(APPLE_MUSIC_1_TITLE)
        node(R.string.save_station).performClick()
        waitUntilEditorCloses(R.string.edit_station_title)

        compose.onNodeWithText(CHILL_TITLE).assertDoesNotExist()
        compose.onNodeWithText(APPLE_MUSIC_1_TITLE).assertIsDisplayed()
        val saved = savedStations().single()
        assertEquals(originalId, saved.id)
        assertEquals(EXAMPLE_STATION_URL, saved.url)
        assertEquals(APPLE_MUSIC_1_TITLE, saved.preview?.title)
    }

    @Test
    fun failedOpenOffersToCopyTheOriginalLink() {
        val opened = mutableListOf<String>()
        val copied = mutableListOf<String>()
        showScreen(
            existingUrl = CHILL_URL,
            onOpen = { url ->
                opened.add(url)
                false
            },
            onCopy = { url -> copied.add(url) }
        )
        waitForText(CHILL_TITLE)
        compose.onNodeWithText(CHILL_TITLE).performClick()

        node(R.string.station_link_unavailable).assertIsDisplayed()
        node(R.string.copy_link).performClick()
        node(R.string.station_link_unavailable).assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(listOf(CHILL_URL), opened)
            assertEquals(listOf(CHILL_URL), copied)
        }
    }

    @Test
    fun exportWritesFileReturnedByDocumentPicker() {
        val file = temporaryFolder.newFile("stations.json")
        val picker = RecordingDocumentPicker(compose.activity, Uri.fromFile(file))
        showScreen(existingUrl = CHILL_URL, picker = picker)
        waitForText(CHILL_TITLE)
        openExport()
        node(R.string.export_stations).performClick()

        val expected = listOf(SyncEntry(CHILL_URL, CHILL_TITLE))
        compose.waitUntil(timeoutMillis = 5_000) {
            StationSyncFile.decode(file.readText(Charsets.UTF_8)) == expected
        }
        compose.runOnIdle {
            assertEquals(Intent.ACTION_CREATE_DOCUMENT, picker.request.action)
            assertEquals("application/json", picker.request.type)
            assertEquals("apple-radio.json", picker.request.getStringExtra(Intent.EXTRA_TITLE))
        }
    }

    @Test
    fun restoresTheUnsavedStationLink() {
        showScreen()
        waitForText(R.string.empty_stations_title)
        node(R.string.add_station).performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement(CHILL_URL)

        restoration.emulateSavedInstanceStateRestore()

        node(R.string.add_station_title).assertIsDisplayed()
        compose.onNode(hasSetTextAction()).assertTextContains(CHILL_URL)
        waitForText(CHILL_TITLE)
        assertTrue(savedStations().isEmpty())
    }

    @Test
    fun showsReadableNameUntilMetadataArrives() {
        showScreen(existingUrl = CHILL_URL, loadPreview = { null })

        waitForText(CHILL_TITLE)
        compose.onNodeWithText(CHILL_URL).assertDoesNotExist()
    }

    @Test
    fun showsSavedPreviewWithoutWaitingForNetwork() {
        var requests = 0
        showScreen(
            existingUrl = CHILL_URL,
            preview = StationPreview(CHILL_TITLE, null, null),
            loadPreview = {
                requests++
                null
            }
        )

        compose.onNodeWithText(CHILL_TITLE).assertIsDisplayed()
        assertEquals(0, requests)
    }

    @Test
    fun failedRefreshKeepsCachedPreview() {
        showScreen(
            existingUrl = CHILL_URL,
            preview = StationPreview(CHILL_TITLE, null, null),
            previewFetchedAt = 0,
            loadPreview = { null }
        )

        waitForText(CHILL_TITLE)
        compose.waitForIdle()
        assertEquals(CHILL_TITLE, savedStations().single().preview?.title)
    }

    @Test
    fun opensExportFromDrawerWithNoStations() {
        showScreen()
        waitForText(R.string.empty_stations_title)

        openExport()

        node(R.string.export_title).assertIsDisplayed()
        node(R.string.export_stations).assertIsNotEnabled()
        node(R.string.sync_explanation).assertDoesNotExist()
        node(R.string.sync_choose_file).assertDoesNotExist()
        node(R.string.back).performClick()
        node(R.string.stations_title).assertIsDisplayed()
    }

    private fun openExport() {
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.open_menu))
            .performClick()
        compose.onNodeWithText("Войти в аккаунт").assertDoesNotExist()
        node(R.string.export_title).performClick()
        waitForText(R.string.export_stations)
    }

    private fun showScreen(
        existingUrl: String? = null,
        preview: StationPreview? = null,
        previewFetchedAt: Long = preview?.let { System.currentTimeMillis() } ?: 0,
        picker: RecordingDocumentPicker? = null,
        onOpen: (String) -> Boolean = { true },
        onCopy: (String) -> Unit = {},
        loadPreview: suspend (String) -> StationPreview? = metadata
    ) {
        if (existingUrl != null) {
            assertTrue(
                StationStore(compose.activity.applicationContext).use {
                    it.save(0, existingUrl, "", preview, previewFetchedAt)
                }
            )
        }
        val viewModel = compose.runOnUiThread {
            ViewModelProvider(compose.activity)[StationsViewModel::class.java]
        }
        val content: @Composable () -> Unit = {
            AppleradioTheme {
                StationsScreen(viewModel, onOpen, onCopy, loadPreview = loadPreview)
            }
        }
        restoration.setContent {
            if (picker == null) {
                content()
            } else {
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker, content = content)
            }
        }
    }

    private fun savedStations(): List<Station> =
        StationStore(compose.activity.applicationContext).use { it.list() }

    private fun node(@StringRes resource: Int) = compose.onNodeWithText(compose.activity.getString(resource))

    private fun waitForText(@StringRes resource: Int) = waitForText(compose.activity.getString(resource))

    private fun waitForText(text: String) {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitUntilEditorCloses(@StringRes title: Int) {
        val text = compose.activity.getString(title)
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
        }
    }

    private class RecordingDocumentPicker(
        activity: Activity,
        destination: Uri
    ) : ActivityResultRegistryOwner {
        lateinit var request: Intent
            private set

        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?
            ) {
                request = contract.createIntent(activity, input)
                dispatchResult(requestCode, Activity.RESULT_OK, Intent().setData(destination))
            }
        }
    }

    private companion object {
        const val CHILL_URL = "https://music.apple.com/tr/station/apple-music-chill/ra.1740614260?l=tr"
        const val CHILL_TITLE = "Apple Music Chill"
        const val APPLE_MUSIC_1_TITLE = "Apple Music 1"
    }
}
