# Yagimail

A mobile-first web email client for IMAP/SMTP mailboxes (Gmail, iCloud Mail, etc.).

## Features

- Sign in with Google. On first sign-in, register your mailbox's IMAP / SMTP settings (Gmail and iCloud presets); the connection is checked before saving
- Change the mailbox settings later from the settings screen (passwords are stored encrypted)
- Folder list with unread counts (system folders such as Inbox, Sent, Drafts, Trash are detected automatically)
- Mail list with infinite scroll
- Mail detail with HTML rendering
- Star / unstar, mark as read / unread, move to trash (bulk selection supported)
- Compose and send mail via SMTP (a copy is saved to the Sent folder)

## Tech Stack

### Frontend

- Next.js 15 (App Router, Turbopack) / React 19 / TypeScript
- Tailwind CSS v4 / shadcn/ui (Radix UI)
- TanStack Query / React Hook Form / Zod
- Google Sign-In (`@react-oauth/google`)
- pnpm

### Backend

- Spring Boot 4.0.1 / Kotlin 2.2 / Java 17
- Spring Security (stateless, JWT in an HttpOnly cookie)
- PostgreSQL 18 / Spring JDBC (`JdbcClient`) / Flyway
- Jakarta Mail (IMAP / SMTP)
- Nimbus JOSE + JWT (Google ID token verification, internal JWT)
- Gradle / ktlint / Testcontainers

## How It Works

```
Browser ──(Google Sign-In)──> Google
   │  ID token
   ▼
Next.js (:3000) ──rewrites / Server Actions──> Spring Boot (:8080) ──IMAP/SMTP──> Mail servers
                                                      │
                                                      └──> PostgreSQL (:5432)
```

1. The user signs in with Google on `/login`; the frontend sends the Google ID token to `POST /api/auth/login`.
2. A registered user gets an `auth_token` cookie (HS256 JWT, HttpOnly, SameSite=Strict).
   An unregistered user gets a short-lived `signup_token` cookie and is sent to `/signup`, where they enter the
   IMAP / SMTP settings of their mailbox. `POST /api/auth/signup` checks the connection, creates the user and the
   mailbox, and sets `auth_token`.
3. All `/api/v1/**` endpoints require `auth_token`. Mail endpoints are scoped to a mailbox
   (`/api/v1/mailboxes/{mailboxId}/...`); a mailbox owned by another user returns `404`.

Users and mailboxes are stored in PostgreSQL. Mail server passwords are encrypted with AES-256-GCM
(`CREDENTIALS_ENCRYPTION_KEY`) and never returned by the API. The data model and API support several mailboxes
per user; the UI currently uses one (the mailbox registered at signup).

> **Note:** Set `SIGNUP_ALLOWED_EMAILS` to restrict who can sign up. When it is empty, any Google account can
> create an account on your instance.

## Getting Started

### Prerequisites

- Node.js 24+
- pnpm 10
- JDK 17+
- Docker or Podman (for PostgreSQL, the backend tests and the app images)
- An IMAP/SMTP account (for Gmail, enable 2-Step Verification and create an [app password](https://support.google.com/accounts/answer/185833))
- A Google OAuth 2.0 **Web application** client ID with `http://localhost:3000` added to the authorized JavaScript origins

### Database

```bash
docker compose up -d   # or: docker-compose up -d / podman compose up -d
                       # PostgreSQL 18 on 127.0.0.1:5432 (database / user / password: yagimail)
```

The backend applies the schema with Flyway on startup.

### Backend

The backend reads its configuration from environment variables (`src/main/resources/application.properties` only contains `${...}` placeholders).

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
| `CORS_ALLOWED_ORIGINS`       | No       | `http://localhost:3000`                     | Comma-separated origins the frontend is served on (see below)                 |

Generate the two keys **once** and keep them (e.g. in a `.env` file that is not committed).
Changing `JWT_SECRET` signs everyone out; changing `CREDENTIALS_ENCRYPTION_KEY` makes the stored passwords
unreadable, so every mailbox has to be set up again.

```bash
openssl rand -base64 32   # JWT_SECRET
openssl rand -base64 32   # CREDENTIALS_ENCRYPTION_KEY
```

```bash
cd backend

export GOOGLE_CLIENT_ID=your-client-id.apps.googleusercontent.com
export JWT_SECRET=...                    # generated above
export CREDENTIALS_ENCRYPTION_KEY=...    # generated above
export SIGNUP_ALLOWED_EMAILS=you@gmail.com

./gradlew bootRun
```

The API runs on http://localhost:8080. Mail server settings are not configured here: each user enters them at
signup and can change them on the settings screen.

### Frontend

```bash
cd frontend
pnpm install
cp .env.local.example .env.local   # set NEXT_PUBLIC_GOOGLE_CLIENT_ID
pnpm dev
```

The app runs on http://localhost:3000. See [frontend/README.md](frontend/README.md) for details.

> The Next.js rewrites send browser requests to `BACKEND_URL` (default `http://localhost:8080`) with the browser's
> `Origin` header, so the backend's CORS check applies to them: it rejects requests from origins that are not in
> `CORS_ALLOWED_ORIGINS` (default `http://localhost:3000`) with `403`.

## Running with Docker Compose

`compose.yaml` can also run the whole app from production builds of the frontend and the backend
(`frontend/Dockerfile`, `backend/Dockerfile`). These services are in the `app` profile, so a plain
`docker compose up -d` still starts only PostgreSQL for development.

```bash
cp .env.example .env   # set GOOGLE_CLIENT_ID, JWT_SECRET, CREDENTIALS_ENCRYPTION_KEY and SIGNUP_ALLOWED_EMAILS
docker compose --profile app up -d --build
```

Open http://localhost:3000. Stop it with `docker compose --profile app down` (without `--profile app`, `down`
stops only PostgreSQL and leaves the app running).

- `.env` (not committed) holds the backend variables listed above. `GOOGLE_CLIENT_ID` is also passed to the
  frontend build as `NEXT_PUBLIC_GOOGLE_CLIENT_ID`. Variables missing from `.env` are not passed to the backend, so
  its defaults apply (it does not start without the required ones). `DB_URL` points to the `postgres` service.
- The frontend is published on port 3000 (the same port as `pnpm dev`, so stop that first). The backend is not
  published: only the frontend container reaches it (`http://backend:8080`). PostgreSQL is the same service as in
  development: published on 127.0.0.1:5432, with the same `postgres-data` volume.
- The client ID and `BACKEND_URL` are fixed into the frontend image when it is built. After changing
  `GOOGLE_CLIENT_ID`, rebuild with `--build`.
- The image builds do not run the tests (CI does).
- To serve the app on any origin other than `http://localhost:3000` (another host or port, or HTTPS):
  - Set `CORS_ALLOWED_ORIGINS` in `.env` to that origin (e.g. `https://mail.example.com`; comma-separated for
    several). The frontend forwards the browser's `Origin` header to the backend, which otherwise rejects sign-in and
    signup with `403`.
  - Add it to the authorized JavaScript origins of the Google OAuth client.
  - Set `COOKIE_SECURE=true` when serving over HTTPS.

## API Endpoints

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
| POST   | `/api/v1/mailboxes/{mailboxId}/mails/send`                             | Send a mail                                |

See [docs/openapi.yaml](docs/openapi.yaml) for the full API specification.

## Project Structure

```
yagimail/
├── frontend/                 # Next.js web application
│   ├── Dockerfile            # Production image (standalone output)
│   └── src/
│       ├── app/              # Pages (App Router): login, signup, sp/ (mobile UI)
│       ├── components/       # Shared UI components
│       ├── contexts/         # React contexts (auth)
│       ├── features/         # Feature modules (emails, folders, mailboxes)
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
├── docs/                     # OpenAPI specification
└── .github/workflows/        # CI
```

## Development

### Frontend

```bash
cd frontend

pnpm lint          # ESLint
pnpm format        # Prettier
pnpm typecheck     # tsc --noEmit
```

### Backend

```bash
cd backend

./gradlew ktlintCheck    # Lint
./gradlew ktlintFormat   # Format
./gradlew test           # Unit and integration tests
```

The integration tests start PostgreSQL with Testcontainers, so Docker (or Podman with a Docker-compatible socket)
must be running.

### CI

GitHub Actions runs on pushes to `main` and `feature/*` and on pull requests to `main`:

- `ci.yml` (changes under `frontend/`): type check, lint, format check
- `backend-ci.yml` (changes under `backend/`): ktlint, tests (including the Testcontainers integration tests)

## License

[MIT](LICENSE)
