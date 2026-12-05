package com.example.data.repository

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.BatchEntity
import com.example.data.local.BatchWithCount
import com.example.data.local.CylinderDao
import com.example.data.local.CylinderScanEntity
import com.example.data.local.ScanHistoryItem
import com.example.domain.CylinderQrParser
import com.example.domain.ExcelExportGenerator
import com.example.domain.QrParseResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

sealed interface BatchInputValidation {
    data class Valid(val material: String, val batchNumber: String) : BatchInputValidation
    data class Invalid(val materialError: String? = null, val batchNumberError: String? = null) : BatchInputValidation
}

sealed interface StagedScanCheckResult {
    data class Accepted(
        val serialNumber: String,
        val otherBatchWarning: String? = null
    ) : StagedScanCheckResult

    data class AlreadyInBatch(
        val serialNumber: String,
        val batchNumber: String
    ) : StagedScanCheckResult

    data class InvalidQr(
        val reason: String,
        val rawPreview: String
    ) : StagedScanCheckResult
}

data class StagedSerialEntry(
    val serialNumber: String,
    val scannedAt: Long
)

data class SubmitBatchSummary(
    val batchId: Long,
    val material: String,
    val batchNumber: String,
    val newlyAddedCount: Int,
    val skippedDuplicateCount: Int,
    val totalInBatchCount: Int
)

class CylinderRepository(
    private val dao: CylinderDao,
    private val database: AppDatabase? = null
) {

    fun observeBatches(): Flow<List<BatchWithCount>> = dao.observeBatchesWithCount()

    fun observeBatch(batchId: Long): Flow<BatchWithCount?> = dao.observeBatchWithCount(batchId)

    fun observeBatchByMaterialAndNumber(material: String, batchNumber: String): Flow<BatchWithCount?> {
        return kotlinx.coroutines.flow.flow {
            val existing = dao.findBatch(material.trim(), batchNumber.trim().uppercase())
            if (existing != null) {
                dao.observeBatchWithCount(existing.id).collect { emit(it) }
            } else {
                emit(null)
            }
        }
    }

    fun observeScansForBatch(batchId: Long): Flow<List<CylinderScanEntity>> =
        dao.observeScansForBatch(batchId)

    fun observeAllHistory(): Flow<List<ScanHistoryItem>> = dao.observeAllScanHistory()

    fun observeTotalScanCount(): Flow<Int> = dao.observeTotalScanCount()

    fun validateBatchInputs(materialInput: String, batchNumberInput: String): BatchInputValidation {
        val material = materialInput.trim()
        val batchNumber = batchNumberInput.trim().uppercase()

        var matErr: String? = null
        var batchErr: String? = null

        if (material.isEmpty()) {
            matErr = "Please enter or select a material"
        } else if (material.length > 60) {
            matErr = "Material name must be 60 characters or fewer"
        }

        if (batchNumber.isEmpty()) {
            batchErr = "Please enter a batch number"
        } else if (batchNumber.length > 40) {
            batchErr = "Batch number must be 40 characters or fewer"
        } else if (!batchNumber.matches(Regex("^[A-Za-z0-9\\-_/. ]+$"))) {
            batchErr = "Batch number contains unsupported characters"
        }

        return if (matErr != null || batchErr != null) {
            BatchInputValidation.Invalid(matErr, batchErr)
        } else {
            BatchInputValidation.Valid(material, batchNumber)
        }
    }

    suspend fun findExistingBatch(material: String, batchNumber: String): BatchEntity? =
        dao.findBatch(material.trim(), batchNumber.trim().uppercase())

    suspend fun getBatchById(batchId: Long): BatchEntity? = dao.getBatchById(batchId)

    suspend fun validateQrForBatch(
        material: String,
        batchNumber: String,
        rawQrPayload: String
    ): StagedScanCheckResult {
        val parseResult = CylinderQrParser.extractSerialNumber(rawQrPayload)
        if (parseResult is QrParseResult.Invalid) {
            val preview = rawQrPayload.trim().replace('\n', ' ').take(48)
            return StagedScanCheckResult.InvalidQr(parseResult.reason, preview)
        }

        val serialNumber = (parseResult as QrParseResult.Success).serialNumber
        return checkSerialAgainstDatabase(material, batchNumber, serialNumber)
    }

    suspend fun validateManualSerialForBatch(
        material: String,
        batchNumber: String,
        serialInput: String
    ): StagedScanCheckResult {
        val validation = CylinderQrParser.validateCandidate(serialInput)
        if (validation is QrParseResult.Invalid) {
            return StagedScanCheckResult.InvalidQr(validation.reason, serialInput.trim().take(48))
        }
        val serialNumber = (validation as QrParseResult.Success).serialNumber
        return checkSerialAgainstDatabase(material, batchNumber, serialNumber)
    }

    private suspend fun checkSerialAgainstDatabase(
        material: String,
        batchNumber: String,
        serialNumber: String
    ): StagedScanCheckResult {
        val existingBatch = dao.findBatch(material.trim(), batchNumber.trim().uppercase())
        if (existingBatch != null) {
            if (dao.isSerialInBatch(existingBatch.id, serialNumber)) {
                return StagedScanCheckResult.AlreadyInBatch(
                    serialNumber = serialNumber,
                    batchNumber = existingBatch.batchNumber
                )
            }
            val otherBatch = dao.findOtherBatchWithSerial(existingBatch.id, serialNumber)
            return StagedScanCheckResult.Accepted(
                serialNumber = serialNumber,
                otherBatchWarning = otherBatch
            )
        } else {
            val otherBatch = dao.findOtherBatchWithSerial(-1L, serialNumber)
            return StagedScanCheckResult.Accepted(
                serialNumber = serialNumber,
                otherBatchWarning = otherBatch
            )
        }
    }

    /**
     * Atomically creates or resumes the target batch and stores all submitted
     * cylinder serial numbers into Room under that Material and Batch Number.
     */
    suspend fun submitBatchScans(
        materialInput: String,
        batchNumberInput: String,
        entries: List<StagedSerialEntry>
    ): SubmitBatchSummary {
        val material = materialInput.trim()
        val batchNumber = batchNumberInput.trim().uppercase()

        val block: suspend () -> SubmitBatchSummary = {
            val now = System.currentTimeMillis()
            val existing = dao.findBatch(material, batchNumber)
            val batchId = if (existing != null) {
                dao.touchBatch(existing.id, now)
                existing.id
            } else {
                dao.insertBatch(
                    BatchEntity(
                        material = material,
                        batchNumber = batchNumber,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }

            var added = 0
            var skipped = 0
            val seenInBatch = HashSet<String>()

            for (entry in entries) {
                val normalizedSerial = entry.serialNumber.trim().uppercase()
                if (!seenInBatch.add(normalizedSerial) || dao.isSerialInBatch(batchId, normalizedSerial)) {
                    skipped++
                    continue
                }
                dao.insertScan(
                    CylinderScanEntity(
                        batchId = batchId,
                        serialNumber = normalizedSerial,
                        scannedAt = entry.scannedAt
                    )
                )
                added++
            }

            val totalCount = dao.countScansForBatch(batchId)
            SubmitBatchSummary(
                batchId = batchId,
                material = material,
                batchNumber = batchNumber,
                newlyAddedCount = added,
                skippedDuplicateCount = skipped,
                totalInBatchCount = totalCount
            )
        }

        return if (database != null) {
            database.withTransaction { block() }
        } else {
            block()
        }
    }

    suspend fun updateBatch(batchId: Long, materialInput: String, batchNumberInput: String): Result<Unit> {
        val material = materialInput.trim()
        val batchNumber = batchNumberInput.trim().uppercase()

        if (material.isEmpty()) {
            return Result.failure(IllegalArgumentException("Material cannot be empty"))
        }
        if (batchNumber.isEmpty()) {
            return Result.failure(IllegalArgumentException("Batch number cannot be empty"))
        }

        val conflicting = dao.findBatch(material, batchNumber)
        if (conflicting != null && conflicting.id != batchId) {
            return Result.failure(
                IllegalStateException("A batch for $material ($batchNumber) already exists")
            )
        }

        dao.updateBatchInfo(batchId, material, batchNumber, System.currentTimeMillis())
        return Result.success(Unit)
    }

    suspend fun deleteBatch(batchId: Long) {
        dao.deleteBatchById(batchId)
    }

    suspend fun deleteScan(scanId: Long) {
        dao.deleteScanById(scanId)
    }

    suspend fun reinsertScan(batchId: Long, serialNumber: String, scannedAt: Long): Long {
        val now = System.currentTimeMillis()
        dao.touchBatch(batchId, now)
        return dao.insertScan(
            CylinderScanEntity(
                batchId = batchId,
                serialNumber = serialNumber,
                scannedAt = scannedAt
            )
        )
    }

    suspend fun exportBatchExcelUri(
        context: Context,
        batchId: Long
    ): Pair<Uri, BatchWithCount>? = withContext(Dispatchers.IO) {
        val batchEntity = dao.getBatchById(batchId) ?: return@withContext null
        val scans = dao.getScansForBatchOnce(batchId)
        val batchSummary = BatchWithCount(
            id = batchEntity.id,
            material = batchEntity.material,
            batchNumber = batchEntity.batchNumber,
            createdAt = batchEntity.createdAt,
            updatedAt = batchEntity.updatedAt,
            scanCount = scans.size,
            lastScannedAt = scans.maxOfOrNull { it.scannedAt }
        )

        val uri = writeExcelFileAndGetUri(context, batchSummary, scans)
        uri to batchSummary
    }

    suspend fun exportBatchExcelUri(
        context: Context,
        batch: BatchWithCount,
        scans: List<CylinderScanEntity>
    ): Uri = withContext(Dispatchers.IO) {
        writeExcelFileAndGetUri(context, batch, scans)
    }

    private fun writeExcelFileAndGetUri(
        context: Context,
        batch: BatchWithCount,
        scans: List<CylinderScanEntity>
    ): Uri {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeBatch = batch.batchNumber.replace(Regex("[^A-Za-z0-9\\-_]"), "_")
        val safeMaterial = batch.material.replace(Regex("[^A-Za-z0-9\\-_]"), "_")
        val file = File(exportDir, "CylinderBatch_${safeMaterial}_${safeBatch}.xlsx")

        ExcelExportGenerator.writeBatchWorkbook(file, batch, scans)

        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }
}
