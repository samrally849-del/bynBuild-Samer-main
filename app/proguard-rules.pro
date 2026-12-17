# Fortress R8 / ProGuard Obfuscation & Keep Rules

-optimizationpasses 3
-allowaccessmodification
-repackageclasses 'o'
-renamesourcefileattribute SourceFile
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Strip verbose debug logging in release builds
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
    public static int i(...);
}

# Keep Moshi data models & adapters used via Kotlin reflection / KSP
-keep class com.example.security.** { *; }
-keep class com.example.model.** { *; }
-keep class com.example.data.local.BotTradeEntity { *; }
-keep class com.example.data.remote.** { *; }
-keep class com.squareup.moshi.** { *; }
-keep class kotlin.Metadata { *; }

# Keep Retrofit & OkHttp
-keepattributes Exceptions
-dontwarn retrofit2.**
-keep class retrofit2.** { *; }
-keepclasseswithmembers class * {
    @retrofit2.http.* <methods>;
}
-dontwarn okhttp3.**
-dontwarn okio.**

# Keep Room entities & DAOs
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Keep ML Kit Face Detection & CameraX
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-keep class androidx.camera.** { *; }

# Keep Android Biometric API
-keep class androidx.biometric.** { *; }

# Keep Firebase & App Check
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
