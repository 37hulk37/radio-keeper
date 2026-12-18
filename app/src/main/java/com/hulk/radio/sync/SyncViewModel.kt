package com.hulk.radio.sync

import android.app.Application
import android.database.sqlite.SQLiteException
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.database.sqlite.transaction
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hulk.radio.R
import com.hulk.radio.station.Station
import com.hulk.radio.station.StationStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class SyncViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val syncStore = StationSyncStore(appContext)

    var syncFileName by mutableStateOf<String?>(null)
        private set
    var syncAutoEnabled by mutableStateOf(syncStore.autoEnabled)
        private set
    var syncMessage by mutableStateOf<SyncMessage?>(null)
        private set
    var syncing by mutableStateOf(false)
        private set

    init {
        runSyncOperation {
            syncFileName = withContext(Dispatchers.IO) { syncStore.fileName() }
        }
    }

    fun connectSyncFile(uri: Uri) {
        runSyncOperation {
            syncFileName = withContext(Dispatchers.IO) {
                syncStore.connect(uri)
                syncStore.fileName()
            }
            writeCurrentStations()
        }
    }

    fun saveToDisk() {
        runSyncOperation { writeCurrentStations() }
    }

    fun importFromDisk(onStationsImported: () -> Unit) {
        if (syncFileName == null) return

        runSyncOperation {
            val added = try {
                withContext(Dispatchers.IO) {
                    syncStore.read()?.let(::importEntries)
                }
            } catch (_: SQLiteException) {
                null
            }
            syncMessage = when (added) {
                null -> SyncMessage(R.string.sync_import_failed)
                0 -> SyncMessage(R.string.sync_import_nothing_new)
                else -> SyncMessage(R.string.sync_import_added, added)
            }
            if (added != null && added > 0) onStationsImported()
        }
    }

    fun setAutoSync(enabled: Boolean) {
        syncAutoEnabled = enabled
        viewModelScope.launch {
            withContext(Dispatchers.IO) { syncStore.autoEnabled = enabled }
        }
    }

    fun disconnectSyncFile() {
        runSyncOperation {
            withContext(Dispatchers.IO) { syncStore.disconnect() }
            syncFileName = null
            syncMessage = SyncMessage(R.string.sync_disconnected)
        }
    }

    fun clearSyncMessage() {
        syncMessage = null
    }

    private fun runSyncOperation(operation: suspend () -> Unit) {
        if (syncing) return

        syncing = true
        viewModelScope.launch {
            try {
                operation()
            } finally {
                syncing = false
            }
        }
    }

    private suspend fun writeCurrentStations() {
        val saved = try {
            withContext(Dispatchers.IO) {
                val current = StationStore(appContext).use { it.list() }
                syncStore.write(current)
            }
        } catch (_: SQLiteException) {
            false
        }
        syncMessage = SyncMessage(if (saved) R.string.sync_saved else R.string.sync_save_failed)
    }

    private fun importEntries(entries: List<SyncEntry>): Int =
        StationStore(appContext).use { store ->
            store.writableDatabase.transaction {
                val known = store.list().mapTo(mutableSetOf(), Station::url)
                var added = 0
                for (entry in entries) {
                    if (known.add(entry.url) && store.save(0, entry.url, entry.name)) added++
                }
                added
            }
        }
}

internal data class SyncMessage(@param:StringRes val text: Int, val count: Int? = null)
