plugins {
    id("com.android.application")
}

android {
    namespace = "com.ex2aa.tube"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.ex2aa.tube"
        // The car screen needs Android 15 (35). This is 34 only to stay within targetSdk.
        minSdk = 34
        // 34 on purpose: from 35, audio focus is refused unless the app is the top app, and here
        // the phone may be showing something else while the car plays.
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"

        // "game" is the only parked category Google documents as live on Android Auto.
        // Try -PappCategory=video if the app does not show up in the car.
        manifestPlaceholders["appCategory"] =
            providers.gradleProperty("appCategory").getOrElse("game")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        // Store the browser engine compressed: about half the download size.
        jniLibs.useLegacyPackaging = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    lint {
        disable += listOf("ExpiredTargetSdkVersion", "OldTargetApi")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    // arm64 only: keeps the APK to one native engine build.
    implementation("org.mozilla.geckoview:geckoview-arm64-v8a:162.0.20261218144139")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
}
