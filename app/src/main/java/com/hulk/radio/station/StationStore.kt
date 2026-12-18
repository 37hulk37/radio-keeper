package com.hulk.radio.station

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.net.URI

internal data class Station(
    val id: Long,
    val url: String,
    val name: String,
    val preview: StationPreview? = null,
    val previewFetchedAt: Long = 0
)

internal const val EXAMPLE_STATION_URL = "https://music.apple.com/us/station/apple-music-1/ra.978194965"

internal fun isStationUrl(value: String): Boolean {
    val uri = runCatching { URI(value) }.getOrNull() ?: return false
    val segments = uri.path.orEmpty().split('/').filter(String::isNotEmpty)
    val stationIndex = segments.indexOf("station")
    return uri.scheme.equals("https", ignoreCase = true) &&
        uri.host.equals("music.apple.com", ignoreCase = true) &&
        uri.userInfo == null && (uri.port == -1 || uri.port == 443) &&
        stationIndex in 0..1 && stationIndex < segments.lastIndex
}

internal fun readableStationName(url: String): String {
    val segments = runCatching { URI(url) }.getOrNull()
        ?.path.orEmpty().split('/').filter(String::isNotEmpty)
    val stationIndex = segments.indexOf("station")
    if (stationIndex < 0 || stationIndex + 2 >= segments.size) return ""
    return segments[stationIndex + 1].split('-').filter(String::isNotEmpty)
        .joinToString(" ") { word -> word.replaceFirstChar { it.titlecase() } }
}

internal class StationStore(context: Context) :
    SQLiteOpenHelper(context, "stations.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE stations (
                id INTEGER PRIMARY KEY,
                url TEXT NOT NULL UNIQUE,
                name TEXT NOT NULL,
                title TEXT,
                image_url TEXT,
                fallback_image_url TEXT,
                preview_fetched_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE stations ADD COLUMN title TEXT")
            db.execSQL("ALTER TABLE stations ADD COLUMN image_url TEXT")
            db.execSQL("ALTER TABLE stations ADD COLUMN fallback_image_url TEXT")
            db.execSQL("ALTER TABLE stations ADD COLUMN preview_fetched_at INTEGER NOT NULL DEFAULT 0")
        }
    }

    fun list(): List<Station> = readableDatabase.query(
        "stations", COLUMNS, null, null, null, null, "id DESC"
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                add(
                    Station(
                        id = cursor.getLong(0),
                        url = cursor.getString(1),
                        name = cursor.getString(2),
                        preview = readPreview(cursor),
                        previewFetchedAt = cursor.getLong(6)
                    )
                )
            }
        }
    }

    fun save(
        id: Long,
        url: String,
        name: String,
        preview: StationPreview? = null,
        fetchedAt: Long = 0
    ): Boolean {
        val values = ContentValues().apply {
            put("url", url)
            put("name", name)
            put("title", preview?.title)
            put("image_url", preview?.imageUrl)
            put("fallback_image_url", preview?.fallbackImageUrl)
            put("preview_fetched_at", fetchedAt)
        }
        val db = writableDatabase
        if (id == 0L) {
            return db.insertWithOnConflict(
                "stations", null, values, SQLiteDatabase.CONFLICT_IGNORE
            ) != -1L
        }
        return db.updateWithOnConflict(
            "stations", values, "id = ?", arrayOf(id.toString()), SQLiteDatabase.CONFLICT_IGNORE
        ) == 1
    }

    fun deleteByUrl(url: String): Boolean =
        writableDatabase.delete("stations", "url = ?", arrayOf(url)) > 0

    fun savePreview(id: Long, preview: StationPreview, fetchedAt: Long): Boolean {
        val values = ContentValues().apply {
            put("title", preview.title)
            put("image_url", preview.imageUrl)
            put("fallback_image_url", preview.fallbackImageUrl)
            put("preview_fetched_at", fetchedAt)
        }
        return writableDatabase.updateWithOnConflict(
            "stations", values, "id = ?", arrayOf(id.toString()), SQLiteDatabase.CONFLICT_IGNORE
        ) == 1
    }

    private fun readPreview(cursor: Cursor): StationPreview? {
        val title = cursor.getString(3)
        val imageUrl = cursor.getString(4)
        val fallbackImageUrl = cursor.getString(5)
        if (title == null && imageUrl == null && fallbackImageUrl == null) return null
        return StationPreview(title, imageUrl, fallbackImageUrl)
    }

    private companion object {
        val COLUMNS = arrayOf(
            "id", "url", "name", "title", "image_url", "fallback_image_url", "preview_fetched_at"
        )
    }
}
