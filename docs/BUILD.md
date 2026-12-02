# Build

## Toolchain as configured

| Component | Version |
| --- | --- |
| JDK for Gradle | 17 (`/usr/lib/jvm/java-17-openjdk-amd64`) |
| Gradle | 8.9 (wrapper) |
| Android Gradle Plugin | 8.7.3 |
| Kotlin | 2.0.21 |
| KSP | 2.0.21-1.0.28 |
| compileSdk / targetSdk | 35 |
| minSdk | 26 |
| Compose BOM | 2024.12.01 |
| Android Studio | 2026.2.2 Patch 3 (uses its bundled JBR 25 to run the IDE) |

The project pins `org.gradle.java.home=/usr/lib/jvm/java-17-openjdk-amd64` in `gradle.properties`, so Gradle does not silently switch to the Studio JBR or auto-download another JDK. `.gradle/config.properties` sets the same value for Studio's `#GRADLE_LOCAL_JAVA_HOME` Gradle JDK option.

> The IDE **runtime** JDK (Java 25 JBR) and the **build** JDK (17) are intentionally different. Android Studio 2026.2 refuses to start on Java 17, while AGP 8.7 builds are validated on JDK 17.

## Prerequisites

- Linux x86_64 (tested on Ubuntu 24.04) or macOS/Windows equivalents.
- JDK 17 installed. Verify:

  ```bash
  /usr/lib/jvm/java-17-openjdk-amd64/bin/java -version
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
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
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
- `release` is currently unminified/unsigned (no signing config is committed). For a distributable build, create a keystore and add a `signingConfigs` block; never commit credentials.
- `proguard-rules.pro` is present and release minification is off by default, so no keep rules are required for this build.

## Android Studio setup

1. Launch with the bundled runtime:

   ```bash
   ~/opt/android-studio/bin/studio.sh /home/hornet/trackflow &
   ```

2. If Studio opens a Gradle sync warning about the JDK:
   - **Settings → Build, Execution, Deployment → Build Tools → Gradle**
   - **Gradle JDK** → `17` (or `#GRADLE_LOCAL_JAVA_HOME`, which resolves to JDK 17 via `.gradle/config.properties`).
3. Do not set **Gradle JDK** to the embedded JBR (25) — AGP 8.7 is not validated against it.
4. The Android SDK location should resolve automatically from `local.properties`.

Studio may auto-provision a JDK under `~/.jdks` (for example `jbr-21.0.11`) when it first syncs. With the settings above that JDK is not used for this project and can be removed after switching the Gradle JDK to 17 (Studio re-creates it only if its own setting still points at it).

## Clean builds and caches

- `./gradlew clean` deletes `app/build` but keeps the Gradle/Android caches.
- If dependency resolution misbehaves: `./gradlew --stop`, then delete `~/.gradle/caches/modules-2/files-2.1` only as a last resort.
- Build outputs are in `.gitignore`.

## Offline builds

The first build needs network access for Gradle, AGP, Compose, Room, WorkManager, OkHttp, Coil and Kotlin Serialization artifacts. After that, `--offline` works if nothing changed. The Android SDK platform/build-tools must already be installed.

## Reproducing CI

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
export ANDROID_HOME=$HOME/Android/Sdk
./gradlew --no-daemon clean test lint assembleDebug
```

`lint` is configured with `abortOnError = true`, so lint errors (not warnings) fail the build.

## Known environment notes

- The Gradle wrapper downloads `gradle-8.9-bin.zip` on first use. If the network blocks it, place the distribution in `~/.gradle/wrapper/dists/gradle-8.9-bin/<hash>/` and create the `.ok` marker, or run a locally installed Gradle 8.9.
- Gradle 8.9 supports up to Java 22; do not build with Java 25.
