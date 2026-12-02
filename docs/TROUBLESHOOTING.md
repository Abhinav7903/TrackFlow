# Troubleshooting

## Build problems

### `Unsupported class file major version` / `invalid source release`

Gradle is running on the wrong JDK.

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
./gradlew --version   # confirm the JVM
```

The project pins JDK 17 in `gradle.properties` (`org.gradle.java.home`). If Studio triggers the build, also check **Settings → Build Tools → Gradle → Gradle JDK** and choose 17 / `#GRADLE_LOCAL_JAVA_HOME`.

### Android Studio downloaded a JDK to `~/.jdks`

Studio auto-provisions a Gradle JDK when none matches. It is not required by TrackFlow. After setting the Gradle JDK to 17, the folder can be deleted; Studio only recreates it for projects that still point at it.

### Wrapper cannot download Gradle

The wrapper needs `gradle-8.9-bin.zip`. Behind a proxy or offline, either configure the proxy in `~/.gradle/gradle.properties`:

```properties
systemProp.https.proxyHost=...
systemProp.https.proxyPort=...
```

or seed `~/.gradle/wrapper/dists/gradle-8.9-bin/<hash>/gradle-8.9-bin.zip` with the matching `.ok` marker.

### `SDK location not found`

Create `local.properties` in the project root:

```properties
sdk.dir=/home/<user>/Android/Sdk
```

Also export `ANDROID_HOME` for command-line builds.

### Lint fails the build

`lint { abortOnError = true }` is intentional. Open `app/build/reports/lint-results-debug.html`, fix errors, and rerun. Warnings alone do not fail the build.

## Runtime problems

### Dashboard says "Notification access required"

- System **Settings → Apps → Special app access → Notification access** (path varies by OEM) → enable **TrackFlow**.
- Return to the app; it refreshes on resume. If it does not, force-stop and reopen.
- Some OEMs (Xiaomi/OPPO/Vivo) additionally require "autostart" or battery exemption for background listeners.

### Provider shows "Not installed" but the app is installed

TrackFlow matches the **exact** package ID:

| Provider | Package |
| --- | --- |
| Spotify | `com.spotify.music` |
| Apple Music | `com.apple.android.music` |
| YouTube Music | `com.google.android.apps.youtube.music` |

Other builds (beta channels, regional variants, cloned apps, web wrappers) use different IDs and are intentionally unsupported. Verify with:

```bash
adb shell pm list packages | grep -E "spotify|apple|youtube"
```

### Status stays "Waiting for playback"

- Confirm the provider is installed and selected.
- Confirm notification access is granted.
- Start playback **after** granting access; some providers only post a media notification while playing.
- Pause/resume once in the provider to force a fresh notification.
- Check **Settings** for "Last metadata received". No timestamp means nothing was observed.
- Some providers stop updating metadata when the app is force-stopped or the notification is dismissed; keep the provider running.

### Duplicate tracks in history

TrackFlow deduplicates by provider + title + artist + album and ignores notification refreshes. Duplicates can still appear if the provider changes metadata spelling (for example featuring artists in the artist field) between plays, or switches album text. That is treated as a different track by design. Clearing history only removes local rows; it does not re-dedupe GitHub.

### A pause/resume counted as a new play

Only a track change, or a track first observed while paused and then started, creates a row. If the provider sends a new session or clears metadata on pause, TrackFlow can see a genuine stop/start. This varies by provider version; report it with the provider name and app version.

### Artwork disappears or stays blank for a new track

TrackFlow never copies artwork from one track to another. When a provider exposes only a local bitmap (seen with some Apple Music tracks), TrackFlow uploads that bitmap to the connected repository under `<json-dir>/artwork/<sha>.<ext>` and publishes its `raw.githubusercontent.com` URL as `artwork`. This happens before the JSON is written, so new tracks and existing history entries both get a cover on the next sync.

The repository must be **public** for the published URL to load in a browser. If the upload fails, the play is still published and the cover is retried on the next sync. Existing rows keep their local file, so they are backfilled automatically once the file can be read.

### Plays are recorded but GitHub never updates

| Check | Where |
| --- | --- |
| GitHub connected and token stored | Integrations |
| Automatic sync enabled, correct mode | Settings → Synchronization |
| Pending count > 0 | Dashboard / Integrations |
| Last error message | Dashboard sync card |
| Device online | WorkManager uses a `CONNECTED` constraint |

**Sync now** forces an immediate attempt regardless of schedule.

### "No-op" sync with no new commit

Expected. If the merged content equals the remote file, TrackFlow writes nothing. A new `last_updated` alone is not a content change. Add a play or change playback state to force real content.

### `409 Conflict` on upload

The file changed on GitHub between read and write. The next retry re-reads, re-merges and appends. Nothing is lost; plays remain pending until success.

### GitHub token errors

| Message | Cause | Fix |
| --- | --- | --- |
| `GitHub rejected the token` (401) | Expired, revoked or mistyped | Generate a new token |
| `Repository not found` (404) | Wrong owner/repo or no repo access | Fix the name / grant access |
| `does not grant Contents write access` | Token is read-only | Set Contents to Read and write |
| `rate limit reached` | API quota exhausted | Wait; retry is scheduled automatically |
| `repository is archived` | Repo is read-only | Unarchive or use another repo |
| `configured path is a directory` | Path points to a folder | Use a `.json` file path |
| `not valid TrackFlow JSON` | Existing file has different content | Move/fix it or choose another path |
| `existing file has no SHA` | Unexpected API response | Retry; if persistent, choose another path |
| `Could not reach GitHub` | Offline/DNS/proxy | Restore connectivity; sync retries |

Never paste the token into an issue or log. If a token leaks, revoke it on GitHub immediately.

### Sync seems stuck at "Syncing"

- A stale lock clears automatically after 10 minutes.
- Force **Sync now** after that.
- WorkManager may be throttled by battery optimization; exempt TrackFlow from battery optimization if your OEM aggressively restricts background work.

### Nothing works after restoring to a new phone

The encryption key does not transfer with the app (by design), so the saved GitHub token is unreadable. Re-enter the token under Integrations. Local history may or may not be restored depending on your backup settings; the credential file is always excluded.

### Clearing app data did not remove the GitHub file

Correct: clearing local data does not touch GitHub. Delete or edit the published JSON in the repository directly if needed.

## Diagnostics

Useful commands:

```bash
adb logcat -s TrackFlowNotificationListener SyncWorker SyncEngine
adb shell dumpsys notification --noredact | grep -A5 "com.spotify.music"
adb shell cmd jobscheduler run -f com.trackflow.app 1   # force WorkManager job (debug)
```

When reporting a problem, include: app version, Android version, OEM, provider and version, what you did, what happened, and the visible error text. **Do not include your token.**
