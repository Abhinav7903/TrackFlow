# Permissions and data handling

TrackFlow asks for the minimum surface it needs: notification access, network and an optional notification permission. Nothing else.

## Manifest permissions

| Permission | Why | When |
| --- | --- | --- |
| `BIND_NOTIFICATION_LISTENER_SERVICE` | Declares the listener service; the OS binds it only after the user grants notification access | Always |
| `INTERNET` | GitHub Contents API over HTTPS | Always |
| `ACCESS_NETWORK_STATE` | WorkManager network constraint, so sync waits for connectivity | Always |
| `POST_NOTIFICATIONS` | Optional local "sync finished/failed" notification on Android 13+ | Only if enabled; app works without it |
| `RECEIVE_BOOT_COMPLETED` | Re-arms WorkManager scheduling after reboot (WorkManager handles the actual restore) | Always |

There is **no** `READ_EXTERNAL_STORAGE`, `READ_MEDIA_AUDIO`, location, contacts, phone or usage-access permission. TrackFlow does not read audio files or the media library.

## Notification access (the one sensitive permission)

Android's `NotificationListenerService` is the only supported way for an app to observe other apps' media sessions. TrackFlow:

1. filters by exact package name **before** reading anything,
2. uses only public notification extras and the public `MediaSession` token,
3. discards all other notifications immediately — they are never stored, parsed or logged,
4. can be revoked at any time in **Settings → Notification access → TrackFlow**, after which recording stops and the UI shows `PERMISSION_REQUIRED`.

Granting access is a system-level toggle; TrackFlow cannot grant it to itself and cannot detect it without the OS.

## Data inventory

| Data | Storage | Leaves the device? |
| --- | --- | --- |
| Selected provider | DataStore (plain) | No |
| Theme, sync interval/mode, history limit | DataStore (plain) | No |
| Track title, artist, album, artwork URL, played-at, provider | Room + cached artwork file; a cached cover is uploaded to the connected repo when the provider exposes only a bitmap | Only if GitHub is connected: metadata in the JSON, artwork under `<json-dir>/artwork/` |
| Now-playing snapshot | Room | Only via `currently_playing` in the JSON |
| GitHub owner/repo/branch/path | DataStore (plain) | Only as part of the request URL |
| GitHub personal access token | Android Keystore AES-256-GCM ciphertext | Only in the `Authorization` header |
| Published document hash / last commit SHA | Room sync state | No |

## Token protection

- Encryption: AES-256-GCM, key generated in the Android Keystore and not exportable. Random IV per write.
- Storage: `trackflow_secure_credentials.xml` inside the app sandbox.
- Excluded from backup and device transfer:
  - `res/xml/backup_rules.xml` (API ≤ 30)
  - `res/xml/data_extraction_rules.xml` (API 31+)
- Never written to logs, crash messages, analytics, the JSON document, or a URL.
- Cleared on **Disconnect GitHub** and on app data wipe/uninstall.
- If the Keystore key becomes invalid (for example after a restore to a new device), the token is treated as absent; you re-enter it.

## Network destinations

Only one host is contacted:

```
https://api.github.com/
```

No crash reporting, analytics, ads, fonts, image CDNs or update services are called by the app. Artwork URLs in the published JSON point at the provider's public image host; TrackFlow displays them with Coil only if they are reachable, and falls back to a local/provider placeholder otherwise.

## What TrackFlow deliberately does not collect

- Account credentials for Spotify/Apple/YouTube (there is no login).
- Listening data from any app other than the selected provider.
- Device identifiers, advertising IDs, location or contacts.
- Usage analytics of any kind.

## Revoking access

| To stop… | Do this |
| --- | --- |
| Recording entirely | System Settings → Notification access → disable TrackFlow |
| Publishing | Integrations → Disconnect, or Settings → turn off automatic sync |
| Token access | Revoke the token on GitHub; the next sync fails with 401 |
| All local data | System Settings → Apps → TrackFlow → Storage → Clear data, or uninstall |

## Backup behavior

Only non-sensitive preferences and the Room database may be included in Android backup, depending on `backup_rules.xml` / `data_extraction_rules.xml`. The encrypted credential file is explicitly excluded from both cloud backup and device-to-device transfer.
