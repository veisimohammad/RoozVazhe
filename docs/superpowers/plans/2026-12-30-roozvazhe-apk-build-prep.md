# RoozVazhe APK Build Preparation Plan

> **Execution:** Inline execution requested by the user. Work only on `apk-build-prep`; do not modify `main`.

**Goal:** Align the Android project with the saved APK checklist, repair the known CI test-runtime mismatch, and produce a verified Debug APK artifact.

**Architecture:** Keep the existing Kotlin/Compose/Room architecture and preserve KSP. Keep CI on Ubuntu latest with Temurin JDK 17. Compile the app against Android SDK 36, while running Robolectric tests at SDK 35 because Robolectric's SDK 36 runtime requires Java 21.

**Tech Stack:** Kotlin, Gradle, Android Gradle Plugin, Jetpack Compose, Room, Robolectric, GitHub Actions.

**Spec:** Saved user workflow “چک‌لیست کامل APK” and RoozVazhe final offline vocabulary app prompt.

## Global Constraints
- Never modify `main`.
- Use Ubuntu latest and Temurin JDK 17 in CI.
- Use compileSdk 36, targetSdk 36, minSdk 26.
- Preserve KSP and Room/Moshi code generation.
- Remove Firebase, Google Services and Secrets Gradle integrations only where unused.
- Keep the app offline; disable Android automatic cloud backup.
- Build Debug APK and upload it only after validation and tests pass.
- Do not invent or change the permanent application ID without a user-approved identifier.

## Review Focus
- Robolectric SDK 36 + JDK 17 incompatibility; verify the tests run on SDK 35.
- Android SDK 36 platform/build-tools availability on GitHub runners.
- Gradle plugin and catalog references after removing unused Google integrations.
- Manifest backup policy remains consistent with the offline-only promise.
- CI triggers on the working branch and uploads exactly the generated Debug APK.

---

### Task 1: Repair Robolectric test runtime compatibility

**Files:**
- Modify: `app/src/test/java/com/example/DatabaseAndBackupTest.kt`
- Modify: `app/src/test/java/com/example/ExampleRobolectricTest.kt`

- [ ] Change Robolectric `@Config(sdk = [36])` to `@Config(sdk = [35])` in both classes.
- [ ] Verify in CI that both Robolectric test classes execute under JDK 17.

### Task 2: Align Android build configuration and remove unused integrations

**Files:**
- Modify: `app/build.gradle.kts`
- Modify: `build.gradle.kts`
- Modify: `gradle/libs.versions.toml`

- [ ] Set compileSdk/targetSdk to 36 and minSdk to 26.
- [ ] Enable R8 minification for Release only.
- [ ] Remove the applied Secrets Gradle plugin and its configuration.
- [ ] Remove unused Google Services plugin and Firebase/Google sign-in catalog entries.
- [ ] Preserve KSP and Room/Moshi compiler configuration.

### Task 3: Enforce offline backup policy

**Files:**
- Modify: `app/src/main/AndroidManifest.xml`

- [ ] Set `android:allowBackup="false"`.
- [ ] Remove Android cloud/device-transfer backup rule references; retain the app's explicit SAF JSON backup feature.

### Task 4: Make CI build the working branch and provide APK artifact

**Files:**
- Modify: `.github/workflows/android-ci.yml`

- [ ] Trigger on push to `main`, `master`, and `apk-build-prep`, plus `workflow_dispatch`.
- [ ] Keep Ubuntu latest and Temurin JDK 17.
- [ ] Install Android SDK platform 36 and build-tools 36.0.0.
- [ ] Validate the bundled vocabulary, run unit/Robolectric tests, assemble Debug APK, and upload the APK artifact.

### Task 5: Verification

- [ ] Inspect the new GitHub Actions run and read its logs.
- [ ] Confirm dataset validation, all tests, and Debug APK assembly succeed.
- [ ] Confirm the artifact exists and report its exact GitHub download location.
- [ ] Leave `main` unchanged; do not merge automatically.
