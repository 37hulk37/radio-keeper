package com.hulk.radio.export

import android.content.ContentResolver
import android.net.Uri
import com.hulk.radio.station.Station
import com.hulk.radio.station.StationArtwork
import com.hulk.radio.station.readableStationName
import java.io.IOException

internal fun writeStationsExport(
    resolver: ContentResolver,
    destination: Uri,
    stations: List<Station>,
    cachedTitle: (String) -> String? = StationArtwork::cachedTitle
) {
    val output = resolver.openOutputStream(destination)
        ?: throw IOException("Could not open station export")
    output.bufferedWriter(Charsets.UTF_8).use { writer ->
        stations.forEachIndexed { index, station ->
            if (index > 0) writer.newLine()
            val name = station.name.ifBlank {
                station.preview?.title ?: cachedTitle(station.url) ?: readableStationName(station.url)
            }.replace('\r', ' ').replace('\n', ' ')
            if (name.isNotBlank()) {
                writer.appendLine(name)
            }
            writer.appendLine(station.url)
        }
    }
}
