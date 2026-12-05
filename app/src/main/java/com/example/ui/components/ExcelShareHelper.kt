package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.local.BatchWithCount

fun shareBatchExcelByEmail(
    context: Context,
    excelUri: Uri,
    batch: BatchWithCount
) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        putExtra(Intent.EXTRA_STREAM, excelUri)
        putExtra(
            Intent.EXTRA_SUBJECT,
            "Cylinder Filling Report: ${batch.material} - Batch ${batch.batchNumber}"
        )
        putExtra(
            Intent.EXTRA_TEXT,
            "Attached is the Excel cylinder serial log for:\n" +
                "Material: ${batch.material}\n" +
                "Batch Number: ${batch.batchNumber}\n" +
                "Total Cylinders: ${batch.scanCount}"
        )
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(
        Intent.createChooser(shareIntent, "Email or Share Excel (.xlsx)")
    )
}
