import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

val localProperties = Properties().apply {
    listOf(
        rootProject.file("local.properties"),
        project.file("../local.properties")
    ).forEach { file ->
        if (file.exists()) {
            file.inputStream().use { load(it) }
        }
    }
}
val mapkitApiKey = (localProperties.getProperty("MAPKIT_API_KEY")
    ?: System.getenv("MAPKIT_API_KEY")
    ?: "")
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")
val releaseApiBaseUrl = (localProperties.getProperty("API_BASE_URL")
    ?.takeIf { it.isNotBlank() }
    ?: System.getenv("API_BASE_URL")?.takeIf { it.isNotBlank() }
    ?: "https://myvoronez.deartdevops.tech/")
    .trim()
    .let { if (it.endsWith("/")) it else "$it/" }
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")
val debugApiBaseUrl = ((project.findProperty("DEBUG_API_BASE_URL") as? String)?.takeIf { it.isNotBlank() }
    ?: localProperties.getProperty("DEBUG_API_BASE_URL")?.takeIf { it.isNotBlank() }
    ?: System.getenv("DEBUG_API_BASE_URL")?.takeIf { it.isNotBlank() }
    ?: localProperties.getProperty("API_BASE_URL")?.takeIf { it.isNotBlank() }
    ?: System.getenv("API_BASE_URL")?.takeIf { it.isNotBlank() }
    ?: "https://myvoronez.deartdevops.tech/")
    .trim()
    .let { if (it.endsWith("/")) it else "$it/" }
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

android {
    namespace = "com.example.myvoronesh"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.myvoronesh"
        minSdk = 24
        targetSdk = 36
        versionCode = System.getenv("APP_VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = System.getenv("APP_VERSION_NAME")?.takeIf { it.isNotBlank() } ?: "0.0.1"

        buildConfigField("String", "MAPKIT_API_KEY", "\"$mapkitApiKey\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val keystorePath = System.getenv("ANDROID_KEYSTORE_PATH")
    val keystorePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
    val releaseKeyAlias = System.getenv("ANDROID_KEY_ALIAS")
    val releaseKeyPassword = System.getenv("ANDROID_KEY_PASSWORD")
    val hasReleaseSigning = !keystorePath.isNullOrBlank() &&
        !keystorePassword.isNullOrBlank() &&
        !releaseKeyAlias.isNullOrBlank() &&
        !releaseKeyPassword.isNullOrBlank() &&
        file(keystorePath).exists()

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(keystorePath!!)
                storePassword = keystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            buildConfigField("String", "API_BASE_URL", "\"$debugApiBaseUrl\"")
        }
        release {
            buildConfigField("String", "API_BASE_URL", "\"$releaseApiBaseUrl\"")
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(libs.compose.runtime)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.compose.components.resources)

    implementation(libs.jetbrains.lifecycle.viewmodel.compose)
    implementation(libs.jetbrains.lifecycle.runtime.compose)
    implementation(libs.jetbrains.navigation.compose)

    implementation(libs.koin.core)
    implementation(libs.koin.android)
    implementation(libs.koin.compose)
    implementation(libs.koin.compose.viewmodel)

    implementation(libs.coil.compose)
    implementation(libs.yandex.mapkit)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    debugImplementation(libs.compose.ui.tooling)
}
