package com.hulk.radio.export

import android.content.ContentResolver
import android.net.Uri
import com.hulk.radio.station.Station
import com.hulk.radio.station.StationArtwork
import com.hulk.radio.station.readableStationName
import com.hulk.radio.sync.StationSyncFile
import java.io.IOException

internal fun writeStationsExport(
    resolver: ContentResolver,
    destination: Uri,
    stations: List<Station>,
    cachedTitle: (String) -> String? = StationArtwork::cachedTitle
) {
    val namedStations = stations.map { station ->
        val name = station.name.ifBlank {
            station.preview?.title ?: cachedTitle(station.url) ?: readableStationName(station.url)
        }
        station.copy(name = name)
    }
    val output = resolver.openOutputStream(destination)
        ?: throw IOException("Could not open station export")
    output.bufferedWriter(Charsets.UTF_8).use { writer ->
        writer.write(StationSyncFile.encode(namedStations))
    }
}
