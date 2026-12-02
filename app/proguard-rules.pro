# ─────────────────────────────────────────────────────────────────────────────
# Zenith Production ProGuard / R8 Rules for Play Store Publication
# ─────────────────────────────────────────────────────────────────────────────

# Preserve Room database entities & DAOs
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Preserve Hilt & Dagger generated components
-keep class * implements dagger.hilt.internal.GeneratedComponent
-keepclassmembers class * {
    @javax.inject.Inject *;
}

# Preserve Firebase models & annotated fields
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
}

# Preserve Line Numbers for Play Console stack trace symbolication
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Release safety net: debug, verbose and info logs are removed from the shipped app.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
