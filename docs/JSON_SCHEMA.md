# JSON schema

TrackFlow publishes one JSON document per repository path. It is designed to be valid, stable and easy to consume from a website, script or Home Assistant template.

- Schema file: [`trackflow.schema.json`](trackflow.schema.json) (JSON Schema draft 2020-12)
- Sample file: [`sample-trackflow.json`](sample-trackflow.json)

## Top level

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| `schema_version` | integer | yes | Always `1` for this release. Incremented only for breaking changes. |
| `last_updated` | string | yes | ISO-8601 UTC with milliseconds, e.g. `2026-12-01T09:30:00.000Z`. Changes on every render but does **not** trigger a commit by itself. |
| `provider` | string \| null | no | `spotify`, `apple_music`, `youtube_music`, or `null` when no provider is selected. |
| `currently_playing` | object \| null | no | Present only when a track is loaded. |
| `recently_played` | array | yes | Deduplicated history, newest first. May be empty. |

`currently_playing` and optional string fields are **omitted** when absent; TrackFlow never writes `null` for them (`explicitNulls = false`). Consumers should treat missing as absent.

## `currently_playing`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| `title` | string | yes | Never blank. |
| `artist` | string | no | Omitted if the provider exposes none. |
| `album` | string | no | Omitted if unknown. |
| `artwork` | string (URI) | no | Public image URL: the provider's own URL, or a cover TrackFlow uploaded to `<json-dir>/artwork/`. |
| `is_playing` | boolean | yes | Current playback state, not historical. |
| `started_at` | string | yes | When this play was first observed, ISO-8601 UTC. |
| `duration_ms` | integer | no | Track length in milliseconds. |

## `recently_played[]`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| `title` | string | yes | |
| `artist` | string | no | |
| `album` | string | no | |
| `artwork` | string | no | Provider URL, or an uploaded cover URL. |
| `provider` | string | yes | `spotify`, `apple_music` or `youtube_music`. |
| `played_at` | string | yes | ISO-8601 UTC with milliseconds, newest first. |

## Deduplication and ordering

- Identity: `provider + normalized(title) + normalized(artist) + normalized(album)`.
- Normalization: trim, collapse internal whitespace, lowercase.
- If the same track appears again, the newest `played_at` wins; missing album/artwork is filled from the older entry.
- The list is sorted by `played_at` descending before the history limit is applied.
- **Unsynced plays are never dropped by the limit**: they are always included until successfully published, even if that temporarily exceeds the configured count.
- The local history limit defaults to 10 and is configurable from 5 to 100. Only the published document is trimmed; the local database keeps everything until you clear it.

## Timestamp format

All timestamps are UTC with exactly three fractional digits and a `Z` suffix:

```
2026-12-01T09:28:41.512Z
```

This is produced by `TimeFormat.isoUtc()` and is safe to parse with `Date.parse`, `Instant.parse`, Python `datetime.fromisoformat` (after replacing `Z`), and jq `fromdateiso8601` with fractional seconds.

## Validation example

```bash
# With a JSON Schema validator such as check-jsonschema
check-jsonschema --schemafile docs/trackflow.schema.json docs/sample-trackflow.json
```

```bash
# Minimal structural check with jq
jq -e '
  .schema_version == 1 and
  (.last_updated | test("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{3}Z$")) and
  (.recently_played | type == "array")
' music/track.json
```

## Consumer expectations

- Unknown fields should be ignored (the app ignores them when reading an existing file).
- Do not assume `currently_playing` exists.
- Do not assume `recently_played` is non-empty.
- Do not assume the document only changes when `recently_played` changes: pause/resume updates `currently_playing` and `last_updated`.
- The file is only rewritten when semantic content changes, so a missing commit does not mean the sync failed.

## Versioning policy

- **Patch-level content additions** (new optional fields) keep `schema_version = 1`.
- **Breaking changes** (renamed/removed fields, changed meaning) increment `schema_version`, and the app refuses to overwrite a file whose version it does not understand.
- An existing file that is not valid TrackFlow JSON is reported as an error rather than overwritten.
