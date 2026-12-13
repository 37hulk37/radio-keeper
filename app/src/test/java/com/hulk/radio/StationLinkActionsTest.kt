package com.hulk.radio

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import com.hulk.radio.station.EXAMPLE_STATION_URL
import com.hulk.radio.station.StationLinkActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class StationLinkActionsTest {
    private val url = "${EXAMPLE_STATION_URL}?l=ru&at=example"

    @Test
    fun opensAppleMusicWithoutStartingAvailableBrowser() {
        Robolectric.buildActivity(RecordingActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            addBrowser(activity)
            assertTrue(StationLinkActions(activity).open(url))

            assertEquals(listOf(APPLE_MUSIC), activity.startedIntents.map { it.`package` })
            assertEquals(url, activity.startedIntents.single().dataString)
        }
    }

    @Test
    fun fallsBackToBrowserUsingSameLink() {
        Robolectric.buildActivity(RecordingActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            addBrowser(activity)
            activity.reject(APPLE_MUSIC)
            assertTrue(StationLinkActions(activity).open(url))

            assertEquals(listOf(APPLE_MUSIC, BROWSER), activity.startedIntents.map { it.`package` })
            assertEquals(listOf(url, url), activity.startedIntents.map { it.dataString })
        }
    }

    @Test
    fun returnsFailureWhenNeitherAppCanOpenLink() {
        Robolectric.buildActivity(RecordingActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            addBrowser(activity)
            activity.reject(APPLE_MUSIC, BROWSER)
            val links = StationLinkActions(activity)

            assertFalse(links.open(url))
            assertEquals(listOf(APPLE_MUSIC, BROWSER), activity.startedIntents.map { it.`package` })

            links.copy(url)
            val clipboard = activity.getSystemService(ClipboardManager::class.java)
            assertEquals(url, clipboard.primaryClip!!.getItemAt(0).text.toString())
        }
    }

    private fun addBrowser(activity: Activity) {
        val component = ComponentName(BROWSER, "$BROWSER.MainActivity")
        val packages = shadowOf(activity.packageManager)
        packages.addActivityIfNotPresent(component).exported = true
        packages.addIntentFilterForActivity(component, IntentFilter(Intent.ACTION_VIEW).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            addCategory(Intent.CATEGORY_BROWSABLE)
            addDataScheme("https")
        })
    }

    class RecordingActivity : Activity() {
        val startedIntents = mutableListOf<Intent>()
        private val unavailable = mutableSetOf<String>()

        fun reject(vararg packages: String) {
            unavailable.addAll(packages)
        }

        override fun startActivity(intent: Intent) {
            startedIntents.add(Intent(intent))
            if (intent.`package` in unavailable) throw ActivityNotFoundException()
        }
    }

    private companion object {
        const val APPLE_MUSIC = "com.apple.android.music"
        const val BROWSER = "com.example.browser"
    }
}
