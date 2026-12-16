package com.example.myvoronesh.di

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.CachePolicy
import coil3.request.crossfade
import com.example.myvoronesh.core.platform.AppEnvironment
import com.example.myvoronesh.core.platform.DatabaseDriverFactory
import com.example.myvoronesh.core.platform.PlatformBuildConfig
import com.example.myvoronesh.core.platform.buildPlatformDiskCache
import com.example.myvoronesh.core.resources.ComposeStringProvider
import com.example.myvoronesh.core.resources.StringProvider
import com.example.myvoronesh.core.ui.theme.ThemeManager
import com.example.myvoronesh.data.local.DiscoveryRepository
import com.example.myvoronesh.data.local.FavoritesRepository
import com.example.myvoronesh.data.local.InterestsRepository
import com.example.myvoronesh.data.local.KeyValueStore
import com.example.myvoronesh.data.local.LocalFavoritesRepository
import com.example.myvoronesh.data.local.LocalInterestsRepository
import com.example.myvoronesh.data.local.LocalRouteRepository
import com.example.myvoronesh.data.local.OfflineCacheStore
import com.example.myvoronesh.data.local.OfflineSyncManager
import com.example.myvoronesh.data.local.PlatformKeyValueStore
import com.example.myvoronesh.data.local.RouteRepository
import com.example.myvoronesh.data.remote.ApiClient
import com.example.myvoronesh.data.remote.ApiService
import com.example.myvoronesh.data.remote.SessionEventBus
import com.example.myvoronesh.data.remote.TokenManager
import com.example.myvoronesh.features.album.PhotoAlbumViewModel
import com.example.myvoronesh.features.album.PhotoRepository
import com.example.myvoronesh.features.auth.ForgotPasswordViewModel
import com.example.myvoronesh.features.auth.LoginViewModel
import com.example.myvoronesh.features.auth.RegistrationViewModel
import com.example.myvoronesh.features.discovery.DiscoveryViewModel
import com.example.myvoronesh.features.goals.GoalsViewModel
import com.example.myvoronesh.features.goals.data.GoalsRepository
import com.example.myvoronesh.features.map.MapRepository
import com.example.myvoronesh.features.map.MapViewModel
import com.example.myvoronesh.features.profile.ProfileViewModel
import com.example.myvoronesh.features.quests.QuestsRepository
import com.example.myvoronesh.features.quests.QuestsViewModel
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

expect fun platformModule(): Module

val sharedModule = module {
    single {
        val buildConfig: PlatformBuildConfig = get()
        AppEnvironment(
            apiBaseUrl = buildConfig.apiBaseUrl,
            mapkitApiKey = buildConfig.mapkitApiKey,
            isDebug = buildConfig.isDebug
        )
    }

    single { TokenManager(storage = get()) }
    single { ThemeManager(storage = get()) }
    single<StringProvider> { ComposeStringProvider() }
    single { SessionEventBus() }

    single {
        ApiClient(
            tokenManager = get(),
            sessionEventBus = get(),
            environment = get()
        )
    }
    single<ApiService> { get<ApiClient>().apiService }

    single { OfflineCacheStore(driver = get<DatabaseDriverFactory>().createDriver()) }
    single {
        OfflineSyncManager(
            apiService = get(),
            cacheStore = get(),
            connectivityObserver = get()
        )
    }

    single { MapRepository(apiService = get(), cacheStore = get(), syncManager = get()) }
    single {
        QuestsRepository(
            apiService = get(),
            cacheStore = get(),
            syncManager = get(),
            mediaPrefetcher = get()
        )
    }
    single { GoalsRepository(apiService = get(), stringProvider = get(), cacheStore = get()) }
    single { PhotoRepository(apiService = get(), stringProvider = get()) }

    single<KeyValueStore> { PlatformKeyValueStore(storage = get()) }
    single<InterestsRepository> {
        LocalInterestsRepository(
            storage = get<KeyValueStore>(),
            apiService = get(),
            cacheStore = get(),
            syncManager = get()
        )
    }
    single<FavoritesRepository> {
        LocalFavoritesRepository(
            storage = get<KeyValueStore>(),
            apiService = get(),
            cacheStore = get(),
            syncManager = get()
        )
    }
    single<RouteRepository> {
        LocalRouteRepository(
            storage = get<KeyValueStore>(),
            apiService = get(),
            cacheStore = get(),
            syncManager = get()
        )
    }
    single { DiscoveryRepository(apiService = get(), cacheStore = get(), syncManager = get()) }

    viewModel { LoginViewModel(apiService = get(), tokenManager = get(), stringProvider = get()) }
    viewModel { RegistrationViewModel(apiService = get(), tokenManager = get(), stringProvider = get()) }
    viewModel { ForgotPasswordViewModel(apiService = get(), stringProvider = get()) }
    viewModel { MapViewModel(mapRepository = get(), questsRepository = get(), locationProvider = get()) }
    viewModel { QuestsViewModel(questsRepository = get()) }
    viewModel { GoalsViewModel(repository = get(), stringProvider = get()) }
    viewModel {
        ProfileViewModel(
            apiService = get(),
            tokenManager = get(),
            themeManager = get(),
            stringProvider = get(),
            cacheStore = get()
        )
    }
    viewModel { PhotoAlbumViewModel(repository = get(), stringProvider = get()) }
    viewModel {
        DiscoveryViewModel(
            interestsRepository = get(),
            favoritesRepository = get(),
            routeRepository = get(),
            discoveryRepository = get(),
            locationProvider = get(),
            mapRepository = get()
        )
    }
}

fun buildSharedImageLoader(
    context: PlatformContext,
    apiClient: ApiClient
): ImageLoader = ImageLoader.Builder(context)
    .components {
        add(KtorNetworkFetcherFactory(httpClient = { apiClient.httpClient }))
    }
    .diskCache { buildPlatformDiskCache(context) }
    .networkCachePolicy(CachePolicy.ENABLED)
    .diskCachePolicy(CachePolicy.ENABLED)
    .crossfade(true)
    .build()

fun initKoin(extraDeclaration: KoinApplication.() -> Unit = {}): KoinApplication =
    startKoin {
        extraDeclaration()
        modules(platformModule(), sharedModule)
    }
