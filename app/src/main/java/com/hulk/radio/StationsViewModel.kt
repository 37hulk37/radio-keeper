package com.hulk.radio

import android.app.Application
import android.database.sqlite.SQLiteException
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class StationsViewModel(
    application: Application,
    private val savedState: SavedStateHandle
) : AndroidViewModel(application) {
    private val appContext = application.applicationContext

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

    fun saveStation(url: String) {
        val id = editorId ?: return
        if (saving) return

        val trimmedUrl = url.trim()
        if (!isStationUrl(trimmedUrl)) {
            saveError = R.string.invalid_station_url
            return
        }
        val savedName = stations?.firstOrNull { it.id == id && it.url == trimmedUrl }?.name.orEmpty()
        saving = true
        saveError = null
        viewModelScope.launch {
            try {
                val updated = withContext(Dispatchers.IO) {
                    StationStore(appContext).use { store ->
                        if (store.save(id, trimmedUrl, savedName)) store.list() else null
                    }
                }
                if (updated == null) {
                    saveError = R.string.station_already_saved
                } else {
                    stations = updated
                    updateEditor(null)
                }
            } catch (_: SQLiteException) {
                saveError = R.string.save_station_failed
            } finally {
                saving = false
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

    private fun updateEditor(id: Long?) {
        savedState[EDITOR_ID] = id
        editorId = id
        saveError = null
    }

    private companion object {
        const val EDITOR_ID = "editorId"
    }
}
