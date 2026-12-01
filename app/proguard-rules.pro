# Add project specific ProGuard / R8 rules here for Google Play App Signing Release APK & AAB builds.

# Keep AndroidManifest entry points, services, receivers, and activity aliases
-keep class com.example.MainActivity { *; }
-keep class com.example.system.FocusGuardAccessibilityService { *; }
-keep class com.example.system.FocusMonitorService { *; }
-keep class com.example.system.FocusDeviceAdminReceiver { *; }
-keep class com.example.system.FocusWatchdogReceiver { *; }
-keep class com.example.system.BootCompletedReceiver { *; }

# Keep data models and state classes
-keep class com.example.data.** { *; }
-keep class com.example.viewmodel.** { *; }

# Keep Android WebView, PrintManager, and DownloadManager bridges
-keepclassmembers class * extends android.webkit.WebViewClient { *; }
-keepclassmembers class * extends android.webkit.WebChromeClient { *; }
-dontwarn android.webkit.**
-dontwarn android.print.**

# Keep Kotlin Coroutines & Serialization metadata
-keepattributes *Annotation*,InnerClasses,EnclosingMethod,Signature,SourceFile,LineNumberTable
-dontwarn kotlinx.coroutines.**
