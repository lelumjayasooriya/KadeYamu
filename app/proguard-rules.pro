# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.kts.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Firestore deserializes model classes via reflection (field names, getters/
# setters, and @PropertyName annotations), so their shape must survive R8.
-keepattributes Signature
-keepattributes *Annotation*
-keepclassmembers class com.geniusbuild.kadeyamu.data.model.** {
    *;
}
-keep class com.geniusbuild.kadeyamu.data.model.** { *; }

# WorkManager Worker subclasses are instantiated by reflection from a class name.
-keep class * extends androidx.work.Worker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# ViewModels are instantiated via reflection by the default ViewModelProvider
# factory (SavedStateViewModelFactory), which R8 can't see statically. Without
# this, their constructors can be stripped/renamed in release builds only.
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

# WorkManager builds its internal Room database by reflectively loading the
# generated WorkDatabase_Impl class (Class.forName + no-arg <init>). The
# library's own consumer rules don't fully protect this under this project's
# R8 settings, causing a NoSuchMethodException on WorkDatabase_Impl.<init>
# at app startup in release builds only.
-keep class androidx.work.impl.** { *; }
-keep class * extends androidx.room.RoomDatabase {
    <init>(...);
}
