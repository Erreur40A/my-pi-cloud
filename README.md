# Cloud

A self-hosted, Google Drive-like file storage running on a Raspberry Pi 5 at home, built for family use.

One server, three clients:

| App | Stack | Status |
|---|---|---|
| [`server/`](server/) | Java 25, Spring Boot 4, PostgreSQL | In progress |
| `web/` | React | Planned |
| `android/` | Kotlin | Planned |
| `desktop/` | Tauri (Rust, React) | Planned |

## How this project is built

I write all the application code myself. Claude helps with the tests and the docs: it proposes the test cases, I approve them and review the code. For the specs, it challenges my choices, and I defend them or change my mind.

The reasoning behind each decision is recorded in the [specs](#documentation).

Progress is shared on LinkedIn.

## Features (V1)

- Accounts with open sign-up, 50 GB quota per user.
- Folders, upload, download, rename, move.
- Duplicate detection based on SHA-256 content hashes.
- Resumable chunked upload (10 MB chunks, per-chunk integrity check), up to 2 GB per file.
- Trash with automatic permanent deletion after 30 days.
- Image previews.

The server is the single source of truth: every client shows the same state, no local folder sync. Access is limited to the local network.

Planned for V2: sharing between users, thumbnails, parallel upload.

## Architecture

```
        ┌──────────┐  ┌───────────┐  ┌───────────┐
        │  Web app │  │  Android  │  │  Desktop  │
        └────┬─────┘  └─────┬─────┘  └─────┬─────┘
             └──────────────┼──────────────┘
                            │ HTTP API (LAN)
                 ┌──────────▼──────────┐
                 │  Raspberry Pi 5     │
                 │  Spring Boot server │
                 │  PostgreSQL         │──► metadata (folders, files, hashes)
                 │  SSD storage        │──► file contents, flat, named by UUID
                 └─────────────────────┘
```

## Documentation

- [File storage specification](server/docs/file-storage/spec.md): data model, duplicate rules, upload protocol, file states, trash.
- [Authentication specification](server/docs/auth/spec.md): accounts, passwords, tokens, CSRF, login rate limiting.
- [Database specification](server/docs/database/spec.md): roles and their rights, tables, ids, secrets.
- [Network specification](server/docs/network/spec.md): LAN access, TLS, reverse proxy.
- [Deployment specification](server/docs/deployment/spec.md): Docker setup, releases, rollback.

## Getting started (server)

Requirements: JDK 25 and Docker.

1. Copy `.env.exemple` to `.env`, then follow its comments to create the three password files in `secrets/` and fill in the two passwords.
2. Start PostgreSQL:

   ```bash
   docker compose -f compose.yaml -f compose.dev.yaml up -d
   ```

3. Start the server on `http://localhost:8080`:

   ```bash
   cd server
   ./gradlew bootRun
   ```

Run the tests with `./gradlew test`, from `server/`. The integration tests start their own disposable PostgreSQL in Docker, so they need neither `.env` nor the database above.

## Roadmap

1. Server: data model, authentication, folders, chunked upload, trash.
2. Web app.
3. Android app.
4. Desktop app.
5. VPN access from outside the home network.
