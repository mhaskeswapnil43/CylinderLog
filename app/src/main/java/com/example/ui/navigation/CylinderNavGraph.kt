package com.example.ui.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.AppContainer
import com.example.R
import com.example.ui.screens.BatchDetailScreen
import com.example.ui.screens.BatchesScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.viewmodel.BatchDetailViewModel
import com.example.ui.viewmodel.BatchesViewModel
import com.example.ui.viewmodel.CylinderViewModelFactory
import com.example.ui.viewmodel.HistoryViewModel
import com.example.ui.viewmodel.ScannerViewModel
import kotlinx.serialization.Serializable

@Serializable
data object BatchesRoute

@Serializable
data object HistoryRoute

@Serializable
data class ScannerRoute(val material: String, val batchNumber: String)

@Serializable
data class BatchDetailRoute(val batchId: Long)

@Composable
fun CylinderNavGraph(
    container: AppContainer,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val isBatchesTab = currentDestination?.hasRoute<BatchesRoute>() == true
    val isHistoryTab = currentDestination?.hasRoute<HistoryRoute>() == true
    val showTopLevelNav = isBatchesTab || isHistoryTab

    val navigateToTopLevel: (Any) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = if (showTopLevelNav) {
                WindowInsets.safeDrawing
            } else {
                WindowInsets(0, 0, 0, 0)
            },
            bottomBar = {
                if (showTopLevelNav && !useNavigationRail) {
                    NavigationBar {
                        NavigationBarItem(
                            selected = isBatchesTab,
                            onClick = { navigateToTopLevel(BatchesRoute) },
                            icon = {
                                Icon(
                                    imageVector = if (isBatchesTab) {
                                        Icons.Filled.Inventory2
                                    } else {
                                        Icons.Outlined.Inventory2
                                    },
                                    contentDescription = stringResource(R.string.nav_batches)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_batches)) },
                            modifier = Modifier.testTag("nav_batches_tab")
                        )
                        NavigationBarItem(
                            selected = isHistoryTab,
                            onClick = { navigateToTopLevel(HistoryRoute) },
                            icon = {
                                Icon(
                                    imageVector = if (isHistoryTab) {
                                        Icons.Filled.History
                                    } else {
                                        Icons.Outlined.History
                                    },
                                    contentDescription = stringResource(R.string.nav_history)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_history)) },
                            modifier = Modifier.testTag("nav_history_tab")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && useNavigationRail) {
                    NavigationRail {
                        NavigationRailItem(
                            selected = isBatchesTab,
                            onClick = { navigateToTopLevel(BatchesRoute) },
                            icon = {
                                Icon(
                                    imageVector = if (isBatchesTab) {
                                        Icons.Filled.Inventory2
                                    } else {
                                        Icons.Outlined.Inventory2
                                    },
                                    contentDescription = stringResource(R.string.nav_batches)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_batches)) },
                            modifier = Modifier.testTag("rail_batches_tab")
                        )
                        NavigationRailItem(
                            selected = isHistoryTab,
                            onClick = { navigateToTopLevel(HistoryRoute) },
                            icon = {
                                Icon(
                                    imageVector = if (isHistoryTab) {
                                        Icons.Filled.History
                                    } else {
                                        Icons.Outlined.History
                                    },
                                    contentDescription = stringResource(R.string.nav_history)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_history)) },
                            modifier = Modifier.testTag("rail_history_tab")
                        )
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = BatchesRoute,
                    modifier = Modifier.weight(1f)
                ) {
                    composable<BatchesRoute> {
                        val vm: BatchesViewModel = viewModel(
                            factory = CylinderViewModelFactory(container)
                        )
                        BatchesScreen(
                            viewModel = vm,
                            onOpenScanner = { material, batchNumber ->
                                navController.navigate(ScannerRoute(material, batchNumber))
                            },
                            onOpenBatchDetail = { batchId ->
                                navController.navigate(BatchDetailRoute(batchId))
                            }
                        )
                    }

                    composable<HistoryRoute> {
                        val vm: HistoryViewModel = viewModel(
                            factory = CylinderViewModelFactory(container)
                        )
                        HistoryScreen(
                            viewModel = vm,
                            onOpenBatchDetail = { batchId ->
                                navController.navigate(BatchDetailRoute(batchId))
                            }
                        )
                    }

                    composable<ScannerRoute> { entry ->
                        val route = entry.toRoute<ScannerRoute>()
                        val vm: ScannerViewModel = viewModel(
                            factory = CylinderViewModelFactory(
                                container = container,
                                material = route.material,
                                batchNumber = route.batchNumber
                            )
                        )
                        ScannerScreen(
                            viewModel = vm,
                            onNavigateBackForNextBatch = {
                                navController.popBackStack(BatchesRoute, inclusive = false)
                            },
                            onOpenBatchDetail = { batchId ->
                                navController.navigate(BatchDetailRoute(batchId)) {
                                    popUpTo(BatchesRoute) { inclusive = false }
                                }
                            }
                        )
                    }

                    composable<BatchDetailRoute> { entry ->
                        val route = entry.toRoute<BatchDetailRoute>()
                        val vm: BatchDetailViewModel = viewModel(
                            factory = CylinderViewModelFactory(
                                container = container,
                                batchId = route.batchId
                            )
                        )
                        BatchDetailScreen(
                            viewModel = vm,
                            onNavigateBack = { navController.popBackStack() },
                            onOpenScanner = { material, batchNumber ->
                                navController.navigate(ScannerRoute(material, batchNumber))
                            }
                        )
                    }
                }
            }
        }
    }
}
