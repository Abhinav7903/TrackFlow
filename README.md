# TrackFlow

[![Android Build](https://github.com/Abhinav7903/TrackFlow/actions/workflows/android.yml/badge.svg?branch=main)](https://github.com/Abhinav7903/TrackFlow/actions/workflows/android.yml)
![Platform](https://img.shields.io/badge/platform-Android%20%7C%20iOS%20coming%20soon-3DDC84?logo=android&logoColor=white)
![minSdk](https://img.shields.io/badge/minSdk-26-blue)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)

TrackFlow is a **local-first Android app** that turns the music you actually play into a clean listening history — and, optionally, publishes it as a JSON document to a GitHub repository you own.

> 📱 **iOS is coming soon.** TrackFlow is Android-first today; an iOS version is planned and will be published in this repository.

It monitors **exactly three providers**, chosen explicitly by you. Nothing else is watched, and no Spotify/Apple/YouTube developer credentials, accounts, cookies or API keys are required.

## Why I built this

I listen to music on **Apple Music**, and I wanted whatever I am listening to right now to appear on my personal portfolio — [abhinav7903.github.io/Portfolio](https://abhinav7903.github.io/Portfolio) — without updating it by hand or giving a third-party service my account details. TrackFlow records those plays on-device and publishes a small JSON file that I own and control, which the portfolio reads. That is the whole idea: **my listening history, on my site, under my control.**

Apple Music does not expose a public “what is playing right now” endpoint. Its official API needs a MusicKit developer token, user authorisation and an Apple Developer licence — and even then it is not a live now-playing feed from the Android app. TrackFlow avoids that entirely: it reads the media session Android already exposes on **your own device**, so no Apple Music licence, developer account, login, cookie or API key is required.

---

## Contents

- [Why I built this](#why-i-built-this)
- [Features](#features)
- [Supported providers](#supported-providers)
- [Screens](#screens)
- [Requirements](#requirements)
- [Build & run](#build--run)
- [Download APKs from GitHub](#download-apks-from-github)
- [iOS and Android builds](#ios-and-android-builds)
- [First run](#first-run)
- [GitHub sync](#github-sync)
- [Published JSON](#published-json)
- [Project layout](#project-layout)
- [How it works](#how-it-works)
- [Permissions & privacy](#permissions--privacy)
- [Testing](#testing)
- [Documentation](#documentation)
- [Troubleshooting](#troubleshooting)
- [Limitations](#limitations)

---

## Features

- **Real playback capture** via Android's `NotificationListenerService` + `MediaSessionManager`, filtered to the single provider you select.
- **Local-first recording** — every play is written to a Room database immediately, before any network call. Offline plays are never lost.
- **Smart deduplication** — notification refreshes, pauses, resumes and metadata jitter do not create duplicate history entries.
- **Optional GitHub publishing** — a valid, versioned JSON document written through the GitHub Contents API to a branch and path you choose.
- **Safe sync engine** — no empty commits, correct SHA handling, conflict retries with backoff, a database-backed worker lock, and no lost plays.
- **Flexible scheduling** — 5 / 15 / 30 / 60-minute intervals, sync on track change (debounced), or manual-only.
- **Private by design** — the GitHub token is encrypted with a non-exportable Android Keystore key, excluded from backups, and never logged or written to the document.
- **Modern UI** — Jetpack Compose + Material 3, dark-first theme, bottom navigation, provider status, history search and a sync dashboard.

## Supported providers

| Provider | Package |
| --- | --- |
| Spotify | `com.spotify.music` |
| Apple Music | `com.apple.android.music` |
| YouTube Music | `com.google.android.apps.youtube.music` |

Package matching is exact and case-sensitive. Any other app — browsers, radio, podcasts, system sounds — is ignored without being parsed.

## Screens

| Screen | Purpose |
| --- | --- |
| Splash | Brand transition, restores state |
| Onboarding | Three-step introduction, skippable |
| Dashboard | Now playing, permission state, sync overview, recent plays |
| Provider selection | Explicit provider choice, install + permission status |
| Recently played | Full searchable local history |
| GitHub integration | Repo/branch/path/token form, validation results, sync panel |
| GitHub token guide | Fine-grained and classic token instructions |
| Settings | Provider, permissions, sync interval/mode, history limit, theme, local data |

Bottom navigation: **Home · History · Integrations · Settings**.

---

## Requirements

| Component | Version |
| --- | --- |
| Android | 8.0 Oreo (API 26) or newer |
| JDK for Gradle | **21**, full JDK with `jlink` (Gradle 8.9 supports Java 17–22) |
| Android SDK | Platform 35, Build-Tools 35.0.0, Platform-Tools |
| Gradle | 8.9 (wrapper included) |
| Android Gradle Plugin | 8.7.3 |
| Kotlin | 2.0.21 |

The Android SDK location is read from `local.properties` (machine-specific, git-ignored) or `ANDROID_HOME`.

## Build & run

```bash
git clone git@github-personal:Abhinav7903/TrackFlow.git
cd TrackFlow

export JAVA_HOME="$HOME/.jdks/jbr-21.0.11"   # any full JDK 21 with bin/jlink
export ANDROID_HOME=$HOME/Android/Sdk

./gradlew clean test lint assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`

Install on a device or emulator:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Or open the project in Android Studio and press **Run**. Full SDK package list, signing notes and Studio setup are in [docs/BUILD.md](docs/BUILD.md).

### Release build

```bash
./gradlew assembleRelease   # app/build/outputs/apk/release/
```

The release build is minified and shrunk but **unsigned** — the repo never commits a keystore. Add a `signingConfigs` block with your own keystore to produce an installable release APK.

### Build in Android Studio (step by step)

1. **Install a full JDK 21** (must contain `bin/jlink`). Temurin 21, JetBrains Runtime 21 or Android Studio's downloadable JDK 21 all work. A JRE-only package will fail with `jlink executable ... does not exist`.
2. **Install Android Studio** (2024.2 or newer). Open **SDK Manager** (⚙ → *SDK Manager*) and install:
   - *SDK Platforms* → **Android 15 (API 35)**
   - *SDK Tools* → **Android SDK Build-Tools 35.0.0**, **Android SDK Platform-Tools**, **Android SDK Command-line Tools** (recommended)
3. **Open the project**: *File → Open…* → select the repository **root folder** (the one containing `settings.gradle.kts` and `gradlew`), not the `app/` folder.
4. **Point Gradle at JDK 21**: *File → Settings* (Linux/Windows) or *Android Studio → Settings* (macOS) → **Build, Execution, Deployment → Build Tools → Gradle** → **Gradle JDK** → choose **JDK 21**. Do **not** pick the embedded JBR 25 — Gradle 8.9 does not support Java 25.
5. **Check the SDK path**: the project creates a git-ignored `local.properties` automatically. If it does not, *Settings → Languages & Frameworks → Android SDK* → set **Android SDK Location**, or create the file:
   ```properties
   sdk.dir=/home/<you>/Android/Sdk
   ```
6. **Sync Gradle**: click **Sync Project with Gradle Files** (the elephant icon). Wait until it says *Gradle sync finished*. The first sync downloads Gradle 8.9 + AGP/Compose/Room dependencies.
7. **Run on a device**: connect a phone with USB debugging enabled (or start an emulator with API 26+), pick it in the device dropdown, and press **Run ▶**.
8. **Build an APK**: *Build → Build Bundle(s) / APK(s) → Build APK(s)*. The APK lands in `app/build/outputs/apk/debug/`; Studio shows a **locate** link.
9. **Build a signed release APK** (optional): *Build → Generate Signed Bundle / APK… → APK* → create or select your keystore → choose `release` → **Finish**. Keep the keystore and passwords out of Git.

If the sync fails, verify items 1, 4 and 5 first; the most common causes are a JRE-only JDK 21, the embedded JBR 25 selected as the Gradle JDK, or a missing SDK Platform 35. Full troubleshooting is in [docs/BUILD.md](docs/BUILD.md).

## Download APKs from GitHub

Every push and pull request runs [`.github/workflows/android.yml`](.github/workflows/android.yml) on GitHub Actions (unit tests + Android lint + debug/release builds on JDK 21). You do **not** need a local Android SDK to get a build:

1. Open the **Actions** tab → **Android Build** → pick a run.
2. Download an artifact:
   - `trackflow-debug-apk` — **installable** (signed with the debug key).
   - `trackflow-release-unsigned-apk` — verification build; sign it with your own keystore before installing.
   - `unit-test-report` — JVM test results.
3. Unzip and install the APK:

```bash
adb install -r app-debug.apk
```

To publish a versioned download, push a tag:

```bash
git tag v1.0.0
git push origin v1.0.0
```

The workflow then creates a GitHub **Release** with both APKs attached.

## iOS and Android builds

| Platform | Buildable from this repo? | Notes |
| --- | --- | --- |
| **Android** | ✅ Yes | Built locally and by GitHub Actions (`ubuntu-latest` + JDK 21). Artifacts and tagged releases contain APKs. |
| **iOS** | ❌ No | There is no iOS/Xcode target. The app is written against Android SDK APIs (Compose, Room, WorkManager, `NotificationListenerService`, `MediaSessionManager`). |

GitHub Actions cannot produce an iOS app from this codebase, and iOS notifications/media-session APIs are a different platform with no equivalent to `NotificationListenerService`. An iOS version would require a separate Swift/Xcode project (which *can* be built on a macOS runner) or a Kotlin Multiplatform rewrite with platform-specific capture. The shared, pure logic (document model, dedupe state machine) is the only part that could be reused directly.

> 🚧 **An iOS version will be published soon.** It is in progress; this repository will announce the first iOS build via a GitHub Release.

---

## First run

1. Open **Providers** and pick Spotify, Apple Music or YouTube Music.
2. Grant **Notification access** (Settings → Notification access → TrackFlow).
3. Play a track in the provider. The dashboard switches to *Listening live* and the play appears in **History**.
4. Optionally open **Integrations**, paste a GitHub token with **Contents: Read and write**, validate, and save.

Detailed guides: [providers](docs/PROVIDERS.md) · [permissions](docs/PERMISSIONS.md) · [GitHub setup](docs/GITHUB_SETUP.md) · [troubleshooting](docs/TROUBLESHOOTING.md).

## GitHub sync

TrackFlow publishes to **your** repository using a personal access token (PAT). No GitHub App or OAuth server is involved.

Minimum token permission: **Contents: Read and write** on that one repository (fine-grained token recommended). Default destination:

```
owner:   your-github-username
repo:    listening-data
branch:  main
path:    music/track.json
```

Behavior:

- **No empty commits** — identical content produces no commit; a changed `last_updated` alone does not count.
- **Correct SHA** — existing file SHAs are sent on update; concurrent edits become conflicts + retries, never blind overwrites.
- **No lost plays** — only the exact snapshot IDs that uploaded successfully are marked synced.
- **Bounded history** — the history limit (default 100) trims the published list; unsynced plays are always included.
- **Batched commits** — default 15 minutes; 5/30/60 also available, or sync on track change, or manual only.

Full instructions, token scopes and the validation flow are in [docs/GITHUB_SETUP.md](docs/GITHUB_SETUP.md).

## Published JSON

```json
{
  "schema_version": 1,
  "last_updated": "2026-12-01T09:30:00.000Z",
  "provider": "spotify",
  "currently_playing": {
    "title": "Midnight City",
    "artist": "M83",
    "album": "Hurry Up, We're Dreaming",
    "is_playing": true,
    "started_at": "2026-12-01T09:28:41.512Z",
    "duration_ms": 243000
  },
  "recently_played": [
    {
      "title": "Midnight City",
      "artist": "M83",
      "album": "Hurry Up, We're Dreaming",
      "artwork": "https://i.scdn.co/image/ab67616d0000b273example",
      "provider": "spotify",
      "played_at": "2026-12-01T09:28:41.512Z"
    }
  ]
}
```

Schema: [`docs/trackflow.schema.json`](docs/trackflow.schema.json) · sample: [`docs/sample-trackflow.json`](docs/sample-trackflow.json) · field reference: [docs/JSON_SCHEMA.md](docs/JSON_SCHEMA.md).

When a provider exposes only a local bitmap instead of a public image URL, TrackFlow uploads the cached cover to `<json-dir>/artwork/<sha>.<ext>` in the same repository and puts its `raw.githubusercontent.com` URL in `artwork`. The repository must be public for the image to load in a browser.

---

## Project layout

```
app/src/main/java/com/trackflow/app
├── core/        MusicProvider, SyncPreferences, TimeFormat
├── data/        Room entities/DAOs, DataStore settings, Keystore token store,
│                repositories, artwork store
├── provider/    MediaSession extraction, provider adapters, playback reducer
├── service/     NotificationListenerService implementation
├── sync/        JSON document model, GitHub client, sync engine/scheduler/worker
├── ui/          Compose theme, components, screens, ViewModels, navigation
└── di/          Manual dependency container
```

```
.github/workflows/android.yml   CI: unit tests + debug/release APKs + tagged releases
docs/                           architecture, build, providers, permissions, JSON schema
gradle/                         version catalog and Gradle wrapper
```

## How it works

```
provider media session
        │
        ▼
NotificationListenerService  ── filters to the one selected package
        │
        ▼
MediaSessionExtractor        ── title/artist/album/artwork/position
        │
        ▼
PlaybackReducer              ── state machine + dedupe (pure, tested)
        │
        ▼
PlaybackRepository           ── the only Room writer
        │
        ├──► Room: track_events / now_playing        (always, offline-safe)
        └──► SyncScheduler ── optional, debounced, best effort
                                    │
                                    ▼
                              SyncWorker (WorkManager)
                                    │
                                    ▼
                              SyncEngine ── lock, merge, idempotent PUT
                                    │
                                    ▼
                              GitHub Contents API
```

Every stage is one-directional. Recording never awaits the network; a failed GitHub request cannot block or roll back a local play. Track identity is `provider + normalized(title) + normalized(artist) + normalized(album)`, so metadata jitter does not create duplicates. A full description of the sync state machine and guarantees is in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Permissions & privacy

| Permission / data | Why |
| --- | --- |
| Notification access (`BIND_NOTIFICATION_LISTENER_SERVICE`) | Read media-session metadata from the selected provider only |
| Internet | Optional GitHub sync over HTTPS |
| Run at startup / background work | Resume sync scheduling after reboot |
| Local database | Listening history stays on the device until you publish it |
| GitHub token | Encrypted with AES-256-GCM in the Android Keystore; never exported |

- No analytics, no ads, no third-party SDKs, no scraping, no private APIs.
- The token is sent only in the `Authorization` header over HTTPS, never logged, never placed in the JSON document or crash messages.
- History is never uploaded anywhere except the repository you configure.
- The token is excluded from Android backup and device-to-device transfer.

Full data-handling table: [docs/PERMISSIONS.md](docs/PERMISSIONS.md).

## Testing

```bash
./gradlew test          # JVM unit tests
./gradlew lint          # Android lint (abortOnError = true)
```

JVM tests cover the logic where correctness lives: provider resolution, provider status (no false "connected"), the playback reducer (new play, refresh, pause/resume, track/provider change, blanks, stop), and document serialization/merge/content-equality/round-trip.

**Verified by the Gradle build:** `test`, `lint`, `assembleDebug`, `assembleRelease`.
**Not verified in CI or here:** real playback capture on a physical phone, and real GitHub writes — both need a device and an account, and are marked *device-required*. TrackFlow never fabricates these states.

## Documentation

| Document | Contents |
| --- | --- |
| [ARCHITECTURE.md](docs/ARCHITECTURE.md) | Pipeline, package boundaries, sync guarantees, persistence, testing |
| [BUILD.md](docs/BUILD.md) | Toolchain, SDK packages, build commands, signing, Android Studio, CI |
| [PROVIDERS.md](docs/PROVIDERS.md) | The three providers and how each is detected |
| [PERMISSIONS.md](docs/PERMISSIONS.md) | Permission and data-flow table |
| [GITHUB_SETUP.md](docs/GITHUB_SETUP.md) | Token creation, validation, sync behavior, errors |
| [JSON_SCHEMA.md](docs/JSON_SCHEMA.md) | Published document fields and merge rules |
| [TROUBLESHOOTING.md](docs/TROUBLESHOOTING.md) | Common issues and fixes |

## Troubleshooting

| Symptom | Fix |
| --- | --- |
| Dashboard stays idle after playing | Confirm the selected provider is the one playing, notification access is granted, and the track is not paused |
| `401` from GitHub | Token expired, revoked or mistyped — create a new one |
| `404` repository not found | Check owner/repo spelling and token access |
| `403` no write | Grant **Contents: Read and write** |
| Build fails with an unsupported JDK | Use a full JDK 21 (`$HOME/.jdks/jbr-21.0.11` or Temurin 21); Gradle 8.9 does not support Java 25 |
| Gradle cannot find the Android SDK | Set `sdk.dir` in `local.properties` or export `ANDROID_HOME` |

More: [docs/TROUBLESHOOTING.md](docs/TROUBLESHOOTING.md).

## Limitations

- **Android first, iOS coming soon.** There is no iOS target yet; an iOS version is planned and will be published soon. See [iOS and Android builds](#ios-and-android-builds).
- Exactly three providers are supported by design — this is not a generic media tracker.
- Release APKs from CI are unsigned until you add your own keystore.
- Real device capture and live GitHub writes require manual verification.

## License

Provided as-is for personal use. Provider names and marks belong to their owners; TrackFlow is not affiliated with Spotify, Apple or Google.
