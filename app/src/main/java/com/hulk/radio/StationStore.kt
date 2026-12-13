package com.hulk.radio

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.net.URI

internal data class Station(
    val id: Long,
    val url: String,
    val name: String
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

internal class StationStore(context: Context) :
    SQLiteOpenHelper(context, "stations.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE stations (
                id INTEGER PRIMARY KEY,
                url TEXT NOT NULL UNIQUE,
                name TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("Unsupported stations database migration from $oldVersion to $newVersion")
    }

    fun list(): List<Station> = readableDatabase.query(
        "stations", arrayOf("id", "url", "name"), null, null, null, null, "id DESC"
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                add(Station(cursor.getLong(0), cursor.getString(1), cursor.getString(2)))
            }
        }
    }

    fun save(id: Long, url: String, name: String): Boolean {
        val values = ContentValues().apply {
            put("url", url)
            put("name", name)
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
}
