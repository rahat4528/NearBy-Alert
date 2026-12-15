# NearBy Alert Wear OS companion ProGuard rules
-keep class com.destinationalarm.shared.wear.** { *; }
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.app.Activity
