<div align="center">

<img src="docs/images/logo.svg" alt="Yagimail logo" width="120">

# Yagimail

**A mobile-first web email client for your IMAP/SMTP mailboxes.**

Read, triage and send mail from your phone, on a server you run yourself.<br>
Works with Gmail, iCloud Mail and other IMAP/SMTP providers.

[![CI](https://github.com/massa423/yagimail/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/massa423/yagimail/actions/workflows/ci.yml)
[![Backend CI](https://github.com/massa423/yagimail/actions/workflows/backend-ci.yml/badge.svg?branch=main)](https://github.com/massa423/yagimail/actions/workflows/backend-ci.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

[![Next.js](https://img.shields.io/badge/Next.js-15-000000?logo=nextdotjs&logoColor=white)](https://nextjs.org)
[![React](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=black)](https://react.dev)
[![TypeScript](https://img.shields.io/badge/TypeScript-strict-3178C6?logo=typescript&logoColor=white)](https://www.typescriptlang.org)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-4-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-18-4169E1?logo=postgresql&logoColor=white)](https://www.postgresql.org)
[![Docker Compose](https://img.shields.io/badge/Docker_Compose-ready-2496ED?logo=docker&logoColor=white)](#quick-start)

[Features](#features) · [Quick Start](#quick-start) · [Local Development](#local-development) · [Configuration](#configuration) · [Architecture](#architecture) · [API](#api)

<br>

<img src="docs/images/inbox.png" alt="Inbox" width="250">&nbsp;&nbsp;
<img src="docs/images/mail-detail.png" alt="Mail detail" width="250">&nbsp;&nbsp;
<img src="docs/images/compose.png" alt="Compose" width="250">

<sub>Screenshots use sample data. The UI text is in Japanese for now.</sub>

</div>

## Features

- 📱 **Built for phones**: a touch-friendly UI with a bottom tab bar, infinite scrolling mail lists and bulk selection.
- 📬 **Bring your own mailbox**: presets for Gmail and iCloud Mail, or your provider's IMAP / SMTP settings. The
  connection is checked before the settings are saved, and you can change them later on the settings screen.
- 🗂️ **Folders with unread counts**: Inbox, Sent, Drafts, Trash and the other system folders are detected
  automatically.
- ⭐ **Everyday actions**: star / unstar, mark as read / unread and move to trash, one mail at a time or in bulk.
- ✉️ **Compose and send** via SMTP, with a copy saved to the Sent folder.
- 🖼️ **Safe HTML mail**: messages render in a sandboxed iframe with scripts blocked, and wide newsletters are scaled
  to fit the screen.
- ⚡ **Instant lists**: the folder list and each folder's first page, as last fetched, appear right away while the
  live list loads from the IMAP server.
- 🔎 **Fast search**: find mails by subject, sender or recipient across the whole mailbox (on Gmail, All Mail plus
  Trash and Spam) in milliseconds, ignoring case and full-width / half-width differences. The backend keeps an index
  of the mail headers and syncs it with the IMAP server in the background, so a search never waits for the mail
  server.
- 🔐 **Secure by default**: Google Sign-In, an HttpOnly `SameSite=Strict` JWT cookie, and mail server passwords
  encrypted with AES-256-GCM that the API never returns. Mail server connections verify TLS and reject private
  addresses.
- 🐳 **Self-hostable**: one `docker compose` command runs the whole app.

<p align="center">
  <img src="docs/images/folders.png" alt="Folder list with unread counts" width="250">&nbsp;&nbsp;
  <img src="docs/images/bulk-select.png" alt="Bulk selection with read, unread and delete actions" width="250">
</p>

## Quick Start

The quickest way to try Yagimail is to run the production images of the whole app with Docker Compose (or Podman).

**You need**

- Docker or Podman with Compose
- A Google OAuth 2.0 **Web application** client ID with `http://localhost:3000` in its authorized JavaScript
  origins
- An IMAP/SMTP account (for Gmail, turn on 2-Step Verification and create an
  [app password](https://support.google.com/accounts/answer/185833))

**Run it**

```bash
git clone https://github.com/massa423/yagimail.git
cd yagimail

cp .env.example .env
openssl rand -base64 32   # paste into .env as JWT_SECRET
openssl rand -base64 32   # paste into .env as CREDENTIALS_ENCRYPTION_KEY
# also set GOOGLE_CLIENT_ID and SIGNUP_ALLOWED_EMAILS in .env

docker compose --profile app up -d --build
```

Open **http://localhost:3000**, sign in with Google, and enter your mailbox's IMAP / SMTP settings. Stop the app with
`docker compose --profile app down`.

> [!WARNING]
> Set `SIGNUP_ALLOWED_EMAILS` to restrict who can sign up. When it is empty, any Google account can create an
> account on your instance.

<details>
<summary><b>More about the Docker Compose setup</b></summary>

<br>

`compose.yaml` runs production builds of the frontend and the backend (`frontend/Dockerfile`,
`backend/Dockerfile`). These services are in the `app` profile, so a plain `docker compose up -d` still starts only
PostgreSQL for development. Without `--profile app`, `down` also stops only PostgreSQL and leaves the app running.

- `.env` (not committed) holds the backend variables listed in [Configuration](#configuration). `GOOGLE_CLIENT_ID`
  is also passed to the frontend build as `NEXT_PUBLIC_GOOGLE_CLIENT_ID`. Variables missing from `.env` are not
  passed to the backend, so its defaults apply (it does not start without the required ones). `DB_URL` points to
  the `postgres` service.
- The frontend is published on port 3000 (the same port as `pnpm dev`, so stop that first). The backend is not
  published: only the frontend container reaches it (`http://backend:8080`). PostgreSQL is the same service as in
  development: published on 127.0.0.1:5432, with the same `postgres-data` volume.
- The client ID and `BACKEND_URL` are fixed into the frontend image when it is built. After changing
  `GOOGLE_CLIENT_ID`, rebuild with `--build`.
- The image builds do not run the tests (CI does).
- To serve the app on any origin other than `http://localhost:3000` (another host or port, or HTTPS), see
  [Serving on another origin](#serving-on-another-origin).

</details>

## Local Development

**Prerequisites:** Node.js 24+, pnpm 10, JDK 17+, Docker or Podman (for PostgreSQL and the backend tests), plus the
Google OAuth client ID and IMAP/SMTP account from the [Quick Start](#quick-start).

**1. Start PostgreSQL**

```bash
docker compose up -d   # or: docker-compose up -d / podman compose up -d
                       # PostgreSQL 18 on 127.0.0.1:5432 (database / user / password: yagimail)
```

The backend applies the schema with Flyway on startup.

**2. Run the backend**

```bash
cd backend

export GOOGLE_CLIENT_ID=your-client-id.apps.googleusercontent.com
export JWT_SECRET=...                    # openssl rand -base64 32
export CREDENTIALS_ENCRYPTION_KEY=...    # openssl rand -base64 32
export SIGNUP_ALLOWED_EMAILS=you@gmail.com

./gradlew bootRun
```

The API runs on http://localhost:8080. Mail server settings are not configured here: each user enters them at signup
and can change them on the settings screen.

**3. Run the frontend**

```bash
cd frontend
pnpm install
cp .env.local.example .env.local   # set NEXT_PUBLIC_GOOGLE_CLIENT_ID
pnpm dev
```

The app runs on http://localhost:3000. See [frontend/README.md](frontend/README.md) for details.

> [!NOTE]
> The Next.js rewrites send browser requests to `BACKEND_URL` (default `http://localhost:8080`) with the browser's
> `Origin` header, so the backend's CORS check applies to them: it rejects requests from origins that are not in
> `CORS_ALLOWED_ORIGINS` (default `http://localhost:3000`) with `403`.

## Configuration

The backend reads its configuration from environment variables (`backend/src/main/resources/application.properties`
only contains `${...}` placeholders). With Docker Compose, put them in `.env`.

| Variable                     | Required | Default                                     | Description                                                                   |
| ---------------------------- | -------- | ------------------------------------------- | ----------------------------------------------------------------------------- |
| `GOOGLE_CLIENT_ID`           | Yes      |                                             | Google OAuth client ID (same as the frontend's)                               |
| `JWT_SECRET`                 | Yes      |                                             | Base64-encoded HS256 key, at least 32 bytes after decoding                    |
| `CREDENTIALS_ENCRYPTION_KEY` | Yes      |                                             | Base64-encoded 32-byte AES key that encrypts the stored mail server passwords |
| `JWT_EXPIRATION_SECONDS`     | No       | `86400`                                     | Lifetime of the `auth_token` JWT / cookie                                     |
| `SIGNUP_ALLOWED_EMAILS`      | No       | (empty: anyone)                             | Comma-separated Google account emails that may sign up                        |
| `DB_URL`                     | No       | `jdbc:postgresql://localhost:5432/yagimail` | PostgreSQL JDBC URL                                                           |
| `DB_USERNAME`                | No       | `yagimail`                                  | PostgreSQL user                                                               |
| `DB_PASSWORD`                | No       | `yagimail`                                  | PostgreSQL password                                                           |
| `MAIL_ALLOW_PRIVATE_HOSTS`   | No       | `false`                                     | Allow mail servers on loopback / private addresses (e.g. a local test server) |
| `COOKIE_SECURE`              | No       | `false`                                     | Add the `Secure` attribute to cookies. Set to `true` when serving over HTTPS  |
| `CORS_ALLOWED_ORIGINS`       | No       | `http://localhost:3000`                     | Comma-separated origins the frontend is served on                             |

Generate the two keys **once** with `openssl rand -base64 32` and keep them (e.g. in a `.env` file that is not
committed).

> [!CAUTION]
> Changing `JWT_SECRET` signs everyone out. Changing `CREDENTIALS_ENCRYPTION_KEY` makes the stored passwords
> unreadable, so every mailbox has to be set up again.

The frontend's own variables (`NEXT_PUBLIC_GOOGLE_CLIENT_ID`, `BACKEND_URL`) are described in
[frontend/README.md](frontend/README.md).

### Serving on another origin

To serve the app on any origin other than `http://localhost:3000` (another host or port, or HTTPS):

- Set `CORS_ALLOWED_ORIGINS` to that origin (e.g. `https://mail.example.com`; comma-separated for several). The
  frontend forwards the browser's `Origin` header to the backend, which otherwise rejects sign-in and signup with
  `403`.
- Add it to the authorized JavaScript origins of the Google OAuth client.
- Set `COOKIE_SECURE=true` when serving over HTTPS.

## Architecture

```mermaid
flowchart LR
    browser["📱 Browser"]
    google["Google Sign-In"]
    next["Next.js 15<br/>frontend · :3000"]
    api["Spring Boot 4<br/>Kotlin API · :8080"]
    mail["📬 Mail servers<br/>Gmail · iCloud · …"]
    db[("PostgreSQL 18<br/>:5432")]

    browser -.->|"sign in"| google
    browser -->|"ID token · pages<br/>/api/* rewrites<br/>Server Actions"| next
    next -->|"REST + auth_token cookie"| api
    api -->|"IMAP / SMTP"| mail
    api -->|"JDBC"| db
```

1. The user signs in with Google on `/login`; the frontend sends the Google ID token to `POST /api/auth/login`.
2. A registered user gets an `auth_token` cookie (HS256 JWT, HttpOnly, SameSite=Strict). An unregistered user gets
   a short-lived `signup_token` cookie and is sent to `/signup`, where they enter the IMAP / SMTP settings of their
   mailbox. `POST /api/auth/signup` checks the connection, creates the user and the mailbox, and sets `auth_token`.
3. All `/api/v1/**` endpoints require `auth_token`. Mail endpoints are scoped to a mailbox
   (`/api/v1/mailboxes/{mailboxId}/...`); a mailbox owned by another user returns `404`.

Users and mailboxes are stored in PostgreSQL. Mail server passwords are encrypted with AES-256-GCM
(`CREDENTIALS_ENCRYPTION_KEY`) and never returned by the API. The data model and API support several mailboxes per
user; the UI currently uses one (the mailbox registered at signup).

### Tech Stack

| Layer    | Technologies                                                                                                                                                                                           |
| -------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Frontend | Next.js 15 (App Router, Turbopack), React 19, TypeScript, Tailwind CSS v4, shadcn/ui (Radix UI), TanStack Query, React Hook Form, Zod, Google Sign-In (`@react-oauth/google`), pnpm                    |
| Backend  | Spring Boot 4.0.1, Kotlin 2.2, Java 17, Spring Security (stateless, JWT in an HttpOnly cookie), Spring JDBC (`JdbcClient`), Flyway, Jakarta Mail (IMAP / SMTP), Nimbus JOSE + JWT, Gradle, ktlint     |
| Data     | PostgreSQL 18                                                                                                                                                                                          |
| Testing  | JUnit 5, Spring `@WebMvcTest` + Mockito, Testcontainers (PostgreSQL)                                                                                                                                   |

<details>
<summary><b>Project structure</b></summary>

```
yagimail/
├── frontend/                 # Next.js web application
│   ├── Dockerfile            # Production image (standalone output)
│   └── src/
│       ├── app/              # Pages (App Router): login, signup, sp/ (mobile UI)
│       ├── components/       # Shared UI components
│       ├── contexts/         # React contexts (auth)
│       ├── features/         # Feature modules (emails, folders, mailboxes, search)
│       ├── hooks/            # Shared hooks
│       ├── lib/              # Preconfigured libraries (TanStack Query, fetch)
│       ├── types/            # TypeScript type definitions
│       ├── utils/            # Utility functions
│       └── middleware.ts     # Auth redirect
├── backend/                  # Spring Boot API
│   ├── Dockerfile            # Production image
│   └── src/main/kotlin/com/example/yagimail/
│       ├── config/           # Spring Security / CORS
│       ├── security/         # JWT issuing / cookie filter, cookies, password encryption
│       ├── controller/       # REST controllers (auth/ for sign-in and signup)
│       ├── usecase/          # Application logic
│       ├── domain/           # Models and gateway / repository interfaces
│       └── gateways/         # IMAP / SMTP and PostgreSQL implementations
├── compose.yaml              # PostgreSQL for local development; the whole app with --profile app
├── .env.example              # Settings for the app in compose.yaml (copy to .env)
├── docs/                     # OpenAPI specification, README logo and screenshots
└── .github/workflows/        # CI
```

</details>

## API

The full specification is in [docs/openapi.yaml](docs/openapi.yaml).

<details>
<summary><b>Endpoints</b></summary>

<br>

| Method | Path                                                                   | Description                                |
| ------ | ---------------------------------------------------------------------- | ------------------------------------------ |
| POST   | `/api/auth/login`                                                      | Sign in with a Google ID token             |
| POST   | `/api/auth/signup`                                                     | Register with the first mailbox's settings |
| POST   | `/api/auth/logout`                                                     | Sign out (clears the cookies)              |
| GET    | `/api/v1/me`                                                           | Get the signed-in user                     |
| GET    | `/api/v1/mailboxes`                                                    | List mailboxes                             |
| GET    | `/api/v1/mailboxes/{mailboxId}`                                        | Get a mailbox's settings (no passwords)    |
| PUT    | `/api/v1/mailboxes/{mailboxId}`                                        | Update a mailbox's settings                |
| GET    | `/api/v1/mailboxes/{mailboxId}/folders`                                | List folders (`cached=true`: last saved)   |
| GET    | `/api/v1/mailboxes/{mailboxId}/folders/{folderId}/mails`               | List mails (`limit`, `offset`, `cached`)   |
| GET    | `/api/v1/mailboxes/{mailboxId}/folders/{folderId}/mails/{mailId}`      | Get mail detail (marks as read)            |
| PATCH  | `/api/v1/mailboxes/{mailboxId}/folders/{folderId}/mails/{mailId}/flag` | Toggle star                                |
| PATCH  | `/api/v1/mailboxes/{mailboxId}/folders/{folderId}/mails/read`          | Mark mails as read / unread                |
| POST   | `/api/v1/mailboxes/{mailboxId}/folders/{folderId}/mails/trash`         | Move mails to trash                        |
| GET    | `/api/v1/mailboxes/{mailboxId}/mails/search`                           | Search the mailbox (`q`, `limit`)          |
| POST   | `/api/v1/mailboxes/{mailboxId}/mails/send`                             | Send a mail                                |

</details>

## Development

```bash
cd frontend
pnpm lint          # ESLint
pnpm format        # Prettier
pnpm typecheck     # tsc --noEmit
```

```bash
cd backend
./gradlew ktlintCheck    # Lint
./gradlew ktlintFormat   # Format
./gradlew test           # Unit and integration tests
```

The integration tests start PostgreSQL with Testcontainers, so Docker (or Podman with a Docker-compatible socket)
must be running.

GitHub Actions runs on pushes to `main` and `feature/*` and on pull requests to `main`:

- `ci.yml` (changes under `frontend/`): type check, lint, format check
- `backend-ci.yml` (changes under `backend/`): ktlint, tests (including the Testcontainers integration tests)

## Contributing

Bug reports and pull requests are welcome. Before opening a pull request, run the lint and test commands in
[Development](#development) for the parts you changed.

## License

Yagimail is released under the [MIT License](LICENSE).
