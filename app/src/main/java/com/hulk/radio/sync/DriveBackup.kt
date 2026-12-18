package com.hulk.radio.sync

import com.hulk.radio.station.isStationUrl
import org.json.JSONArray
import org.json.JSONObject

internal data class DriveBackup(
    val stations: Map<String, String> = emptyMap(),
    val removedUrls: Set<String> = emptySet()
) {
    fun merge(local: Map<String, String>, previousUrls: Set<String>?): DriveBackup {
        val addedLocally = previousUrls?.let { local.keys - it }.orEmpty()
        val removedLocally = previousUrls?.let { it - local.keys }.orEmpty()
        val removed = (removedUrls + removedLocally) - addedLocally
        val names = local.mapValues { (url, name) -> name.ifBlank { stations[url].orEmpty() } }
        return DriveBackup((stations + names) - removed, removed)
    }

    fun encode(): String = JSONObject()
        .put("version", 1)
        .put("stations", JSONArray().apply {
            for ((url, name) in stations) {
                put(JSONObject().put("url", url).put("name", name))
            }
        })
        .put("removedUrls", JSONArray(removedUrls.toList()))
        .toString()

    companion object {
        fun decode(text: String): DriveBackup {
            val root = JSONObject(text)
            require(root.opt("version") == 1) { "Unsupported Drive backup version" }
            val entries = root.getJSONArray("stations")
            val stations = buildMap {
                for (index in 0 until entries.length()) {
                    val entry = entries.getJSONObject(index)
                    val url = entry.getString("url")
                    require(isStationUrl(url)) { "Invalid station URL in Drive backup" }
                    put(url, entry.optString("name"))
                }
            }
            val removed = root.optJSONArray("removedUrls")
            require(!root.has("removedUrls") || removed != null) { "Invalid removed URLs" }
            val removedUrls = buildSet {
                if (removed != null) {
                    for (index in 0 until removed.length()) {
                        val url = removed.getString(index)
                        require(isStationUrl(url)) { "Invalid removed URL in Drive backup" }
                        add(url)
                    }
                }
            }
            return DriveBackup(stations - removedUrls, removedUrls)
        }
    }
}
