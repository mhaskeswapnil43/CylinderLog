package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageAnalysis
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.repository.SubmitBatchSummary
import com.example.ui.components.shareBatchExcelByEmail
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ScannerLaserCyan
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.ScanFeedbackState
import com.example.ui.viewmodel.ScannerUiState
import com.example.ui.viewmodel.ScannerViewModel
import com.example.ui.viewmodel.StagedCylinderScan
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerScreen(
    viewModel: ScannerViewModel,
    onNavigateBackForNextBatch: () -> Unit,
    onOpenBatchDetail: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var permissionRequestedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        permissionRequestedOnce = true
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    BackHandler(enabled = uiState.submittedSummary == null) {
        viewModel.requestBackExit(onNavigateBackForNextBatch)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF060B14))
    ) {
        if (hasCameraPermission) {
            CameraPreviewWithMlKit(
                isTorchOn = uiState.isTorchOn,
                onFlashSupportDetected = viewModel::setHasFlashUnit,
                onQrRawDetected = { rawValue ->
                    viewModel.onQrDetected(
                        rawPayload = rawValue,
                        onSavedHaptic = {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        },
                        onWarningHaptic = {
                            view.performHapticFeedback(HapticFeedbackConstants.REJECT)
                        }
                    )
                },
                modifier = Modifier.fillMaxSize()
            )

            ScannerReticleOverlay(
                feedback = uiState.feedback,
                isPaused = uiState.isPaused || uiState.submittedSummary != null,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            CameraPermissionFallback(
                permissionRequestedOnce = permissionRequestedOnce,
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onOpenSettings = {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    )
                    context.startActivity(intent)
                },
                onManualEntry = viewModel::openManualEntryDialog,
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            )
        }

        // Top HUD Bar
        ScannerTopHud(
            uiState = uiState,
            hasCameraPermission = hasCameraPermission,
            onBack = { viewModel.requestBackExit(onNavigateBackForNextBatch) },
            onToggleTorch = viewModel::toggleTorch,
            onOpenQueueSheet = viewModel::openStagedQueueSheet,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        )

        // Bottom HUD: Detection feedback card + staged chips + controls + Submit CTA
        ScannerBottomHud(
            uiState = uiState,
            hasCameraPermission = hasCameraPermission,
            onResumeScan = viewModel::resumeScanning,
            onUndoScan = viewModel::undoLastStagedScan,
            onRemoveStaged = viewModel::removeStagedScan,
            onDismissFeedback = viewModel::dismissFeedback,
            onToggleContinuous = viewModel::toggleContinuousScan,
            onOpenManualEntry = viewModel::openManualEntryDialog,
            onOpenQueueSheet = viewModel::openStagedQueueSheet,
            onSubmitBatch = {
                viewModel.submitStagedBatch {
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        )
    }

    if (uiState.showStagedQueueSheet) {
        ModalBottomSheet(
            onDismissRequest = viewModel::closeStagedQueueSheet
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Scanned Queue (${uiState.stagedScans.size})",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "${uiState.material} · ${uiState.batchNumber}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            viewModel.submitStagedBatch {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            }
                        },
                        enabled = uiState.stagedScans.isNotEmpty() && !uiState.isSubmitting,
                        modifier = Modifier.testTag("sheet_submit_batch_btn")
                    ) {
                        Text("Submit (${uiState.stagedScans.size})")
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    itemsIndexed(
                        items = uiState.stagedScans,
                        key = { _, item -> item.localId }
                    ) { index, item ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = "#${uiState.stagedScans.size - index}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = item.serialNumber,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.removeStagedScan(item.localId) },
                                    modifier = Modifier
                                        .size(40.dp)
                                        .testTag("remove_queued_${item.localId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Remove ${item.serialNumber}"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.showManualEntryDialog) {
        AlertDialog(
            onDismissRequest = viewModel::closeManualEntryDialog,
            title = { Text("Enter Serial Number") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Use when a cylinder QR label is damaged. Queued for ${uiState.material} · ${uiState.batchNumber}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = uiState.manualSerialInput,
                        onValueChange = viewModel::onManualSerialChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_serial_input"),
                        label = { Text("Cylinder Serial Number") },
                        placeholder = { Text("e.g. CYL-90421") },
                        isError = uiState.manualSerialError != null,
                        supportingText = uiState.manualSerialError?.let { { Text(it) } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                viewModel.submitManualSerial {
                                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                }
                            }
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitManualSerial {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        }
                    },
                    modifier = Modifier.testTag("confirm_manual_serial_btn")
                ) {
                    Text("Add to Queue")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::closeManualEntryDialog,
                    modifier = Modifier.testTag("cancel_manual_serial_btn")
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (uiState.showDiscardConfirmDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissDiscardDialog,
            title = { Text("Submit ${uiState.stagedScans.size} Scanned Cylinders?") },
            text = {
                Text(
                    "You have ${uiState.stagedScans.size} scanned serial numbers queued for ${uiState.material} (${uiState.batchNumber}) that have not been submitted yet."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitStagedBatch {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        }
                    },
                    modifier = Modifier.testTag("dialog_submit_before_exit_btn")
                ) {
                    Text("Submit Now")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = { viewModel.confirmDiscardAndExit(onNavigateBackForNextBatch) },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.testTag("dialog_discard_scans_btn")
                    ) {
                        Text("Discard")
                    }
                    TextButton(
                        onClick = viewModel::dismissDiscardDialog,
                        modifier = Modifier.testTag("dialog_keep_scanning_btn")
                    ) {
                        Text("Keep Scanning")
                    }
                }
            }
        )
    }

    uiState.submittedSummary?.let { summary ->
        BatchSubmittedDialog(
            summary = summary,
            onEmailExcel = {
                viewModel.exportSubmittedExcel(context) { uri, batch ->
                    shareBatchExcelByEmail(context, uri, batch)
                }
            },
            onNextBatch = onNavigateBackForNextBatch,
            onViewDetails = { onOpenBatchDetail(summary.batchId) }
        )
    }
}

@Composable
private fun BatchSubmittedDialog(
    summary: SubmitBatchSummary,
    onEmailExcel: () -> Unit,
    onNextBatch: () -> Unit,
    onViewDetails: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { /* Explicit action required to avoid losing Excel export option */ },
        icon = {
            Surface(
                shape = CircleShape,
                color = StatusSuccess.copy(alpha = 0.16f),
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.TaskAlt,
                        contentDescription = null,
                        tint = StatusSuccess,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        },
        title = {
            Text(
                text = "Batch Submitted",
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = summary.material,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Batch: ${summary.batchNumber}",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${summary.newlyAddedCount} newly saved · ${summary.totalInBatchCount} total in batch",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Button(
                    onClick = onEmailExcel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("email_excel_after_submit_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Email,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Email Excel Sheet (.xlsx)")
                }

                FilledTonalButton(
                    onClick = onNextBatch,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("next_material_batch_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddCircleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Next Material & Batch")
                }

                TextButton(
                    onClick = onViewDetails,
                    modifier = Modifier.testTag("view_submitted_batch_btn")
                ) {
                    Text("View Batch Records")
                }
            }
        },
        confirmButton = {},
        dismissButton = null
    )
}

@Composable
private fun CameraPreviewWithMlKit(
    isTorchOn: Boolean,
    onFlashSupportDetected: (Boolean) -> Unit,
    onQrRawDetected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }

    val barcodeScanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        BarcodeScanning.getClient(options)
    }

    val cameraController = remember(context) {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
        }
    }

    DisposableEffect(lifecycleOwner, cameraController, barcodeScanner) {
        cameraController.setImageAnalysisAnalyzer(
            mainExecutor,
            MlKitAnalyzer(
                listOf(barcodeScanner),
                ImageAnalysis.COORDINATE_SYSTEM_VIEW_REFERENCED,
                mainExecutor
            ) { result: MlKitAnalyzer.Result? ->
                val barcodes = result?.getValue(barcodeScanner) ?: return@MlKitAnalyzer
                val detected = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }
                detected?.rawValue?.let(onQrRawDetected)
            }
        )

        cameraController.initializationFuture.addListener(
            {
                val hasFlash = cameraController.cameraInfo?.hasFlashUnit() ?: false
                onFlashSupportDetected(hasFlash)
            },
            mainExecutor
        )

        cameraController.bindToLifecycle(lifecycleOwner)

        onDispose {
            cameraController.enableTorch(false)
            cameraController.clearImageAnalysisAnalyzer()
            cameraController.unbind()
            barcodeScanner.close()
        }
    }

    LaunchedEffect(isTorchOn, cameraController) {
        cameraController.enableTorch(isTorchOn)
    }

    AndroidView(
        factory = { ctx ->
            PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                controller = cameraController
            }
        },
        modifier = modifier
    )
}

@Composable
private fun ScannerReticleOverlay(
    feedback: ScanFeedbackState,
    isPaused: Boolean,
    modifier: Modifier = Modifier
) {
    val bracketColor = when (feedback) {
        is ScanFeedbackState.Staged -> StatusSuccess
        is ScanFeedbackState.Duplicate -> StatusWarning
        is ScanFeedbackState.Invalid -> StatusError
        ScanFeedbackState.Idle -> ScannerLaserCyan
    }

    val transition = rememberInfiniteTransition(label = "laser_scan")
    val laserProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laser_y"
    )

    Canvas(modifier = modifier) {
        val boxSize = (minOf(size.width, size.height) * 0.64f).coerceAtMost(680f)
        val left = (size.width - boxSize) / 2f
        val top = (size.height - boxSize) / 2f - size.height * 0.06f
        val rect = Rect(left, top, left + boxSize, top + boxSize)
        val cornerRadius = 36f

        val cutoutPath = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = rect,
                    cornerRadius = CornerRadius(cornerRadius, cornerRadius)
                )
            )
        }

        clipPath(cutoutPath, clipOp = ClipOp.Difference) {
            drawRect(color = Color(0x9E040811))
        }

        drawRoundRect(
            color = bracketColor.copy(alpha = 0.25f),
            topLeft = Offset(rect.left, rect.top),
            size = Size(rect.width, rect.height),
            cornerRadius = CornerRadius(cornerRadius, cornerRadius),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f)
        )

        val strokeWidth = 10f
        val arm = boxSize * 0.16f

        drawLine(bracketColor, Offset(rect.left, rect.top + arm), Offset(rect.left, rect.top + 16f), strokeWidth, StrokeCap.Round)
        drawLine(bracketColor, Offset(rect.left + 16f, rect.top), Offset(rect.left + arm, rect.top), strokeWidth, StrokeCap.Round)
        drawLine(bracketColor, Offset(rect.right - arm, rect.top), Offset(rect.right - 16f, rect.top), strokeWidth, StrokeCap.Round)
        drawLine(bracketColor, Offset(rect.right, rect.top + 16f), Offset(rect.right, rect.top + arm), strokeWidth, StrokeCap.Round)
        drawLine(bracketColor, Offset(rect.left, rect.bottom - arm), Offset(rect.left, rect.bottom - 16f), strokeWidth, StrokeCap.Round)
        drawLine(bracketColor, Offset(rect.left + 16f, rect.bottom), Offset(rect.left + arm, rect.bottom), strokeWidth, StrokeCap.Round)
        drawLine(bracketColor, Offset(rect.right - arm, rect.bottom), Offset(rect.right - 16f, rect.bottom), strokeWidth, StrokeCap.Round)
        drawLine(bracketColor, Offset(rect.right, rect.bottom - 16f), Offset(rect.right, rect.bottom - arm), strokeWidth, StrokeCap.Round)

        if (!isPaused) {
            val laserY = rect.top + 28f + (rect.height - 56f) * laserProgress
            drawLine(
                color = bracketColor.copy(alpha = 0.85f),
                start = Offset(rect.left + 24f, laserY),
                end = Offset(rect.right - 24f, laserY),
                strokeWidth = 4f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun ScannerTopHud(
    uiState: ScannerUiState,
    hasCameraPermission: Boolean,
    onBack: () -> Unit,
    onToggleTorch: () -> Unit,
    onOpenQueueSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(48.dp)
                .testTag("scanner_back_btn"),
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = Color(0xB30F172A),
                contentColor = Color.White
            )
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back"
            )
        }

        Surface(
            onClick = { if (uiState.stagedScans.isNotEmpty()) onOpenQueueSheet() },
            modifier = Modifier
                .weight(1f)
                .testTag("scanner_batch_pill"),
            shape = RoundedCornerShape(16.dp),
            color = Color(0xCC0F172A),
            border = BorderStroke(1.dp, Color(0x4D38BDF8))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = uiState.material,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF7DD3FC),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = uiState.batchNumber,
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0x3338BDF8)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${uiState.stagedScans.size} queued",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF38BDF8)
                        )
                        if (uiState.stagedScans.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                                contentDescription = "Inspect queued cylinders",
                                tint = Color(0xFFBAE6FD),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        if (hasCameraPermission && uiState.hasFlashUnit) {
            IconButton(
                onClick = onToggleTorch,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("flashlight_toggle_btn"),
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (uiState.isTorchOn) Color(0xFFF59E0B) else Color(0xB30F172A),
                    contentColor = if (uiState.isTorchOn) Color(0xFF0F172A) else Color.White
                )
            ) {
                Icon(
                    imageVector = if (uiState.isTorchOn) {
                        Icons.Filled.FlashlightOn
                    } else {
                        Icons.Filled.FlashlightOff
                    },
                    contentDescription = if (uiState.isTorchOn) "Turn flashlight off" else "Turn flashlight on"
                )
            }
        }
    }
}

@Composable
private fun ScannerBottomHud(
    uiState: ScannerUiState,
    hasCameraPermission: Boolean,
    onResumeScan: () -> Unit,
    onUndoScan: () -> Unit,
    onRemoveStaged: (Long) -> Unit,
    onDismissFeedback: () -> Unit,
    onToggleContinuous: () -> Unit,
    onOpenManualEntry: () -> Unit,
    onOpenQueueSheet: () -> Unit,
    onSubmitBatch: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedContent(
            targetState = uiState.feedback,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "scan_feedback_card"
        ) { feedback ->
            when (feedback) {
                ScanFeedbackState.Idle -> {
                    if (hasCameraPermission) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xB30F172A),
                            border = BorderStroke(1.dp, Color(0x33FFFFFF))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.QrCode2,
                                    contentDescription = null,
                                    tint = ScannerLaserCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = stringResource(R.string.scanner_instruction),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFE2E8F0)
                                )
                            }
                        }
                    }
                }

                is ScanFeedbackState.Staged -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xF0064E3B),
                        border = BorderStroke(1.dp, StatusSuccess)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = Color(0xFF6EE7B7),
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Serial Detected · Tap Submit When Done",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color(0xFFA7F3D0)
                                        )
                                        Text(
                                            text = feedback.serialNumber,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                TextButton(
                                    onClick = onUndoScan,
                                    colors = ButtonDefaults.textButtonColors(
                                        contentColor = Color(0xFFD1FAE5)
                                    ),
                                    modifier = Modifier.testTag("undo_scan_btn")
                                ) {
                                    Text(stringResource(R.string.undo))
                                }
                            }

                            feedback.otherBatchWarning?.let { otherBatch ->
                                Text(
                                    text = "Note: Also logged previously in batch $otherBatch",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFFDE68A)
                                )
                            }
                        }
                    }
                }

                is ScanFeedbackState.Duplicate -> {
                    Surface(
                        onClick = onDismissFeedback,
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xF078350F),
                        border = BorderStroke(1.dp, StatusWarning)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WarningAmber,
                                contentDescription = null,
                                tint = Color(0xFFFCD34D),
                                modifier = Modifier.size(26.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = feedback.locationLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFFDE68A)
                                )
                                Text(
                                    text = feedback.serialNumber,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                is ScanFeedbackState.Invalid -> {
                    Surface(
                        onClick = onDismissFeedback,
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xF07F1D1D),
                        border = BorderStroke(1.dp, StatusError)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = Color(0xFFFCA5A5),
                                modifier = Modifier.size(26.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = feedback.reason,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                                if (feedback.rawPreview.isNotBlank()) {
                                    Text(
                                        text = feedback.rawPreview,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = Color(0xFFFECACA),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = uiState.stagedScans.isNotEmpty()) {
            StagedSerialStrip(
                scans = uiState.stagedScans,
                onRemove = onRemoveStaged,
                onViewAll = onOpenQueueSheet
            )
        }

        AnimatedVisibility(visible = uiState.isPaused && hasCameraPermission) {
            Button(
                onClick = onResumeScan,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("resume_scanning_btn"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Scan Next Cylinder")
            }
        }

        // Bottom dock: Mode + Manual Entry + Primary Submit CTA
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xE60F172A),
            border = BorderStroke(1.dp, Color(0x3394A3B8))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = onToggleContinuous,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("scan_mode_toggle_btn"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (uiState.settings.continuousScan) {
                                Color(0x3338BDF8)
                            } else {
                                Color(0x33F59E0B)
                            },
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = if (uiState.settings.continuousScan) {
                                Icons.Filled.Speed
                            } else {
                                Icons.Filled.PauseCircle
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (uiState.settings.continuousScan) "Continuous" else "Single Scan",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenManualEntry,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("manual_entry_btn"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0x66CBD5E1)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EditNote,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.manual_entry),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Button(
                    onClick = onSubmitBatch,
                    enabled = uiState.stagedScans.isNotEmpty() && !uiState.isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("submit_scanned_batch_btn"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusSuccess,
                        contentColor = Color(0xFF022C22),
                        disabledContainerColor = Color(0xFF1E293B),
                        disabledContentColor = Color(0xFF64748B)
                    )
                ) {
                    if (uiState.isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF022C22)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.TaskAlt,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (uiState.stagedScans.isEmpty()) {
                            "Scan QR Codes to Submit"
                        } else {
                            "Submit Batch (${uiState.stagedScans.size})"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun StagedSerialStrip(
    scans: List<StagedCylinderScan>,
    onRemove: (Long) -> Unit,
    onViewAll: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (scans.size > 3) {
            Surface(
                onClick = onViewAll,
                shape = RoundedCornerShape(10.dp),
                color = Color(0xCC1E293B),
                border = BorderStroke(1.dp, Color(0x4D38BDF8))
            ) {
                Text(
                    text = "All (${scans.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF7DD3FC),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
        }

        scans.take(6).forEach { scan ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xCC0F172A),
                border = BorderStroke(1.dp, Color(0x4D10B981))
            ) {
                Row(
                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = scan.serialNumber,
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = Color.White
                    )
                    IconButton(
                        onClick = { onRemove(scan.localId) },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Remove ${scan.serialNumber}",
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraPermissionFallback(
    permissionRequestedOnce: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onManualEntry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 420.dp),
            shape = MaterialTheme.shapes.large,
            color = Color(0xFF111827),
            border = BorderStroke(1.dp, Color(0xFF334155))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0x3338BDF8),
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.CameraAlt,
                            contentDescription = null,
                            tint = ScannerLaserCyan,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.camera_permission_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.camera_permission_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFCBD5E1),
                    textAlign = TextAlign.Center
                )

                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("grant_camera_permission_btn")
                ) {
                    Text(stringResource(R.string.grant_camera_permission))
                }

                if (permissionRequestedOnce) {
                    OutlinedButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_settings_btn"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFBAE6FD))
                    ) {
                        Text(stringResource(R.string.open_app_settings))
                    }
                }

                TextButton(
                    onClick = onManualEntry,
                    modifier = Modifier.testTag("permission_fallback_manual_btn")
                ) {
                    Text("Or Enter Serial Manually", color = Color(0xFF94A3B8))
                }
            }
        }
    }
}
