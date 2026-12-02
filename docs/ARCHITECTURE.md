# Architecture

TrackFlow is a single-module Android app (`:app`) written in Kotlin, using Jetpack Compose, Material 3, Room, DataStore, WorkManager, OkHttp and Kotlin Serialization. Dependency injection is manual (`AppContainer`) — no Hilt, no reflection-based DI.

The design goal is a **strict local-first pipeline**:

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

Every stage is one-directional. Recording never awaits a network call; a failed GitHub request cannot prevent or roll back a local play.

## Package boundaries

| Package | Responsibility | Must not |
| --- | --- | --- |
| `core` | Provider enum/status resolver, sync preference enums, time formatting | Touch Android UI or network |
| `data.local` | Room entities, DAOs, database | Contain business rules |
| `data.prefs` | DataStore settings, GitHub config model | Hold the token (token lives in Keystore store) |
| `data.security` | Keystore AES/GCM token store | Fall back to plaintext |
| `data.repository` | Playback writes, history queries, provider health, notification access | Perform GitHub calls |
| `provider` | Media session extraction, adapter per provider, playback state machine | Write to Room |
| `service` | `NotificationListenerService` wiring | Parse unselected packages |
| `sync` | Document model/builder, GitHub client, engine, scheduler, worker | Write playback history |
| `ui` | Compose screens, ViewModels, navigation, theme | Call OkHttp or DAOs directly (goes through container/repositories) |
| `di` | `AppContainer` singleton graph | Contain UI logic |

## Recording pipeline

1. `TrackFlowNotificationListener` receives `onNotificationPosted`.
2. The package name is matched **exactly** against `MusicProvider.packageNames`. Anything else returns immediately; the notification is never parsed.
3. `MediaSessionExtractor` reads the provider's `MediaSession` token from the notification's extras and pulls metadata + playback state (with provider-specific fallbacks in `provider/PlaybackProvider.kt`).
4. `PlaybackReducer` (a pure function) decides:
   - new track while playing → new play event,
   - same track refresh → no event, no timestamp change,
   - pause/resume → state change only,
   - track first observed while paused → counted when it actually starts,
   - real stop → clears `now_playing`.
5. `PlaybackRepository` writes the event and now-playing snapshot in one Room transaction, then asks `SyncScheduler` whether an immediate sync is warranted (only if enabled and debounced).

Track identity is `provider + normalized(title) + normalized(artist) + normalized(album)`. Normalization trims, collapses whitespace and lowercases, so metadata jitter does not create duplicates.

## Sync engine guarantees

`SyncEngine` is the only class allowed to call `putFile`.

| Guarantee | Mechanism |
| --- | --- |
| No overlapping workers | Database-backed lock row (`acquireLock`) with a 10-minute stale timeout and owner UUID released in `finally` |
| No lost plays | Sync always snapshots pending rows first; only those exact IDs are marked synced after success |
| No newer state overwritten by older | A worker marks only its own snapshot IDs; a revision check triggers a follow-up sync when history changed mid-flight |
| No empty commits | The merged document's semantic content (`MusicContent`) is compared with the remote; equal content performs no PUT |
| `last_updated` changes alone never commit | `MusicContent` excludes `last_updated`; a render timestamp alone is not a change |
| Correct SHA handling | Existing file SHA is read from the Contents API and sent on update; missing SHA is a hard error rather than a blind overwrite |
| Retry with backoff | `GitHubException.retryable` + exponential backoff capped at 1h, rate-limit reset honoured |
| Token safety | Token only in `Authorization` header; error messages never echo it |

Trigger labels (`scheduled`, `manual`, `event`, `retry`, `follow-up`) are used in commit messages and the sync dashboard.

## Scheduling

WorkManager's minimum periodic interval is 15 minutes, while the product requires 5-minute options. TrackFlow therefore uses **one-time work that reschedules itself**:

- `SyncScheduler` enqueues unique work by name (`trackflow-sync`) with `ExistingWorkPolicy.KEEP`/`REPLACE` as appropriate.
- After each run the worker schedules the next eligible run according to the chosen interval and mode.
- `MANUAL` mode cancels automatic scheduling; **Sync now** always works.
- Immediate mode adds a short debounce so a burst of track changes produces at most one publish.
- Network constraint: `CONNECTED`, so offline plays stay queued.

## Persistence

- `track_events` — one row per unique play: `id`, provider, title, artist, album, artwork URL/path, `played_at`, `synced`, `synced_at`.
- `now_playing` — single row snapshot for the dashboard.
- `sync_state` — singleton: lock owner/expiry, revision counter, last attempt/success, commit SHA/URL/message, consecutive failures, next scheduled time, published content hash.
- DataStore — provider selection, onboarding flag, theme, sync interval/mode/toggles, history limit, GitHub owner/repo/branch/path, last validated timestamp.
- Keystore — token ciphertext in `trackflow_secure_credentials.xml`, excluded from backup.

## UI layer

- Navigation is a small sealed `Routes` graph with a persistent bottom bar on the four main destinations.
- ViewModels expose a single immutable `UiState` via `StateFlow` built from `combine(...)` and collected with `collectAsStateWithLifecycle()`.
- Provider and permission state refresh on `LifecycleResumeEffect`, so returning from system settings updates the UI without a restart.
- Theme is dark-first with an explicit dark/light/system switch; brand colors come from the provider enum, and provider marks are drawn in Compose (no logo binaries required).

## Testing strategy

JVM tests cover pure logic only, which is where correctness lives:

| Test | Covers |
| --- | --- |
| `MusicProviderTest` | Exactly three packages, exact/case-sensitive resolution, id round-trip |
| `ProviderStatusResolverTest` | Installed vs selected vs permission vs connected — no false "connected" |
| `PlaybackReducerTest` | New play, notification refresh, pause/resume, track change, provider change, blank title, stop |
| `MusicDocumentTest` | ISO-8601 UTC precision, schema field names, null omission, content equality ignoring `last_updated`, parse round-trip |

Everything requiring a device, real notifications or a live GitHub account is **integration/manual** and marked as such in the docs; it is not simulated in tests.
