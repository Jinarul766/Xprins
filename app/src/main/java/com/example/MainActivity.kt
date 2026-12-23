package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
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
import com.example.cinevault.data.remote.attemptAutoSignIn
import com.example.cinevault.data.repository.CineVaultRepository
import com.example.cinevault.ui.AppLanguagePrefs
import com.example.cinevault.ui.AppStrings
import com.example.cinevault.ui.CineVaultViewModel
import com.example.cinevault.ui.LanguagePickerDialog
import com.example.cinevault.ui.LocalAppLanguage
import com.example.cinevault.ui.LocalAppStrings
import com.example.cinevault.ui.screens.AdminPanelScreen
import com.example.cinevault.ui.screens.HomeScreen
import com.example.cinevault.ui.screens.LibraryScreen
import com.example.cinevault.ui.screens.MovieDetailsScreen
import com.example.cinevault.ui.screens.SearchScreen
import com.example.cinevault.ui.screens.VideoPlayerScreen
import com.example.ui.theme.CinemaCrimson
import com.example.ui.theme.CineVaultTheme
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.VoidObsidian

private object CineVaultRoutes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val LIBRARY = "library"
    const val ADMIN = "admin"
    const val DETAILS = "details/{movieId}"
    const val PLAYER = "player/{movieId}?trailer={trailer}&episode={episode}"

    fun details(movieId: String) = "details/$movieId"
    fun player(movieId: String, trailer: Boolean = false, episode: Int = 1) =
        "player/$movieId?trailer=$trailer&episode=$episode"
}

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            CineVaultTheme {
                CineVaultApp()
            }
        }
    }
}

@Composable
fun CineVaultApp() {
    val viewModel: CineVaultViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                CineVaultViewModel(CineVaultRepository(app))
            }
        }
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var appLanguage by remember { mutableStateOf(AppLanguagePrefs.load(context)) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    val strings = remember(appLanguage) { AppStrings.forLanguage(appLanguage) }

    // Non-blocking silent sign-in attempt on startup (no forced registration!)
    LaunchedEffect(Unit) {
        val credentialManager = CredentialManager.create(context)
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { viewModel.onAuthStateChanged() },
            onUnauthenticated = { /* Browse immediately without login */ },
            scope = scope
        )
    }

    LaunchedEffect(state.statusMessage, state.errorMessage) {
        state.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
        state.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    val navTabs = remember {
        listOf(
            NavTab(CineVaultRoutes.HOME, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
            NavTab(CineVaultRoutes.SEARCH, R.string.nav_search, Icons.Filled.Search, Icons.Outlined.Search, "nav_search"),
            NavTab(CineVaultRoutes.LIBRARY, R.string.nav_library, Icons.Filled.Bookmarks, Icons.Outlined.Bookmarks, "nav_library"),
            NavTab(CineVaultRoutes.ADMIN, R.string.nav_admin, Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, "nav_admin")
        )
    }
    val tabLabel: (NavTab) -> String = { tab ->
        when (tab.route) {
            CineVaultRoutes.HOME -> strings.navHome
            CineVaultRoutes.SEARCH -> strings.navSearch
            CineVaultRoutes.LIBRARY -> strings.navLibrary
            CineVaultRoutes.ADMIN -> strings.navAdmin
            else -> ""
        }
    }
    val showTopLevelChrome = currentRoute in setOf(
        CineVaultRoutes.HOME,
        CineVaultRoutes.SEARCH,
        CineVaultRoutes.LIBRARY
    )

    val navigateToTab: (String) -> Unit = { target ->
        if (target == CineVaultRoutes.ADMIN) {
            navController.navigate(CineVaultRoutes.ADMIN) { launchSingleTop = true }
        } else {
            navController.navigate(target) {
                popUpTo(CineVaultRoutes.HOME) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    CompositionLocalProvider(
        LocalAppLanguage provides appLanguage,
        LocalAppStrings provides strings
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(VoidObsidian)
        ) {
            val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = VoidObsidian,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = ElevatedSlate,
                        contentColor = Color.White,
                        actionColor = CinemaCrimson
                    )
                }
            },
            bottomBar = {
                if (showTopLevelChrome && !useRail) {
                    NavigationBar(
                        containerColor = MidnightSurface.copy(alpha = 0.96f),
                        contentColor = Color.White,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        navTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tabLabel(tab).ifBlank { stringResource(tab.labelRes) }
                                    )
                                },
                                label = {
                                    Text(
                                        text = tabLabel(tab).ifBlank { stringResource(tab.labelRes) },
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CinemaCrimson,
                                    selectedTextColor = CinemaCrimson,
                                    indicatorColor = CinemaCrimson.copy(alpha = 0.16f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = if (showTopLevelChrome && !useRail) innerPadding.calculateBottomPadding() else 0.dp)
            ) {
                if (showTopLevelChrome && useRail) {
                    NavigationRail(
                        containerColor = MidnightSurface,
                        contentColor = Color.White
                    ) {
                        navTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tabLabel(tab).ifBlank { stringResource(tab.labelRes) }
                                    )
                                },
                                label = { Text(tabLabel(tab).ifBlank { stringResource(tab.labelRes) }) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = CinemaCrimson,
                                    selectedTextColor = CinemaCrimson,
                                    indicatorColor = CinemaCrimson.copy(alpha = 0.16f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("rail_${tab.testTag}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = CineVaultRoutes.HOME,
                        enterTransition = { fadeIn(tween(220)) },
                        exitTransition = { fadeOut(tween(180)) }
                    ) {
                        composable(CineVaultRoutes.HOME) {
                            HomeScreen(
                                state = state,
                                isScreenActive = currentRoute == CineVaultRoutes.HOME,
                                onMovieClick = { movie ->
                                    navController.navigate(CineVaultRoutes.details(movie.id))
                                },
                                onWatchNow = { movie ->
                                    val ep = state.watchHistory.firstOrNull { it.movieId == movie.id }?.episodeNumber ?: 1
                                    navController.navigate(CineVaultRoutes.player(movie.id, trailer = false, episode = ep))
                                },
                                onToggleWatchlist = viewModel::toggleWatchlist,
                                onOpenSearch = { navigateToTab(CineVaultRoutes.SEARCH) },
                                onOpenAdmin = { navController.navigate(CineVaultRoutes.ADMIN) },
                                onOpenLanguagePicker = { showLanguageDialog = true },
                                onRefresh = { viewModel.refreshCatalog(showIndicator = true) }
                            )
                        }

                        composable(CineVaultRoutes.SEARCH) {
                            SearchScreen(
                                state = state,
                                onQueryChange = viewModel::updateSearchQuery,
                                onSubmitQuery = viewModel::submitSearch,
                                onSelectGenre = viewModel::selectGenre,
                                onSelectLanguage = viewModel::selectLanguage,
                                onRemoveHistory = viewModel::removeSearchHistory,
                                onClearHistory = viewModel::clearSearchHistory,
                                onMovieClick = { movie ->
                                    navController.navigate(CineVaultRoutes.details(movie.id))
                                }
                            )
                        }

                        composable(CineVaultRoutes.LIBRARY) {
                            LibraryScreen(
                                state = state,
                                onMovieClick = { movie ->
                                    navController.navigate(CineVaultRoutes.details(movie.id))
                                },
                                onResumeMovie = { movie, ep ->
                                    navController.navigate(CineVaultRoutes.player(movie.id, trailer = false, episode = ep))
                                },
                                onClearHistory = viewModel::clearWatchHistory,
                                onOpenAdmin = { navController.navigate(CineVaultRoutes.ADMIN) },
                                onOpenLanguagePicker = { showLanguageDialog = true },
                                onAuthChanged = viewModel::onAuthStateChanged,
                                onAuthError = viewModel::showError
                            )
                        }

                        composable(
                            route = CineVaultRoutes.ADMIN,
                            enterTransition = {
                                slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Left, tween(250)) + fadeIn()
                            },
                            exitTransition = {
                                slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Right, tween(220)) + fadeOut()
                            }
                        ) {
                            AdminPanelScreen(
                                state = state,
                                onBack = { navController.popBackStack() },
                                onAuthChanged = viewModel::onAuthStateChanged,
                                onAuthError = viewModel::showError,
                                onSaveMovie = viewModel::saveMovie,
                                onDeleteMovie = viewModel::deleteMovie,
                                onSaveCategory = viewModel::saveCategory,
                                onDeleteCategory = viewModel::deleteCategory,
                                onPublishStarterCatalog = viewModel::publishStarterCatalog,
                                onCreateAdminId = viewModel::createAdminId,
                                onDeleteAdminId = viewModel::deleteAdminId,
                                onSetupPasscode = viewModel::setupAdminPasscode,
                                onUnlockPasscode = viewModel::unlockAdminWithPasscode,
                                onChangePasscode = viewModel::changeAdminPasscode,
                                onLockAdmin = viewModel::lockAdminSession,
                                onClearPasscodeError = viewModel::clearPasscodeError
                            )
                        }

                        composable(
                            route = CineVaultRoutes.DETAILS,
                            arguments = listOf(navArgument("movieId") { type = NavType.StringType }),
                            enterTransition = {
                                slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Up, tween(260)) + fadeIn()
                            },
                            exitTransition = { fadeOut(tween(180)) }
                        ) { entry ->
                            val movieId = entry.arguments?.getString("movieId").orEmpty()
                            val movie = state.movieById(movieId)
                            if (movie == null) {
                                LaunchedEffect(Unit) { navController.popBackStack() }
                            } else {
                                MovieDetailsScreen(
                                    movie = movie,
                                    isInWatchlist = movie.id in state.watchlistIds,
                                    isFavorite = movie.id in state.favoriteIds,
                                    history = state.watchHistory.firstOrNull { it.movieId == movie.id },
                                    relatedMovies = state.relatedTo(movie),
                                    onBack = { navController.popBackStack() },
                                    onWatchNow = { target, trailer, ep ->
                                        navController.navigate(
                                            CineVaultRoutes.player(target.id, trailer = trailer, episode = ep)
                                        )
                                    },
                                    onToggleWatchlist = viewModel::toggleWatchlist,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onSelectRelated = { related ->
                                        navController.navigate(CineVaultRoutes.details(related.id))
                                    }
                                )
                            }
                        }

                        composable(
                            route = CineVaultRoutes.PLAYER,
                            arguments = listOf(
                                navArgument("movieId") { type = NavType.StringType },
                                navArgument("trailer") {
                                    type = NavType.BoolType
                                    defaultValue = false
                                },
                                navArgument("episode") {
                                    type = NavType.IntType
                                    defaultValue = 1
                                }
                            )
                        ) { entry ->
                            val movieId = entry.arguments?.getString("movieId").orEmpty()
                            val isTrailer = entry.arguments?.getBoolean("trailer") ?: false
                            val ep = entry.arguments?.getInt("episode") ?: 1
                            val movie = state.movieById(movieId)
                            if (movie == null) {
                                LaunchedEffect(Unit) { navController.popBackStack() }
                            } else {
                                val savedPos = state.watchHistory
                                    .firstOrNull { it.movieId == movie.id }?.positionMs ?: 0L
                                VideoPlayerScreen(
                                    movie = movie,
                                    isTrailer = isTrailer,
                                    episodeNumber = ep,
                                    initialPositionMs = if (isTrailer) 0L else savedPos,
                                    onSaveProgress = { pos, dur, episode ->
                                        viewModel.saveWatchProgress(movie, pos, dur, episode)
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }
            }
        }

            if (showLanguageDialog) {
                LanguagePickerDialog(
                    currentLanguage = appLanguage,
                    onSelectLanguage = { selected ->
                        appLanguage = selected
                        AppLanguagePrefs.save(context, selected)
                    },
                    onDismiss = { showLanguageDialog = false }
                )
            }
        }
    }
}
