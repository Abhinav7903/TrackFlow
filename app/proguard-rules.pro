# TrackFlow ProGuard rules

# Kotlin serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.trackflow.app.**$$serializer { *; }
-keepclassmembers class com.trackflow.app.** { *** Companion; }
-keepclasseswithmembers class com.trackflow.app.** { kotlinx.serialization.KSerializer serializer(...); }

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Room
-keep class * extends androidx.room.RoomDatabase

# WorkManager workers are constructed by reflection.
-keep class com.trackflow.app.sync.SyncWorker { <init>(...); }
