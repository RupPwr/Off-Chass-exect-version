# Production ProGuard / R8 Rules for Off Chass

# Java / Kotlin Attributes
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Data Models (JSON / Local Storage)
-keep class com.ruplebs.chass.io.PlayerProfile {
    <init>();
    <init>(...);
    <fields>;
    <methods>;
}
-keep class com.ruplebs.chass.io.Puzzle {
    <init>(...);
    <fields>;
    <methods>;
}
-keep class com.ruplebs.chass.io.SavedGameManager$SavedGameState {
    <init>(...);
    <fields>;
}
-keep class com.ruplebs.chass.io.ChessGame$MoveRecord {
    <fields>;
}

# AndroidSVG (Reflection-based CSS & SVG Parser - retained as androidsvg-aar 1.4 has no embedded consumer rules)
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

# Strip debug, verbose, info, and warning logging statements in release builds for production privacy and performance
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
}
