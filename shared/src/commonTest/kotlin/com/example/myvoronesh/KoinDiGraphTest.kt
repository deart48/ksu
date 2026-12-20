package com.example.myvoronesh

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myvoronesh.core.platform.AppEnvironment
import com.example.myvoronesh.core.platform.ConnectivityObserver
import com.example.myvoronesh.core.platform.GeoPoint
import com.example.myvoronesh.core.platform.LocationProvider
import com.example.myvoronesh.core.platform.MediaPrefetcher
import com.example.myvoronesh.core.platform.TokenStore
import com.example.myvoronesh.core.resources.StringProvider
import com.example.myvoronesh.data.local.DiscoveryRepository
import com.example.myvoronesh.data.local.FavoritesRepository
import com.example.myvoronesh.data.local.InterestsRepository
import com.example.myvoronesh.data.local.KeyValueStore
import com.example.myvoronesh.data.local.OfflineCacheStore
import com.example.myvoronesh.data.local.OfflineSyncManager
import com.example.myvoronesh.data.local.RouteRepository
import com.example.myvoronesh.data.remote.ApiClient
import com.example.myvoronesh.data.remote.ApiService
import com.example.myvoronesh.data.remote.SessionEventBus
import com.example.myvoronesh.data.remote.TokenManager
import com.example.myvoronesh.di.platformModule
import com.example.myvoronesh.di.sharedModule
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
import com.example.myvoronesh.features.quests.QuestsRepository
import com.example.myvoronesh.features.quests.QuestsViewModel
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.core.annotation.KoinInternalApi
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class KoinDiGraphTest {

    private class FakeTokenStore : TokenStore {
        private val strings = mutableMapOf<String, String>()
        private val longs = mutableMapOf<String, Long>()
        override fun getString(key: String, defaultValue: String?): String? = strings[key] ?: defaultValue
        override fun putString(key: String, value: String?) {
            if (value == null) strings.remove(key) else strings[key] = value
        }
        override fun getLong(key: String, defaultValue: Long): Long = longs[key] ?: defaultValue
        override fun putLong(key: String, value: Long) { longs[key] = value }
        override fun clear() {
            strings.clear()
            longs.clear()
        }
    }

    private class FakeKeyValueStore : KeyValueStore {
        private val strings = mutableMapOf<String, String>()
        private val booleans = mutableMapOf<String, Boolean>()
        override fun getString(key: String, defaultValue: String?): String? = strings[key] ?: defaultValue
        override fun putString(key: String, value: String?) {
            if (value == null) strings.remove(key) else strings[key] = value
        }
        override fun getBoolean(key: String, defaultValue: Boolean): Boolean = booleans[key] ?: defaultValue
        override fun putBoolean(key: String, value: Boolean) { booleans[key] = value }
    }

    private class FakeConnectivityObserver : ConnectivityObserver {
        override val isOnline: StateFlow<Boolean> = MutableStateFlow(false)
        override fun refresh() = Unit
    }

    private class FakeLocationProvider : LocationProvider {
        override val currentLocation: StateFlow<GeoPoint?> = MutableStateFlow(null)
        override val hasPermission: StateFlow<Boolean> = MutableStateFlow(false)
        override fun requestLocationUpdate() = Unit
    }

    private class FakeMediaPrefetcher : MediaPrefetcher {
        override suspend fun prefetchImages(urls: List<String>): Int = 0
    }

    @OptIn(KoinInternalApi::class)
    @Test
    fun platformModule_declaresTokenStoreAndRequiredPlatformInterfaces() {
        val mod = platformModule()
        val registeredTypes = mod.mappings.values.flatMap { factory ->
            listOf(factory.beanDefinition.primaryType) + factory.beanDefinition.secondaryTypes
        }.toSet()

        assertTrue(
            TokenStore::class in registeredTypes,
            "platformModule() must bind TokenStore (otherwise TokenManager crashes on app startup)"
        )
        assertTrue(LocationProvider::class in registeredTypes, "platformModule() must bind LocationProvider")
        assertTrue(ConnectivityObserver::class in registeredTypes, "platformModule() must bind ConnectivityObserver")
        assertTrue(MediaPrefetcher::class in registeredTypes, "platformModule() must bind MediaPrefetcher")
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun sharedModule_resolvesTokenStoreAndCoreDependenciesWithoutMissingDefinitions() {
        val testDispatcher = StandardTestDispatcher()
        Dispatchers.setMain(testDispatcher)
        val driver = createInMemoryDatabaseDriver()
        val mockEngine = MockEngine {
            respond(
                content = "[]",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }
        val koinApp = koinApplication {
            allowOverride(true)
            modules(
                sharedModule,
                module {
                    single {
                        AppEnvironment(
                            apiBaseUrl = "https://api.test.local/",
                            mapkitApiKey = "",
                            isDebug = false
                        )
                    }
                    single<TokenStore> { FakeTokenStore() }
                    single<KeyValueStore> { FakeKeyValueStore() }
                    single<ConnectivityObserver> { FakeConnectivityObserver() }
                    single<LocationProvider> { FakeLocationProvider() }
                    single<MediaPrefetcher> { FakeMediaPrefetcher() }
                    single { OfflineCacheStore(driver = driver) }
                    single {
                        ApiClient(
                            tokenManager = get(),
                            sessionEventBus = get(),
                            environment = get(),
                            httpClientEngine = mockEngine,
                            refreshClientEngine = mockEngine
                        )
                    }
                }
            )
        }

        val resolvedViewModels = mutableListOf<ViewModel>()
        try {
            val koin = koinApp.koin
            val tokenStore = koin.get<TokenStore>()
            val tokenManager = koin.get<TokenManager>()
            assertNotNull(tokenStore)
            assertNotNull(tokenManager)
            assertSame(tokenManager, koin.get<TokenManager>())

            assertNotNull(koin.get<StringProvider>())
            assertNotNull(koin.get<SessionEventBus>())
            assertNotNull(koin.get<ApiClient>())
            assertNotNull(koin.get<ApiService>())
            assertNotNull(koin.get<OfflineCacheStore>())
            assertNotNull(koin.get<OfflineSyncManager>())
            assertNotNull(koin.get<MapRepository>())
            assertNotNull(koin.get<QuestsRepository>())
            assertNotNull(koin.get<GoalsRepository>())
            assertNotNull(koin.get<PhotoRepository>())
            assertNotNull(koin.get<InterestsRepository>())
            assertNotNull(koin.get<FavoritesRepository>())
            assertNotNull(koin.get<RouteRepository>())
            assertNotNull(koin.get<DiscoveryRepository>())

            resolvedViewModels += koin.get<LoginViewModel>()
            resolvedViewModels += koin.get<RegistrationViewModel>()
            resolvedViewModels += koin.get<ForgotPasswordViewModel>()
            resolvedViewModels += koin.get<QuestsViewModel>()
            resolvedViewModels += koin.get<GoalsViewModel>()
            resolvedViewModels += koin.get<PhotoAlbumViewModel>()
            resolvedViewModels += koin.get<MapViewModel>()
            resolvedViewModels += koin.get<DiscoveryViewModel>()
            assertTrue(resolvedViewModels.size == 8)
        } finally {
            resolvedViewModels.forEach { vm -> vm.viewModelScope.cancel() }
            koinApp.close()
            driver.close()
            Dispatchers.resetMain()
        }
    }
}
