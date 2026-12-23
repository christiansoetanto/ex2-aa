plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ex2aa.tube"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ex2aa.tube"
        // Android Auto only runs activities on the head unit from Android 15.
        minSdk = 35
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
    implementation("org.mozilla.geckoview:geckoview-arm64-v8a:GECKO_VERSION")
    testImplementation("junit:junit:4.13.2")
}
