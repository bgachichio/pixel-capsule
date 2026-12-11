# BUILD SHEET: Pixel Capsule v1.0 (sideloaded Android app)
Tier           : L
Stores data    : yes
Integrations   : 2
Status         : draft
Owner          : Brian Gachichio Karanja

*Tier L because the app holds two privileged grants (accessibility overlay, notification access) on Brian's own phone. Companion files: `Pixel Capsule - Critic Report 2026-12-11.md` (why each change), `mockup/index.html` (how it looks). Nothing is built until Brian signs this sheet and the mock-up.*

## 1. Preflight

```
BUILD PREFLIGHT
Project        : Pixel Capsule (package org.gachichio.capsule)
Shape          : native mobile (builder §2.1.1 exception, Kotlin + Compose, not Expo; see M10)
Runs on        : Android handset (Pixel 9 Pro), sideloaded APK
Data engine    : DataStore Preferences + app-private files (no database needed)
New deps       : 0 beyond the draft's AndroidX and Compose set; 3 removed (secrets, google-services, unused commented deps)
Closed tools   : GitHub (Releases host), Google Android OS
RAM ceiling    : 60 MB PSS on the phone (target, F9); Lenovo build under -Xmx3g
Lenovo RAM     : [x] 3911 MB available (F1)
App slug       : pixel-capsule
VM footprint   : none - handset only
Coexistence    : [x] not applicable, no VM tenant
Isolation      : [x] writes only its own app sandbox on the phone
Mock-up + plan : [ ] shown to Brian 2026-12-11, awaiting sign-off
Diagrams       : [ ] this sheet, checker clean, awaiting signature
designer.md    : READ - colour departure approved by Brian (expansive palette, not brand green)
developer.md   : READ - G0 and G1 below
DEPLOY.md      : [ ] written at build
Commit gate    : [ ] pre-commit + gate.yml + release.yml, SHA-pinned
Visuals        : [ ] icon (adaptive, monochrome), logo, social card, screenshots from the real app
Analytics      : exempt: zero egress (no INTERNET permission; nothing leaves the phone)
Frontend gate  : not applicable (no browser-shipped artefact)
House lines    : [ ] Copy and Decide lines in CLAUDE.md
Handover packet: [ ] at build
```

**G0 Secrets and identity:** PASS (planned). The upload keystore lives at `~/secrets/pixel-capsule/upload.jks`, mode 600, never in git; CI signs with four repository secrets entered by Brian through `gh secret set` at a hidden prompt.
**G1 Necessity and design:** Q1 necessary: yes, Brian wants it on his phone and the draft cannot do its job (critic F1). Q2 this way: the accessibility overlay is the only window type that sits above the status bar and takes trusted touches; Expo cannot host an accessibility service without native code anyway. Q3 this long: about 3 working days; the floor is about 2.

## 2. Facts

| Id | Fact | Value | Source | Date |
|---|---|---|---|---|
| F1 | RAM available on the Lenovo before a build | 3911 MB | `free -m`, available column | 2026-12-11 |
| F2 | Disk free on the Lenovo | 134 GB | `df -h` | 2026-12-11 |
| F3 | Java and Android SDK | JDK 17.0.21; platform 36; build-tools 36.0.0 and 36.1.0 | `javac -version`, `~/Android/Sdk` listing | 2026-12-11 |
| F4 | Toolchain cached on the Lenovo vs asked by the export | AGP 8.6.1, Kotlin 2.1.21, Gradle 8.11.1 cached; export asks AGP 9.1.1, Kotlin 2.4.21, Gradle 9.3.1 | `~/.gradle/caches`, `libs.versions.toml` | 2026-12-11 |
| F5 | Export contents | 45 text files, 45 checksums verified; 16 binary files missing | `extract.py` run | 2026-12-11 |
| F6 | Silent catch blocks in the draft | 55 of 58 | `grep` over `app/src` | 2026-12-11 |
| F7 | System Live Update chip width limit | 96 dp maximum | developer.android.com, progress-centric notifications | 2026-12-11 |
| F8 | Sideload consent for accessibility and notification access | blocked until "Allow restricted settings", Android 13 and later | support.google.com/android/answer/12623953 | 2026-12-11 |
| F9 | App memory target on the phone | 60 MB PSS (assumed target, measure with `dumpsys meminfo`) | design choice, Compose overlay apps of this size | 2026-12-11 |
| F10 | Pixel 9 Pro Android version and cutout geometry | unknown, 0 readings (phone not connected) | `adb devices` returned none | 2026-12-11 |
| F11 | Draft overlay window type | TYPE_APPLICATION_OVERLAY at line 314 | `CapsuleOverlayService.kt` | 2026-12-11 |
| F12 | Pixel 9 Pro screen in dp | 427 × 952 dp (1280 × 2856 px, density 3.0, 495 ppi) | Google Store spec; confirmed by adb `wm size` and `wm density` (480) | 2026-12-11 |
| F13 | Status bar height and cutout on the Pixel 9 Pro | status bar 68 dp (204 px); hole a 98 px circle at (640, 102) px = 32.7 dp, 17.7 to 50.3 dp from the top; Android's bounding box spans 0 to 204 px, so the app reads the cutout path | adb `dumpsys window` and the app's own geometry log, Android 17 | 2026-12-11 |
| F14 | Android 17 Advanced Protection | turns off accessibility for apps without `isAccessibilityTool`; app does not claim it | Android 17 Advanced Protection notes | 2026-12-11 |
| F15 | Android developer verification | enforced 2026-09-30 in 4 countries, global in 2027; `adb install` exempt | Android developer verification page | 2026-12-11 |
| F16 | Codebase after rewrite and two reviews | 47 Kotlin files, 10 test files; first local build 700aee4 on 2026-12-11: compiles, 57 of 57 unit tests pass, lint 0 errors, debug APK 25 MB, release 2.1 MB unsigned | `~/projects/pixel-capsule` | 2026-12-11 |

**Legend**
```mermaid
%%{init: {'theme':'base','themeVariables':{'fontFamily':'Inter, system-ui, sans-serif','fontSize':'14px','primaryColor':'#F4F1EA','primaryBorderColor':'#8A8578','primaryTextColor':'#1F1D1A','lineColor':'#6B665C'}}}%%
flowchart LR
  classDef new fill:#DCEBE4,stroke:#2F6F57,stroke-width:2px;
  classDef exists fill:#F4F1EA,stroke:#8A8578;
  classDef ext fill:#E7EEF0,stroke:#4F6F7A;
  classDef assumed fill:#FFF4DC,stroke:#B7791F,stroke-dasharray:4 3;
  classDef risk fill:#FBE4E1,stroke:#B3392B,stroke-width:2px;
  N["New<br/>built here"]:::new ==>|"critical path"| X["Exists<br/>kept from the draft"]:::exists
  X -->|"normal flow"| E["External<br/>Android or another app"]:::ext
  E -.->|"assumed or optional"| A["Assumed<br/>verify on the Pixel"]:::assumed
  A -->|"boundary"| R["Risk<br/>control named"]:::risk
```
**Reads as:** green is new, grey is kept from the draft, blue-grey is Android or another app, amber is unverified, red is a privileged boundary; the thick arrow is the critical path. Source: `build-sheet.md` §4.1, 2026-12-11.

## 3. Maps

### M1 Goal and cut line: a capsule that reads the phone's real activity
```mermaid
flowchart LR
  classDef new fill:#DCEBE4,stroke:#2F6F57,stroke-width:2px;
  classDef assumed fill:#FFF4DC,stroke:#B7791F,stroke-dasharray:4 3;
  subgraph IN["In v1.0"]
    A["Brian on his Pixel<br/>1 user, sideloaded"]:::new ==>|"glances at the camera hole"| B["Capsule shows now<br/>media, calls, Maps, rides, timers"]:::new
    B ==>|"tap opens app, hold expands"| C["Controls in 1 touch<br/>play, pause, skip, stop"]:::new
    B -->|"kept from the draft"| D["Memos, voice, launcher,<br/>trip speed pill"]:::new
  end
  subgraph OUT["Out of v1.0"]
    E["Play Store listing<br/>needs 12 testers, 14 days"]:::assumed
    F["Lock-screen Live Space<br/>ColorOS 16.1 idea"]:::assumed
  end
  C -.->|"only if strangers ask"| E
  C -.->|"after 30 days of use"| F
```
**Reads as:** v1.0 is one user's phone and one promise, real activity at the camera hole in one touch; the store and the lock screen wait for evidence. Customer: Brian (proof rung: personal use). Source: Brian's request and choices, 2026-12-11.

### M2 Context: who touches it and where the boundary is
```mermaid
flowchart LR
  classDef new fill:#DCEBE4,stroke:#2F6F57,stroke-width:2px;
  classDef ext fill:#E7EEF0,stroke:#4F6F7A;
  classDef risk fill:#FBE4E1,stroke:#B3392B,stroke-width:2px;
  U["Brian<br/>touch and voice"]:::ext ==>|"tap, hold, swipe"| P["Pixel Capsule<br/>no INTERNET, 60 MB (F9)"]:::new
  subgraph SYS["Android grants, Brian consents once"]
    N["Notification stream<br/>ongoing only, allowlist"]:::risk
    M["Media sessions<br/>title, art, controls"]:::risk
  end
  N -->|"posted and removed events"| P
  M -->|"state changes"| P
  A["Other apps<br/>Spotify, Maps, Uber, Bolt, Clock"]:::ext -->|"post ongoing notifications"| N
  G["GitHub Releases<br/>signed APK, SHA-256"]:::ext -.->|"download once per version"| U
```
**Reads as:** the app takes in two privileged streams and touches, and sends nothing out; the only network step is Brian downloading the APK. Source: critic F2, F3 and F8, 2026-12-11.

### M3 Containers and deployment: what runs where, under which ceiling
```mermaid
flowchart TB
  classDef new fill:#DCEBE4,stroke:#2F6F57,stroke-width:2px;
  classDef ext fill:#E7EEF0,stroke:#4F6F7A;
  subgraph PHONE["Pixel 9 Pro · one process · target 60 MB (F9)"]
    AS["CapsuleAccessibilityService<br/>overlay window, no content reading"]:::new
    NL["ActivityListener<br/>notification listener"]:::new
    EN["ActivityEngine<br/>priority bus, 1 s tick only when shown"]:::new
    ST[("DataStore + memos<br/>app-private, backup off")]:::new
    UI["Studio app<br/>setup, look, sources, about"]:::new
  end
  subgraph BUILD["Lenovo and GitHub"]
    LB["Gradle build<br/>-Xmx3g, 3911 MB free (F1)"]:::new
    GA["Actions release job<br/>SHA-pinned, signs APK"]:::ext
  end
  NL ==>|"mapped activities"| EN
  EN ==>|"state flow"| AS
  UI -->|"settings writes"| ST
  EN -->|"reads settings, memos"| ST
  LB -->|"tag v1.0.0 push"| GA
```
**Reads as:** everything at run time is one process on the phone with no network; the build runs on the Lenovo and in CI, never on the VM. Source: Facts F1, F9, 2026-12-11.

### M4 State machine: the capsule's five presentations
```mermaid
stateDiagram-v2
  [*] --> Idle
  Idle --> Compact: activity starts (priority highest wins)
  Compact --> Split: second activity, 2 of up to 4
  Split --> Compact: one activity ends
  Compact --> Expanded: hold 350 ms
  Split --> Expanded: hold 350 ms on either
  Expanded --> Compact: tap outside or 6 s idle
  Compact --> Idle: last activity ends
  Idle --> Bloom: one-off event (charging, ringer, earbuds)
  Bloom --> Idle: after 2 s
  Compact --> Hidden: fullscreen video or game
  Hidden --> Compact: fullscreen ends
```
**Reads as:** six states with every move named; a tap always opens the source app, only a 350 ms hold expands, and fullscreen hides the capsule. Source: critic §8, iOS and ColorOS patterns, 2026-12-11.

### M5 Data: what is stored and how it relates
```mermaid
erDiagram
  SETTINGS ||--o{ SOURCE_RULE : "allows"
  SETTINGS ||--|| GEOMETRY : "fine-tunes"
  SETTINGS ||--o{ VOICE_MEMO : "keeps"
  SETTINGS {
    string theme "auto light dark"
    float font_scale "4 steps"
    bool haptics
  }
  SOURCE_RULE {
    string package PK "e.g. com.spotify.music"
    bool enabled
    int priority "0 to 100"
  }
  GEOMETRY {
    float offset_x_dp "fine-tune only"
    float offset_y_dp
    float scale
  }
  VOICE_MEMO {
    string file PK "app-private m4a"
    int duration_s
    string created "YYYY-MM-DD hh:mm"
  }
```
**Reads as:** four small records, under 1 MB plus memo audio; notification text is never stored, only held in memory while it is on screen. Source: critic F10, 2026-12-11.

### M6 Sequence: each integration with its failure path

**Integration 1: an ongoing notification becomes a capsule**
```mermaid
sequenceDiagram
  autonumber
  participant App as Other app
  participant OS as Android
  participant L as ActivityListener
  participant E as ActivityEngine
  participant C as Capsule overlay
  App->>OS: post ongoing notification (ride, call, timer)
  OS->>L: onNotificationPosted (under 100 ms)
  L->>L: allowlist check, map to activity, drop text after render
  L->>E: upsert activity (key = package + id)
  E->>C: new top state, morph in 400 ms
  App->>OS: cancel notification
  OS->>L: onNotificationRemoved
  L->>E: remove activity, capsule collapses
  Note over L,E: listener disconnected, so Setup shows a red row and the capsule hides that source
```
**Reads as:** the capsule only reflects what the app itself already shows in the shade, keyed so a repost updates rather than duplicates. Source: critic F3, 2026-12-11.

**Integration 2: a release reaches the phone**
```mermaid
sequenceDiagram
  autonumber
  participant B as Brian
  participant G as GitHub Actions
  participant R as Releases page
  participant P as Pixel
  B->>G: push tag v1.0.0
  G->>G: test, lint, build, sign (timeout 20 min)
  G->>R: upload APK and SHA-256
  B->>R: open link on the phone
  R->>P: download about 8 MB APK (assumed)
  P->>P: install, then Allow restricted settings
  Note over G,R: any step fails, so no release is published and the last good APK stays
```
**Reads as:** one tag push gives one signed APK and its checksum; a failed job publishes nothing. Source: Facts F8, 2026-12-11.

### M7 Threat and trust: one row per trust boundary, each with a test
| Boundary | Asset | Attacker | Abuse path | Control | Test |
|---|---|---|---|---|---|
| Notification stream to app | message and OTP text from every app | a bug or a future feature | text stored or logged | allowlist of ongoing notifications only; text held in memory, never written | unit test: store and log contain no notification text |
| Accessibility service | everything on screen | a code change | turning on window-content reading | `canRetrieveWindowContent=false`, events limited to window state | config test fails if the XML changes |
| Other apps to capsule | Brian's trust in the capsule | a hostile app | fake "ride" or "call" notification | capsule shows the real source app icon and opens that app | fixture from an unknown package shows its own icon |
| Voice commands | torch, timers, media | a misheard word | wrong action fired | anchored grammar, 3 s cancel preview | 30-phrase table test |
| Release pipeline | the APK Brian installs | someone with repo write access | swap the APK or the signing key | key only in repo secrets, actions pinned by SHA, SHA-256 published | `check_workflow.py` passes; checksum matches on the phone |
| Device backup | voice memos | anyone with the Google account | memos copied to the cloud | `allowBackup=false` | lint backup rules; adb backup returns nothing |
| Fake call from another app | Brian's money | a malicious app (red team F1) | ongoing "call" with a phishing action | call pill only for 8 listed call apps; app icon and name on every pill | `RedTeamRegressionTest.fakeCallFromUnknownAppIsNotACall` |
| Lock screen | notification text | someone holding the locked phone | read titles in the capsule | private loses text, secret hidden; no expand, no panel; tile waits for unlock | lock the phone during navigation (M11) |
| Signing key in CI | every future update | a compromised Gradle plugin (red team F4) | read the key during the build | build job has no secrets; sign job runs apksigner only, behind a reviewer | `check_workflow.py`; sign job lists no Gradle step |

**Reads as:** six boundaries, each with a control and a test that fails if the control is removed; the two system grants are the largest. Source: critic §5 and §7, 2026-12-11.

### M8 Failure and rollback: what breaks, how we know, how we return
```mermaid
flowchart TD
  classDef risk fill:#FBE4E1,stroke:#B3392B,stroke-width:2px;
  classDef new fill:#DCEBE4,stroke:#2F6F57,stroke-width:2px;
  F1["Grant revoked<br/>accessibility or listener"]:::risk -->|"checked every 5 s while app open"| R1["Setup row turns red<br/>button to the setting"]:::new
  F2["Restricted settings block<br/>first install"]:::risk -->|"detected on first run"| R2["Guided steps<br/>App info, allow, back"]:::new
  F3["Bad release"]:::risk -->|"Brian sees it within 1 day"| R3["Install previous APK<br/>last 2 kept with SHA-256"]:::new
  F4["Overlay crash"]:::risk -->|"service restarts in 1 s"| R4["Diag log entry<br/>Health row shows count"]:::new
  F5["Capsule misplaced<br/>after display-size change"]:::risk -->|"insets change event"| R5["Re-read cutout<br/>re-centre in 1 frame"]:::new
  F6["Advanced Protection on<br/>Android 17 (F14)"]:::risk -->|"enabled but unbound 5 s"| R6["Setup explains it<br/>system chips still work"]:::new
```
**Reads as:** every failure has a detector, a time limit and a way back; a bad release is undone by installing the previous APK, both kept with checksums. Source: critic F6, F7 and F9, 2026-12-11.

### M9 Budget: memory, size and time against their ceilings
| Item | Ceiling | Expected | Source |
|---|---|---|---|
| Phone memory (PSS) | 60 MB | about 45 MB (assumed) | F9 |
| APK size | 15 MB | about 8 MB (assumed) | system fonts, vector icon |
| Battery when idle | 1 % a day | no tick, event-driven | critic F4 |
| Lenovo RAM during build | 3000 MB | Gradle at -Xmx3g | F1 |
| CI release run | 20 min | about 8 min (assumed) | M6 |
| Brian's setup time on the phone | 10 min | 8 steps on one screen | F8 |

**Reads as:** every budget has a ceiling and a measured or assumed figure; the amber assumptions are measured on the Pixel before v1.0.0 ships. Source: Facts F1, F8, F9, 2026-12-11.

### M10 Options and decisions
| Option | Cost | Works at the cutout | Time | Risk | Chosen |
|---|---|---|---|---|---|
| A Keep the draft's floating window | 0 KES | no, below the status bar (F11) | 1 day | core promise fails | no |
| B Accessibility overlay plus notification mirroring (this sheet) | 0 KES | yes | 3 days | two privileged grants, controlled in M7 | **yes** |
| C Rebuild in Expo and React Native (builder default for native) | 0 KES | only with a native module | 5 days | two languages for one small app | no |
| D Use an existing Play Store dynamic-island app | 0 to 500 KES | yes | 0 days | closed code reading every notification | no |

**Reads as:** B is the only option that both works at the camera hole and keeps the code and data in Brian's hands; C costs 2 extra days for no gain because the service must be native anyway. Source: critic F1, builder §2.1.1, 2026-12-11.

### M11 Test map: what proves each acceptance criterion
| Acceptance criterion | Test | Gate | Result |
|---|---|---|---|
| A tap on the pill opens the source app 20 times in 20 | on-device tap test over adb | G2 | passed once (timer opened Clock); 20-in-20 not run |
| Spotify, Maps, Uber, Bolt, Clock and calls each show the right capsule | fixture notifications plus a live check of 6 apps | G2 | Clock passed after the Android 17 MetricStyle fix; other 5 not run |
| Timer still rings after the app is killed | kill mid-timer over adb | G2 | not run |
| No notification text in storage or logs | unit test plus a grep of the Diag log | G0 | passed: the log held only the geometry line |
| Memory under 60 MB PSS with 2 activities | `dumpsys meminfo` after 10 min | G4 | 41 MB PSS, release build, 1 activity, 1 min; 2 activities for 10 min not run |
| A clean clone builds and signs in CI under 20 min | release workflow on a tag | G3 | not run |
| Setup screen gets a fresh install to a working capsule | uninstall, reinstall, follow only the screen | G4 | not run |
| "Made with ❤️ by Brian Gachichio" shows in About, name links to x.com/b_gachichio | UI test | G2 | not run |
| Capsule never covers clock, Wi-Fi, signal or battery at 80 to 130 % size | `GeometryTest` + mock-up check (39 of 39 clear) + phone screenshot | G2 | passed on the Pixel at 130 % text after the cutout-path fix |
| Claude, Claude Duet, Gemini Live and ChatGPT show Listening and Speaking | live check on the Pixel with each app | G2 | not run |
| Lock screen shows no private text | lock during navigation and a call | G0 | passed for a public timer on the always-on display (countdown only, no expand); navigation and a call not run |
| Outside tap, swipe up or 6 s idle folds the card; the card never switches activity under the thumb | on-device gesture test + `UiRulesTest` | G2 | hold expanded and outside tap folded on the Pixel; swipe up and 6 s not run |
| TalkBack reaches Hide, Next and Close as actions | TalkBack walk-through on the Pixel | G2 | not run |
| Animations off in Developer options makes the capsule still, live, with no restart | toggle the scale while an activity runs | G2 | not run |

**Reads as:** fourteen criteria, each tied to one test and one gate; none passes until its test has run on the Pixel or in CI. Source: critic §7, builder §6.1, 2026-12-11.
