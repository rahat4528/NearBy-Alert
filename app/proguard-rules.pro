# NearBy Alert ProGuard / R8 Rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Domain models & Room entities
-keep class com.destinationalarm.app.domain.model.** { *; }
-keep class com.destinationalarm.app.data.local.entity.** { *; }

# Keep BroadcastReceivers, Services, and Activities declared in AndroidManifest
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.app.Service
-keep public class * extends android.app.Activity
-keep public class * extends androidx.work.CoroutineWorker

# OSMDroid
-dontwarn org.osmdroid.**
-keep class org.osmdroid.** { *; }

# OkHttp / Play Services / Coroutines
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
