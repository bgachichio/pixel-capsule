# Parity with iPhone's Dynamic Island and ColorOS Fluid Cloud

Status words: **Present** built and unit-tested where the logic allows; **Partial** built with a stated limit; **Not possible** Android gives a third-party app no way to do it, with the reason. *Every row is unverified on a phone until the on-device checks in the build sheet (M11) pass.*

## iPhone, Dynamic Island (iOS 16 to 26)

| Feature | Pixel Capsule | Status | Notes |
|---|---|---|---|
| Compact view, info either side of the camera | Left mark, right value, around the measured cutout | Present | Geometry read from the phone, never hard-coded |
| Two activities: one attached, one as a separate circle | Satellite circle to the right | Present | |
| Long-press to expand | Hold | Present | Haptic tick |
| Tap opens the app | Tap | Present | Uses the app's own content intent |
| Swipe to switch or hide | Sideways switches; up hides for 10 min with undo; down opens the shade | Present | |
| Now playing: art, waveform, controls, scrubber position | Media sessions | Present | Seek bar shows position; seeking itself not offered |
| Calls with timer and end button | Call style notifications | Partial | Hang-up works when the calling app exposes an action named like "Hang up" or "End" |
| Timers and stopwatch | Clock app timers mirrored, own stopwatch, voice "timer 5 minutes" | Present | Countdown on the monotonic clock |
| Maps turn-by-turn | Google Maps and Waze | Present | Text depends on the app's notification |
| Live Activities from any app (ActivityKit) | Mirrors ongoing notifications and Android 16 Live Updates | Partial | Android has no API for apps to send to a third-party island; mirroring covers apps that post ongoing notifications |
| Siri and Apple Intelligence glow | Assistant capsule: Listening, Speaking, Live | Partial | Mic use and assistant audio are seen; the app is named only when it is in front or posts a live notification. Gemini Live, Claude, Claude Duet, ChatGPT: verify on device |
| Privacy dots (mic, camera) | Mic in use pill | Partial | Camera dot left to Android's own indicator |
| System alerts: charging, silent switch, AirPods | Blooms: charging %, unplugged, silent, vibrate, ring, headphones | Present | |
| Face ID, Apple Pay, AirDrop, Find My alerts | | Not possible | No public broadcast for biometric prompts, NFC payments or Quick Share transfers |
| Screen recording indicator | Shown if the recorder posts an ongoing notification ("Other ongoing" on) | Partial | |
| Lock screen | Overlay draws on the lock screen | Partial | Verify on device; tapping asks to unlock |
| Always-on display | | Not possible | Overlays are not drawn when the screen is off |
| Morphing animation out of the camera | Spring animation centred on the cutout | Present | |
| VoiceOver | TalkBack labels, state, and every gesture as an action (Open, Expand, Hide, Next) | Present | |
| Reduce Motion | Animator duration scale 0: the capsule snaps, pulses and waves stand still | Present | |

## ColorOS, Fluid Cloud (ColorOS 14 to 16)

| Feature | Pixel Capsule | Status | Notes |
|---|---|---|---|
| Capsule at the camera with live info | Same | Present | |
| Progress drawn around the capsule edge | Progress ring on the pill outline | Present | |
| Expand to a card | Hold; folds on outside tap or after 6 s; grows from and shrinks into the camera | Present | |
| Up to four activities, stacked | Ranked stack of four, satellite plus swipe | Present | |
| Food delivery and ride-hailing | Uber, Uber Eats, Bolt, Bolt Food, Glovo, Little, Faras | Present | Minutes parsed from the notification; Live Update chip text preferred |
| Charging animation | Bloom with battery % | Present | |
| Voice recorder | Voice memo with live timer | Present | Saved privately, one-hour cap |
| Timer and stopwatch | Same | Present | |
| Torch | Torch pill | Present | |
| Per-app allow list | Activities screen | Present | |
| Drag down to open a floating window | Tap opens the full app | Not possible | Pixel has no third-party floating-window mode |
| Haptics | Hold and swipe ticks | Present | |

## Android-only additions

Quick Settings launcher (pinned apps, voice, memo, stopwatch) · anchored voice commands with a 3-second cancel · trip speed pill · Android 16 Live Update chip respected (the capsule moves right of the camera so the system chip beside the clock stays visible) · no internet permission.
