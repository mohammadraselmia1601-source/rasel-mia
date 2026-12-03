package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SettingsRemote
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.RemoteViewModel
import com.example.ui.screens.ProtocolDiscoveryScreen
import com.example.ui.screens.RemoteScreen
import com.example.ui.screens.SettingsAndHardwareScreen
import com.example.ui.screens.TimerScreen
import com.example.ui.theme.MideaRemoteTheme

sealed class RemoteDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    data object Remote : RemoteDestination(
        route = "remote",
        labelRes = R.string.nav_remote,
        selectedIcon = Icons.Rounded.SettingsRemote,
        unselectedIcon = Icons.Outlined.SettingsRemote,
    )

    data object Timer : RemoteDestination(
        route = "timer",
        labelRes = R.string.nav_timer,
        selectedIcon = Icons.Rounded.Timer,
        unselectedIcon = Icons.Outlined.Timer,
    )

    data object Protocol : RemoteDestination(
        route = "protocol",
        labelRes = R.string.nav_protocol,
        selectedIcon = Icons.Rounded.Science,
        unselectedIcon = Icons.Outlined.Science,
    )

    data object Settings : RemoteDestination(
        route = "settings",
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
    )
}

private val TOP_DESTINATIONS = listOf(
    RemoteDestination.Remote,
    RemoteDestination.Timer,
    RemoteDestination.Protocol,
    RemoteDestination.Settings,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: RemoteViewModel = viewModel()
            MideaAcRemoteApp(viewModel = viewModel)
        }
    }
}

@Composable
fun MideaAcRemoteApp(
    viewModel: RemoteViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    MideaRemoteTheme(themeMode = uiState.settings.themeMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 680.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            TOP_DESTINATIONS.forEach { dest ->
                                val selected = currentDestination?.hierarchy?.any {
                                    it.route == dest.route
                                } == true
                                val label = stringResource(dest.labelRes)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = label,
                                        )
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("nav_${dest.route}"),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useNavRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            TOP_DESTINATIONS.forEach { dest ->
                                val selected = currentDestination?.hierarchy?.any {
                                    it.route == dest.route
                                } == true
                                val label = stringResource(dest.labelRes)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = label,
                                        )
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("nav_${dest.route}"),
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = RemoteDestination.Remote.route,
                        modifier = Modifier.weight(1f),
                    ) {
                        composable(RemoteDestination.Remote.route) {
                            RemoteScreen(
                                uiState = uiState,
                                onTogglePower = viewModel::togglePower,
                                onTempUp = viewModel::increaseTemperature,
                                onTempDown = viewModel::decreaseTemperature,
                                onCycleMode = viewModel::cycleMode,
                                onSelectMode = viewModel::selectMode,
                                onCycleFan = viewModel::cycleFanSpeed,
                                onToggleSwingV = viewModel::toggleVerticalSwing,
                                onToggleSwingH = viewModel::toggleHorizontalSwing,
                                onToggleTurbo = viewModel::toggleTurbo,
                                onToggleEco = viewModel::toggleEco,
                                onToggleSleep = viewModel::toggleSleep,
                                onToggleLed = viewModel::toggleLedDisplay,
                                onToggleIFeel = viewModel::toggleIFeel,
                                onToggleSelfClean = viewModel::requestSelfCleanToggle,
                                onOpenTimer = { navigateToTab(RemoteDestination.Timer.route) },
                                onOpenProtocolDiscovery = { navigateToTab(RemoteDestination.Protocol.route) },
                                onOpenSettings = { navigateToTab(RemoteDestination.Settings.route) },
                                onOpenHardware = { navigateToTab(RemoteDestination.Settings.route) },
                            )
                        }

                        composable(RemoteDestination.Timer.route) {
                            TimerScreen(
                                uiState = uiState,
                                onStartAppTimer = viewModel::startAppTimer,
                                onCancelAppTimer = viewModel::cancelAppTimer,
                                onSetNativeIrTimer = viewModel::setNativeIrTimer,
                            )
                        }

                        composable(RemoteDestination.Protocol.route) {
                            ProtocolDiscoveryScreen(
                                uiState = uiState,
                                onSelectProfile = { profile ->
                                    viewModel.updateSettings { it.copy(selectedProfile = profile) }
                                },
                                onSendProbe = { profile, powerOn ->
                                    viewModel.sendProtocolDiscoveryProbe(profile, powerOn)
                                },
                                onMarkVerification = viewModel::markVerificationStatus,
                            )
                        }

                        composable(RemoteDestination.Settings.route) {
                            SettingsAndHardwareScreen(
                                uiState = uiState,
                                onUpdateSettings = viewModel::updateSettings,
                                onSendTestTransmission = viewModel::sendTestTransmission,
                                onApplyDefaultPreset = viewModel::applyDefaultPresetToRemote,
                                onRefreshHardware = viewModel::refreshHardwareInfo,
                            )
                        }
                    }
                }
            }

            val pending = uiState.pendingConfirmation
            if (pending != null) {
                AlertDialog(
                    onDismissRequest = viewModel::dismissConfirmation,
                    title = { Text(pending.title) },
                    text = { Text(pending.message) },
                    confirmButton = {
                        TextButton(onClick = viewModel::confirmPendingAction) {
                            Text(pending.actionLabel)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = viewModel::dismissConfirmation) {
                            Text("Cancel")
                        }
                    },
                )
            }
        }
    }
}
