# EX2 Tube

YouTube on the Geely EX2 screen through Android Auto while parked. Sign in and control it from the phone.
Personal, sideloaded app. See the [spec](docs/SPEC.md).

## Install

1. Install the APK from the [latest release](https://github.com/christiansoetanto/ex2-aa/releases/latest) on the phone (Android 15 or newer, 64-bit ARM).
2. Open Android Auto settings, then tap **Version and permission info** 10 times to unlock developer settings.
3. In the overflow menu, open **Developer settings** and turn on **Unknown sources**.
4. Open EX2 Tube on the phone, then **Settings**, **Sign in to Google**.
5. Connect to the car, park, and open EX2 Tube from the car's app list. If it is missing, check Android Auto's
   **Customize launcher** setting, then reconnect.

## Use

- **Home** and **Services:** tap something to open it on the car screen. If the car screen is closed, it opens later.
- **Remote:** search, play controls and a touchpad.
- **Share** in the YouTube app offers **Play in car** and **Add to car queue**.
- **Passenger** (on the remote and on the car home): a QR code to go on watching on their own phone, and one to
  control the car from it. The second needs both phones on the same Wi-Fi or hotspot.
- **While driving:** open EX2 Tube among the car's music apps. It plays the sound of your queue, favorites and history,
  with no video. Android Auto may show EX2 Tube twice: one entry is this, the other is the parked screen.
- When the car moves, the picture goes away. The sound can go on; see **Settings**.

## Test without the car

- **Phone only:** **Settings**, **Open car screen on this phone**. Use split screen to try the remote next to it.
- **Driving screen, phone only:** **Settings**, **Play only the sound here**. This tests the sound, not the car's screen.
- **Phone and computer:** Google's Desktop Head Unit acts as the car. Install **Android Auto Desktop Head Unit
  Emulator** from Android Studio's SDK Manager, connect the phone by USB and run `desktop-head-unit --usb`. Or tap
  **Start head unit server** in Android Auto's menu, run `adb forward tcp:5277 tcp:5277`, then `desktop-head-unit`.

## Build

Needs JDK 21, the Android SDK (platform 37.2) and network access to `dl.google.com` and `maven.mozilla.org`.

```
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

The APK is written to `app/build/outputs/apk/debug/`. The tests draw every screen into
`app/build/screenshots/`. If the car does not list the app, try `-PappCategory=video`.

### Releases

GitHub Actions tests every pull request. Every merge to `master` also builds a signed APK and publishes it as a
release, with a version number one higher. This needs two repository secrets, under **Settings**, **Secrets and
variables**, **Actions**:

- `SIGNING_KEYSTORE_BASE64`: the PKCS12 keystore with the key `ex2tube`, as base64
- `SIGNING_PASSWORD`: its password

Keep a copy of both. With another key, phones refuse the update until the old app is uninstalled. A local build has a
lower version number than a release, so it does not install over one either, unless you pass `-PbuildNumber=`.

Fonts and icons are under the licenses in `licenses/`.
