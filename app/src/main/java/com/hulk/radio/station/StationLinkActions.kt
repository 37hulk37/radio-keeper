package com.hulk.radio.station

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri

internal class StationLinkActions(private val activity: Activity) {
    fun open(url: String): Boolean {
        val stationUri = url.toUri()
        val appleMusicIntent = Intent(Intent.ACTION_VIEW, stationUri)
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .setPackage(APPLE_MUSIC_PACKAGE)
        if (tryOpen(appleMusicIntent)) return true

        // A hostless HTTPS intent matches browsers without matching site-specific app links.
        val browserIntent = Intent(Intent.ACTION_VIEW, "https:".toUri())
            .addCategory(Intent.CATEGORY_BROWSABLE)
        val packageManager = activity.packageManager
        val browsers = packageManager.queryIntentActivities(browserIntent, PackageManager.MATCH_DEFAULT_ONLY)
        val defaultBrowser = packageManager.resolveActivity(browserIntent, PackageManager.MATCH_DEFAULT_ONLY)
        val browser = browsers.firstOrNull {
            it.activityInfo.packageName == defaultBrowser?.activityInfo?.packageName
        } ?: browsers.firstOrNull() ?: return false

        val webIntent = Intent(browserIntent)
            .setData(stationUri)
            .setPackage(browser.activityInfo.packageName)
        return tryOpen(webIntent)
    }

    fun copy(url: String) {
        activity.getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText("Apple Music", url))
    }

    private fun tryOpen(intent: Intent): Boolean = try {
        activity.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    private companion object {
        const val APPLE_MUSIC_PACKAGE = "com.apple.android.music"
    }
}
