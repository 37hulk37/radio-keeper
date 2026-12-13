package com.hulk.radio.station

import android.app.Application
import android.database.sqlite.SQLiteException
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.hulk.radio.R
import com.hulk.radio.sync.StationSyncStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class StationsViewModel(
    application: Application,
    private val savedState: SavedStateHandle
) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val syncStore = StationSyncStore(appContext)
    private val previewAttempts = mutableSetOf<String>()

    var stations by mutableStateOf<List<Station>?>(null)
        private set
    var loadFailed by mutableStateOf(false)
        private set
    var editorId by mutableStateOf(savedState.get<Long>(EDITOR_ID))
        private set
    var saving by mutableStateOf(false)
        private set
    var saveError by mutableStateOf<Int?>(null)
        private set
    var exporting by mutableStateOf(false)
        private set
    var exportMessage by mutableStateOf<Int?>(null)
        private set
    var syncFileName by mutableStateOf(syncStore.fileName())
        private set
    var syncAutoEnabled by mutableStateOf(syncStore.autoEnabled)
        private set
    var syncMessage by mutableStateOf<SyncMessage?>(null)
        private set
    var syncing by mutableStateOf(false)
        private set

    init {
        loadStations()
    }

    fun loadStations() {
        loadFailed = false
        viewModelScope.launch {
            try {
                stations = withContext(Dispatchers.IO) { StationStore(appContext).use { it.list() } }
            } catch (_: SQLiteException) {
                loadFailed = true
            }
        }
    }

    fun openEditor(id: Long) {
        updateEditor(id)
    }

    fun closeEditor() {
        if (!saving) updateEditor(null)
    }

    fun clearSaveError() {
        saveError = null
    }

    fun saveStation(url: String, preview: StationPreview?) {
        val id = editorId ?: return
        if (saving) return

        val trimmedUrl = url.trim()
        if (!isStationUrl(trimmedUrl)) {
            saveError = R.string.invalid_station_url
            return
        }
        val existing = stations?.firstOrNull { it.id == id }
        val sameUrl = existing?.url == trimmedUrl
        val savedName = if (sameUrl) existing?.name.orEmpty() else ""
        val now = System.currentTimeMillis()
        val savedPreview = preview ?: existing?.takeIf { sameUrl }?.preview
        val savedFetchedAt = if (preview != null) now else existing?.takeIf { sameUrl }?.previewFetchedAt ?: 0
        saving = true
        saveError = null
        viewModelScope.launch {
            try {
                val updated = withContext(Dispatchers.IO) {
                    StationStore(appContext).use { store ->
                        val saved = store.save(
                            id, trimmedUrl, savedName, savedPreview, savedFetchedAt
                        )
                        if (saved) store.list() else null
                    }
                }
                if (updated == null) {
                    saveError = R.string.station_already_saved
                } else {
                    stations = updated
                    updateEditor(null)
                    if (syncAutoEnabled) saveToDisk()
                }
            } catch (_: SQLiteException) {
                saveError = R.string.save_station_failed
            } finally {
                saving = false
            }
        }
    }

    fun refreshPreviewIfNeeded(
        station: Station,
        loadPreview: suspend (String) -> StationPreview?
    ) {
        val fresh = station.preview != null &&
            System.currentTimeMillis() - station.previewFetchedAt in 0L until PREVIEW_TTL_MILLIS
        if (fresh || !previewAttempts.add(station.url)) return
        viewModelScope.launch {
            val preview = loadPreview(station.url) ?: return@launch
            try {
                val updated = withContext(Dispatchers.IO) {
                    StationStore(appContext).use { store ->
                        store.savePreview(station.id, preview, System.currentTimeMillis())
                        store.list()
                    }
                }
                stations = updated
            } catch (_: SQLiteException) {
                // Кэш обновится при следующем запуске, показываем то, что есть в базе.
            }
        }
    }

    //todo: refactor architecture
//    fun exportStations(destination: Uri) {
//        if (exporting) return
//        val snapshot = stations
//        exporting = true
//        exportMessage = null
//        viewModelScope.launch {
//            try {
//                withContext(Dispatchers.IO) {
//                    val saved = snapshot ?: StationStore(appContext).use { it.list() }
//                    writeStationsExport(appContext.contentResolver, destination, saved)
//                }
//                exportMessage = R.string.export_stations_saved
//            } catch (_: IOException) {
//                exportMessage = R.string.export_stations_failed
//            } catch (_: SecurityException) {
//                exportMessage = R.string.export_stations_failed
//            } catch (_: SQLiteException) {
//                exportMessage = R.string.export_stations_failed
//            } finally {
//                exporting = false
//            }
//        }
//    }

    fun clearExportMessage() {
        exportMessage = null
    }

    fun connectSyncFile(uri: Uri) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { syncStore.connect(uri) }
            syncFileName = syncStore.fileName()
            saveToDisk()
        }
    }

    fun saveToDisk() {
        val snapshot = stations ?: return
        if (syncing) return
        syncing = true
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { syncStore.write(snapshot) }
            syncMessage = SyncMessage(if (saved) R.string.sync_saved else R.string.sync_save_failed)
            syncing = false
        }
    }

    fun importFromDisk() {
        if (syncing || syncFileName == null) return
        syncing = true
        viewModelScope.launch {
            val added = withContext(Dispatchers.IO) {
                val entries = syncStore.read() ?: return@withContext null
                StationStore(appContext).use { store ->
                    val known = store.list().mapTo(mutableSetOf(), Station::url)
                    var count = 0
                    entries.forEach { entry ->
                        if (known.add(entry.url) && store.save(0, entry.url, entry.name)) count++
                    }
                    count
                }
            }
            syncing = false
            syncMessage = when {
                added == null -> SyncMessage(R.string.sync_import_failed)
                added == 0 -> SyncMessage(R.string.sync_import_nothing_new)
                else -> {
                    loadStations()
                    SyncMessage(R.string.sync_import_added, added)
                }
            }
        }
    }

    fun setAutoSync(enabled: Boolean) {
        syncAutoEnabled = enabled
        viewModelScope.launch {
            withContext(Dispatchers.IO) { syncStore.autoEnabled = enabled }
        }
    }

    fun disconnectSyncFile() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { syncStore.disconnect() }
            syncFileName = null
            syncMessage = SyncMessage(R.string.sync_disconnected)
        }
    }

    fun clearSyncMessage() {
        syncMessage = null
    }

    private fun updateEditor(id: Long?) {
        savedState[EDITOR_ID] = id
        editorId = id
        saveError = null
    }

    private companion object {
        const val EDITOR_ID = "editorId"
        const val PREVIEW_TTL_MILLIS = 7L * 24 * 60 * 60 * 1000
    }
}

/** Сообщение о синхронизации: текст ресурса и необязательное число (сколько станций импортировано). */
internal data class SyncMessage(@StringRes val text: Int, val count: Int? = null)
