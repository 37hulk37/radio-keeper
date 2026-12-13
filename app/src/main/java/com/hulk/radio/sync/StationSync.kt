package com.hulk.radio.sync

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.hulk.radio.station.Station
import com.hulk.radio.station.isStationUrl
import org.json.JSONObject

internal data class SyncEntry(val url: String, val name: String)

/**
 * Файл синхронизации — обычный JSON, который лежит в облаке пользователя:
 * `{"version":1,"stations":[{"url":"...","name":"..."}]}`.
 * Простой список ссылок построчно тоже читаем, чтобы импортировать файл,
 * сохранённый экспортом прошлой версии.
 */
internal object StationSyncFile {
    const val DEFAULT_NAME = "apple-radio.json"

    private const val VERSION_KEY = "version"
    private const val VERSION = 1
    private const val STATIONS_KEY = "stations"
    private const val URL_KEY = "url"
    private const val NAME_KEY = "name"

    fun encode(stations: List<Station>): String {
        val body = stations.joinToString(",\n") { station ->
            buildString {
                append("    {\"url\": ").append(quoted(station.url))
                if (station.name.isNotBlank()) {
                    append(", \"name\": ").append(quoted(station.name))
                }
                append('}')
            }
        }
        return buildString {
            append("{\n")
            append("  \"").append(VERSION_KEY).append("\": ").append(VERSION).append(",\n")
            append("  \"").append(STATIONS_KEY).append("\": [\n")
            if (body.isNotEmpty()) append(body).append('\n')
            append("  ]\n")
            append("}\n")
        }
    }

    private fun quoted(value: String): String = buildString {
        append('"')
        value.forEach { char ->
            when (char) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (char < ' ') {
                    append(String.format("\\u%04x", char.code))
                } else {
                    append(char)
                }
            }
        }
        append('"')
    }

    fun decode(text: String): List<SyncEntry> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()
        val entries = runCatching { parseJson(trimmed) }.getOrNull() ?: parseLines(trimmed)
        return entries.filter { isStationUrl(it.url) }.distinctBy { it.url }
    }

    private fun parseJson(text: String): List<SyncEntry> {
        val array = JSONObject(text).optJSONArray(STATIONS_KEY) ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val url = item.optString(URL_KEY).trim()
                if (url.isEmpty()) continue
                add(SyncEntry(url, item.optString(NAME_KEY).trim()))
            }
        }
    }

    private fun parseLines(text: String): List<SyncEntry> = text.lineSequence()
        .map(String::trim)
        .filter(String::isNotEmpty)
        .filter(::isStationUrl)
        .map { SyncEntry(it, "") }
        .toList()
}

/**
 * Связка с файлом, выбранным через системный диалог. Разрешение на файл
 * сохраняется между запусками, поэтому дальше приложение работает с ним само.
 */
internal class StationSyncStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var autoEnabled: Boolean
        get() = prefs.getBoolean(AUTO_KEY, false)
        set(value) {
            prefs.edit().putBoolean(AUTO_KEY, value).apply()
        }

    fun fileUri(): Uri? = prefs.getString(URI_KEY, null)?.let(Uri::parse)

    fun fileName(): String? {
        val uri = fileUri() ?: return null
        val fromProvider = runCatching {
            appContext.contentResolver
                .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        }.getOrNull()
        return fromProvider?.takeIf(String::isNotBlank)
            ?: uri.lastPathSegment?.substringAfterLast('/')?.let(Uri::decode)?.takeIf(String::isNotBlank)
    }

    fun connect(uri: Uri) {
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        prefs.edit().putString(URI_KEY, uri.toString()).apply()
    }

    fun disconnect() {
        val uri = fileUri()
        if (uri != null) {
            runCatching {
                appContext.contentResolver.releasePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
        }
        prefs.edit().remove(URI_KEY).apply()
    }

    fun write(stations: List<Station>): Boolean {
        val uri = fileUri() ?: return false
        val content = StationSyncFile.encode(stations)
        return runCatching {
            openForWriting(uri)?.use { stream ->
                stream.writer(Charsets.UTF_8).use { it.write(content) }
            } != null
        }.getOrDefault(false)
    }

    fun read(): List<SyncEntry>? {
        val uri = fileUri() ?: return null
        return runCatching {
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
                stream.reader(Charsets.UTF_8).use { StationSyncFile.decode(it.readText()) }
            }
        }.getOrNull()
    }

    // "wt" обрезает файл до нуля; не все облачные провайдеры его понимают,
    // поэтому пробуем "wt", а если провайдер отказал — обычную запись "w".
    private fun openForWriting(uri: Uri) = runCatching {
        appContext.contentResolver.openOutputStream(uri, "wt")
    }.getOrNull() ?: appContext.contentResolver.openOutputStream(uri, "w")

    private companion object {
        const val PREFS_NAME = "sync"
        const val URI_KEY = "file_uri"
        const val AUTO_KEY = "auto"
    }
}
