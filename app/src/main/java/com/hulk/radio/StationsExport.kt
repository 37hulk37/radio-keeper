package com.hulk.radio

import android.content.ContentResolver
import android.net.Uri
import java.io.IOException
import androidx.core.net.toUri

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
                cachedTitle(station.url) ?: titleFromUrl(station.url)
            }.replace('\r', ' ').replace('\n', ' ')
            if (name.isNotBlank()) {
                writer.appendLine(name)
            }
            writer.appendLine(station.url)
        }
    }
}

private fun titleFromUrl(url: String): String {
    val segments = url.toUri().pathSegments
    val stationIndex = segments.indexOf("station")
    if (stationIndex == -1 || stationIndex + 2 >= segments.size) return ""
    return segments[stationIndex + 1].split('-').joinToString(" ") { word ->
        word.replaceFirstChar { it.titlecase() }
    }
}
