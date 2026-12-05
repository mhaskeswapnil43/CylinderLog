package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.AppContainer

class CylinderViewModelFactory(
    private val container: AppContainer,
    private val batchId: Long = -1L,
    private val material: String = "",
    private val batchNumber: String = ""
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(BatchesViewModel::class.java) -> {
                BatchesViewModel(container.repository, container.preferences) as T
            }

            modelClass.isAssignableFrom(ScannerViewModel::class.java) -> {
                ScannerViewModel(material, batchNumber, container.repository, container.preferences) as T
            }

            modelClass.isAssignableFrom(BatchDetailViewModel::class.java) -> {
                BatchDetailViewModel(batchId, container.repository) as T
            }

            modelClass.isAssignableFrom(HistoryViewModel::class.java) -> {
                HistoryViewModel(container.repository) as T
            }

            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
