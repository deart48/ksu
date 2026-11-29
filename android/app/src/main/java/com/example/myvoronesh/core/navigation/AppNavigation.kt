package com.example.myvoronesh.core.navigation

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.myvoronesh.data.remote.SessionEventBus
import com.example.myvoronesh.data.remote.TokenManager
import com.example.myvoronesh.features.auth.ForgotPasswordScreen
import com.example.myvoronesh.features.auth.LoginScreen
import com.example.myvoronesh.features.auth.OnboardingScreen
import com.example.myvoronesh.features.auth.RegistrationScreen
import com.example.myvoronesh.features.map.MapScreen
import org.koin.compose.koinInject

@RequiresApi(Build.VERSION_CODES.O)
@Composable
fun AppNavigation(
    navController: NavHostController = rememberNavController(),
    tokenManager: TokenManager = koinInject(),
    sessionEventBus: SessionEventBus = koinInject()
) {
    val startDestination = if (tokenManager.isLoggedIn) "map" else "onboarding"

    LaunchedEffect(sessionEventBus) {
        sessionEventBus.sessionExpired.collect {
            navController.navigate("onboarding") {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable("onboarding") {
            OnboardingScreen(
                onLoginClick = {
                    navController.navigate("login")
                },
                onRegisterClick = {
                    navController.navigate("register")
                }
            )
        }
        composable("login") {
            LoginScreen(
                onBackClick = {
                    navController.popBackStack()
                },
                onLoginSuccess = {
                    navController.navigate("map") {
                        popUpTo("onboarding") { inclusive = true }
                    }
                },
                onForgotPassword = {
                    navController.navigate("forgot_password")
                }
            )
        }
        composable("register") {
            RegistrationScreen(
                onBackClick = {
                    navController.popBackStack()
                },
                onRegisterSuccess = {
                    navController.navigate("map") {
                        popUpTo("onboarding") { inclusive = true }
                    }
                }
            )
        }
        composable("forgot_password") {
            ForgotPasswordScreen(
                onBackClick = {
                    navController.popBackStack()
                },
                onSendReset = { _ ->
                    // Password reset email delivery endpoint is introduced in Phase 4
                }
            )
        }
        composable("map") {
            MapScreen(
                onLogout = {
                    navController.navigate("onboarding") {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }
    }
}
