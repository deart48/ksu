# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in the Android SDK proguard-android-optimize.txt file.

-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keepattributes AnnotationDefault
-keepattributes SourceFile, LineNumberTable
-keepattributes *Annotation*

# kotlinx.serialization & DTO models
-keep,includedescriptorclasses class com.example.myvoronesh.data.remote.**$$serializer { *; }
-keepclassmembers class com.example.myvoronesh.data.remote.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.myvoronesh.data.remote.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.example.myvoronesh.data.local.**$$serializer { *; }
-keepclassmembers class com.example.myvoronesh.data.local.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.myvoronesh.data.local.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepattributes Exceptions, InnerClasses, Signature, Deprecated, SourceFile, LineNumberTable, EnclosingMethod
-dontwarn kotlinx.serialization.**

# Ktor 3 + OkHttp + Okio
-keep class io.ktor.** { *; }
-dontwarn io.ktor.**
-dontwarn kotlinx.atomicfu.**
-dontwarn org.slf4j.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase

# Koin 4 & ViewModels
-keep class org.koin.** { *; }
-dontwarn org.koin.**
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

# Yandex MapKit
-keep class com.yandex.mapkit.** { *; }
-keep class com.yandex.runtime.** { *; }
-dontwarn com.yandex.mapkit.**
-dontwarn com.yandex.runtime.**

# Coil 3
-keep class coil3.** { *; }
-dontwarn coil3.**

# Compose Multiplatform resources
-keep class myvoronesh.shared.generated.resources.** { *; }

# AndroidX Security Crypto / Tink
-dontwarn com.google.crypto.tink.**
-dontwarn com.google.errorprone.annotations.**
