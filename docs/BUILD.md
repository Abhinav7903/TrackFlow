# Build

## Toolchain as configured

| Component | Version |
| --- | --- |
| JDK for Gradle | 21 (`/usr/lib/jvm/java-21-openjdk-amd64`) |
| Gradle | 8.9 (wrapper) |
| Android Gradle Plugin | 8.7.3 |
| Kotlin | 2.0.21 |
| KSP | 2.0.21-1.0.28 |
| compileSdk / targetSdk | 35 |
| minSdk | 26 |
| Compose BOM | 2024.12.01 |
| Android Studio | 2026.2.2 Patch 3 (uses its bundled JBR 25 to run the IDE) |

`gradle.properties` does not hard-code a JDK path, so the build uses whatever JDK 21+ Gradle is launched with (`JAVA_HOME`, the Android Studio Gradle JDK, or the JDK selected by CI). That keeps the same file working locally and on GitHub Actions.

> Use JDK 21 for the build. Gradle 8.9 supports Java 21 (and up to Java 22); do not build with the Studio JBR 25.

## Prerequisites

- Linux x86_64 (tested on Ubuntu 24.04) or macOS/Windows equivalents.
- A **full JDK 21** installed (not a JRE-only package). AGP's `JdkImageTransform` needs `bin/jlink`; distributions such as Temurin 21 and JetBrains Runtime 21 include it. Verify:

  ```bash
  $JAVA_HOME/bin/java -version
  $JAVA_HOME/bin/jlink --version
  ```

- Android SDK with:
  - Platform 35
  - Build-Tools 35.0.0 (34.0.0 also works if 35 is unavailable)
  - Platform-Tools
  - Licenses accepted (`sdkmanager --licenses`)

Example SDK location: `$HOME/Android/Sdk`. `local.properties` contains:

```properties
sdk.dir=/home/<user>/Android/Sdk
```

`local.properties` is machine-specific and git-ignored.

## Commands

```bash
cd /home/hornet/trackflow
export JAVA_HOME="$HOME/.jdks/jbr-21.0.11"   # any full JDK 21 with bin/jlink
export ANDROID_HOME=$HOME/Android/Sdk

./gradlew clean
./gradlew test          # JVM unit tests
./gradlew lint          # Android lint
./gradlew assembleDebug # debug APK
```

Or in one pass:

```bash
./gradlew clean test lint assembleDebug
```

### Expected artifacts

| Artifact | Path |
| --- | --- |
| Debug APK | `app/build/outputs/apk/debug/app-debug.apk` |
| Unit test report | `app/build/reports/tests/testDebugUnitTest/index.html` |
| Lint report | `app/build/reports/lint-results-debug.html` |
| Lint XML | `app/build/reports/lint-results-debug.xml` |

## Install on a device

```bash
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Or open the project in Android Studio and press **Run**.

On first launch, select a provider and grant notification access, otherwise TrackFlow will stay idle by design.

## Build variants and signing

- Only `debug` and `release` build types exist; no product flavors.
- `release` is minified/shrunk by default (`isMinifyEnabled = true`, `isShrinkResources = true`) and unsigned (no signing config is committed). For a distributable build, create a keystore and add a `signingConfigs` block; never commit credentials.
- `proguard-rules.pro` is present and only needs additions if minification strips something at runtime.

## Android Studio setup

1. Install **Android Studio** and launch it (on this machine: `~/opt/android-studio/bin/studio.sh`).
2. In **SDK Manager** install *Android 15 (API 35)*, *Build-Tools 35.0.0*, *Platform-Tools* and the *Command-line Tools*.
3. **File → Open…** and select the repository root (the folder with `settings.gradle.kts`), not `app/`.
4. **Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK** → choose a **full JDK 21**.
5. Do **not** set **Gradle JDK** to the embedded JBR (25) — Gradle 8.9 does not support Java 25.
6. Confirm the **Android SDK Location** in *Settings → Languages & Frameworks → Android SDK*; it is also stored in the git-ignored `local.properties`.
7. Click **Sync Project with Gradle Files** and wait for *Gradle sync finished*.
8. Press **Run ▶** with a device or emulator (API 26+).
9. To build an APK: **Build → Build Bundle(s) / APK(s) → Build APK(s)** → output in `app/build/outputs/apk/debug/`.
10. For a signed release: **Build → Generate Signed Bundle / APK… → APK**, create/select a keystore, pick the `release` variant.

Studio may auto-provision a JDK under `~/.jdks` (for example `jbr-21.0.11`) when it first syncs. That JDK is fine for the IDE **and** for Gradle as long as it is a full JDK 21 with `bin/jlink`.

## Clean builds and caches

- `./gradlew clean` deletes `app/build` but keeps the Gradle/Android caches.
- If dependency resolution misbehaves: `./gradlew --stop`, then delete `~/.gradle/caches/modules-2/files-2.1` only as a last resort.
- Build outputs are in `.gitignore`.

## Offline builds

The first build needs network access for Gradle, AGP, Compose, Room, WorkManager, OkHttp, Coil and Kotlin Serialization artifacts. After that, `--offline` works if nothing changed. The Android SDK platform/build-tools must already be installed.

## Reproducing CI

Local equivalent of the GitHub Actions job:

```bash
export JAVA_HOME="$HOME/.jdks/jbr-21.0.11"   # any full JDK 21 with bin/jlink
export ANDROID_HOME=$HOME/Android/Sdk
./gradlew --no-daemon testDebugUnitTest assembleDebug assembleRelease
```

`lint` is configured with `abortOnError = true`, so lint errors (not warnings) fail a lint run.

The CI matrix is Android-only: GitHub Actions cannot build iOS from this repository because it has no iOS/Xcode target. See `.github/workflows/android.yml`.

This repository uses Git's **SHA-256 object format**. `git clone` handles it automatically, but `actions/checkout` runs `git init` (SHA-1 by default) before fetching, which fails on a SHA-256 remote with `couldn't find remote ref <sha>`. The workflow therefore sets `GIT_DEFAULT_HASH: sha256`; keep that variable if you copy the workflow elsewhere.

## Known environment notes

- The Gradle wrapper downloads `gradle-8.9-bin.zip` on first use. If the network blocks it, place the distribution in `~/.gradle/wrapper/dists/gradle-8.9-bin/<hash>/` and create the `.ok` marker, or run a locally installed Gradle 8.9.
- Gradle 8.9 supports up to Java 22; do not build with Java 25.
- If the build fails with `jlink executable ... does not exist`, the selected JDK is a JRE-only install (for example Ubuntu's `openjdk-21-jre`). Install a full JDK 21 (`openjdk-21-jdk`, Temurin or JBR) and point `JAVA_HOME` at it.
