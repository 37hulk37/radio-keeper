package com.hulk.radio

import android.content.ContentResolver
import android.net.Uri
import java.io.IOException

internal fun writeStationsExport(
    resolver: ContentResolver,
    destination: Uri,
    stations: List<Station>
) {
    val output = resolver.openOutputStream(destination)
        ?: throw IOException("Could not open station export")
    output.bufferedWriter(Charsets.UTF_8).use { writer ->
        stations.forEachIndexed { index, station ->
            if (index > 0) writer.newLine()
            val name = station.name.replace(Regex("[\\r\\n]+"), " ")
            if (name.isNotBlank()) {
                writer.appendLine(name)
            }
            writer.appendLine(station.url)
        }
    }
}
