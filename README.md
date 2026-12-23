# EX2 Tube

YouTube on the Geely EX2 screen through Android Auto while parked. Sign in and control it from the phone.
Personal, sideloaded app. See the [spec](docs/SPEC.md).

## Install

1. Install the APK on the phone (Android 15 or newer, 64-bit ARM).
2. Open Android Auto settings, then tap **Version and permission info** 10 times to unlock developer settings.
3. In the overflow menu, open **Developer settings** and turn on **Unknown sources**.
4. Open EX2 Tube on the phone, tap **Sign in to Google**.
5. Connect to the car, park, and open EX2 Tube from the car's app list. If it is missing, check Android Auto's
   **Customize launcher** setting, then reconnect.

## Build

Needs JDK 21, the Android SDK (platform 37.2) and network access to `dl.google.com` and `maven.mozilla.org`.

```
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

The APK is written to `app/build/outputs/apk/debug/`. If the car does not list the app, try `-PappCategory=video`.
