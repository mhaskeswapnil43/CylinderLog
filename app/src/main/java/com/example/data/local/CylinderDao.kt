package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CylinderDao {

    @Query(
        """
        SELECT b.id, b.material, b.batchNumber, b.createdAt, b.updatedAt,
               COUNT(s.id) AS scanCount,
               MAX(s.scannedAt) AS lastScannedAt
        FROM batches b
        LEFT JOIN cylinder_scans s ON b.id = s.batchId
        GROUP BY b.id
        ORDER BY b.updatedAt DESC
        """
    )
    fun observeBatchesWithCount(): Flow<List<BatchWithCount>>

    @Query(
        """
        SELECT b.id, b.material, b.batchNumber, b.createdAt, b.updatedAt,
               COUNT(s.id) AS scanCount,
               MAX(s.scannedAt) AS lastScannedAt
        FROM batches b
        LEFT JOIN cylinder_scans s ON b.id = s.batchId
        WHERE b.id = :batchId
        GROUP BY b.id
        """
    )
    fun observeBatchWithCount(batchId: Long): Flow<BatchWithCount?>

    @Query("SELECT * FROM batches WHERE id = :batchId LIMIT 1")
    suspend fun getBatchById(batchId: Long): BatchEntity?

    @Query(
        """
        SELECT * FROM batches
        WHERE UPPER(material) = UPPER(:material) AND UPPER(batchNumber) = UPPER(:batchNumber)
        LIMIT 1
        """
    )
    suspend fun findBatch(material: String, batchNumber: String): BatchEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBatch(batch: BatchEntity): Long

    @Query(
        """
        UPDATE batches
        SET material = :material, batchNumber = :batchNumber, updatedAt = :updatedAt
        WHERE id = :batchId
        """
    )
    suspend fun updateBatchInfo(batchId: Long, material: String, batchNumber: String, updatedAt: Long)

    @Query("UPDATE batches SET updatedAt = :updatedAt WHERE id = :batchId")
    suspend fun touchBatch(batchId: Long, updatedAt: Long)

    @Query("DELETE FROM batches WHERE id = :batchId")
    suspend fun deleteBatchById(batchId: Long)

    @Query(
        """
        SELECT * FROM cylinder_scans
        WHERE batchId = :batchId
        ORDER BY scannedAt DESC, id DESC
        """
    )
    fun observeScansForBatch(batchId: Long): Flow<List<CylinderScanEntity>>

    @Query(
        """
        SELECT * FROM cylinder_scans
        WHERE batchId = :batchId
        ORDER BY scannedAt ASC, id ASC
        """
    )
    suspend fun getScansForBatchOnce(batchId: Long): List<CylinderScanEntity>

    @Query("SELECT COUNT(*) FROM cylinder_scans WHERE batchId = :batchId")
    suspend fun countScansForBatch(batchId: Long): Int

    @Query(
        """
        SELECT s.id, s.batchId, s.serialNumber, b.material, b.batchNumber, s.scannedAt
        FROM cylinder_scans s
        INNER JOIN batches b ON s.batchId = b.id
        ORDER BY s.scannedAt DESC, s.id DESC
        """
    )
    fun observeAllScanHistory(): Flow<List<ScanHistoryItem>>

    @Query("SELECT COUNT(*) FROM cylinder_scans")
    fun observeTotalScanCount(): Flow<Int>

    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM cylinder_scans
            WHERE batchId = :batchId AND UPPER(serialNumber) = UPPER(:serialNumber)
        )
        """
    )
    suspend fun isSerialInBatch(batchId: Long, serialNumber: String): Boolean

    @Query(
        """
        SELECT b.batchNumber
        FROM cylinder_scans s
        INNER JOIN batches b ON s.batchId = b.id
        WHERE s.batchId != :currentBatchId AND UPPER(s.serialNumber) = UPPER(:serialNumber)
        ORDER BY s.scannedAt DESC
        LIMIT 1
        """
    )
    suspend fun findOtherBatchWithSerial(currentBatchId: Long, serialNumber: String): String?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertScan(scan: CylinderScanEntity): Long

    @Query("DELETE FROM cylinder_scans WHERE id = :scanId")
    suspend fun deleteScanById(scanId: Long)
}
