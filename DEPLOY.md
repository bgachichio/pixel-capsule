# DEPLOY: Pixel Capsule

Build on the Lenovo, release from GitHub Actions, install on the Pixel 9 Pro. Nothing runs on the VM.

## 1. One-time: toolchain (Lenovo)

```bash
free -m | awk 'NR==2{print "available MB:", $7}'   # builder §3.2: need 3000+ before a Gradle build
```

JDK 17 and Android SDK platform 36 are installed (build sheet F3). The repo has no `gradle-wrapper.jar` yet (the AI Studio export shipped without binaries). Generate it once with any Gradle 8.x on the PATH, then commit it:

```bash
gradle wrapper --gradle-version 9.3.1 --distribution-type bin
./gradlew --version
```

`distributionSha256Sum` is already set for gradle-9.3.1-bin.zip (b266d5ff…, from services.gradle.org, 2026-12-11).

Turn on dependency verification, read the diff, and commit the file (CI refuses to build without it):

```bash
./gradlew --write-verification-metadata sha256 help testDebugUnitTest lintDebug lintRelease assembleDebug assembleRelease
git add gradle/verification-metadata.xml gradle/wrapper/gradle-wrapper.jar
```

## 2. One-time: signing key (Brian, at a terminal)

The key never enters the repo, a prompt or a chat.

```bash
mkdir -p ~/secrets/pixel-capsule && chmod 700 ~/secrets/pixel-capsule
keytool -genkeypair -v -keystore ~/secrets/pixel-capsule/upload.jks -alias capsule -keyalg RSA -keysize 4096 -validity 10000
chmod 600 ~/secrets/pixel-capsule/upload.jks
```

Back up `upload.jks` and its password offline. A lost key means every user must uninstall to update.

## 3. One-time: GitHub secrets (Brian; each prompts for the value, nothing is echoed)

Create the `release` environment first (below). The secrets are **environment** secrets, so only the reviewed sign job can read them; a workflow on any other branch cannot (fresh red team S3).

```bash
base64 -w0 ~/secrets/pixel-capsule/upload.jks | gh secret set CAPSULE_KEYSTORE_B64 --env release -R bgachichio/pixel-capsule
gh secret set CAPSULE_KEYSTORE_PASSWORD --env release -R bgachichio/pixel-capsule
gh secret set CAPSULE_KEY_ALIAS --env release -R bgachichio/pixel-capsule
gh secret set CAPSULE_KEY_PASSWORD --env release -R bgachichio/pixel-capsule
gh secret list -R bgachichio/pixel-capsule          # success: prints nothing (no repository secrets)
```

Create the `release` environment with you as required reviewer and only `v*` tags allowed, so no release is signed without your click:

```bash
ME=$(gh api user --jq .id)
gh api -X PUT repos/bgachichio/pixel-capsule/environments/release --input - <<JSON
{"reviewers":[{"type":"User","id":$ME}],"deployment_branch_policy":{"protected_branches":false,"custom_branch_policies":true}}
JSON
gh api -X POST repos/bgachichio/pixel-capsule/environments/release/deployment-branch-policies -f name='v*' -f type=tag
```

Success: Settings, Environments, release shows you as required reviewer and one tag rule `v*`.

## 4. One-time: Android developer verification

Register a developer account (the free limited-distribution type covers personal sideloading), then register the package `org.gachichio.capsule` and the SHA-256 of the signing certificate:

```bash
keytool -list -v -keystore ~/secrets/pixel-capsule/upload.jks -alias capsule | grep SHA256
```

Until enforcement reaches Kenya, nothing changes; `adb install` stays exempt.

Put the same SHA-256 in README.md, section Install, so a first install can be checked against a value that did not come from the release pipeline (fresh red team S8).

## 5. Release

```bash
./gradlew testDebugUnitTest lintDebug          # local check first
git tag v1.0.0 && git push origin v1.0.0       # the release workflow builds, signs and publishes
```

Approve the `release` environment run in GitHub. Success: a release with `pixel-capsule-v1.0.0.apk` and its `.sha256`.

## 6. Install and verify on the Pixel 9 Pro

USB debugging on, then:

```bash
adb install -r pixel-capsule-v1.0.0.apk
adb shell wm size; adb shell wm density
adb shell dumpsys window | grep -iE "cutout|statusBars" | head
adb logcat -s Capsule | grep geometry
```

Success looks like: `Physical size: 1280x2856`; a top cutout rectangle; the app's own `geometry: measured:` line. Paste the readings into `docs/build-sheet.md` facts F12 and F13. Then run the on-device checks in `docs/build-sheet.md` M11 (each one is listed with what to do and what to see).

## 7. Roll back

Install the previous release's APK over the new one (`adb install -r -d old.apk` allows a downgrade over USB). Or uninstall: `adb uninstall org.gachichio.capsule`.

## 8. Uninstall

Settings, Apps, Pixel Capsule, Uninstall. The app writes only inside its own storage, so nothing remains.

## Deploy log

| Date | Version | Build s | Tests | Notes |
|---|---|---|---|---|
| 2026-12-11 | 0.1.0 debug | 30 (warm), ~180 cold | 57 of 57 pass; lint 0 errors | first local build; OOM at -Xmx3g with lint and two variants together, fixed with 2.5 GB heap and in-process Kotlin; not yet on the phone |
| 2026-12-11 | 0.1.0 debug | 61 | 58 of 58 pass | installed on Pixel 9 Pro (Android 17, API 37) over adb; cutout read from the path (98x98 px at 591,53), not the 0-204 px box; starts with no crash |
| 2026-12-11 | 0.1.0 release (debug key) | ~290 | 61 of 61; lint 0 errors | Android 17 MetricStyle timers read; dead Stop hidden; countdown floors like Android; 41 MB PSS |
