package com.hulk.radio.sync

import com.google.api.client.http.ByteArrayContent
import com.google.api.client.http.HttpTransport
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.model.File

internal class StationDrive(private val transport: HttpTransport = NetHttpTransport()) {
    fun accountId(token: String): String =
        service(token).about()
            .get()
            .setFields("user(permissionId)")
            .execute()
            .user.permissionId

    fun find(token: String): String? {
        val listing = service(token).files().list()
            .setSpaces(APP_DATA_FOLDER)
            .setQ("name = '$FILE_NAME' and trashed = false")
            .setOrderBy("createdTime")
            .setFields("nextPageToken,files(id)")
            .setPageSize(1)

        do {
            val page = listing.execute()
            val id = page.files?.firstOrNull()?.id
            if (id != null) return id
            listing.pageToken = page.nextPageToken
        } while (!listing.pageToken.isNullOrEmpty())
        return null
    }

    fun read(token: String, id: String): DriveDocument {
        val response = service(token).files().get(id).setAlt("media").executeUnparsed()
        try {
            return DriveDocument(DriveBackup.decode(response.parseAsString()), response.headers.getETag())
        } finally {
            response.disconnect()
        }
    }

    fun create(token: String, backup: DriveBackup) {
        val metadata = File().setName(FILE_NAME).setParents(listOf(APP_DATA_FOLDER))
        val upload = service(token).files().create(metadata, content(backup))
        upload.mediaHttpUploader.isDirectUploadEnabled = true
        upload.setFields("id").execute()
    }

    fun update(token: String, id: String, etag: String?, backup: DriveBackup) {
        val upload = service(token).files().update(id, null, content(backup))
        upload.mediaHttpUploader.isDirectUploadEnabled = true
        upload.requestHeaders.ifMatch = etag
        upload.setFields("id").execute()
    }

    private fun service(token: String): Drive =
        Drive.Builder(transport, GsonFactory.getDefaultInstance()) { request ->
            request.headers.authorization = "Bearer $token"
        }.setApplicationName("Radio Keeper").build()

    private fun content(backup: DriveBackup): ByteArrayContent =
        ByteArrayContent.fromString("application/json; charset=utf-8", backup.encode())

    private companion object {
        const val FILE_NAME = "apple-radio.json"
        const val APP_DATA_FOLDER = "appDataFolder"
    }
}

internal data class DriveDocument(val backup: DriveBackup, val etag: String?)
