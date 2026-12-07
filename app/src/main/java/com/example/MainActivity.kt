package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.data.demo.DemoGoalsDataSource
import com.example.data.firestore.GoalsRepository
import com.example.notifications.GoalReminderScheduler
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOut
import com.example.ui.components.CircuitBoardBackground
import com.example.ui.components.CopilotSheet
import com.example.ui.components.SettingsDialog
import com.example.ui.components.SignalTone
import com.example.ui.components.StatusReadoutPill
import com.example.ui.screens.AdvisorScreen
import com.example.ui.screens.GoalsScreen
import com.example.ui.screens.HouseholdScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.PlanningScreen
import com.example.ui.screens.PortalScreen
import com.example.ui.state.AppDestination
import com.example.ui.state.FiduciaryViewModel
import com.example.ui.state.FinancialGoalsViewModel
import com.example.ui.theme.FiduciaryTheme
import com.example.ui.theme.LocalAuctumTokens
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before any UI, ViewModel, or Firebase call.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val authUser by remember { Firebase.auth.authStateFlow() }
                .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
            var isDemoMode by remember { mutableStateOf(false) }

            val signedInUser = authUser
            LaunchedEffect(signedInUser) {
                if (signedInUser != null) {
                    isDemoMode = false
                }
            }

            if (signedInUser != null) {
                key(signedInUser.uid) {
                    val uid = signedInUser.uid
                    val appContext = applicationContext
                    val context = LocalContext.current
                    val scope = rememberCoroutineScope()
                    val credentialManager = remember(context) { CredentialManager.create(context) }

                    val viewModel: FiduciaryViewModel = viewModel(key = uid)
                    val goalsViewModel: FinancialGoalsViewModel = viewModel(
                        key = uid,
                        factory = viewModelFactory {
                            initializer {
                                val db = FirebaseFirestore.getInstance(
                                    appContext.getString(R.string.firestore_database_id)
                                )
                                FinancialGoalsViewModel(
                                    repository = GoalsRepository(db = db),
                                    currentUserId = uid,
                                    onScheduleReminderCheck = {
                                        GoalReminderScheduler.schedulePeriodicReminders(appContext)
                                        GoalReminderScheduler.triggerImmediateCheck(
                                            context = appContext,
                                            forceNotify = false,
                                            isDemo = false
                                        )
                                    },
                                    isDemoMode = false
                                )
                            }
                        }
                    )

                    LaunchedEffect(uid) {
                        GoalReminderScheduler.schedulePeriodicReminders(appContext)
                    }

                    val polarity by viewModel.polarity.collectAsStateWithLifecycle()
                    val currency by viewModel.currency.collectAsStateWithLifecycle()
                    FiduciaryTheme(polarity = polarity, currency = currency) {
                        FiduciaryAppShell(
                            viewModel = viewModel,
                            goalsViewModel = goalsViewModel,
                            isDemoMode = false,
                            onSignOut = {
                                signOut(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            }
                        )
                    }
                }
            } else if (isDemoMode) {
                key(DemoGoalsDataSource.DEMO_USER_ID) {
                    val appContext = applicationContext
                    val viewModel: FiduciaryViewModel = viewModel(key = DemoGoalsDataSource.DEMO_USER_ID)
                    val goalsViewModel: FinancialGoalsViewModel = viewModel(
                        key = DemoGoalsDataSource.DEMO_USER_ID,
                        factory = viewModelFactory {
                            initializer {
                                FinancialGoalsViewModel(
                                    repository = DemoGoalsDataSource,
                                    currentUserId = DemoGoalsDataSource.DEMO_USER_ID,
                                    onScheduleReminderCheck = {
                                        GoalReminderScheduler.triggerImmediateCheck(
                                            context = appContext,
                                            forceNotify = false,
                                            isDemo = true
                                        )
                                    },
                                    isDemoMode = true
                                )
                            }
                        }
                    )

                    val polarity by viewModel.polarity.collectAsStateWithLifecycle()
                    val currency by viewModel.currency.collectAsStateWithLifecycle()
                    FiduciaryTheme(polarity = polarity, currency = currency) {
                        FiduciaryAppShell(
                            viewModel = viewModel,
                            goalsViewModel = goalsViewModel,
                            isDemoMode = true,
                            onSignOut = {
                                DemoGoalsDataSource.reset()
                                isDemoMode = false
                            }
                        )
                    }
                }
            } else {
                FiduciaryTheme {
                    AuthScreen(
                        onAuthSuccess = { isDemoMode = false },
                        onDemoSignIn = {
                            DemoGoalsDataSource.reset()
                            isDemoMode = true
                        }
                    )
                }
            }
        }
    }
}

private data class NavTabSpec(
    val destination: AppDestination,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val navTabs = listOf(
    NavTabSpec(AppDestination.GOALS, Icons.Filled.Flag, Icons.Outlined.Flag),
    NavTabSpec(AppDestination.PORTAL, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    NavTabSpec(AppDestination.HOUSEHOLD, Icons.Filled.AccountBalance, Icons.Outlined.AccountBalance),
    NavTabSpec(AppDestination.INSIGHTS, Icons.Filled.Apartment, Icons.Outlined.Apartment),
    NavTabSpec(AppDestination.PLANNING, Icons.Filled.Calculate, Icons.Outlined.Calculate),
    NavTabSpec(AppDestination.ADVISOR, Icons.Filled.Shield, Icons.Outlined.Shield)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FiduciaryAppShell(
    viewModel: FiduciaryViewModel,
    goalsViewModel: FinancialGoalsViewModel,
    isDemoMode: Boolean = false,
    onSignOut: () -> Unit
) {
    val tokens = LocalAuctumTokens.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppDestination.GOALS.route
    val currentDest = AppDestination.entries.firstOrNull { it.route == currentRoute } ?: AppDestination.GOALS
    val agentSheetOpen by viewModel.agentSheetOpen.collectAsStateWithLifecycle()
    val pendingNav by viewModel.pendingNavigation.collectAsStateWithLifecycle()
    val polarity by viewModel.polarity.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    var settingsOpen by remember { mutableStateOf(false) }

    fun navigateTo(dest: AppDestination) {
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(currentDest) {
        viewModel.setCurrentDestination(currentDest)
    }

    LaunchedEffect(pendingNav) {
        val target = pendingNav
        if (target != null) {
            navigateTo(target)
            viewModel.consumePendingNavigation()
        }
    }

    CircuitBoardBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 680.dp

            Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = "AUCTUM · ${currentDest.label}",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        actions = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(end = 6.dp)
                            ) {
                                if (isDemoMode) {
                                    StatusReadoutPill(
                                        label = "Demo",
                                        tone = SignalTone.WARN
                                    )
                                } else if (useRail) {
                                    StatusReadoutPill(
                                        label = "Illustrative",
                                        tone = SignalTone.ILLUSTRATIVE
                                    )
                                }
                                Surface(
                                    onClick = { viewModel.setAgentSheetOpen(true) },
                                    shape = RoundedCornerShape(999.dp),
                                    color = tokens.accent.copy(alpha = 0.16f),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        tokens.accent.copy(alpha = 0.55f)
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("open_copilot_button")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AutoAwesome,
                                            contentDescription = "Open Fiduciary Copilot",
                                            tint = tokens.accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Copilot",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = tokens.accent
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { settingsOpen = true },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("open_settings_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Settings,
                                        contentDescription = "Settings and currency preferences",
                                        tint = tokens.ink2
                                    )
                                }
                                IconButton(
                                    onClick = onSignOut,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("sign_out_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = if (isDemoMode) {
                                            "Exit demo account"
                                        } else {
                                            "Sign out of Google account"
                                        },
                                        tint = tokens.muted
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = tokens.paper2.copy(alpha = 0.92f)
                        )
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = tokens.paper2,
                            contentColor = tokens.ink
                        ) {
                            navTabs.forEach { spec ->
                                val selected = currentRoute == spec.destination.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(spec.destination) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) spec.selectedIcon else spec.unselectedIcon,
                                            contentDescription = spec.destination.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = spec.destination.label,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.sp,
                                                letterSpacing = 0.sp
                                            )
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_${spec.destination.route}"),
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = tokens.accent,
                                        selectedTextColor = tokens.accent,
                                        indicatorColor = tokens.accent.copy(alpha = 0.16f),
                                        unselectedIconColor = tokens.muted,
                                        unselectedTextColor = tokens.muted
                                    )
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(containerColor = tokens.paper2) {
                            navTabs.forEach { spec ->
                                val selected = currentRoute == spec.destination.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTo(spec.destination) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) spec.selectedIcon else spec.unselectedIcon,
                                            contentDescription = spec.destination.label
                                        )
                                    },
                                    label = { Text(spec.destination.label) },
                                    modifier = Modifier.testTag("rail_${spec.destination.route}")
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = AppDestination.GOALS.route,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(AppDestination.GOALS.route) {
                            GoalsScreen(
                                viewModel = goalsViewModel,
                                onOpenSettings = { settingsOpen = true }
                            )
                        }
                        composable(AppDestination.PORTAL.route) {
                            PortalScreen(viewModel = viewModel, onNavigate = ::navigateTo)
                        }
                        composable(AppDestination.HOUSEHOLD.route) {
                            val liveGoals by goalsViewModel.goals.collectAsStateWithLifecycle()
                            HouseholdScreen(
                                viewModel = viewModel,
                                goals = liveGoals,
                                onNavigate = ::navigateTo
                            )
                        }
                        composable(AppDestination.INSIGHTS.route) {
                            InsightsScreen(viewModel = viewModel)
                        }
                        composable(AppDestination.PLANNING.route) {
                            PlanningScreen(viewModel = viewModel)
                        }
                        composable(AppDestination.ADVISOR.route) {
                            AdvisorScreen(viewModel = viewModel)
                        }
                    }
                }
            }

            if (agentSheetOpen) {
                CopilotSheet(
                    viewModel = viewModel,
                    onDismiss = { viewModel.setAgentSheetOpen(false) }
                )
            }

            if (settingsOpen) {
                SettingsDialog(
                    currentCurrency = currency,
                    currentPolarity = polarity,
                    onSelectCurrency = viewModel::setCurrency,
                    onSelectPolarity = viewModel::setPolarity,
                    onDismiss = { settingsOpen = false }
                )
            }
        }
    }
}
