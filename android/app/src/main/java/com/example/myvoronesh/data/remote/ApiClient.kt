package com.example.myvoronesh.data.remote

import android.util.Log
import com.example.myvoronesh.BuildConfig
import com.google.gson.Gson
import okhttp3.Authenticator
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class ApiClient(
    private val tokenManager: TokenManager,
    private val sessionEventBus: SessionEventBus,
    private val baseUrl: String = BuildConfig.API_BASE_URL
) {
    private val normalizedBaseUrl: String = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
    private val baseHttpUrl = normalizedBaseUrl.toHttpUrlOrNull()
    private val gson = Gson()
    private val refreshLock = Any()

    private val loggingInterceptor = HttpLoggingInterceptor { message ->
        if (BuildConfig.DEBUG) {
            Log.d("ApiClient", message)
        }
    }.apply {
        level = if (BuildConfig.DEBUG) {
            HttpLoggingInterceptor.Level.BODY
        } else {
            HttpLoggingInterceptor.Level.NONE
        }
    }

    private val refreshClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(loggingInterceptor)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val authInterceptor = Interceptor { chain ->
        val originalRequest = chain.request()
        val path = originalRequest.url.encodedPath
        val isBackendHost = baseHttpUrl == null || originalRequest.url.host.equals(baseHttpUrl.host, ignoreCase = true)
        val isPublicAuth = path.endsWith("/auth/login") ||
            path.endsWith("/auth/register") ||
            path.endsWith("/auth/refresh")

        val accessToken = tokenManager.accessToken
        val newRequest = originalRequest.newBuilder()
            .header("Accept", "application/json")
            .apply {
                if (isBackendHost && !isPublicAuth && !accessToken.isNullOrBlank()) {
                    header("Authorization", "Bearer $accessToken")
                }
            }
            .build()

        if (BuildConfig.DEBUG) {
            Log.d("ApiClient", "Request: ${newRequest.method} ${newRequest.url}")
        }
        chain.proceed(newRequest)
    }

    private val tokenAuthenticator = object : Authenticator {
        override fun authenticate(route: Route?, response: Response): Request? {
            if (responseCount(response) >= 2) {
                return null
            }

            val requestUrl = response.request.url
            val isBackendHost = baseHttpUrl == null || requestUrl.host.equals(baseHttpUrl.host, ignoreCase = true)
            if (!isBackendHost) {
                return null
            }

            val path = requestUrl.encodedPath
            if (path.endsWith("/auth/login") ||
                path.endsWith("/auth/register") ||
                path.endsWith("/auth/refresh") ||
                path.endsWith("/auth/logout")
            ) {
                return null
            }

            synchronized(refreshLock) {
                val latestToken = tokenManager.accessToken
                val failedToken = response.request.header("Authorization")
                    ?.removePrefix("Bearer ")
                    ?.trim()

                if (!latestToken.isNullOrBlank() && latestToken != failedToken) {
                    return response.request.newBuilder()
                        .header("Authorization", "Bearer $latestToken")
                        .build()
                }

                val refreshToken = tokenManager.refreshToken
                if (refreshToken.isNullOrBlank()) {
                    tokenManager.clear()
                    sessionEventBus.notifySessionExpired()
                    return null
                }

                val refreshed = executeRefreshSync(refreshToken)
                if (refreshed == null) {
                    tokenManager.clear()
                    sessionEventBus.notifySessionExpired()
                    return null
                }

                val newAccessToken = refreshed.resolvedAccessToken() ?: return null
                tokenManager.updateTokens(
                    accessToken = newAccessToken,
                    refreshToken = refreshed.refreshToken ?: refreshToken,
                    expiresInSeconds = refreshed.expiresIn,
                    user = refreshed.user
                )

                return response.request.newBuilder()
                    .header("Authorization", "Bearer $newAccessToken")
                    .build()
            }
        }
    }

    private fun executeRefreshSync(refreshToken: String): AuthResponse? {
        return try {
            val bodyJson = gson.toJson(RefreshTokenRequest(refreshToken))
            val request = Request.Builder()
                .url("${normalizedBaseUrl}api/v1/auth/refresh")
                .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("Accept", "application/json")
                .build()

            refreshClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return null
                }
                val body = resp.body?.string() ?: return null
                val parsed = gson.fromJson(body, AuthResponse::class.java)
                if (parsed?.success == true && parsed.resolvedAccessToken() != null) {
                    parsed
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .authenticator(tokenAuthenticator)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(normalizedBaseUrl)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    val apiService: ApiService by lazy {
        retrofit.create(ApiService::class.java)
    }
}
