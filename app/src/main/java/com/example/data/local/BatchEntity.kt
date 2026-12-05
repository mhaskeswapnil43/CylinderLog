package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "batches",
    indices = [
        Index(value = ["material", "batchNumber"], unique = true)
    ]
)
data class BatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val material: String,
    val batchNumber: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
