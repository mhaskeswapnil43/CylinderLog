package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.BatchWithCount
import com.example.data.local.CylinderScanEntity
import com.example.data.repository.CylinderRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BatchDetailUiState(
    val batch: BatchWithCount? = null,
    val isLoading: Boolean = true,
    val scans: List<CylinderScanEntity> = emptyList(),
    val searchQuery: String = "",
    val showEditDialog: Boolean = false,
    val editMaterialInput: String = "",
    val editBatchInput: String = "",
    val editError: String? = null,
    val showDeleteBatchConfirm: Boolean = false
)

class BatchDetailViewModel(
    private val batchId: Long,
    private val repository: CylinderRepository
) : ViewModel() {

    private data class LocalDetailState(
        val searchQuery: String = "",
        val showEditDialog: Boolean = false,
        val editMaterialInput: String = "",
        val editBatchInput: String = "",
        val editError: String? = null,
        val showDeleteBatchConfirm: Boolean = false
    )

    private val localState = MutableStateFlow(LocalDetailState())
    private var lastDeletedScan: CylinderScanEntity? = null

    val uiState: StateFlow<BatchDetailUiState> = combine(
        repository.observeBatch(batchId),
        repository.observeScansForBatch(batchId),
        localState
    ) { batch, allScans, local ->
        val query = local.searchQuery.trim().lowercase()
        val filteredScans = if (query.isEmpty()) {
            allScans
        } else {
            allScans.filter { it.serialNumber.lowercase().contains(query) }
        }
        BatchDetailUiState(
            batch = batch,
            isLoading = false,
            scans = filteredScans,
            searchQuery = local.searchQuery,
            showEditDialog = local.showEditDialog,
            editMaterialInput = local.editMaterialInput,
            editBatchInput = local.editBatchInput,
            editError = local.editError,
            showDeleteBatchConfirm = local.showDeleteBatchConfirm
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BatchDetailUiState()
    )

    fun onSearchQueryChange(query: String) {
        localState.update { it.copy(searchQuery = query) }
    }

    fun openEditDialog() {
        val batch = uiState.value.batch ?: return
        localState.update {
            it.copy(
                showEditDialog = true,
                editMaterialInput = batch.material,
                editBatchInput = batch.batchNumber,
                editError = null
            )
        }
    }

    fun closeEditDialog() {
        localState.update { it.copy(showEditDialog = false, editError = null) }
    }

    fun onEditMaterialChange(value: String) {
        localState.update { it.copy(editMaterialInput = value, editError = null) }
    }

    fun onEditBatchChange(value: String) {
        localState.update { it.copy(editBatchInput = value, editError = null) }
    }

    fun saveBatchEdit() {
        val material = localState.value.editMaterialInput
        val batchNum = localState.value.editBatchInput
        viewModelScope.launch {
            val result = repository.updateBatch(batchId, material, batchNum)
            if (result.isSuccess) {
                localState.update { it.copy(showEditDialog = false, editError = null) }
            } else {
                localState.update {
                    it.copy(editError = result.exceptionOrNull()?.message ?: "Failed to update batch")
                }
            }
        }
    }

    fun deleteScan(scan: CylinderScanEntity) {
        lastDeletedScan = scan
        viewModelScope.launch {
            repository.deleteScan(scan.id)
        }
    }

    fun undoDeleteScan() {
        val scan = lastDeletedScan ?: return
        lastDeletedScan = null
        viewModelScope.launch {
            repository.reinsertScan(scan.batchId, scan.serialNumber, scan.scannedAt)
        }
    }

    fun showDeleteBatchDialog() {
        localState.update { it.copy(showDeleteBatchConfirm = true) }
    }

    fun dismissDeleteBatchDialog() {
        localState.update { it.copy(showDeleteBatchConfirm = false) }
    }

    fun confirmDeleteBatch(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteBatch(batchId)
            localState.update { it.copy(showDeleteBatchConfirm = false) }
            onDeleted()
        }
    }

    fun exportBatchExcel(context: Context, onUriReady: (Uri, BatchWithCount) -> Unit) {
        val batch = uiState.value.batch ?: return
        val scans = uiState.value.scans
        if (scans.isEmpty()) return
        viewModelScope.launch {
            val uri = repository.exportBatchExcelUri(context, batch, scans)
            onUriReady(uri, batch)
        }
    }
}
