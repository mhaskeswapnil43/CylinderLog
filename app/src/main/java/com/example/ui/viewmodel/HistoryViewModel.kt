package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ScanHistoryItem
import com.example.data.repository.CylinderRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HistoryUiState(
    val items: List<ScanHistoryItem> = emptyList(),
    val totalCount: Int = 0,
    val searchQuery: String = "",
    val selectedMaterial: String? = null,
    val availableMaterials: List<String> = emptyList()
)

class HistoryViewModel(
    private val repository: CylinderRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedMaterial = MutableStateFlow<String?>(null)
    private var lastDeletedItem: ScanHistoryItem? = null

    val uiState: StateFlow<HistoryUiState> = combine(
        repository.observeAllHistory(),
        searchQuery,
        selectedMaterial
    ) { allItems, query, materialFilter ->
        val materials = allItems.map { it.material }.distinct().sorted()
        val normalizedQuery = query.trim().lowercase()
        val filtered = allItems.filter { item ->
            val matchesMaterial = materialFilter == null ||
                item.material.equals(materialFilter, ignoreCase = true)
            val matchesQuery = normalizedQuery.isEmpty() ||
                item.serialNumber.lowercase().contains(normalizedQuery) ||
                item.batchNumber.lowercase().contains(normalizedQuery) ||
                item.material.lowercase().contains(normalizedQuery)
            matchesMaterial && matchesQuery
        }

        HistoryUiState(
            items = filtered,
            totalCount = allItems.size,
            searchQuery = query,
            selectedMaterial = materialFilter,
            availableMaterials = materials
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HistoryUiState()
    )

    fun onSearchQueryChange(value: String) {
        searchQuery.value = value
    }

    fun onMaterialFilterToggle(material: String?) {
        selectedMaterial.update { current ->
            if (current == material) null else material
        }
    }

    fun deleteHistoryItem(item: ScanHistoryItem) {
        lastDeletedItem = item
        viewModelScope.launch {
            repository.deleteScan(item.id)
        }
    }

    fun undoDelete() {
        val item = lastDeletedItem ?: return
        lastDeletedItem = null
        viewModelScope.launch {
            repository.reinsertScan(item.batchId, item.serialNumber, item.scannedAt)
        }
    }
}
