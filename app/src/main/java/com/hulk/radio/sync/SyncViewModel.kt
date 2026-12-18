package com.hulk.radio.sync

import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteException
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.database.sqlite.transaction
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.api.client.http.HttpResponseException
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.hulk.radio.R
import com.hulk.radio.station.StationStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONException
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal class SyncViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val preferences = appContext.getSharedPreferences("google_drive_sync", Context.MODE_PRIVATE)
    private val authorization by lazy { Identity.getAuthorizationClient(appContext) }
    private val drive by lazy { StationDrive() }
    private var accountId by mutableStateOf(preferences.getString(ACCOUNT_KEY, null))
    private var syncRequested = false
    private var awaitingConsent = false

    val connected: Boolean get() = accountId != null

    var syncing by mutableStateOf(false)
        private set
    var status by mutableStateOf<Int?>(null)
        private set
    var authorizationIntent by mutableStateOf<PendingIntent?>(null)
        private set

    fun connect(onStationsChanged: () -> Unit) {
        runSync(onStationsChanged) {
            val result = authorize()
            val resolution = result.pendingIntent
            if (resolution != null) {
                awaitingConsent = true
                authorizationIntent = resolution
                return@runSync
            }
            sync(result, allowNewAccount = !connected, onStationsChanged = onStationsChanged)
        }
    }

    fun authorizationLaunched() {
        authorizationIntent = null
    }

    fun completeConnection(data: Intent?, onStationsChanged: () -> Unit) {
        awaitingConsent = false
        if (data == null) {
            status = R.string.sync_connect_again
            return
        }

        runSync(onStationsChanged) {
            val result = authorization.getAuthorizationResultFromIntent(data)
            sync(result, allowNewAccount = !connected, onStationsChanged = onStationsChanged)
        }
    }

    fun synchronize(onStationsChanged: () -> Unit) {
        if (accountId == null || awaitingConsent) return
        if (syncing) {
            syncRequested = true
            return
        }

        runSync(onStationsChanged) {
            sync(authorize(), allowNewAccount = false, onStationsChanged = onStationsChanged)
        }
    }

    fun disconnect() {
        if (syncing) return

        accountId = null
        preferences.edit().remove(ACCOUNT_KEY).remove(URLS_KEY).apply()
        status = R.string.sync_disconnected
    }

    private fun runSync(onStationsChanged: () -> Unit, operation: suspend () -> Unit) {
        if (syncing || awaitingConsent) return

        syncing = true
        status = null
        viewModelScope.launch {
            try {
                operation()
            } catch (error: HttpResponseException) {
                status = if (error.statusCode == 401) R.string.sync_connect_again else R.string.sync_failed
            } catch (error: ApiException) {
                status = when (error.statusCode) {
                    CommonStatusCodes.DEVELOPER_ERROR -> R.string.sync_configuration_failed
                    else -> R.string.sync_connect_failed
                }
            } catch (_: IOException) {
                status = R.string.sync_failed
            } catch (_: SQLiteException) {
                status = R.string.sync_failed
            } catch (_: JSONException) {
                status = R.string.sync_invalid_backup
            } catch (_: IllegalArgumentException) {
                status = R.string.sync_invalid_backup
            } finally {
                syncing = false
                if (syncRequested) {
                    syncRequested = false
                    synchronize(onStationsChanged)
                }
            }
        }
    }

    private suspend fun sync(
        result: AuthorizationResult,
        allowNewAccount: Boolean,
        onStationsChanged: () -> Unit
    ) {
        val token = result.accessToken
        if (token == null || DRIVE_SCOPE !in result.grantedScopes.orEmpty()) {
            status = R.string.sync_connect_again
            return
        }

        val authorizedId = withContext(Dispatchers.IO) { drive.accountId(token) }
        if (authorizedId != accountId) {
            if (!allowNewAccount) {
                status = R.string.sync_connect_again
                return
            }
            accountId = authorizedId
            preferences.edit().putString(ACCOUNT_KEY, authorizedId).remove(URLS_KEY).apply()
        }

        val previousUrls = preferences.getStringSet(URLS_KEY, null)
        val (baseline, changed) = withContext(Dispatchers.IO) {
            val fileId = drive.find(token)
            val remote = fileId?.let { drive.read(token, it) }
            val local = StationStore(appContext).use { it.namesByUrl() }
            val backup = (remote?.backup ?: DriveBackup()).merge(local, previousUrls)
            if (fileId == null) {
                drive.create(token, backup)
            } else if (remote != null && backup != remote.backup) {
                drive.update(token, fileId, remote.etag, backup)
            }
            applyBackup(backup, local)
        }
        preferences.edit().putStringSet(URLS_KEY, baseline.toSet()).apply()
        if (changed) onStationsChanged()
        status = R.string.sync_saved
    }

    private suspend fun authorize(): AuthorizationResult = suspendCancellableCoroutine { continuation ->
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(DRIVE_SCOPE)))
            .build()
        authorization.authorize(request)
            .addOnSuccessListener { continuation.resume(it) }
            .addOnFailureListener { continuation.resumeWithException(it) }
            .addOnCanceledListener { continuation.cancel() }
    }

    private fun applyBackup(backup: DriveBackup, local: Map<String, String>): Pair<Set<String>, Boolean> =
        StationStore(appContext).use { store ->
            store.writableDatabase.transaction {
                // A local edit during the upload is picked up by the next synchronization.
                if (store.namesByUrl() != local) return@transaction local.keys to false

                val removed = local.keys - backup.stations.keys
                val added = backup.stations.filterKeys { it !in local }
                for (url in removed) store.deleteByUrl(url)
                for ((url, name) in added) store.save(0L, url, name)
                backup.stations.keys to (removed.isNotEmpty() || added.isNotEmpty())
            }
        }

    private fun StationStore.namesByUrl(): Map<String, String> = list().associate { it.url to it.name }

    private companion object {
        const val DRIVE_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
        const val ACCOUNT_KEY = "account"
        const val URLS_KEY = "synced_urls"
    }
}
