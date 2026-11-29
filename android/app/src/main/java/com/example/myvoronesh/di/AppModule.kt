package com.example.myvoronesh.di

import coil.ImageLoader
import com.example.myvoronesh.core.resources.AndroidStringProvider
import com.example.myvoronesh.core.resources.StringProvider
import com.example.myvoronesh.core.ui.theme.ThemeManager
import com.example.myvoronesh.data.remote.ApiClient
import com.example.myvoronesh.data.remote.ApiService
import com.example.myvoronesh.data.remote.SessionEventBus
import com.example.myvoronesh.data.remote.TokenManager
import com.example.myvoronesh.features.album.PhotoAlbumViewModel
import com.example.myvoronesh.features.album.PhotoRepository
import com.example.myvoronesh.features.auth.LoginViewModel
import com.example.myvoronesh.features.auth.RegistrationViewModel
import com.example.myvoronesh.features.goals.GoalsViewModel
import com.example.myvoronesh.features.goals.data.GoalsRepository
import com.example.myvoronesh.features.map.MapRepository
import com.example.myvoronesh.features.map.MapViewModel
import com.example.myvoronesh.features.profile.ProfileViewModel
import com.example.myvoronesh.features.quests.QuestsRepository
import com.example.myvoronesh.features.quests.QuestsViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single { TokenManager(androidContext()) }
    single { ThemeManager(androidContext()) }
    single<StringProvider> { AndroidStringProvider(androidContext()) }
    single { SessionEventBus() }

    single { ApiClient(tokenManager = get(), sessionEventBus = get()) }
    single<ApiService> { get<ApiClient>().apiService }

    single<ImageLoader> {
        ImageLoader.Builder(androidContext())
            .okHttpClient(get<ApiClient>().okHttpClient)
            .crossfade(true)
            .build()
    }

    single { MapRepository(apiService = get()) }
    single { QuestsRepository(apiService = get()) }
    single { GoalsRepository(apiService = get(), stringProvider = get()) }
    single { PhotoRepository(context = androidContext(), apiService = get(), stringProvider = get()) }

    viewModel { LoginViewModel(apiService = get(), tokenManager = get(), stringProvider = get()) }
    viewModel { RegistrationViewModel(apiService = get(), tokenManager = get(), stringProvider = get()) }
    viewModel { MapViewModel(mapRepository = get(), questsRepository = get()) }
    viewModel { QuestsViewModel(questsRepository = get()) }
    viewModel { GoalsViewModel(repository = get(), stringProvider = get()) }
    viewModel {
        ProfileViewModel(
            context = androidContext(),
            apiService = get(),
            tokenManager = get(),
            themeManager = get(),
            stringProvider = get()
        )
    }
    viewModel { PhotoAlbumViewModel(repository = get(), stringProvider = get()) }
}
