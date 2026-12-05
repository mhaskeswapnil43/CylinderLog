package com.example

import com.example.data.local.BatchEntity
import com.example.data.local.BatchWithCount
import com.example.data.local.CylinderDao
import com.example.data.local.CylinderScanEntity
import com.example.data.local.ScanHistoryItem
import com.example.data.repository.BatchInputValidation
import com.example.data.repository.CylinderRepository
import com.example.data.repository.StagedScanCheckResult
import com.example.data.repository.StagedSerialEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CylinderRepositoryTest {

    private lateinit var fakeDao: FakeCylinderDao
    private lateinit var repository: CylinderRepository

    @Before
    fun setup() {
        fakeDao = FakeCylinderDao()
        repository = CylinderRepository(fakeDao, database = null)
    }

    @Test
    fun `stages scans, stores only serial numbers on submit, and prevents duplicates`() = runTest {
        val validation = repository.validateBatchInputs("Oxygen (O2)", "b-2026-01")
        assertTrue(validation is BatchInputValidation.Valid)
        val valid = validation as BatchInputValidation.Valid

        val check1 = repository.validateQrForBatch(
            material = valid.material,
            batchNumber = valid.batchNumber,
            rawQrPayload = "Serial No: CYL-10045 | Mfg No: MFG-778 | HST Due: 2028-12"
        )
        assertTrue(check1 is StagedScanCheckResult.Accepted)
        val serial1 = (check1 as StagedScanCheckResult.Accepted).serialNumber
        assertEquals("CYL-10045", serial1)

        val check2 = repository.validateQrForBatch(
            material = valid.material,
            batchNumber = valid.batchNumber,
            rawQrPayload = """{"serial":"CYL-10046","mfg":"MFG-779","hst":"2029-01"}"""
        )
        assertTrue(check2 is StagedScanCheckResult.Accepted)
        val serial2 = (check2 as StagedScanCheckResult.Accepted).serialNumber

        val summary = repository.submitBatchScans(
            materialInput = valid.material,
            batchNumberInput = valid.batchNumber,
            entries = listOf(
                StagedSerialEntry(serial1, 1000L),
                StagedSerialEntry(serial2, 2000L)
            )
        )
        assertEquals(2, summary.newlyAddedCount)
        assertEquals(2, summary.totalInBatchCount)

        val duplicateCheck = repository.validateQrForBatch(
            material = valid.material,
            batchNumber = valid.batchNumber,
            rawQrPayload = "CYL-10045"
        )
        assertTrue(duplicateCheck is StagedScanCheckResult.AlreadyInBatch)

        val storedScans = repository.observeScansForBatch(summary.batchId).first()
        assertEquals(2, storedScans.size)
    }

    @Test
    fun `proceeding to second material and batch isolates serial numbers per batch`() = runTest {
        val batch1 = repository.submitBatchScans(
            materialInput = "Oxygen (O2)",
            batchNumberInput = "O2-001",
            entries = listOf(StagedSerialEntry("CYL-5001", 1000L))
        )
        val batch2 = repository.submitBatchScans(
            materialInput = "Nitrogen (N2)",
            batchNumberInput = "N2-001",
            entries = listOf(StagedSerialEntry("CYL-6001", 2000L))
        )

        assertEquals(2, repository.observeBatches().first().size)
        assertEquals(listOf("CYL-5001"), repository.observeScansForBatch(batch1.batchId).first().map { it.serialNumber })
        assertEquals(listOf("CYL-6001"), repository.observeScansForBatch(batch2.batchId).first().map { it.serialNumber })
    }

    @Test
    fun `validates empty material and batch number`() {
        val badMaterial = repository.validateBatchInputs("   ", "B-01")
        assertTrue(badMaterial is BatchInputValidation.Invalid)

        val badBatch = repository.validateBatchInputs("Nitrogen", "")
        assertTrue(badBatch is BatchInputValidation.Invalid)
    }

    @Test
    fun `accepts complex industrial material codes like FL-ARG-G-5_0 and FL-ARG+CO2-G-80`() = runTest {
        val v1 = repository.validateBatchInputs("FL-ARG-G-5.0", "B-01")
        val v2 = repository.validateBatchInputs("FL-ARG+CO2-G-80", "B-02")
        assertTrue(v1 is BatchInputValidation.Valid)
        assertTrue(v2 is BatchInputValidation.Valid)
        assertEquals("FL-ARG-G-5.0", (v1 as BatchInputValidation.Valid).material)
        assertEquals("FL-ARG+CO2-G-80", (v2 as BatchInputValidation.Valid).material)

        val summary = repository.submitBatchScans(
            materialInput = "FL-ARG+CO2-G-80",
            batchNumberInput = "B-02",
            entries = listOf(StagedSerialEntry("CYL-901", 1000L))
        )
        assertEquals("FL-ARG+CO2-G-80", summary.material)
        assertEquals(1, summary.totalInBatchCount)
    }
}

private class FakeCylinderDao : CylinderDao {
    private val batches = MutableStateFlow<List<BatchEntity>>(emptyList())
    private val scans = MutableStateFlow<List<CylinderScanEntity>>(emptyList())
    private var nextBatchId = 1L
    private var nextScanId = 1L

    override fun observeBatchesWithCount(): Flow<List<BatchWithCount>> =
        batches.map { list ->
            list.sortedByDescending { it.updatedAt }.map { b ->
                val bScans = scans.value.filter { it.batchId == b.id }
                BatchWithCount(
                    id = b.id,
                    material = b.material,
                    batchNumber = b.batchNumber,
                    createdAt = b.createdAt,
                    updatedAt = b.updatedAt,
                    scanCount = bScans.size,
                    lastScannedAt = bScans.maxOfOrNull { it.scannedAt }
                )
            }
        }

    override fun observeBatchWithCount(batchId: Long): Flow<BatchWithCount?> =
        observeBatchesWithCount().map { list -> list.firstOrNull { it.id == batchId } }

    override suspend fun getBatchById(batchId: Long): BatchEntity? =
        batches.value.firstOrNull { it.id == batchId }

    override suspend fun findBatch(material: String, batchNumber: String): BatchEntity? =
        batches.value.firstOrNull {
            it.material.equals(material, ignoreCase = true) &&
                it.batchNumber.equals(batchNumber, ignoreCase = true)
        }

    override suspend fun insertBatch(batch: BatchEntity): Long {
        val id = nextBatchId++
        batches.value = batches.value + batch.copy(id = id)
        return id
    }

    override suspend fun updateBatchInfo(batchId: Long, material: String, batchNumber: String, updatedAt: Long) {
        batches.value = batches.value.map {
            if (it.id == batchId) it.copy(material = material, batchNumber = batchNumber, updatedAt = updatedAt)
            else it
        }
    }

    override suspend fun touchBatch(batchId: Long, updatedAt: Long) {
        batches.value = batches.value.map {
            if (it.id == batchId) it.copy(updatedAt = updatedAt) else it
        }
    }

    override suspend fun deleteBatchById(batchId: Long) {
        batches.value = batches.value.filterNot { it.id == batchId }
        scans.value = scans.value.filterNot { it.batchId == batchId }
    }

    override fun observeScansForBatch(batchId: Long): Flow<List<CylinderScanEntity>> =
        scans.map { list ->
            list.filter { it.batchId == batchId }.sortedByDescending { it.scannedAt }
        }

    override suspend fun getScansForBatchOnce(batchId: Long): List<CylinderScanEntity> =
        scans.value.filter { it.batchId == batchId }.sortedBy { it.scannedAt }

    override suspend fun countScansForBatch(batchId: Long): Int =
        scans.value.count { it.batchId == batchId }

    override fun observeAllScanHistory(): Flow<List<ScanHistoryItem>> =
        scans.map { list ->
            list.mapNotNull { s ->
                val b = batches.value.firstOrNull { it.id == s.batchId } ?: return@mapNotNull null
                ScanHistoryItem(s.id, b.id, s.serialNumber, b.material, b.batchNumber, s.scannedAt)
            }
        }

    override fun observeTotalScanCount(): Flow<Int> = scans.map { it.size }

    override suspend fun isSerialInBatch(batchId: Long, serialNumber: String): Boolean =
        scans.value.any { it.batchId == batchId && it.serialNumber.equals(serialNumber, ignoreCase = true) }

    override suspend fun findOtherBatchWithSerial(currentBatchId: Long, serialNumber: String): String? {
        val other = scans.value.firstOrNull {
            it.batchId != currentBatchId && it.serialNumber.equals(serialNumber, ignoreCase = true)
        } ?: return null
        return batches.value.firstOrNull { it.id == other.batchId }?.batchNumber
    }

    override suspend fun insertScan(scan: CylinderScanEntity): Long {
        val id = nextScanId++
        scans.value = scans.value + scan.copy(id = id)
        return id
    }

    override suspend fun deleteScanById(scanId: Long) {
        scans.value = scans.value.filterNot { it.id == scanId }
    }
}
