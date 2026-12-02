# ---------------------------------------------------------------------------
# SayurKu release shrinker / obfuscation rules
# ---------------------------------------------------------------------------

# Keep line numbers so crash reports stay readable, but hide the source file
# name so the original layout is not leaked.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ---- Kotlin metadata / reflection ----
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontwarn kotlin.**
-keep class kotlin.Metadata { *; }

# ---- Room ----
# Room generates implementations via annotation processing and looks them up
# reflectively by name, so the generated classes must survive intact.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.paging.**

# ---- Entities / serialisable data classes ----
# These are reconstructed from backup JSON by hand-written parsing, and Room
# accesses their fields directly, so keep the whole model layer.
-keep class com.sayurku.app.data.entity.** { *; }
-keep class com.sayurku.app.domain.model.** { *; }

# ---- ViewModels ----
-keep class * extends androidx.lifecycle.ViewModel { <init>(...); }

# ---- Compose ----
# Compose relies on the compiler plugin; the runtime only needs these
# attributes preserved.
-keepclassmembers class androidx.compose.runtime.** { *; }
-dontwarn androidx.compose.**

# ---- Coroutines ----
-dontwarn kotlinx.coroutines.**

# ---- WorkManager ----
# Workers are instantiated reflectively from the manifest/config.
-keep class * extends androidx.work.ListenableWorker { <init>(...); }
-keep class * extends androidx.work.Worker { <init>(...); }

# ---- Enum helper methods used at runtime ----
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# ---- Parcelable / Serializable ----
-keepclassmembers class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    !static !transient <fields>;
}

# ---- R8: silence harmless warnings from optional dependencies ----
-dontwarn java.lang.instrument.ClassFileTransformer
-dontwarn javax.annotation.**
-dontwarn org.jetbrains.annotations.**
