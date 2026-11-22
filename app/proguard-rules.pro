# Production ProGuard / R8 Rules for Off Chass

# Java / Kotlin Attributes
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes SourceFile,LineNumberTable

# Firebase Auth & Firestore
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }

# Data Models (Firestore / JSON Serialization)
-keep class com.ruplebs.chass.io.PlayerProfile { *; }
-keep class com.ruplebs.chass.io.Puzzle { *; }
-keep class com.ruplebs.chass.io.SavedGameManager$SavedGameState { *; }

# AndroidSVG (Reflection-based CSS & SVG Parser)
-keep class com.caverock.androidsvg.** { *; }

# Custom Views inflated via XML
-keep public class * extends android.view.View {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}

# Keep Enums
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Strip debug and verbose logging statements in release builds for production privacy and performance
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}
