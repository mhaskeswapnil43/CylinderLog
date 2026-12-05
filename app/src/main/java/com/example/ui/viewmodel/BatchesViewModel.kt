package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.BatchWithCount
import com.example.data.preferences.ScannerPreferences
import com.example.data.repository.BatchInputValidation
import com.example.data.repository.CylinderRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BatchesUiState(
    val materialInput: String = "",
    val batchNumberInput: String = "",
    val materialError: String? = null,
    val batchNumberError: String? = null,
    val searchQuery: String = "",
    val selectedMaterialFilter: String? = null,
    val availableMaterials: List<String> = emptyList(),
    val batches: List<BatchWithCount> = emptyList(),
    val totalBatchesCount: Int = 0,
    val totalCylindersCount: Int = 0
)

class BatchesViewModel(
    private val repository: CylinderRepository,
    private val preferences: ScannerPreferences
) : ViewModel() {

    val defaultMaterialSuggestions: List<String> = listOf(
        "FL-ARG-G-5.0",
        "FL-ARG+CO2-G-80"
    )

    private data class FormState(
        val materialInput: String = "",
        val batchNumberInput: String = "",
        val materialError: String? = null,
        val batchNumberError: String? = null,
        val searchQuery: String = "",
        val selectedMaterialFilter: String? = null
    )

    private val formState = MutableStateFlow(FormState())

    init {
        viewModelScope.launch {
            val savedMaterial = preferences.settingsFlow.first().lastMaterial
            if (savedMaterial.isNotBlank()) {
                formState.update { current ->
                    if (current.materialInput.isBlank()) current.copy(materialInput = savedMaterial)
                    else current
                }
            }
        }
    }

    val uiState: StateFlow<BatchesUiState> = combine(
        formState,
        repository.observeBatches(),
        repository.observeTotalScanCount()
    ) { form, allBatches, totalScans ->
        val materials = allBatches.map { it.material }.distinct().sorted()
        val query = form.searchQuery.trim().lowercase()
        val filtered = allBatches.filter { batch ->
            val matchesMaterial = form.selectedMaterialFilter == null ||
                batch.material.equals(form.selectedMaterialFilter, ignoreCase = true)
            val matchesQuery = query.isEmpty() ||
                batch.material.lowercase().contains(query) ||
                batch.batchNumber.lowercase().contains(query)
            matchesMaterial && matchesQuery
        }

        BatchesUiState(
            materialInput = form.materialInput,
            batchNumberInput = form.batchNumberInput,
            materialError = form.materialError,
            batchNumberError = form.batchNumberError,
            searchQuery = form.searchQuery,
            selectedMaterialFilter = form.selectedMaterialFilter,
            availableMaterials = materials,
            batches = filtered,
            totalBatchesCount = allBatches.size,
            totalCylindersCount = totalScans
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BatchesUiState()
    )

    fun onMaterialChange(value: String) {
        formState.update {
            it.copy(materialInput = value, materialError = null)
        }
    }

    fun onBatchNumberChange(value: String) {
        formState.update {
            it.copy(batchNumberInput = value, batchNumberError = null)
        }
    }

    fun onSearchQueryChange(query: String) {
        formState.update { it.copy(searchQuery = query) }
    }

    fun onMaterialFilterSelected(material: String?) {
        formState.update {
            val next = if (it.selectedMaterialFilter == material) null else material
            it.copy(selectedMaterialFilter = next)
        }
    }

    fun startScanningForBatch(onNavigateToScanner: (material: String, batchNumber: String) -> Unit) {
        val current = formState.value
        when (val validation = repository.validateBatchInputs(current.materialInput, current.batchNumberInput)) {
            is BatchInputValidation.Invalid -> {
                formState.update {
                    it.copy(
                        materialError = validation.materialError,
                        batchNumberError = validation.batchNumberError
                    )
                }
            }

            is BatchInputValidation.Valid -> {
                viewModelScope.launch {
                    preferences.setLastMaterial(validation.material)
                }
                formState.update {
                    it.copy(
                        batchNumberInput = "",
                        materialError = null,
                        batchNumberError = null
                    )
                }
                onNavigateToScanner(validation.material, validation.batchNumber)
            }
        }
    }

    fun deleteBatch(batchId: Long) {
        viewModelScope.launch {
            repository.deleteBatch(batchId)
        }
    }
}
