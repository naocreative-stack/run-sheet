package com.naocreative.runsheet

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightFileShare
import com.thelightphone.sdk.LightViewModel
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException

data class RunSheetUi(
    val library: RunLibrary? = null,
    val saving: Boolean = false,
    val error: String? = null,
    val checkingImports: Boolean = false,
    val importError: String? = null,
) {
    val sheet: RunSheet? get() = library?.selectedRun?.sheet
    val keepScreenAwake: Boolean get() = library?.keepScreenAwake == true
    val keepActiveScreenAwake: Boolean get() = keepScreenAwake && sheet?.current != null
}

class RunSheetViewModel(
    dataStore: DataStore<Preferences>,
    private val files: LightFileShare,
) : LightViewModel<Unit>() {
    private val store = RunLibraryStore(dataStore)
    private val mutableUi = MutableStateFlow(RunSheetUi())
    private var observation: Job? = null
    private var pendingUploadCheck = false
    val ui = mutableUi.asStateFlow()

    init {
        load()
        viewModelScope.launch {
            ToolEntryPoint.uploadsChanged.collect { checkUploads() }
        }
    }

    fun load() {
        observation?.cancel()
        mutableUi.update { it.copy(error = null) }
        observation = viewModelScope.launch {
            try {
                store.migrate()
                store.libraries.collect { library ->
                    mutableUi.update { it.copy(library = library) }
                }
            } catch (_: IOException) {
                mutableUi.update { it.copy(error = "Could not open your saved runs.") }
            } catch (_: SerializationException) {
                mutableUi.update { it.copy(error = "Your saved runs could not be read.") }
            }
        }
    }

    fun update(change: (RunSheet) -> RunSheet, onSaved: () -> Unit = {}) {
        val id = mutableUi.value.library?.selectedId ?: return
        updateLibrary({ it.updateRun(id, change) }, onSaved)
    }

    fun updateLibrary(change: (RunLibrary) -> RunLibrary, onSaved: () -> Unit = {}) {
        val previous = mutableUi.value
        if (previous.library == null || previous.saving) return
        mutableUi.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                store.update(change)
                mutableUi.update { it.copy(saving = false) }
            } catch (_: IOException) {
                mutableUi.update { it.copy(saving = false, error = "Could not save. Try again.") }
                return@launch
            } catch (_: SerializationException) {
                mutableUi.update { it.copy(saving = false, error = "Could not read your saved runs.") }
                return@launch
            }
            onSaved()
        }
    }

    fun checkUploads(includeUnchanged: Boolean = false) {
        if (mutableUi.value.checkingImports) {
            pendingUploadCheck = true
            return
        }
        mutableUi.update { it.copy(checkingImports = true, importError = null) }
        viewModelScope.launch {
            val error = try {
                RunSheetImporter.importFiles(files, store, includeUnchanged)
                null
            } catch (_: IOException) {
                "Could not read or save the upload. Check uploads again."
            } catch (_: SerializationException) {
                "Could not read your saved runs."
            }
            mutableUi.update { it.copy(checkingImports = false, importError = error) }
            if (pendingUploadCheck) {
                pendingUploadCheck = false
                checkUploads()
            }
        }
    }
}
