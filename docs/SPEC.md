# EX2 Tube: spec

Status: **approved 2026-12-23.** Milestones 1 to 4 and the driving screen (F2b) are built. On a phone, sign-in and video playback have been seen working. In the EX2, the parked screen opens. Video, sound and driving off have not all been confirmed there yet, so the go/no-go in M1 is still open.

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
| R5 | No video on the car screen while moving | The picture goes away when the car moves and does not come back by itself. No setting changes this. Audio may continue, see F2 |
| R6 | Calls interrupt playback | Video pauses for a call and resumes after it |

### Not included

- **Video on the car screen while moving, including for passengers** (see section 3), or bypassing Android Auto's parked check
- Play Store release
- Ad blocking, downloads
- Any cloud server or backend
- iPhone, 32-bit phones

## 3. Features from the design

| # | Feature | Decision | Notes |
|---|---|---|---|
| F1 | Open a service on the car screen from the phone ("Tap an icon") | **Build, M2** | Works while EX2 Tube is open on the car. If it is closed, the choice is queued and opens when the user taps the app icon in the car; a phone app most likely cannot start itself on the Android Auto display [judgment] |
| F2 | Car moving: hide video, keep audio | **Build, M4, if it works in the car** | Android Auto closes the parked app on motion [doc], so audio must continue through a separate media service, like a music app. YouTube's website may refuse to play in the background without Premium [judgment] |
| F2b | Driving screen: start sound while driving | **Built, but switched off** | A media app that Android Auto draws itself, without video. It worked in the EX2 on 2026-12-23, with lists and covers, but the parked video screen was then missing from the car. Without the media declaration the parked screen came back. So one app cannot be both there, and a driving screen would need a second, small app |
| F3 | Passenger watches while moving | **Built differently, M4** | On the passenger's own phone, not the car screen. See below |
| F4 | Remote: search, seek, play/pause, ±10 s, previous/next, back | **Build, M2** | |
| F5 | Touchpad | **Build, M2** | Sends touches to our own car tab only |
| F6 | Control from a passenger's phone by QR | **Build, M4** | The driver's phone serves a small web page on the local Wi-Fi or hotspot. The QR carries a one-time key |
| F7 | Car home, continue watching, favourites, queue | **Build, M3** | Stored on the phone only. Next on the remote plays the queue; it does not start by itself when a video ends |
| F8 | Fill screen, cinema mode, data saver, audio sync | **M5** | Audio sync needs a trial: a web player may not allow an offset [judgment] |
| F9 | Netflix, Disney+, Vidio and others | **Try, M5** | Copy-protected video may be low resolution or refuse to play in GeckoView [judgment]. No promises per service |
| F10 | Block ads and trackers | **Undecided** | Not in any milestone yet |
| F11 | Affiliate and bulk packages | **Dropped** | Personal use only |

### Passenger mode

The design shows a setting that keeps video on the car screen while moving, after four checkboxes. **This spec leaves it out.**

- The driver sees that screen too. A checkbox cannot tell who is looking at it.
- Android Auto exits the app when it detects motion [doc]. Keeping the video up would mean defeating that safety check.
- Law 22/2009 Article 106(1) requires full concentration, and its explanatory note names watching television or video as a distraction. Article 283 sets up to 3 months or Rp750,000. [search]

**Instead:** when the car moves, the car screen drops the picture and the app offers "Continue on passenger's phone". The passenger scans the QR and the same video opens in their own YouTube app at the same position, with sound on that phone. It works on any network. Nothing new appears on the driver's screen.

## 4. Constraints

- Phone needs **Android 15 or newer**. [doc]
- Android Auto closes the app when it detects motion. [doc]
- Sideloaded parked apps need Android Auto developer mode with **Unknown sources** on. [doc]
- **Games** are the only parked category documented as live; video is early access. [doc] The app would therefore declare itself as `game`, with `video` as a build option. Side effect: Samsung may list it with games. [judgment]
- Google blocks its OAuth sign-in inside Android WebView. [doc]

## 5. Design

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
- **Sign-in status** comes from a small built-in browser extension that reports only yes or no from YouTube's pages.
- **Driving screen:** `PlaybackService` is a `MediaBrowserService`. It answers only this app and apps that came with the phone, such as Android Auto. Covers come from `i.ytimg.com`, are kept in the app's cache, and are handed out by a private content provider.
- **Controls** use the browser's media session (the API behind lock-screen controls), not scripts injected into YouTube's page. Fullscreen is the exception: it sends YouTube's `f` shortcut.
- **Links** from the phone are limited to YouTube addresses.

### Main decision: how to show YouTube

| Option | For | Against |
|---|---|---|
| **A. GeckoView (Firefox engine), recommended** | Real browser, no disguised user agent; one login for both screens; built-in media controls | Large APK, probably 100 MB or more [judgment] |
| B. Android WebView | Small APK | Google login blocked, needs a fragile workaround |
| C. YouTube's TV website | Code-based login and control from the YouTube phone app | Must pretend to be a TV; made for a remote, not touch; can be blocked any time [judgment] |

C is the fallback if login fails with A.

## 6. Risks

| Risk | Check | If it fails |
|---|---|---|
| EX2 does not show or run parked apps | M1, first thing in the car | Stop. The project is not possible over Android Auto |
| Google refuses login in GeckoView. A similar project reportedly signs in this way [search] | M1 | Try option C, or use it signed out |
| YouTube changes its site | Ongoing | Update the app |
| Desktop page too small on the car screen | M1 | Turn off "Desktop site" in Settings |

## 7. Milestones

1. **M1, prove it in the car:** R1, R2 and R5. Go/no-go.
2. **M2, phone remote:** R3, R4, F1, F4, F5.
3. **M3, car home:** R6, F7, and the Figma look.
4. **M4, on the move:** F2, F3, F6.
5. **M5, extras:** F8, F9.

**Testing:** unit tests for link handling run on the build machine. Everything else needs the phone and the car, because Android Auto cannot be tested in the cloud build environment.

**Build needs:** network access to `dl.google.com` (Android SDK) and `maven.mozilla.org` (GeckoView).

## 8. Answers

1. Phone: newer than Android 15.
2. Android Auto connection: wired and wireless both have to work.
3. Large APK: accepted.
4. Use: personal. F10 (ad blocking) stays undecided and F11 (affiliate, bulk packages) is dropped.

## References

- [Parked apps on Android Auto](https://developer.android.com/training/cars/parked/auto)
- [Parked games](https://developer.android.com/training/cars/parked/games)
- [Video apps](https://developer.android.com/training/cars/parked/video)
- [Testing and unknown sources](https://developer.android.com/training/cars/testing)
- [Car app quality: driver distraction rules](https://developer.android.com/docs/quality-guidelines/car-app-quality)
- [Law 22/2009 and concentration while driving](https://www.hukumonline.com/klinik/a/benarkah-ada-larangan-merokok-atau-mendengarkan-musik-saat-berkendara-lt5a9ca48610e11)
- [Google sign-in blocked in WebViews](https://developers.googleblog.com/2021/06/upcoming-security-changes-to-googles-oauth-2.0-authorization-endpoint.html)
- [AA Tube, similar project](https://github.com/eberhard0/aa-tube)
