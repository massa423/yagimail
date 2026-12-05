# Yagimail

A mobile-first web email client that connects to an IMAP/SMTP mailbox (Gmail, Outlook, Yahoo Mail, etc.).

## Features

- Folder list with unread counts (system folders such as Inbox, Sent, Drafts, Trash are detected automatically)
- Mail list with infinite scroll
- Mail detail with HTML rendering
- Star / unstar, mark as read / unread, move to trash (bulk selection supported)
- Compose and send mail via SMTP (a copy is saved to the Sent folder)
- Sign in with Google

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
- Jakarta Mail (IMAP / SMTP)
- Nimbus JOSE + JWT (Google ID token verification, internal JWT)
- Gradle / ktlint

## How It Works

```
Browser ──(Google Sign-In)──> Google
   │  ID token
   ▼
Next.js (:3000) ──rewrites / Server Actions──> Spring Boot (:8080) ──IMAP/SMTP──> Mail server
```

1. The user signs in with Google on `/login`; the frontend sends the Google ID token to `POST /api/auth/login`.
2. The backend verifies the token and sets an `auth_token` cookie (HS256 JWT, HttpOnly, SameSite=Strict).
3. All `/api/v1/**` endpoints require that cookie. The backend accesses the single mailbox configured by the `MAIL_IMAP_*` / `MAIL_SMTP_*` environment variables.

> **Note:** Google Sign-In only gates access to the API. Any Google account that signs in sees the configured mailbox, so run Yagimail only for personal / local use.

## Getting Started

### Prerequisites

- Node.js 24+
- pnpm 10
- JDK 17+
- An IMAP/SMTP account (for Gmail, enable 2-Step Verification and create an [app password](https://support.google.com/accounts/answer/185833))
- A Google OAuth 2.0 **Web application** client ID with `http://localhost:3000` added to the authorized JavaScript origins

### Backend

The backend reads its configuration from environment variables (`src/main/resources/application.properties` only contains `${...}` placeholders).

| Variable                 | Required | Default              | Description                                                 |
| ------------------------ | -------- | -------------------- | ----------------------------------------------------------- |
| `MAIL_IMAP_HOST`         | Yes      |                      | IMAP host (e.g. `imap.gmail.com`). Port 993 / IMAPS is used |
| `MAIL_IMAP_USERNAME`     | Yes      |                      | IMAP username                                               |
| `MAIL_IMAP_PASSWORD`     | Yes      |                      | IMAP password (app password for Gmail)                      |
| `MAIL_IMAP_TRASH`        | No       | `Trash`              | Trash folder name (e.g. `[Gmail]/Trash` for English Gmail)  |
| `MAIL_IMAP_SENT`         | No       | `Sent`               | Folder to save sent mail (e.g. `[Gmail]/Sent Mail`)         |
| `MAIL_SMTP_HOST`         | No       | `smtp.gmail.com`     | SMTP host                                                   |
| `MAIL_SMTP_PORT`         | No       | `587`                | SMTP port                                                   |
| `MAIL_SMTP_USERNAME`     | No       | `MAIL_IMAP_USERNAME` | SMTP username                                               |
| `MAIL_SMTP_PASSWORD`     | No       | `MAIL_IMAP_PASSWORD` | SMTP password                                               |
| `GOOGLE_CLIENT_ID`       | Yes      |                      | Google OAuth client ID (same as the frontend's)             |
| `JWT_SECRET`             | Yes      |                      | Base64-encoded HS256 key, at least 32 bytes after decoding  |
| `JWT_EXPIRATION_SECONDS` | No       | `86400`              | Lifetime of the `auth_token` JWT / cookie                   |

Example (Gmail):

```bash
cd backend

export MAIL_IMAP_HOST=imap.gmail.com
export MAIL_IMAP_USERNAME=your-email@gmail.com
export MAIL_IMAP_PASSWORD=your-app-password
# Gmail folder names depend on the account's display language
export MAIL_IMAP_TRASH='[Gmail]/Trash'
export MAIL_IMAP_SENT='[Gmail]/Sent Mail'
export GOOGLE_CLIENT_ID=your-client-id.apps.googleusercontent.com
export JWT_SECRET=$(openssl rand -base64 32)

./gradlew bootRun
```

The API runs on http://localhost:8080.

### Frontend

```bash
cd frontend
pnpm install
cp .env.local.example .env.local   # set NEXT_PUBLIC_GOOGLE_CLIENT_ID
pnpm dev
```

The app runs on http://localhost:3000. See [frontend/README.md](frontend/README.md) for details.

> The backend's CORS settings and the Next.js rewrites assume `http://localhost:3000` and `http://localhost:8080`.

## API Endpoints

| Method | Path                                             | Description                     |
| ------ | ------------------------------------------------ | ------------------------------- |
| POST   | `/api/auth/login`                                | Sign in with a Google ID token  |
| POST   | `/api/auth/logout`                               | Sign out (clears the cookie)    |
| GET    | `/api/v1/folders`                                | List mail folders               |
| GET    | `/api/v1/folders/{folderId}/mails`               | List mails (`limit`, `offset`)  |
| GET    | `/api/v1/folders/{folderId}/mails/{mailId}`      | Get mail detail (marks as read) |
| PATCH  | `/api/v1/folders/{folderId}/mails/{mailId}/flag` | Toggle star                     |
| PATCH  | `/api/v1/folders/{folderId}/mails/read`          | Mark mails as read / unread     |
| POST   | `/api/v1/folders/{folderId}/mails/trash`         | Move mails to trash             |
| POST   | `/api/v1/mails/send`                             | Send a mail                     |

See [docs/openapi.yaml](docs/openapi.yaml) for the full API specification.

## Project Structure

```
yagimail/
├── frontend/                 # Next.js web application
│   └── src/
│       ├── app/              # Pages (App Router): login, sp/ (mobile UI)
│       ├── components/       # Shared UI components
│       ├── contexts/         # React contexts (auth)
│       ├── features/         # Feature modules (emails, folders)
│       ├── hooks/            # Shared hooks
│       ├── lib/              # Preconfigured libraries (TanStack Query, fetch)
│       ├── types/            # TypeScript type definitions
│       ├── utils/            # Utility functions
│       └── middleware.ts     # Auth redirect
├── backend/                  # Spring Boot API
│   └── src/main/kotlin/com/example/yagimail/
│       ├── config/           # Spring Security / CORS
│       ├── security/         # JWT cookie filter
│       ├── controller/       # REST controllers (auth/ for sign-in)
│       ├── usecase/          # Application logic
│       ├── domain/           # Models and gateway interfaces
│       └── gateways/         # IMAP / SMTP implementations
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
./gradlew test           # Unit tests
```

### CI

GitHub Actions runs on pushes to `main` and `feature/*` and on pull requests to `main`:

- `ci.yml` (changes under `frontend/`): type check, lint, format check
- `backend-ci.yml` (changes under `backend/`): ktlint, unit tests

## License

[MIT](LICENSE)
