# GitHub setup

TrackFlow publishes to a repository **you own**, using a **personal access token (PAT)**. No GitHub App, OAuth server or developer credentials are involved.

## What you need

- A GitHub account.
- A repository (public or private) where TrackFlow may create/update one JSON file.
- A token with **Contents: Read and write** for that repository.

Default destination used by the app:

```
owner:   your-github-username
repo:    listening-data
branch:  main
path:    music/track.json
```

The file and any missing folders are created on the first sync.

## Option A — fine-grained token (recommended)

1. Open <https://github.com/settings/personal-access-tokens/new>.
2. **Token name**: `TrackFlow`.
3. **Expiration**: choose a short period (30–90 days) and rotate.
4. **Resource owner**: your account or the organization that owns the repo.
5. **Repository access**: *Only select repositories* → pick the one repository.
6. **Repository permissions**:
   - **Contents** → *Read and write* (required)
   - **Metadata** → *Read-only* (selected automatically)
   - Leave everything else at *No access*.
7. **Generate token** and copy it once.

Fine-grained tokens cannot exceed the owner's permissions, and the token must be approved if the repository belongs to an organization with restrictions.

## Option B — classic token

Use only if fine-grained tokens are unavailable for your account/organization.

1. Open <https://github.com/settings/tokens/new>.
2. **Note**: `TrackFlow`.
3. **Expiration**: 30–90 days.
4. Scopes:
   - **`repo`** for a private repository (includes Contents write), or
   - **`public_repo`** for a public repository.
5. Do not select `admin:*`, `workflow`, `delete_repo`, `gist`, or `user`.

## Connecting in the app

1. **Integrations** → fill Owner, Repository, Branch, File path.
2. Paste the token. It is masked and can be revealed temporarily.
3. Tap **Validate & connect**.

TrackFlow validates, in order:

| Check | Failure message |
| --- | --- |
| `GET /user` | Token rejected (401) |
| `GET /repos/{owner}/{repo}` | Not found / no access (404) |
| Repository not archived | Repository is archived |
| `permissions.push == true` | No Contents write access |
| `GET /repos/{owner}/{repo}/branches/{branch}` | Branch not found |
| `GET /repos/{owner}/{repo}/contents/{path}?ref={branch}` | Invalid JSON / path is a directory / missing SHA |

Only after all checks pass is the token encrypted and saved. Until then nothing is persisted and the API is not trusted with a write.

**Private repositories** work exactly the same way; the token simply needs access to them. The app reports whether the repo is public or private in the validation result.

## Token permissions matrix

| Capability | Fine-grained | Classic |
| --- | --- | --- |
| Read repo metadata | Metadata: Read | automatic |
| Read existing JSON | Contents: Read | `repo` / `public_repo` |
| Create/update JSON | Contents: Write | `repo` / `public_repo` |
| Branch listing | Contents: Read | `repo` / `public_repo` |
| Anything else | not needed | not needed |

## How publishing behaves

- **No empty commits.** If the generated content equals the remote file's content, no commit is made. Only `last_updated` differing does not count as a change.
- **Correct SHA.** When the file exists, its `sha` is sent on update; a concurrent external edit produces a conflict and a retry instead of an overwrite.
- **Idempotent retries.** A failed upload leaves all plays pending; the next attempt re-reads the remote and re-merges.
- **Batched commits.** Default interval 15 minutes; 5/30/60 also available; optional immediate sync after track changes.
- **Newest first, deduplicated.** Merge is by provider + title + artist + album.
- **Bounded history.** The history limit (default 100) trims the published list, but unsynced plays are always included.

## Sync modes

| Mode | Behavior |
| --- | --- |
| Track changes (default) | Publishes when playback changes, respecting the interval/debounce |
| Interval | Publishes on the chosen 5/15/30/60-minute schedule |
| Manual | No automatic work; **Sync now** only |

Automatic sync can also be switched off while keeping GitHub connected; plays accumulate locally.

## Rotating or revoking

- **Rotate**: generate a new token, paste it in Integrations, validate and save. The old token remains valid until revoked.
- **Revoke**: delete the token on GitHub. The next sync fails with 401 and the error is shown on the dashboard; local recording continues.
- **Disconnect**: removes the encrypted token and repo settings from the device. History is kept.

## Troubleshooting GitHub errors

| Symptom | Likely cause | Fix |
| --- | --- | --- |
| `401` rejected token | Expired, revoked, typo | Create a new token |
| `404` repository not found | Wrong owner/repo, or token lacks access | Check spelling; grant repo access |
| `403` no write | Contents read-only, or classic scope missing | Update permissions |
| `403` rate limit | Too many requests | Wait for reset; TrackFlow retries automatically |
| `409` conflict | File changed during sync | Next retry re-reads and merges |
| `422` rejected update | Invalid path/branch or malformed content | Check branch exists; delete a corrupt file |
| File is a directory | Path points at a folder | Choose a `.json` file path |
| "not valid TrackFlow JSON" | Existing file has different content | Move/fix the file, or pick another path |

## Security notes

- Token is encrypted with a non-exportable Android Keystore AES-256-GCM key.
- It is excluded from Android backup and device transfer (`backup_rules.xml`, `data_extraction_rules.xml`).
- It is sent only in the `Authorization: Bearer …` header over HTTPS.
- It is never logged, never written to the JSON document, never included in error text or crash reports.
- TrackFlow never asks for your GitHub password.
