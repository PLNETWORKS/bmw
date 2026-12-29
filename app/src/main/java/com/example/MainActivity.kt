package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.firebase.AppUserRole
import com.example.data.firebase.AuthorizedUserRecord
import com.example.data.firebase.LotteryCrudDraft
import com.example.ui.AuthGateUiState
import com.example.ui.AuthGateViewModel
import com.example.ui.MainViewModel
import com.example.ui.audit.AuditScreen
import com.example.ui.auth.AccessDeniedScreen
import com.example.ui.auth.AccessLoadingScreen
import com.example.ui.auth.LoginScreen
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.permissions.PermissionWizardScreen
import com.example.ui.schedule.ScheduleScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.AlertaCierresTheme
import com.example.ui.theme.LocalAlertaColors
import com.example.ui.theme.resolveIsDarkTheme
import kotlinx.coroutines.launch

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_SCHEDULE = "schedule"
const val ROUTE_AUDIT = "audit"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_PERMISSIONS = "permissions"

private data class NavDestinationItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val PrimaryDestinations = listOf(
    NavDestinationItem(
        route = ROUTE_DASHBOARD,
        labelRes = R.string.nav_dashboard,
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_dashboard"
    ),
    NavDestinationItem(
        route = ROUTE_SCHEDULE,
        labelRes = R.string.nav_schedule,
        selectedIcon = Icons.Filled.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth,
        testTag = "nav_schedule"
    ),
    NavDestinationItem(
        route = ROUTE_AUDIT,
        labelRes = R.string.nav_audit,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_audit"
    ),
    NavDestinationItem(
        route = ROUTE_SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val authGateVm: AuthGateViewModel = viewModel(
                factory = AuthGateViewModel.Factory(application)
            )
            val config by authGateVm.operatorConfig.collectAsStateWithLifecycle()
            val isDark = resolveIsDarkTheme(config.themeMode)

            DisposableEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
                onDispose {}
            }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        authGateVm.refreshPermissions()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            AlertaCierresTheme(themeMode = config.themeMode) {
                val needsPermissions by authGateVm.needsInitialPermissionWizard.collectAsStateWithLifecycle()
                val permissionsStatus by authGateVm.permissionsStatus.collectAsStateWithLifecycle()
                val accessibilityEnabled by authGateVm.accessibilityEnabled.collectAsStateWithLifecycle()
                val writeSettingsGranted by authGateVm.writeSettingsGranted.collectAsStateWithLifecycle()
                val authGateState by authGateVm.authGateState.collectAsStateWithLifecycle()
                val context = LocalContext.current

                // 1. Verify critical system permissions first on startup
                when (needsPermissions) {
                    null -> AccessLoadingScreen(email = null)
                    true -> {
                        PermissionWizardScreen(
                            status = permissionsStatus,
                            accessibilityEnabled = accessibilityEnabled,
                            writeSettingsGranted = writeSettingsGranted,
                            isInitialOnboarding = true,
                            autoStartSequence = true,
                            onRefreshPermissions = authGateVm::refreshPermissions,
                            onComplete = authGateVm::completeInitialPermissions,
                            onNavigateBack = authGateVm::completeInitialPermissions
                        )
                    }
                    false -> {
                        // 2. Mandatory Google Sign-In & Firestore RBAC Gate
                        when (val state = authGateState) {
                            AuthGateUiState.SignedOut -> LoginScreen()
                            is AuthGateUiState.Verifying -> AccessLoadingScreen(email = state.email)
                            is AuthGateUiState.Denied -> AccessDeniedScreen(
                                email = state.email,
                                reason = state.reason,
                                onRetry = authGateVm::retryAccessVerification,
                                onSignOutAndSwitch = { authGateVm.signOut(context) }
                            )
                            is AuthGateUiState.Authorized -> {
                                // 3. Key authenticated subtree by uid + role to cleanly reset listeners on account/role change
                                key(state.uid, state.record.role) {
                                    val mainVm: MainViewModel = viewModel(
                                        key = "${state.uid}_${state.record.role}",
                                        factory = MainViewModel.Factory(
                                            application = application,
                                            currentUserUid = state.uid,
                                            initialUserRecord = state.record
                                        )
                                    )
                                    AlertaCierresAppShell(
                                        viewModel = mainVm,
                                        userRecord = state.record,
                                        onSignOut = { authGateVm.signOut(context) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlertaCierresAppShell(
    viewModel: MainViewModel,
    userRecord: AuthorizedUserRecord,
    onSignOut: () -> Unit
) {
    val palette = LocalAlertaColors.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD
    val scope = rememberCoroutineScope()

    val role = userRecord.roleEnum()
    val nowMillis by viewModel.nowMillis.collectAsStateWithLifecycle()
    val config by viewModel.operatorConfig.collectAsStateWithLifecycle()
    val permissionsStatus by viewModel.permissionsStatus.collectAsStateWithLifecycle()
    val accessibilityEnabled by viewModel.accessibilityEnabled.collectAsStateWithLifecycle()
    val writeSettingsGranted by viewModel.writeSettingsGranted.collectAsStateWithLifecycle()
    val nextAlarm by viewModel.nextAlarm.collectAsStateWithLifecycle()
    val upcomingAlarms by viewModel.upcomingAlarms.collectAsStateWithLifecycle()
    val selectedDay by viewModel.selectedScheduleDay.collectAsStateWithLifecycle()
    val selectedDayBlocks by viewModel.selectedDayBlocks.collectAsStateWithLifecycle()
    val allLotteries by viewModel.allLotteries.collectAsStateWithLifecycle()
    val whatsAppContacts by viewModel.whatsAppContacts.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val authorizedUsers by viewModel.authorizedUsers.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val webhookTestState by viewModel.webhookTestState.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var openCatalogTabOnSchedule by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    // Role-based visible destinations:
    // OPERADOR -> Monitor only (no bottom bar)
    // SUPERVISOR & SUPERUSER -> Monitor, Horarios, Auditoría, Configuración
    val visibleDestinations = remember(role) {
        when (role) {
            AppUserRole.OPERADOR -> emptyList()
            AppUserRole.SUPERVISOR, AppUserRole.SUPERUSER -> PrimaryDestinations
        }
    }

    val showNavigationChrome = currentRoute != ROUTE_PERMISSIONS && visibleDestinations.isNotEmpty()

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg),
        containerColor = palette.bg,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (showNavigationChrome) {
                NavigationBar(containerColor = palette.card) {
                    visibleDestinations.forEach { dest ->
                        val selected = currentRoute == dest.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateTopLevel(dest.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = stringResource(dest.labelRes)
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(dest.labelRes),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = palette.crimson,
                                selectedTextColor = palette.textPrimary,
                                indicatorColor = palette.crimsonContainer,
                                unselectedIconColor = palette.textSecondary,
                                unselectedTextColor = palette.textSecondary
                            ),
                            modifier = Modifier.testTag(dest.testTag)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = ROUTE_DASHBOARD
            ) {
                composable(ROUTE_DASHBOARD) {
                    DashboardScreen(
                        nowMillis = nowMillis,
                        config = config,
                        permissionsStatus = permissionsStatus,
                        nextAlarm = nextAlarm,
                        upcomingAlarms = upcomingAlarms,
                        userRecord = userRecord,
                        isOnline = isOnline,
                        canToggleEngine = role.canEditSettings,
                        showSignOutAction = role == AppUserRole.OPERADOR,
                        onToggleEngine = viewModel::toggleEngine,
                        onOpenPermissions = { navController.navigate(ROUTE_PERMISSIONS) },
                        onSignOut = onSignOut
                    )
                }

                composable(ROUTE_SCHEDULE) {
                    if (!role.canViewSchedule) {
                        LaunchedEffect(Unit) { navigateTopLevel(ROUTE_DASHBOARD) }
                    } else {
                        ScheduleScreen(
                            selectedDay = selectedDay,
                            dayBlocks = selectedDayBlocks,
                            allLotteries = allLotteries,
                            canManageLotteries = role.canManageLotteries,
                            isOnline = isOnline,
                            openCatalogInitially = openCatalogTabOnSchedule,
                            onConsumeOpenCatalog = { openCatalogTabOnSchedule = false },
                            onSelectDay = viewModel::selectScheduleDay,
                            onToggleLotteryEnabled = viewModel::toggleLotteryEnabled,
                            onLoadLotteryDraft = { lotteryId, onLoaded ->
                                scope.launch {
                                    val draft = viewModel.getLotteryDraftForEdit(lotteryId)
                                        ?: LotteryCrudDraft(id = lotteryId)
                                    onLoaded(draft)
                                }
                            },
                            onSaveLotteryCrud = viewModel::saveLotteryCrud,
                            onDeleteLotteryCrud = viewModel::deleteLotteryCrud
                        )
                    }
                }

                composable(ROUTE_AUDIT) {
                    if (!role.canViewAudit) {
                        LaunchedEffect(Unit) { navigateTopLevel(ROUTE_DASHBOARD) }
                    } else {
                        AuditScreen(
                            auditLogs = auditLogs,
                            onRetryWebhook = viewModel::retryAuditWebhook,
                            onExportFeedback = viewModel::showStatusMessage
                        )
                    }
                }

                composable(ROUTE_SETTINGS) {
                    if (!role.canEditSettings) {
                        LaunchedEffect(Unit) { navigateTopLevel(ROUTE_DASHBOARD) }
                    } else {
                        SettingsScreen(
                            nowMillis = nowMillis,
                            config = config,
                            contacts = whatsAppContacts,
                            permissionsStatus = permissionsStatus,
                            accessibilityEnabled = accessibilityEnabled,
                            webhookTestState = webhookTestState,
                            userRecord = userRecord,
                            authorizedUsers = authorizedUsers,
                            totalLotteriesCount = allLotteries.size,
                            isOnline = isOnline,
                            onSelectThemeMode = viewModel::setThemeMode,
                            onSaveContact = viewModel::saveWhatsAppContact,
                            onToggleContactActive = viewModel::toggleWhatsAppContactActive,
                            onDeleteContact = viewModel::deleteWhatsAppContact,
                            onSaveConfig = viewModel::saveOperatorConfig,
                            onTestLocalApi = viewModel::testLocalApiConnection,
                            onTestAccessibility = viewModel::testAccessibilityAutoSend,
                            onTestDirectWhatsApp = viewModel::sendDirectWhatsAppTest,
                            onSimulateAlert = viewModel::simulateCriticalAlert,
                            onReprogramAlarms = viewModel::reprogramAlarms,
                            onOpenPermissions = { navController.navigate(ROUTE_PERMISSIONS) },
                            onResetWebhookTest = viewModel::resetWebhookTestState,
                            onSaveAuthorizedUser = viewModel::saveAuthorizedUser,
                            onToggleAuthorizedUserActive = viewModel::toggleAuthorizedUserActive,
                            onDeleteAuthorizedUser = viewModel::deleteAuthorizedUser,
                            onOpenLotteryCatalogCrud = {
                                openCatalogTabOnSchedule = true
                                navigateTopLevel(ROUTE_SCHEDULE)
                            },
                            onSignOut = onSignOut
                        )
                    }
                }

                composable(ROUTE_PERMISSIONS) {
                    PermissionWizardScreen(
                        status = permissionsStatus,
                        accessibilityEnabled = accessibilityEnabled,
                        writeSettingsGranted = writeSettingsGranted,
                        isInitialOnboarding = false,
                        autoStartSequence = false,
                        onRefreshPermissions = viewModel::refreshPermissions,
                        onComplete = { navController.popBackStack() },
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
