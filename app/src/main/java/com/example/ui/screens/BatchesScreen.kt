package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.BatchWithCount
import com.example.ui.components.BatchSummaryCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.BatchesViewModel

@Composable
fun BatchesScreen(
    viewModel: BatchesViewModel,
    onOpenScanner: (material: String, batchNumber: String) -> Unit,
    onOpenBatchDetail: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    var batchPendingDelete by remember { mutableStateOf<BatchWithCount?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "hero_header") {
                FacilityHeroCard(
                    totalBatches = uiState.totalBatchesCount,
                    totalCylinders = uiState.totalCylindersCount
                )
            }

            item(key = "batch_setup_form") {
                val quickMaterials = remember(uiState.availableMaterials) {
                    (uiState.availableMaterials + viewModel.defaultMaterialSuggestions).distinct()
                }
                BatchSetupCard(
                    materialInput = uiState.materialInput,
                    batchNumberInput = uiState.batchNumberInput,
                    materialError = uiState.materialError,
                    batchNumberError = uiState.batchNumberError,
                    quickMaterials = quickMaterials,
                    onMaterialChange = viewModel::onMaterialChange,
                    onBatchNumberChange = viewModel::onBatchNumberChange,
                    onSubmit = {
                        focusManager.clearFocus()
                        viewModel.startScanningForBatch(onOpenScanner)
                    }
                )
            }

            item(key = "batches_section_header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.active_batches_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "${uiState.batches.size} shown",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (uiState.totalBatchesCount > 0) {
                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = viewModel::onSearchQueryChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_batches_input"),
                            placeholder = { Text(stringResource(R.string.search_batches_hint)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null
                                )
                            },
                            trailingIcon = {
                                if (uiState.searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { viewModel.onSearchQueryChange("") },
                                        modifier = Modifier.testTag("clear_batch_search_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Clear,
                                            contentDescription = "Clear search"
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium
                        )

                        if (uiState.availableMaterials.size > 1) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = uiState.selectedMaterialFilter == null,
                                    onClick = { viewModel.onMaterialFilterSelected(null) },
                                    label = { Text("All") },
                                    modifier = Modifier.testTag("filter_material_all")
                                )
                                uiState.availableMaterials.forEach { material ->
                                    FilterChip(
                                        selected = uiState.selectedMaterialFilter == material,
                                        onClick = { viewModel.onMaterialFilterSelected(material) },
                                        label = { Text(material) },
                                        modifier = Modifier.testTag("filter_material_$material")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.batches.isEmpty()) {
                item(key = "empty_batches") {
                    EmptyStateCard(
                        icon = Icons.Outlined.Inventory2,
                        title = if (uiState.totalBatchesCount == 0) {
                            stringResource(R.string.empty_batches_title)
                        } else {
                            "No Matching Batches"
                        },
                        body = if (uiState.totalBatchesCount == 0) {
                            stringResource(R.string.empty_batches_body)
                        } else {
                            "Try clearing the search query or material filter."
                        }
                    )
                }
            } else {
                items(
                    items = uiState.batches,
                    key = { it.id }
                ) { batch ->
                    BatchSummaryCard(
                        batch = batch,
                        onOpenDetail = { onOpenBatchDetail(batch.id) },
                        onQuickScan = { onOpenScanner(batch.material, batch.batchNumber) },
                        onDeleteRequest = { batchPendingDelete = batch }
                    )
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    batchPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { batchPendingDelete = null },
            title = { Text("Delete Batch ${target.batchNumber}?") },
            text = {
                Text(
                    "This removes batch ${target.batchNumber} (${target.material}) and all ${target.scanCount} recorded cylinder serial numbers from this device."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteBatch(target.id)
                        batchPendingDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_delete_batch_btn")
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { batchPendingDelete = null },
                    modifier = Modifier.testTag("cancel_delete_batch_btn")
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun FacilityHeroCard(
    totalBatches: Int,
    totalCylinders: Int
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large),
        shape = MaterialTheme.shapes.large,
        tonalElevation = 4.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_facility_banner_1796482080252),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xEC091526),
                                Color(0xCC0D233D),
                                Color(0x88133256)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.facility_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFBAE6FD)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0x3310B981),
                        border = BorderStroke(1.dp, Color(0xFF34D399))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudOff,
                                contentDescription = null,
                                tint = Color(0xFF6EE7B7),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "OFFLINE",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFECFDF5),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HeroStatPill(
                        label = "BATCHES",
                        value = totalBatches.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    HeroStatPill(
                        label = "CYLINDERS LOGGED",
                        value = totalCylinders.toString(),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color(0x4D0F172A),
        border = BorderStroke(1.dp, Color(0x3394A3B8))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFCBD5E1)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF38BDF8)
            )
        }
    }
}

@Composable
private fun BatchSetupCard(
    materialInput: String,
    batchNumberInput: String,
    materialError: String?,
    batchNumberError: String?,
    quickMaterials: List<String>,
    onMaterialChange: (String) -> Unit,
    onBatchNumberChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.new_batch_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            OutlinedTextField(
                value = materialInput,
                onValueChange = onMaterialChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("material_input"),
                label = { Text(stringResource(R.string.material_label)) },
                placeholder = { Text(stringResource(R.string.material_hint)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Science,
                        contentDescription = null
                    )
                },
                trailingIcon = {
                    if (materialInput.isNotEmpty()) {
                        IconButton(
                            onClick = { onMaterialChange("") },
                            modifier = Modifier.testTag("clear_material_input_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Clear,
                                contentDescription = "Clear material"
                            )
                        }
                    }
                },
                isError = materialError != null,
                supportingText = materialError?.let { { Text(it) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Next
                ),
                shape = MaterialTheme.shapes.medium
            )

            if (quickMaterials.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickMaterials.forEach { suggestion ->
                        val isSelected = materialInput.equals(suggestion, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = { onMaterialChange(suggestion) },
                            label = {
                                Text(
                                    text = suggestion,
                                    fontFamily = JetBrainsMonoFontFamily
                                )
                            },
                            leadingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            modifier = Modifier.testTag("preset_material_$suggestion")
                        )
                    }
                }
            }

            OutlinedTextField(
                value = batchNumberInput,
                onValueChange = onBatchNumberChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("batch_number_input"),
                label = { Text(stringResource(R.string.batch_number_label)) },
                placeholder = { Text(stringResource(R.string.batch_number_hint)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Tag,
                        contentDescription = null
                    )
                },
                isError = batchNumberError != null,
                supportingText = batchNumberError?.let { { Text(it) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                shape = MaterialTheme.shapes.medium
            )

            Button(
                onClick = onSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("start_scanning_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(
                    imageVector = Icons.Filled.QrCodeScanner,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.start_scanning_cta),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}
