package com.example.ui.navigation

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.EmpyrRepository
import com.example.data.UiState
import com.example.ui.components.EmpyrLoadingScreen
import com.example.ui.components.GoldHairlineDivider
import com.example.ui.screens.AdminConsoleScreen
import com.example.ui.screens.AnnouncementsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DirectoryScreen
import com.example.ui.screens.EventsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RecognitionScreen
import com.example.ui.screens.ResourcesScreen
import com.example.ui.screens.StarshipDetailScreen
import com.example.ui.screens.StarshipsScreen
import com.example.ui.screens.UpdatesHubScreen
import com.example.ui.theme.EmpyrCard
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.EmpyrGoldContainer
import com.example.ui.theme.EmpyrGraySecondary
import com.example.ui.theme.EmpyrObsidian
import com.example.ui.theme.EmpyrWhite
import com.example.ui.viewmodel.EmpyrViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

object EmpyrRoutes {
    const val DASHBOARD = "dashboard"
    const val DIRECTORY = "directory"
    const val STARSHIPS = "starships"
    const val STARSHIP_DETAIL = "starship_detail/{starshipId}"
    const val ANNOUNCEMENTS = "announcements"
    const val EVENTS = "events"
    const val UPDATES = "updates"
    const val RECOGNITION = "recognition"
    const val RESOURCES = "resources"
    const val PROFILE = "profile"
    const val ADMIN = "admin?tab={tab}"

    fun starshipDetail(id: String) = "starship_detail/$id"
    fun admin(tab: String = "OVERVIEW") = "admin?tab=$tab"
}

private data class BottomNavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val primaryDestinations = listOf(
    BottomNavDestination(EmpyrRoutes.DASHBOARD, "HOME", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_home"),
    BottomNavDestination(EmpyrRoutes.DIRECTORY, "MEMBERS", Icons.Filled.Groups, Icons.Outlined.Groups, "nav_directory"),
    BottomNavDestination(EmpyrRoutes.STARSHIPS, "STARSHIPS", Icons.Filled.RocketLaunch, Icons.Outlined.RocketLaunch, "nav_starships"),
    BottomNavDestination(EmpyrRoutes.UPDATES, "UPDATES", Icons.Filled.Campaign, Icons.Outlined.Campaign, "nav_updates"),
    BottomNavDestination(EmpyrRoutes.PROFILE, "PROFILE", Icons.Filled.Badge, Icons.Outlined.Badge, "nav_profile")
)

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    Crossfade(targetState = currentUser, label = "auth_gate") { user ->
        if (user == null) {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        } else {
            val uid = user.uid
            key(uid) {
                AuthenticatedEmpyrShell(
                    currentUserId = uid,
                    userEmail = user.email,
                    userEmailVerified = user.isEmailVerified,
                    displayName = user.displayName,
                    onSignedOut = { currentUser = Firebase.auth.currentUser }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedEmpyrShell(
    currentUserId: String,
    userEmail: String?,
    userEmailVerified: Boolean,
    displayName: String?,
    onSignedOut: () -> Unit
) {
    val viewModel: EmpyrViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                EmpyrViewModel(
                    repository = EmpyrRepository(db),
                    currentUserId = currentUserId,
                    userEmail = userEmail,
                    userEmailVerified = userEmailVerified,
                    initialDisplayName = displayName
                )
            }
        }
    )

    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val starshipsState by viewModel.starships.collectAsStateWithLifecycle()
    val directoryState by viewModel.directoryMembers.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcements.collectAsStateWithLifecycle()
    val eventsState by viewModel.events.collectAsStateWithLifecycle()
    val userRegsState by viewModel.userRegistrations.collectAsStateWithLifecycle()
    val recognitionsState by viewModel.recognitions.collectAsStateWithLifecycle()
    val resourcesState by viewModel.resources.collectAsStateWithLifecycle()
    val allUsersState by viewModel.allUsersForAdmin.collectAsStateWithLifecycle()
    val allRegsState by viewModel.allRegistrationsForAdmin.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.auditLogs.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val snackbarHostState = remember { SnackbarHostState() }
    val shellScope = rememberCoroutineScope()
    LaunchedEffect(viewModel) {
        viewModel.statusMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navigatePrimary: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(EmpyrRoutes.DASHBOARD) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    if (profileState is UiState.Loading) {
        EmpyrLoadingScreen("Preparing your EMPYR CONNECT workspace...")
        return
    }

    val showChromeBar = primaryDestinations.any { it.route == currentRoute }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(EmpyrObsidian)
    ) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            containerColor = EmpyrObsidian,
            contentWindowInsets = WindowInsets.statusBars,
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = EmpyrCard,
                        contentColor = EmpyrGoldBright,
                        actionColor = EmpyrGold
                    )
                }
            },
            bottomBar = {
                if (showChromeBar && !useRail) {
                    androidx.compose.foundation.layout.Column {
                        GoldHairlineDivider(strong = true)
                        NavigationBar(
                            containerColor = EmpyrCard,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                        primaryDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigatePrimary(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = EmpyrGoldBright,
                                    selectedTextColor = EmpyrGoldBright,
                                    indicatorColor = EmpyrGoldContainer,
                                    unselectedIconColor = EmpyrGraySecondary,
                                    unselectedTextColor = EmpyrGraySecondary
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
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
                if (showChromeBar && useRail) {
                    NavigationRail(
                        containerColor = EmpyrCard,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        primaryDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigatePrimary(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = EmpyrGoldBright,
                                    selectedTextColor = EmpyrGoldBright,
                                    indicatorColor = EmpyrGoldContainer,
                                    unselectedIconColor = EmpyrGraySecondary,
                                    unselectedTextColor = EmpyrGraySecondary
                                )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(if (!showChromeBar) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = EmpyrRoutes.DASHBOARD
                    ) {
                        composable(EmpyrRoutes.DASHBOARD) {
                            DashboardScreen(
                                profileState = profileState,
                                isAdmin = isAdmin,
                                starshipsState = starshipsState,
                                directoryState = directoryState,
                                announcementsState = announcementsState,
                                eventsState = eventsState,
                                recognitionsState = recognitionsState,
                                onOpenDirectory = { navigatePrimary(EmpyrRoutes.DIRECTORY) },
                                onOpenStarships = { navigatePrimary(EmpyrRoutes.STARSHIPS) },
                                onOpenAnnouncements = { navController.navigate(EmpyrRoutes.ANNOUNCEMENTS) },
                                onOpenEvents = { navigatePrimary(EmpyrRoutes.EVENTS) },
                                onOpenRecognitions = { navController.navigate(EmpyrRoutes.RECOGNITION) },
                                onOpenResources = { navController.navigate(EmpyrRoutes.RESOURCES) },
                                onOpenProfile = { navigatePrimary(EmpyrRoutes.PROFILE) },
                                onOpenAdmin = { navController.navigate(EmpyrRoutes.admin("OVERVIEW")) }
                            )
                        }

                        composable(EmpyrRoutes.DIRECTORY) {
                            DirectoryScreen(
                                directoryState = directoryState,
                                starshipsState = starshipsState
                            )
                        }

                        composable(EmpyrRoutes.STARSHIPS) {
                            StarshipsScreen(
                                starshipsState = starshipsState,
                                directoryState = directoryState,
                                onSelectStarship = { shipId ->
                                    navController.navigate(EmpyrRoutes.starshipDetail(shipId))
                                }
                            )
                        }

                        composable(
                            route = EmpyrRoutes.STARSHIP_DETAIL,
                            arguments = listOf(navArgument("starshipId") { type = NavType.StringType })
                        ) { entry ->
                            val shipId = entry.arguments?.getString("starshipId").orEmpty()
                            val ship = (starshipsState as? UiState.Success)?.data?.firstOrNull { it.id == shipId }
                            val members = (directoryState as? UiState.Success)?.data.orEmpty()
                            StarshipDetailScreen(
                                starship = ship,
                                members = members,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(EmpyrRoutes.ANNOUNCEMENTS) {
                            AnnouncementsScreen(
                                announcementsState = announcementsState,
                                isAdmin = isAdmin,
                                onDeleteAnnouncement = viewModel::adminDeleteAnnouncement,
                                onOpenAdminPublish = { navController.navigate(EmpyrRoutes.admin("BROADCASTS")) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(EmpyrRoutes.UPDATES) {
                            UpdatesHubScreen(
                                announcementsState = announcementsState,
                                eventsState = eventsState,
                                registrationsState = userRegsState,
                                isAdmin = isAdmin,
                                onDeleteAnnouncement = viewModel::adminDeleteAnnouncement,
                                onOpenAdminPublish = { navController.navigate(EmpyrRoutes.admin("BROADCASTS")) },
                                onRsvp = viewModel::rsvpToEvent,
                                onCheckIn = viewModel::checkInToEvent,
                                onCancelRsvp = viewModel::cancelRsvp
                            )
                        }

                        composable(EmpyrRoutes.EVENTS) {
                            EventsScreen(
                                eventsState = eventsState,
                                registrationsState = userRegsState,
                                onRsvp = viewModel::rsvpToEvent,
                                onCheckIn = viewModel::checkInToEvent,
                                onCancelRsvp = viewModel::cancelRsvp
                            )
                        }

                        composable(EmpyrRoutes.RECOGNITION) {
                            RecognitionScreen(
                                recognitionsState = recognitionsState,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(EmpyrRoutes.RESOURCES) {
                            ResourcesScreen(
                                resourcesState = resourcesState,
                                onBack = { navController.popBackStack() },
                                onMessage = { msg ->
                                    shellScope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }

                        composable(EmpyrRoutes.PROFILE) {
                            ProfileScreen(
                                profileState = profileState,
                                isAdmin = isAdmin,
                                registrationsState = userRegsState,
                                onUpdateProfile = viewModel::updateOwnProfile,
                                onOpenAdmin = { navController.navigate(EmpyrRoutes.admin("OVERVIEW")) },
                                onSignedOut = onSignedOut
                            )
                        }

                        composable(
                            route = EmpyrRoutes.ADMIN,
                            arguments = listOf(navArgument("tab") {
                                type = NavType.StringType
                                defaultValue = "OVERVIEW"
                            })
                        ) { entry ->
                            val tab = entry.arguments?.getString("tab") ?: "OVERVIEW"
                            AdminConsoleScreen(
                                isAdmin = isAdmin,
                                isBusy = isBusy,
                                usersState = allUsersState,
                                starshipsState = starshipsState,
                                announcementsState = announcementsState,
                                eventsState = eventsState,
                                registrationsState = allRegsState,
                                auditLogsState = auditLogsState,
                                initialTab = tab,
                                onSeedSampleData = viewModel::seedSampleDataNow,
                                onUpdateMember = viewModel::adminUpdateMember,
                                onSaveStarship = viewModel::adminSaveStarship,
                                onPublishAnnouncement = viewModel::adminPublishAnnouncement,
                                onDeleteAnnouncement = viewModel::adminDeleteAnnouncement,
                                onCreateEvent = viewModel::adminCreateEvent,
                                onUpdateEventStatus = viewModel::adminUpdateEventStatus,
                                onCheckInRegistration = viewModel::checkInToEvent,
                                onCreateRecognition = viewModel::adminCreateRecognition,
                                onCreateResource = viewModel::adminCreateResource,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
