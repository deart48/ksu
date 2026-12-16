package com.example.myvoronesh

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.myvoronesh.core.ui.components.AppNavTab
import com.example.myvoronesh.core.ui.components.DesignToastBanner
import com.example.myvoronesh.core.ui.components.FloatingBottomNav
import com.example.myvoronesh.core.ui.components.defaultNavTabItems
import com.example.myvoronesh.core.ui.theme.MyVoroneshDesignTheme
import com.example.myvoronesh.core.ui.theme.ThemeManager
import com.example.myvoronesh.data.remote.SessionEventBus
import com.example.myvoronesh.data.remote.TokenManager
import com.example.myvoronesh.features.album.PhotoAlbumScreen
import com.example.myvoronesh.features.album.PhotoAlbumViewModel
import com.example.myvoronesh.features.auth.ForgotPasswordScreen
import com.example.myvoronesh.features.auth.LoginScreen
import com.example.myvoronesh.features.auth.OnboardingScreen
import com.example.myvoronesh.features.auth.RegistrationScreen
import com.example.myvoronesh.features.discovery.CatalogScreen
import com.example.myvoronesh.features.discovery.DiscoveryViewModel
import com.example.myvoronesh.features.discovery.HomeFeedScreen
import com.example.myvoronesh.features.discovery.InterestsOnboardingScreen
import com.example.myvoronesh.features.discovery.PoiDetailScreen
import com.example.myvoronesh.features.discovery.RouteBuilderScreen
import com.example.myvoronesh.features.discovery.RouteNavigationScreen
import com.example.myvoronesh.features.goals.GoalsScreen
import com.example.myvoronesh.features.goals.GoalsViewModel
import com.example.myvoronesh.features.map.MapScreen
import com.example.myvoronesh.features.map.MapViewModel
import com.example.myvoronesh.features.profile.ProfileScreen
import com.example.myvoronesh.features.profile.ProfileViewModel
import com.example.myvoronesh.features.quests.QuestDetailScreen
import com.example.myvoronesh.features.quests.QuestsScreen
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import myvoronesh.shared.generated.resources.Res
import myvoronesh.shared.generated.resources.nav_gallery
import myvoronesh.shared.generated.resources.nav_goals
import myvoronesh.shared.generated.resources.nav_map
import myvoronesh.shared.generated.resources.nav_profile
import myvoronesh.shared.generated.resources.nav_quests
import myvoronesh.shared.generated.resources.route_nav_completed_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

private sealed interface AppRoute {
    @Serializable data object Onboarding : AppRoute
    @Serializable data object Login : AppRoute
    @Serializable data object Register : AppRoute
    @Serializable data object ForgotPassword : AppRoute
    @Serializable data object InterestsOnboarding : AppRoute
    @Serializable data object InterestsEdit : AppRoute
    @Serializable data object Main : AppRoute
    @Serializable data class QuestDetail(val questId: String) : AppRoute
    @Serializable data object HomeFeed : AppRoute
    @Serializable data object Catalog : AppRoute
    @Serializable data class PoiDetail(val pointId: String) : AppRoute
    @Serializable data object RouteBuilder : AppRoute
    @Serializable data object RouteNavigation : AppRoute
}

@Composable
fun App() {
    val themeManager: ThemeManager = koinInject()
    val tokenManager: TokenManager = koinInject()
    val sessionEventBus: SessionEventBus = koinInject()

    val isDarkTheme = themeManager.isDarkTheme
    val navController = rememberNavController()
    val startDestination: AppRoute = remember {
        if (tokenManager.isLoggedIn) AppRoute.Main else AppRoute.Onboarding
    }

    var toastMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2800)
            toastMessage = null
        }
    }

    LaunchedEffect(Unit) {
        sessionEventBus.sessionExpired.collect {
            tokenManager.clear()
            navController.navigate(AppRoute.Onboarding) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    MyVoroneshDesignTheme(darkTheme = isDarkTheme) {
        val discoveryViewModel: DiscoveryViewModel = koinViewModel()
        val hasCompletedInterests by discoveryViewModel.hasCompletedInterests.collectAsState()
        val routeCompletedTitle = stringResource(Res.string.route_nav_completed_title)

        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = startDestination
            ) {
                composable<AppRoute.Onboarding> {
                    OnboardingScreen(
                        onNavigateToLogin = { navController.navigate(AppRoute.Login) },
                        onNavigateToRegister = { navController.navigate(AppRoute.Register) }
                    )
                }

                composable<AppRoute.Login> {
                    LoginScreen(
                        onBack = { navController.popBackStack() },
                        onLoginSuccess = {
                            val target = if (hasCompletedInterests) {
                                AppRoute.Main
                            } else {
                                AppRoute.InterestsOnboarding
                            }
                            navController.navigate(target) {
                                popUpTo(0) { inclusive = true }
                            }
                        },
                        onForgotPassword = { navController.navigate(AppRoute.ForgotPassword) },
                        onNavigateToRegister = { navController.navigate(AppRoute.Register) }
                    )
                }

                composable<AppRoute.Register> {
                    RegistrationScreen(
                        onBack = { navController.popBackStack() },
                        onRegisterSuccess = {
                            navController.navigate(AppRoute.InterestsOnboarding) {
                                popUpTo(0) { inclusive = true }
                            }
                        },
                        onNavigateToLogin = { navController.navigate(AppRoute.Login) }
                    )
                }

                composable<AppRoute.ForgotPassword> {
                    ForgotPasswordScreen(onBack = { navController.popBackStack() })
                }

                composable<AppRoute.InterestsOnboarding> {
                    InterestsOnboardingScreen(
                        showBackButton = false,
                        onBack = {},
                        onDone = {
                            navController.navigate(AppRoute.Main) {
                                popUpTo(0) { inclusive = true }
                            }
                        },
                        discoveryViewModel = discoveryViewModel
                    )
                }

                composable<AppRoute.InterestsEdit> {
                    InterestsOnboardingScreen(
                        showBackButton = true,
                        onBack = { navController.popBackStack() },
                        onDone = { navController.popBackStack() },
                        discoveryViewModel = discoveryViewModel
                    )
                }

                composable<AppRoute.Main> {
                    MainTabHost(
                        isDarkTheme = isDarkTheme,
                        discoveryViewModel = discoveryViewModel,
                        onOpenQuestDetail = { questId ->
                            navController.navigate(AppRoute.QuestDetail(questId))
                        },
                        onOpenFeed = { navController.navigate(AppRoute.HomeFeed) },
                        onOpenCatalog = { navController.navigate(AppRoute.Catalog) },
                        onOpenRouteBuilder = { navController.navigate(AppRoute.RouteBuilder) },
                        onOpenRouteNavigation = { navController.navigate(AppRoute.RouteNavigation) },
                        onOpenPoiDetail = { pointId ->
                            navController.navigate(AppRoute.PoiDetail(pointId))
                        },
                        onOpenInterests = { navController.navigate(AppRoute.InterestsEdit) },
                        onLoggedOut = {
                            navController.navigate(AppRoute.Onboarding) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }

                composable<AppRoute.QuestDetail> { backStackEntry ->
                    val route = backStackEntry.toRoute<AppRoute.QuestDetail>()
                    val mapViewModel: MapViewModel = koinViewModel()
                    QuestDetailScreen(
                        questId = route.questId,
                        onBack = { navController.popBackStack() },
                        onOpenPointOnMap = { pt ->
                            mapViewModel.onPointClick(pt)
                            navController.popBackStack(AppRoute.Main, inclusive = false)
                        },
                        onOpenRouteNavigation = { pts ->
                            discoveryViewModel.buildRouteWithQuestPoints(pts)
                            navController.navigate(AppRoute.RouteNavigation)
                        },
                        onOpenPoiDetail = { pointId ->
                            navController.navigate(AppRoute.PoiDetail(pointId))
                        },
                        mapViewModel = mapViewModel
                    )
                }

                composable<AppRoute.HomeFeed> {
                    HomeFeedScreen(
                        onBack = { navController.popBackStack() },
                        onOpenCatalog = { navController.navigate(AppRoute.Catalog) },
                        onOpenRouteBuilder = { navController.navigate(AppRoute.RouteBuilder) },
                        onOpenQuestDetail = { qId -> navController.navigate(AppRoute.QuestDetail(qId)) },
                        onOpenPoiDetail = { pId -> navController.navigate(AppRoute.PoiDetail(pId)) },
                        discoveryViewModel = discoveryViewModel
                    )
                }

                composable<AppRoute.Catalog> {
                    CatalogScreen(
                        onBack = { navController.popBackStack() },
                        onOpenPoiDetail = { pId -> navController.navigate(AppRoute.PoiDetail(pId)) },
                        onOpenRouteBuilder = { navController.navigate(AppRoute.RouteBuilder) },
                        discoveryViewModel = discoveryViewModel
                    )
                }

                composable<AppRoute.PoiDetail> { backStackEntry ->
                    val route = backStackEntry.toRoute<AppRoute.PoiDetail>()
                    PoiDetailScreen(
                        pointId = route.pointId,
                        onBack = { navController.popBackStack() },
                        onOpenRouteBuilder = { navController.navigate(AppRoute.RouteBuilder) },
                        discoveryViewModel = discoveryViewModel
                    )
                }

                composable<AppRoute.RouteBuilder> {
                    RouteBuilderScreen(
                        onBack = { navController.popBackStack() },
                        onBrowseCatalog = { navController.navigate(AppRoute.Catalog) },
                        onStartNavigation = { navController.navigate(AppRoute.RouteNavigation) },
                        discoveryViewModel = discoveryViewModel
                    )
                }

                composable<AppRoute.RouteNavigation> {
                    RouteNavigationScreen(
                        onBack = { navController.popBackStack() },
                        onCompleted = {
                            toastMessage = routeCompletedTitle
                            navController.popBackStack(AppRoute.Main, inclusive = false)
                        },
                        discoveryViewModel = discoveryViewModel
                    )
                }
            }

            DesignToastBanner(
                message = toastMessage,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .navigationBarsPadding()
            )
        }
    }
}

@Composable
private fun MainTabHost(
    isDarkTheme: Boolean,
    discoveryViewModel: DiscoveryViewModel,
    onOpenQuestDetail: (String) -> Unit,
    onOpenFeed: () -> Unit,
    onOpenCatalog: () -> Unit,
    onOpenRouteBuilder: () -> Unit,
    onOpenRouteNavigation: () -> Unit,
    onOpenPoiDetail: (String) -> Unit,
    onOpenInterests: () -> Unit,
    onLoggedOut: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(AppNavTab.MAP) }

    val mapViewModel: MapViewModel = koinViewModel()
    val goalsViewModel: GoalsViewModel = koinViewModel()
    val photoAlbumViewModel: PhotoAlbumViewModel = koinViewModel()
    val profileViewModel: ProfileViewModel = koinViewModel()
    val profileState by profileViewModel.uiState.collectAsState()

    val basketIds by discoveryViewModel.basketPointIds.collectAsState()
    val favoriteIds by discoveryViewModel.favoritePointIds.collectAsState()

    LaunchedEffect(Unit) {
        discoveryViewModel.syncFavoritesAndRoutes()
        discoveryViewModel.loadTagsAndInterests()
    }

    val navItems = defaultNavTabItems(
        profileLabel = stringResource(Res.string.nav_profile),
        albumLabel = stringResource(Res.string.nav_gallery),
        mapLabel = stringResource(Res.string.nav_map),
        questsLabel = stringResource(Res.string.nav_quests),
        goalsLabel = stringResource(Res.string.nav_goals)
    )

    Box(modifier = Modifier.fillMaxSize()) {
        when (selectedTab) {
            AppNavTab.PROFILE -> ProfileScreen(
                isDarkTheme = isDarkTheme,
                onLoggedOut = onLoggedOut,
                onOpenGoalsTab = { selectedTab = AppNavTab.GOALS },
                onOpenInterests = onOpenInterests,
                onOpenPoiDetail = onOpenPoiDetail,
                onReplayRoute = { pts ->
                    discoveryViewModel.buildRouteWithQuestPoints(pts)
                    onOpenRouteNavigation()
                },
                profileViewModel = profileViewModel,
                discoveryViewModel = discoveryViewModel,
                mapViewModel = mapViewModel
            )

            AppNavTab.ALBUM -> PhotoAlbumScreen(
                viewModel = photoAlbumViewModel
            )

            AppNavTab.MAP -> MapScreen(
                onOpenQuestsTab = { selectedTab = AppNavTab.QUESTS },
                onOpenFeed = onOpenFeed,
                onOpenCatalog = onOpenCatalog,
                onOpenRouteBuilder = onOpenRouteBuilder,
                onOpenPoiDetail = onOpenPoiDetail,
                routeBasketIds = basketIds,
                favoriteIds = favoriteIds,
                onToggleFavorite = discoveryViewModel::toggleFavorite,
                onAddToRoute = discoveryViewModel::addToRoute,
                onRemoveFromRoute = discoveryViewModel::removeFromRoute,
                onRefreshAlbumAndGoals = {
                    goalsViewModel.loadGoals()
                    photoAlbumViewModel.loadPhotos()
                },
                mapViewModel = mapViewModel
            )

            AppNavTab.QUESTS -> QuestsScreen(
                onOpenQuestDetail = onOpenQuestDetail,
                onStartRouteOnMap = { selectedTab = AppNavTab.MAP },
                mapViewModel = mapViewModel
            )

            AppNavTab.GOALS -> GoalsScreen(
                viewModel = goalsViewModel,
                explorerName = profileState.profile.name
            )
        }

        FloatingBottomNav(
            items = navItems,
            selectedTab = selectedTab,
            onSelectTab = { selectedTab = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        )
    }
}
