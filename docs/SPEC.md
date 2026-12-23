# EX2 Tube: spec

Status: **draft, waiting for approval**

Each technical claim is tagged: **[doc]** confirmed in Google's documentation, **[search]** seen only in search summaries, **[judgment]** engineering opinion, not tested.

## 1. Goal

Watch YouTube on the Geely EX2 screen through Android Auto while parked, signed in with a Google account from the phone, and controlled from the phone.

Personal use, sideloaded on one Samsung phone. The official YouTube app for Android Auto is not available on this car.

## 2. Requirements

| # | Requirement | Done when |
|---|---|---|
| R1 | YouTube opens on the car screen while parked | The app icon is in the car launcher, and a video plays with sound from the car speakers |
| R2 | Sign in on the phone | After signing in on the phone, the car shows my subscriptions without typing in the car |
| R3 | Control from the phone | Play/pause, ±10 s, seek, next/previous, back, home, reload and fullscreen work from the phone |
| R4 | Choose a video from the phone | Search text, a pasted link, or Share from the YouTube app opens it in the car |
| R5 | Parked only | Playback stops when the car moves or the car screen closes, and does not resume by itself |
| R6 | Calls interrupt playback | Video pauses for a call and resumes after it |

### Not included

- Playing while driving, or bypassing Android Auto's parked check
- Play Store release
- Ad blocking, downloads, background audio
- Any server or backend
- Other sites (Netflix and so on), iPhone, 32-bit phones

## 3. Constraints

- Phone needs **Android 15 or newer**. [doc]
- Android Auto closes the app when it detects motion. [doc]
- Sideloaded parked apps need Android Auto developer mode with **Unknown sources** on. [doc]
- **Games** are the only parked category documented as live; video is early access. [doc] The app would therefore declare itself as `game`, with `video` as a build option. Side effect: Samsung may list it with games. [judgment]
- Google blocks its OAuth sign-in inside Android WebView. [doc]

## 4. Design

One Android app (Kotlin). The phone runs everything; the car is a second display.

```
Phone                                         Car display
+------------------+                          +------------------+
| RemoteActivity   |--+                    +--| CarActivity      |
| search, controls |  |   +------------+   |  | shows the tab    |
+------------------+  +-->| CarPlayer  |<--+  +------------------+
+------------------+      | one tab,   |
| LoginActivity    |--+   | one process|
| Google sign-in   |  |   +-----+------+
+------------------+  |         |
                      +--> shared browser engine (cookies)
```

- **CarPlayer** owns the browser tab and playback state. The remote calls it directly, so there is no network protocol or pairing.
- **Login** happens in a phone screen that shares cookies with the car tab. The app never sees or stores the password; the engine stores the session cookies in the app's private storage.
- **Controls** use the browser's media session (the API behind lock-screen controls), not scripts injected into YouTube's page. Fullscreen is the exception: it sends YouTube's `f` shortcut.
- **Links** from the phone are limited to YouTube addresses.

### Main decision: how to show YouTube

| Option | For | Against |
|---|---|---|
| **A. GeckoView (Firefox engine), recommended** | Real browser, no disguised user agent; one login for both screens; built-in media controls | Large APK, probably 100 MB or more [judgment] |
| B. Android WebView | Small APK | Google login blocked, needs a fragile workaround |
| C. YouTube's TV website | Code-based login and control from the YouTube phone app | Must pretend to be a TV; made for a remote, not touch; can be blocked any time [judgment] |

C is the fallback if login fails with A.

## 5. Risks

| Risk | Check | If it fails |
|---|---|---|
| EX2 does not show or run parked apps | M1, first thing in the car | Stop. The project is not possible over Android Auto |
| Google refuses login in GeckoView. A similar project reportedly signs in this way [search] | M1 | Try option C, or use it signed out |
| YouTube changes its site | Ongoing | Update the app |
| Desktop page too small on the car screen | M1 | Switch to the mobile site |

## 6. Milestones

1. **M1, prove it in the car:** R1, R2 and R5. Go/no-go.
2. **M2, phone remote:** R3 and R4.
3. **M3, polish:** R6, plus fixes from real use.

**Testing:** unit tests for link handling run on the build machine. Everything else needs the phone and the car, because Android Auto cannot be tested in the cloud build environment.

**Build needs:** network access to `dl.google.com` (Android SDK) and `maven.mozilla.org` (GeckoView).

## 7. Open questions

1. Which Android version is on the phone? Below 15 blocks the project.
2. Is Android Auto on the EX2 wired or through a wireless dongle?
3. Is option A (large APK) acceptable?

## References

- [Parked apps on Android Auto](https://developer.android.com/training/cars/parked/auto)
- [Parked games](https://developer.android.com/training/cars/parked/games)
- [Video apps](https://developer.android.com/training/cars/parked/video)
- [Testing and unknown sources](https://developer.android.com/training/cars/testing)
- [Google sign-in blocked in WebViews](https://developers.googleblog.com/2021/06/upcoming-security-changes-to-googles-oauth-2.0-authorization-endpoint.html)
- [AA Tube, similar project](https://github.com/eberhard0/aa-tube)
