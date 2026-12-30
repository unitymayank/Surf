# Minimal R8 / ProGuard keep rules for Surf

# Preserve Kotlinx Serialization generated serializers for Surf models
-keepclassmembers class com.surf.music.core.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.surf.music.core.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.surf.music.core.model.** { *; }

# Keep Room database entity & DAO metadata if needed (Room ships consumer rules too)
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class com.surf.music.core.data.db.** { *; }

# Keep OkHttp / Kotlinx Serialization reflection helpers minimal
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Preserve line numbers for crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
