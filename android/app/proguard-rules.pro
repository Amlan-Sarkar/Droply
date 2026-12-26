# Proguard rules for youtubedl-android and embedded Python JNI
-keep class com.yausername.youtubedl_android.** { *; }
-dontwarn com.yausername.youtubedl_android.**
-keep class com.yausername.ffmpeg.** { *; }
-dontwarn com.yausername.ffmpeg.**

# Keep Droply models and classes
-keep class com.droply.app.data.models.** { *; }

# Kotlin coroutines and compose rules
-keepclassmembers class kotlinx.coroutines.** { *; }
