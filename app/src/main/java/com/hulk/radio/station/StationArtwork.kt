package com.hulk.radio.station

import android.util.Log
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URISyntaxException

internal data class StationPreview(
    val title: String?,
    val imageUrl: String?,
    val fallbackImageUrl: String?
)

internal object StationArtwork {
    private val cache = LruCache<String, StationPreview>(100)
    private val radioSchema = Regex(
        """<script\b(?=[^>]*\sid\s*=\s*(["']?)schema:radio-station\1(?=[\s>]))[^>]*>([\s\S]*?)</script\s*>""",
        RegexOption.IGNORE_CASE
    )
    private val requestsCtx = Dispatchers.IO.limitedParallelism(4)

    fun cachedTitle(stationUrl: String): String? = cache.get(stationUrl)?.title

    suspend fun findPreview(stationUrl: String): StationPreview? {
        cache.get(stationUrl)?.let { return it }

        return withContext(requestsCtx) {
            val preview = try {
                fetchPreview(stationUrl)
            } catch (error: IOException) {
                Log.d(TAG, "Apple Music page request failed: ${error.javaClass.simpleName}")
                null
            } catch (_: URISyntaxException) {
                Log.d(TAG, "Apple Music page returned an invalid redirect URL")
                null
            }
            if (preview != null) cache.put(stationUrl, preview)
            preview
        }
    }

    private fun fetchPreview(stationUrl: String): StationPreview? {
        var url = stationUrl
        repeat(4) {
            if (!isStationUrl(url)) return null
            val stationUri = URI(url)
            val connection = stationUri.toURL().openConnection() as HttpURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 5_000
                connection.readTimeout = 5_000
                connection.setRequestProperty("Accept", "text/html")
                when (val status = connection.responseCode) {
                    HttpURLConnection.HTTP_OK -> {
                        val page = connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                            val buffer = CharArray(8_192)
                            buildString {
                                while (length < MAX_PAGE_CHARS) {
                                    val count = reader.read(buffer, 0, minOf(buffer.size, MAX_PAGE_CHARS - length))
                                    if (count < 0) break
                                    appendRange(buffer, 0, count)
                                }
                            }
                        }
                        return parsePage(page).also { preview ->
                            if (preview == null) Log.d(TAG, "Apple Music page has no usable station metadata")
                        }
                    }
                    301, 302, 303, 307, 308 -> {
                        val location = connection.getHeaderField("Location") ?: return null
                        url = stationUri.resolve(URI(location)).toString()
                    }
                    else -> {
                        Log.d(TAG, "Apple Music page returned HTTP $status")
                        return null
                    }
                }
            } finally {
                connection.disconnect()
            }
        }
        return null
    }

    internal fun parsePage(page: String): StationPreview? {
        val metadata = radioSchema.find(page)?.groupValues?.get(2) ?: return null
        val schema = try {
            JSONObject(metadata)
        } catch (_: JSONException) {
            return null
        }
        val title = schema.optString("name").takeIf(String::isNotBlank)
        val image = try {
            URI(schema.optString("image"))
        } catch (_: URISyntaxException) {
            null
        }
        val source = image?.takeIf {
            it.scheme.equals("https", ignoreCase = true) &&
                it.host.orEmpty().endsWith(".mzstatic.com", ignoreCase = true) &&
                it.userInfo == null && (it.port == -1 || it.port == 443)
        }
        // Apple supplies a padded sharing thumbnail in the schema. Its CDN also serves square artwork.
        val artwork = source?.takeIf {
            it.path?.startsWith("/image/thumb/") == true &&
                it.path.substringAfterLast('/').endsWith("wp-60.jpg")
        }?.resolve("512x512sr.webp")
        if (title == null && source == null) return null
        return StationPreview(
            title = title,
            imageUrl = (artwork ?: source)?.toString(),
            fallbackImageUrl = source?.toString()?.takeIf { artwork != null }
        )
    }

    private const val TAG = "StationArtwork"
    private const val MAX_PAGE_CHARS = 512 * 1024
}
