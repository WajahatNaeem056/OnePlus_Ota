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
