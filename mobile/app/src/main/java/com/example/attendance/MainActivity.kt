package com.example.attendance

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.attendance.ui.screens.AttendanceScreen
import com.example.attendance.ui.screens.CentersScreen
import com.example.attendance.ui.screens.DashboardScreen
import com.example.attendance.ui.screens.LoginScreen
import com.example.attendance.ui.screens.PeopleScreen
import com.example.attendance.ui.screens.TakeAttendanceScreen
import com.example.attendance.ui.theme.AttendanceAppTheme
import com.example.attendance.ui.viewmodel.AppViewModelFactory
import com.example.attendance.ui.viewmodel.AttendanceViewModel
import com.example.attendance.ui.viewmodel.CentersViewModel
import com.example.attendance.ui.viewmodel.DashboardViewModel
import com.example.attendance.ui.viewmodel.LoginViewModel
import com.example.attendance.ui.viewmodel.PeopleViewModel
import com.example.attendance.ui.viewmodel.SyncViewModel
import com.example.attendance.ui.viewmodel.TakeAttendanceViewModel
import com.example.attendance.util.lastSyncLabel
import kotlinx.coroutines.launch

// Navigation destinations.
private object Routes {
    const val DASHBOARD = "dashboard"
    const val CENTERS = "centers"
    const val ATTENDANCE = "attendance"
    const val PEOPLE = "people/{centerId}"
    const val LOGIN = "login"
    const val TAKE_ATTENDANCE = "take-attendance"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AttendanceAppTheme {
                MainApp()
            }
        }
    }
}

// TopAppBar is still marked experimental in this Material 3 version.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainApp() {
    val app = LocalContext.current.applicationContext as AttendanceApp
    val db = app.container.database
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()

    // Sync state (also triggers the one automatic sync at startup).
    val syncViewModel: SyncViewModel =
        viewModel(factory = AppViewModelFactory(app.container))
    val isSyncing by syncViewModel.isSyncing.collectAsState()
    val lastSyncTime by syncViewModel.lastSyncTime.collectAsState()

    // Admin session: null = viewer mode (no login).
    val session by app.container.sessionManager.session.collectAsState(initial = null)
    // Admin controls (add/edit/delete) only show for admins.
    val isAdmin by app.container.sessionManager.isAdmin.collectAsState(initial = false)

    // Snackbar for "Synced" / "Offline" messages.
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        syncViewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val onPeopleScreen = currentRoute?.startsWith("people/") == true
    val onLoginScreen = currentRoute == Routes.LOGIN
    val onTakeAttendanceScreen = currentRoute == Routes.TAKE_ATTENDANCE

    // Used to show the center name as the title on the people screen.
    val centers by db.centerDao().observeAll().collectAsState(initial = emptyList())
    val centerId = backStackEntry?.arguments?.getString("centerId")
    val centerName = centers.find { it.id == centerId }?.name ?: ""

    // Standard bottom-bar tab behaviour: one entry per tab, state is kept.
    fun openTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.startDestinationId) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            when {
                                onPeopleScreen -> centerName
                                onLoginScreen -> "Admin login"
                                onTakeAttendanceScreen -> "Take attendance"
                                else -> "Attendance Tracker"
                            }
                        )
                        Text(
                            text = lastSyncLabel(lastSyncTime),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                },
                navigationIcon = {
                    if (onPeopleScreen || onLoginScreen || onTakeAttendanceScreen) {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    }
                },
                actions = {
                    // On the login screen the top bar stays out of the way.
                    if (!onLoginScreen) {
                        if (isSyncing) {
                            // Small spinner while a sync is running.
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp).padding(2.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            IconButton(onClick = { syncViewModel.sync() }) {
                                Icon(
                                    imageVector = Icons.Filled.Sync,
                                    contentDescription = "Sync"
                                )
                            }

                        }
                        // Plain local val so the null check below smart-casts.
                        val currentSession = session
                        if (currentSession != null) {
                            // Shows who is logged in (display only).
                            AssistChip(
                                onClick = {},
                                label = { Text("Admin: ${currentSession.username}") }
                            )
                            IconButton(onClick = {
                                // logout() is a suspend fun, so run it in the background.
                                scope.launch { app.container.sessionManager.logout() }
                            }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                    contentDescription = "Log out"
                                )
                            }
                        } else {
                            IconButton(onClick = { navController.navigate(Routes.LOGIN) }) {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = "Admin login"
                                )
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (!onPeopleScreen) {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute == Routes.DASHBOARD,
                        onClick = { openTab(Routes.DASHBOARD) },
                        icon = { Icon(Icons.Filled.Dashboard, contentDescription = null) },
                        label = { Text("Dashboard") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.CENTERS,
                        onClick = { openTab(Routes.CENTERS) },
                        icon = { Icon(Icons.Filled.Business, contentDescription = null) },
                        label = { Text("Centers") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.ATTENDANCE,
                        onClick = { openTab(Routes.ATTENDANCE) },
                        icon = { Icon(Icons.AutoMirrored.Filled.FactCheck, contentDescription = null) },
                        label = { Text("Attendance") }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.DASHBOARD,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Routes.DASHBOARD) {
                val viewModel: DashboardViewModel =
                    viewModel(factory = AppViewModelFactory(app.container))
                DashboardScreen(viewModel = viewModel)
            }
            composable(Routes.CENTERS) {
                val viewModel: CentersViewModel =
                    viewModel(factory = AppViewModelFactory(app.container))
                CentersScreen(
                    viewModel = viewModel,
                    onCenterClick = { id -> navController.navigate("people/$id") },
                    isAdmin = isAdmin,
                    snackbarHostState = snackbarHostState
                )
            }
            composable(Routes.ATTENDANCE) {
                val viewModel: AttendanceViewModel =
                    viewModel(factory = AppViewModelFactory(app.container))
                AttendanceScreen(
                    viewModel = viewModel,
                    isAdmin = isAdmin,
                    onTakeAttendance = { navController.navigate(Routes.TAKE_ATTENDANCE) }
                )
            }
            composable(
                route = Routes.PEOPLE,
                arguments = listOf(navArgument("centerId") { type = NavType.StringType })
            ) { entry ->
                val id = entry.arguments?.getString("centerId").orEmpty()
                val viewModel: PeopleViewModel =
                    viewModel(factory = AppViewModelFactory(app.container, id))
                PeopleScreen(
                    viewModel = viewModel,
                    isAdmin = isAdmin,
                    snackbarHostState = snackbarHostState
                )
            }
            composable(Routes.LOGIN) {
                val viewModel: LoginViewModel =
                    viewModel(factory = AppViewModelFactory(app.container))
                LoginScreen(
                    viewModel = viewModel,
                    onLoginSuccess = { navController.popBackStack() }
                )
            }
            composable(Routes.TAKE_ATTENDANCE) {
                val viewModel: TakeAttendanceViewModel =
                    viewModel(factory = AppViewModelFactory(app.container))
                TakeAttendanceScreen(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState,
                    onSaved = { navController.popBackStack() }
                )
            }
        }
    }
}
