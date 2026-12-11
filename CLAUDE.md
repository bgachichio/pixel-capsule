# Pixel Capsule: agent notes

Android app, Kotlin + Jetpack Compose, package `org.gachichio.capsule`. Sideloaded; not on Play.

Commands: `./gradlew testDebugUnitTest` (tests) · `./gradlew lintDebug` (lint) · `./gradlew assembleDebug` (debug APK) · `adb install -r app/build/outputs/apk/debug/app-debug.apk` (to the phone) · `./gradlew assembleRelease` (signed, needs the CAPSULE_* env vars from DEPLOY.md).

Rules that hold the design together:
- Never add `android.permission.INTERNET`. CI fails if it appears.
- The accessibility service keeps `canRetrieveWindowContent="false"` and `isAccessibilityTool="false"`. Never claim to be an accessibility tool.
- Notification text is never persisted or logged. `Diag` takes package names and reasons only.
- Time is `SystemClock.elapsedRealtime()` (engine/Clock.kt), never the wall clock, for anything that counts.
- Geometry comes from the phone at run time (WindowMetrics, DisplayCutout). No hard-coded Pixel numbers outside tests.
- Every failure goes through `guarded` or `Diag.warn`; no silent catch.
- Pure logic (mapper, detector, grammar, geometry, ranker) stays free of Android types so it is tested on the JVM.

Copy: Cut taglines, helper text and secondary labels that restate a visible label or a control's name. Keep labels, format hints, errors, units, status and honesty tags, and every accessible name. If a screen needs copy to make sense, fix the layout first.
Decide: When UX, DX and AX pull apart, decide in this order: nothing existing breaks (build, tests, the WCAG floor, the §12 defaults), then the user, then the agent, then the developer. Say which one lost, and why.
