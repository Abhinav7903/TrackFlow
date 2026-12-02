# TrackFlow

TrackFlow is a local-first Android app that turns the music you actually play into a clean listening history and, optionally, a JSON document published to a GitHub repository you own.

It supports **exactly three providers**, chosen explicitly by you:

| Provider | Package |
| --- | --- |
| Spotify | `com.spotify.music` |
| Apple Music | `com.apple.android.music` |
| YouTube Music | `com.google.android.apps.youtube.music` |

Nothing else is monitored. TrackFlow is not a generic "media app" tracker, it does not scrape private APIs, and it does not need developer API keys, accounts or cookies.

---

## What it does

1. Reads playback metadata from the **one** provider you select, through Android's `NotificationListenerService` and `MediaSessionManager`.
2. Writes every real play to a local Room database **immediately**, before any network call.
3. Deduplicates repeated notifications so a single listen produces a single history entry.
4. Optionally publishes a valid JSON document to GitHub: `<owner>/<repo>` at a configurable branch and path.
5. Batches syncs at 5, 15, 30 or 60 minutes, on track changes, or only when you tap **Sync now**.
6. Never creates an empty commit and never loses an unsynced play.

## What it does not do

- It does not record other apps' media, system sounds, browsers or "any media session".
- It does not pretend a provider is connected because the app is installed. Status is derived from real permission + real metadata.
- It does not require Spotify/Apple/YouTube developer credentials.
- It does not store your GitHub token in plaintext or in the JSON document.
- It does not claim to have been tested on a physical device — see [Verification status](#verification-status).

---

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

Architecture, guarantees and the sync state machine are described in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Quick start

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
export ANDROID_HOME=$HOME/Android/Sdk
./gradlew clean test lint assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

Full build instructions, including the Android SDK package list and Android Studio notes, are in [docs/BUILD.md](docs/BUILD.md).

## First run

1. Open **Providers** and pick Spotify, Apple Music or YouTube Music.
2. Grant **Notification access** (Settings → Notification access → TrackFlow).
3. Play a track in the provider. The dashboard turns to *Listening live* and the play appears in History.
4. Optionally open **Integrations**, paste a GitHub token with Contents read/write, validate, and save.

Guides: [providers](docs/PROVIDERS.md) · [GitHub setup](docs/GITHUB_SETUP.md) · [permissions](docs/PERMISSIONS.md) · [JSON schema](docs/JSON_SCHEMA.md) · [troubleshooting](docs/TROUBLESHOOTING.md).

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

Schema: [`docs/trackflow.schema.json`](docs/trackflow.schema.json) · sample: [`docs/sample-trackflow.json`](docs/sample-trackflow.json).

## Verification status

Verified on this machine by the Gradle build:

- `./gradlew test` — JVM unit tests for provider resolution, playback state machine, document serialization/merging and timestamp formatting.
- `./gradlew lint` and `./gradlew assembleDebug` — see [docs/BUILD.md](docs/BUILD.md).

**Not** verified here: real playback capture on a physical phone or emulator, and real GitHub writes (both require a device/account). Those integrations are marked *device-required* in the docs and must be exercised manually — the app never fabricates them.

## Security

- GitHub token: AES-256-GCM with a non-exportable Android Keystore key.
- Token excluded from Android backup and device-to-device transfer.
- Token only sent in the `Authorization` header over HTTPS; never logged, never in JSON, never in crash messages.
- No analytics, no ads, no third-party SDKs.

See [docs/PERMISSIONS.md](docs/PERMISSIONS.md) for the full data-handling table.

## License

Provided as-is for personal use. Provider names and marks belong to their owners; TrackFlow is not affiliated with Spotify, Apple or Google.
