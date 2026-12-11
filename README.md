# Pixel Capsule

A live-activity capsule around the Pixel's front camera, in the spirit of iPhone's Dynamic Island and ColorOS's Fluid Cloud. Music, calls, timers, navigation, rides, AI assistants listening or speaking, downloads, charging and more grow out of the camera hole, and you tap, hold or swipe them.

Built for the Pixel 9 Pro and Android 16 and 17. It works on any Android 12+ phone with a top camera cutout. Free, open source, no ads, no account, and **no internet permission**: nothing the capsule sees can leave the phone.

## What it does

| You see | When |
|---|---|
| Album art, a waveform, a progress ring; hold for controls | Music or podcasts play (any app with a media session) |
| A green call pill with the call timer; hold for Hang up (when the call app offers one) | A phone or VoIP call |
| A purple orb with *Listening*, *Speaking* or *Live* | Gemini, Claude, ChatGPT or another assistant you list uses the mic or talks back |
| An orange dot, *Mic* | Any other app uses the microphone |
| The next turn and distance | Google Maps or Waze navigates |
| Minutes to arrival | Uber, Bolt, Glovo, Little and other rides and deliveries |
| A live countdown | A Clock timer or stopwatch |
| A progress ring | Downloads, uploads, anything with a progress bar |
| Speed and distance | Trip mode, from GPS |
| A 2-second bloom | Charging, unplugged, silent or vibrate, earbuds connected, memo saved |

Gestures: **tap** opens the app, **hold** expands, **swipe sideways** switches between up to four activities, **swipe up** hides one for 10 minutes (tap **Hidden** to undo), **swipe down** opens notifications. The expanded card folds away when you tap outside it or after 6 seconds. With TalkBack, every gesture is also an action. Animations follow Android's animation setting, and the capsule's text grows with Android's font size up to 130%. The **Capsule** Quick Settings tile opens a launcher with your pinned apps, voice commands, a voice memo and a stopwatch.

How it compares with iOS and ColorOS, feature by feature: [docs/PARITY.md](docs/PARITY.md).

## Install (sideload)

1. On the phone, open the latest [release](https://github.com/bgachichio/pixel-capsule/releases) and download `pixel-capsule-vX.Y.Z.apk`.
   Signing certificate SHA-256: `added at the first release` (check with `apksigner verify --print-certs`; every genuine release has this value).
2. Open it and allow your browser to install apps when Android asks.
3. Open Pixel Capsule and follow **Set up**: *Allow restricted settings* (App info, ⋮), then *Accessibility, Pixel Capsule*, then *Notification access*.

Updates: install the newer APK over the old one. [Obtainium](https://github.com/ImranR98/Obtainium) can watch this repo's releases for you.

**Android developer verification.** From 2026 Android checks that sideloaded apps come from a registered developer, rolling out by country through 2027. This app's package (`org.gachichio.capsule`) and signing key are registered to its developer; if Android ever shows a verification prompt, follow it. Installing over USB with `adb install` is not affected.

## Permissions, and why

| Permission | Why | When |
|---|---|---|
| Accessibility service | The only way an app can draw above the status bar, around the camera. It is told which app is in front (to fold away when you open the shade) and **cannot read your screen** (`canRetrieveWindowContent=false`). | Set up, step 2 |
| Notification access | To see ongoing notifications and media sessions. Text is held in memory only, never written or logged. | Set up, step 3 |
| Microphone | Voice memos and voice commands, only when you start them | Optional |
| Location | Trip speed, only while a trip runs | Optional |
| Notifications | The Stop button while a memo or trip runs | Optional |

Voice commands use only Android's on-device speech recogniser; if it is not installed, voice says so and does nothing. On the lock screen the capsule shows no notification text (only its colour and a live timer), hides activities their app marked secret, and does nothing on tap until you unlock. Mirrored activities show their app's icon, and the expanded card names it. Only Phone, WhatsApp, Telegram, Signal, Meet, Teams and Zoom can show as a call; that list is by package name, so it trusts that you install those apps from Play. Android does not say which app holds the microphone, so when an assistant is placed only by being in front, the card says "Microphone in use while it is in front".

Memos are saved in the app's private storage and excluded from backup. Diagnostics (About, Copy) hold package names and error kinds, never notification text.

## Android 17 Advanced Protection

If you turn on Advanced Protection, Android 17 turns off accessibility for apps that are not accessibility tools. Pixel Capsule is not one and does not claim to be. With Advanced Protection on, the capsule cannot be drawn; Set up says so, and Android's own Live Update chips still show in the status bar.

## Build from source

See [DEPLOY.md](DEPLOY.md). Short form: JDK 17, Android SDK platform 36, then `./gradlew testDebugUnitTest assembleDebug`.

## Roll back

Install the previous release's APK over this one (same signing key), or uninstall: Settings, Apps, Pixel Capsule, Uninstall. Nothing is left behind.

## Support

Made with ❤️ by [Brian Gachichio](https://x.com/b_gachichio). Pixel Capsule is free; the app's **☕ Support** sheet has Card or M-Pesa, Lightning and on-chain Bitcoin.

MIT licence.
