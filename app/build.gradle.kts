plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// GitHub Actions numbers its builds, so that every release installs over the one before.
val buildNumber = providers.gradleProperty("buildNumber").getOrElse("0").toInt()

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
        versionCode = 5 + buildNumber
        versionName = "0.4.$buildNumber"

        // "game" is the only parked category Google documents as live on Android Auto.
        // Try -PappCategory=video if the app does not show up in the car.
        manifestPlaceholders["appCategory"] =
            providers.gradleProperty("appCategory").getOrElse("game")
    }

    signingConfigs {
        // The key is not in the repository. Without it, a release build comes out unsigned.
        providers.environmentVariable("SIGNING_KEYSTORE").orNull?.let { keystore ->
            val password = providers.environmentVariable("SIGNING_PASSWORD").get().trim()
            create("release") {
                storeFile = file(keystore)
                storePassword = password
                keyAlias = "ex2tube"
                keyPassword = password
            }
        }
    }

    buildTypes {
        release { signingConfig = signingConfigs.findByName("release") }
    }

    buildFeatures {
        compose = true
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
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.car.app:app:1.8.0") // Only to notice when the car disconnects.
    implementation("com.google.zxing:core:3.6.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation(platform("androidx.compose:compose-bom:2026.12.00"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
}
