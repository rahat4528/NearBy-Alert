# NearBy Alert ProGuard / R8 Rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Domain models & Room entities / DAOs
-keep class com.destinationalarm.app.domain.model.** { *; }
-keep class com.destinationalarm.app.domain.community.** { *; }
-keep class com.destinationalarm.app.domain.voice.** { *; }
-keep class com.destinationalarm.app.data.local.entity.** { *; }
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Hilt / Dagger DI
-keep class dagger.hilt.** { *; }
-keep class * extends dagger.hilt.android.internal.managers.ViewComponentManager$FragmentContextWrapper { *; }
-keepclassmembers class * {
    @dagger.hilt.android.lifecycle.HiltViewModel <init>(...);
}

# BroadcastReceivers, Services, Workers, Glance & Activities declared in AndroidManifest
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.app.Service
-keep public class * extends android.app.Activity
-keep public class * extends androidx.work.CoroutineWorker
-keep public class * extends androidx.glance.appwidget.GlanceAppWidget
-keep public class * implements androidx.glance.appwidget.action.ActionCallback
-keep class com.destinationalarm.app.quickaccess.** { *; }
-keep class com.destinationalarm.shared.wear.** { *; }

# OSMDroid + Google Maps + Places
-dontwarn org.osmdroid.**
-keep class org.osmdroid.** { *; }
-keep class com.google.android.gms.maps.** { *; }
-keep class com.google.android.libraries.places.** { *; }
-dontwarn com.google.android.libraries.places.**

# OkHttp / Play Services / Coroutines
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
