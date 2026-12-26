# Proguard rules for youtubedl-android, embedded Python JNI, Jackson, and ViewModels
-keep class com.yausername.** { *; }
-dontwarn com.yausername.**
-keep class com.fasterxml.jackson.** { *; }
-dontwarn com.fasterxml.jackson.**
-keep class org.apache.commons.** { *; }
-dontwarn org.apache.commons.**

# Keep Droply classes, models, and ViewModel reflection constructors
-keep class com.droply.app.** { *; }
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

# Kotlin coroutines and compose rules
-keepclassmembers class kotlinx.coroutines.** { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
