package com.example.solanakotlincomposescaffold.ui.navigation

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.solanakotlincomposescaffold.ui.components.BurnBottomSheet
import com.example.solanakotlincomposescaffold.ui.components.BuyBottomSheet
import com.example.solanakotlincomposescaffold.ui.components.CreateTokenBottomSheet
import com.example.solanakotlincomposescaffold.ui.components.FireBurstOverlay
import com.example.solanakotlincomposescaffold.ui.components.SellBottomSheet
import com.example.solanakotlincomposescaffold.ui.components.SupernovaToast
import com.example.solanakotlincomposescaffold.ui.screens.ForgeScreen
import com.example.solanakotlincomposescaffold.ui.screens.PulseScreen
import com.example.solanakotlincomposescaffold.ui.screens.TerminalScreen
import com.example.solanakotlincomposescaffold.ui.theme.BorderSubtle
import com.example.solanakotlincomposescaffold.ui.theme.ElectricCyan
import com.example.solanakotlincomposescaffold.ui.theme.Obsidian
import com.example.solanakotlincomposescaffold.ui.theme.TextDim
import com.example.solanakotlincomposescaffold.viewmodel.MainViewModel
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender

sealed class Screen(val route: String, val label: String, val icon: ImageVector) {
    object Forge : Screen("forge", "Forge", Icons.Default.Edit)
    object Pulse : Screen("pulse", "Pulse", Icons.Default.List)
    object Terminal : Screen("terminal", "Terminal", Icons.Default.AccountCircle)
}

val screens = listOf(Screen.Forge, Screen.Pulse, Screen.Terminal)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation(
    intentSender: ActivityResultSender
) {
    val navController = rememberNavController()
    val viewModel: MainViewModel = hiltViewModel()
    val viewState by viewModel.viewState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.loadConnection()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Obsidian,
            contentColor = MaterialTheme.colorScheme.onBackground,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                SupernovaBottomBar(navController = navController)
            }
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = Screen.Forge.route,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                composable(Screen.Forge.route) {
                    ForgeScreen(
                        viewModel = viewModel,
                        intentSender = intentSender
                    )
                }
                composable(Screen.Pulse.route) {
                    PulseScreen(
                        viewModel = viewModel,
                        intentSender = intentSender
                    )
                }
                composable(Screen.Terminal.route) {
                    TerminalScreen(
                        viewModel = viewModel,
                        intentSender = intentSender
                    )
                }
            }
        }

        // Bottom sheets rendered above Scaffold so they overlay the bottom bar
        if (viewState.showBuyDialog && viewState.selectedToken != null) {
            BuyBottomSheet(
                token = viewState.selectedToken!!,
                onDismiss = { viewModel.closeBuyDialog() },
                onConfirm = { solAmount ->
                    viewModel.buyToken(intentSender, solAmount)
                }
            )
        }

        if (viewState.showSellDialog && viewState.selectedToken != null) {
            SellBottomSheet(
                token = viewState.selectedToken!!,
                onDismiss = { viewModel.closeSellDialog() },
                onConfirm = { tokenAmount ->
                    viewModel.sellToken(intentSender, tokenAmount)
                }
            )
        }

        if (viewState.showCreateTokenDialog) {
            CreateTokenBottomSheet(
                onDismiss = { viewModel.closeCreateTokenDialog() },
                onConfirm = { params ->
                    viewModel.createToken(intentSender, params)
                }
            )
        }

        if (viewState.showBurnDialog && viewState.burnTarget != null) {
            BurnBottomSheet(
                token = viewState.burnTarget!!,
                onDismiss = { viewModel.closeBurnDialog() },
                onConfirmBurn = { viewModel.executeBurn() }
            )
        }

        // Fire burst overlay after burn execution
        FireBurstOverlay(
            visible = viewState.showBurnEffect,
            onFinished = { viewModel.dismissBurnEffect() }
        )

        // Themed toast notification
        SupernovaToast(
            message = viewState.snackbarMessage,
            explicitType = viewState.notificationType,
            onDismiss = { viewModel.clearSnackBar() }
        )
    }
}

@Composable
fun SupernovaBottomBar(navController: NavHostController) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val view = LocalView.current

    Column {
        Divider(color = BorderSubtle, thickness = 0.5.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .background(Obsidian),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            screens.forEach { screen ->
                val selected = currentRoute == screen.route
                val color = if (selected) ElectricCyan else TextDim

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            if (currentRoute != screen.route) {
                                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.startDestinationId) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }
                        .padding(vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = screen.icon,
                        contentDescription = screen.label,
                        tint = color,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = screen.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = color
                    )
                }
            }
        }
    }
}
