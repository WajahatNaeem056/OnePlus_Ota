plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.protobuf")
    id("com.chaquo.python")
}

android {
    namespace = "com.oneplus13rgroup.oneplusupdater"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.oneplus13rgroup.oneplusupdater"
        minSdk = 29
        targetSdk = 37
        versionCode = 7
        versionName = "1.0.3"
        ndk { abiFilters += "arm64-v8a" }   // Flasher Builder's native tools are arm64 only
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true       // Flasher Builder runs otaripper / lpmake from nativeLibraryDir, so lib*.so must be extracted
            keepDebugSymbols += "**/*.so"   // prebuilt, already stripped binaries
        }
    }

    // Release signing comes from the environment (CI secrets). Without it the release build stays unsigned.
    val keystorePath: String? = System.getenv("KEYSTORE_FILE")
    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystorePath != null) signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// Flasher Builder's Python backend runs inside the app. buildPython must be 3.12 (same as the bundled version).
chaquopy {
    defaultConfig {
        version = "3.12"
    }
}

protobuf {
    protoc { artifact = "com.google.protobuf:protoc:4.36.2" }
    generateProtoTasks {
        all().forEach { task ->
            task.builtins {
                register("java") { option("lite") }
            }
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // Partition extraction: background job, payload parsing and decompression
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("com.google.protobuf:protobuf-javalite:4.36.2")
    implementation("org.apache.commons:commons-compress:1.28.0")
    implementation("org.brotli:dec:0.1.2")
    implementation("org.tukaani:xz:1.12")

    // Liquid Glass UI style (MIT, QWEA0/Liquid-Glass-Android)
    implementation("com.github.QWEA0:liquidglass:v2.0.11")

    testImplementation("junit:junit:4.13.2")
}
