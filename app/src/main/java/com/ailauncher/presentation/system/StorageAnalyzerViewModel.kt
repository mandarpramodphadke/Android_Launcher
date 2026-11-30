package com.ailauncher.presentation.system

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ailauncher.domain.model.DuplicateScan
import com.ailauncher.domain.model.FileAccessLevel
import com.ailauncher.domain.model.FileEntry
import com.ailauncher.domain.model.FileTypeFilter
import com.ailauncher.domain.model.StorageBreakdown
import com.ailauncher.domain.repository.FileRepository
import com.ailauncher.domain.repository.StorageAnalyzer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StorageAnalyzerUiState(
    val loading: Boolean = true,
    val access: FileAccessLevel? = null,
    val breakdown: StorageBreakdown? = null,
    val largest: List<FileEntry> = emptyList(),
    /** Not changed for a year, biggest first. */
    val old: List<FileEntry> = emptyList(),
    /** Null until the user starts a duplicate scan. */
    val duplicates: DuplicateScan? = null,
)

/** SYSTEM_DASHBOARD: the storage analyser page. Reads only; deleting goes through Android's dialog. */
@HiltViewModel
class StorageAnalyzerViewModel @Inject constructor(
    private val analyzer: StorageAnalyzer,
    private val files: FileRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(StorageAnalyzerUiState())
    val state: StateFlow<StorageAnalyzerUiState> = _state.asStateFlow()

    private var scan: Job? = null

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            val breakdown = async { analyzer.breakdown() }
            val largest = async { files.largest(LIST_SIZE, FileTypeFilter.ALL) }
            val old = async { files.notModifiedSince(System.currentTimeMillis() - YEAR_MILLIS, FileTypeFilter.ALL, LIST_SIZE) }
            val b = breakdown.await()
            _state.update {
                it.copy(loading = false, access = b.access, breakdown = b, largest = largest.await().files, old = old.await().files)
            }
        }
    }

    fun findDuplicates() {
        scan?.cancel()
        scan = viewModelScope.launch {
            analyzer.findDuplicates().collect { progress -> _state.update { it.copy(duplicates = progress) } }
        }
    }

    fun stopDuplicateScan() {
        scan?.cancel()
        _state.update { it.copy(duplicates = null) }
    }

    /** Leaving the page: a scan in progress stops (finished results stay). */
    fun stopRunningScan() {
        if (_state.value.duplicates is DuplicateScan.Checking) stopDuplicateScan()
    }

    /** After Android deleted files: the lists and totals change, and copies may be gone. */
    fun afterDelete() {
        val hadScan = _state.value.duplicates is DuplicateScan.Done
        refresh()
        if (hadScan) findDuplicates()
    }

    private companion object {
        const val LIST_SIZE = 12
        const val YEAR_MILLIS = 365L * 24 * 3_600_000
    }
}
