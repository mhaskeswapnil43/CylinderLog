package com.example.data.local

data class BatchWithCount(
    val id: Long,
    val material: String,
    val batchNumber: String,
    val createdAt: Long,
    val updatedAt: Long,
    val scanCount: Int,
    val lastScannedAt: Long?
)

data class ScanHistoryItem(
    val id: Long,
    val batchId: Long,
    val serialNumber: String,
    val material: String,
    val batchNumber: String,
    val scannedAt: Long
)
