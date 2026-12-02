# Providers

TrackFlow records playback from **one explicitly selected provider**. There is no generic media tracking and no fallback to "whatever is playing".

## Supported providers

| Provider | Package name | Status source |
| --- | --- | --- |
| Spotify | `com.spotify.music` | Media session attached to the provider's media notification |
| Apple Music | `com.apple.android.music` | Media session attached to the provider's media notification |
| YouTube Music | `com.google.android.apps.youtube.music` | Media session attached to the provider's media notification |

Any other package — including other Spotify builds, browsers, podcasts apps or system players — is ignored before any metadata is read.

## Selection flow

1. **Provider selection screen** lists all three with installed / not installed state.
2. Selecting a provider persists it in DataStore and immediately starts filtering.
3. If notification access is missing, the card switches to *Grant notification access*.
4. The dashboard's *Open provider* button launches the provider's own launcher intent; if the app is not installed the button is disabled and a message is shown.

## Status semantics

Status is computed by `ProviderStatusInput.resolve()` and never assumes success:

| Status | Meaning |
| --- | --- |
| `NOT_INSTALLED` | Package is not installed; wins over all other signals |
| `INSTALLED` | Installed but not the selected provider |
| `PERMISSION_REQUIRED` | Selected, but notification access is not granted |
| `WAITING_FOR_PLAYBACK` | Selected and permitted, but no metadata observed yet |
| `DETECTING_PLAYBACK` | Recent metadata or a paused track was seen |
| `CONNECTED` | Metadata for the selected provider and `is_playing = true` right now |
| `ERROR` | An explicit extraction error was surfaced to the user |

"Connected" therefore means *real playback metadata is arriving*, never "the app is installed" or "you logged in".

## How metadata is extracted

Android exposes `MediaSessionManager.getActiveSessions()` only to notification listeners. TrackFlow's `NotificationListenerService`:

1. drops notifications whose package is not the selected provider,
2. reads the `Notification.EXTRA_MEDIA_SESSION` token,
3. queries `MediaController` metadata and playback state,
4. applies provider-specific fallbacks (for example deriving album/artwork from different metadata keys, using notification text when a provider hides fields).

Fields captured: title (required), artist, album, artwork URL, duration, playback position, `is_playing`.

A track with a blank title is rejected; no row is written. When the provider exposes only a bitmap, TrackFlow uploads that bitmap to the connected repository and publishes the resulting URL, so artwork still appears in the JSON. The repository must be public for consumers to load it.

## What is deliberately not done

- No Spotify Web API, Apple Music API or YouTube Data API calls.
- No OAuth, no developer keys, no client secrets.
- No reading of private endpoints, cookies or account data.
- No history import; only playback observed while TrackFlow is running and permitted.
- No recording of the same play from multiple providers: only the selected package is read.

## Device-required verification

The provider layer is **not** verifiable from a JVM build. These checks require a phone or emulator with the real apps installed:

1. Install the provider and sign in.
2. Select it in TrackFlow, grant notification access.
3. Play, pause, resume, seek and skip tracks.
4. Confirm in **History**: one row per listen, timestamps update on replay, no duplicates from notification refreshes.
5. Confirm the dashboard shows *Playing* only while the provider reports playing.

The unit tests cover the decision logic independently (`PlaybackReducerTest`), but real notification shapes vary by provider version and must be confirmed on a device.

## Behavior differences to expect

| Situation | Result |
| --- | --- |
| Provider sends repeated "same track" notifications | Ignored — single history row |
| Pause, then resume the same track | No new row; `is_playing` updates |
| Skip to a new track | New row, new `started_at` |
| Stop / clear notification | Now-playing clears; no new row |
| Track starts while paused (buffering) | Counted when playback actually starts |
| Artwork missing | Provider URL used when present; otherwise the cached bitmap is uploaded to the connected repo and published as a URL |
| Notification access revoked | Status becomes `PERMISSION_REQUIRED`; recording pauses |

## Adding a provider

1. Add an entry to `core/MusicProvider.kt` (id, package, display name, brand color, description).
2. Add the package to the manifest `<queries>` list.
3. Add adapter fallbacks in `provider/PlaybackProvider.kt` if the app hides metadata.
4. Extend `MusicProviderTest` and `ProviderStatusResolverTest`.
5. Update this document and the schema enum in `docs/trackflow.schema.json`.

Do not add a provider whose playback you cannot actually observe; a status that claims connection without metadata would violate the app's core rule.
