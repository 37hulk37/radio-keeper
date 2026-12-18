package com.hulk.radio

import com.hulk.radio.sync.DriveBackup
import com.hulk.radio.sync.StationDrive
import com.google.api.client.http.GenericUrl
import com.google.api.client.testing.http.MockHttpTransport
import com.google.api.client.testing.http.MockLowLevelHttpRequest
import com.google.api.client.testing.http.MockLowLevelHttpResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class StationSyncTest {
    private val chillUrl = "https://music.apple.com/tr/station/apple-music-chill/ra.1740614260"
    private val discoveryUrl = "https://music.apple.com/us/station/discovery-station/ra.example"

    @Test
    fun cloudBackupReadsExistingExportAndMergesLocalStations() {
        val export = """{"version":1,"stations":[{"url":"$chillUrl","name":"Вечерний эфир"}]}"""
        val merged = DriveBackup.decode(export).merge(mapOf(discoveryUrl to "Открытия"), previousUrls = null)

        assertEquals(mapOf(chillUrl to "Вечерний эфир", discoveryUrl to "Открытия"), merged.stations)
        assertEquals(merged, DriveBackup.decode(merged.encode()))
    }

    @Test
    fun changingStationLinkDoesNotRestoreOldLinkOnAnotherDevice() {
        val cloud = DriveBackup(mapOf(chillUrl to "Вечерний эфир"))
        val edited = cloud.merge(mapOf(discoveryUrl to ""), previousUrls = setOf(chillUrl))
        val otherDevice = DriveBackup.decode(edited.encode())
            .merge(mapOf(chillUrl to "Вечерний эфир"), previousUrls = setOf(chillUrl))

        assertEquals(mapOf(discoveryUrl to ""), otherDevice.stations)
        assertEquals(setOf(chillUrl), otherDevice.removedUrls)
    }

    @Test
    fun looksUpAppDataAndWritesTheSameDriveFile() {
        val etag = '"' + "revision" + '"'
        val backup = DriveBackup(mapOf(chillUrl to "Вечерний эфир"))
        val requests = mutableListOf<Pair<String, MockLowLevelHttpRequest>>()
        val responses = ArrayDeque(listOf(
            """{"user":{"permissionId":"account-1"}}""",
            """{"files":[]}""",
            """{"id":"backup-id"}""",
            """{"files":[],"nextPageToken":"next"}""",
            """{"files":[{"id":"backup-id"}]}""",
            backup.encode(),
            """{"id":"backup-id"}"""
        ))
        val transport = object : MockHttpTransport() {
            override fun supportsMethod(method: String): Boolean = method != "PATCH"

            override fun buildRequest(method: String, url: String): MockLowLevelHttpRequest {
                val response = MockLowLevelHttpResponse()
                    .setContentType("application/json; charset=utf-8")
                    .setContent(responses.removeFirst())
                    .addHeader("ETag", etag)
                val request = MockLowLevelHttpRequest(url).setResponse(response)
                requests.add(method to request)
                return request
            }
        }
        val drive = StationDrive(transport)

        assertEquals("account-1", drive.accountId("token"))
        assertEquals(null, drive.find("token"))
        drive.create("token", backup)
        val fileId = checkNotNull(drive.find("token"))
        val remote = drive.read("token", fileId)
        assertEquals(backup, remote.backup)
        drive.update("token", fileId, remote.etag, backup)

        val (_, list) = requests[1]
        assertEquals("appDataFolder", GenericUrl(list.url).getFirst("spaces"))
        assertEquals("Bearer token", list.getFirstHeaderValue("Authorization"))
        val (_, create) = requests[2]
        assertEquals("multipart", GenericUrl(create.url).getFirst("uploadType"))
        assertEquals("Bearer token", create.getFirstHeaderValue("Authorization"))
        assertTrue(create.contentAsString.contains("apple-radio.json"))
        assertTrue(create.contentAsString.contains("appDataFolder"))
        assertEquals("next", GenericUrl(requests[4].second.url).getFirst("pageToken"))
        val (method, update) = requests.last()
        assertEquals("POST", method)
        assertEquals("PATCH", update.getFirstHeaderValue("X-HTTP-Method-Override"))
        assertEquals("backup-id", GenericUrl(update.url).pathParts.last())
        assertEquals(etag, update.getFirstHeaderValue("If-Match"))
        assertEquals("Bearer token", update.getFirstHeaderValue("Authorization"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun refusesUnknownCloudBackupVersion() {
        DriveBackup.decode("""{"version":2,"stations":[]}""")
    }

    @Test(expected = org.json.JSONException::class)
    fun refusesIncompleteCloudBackup() {
        DriveBackup.decode("""{"version":1}""")
    }
}
