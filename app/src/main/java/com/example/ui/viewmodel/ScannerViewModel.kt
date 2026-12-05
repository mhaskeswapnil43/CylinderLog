package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.BatchWithCount
import com.example.data.preferences.ScannerPreferences
import com.example.data.preferences.ScannerSettings
import com.example.data.repository.CylinderRepository
import com.example.data.repository.StagedScanCheckResult
import com.example.data.repository.StagedSerialEntry
import com.example.data.repository.SubmitBatchSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicLong

data class StagedCylinderScan(
    val localId: Long,
    val serialNumber: String,
    val scannedAt: Long,
    val otherBatchWarning: String? = null
)

sealed interface ScanFeedbackState {
    data object Idle : ScanFeedbackState

    data class Staged(
        val localId: Long,
        val serialNumber: String,
        val otherBatchWarning: String? = null,
        val timestamp: Long = System.currentTimeMillis()
    ) : ScanFeedbackState

    data class Duplicate(
        val serialNumber: String,
        val locationLabel: String,
        val timestamp: Long = System.currentTimeMillis()
    ) : ScanFeedbackState

    data class Invalid(
        val reason: String,
        val rawPreview: String,
        val timestamp: Long = System.currentTimeMillis()
    ) : ScanFeedbackState
}

data class ScannerUiState(
    val material: String = "",
    val batchNumber: String = "",
    val existingBatchCount: Int = 0,
    val stagedScans: List<StagedCylinderScan> = emptyList(),
    val feedback: ScanFeedbackState = ScanFeedbackState.Idle,
    val settings: ScannerSettings = ScannerSettings(),
    val isTorchOn: Boolean = false,
    val hasFlashUnit: Boolean = true,
    val isPaused: Boolean = false,
    val isSubmitting: Boolean = false,
    val submittedSummary: SubmitBatchSummary? = null,
    val showStagedQueueSheet: Boolean = false,
    val showDiscardConfirmDialog: Boolean = false,
    val showManualEntryDialog: Boolean = false,
    val manualSerialInput: String = "",
    val manualSerialError: String? = null
)

class ScannerViewModel(
    private val material: String,
    private val batchNumber: String,
    private val repository: CylinderRepository,
    private val preferences: ScannerPreferences
) : ViewModel() {

    private val scanMutex = Mutex()
    private val idGenerator = AtomicLong(1L)
    private var lastRawPayload: String? = null
    private var lastProcessedTimeMs: Long = 0L

    private data class LocalScannerState(
        val stagedScans: List<StagedCylinderScan> = emptyList(),
        val feedback: ScanFeedbackState = ScanFeedbackState.Idle,
        val isTorchOn: Boolean = false,
        val hasFlashUnit: Boolean = true,
        val isPaused: Boolean = false,
        val isSubmitting: Boolean = false,
        val submittedSummary: SubmitBatchSummary? = null,
        val showStagedQueueSheet: Boolean = false,
        val showDiscardConfirmDialog: Boolean = false,
        val showManualEntryDialog: Boolean = false,
        val manualSerialInput: String = "",
        val manualSerialError: String? = null
    )

    private val localState = MutableStateFlow(LocalScannerState())

    val uiState: StateFlow<ScannerUiState> = combine(
        repository.observeBatchByMaterialAndNumber(material, batchNumber),
        preferences.settingsFlow,
        localState
    ) { existingBatch, settings, local ->
        ScannerUiState(
            material = material,
            batchNumber = batchNumber,
            existingBatchCount = existingBatch?.scanCount ?: 0,
            stagedScans = local.stagedScans,
            feedback = local.feedback,
            settings = settings,
            isTorchOn = local.isTorchOn,
            hasFlashUnit = local.hasFlashUnit,
            isPaused = local.isPaused,
            isSubmitting = local.isSubmitting,
            submittedSummary = local.submittedSummary,
            showStagedQueueSheet = local.showStagedQueueSheet,
            showDiscardConfirmDialog = local.showDiscardConfirmDialog,
            showManualEntryDialog = local.showManualEntryDialog,
            manualSerialInput = local.manualSerialInput,
            manualSerialError = local.manualSerialError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ScannerUiState(material = material, batchNumber = batchNumber)
    )

    fun onQrDetected(rawPayload: String, onSavedHaptic: () -> Unit, onWarningHaptic: () -> Unit) {
        val current = uiState.value
        if (current.isPaused || current.showManualEntryDialog || current.submittedSummary != null || current.isSubmitting) {
            return
        }

        val now = System.currentTimeMillis()
        if (rawPayload == lastRawPayload && (now - lastProcessedTimeMs) < 1800L) {
            return
        }

        viewModelScope.launch {
            scanMutex.withLock {
                val innerNow = System.currentTimeMillis()
                val snapshot = localState.value
                if (snapshot.isPaused || snapshot.submittedSummary != null || snapshot.isSubmitting) {
                    return@withLock
                }
                if (rawPayload == lastRawPayload && (innerNow - lastProcessedTimeMs) < 1800L) {
                    return@withLock
                }

                lastRawPayload = rawPayload
                lastProcessedTimeMs = innerNow

                when (val check = repository.validateQrForBatch(material, batchNumber, rawPayload)) {
                    is StagedScanCheckResult.Accepted -> {
                        val alreadyStaged = localState.value.stagedScans.any {
                            it.serialNumber.equals(check.serialNumber, ignoreCase = true)
                        }
                        if (alreadyStaged) {
                            if (uiState.value.settings.hapticFeedback) onWarningHaptic()
                            localState.update {
                                it.copy(
                                    feedback = ScanFeedbackState.Duplicate(
                                        serialNumber = check.serialNumber,
                                        locationLabel = "Already in current scan queue"
                                    )
                                )
                            }
                        } else {
                            if (uiState.value.settings.hapticFeedback) onSavedHaptic()
                            val localId = idGenerator.getAndIncrement()
                            val newEntry = StagedCylinderScan(
                                localId = localId,
                                serialNumber = check.serialNumber,
                                scannedAt = innerNow,
                                otherBatchWarning = check.otherBatchWarning
                            )
                            val shouldPause = !uiState.value.settings.continuousScan
                            localState.update {
                                it.copy(
                                    stagedScans = listOf(newEntry) + it.stagedScans,
                                    feedback = ScanFeedbackState.Staged(
                                        localId = localId,
                                        serialNumber = check.serialNumber,
                                        otherBatchWarning = check.otherBatchWarning
                                    ),
                                    isPaused = shouldPause
                                )
                            }
                        }
                    }

                    is StagedScanCheckResult.AlreadyInBatch -> {
                        if (uiState.value.settings.hapticFeedback) onWarningHaptic()
                        localState.update {
                            it.copy(
                                feedback = ScanFeedbackState.Duplicate(
                                    serialNumber = check.serialNumber,
                                    locationLabel = "Already saved in batch ${check.batchNumber}"
                                )
                            )
                        }
                    }

                    is StagedScanCheckResult.InvalidQr -> {
                        if (uiState.value.settings.hapticFeedback) onWarningHaptic()
                        localState.update {
                            it.copy(
                                feedback = ScanFeedbackState.Invalid(
                                    reason = check.reason,
                                    rawPreview = check.rawPreview
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    fun submitStagedBatch(onSuccessHaptic: () -> Unit) {
        val snapshot = localState.value
        if (snapshot.isSubmitting || snapshot.stagedScans.isEmpty()) return

        localState.update { it.copy(isSubmitting = true, showDiscardConfirmDialog = false) }
        viewModelScope.launch {
            val entries = snapshot.stagedScans.reversed().map {
                StagedSerialEntry(
                    serialNumber = it.serialNumber,
                    scannedAt = it.scannedAt
                )
            }
            val summary = repository.submitBatchScans(material, batchNumber, entries)
            if (uiState.value.settings.hapticFeedback) {
                onSuccessHaptic()
            }
            localState.update {
                it.copy(
                    isSubmitting = false,
                    stagedScans = emptyList(),
                    feedback = ScanFeedbackState.Idle,
                    isTorchOn = false,
                    showStagedQueueSheet = false,
                    submittedSummary = summary
                )
            }
        }
    }

    fun exportSubmittedExcel(
        context: Context,
        onReady: (Uri, BatchWithCount) -> Unit
    ) {
        val summary = localState.value.submittedSummary ?: return
        viewModelScope.launch {
            val exported = repository.exportBatchExcelUri(context, summary.batchId)
            if (exported != null) {
                onReady(exported.first, exported.second)
            }
        }
    }

    fun removeStagedScan(localId: Long) {
        localState.update { current ->
            val updated = current.stagedScans.filterNot { it.localId == localId }
            val updatedFeedback = if (current.feedback is ScanFeedbackState.Staged &&
                current.feedback.localId == localId
            ) {
                ScanFeedbackState.Idle
            } else {
                current.feedback
            }
            current.copy(
                stagedScans = updated,
                feedback = updatedFeedback,
                showStagedQueueSheet = if (updated.isEmpty()) false else current.showStagedQueueSheet
            )
        }
        lastRawPayload = null
    }

    fun undoLastStagedScan() {
        val feedback = localState.value.feedback
        if (feedback is ScanFeedbackState.Staged) {
            removeStagedScan(feedback.localId)
            localState.update { it.copy(isPaused = false) }
        }
    }

    fun openStagedQueueSheet() {
        localState.update { it.copy(showStagedQueueSheet = true) }
    }

    fun closeStagedQueueSheet() {
        localState.update { it.copy(showStagedQueueSheet = false) }
    }

    fun requestBackExit(onExitImmediately: () -> Unit) {
        val state = localState.value
        if (state.stagedScans.isNotEmpty() && state.submittedSummary == null) {
            localState.update { it.copy(showDiscardConfirmDialog = true) }
        } else {
            onExitImmediately()
        }
    }

    fun dismissDiscardDialog() {
        localState.update { it.copy(showDiscardConfirmDialog = false) }
    }

    fun confirmDiscardAndExit(onExit: () -> Unit) {
        localState.update { it.copy(showDiscardConfirmDialog = false, stagedScans = emptyList()) }
        onExit()
    }

    fun setHasFlashUnit(hasFlash: Boolean) {
        localState.update { it.copy(hasFlashUnit = hasFlash) }
    }

    fun toggleTorch() {
        localState.update { it.copy(isTorchOn = !it.isTorchOn) }
    }

    fun toggleContinuousScan() {
        val next = !uiState.value.settings.continuousScan
        viewModelScope.launch {
            preferences.setContinuousScan(next)
            if (next) {
                localState.update { it.copy(isPaused = false) }
            }
        }
    }

    fun resumeScanning() {
        lastRawPayload = null
        localState.update { it.copy(isPaused = false) }
    }

    fun dismissFeedback() {
        localState.update { it.copy(feedback = ScanFeedbackState.Idle) }
    }

    fun openManualEntryDialog() {
        localState.update {
            it.copy(
                showManualEntryDialog = true,
                manualSerialInput = "",
                manualSerialError = null
            )
        }
    }

    fun closeManualEntryDialog() {
        localState.update {
            it.copy(showManualEntryDialog = false, manualSerialError = null)
        }
    }

    fun onManualSerialChange(value: String) {
        localState.update { it.copy(manualSerialInput = value, manualSerialError = null) }
    }

    fun submitManualSerial(onSavedHaptic: () -> Unit) {
        val input = localState.value.manualSerialInput.trim()
        if (input.isEmpty()) {
            localState.update { it.copy(manualSerialError = "Please enter a serial number") }
            return
        }

        viewModelScope.launch {
            when (val check = repository.validateManualSerialForBatch(material, batchNumber, input)) {
                is StagedScanCheckResult.Accepted -> {
                    val alreadyStaged = localState.value.stagedScans.any {
                        it.serialNumber.equals(check.serialNumber, ignoreCase = true)
                    }
                    if (alreadyStaged) {
                        localState.update {
                            it.copy(manualSerialError = "${check.serialNumber} is already in the scan queue")
                        }
                    } else {
                        if (uiState.value.settings.hapticFeedback) onSavedHaptic()
                        val localId = idGenerator.getAndIncrement()
                        val entry = StagedCylinderScan(
                            localId = localId,
                            serialNumber = check.serialNumber,
                            scannedAt = System.currentTimeMillis(),
                            otherBatchWarning = check.otherBatchWarning
                        )
                        localState.update {
                            it.copy(
                                showManualEntryDialog = false,
                                manualSerialInput = "",
                                manualSerialError = null,
                                stagedScans = listOf(entry) + it.stagedScans,
                                feedback = ScanFeedbackState.Staged(
                                    localId = localId,
                                    serialNumber = check.serialNumber,
                                    otherBatchWarning = check.otherBatchWarning
                                )
                            )
                        }
                    }
                }

                is StagedScanCheckResult.AlreadyInBatch -> {
                    localState.update {
                        it.copy(
                            manualSerialError = "${check.serialNumber} is already saved in batch ${check.batchNumber}"
                        )
                    }
                }

                is StagedScanCheckResult.InvalidQr -> {
                    localState.update { it.copy(manualSerialError = check.reason) }
                }
            }
        }
    }
}
