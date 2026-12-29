# VibeGram Release ProGuard / R8 Rules

# Preserve source line numbers for readable crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,InnerClasses,EnclosingMethod,AnnotationDefault,*Annotation*

# Room database & entities
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keepclassmembers class com.example.data.** { *; }

# Moshi / JSON serialization
-keepclassmembers @com.squareup.moshi.JsonClass class * { *; }
-keep class kotlin.Metadata { *; }

# OkHttp / Retrofit
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-keepattributes *Annotation*
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}

# AndroidX DataStore / Coroutines
-dontwarn kotlinx.coroutines.**
-keepclassmembers class * extends com.google.protobuf.GeneratedMessageLite {
    <fields>;
}

# Preserve BuildConfig fields
-keep class com.example.BuildConfig { *; }

# VibeGram hybrid Supabase layer & models
-keepclassmembers class com.vibegram.app.data.model.** { *; }
-keepclassmembers class com.vibegram.app.core.config.** { *; }
-keepclassmembers class com.vibegram.app.core.network.** { *; }

