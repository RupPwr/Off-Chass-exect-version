# Kept for future release shrinker rules.

# Firebase Auth - Keep required classes from being stripped by R8
-keepattributes Signature
-keepattributes *Annotation*

# Firebase Firestore - Prevent stripping of reflection-based deserialization
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }

# Keep PlayerProfile fields for Firestore serialization via toMap()/fromMap()
-keep class com.ruplebs.chass.io.PlayerProfile { *; }

# Strip debug and verbose logging statements in release builds for production privacy and performance
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}
