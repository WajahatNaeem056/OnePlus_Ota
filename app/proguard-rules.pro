# R8 rules for the release build. Most libraries (Compose, OkHttp, WorkManager, coroutines, lifecycle) ship their own rules.
# These only cover what the app itself relies on by name.

# Readable crash traces: keep file names and line numbers, hide the real source file name.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# WorkManager creates workers by class name, and ViewModels are created through their constructors.
-keep class * extends androidx.work.ListenableWorker { <init>(...); }
-keepclassmembers class * extends androidx.lifecycle.ViewModel { <init>(...); }

# Protobuf lite reads the generated message fields by name (the OTA manifest parser).
-keepclassmembers class * extends com.google.protobuf.GeneratedMessageLite { <fields>; }
-keep class chromeos_update_engine.** { *; }

# Optional pieces that commons-compress and OkHttp mention but this app never loads.
-dontwarn org.apache.commons.compress.**
-dontwarn com.github.luben.zstd.**
-dontwarn org.objectweb.asm.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Room creates its generated database class by name and calls its no-arg constructor.
# WorkManager's own database (WorkDatabase) depends on this. Without it the app
# crashes at start: "Failed to create an instance of class androidx.work.impl.WorkDatabase".
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class androidx.work.impl.WorkDatabase_Impl { <init>(); }
-dontwarn androidx.room.paging.**

# androidx.startup creates its initializers by name (WorkManager starts this way).
-keep class * extends androidx.startup.Initializer { <init>(); }

# Flasher Builder: the Python backend calls LogSink.onLine() by name through Chaquopy.
-keep class com.chaquo.python.** { *; }
-keep class com.oneplus13rgroup.oneplusupdater.flasher.data.LogSink { *; }
