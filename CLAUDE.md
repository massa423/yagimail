# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Structure

Yagimail is a mobile-first web email client. It is a monorepo with separate frontend and backend directories:

- **frontend/**: Next.js 15 (App Router) + React 19 + TypeScript + Tailwind CSS v4
- **backend/**: Spring Boot 4 + Kotlin REST API. Stores users and their mailboxes (IMAP/SMTP settings) in PostgreSQL and talks to each mailbox's mail servers
- **compose.yaml**: PostgreSQL for local development (`docker compose up -d`). With `--profile app` it also builds and runs the production images of both apps (`frontend/Dockerfile`, `backend/Dockerfile`) on http://localhost:3000, configured by a root `.env` (`.env.example`)
- **docs/openapi.yaml**: API specification — keep it in sync when changing backend endpoints

See `README.md` for setup and the full list of environment variables.

## Commands

### Frontend

```bash
cd frontend

pnpm install          # Install dependencies
pnpm dev              # Dev server with Turbopack (http://localhost:3000)
pnpm build            # Production build
pnpm start            # Start production server
pnpm lint             # ESLint
pnpm lint:fix         # ESLint with auto-fix
pnpm format           # Prettier
pnpm format:check     # Check formatting
pnpm typecheck        # tsc --noEmit
```

Requires `frontend/.env.local` (copy from `.env.local.example`).

### Backend

```bash
cd backend

./gradlew bootRun       # Run the API (http://localhost:8080); needs PostgreSQL (compose.yaml) and env vars, see README.md
./gradlew test          # Unit + integration tests (src/test/resources/application.properties, no env vars needed;
                        # integration tests start PostgreSQL with Testcontainers, so Docker/Podman must be running)
./gradlew ktlintCheck   # Lint
./gradlew ktlintFormat  # Format
```

### Hooks

`.claude/settings.json` has a PostToolUse hook that runs `pnpm lint && pnpm typecheck && pnpm format:check` after every Edit/Write under `frontend/`. Fix any failure it reports before moving on.

## Architecture

### Request / Auth Flow

1. `/login` uses Google Sign-In (`@react-oauth/google`) and posts the ID token to `POST /api/auth/login`.
2. The backend verifies the token (`VerifyGoogleTokenUseCase`, `LoginUseCase`). For a registered user it sets the `auth_token` cookie (HS256 JWT, `typ=access`, sub = user UUID). For an unregistered one it sets a 15-minute `signup_token` (`typ=signup`) and the frontend goes to `/signup`; `SIGNUP_ALLOWED_EMAILS` limits who may sign up. Tokens are issued and parsed by `security/JwtTokenService`, cookies are built by `security/AuthCookies` (HttpOnly, SameSite=Strict).
3. `/signup` posts the first mailbox's settings to `POST /api/auth/signup` (`SignUpUseCase`): it checks the IMAP/SMTP connection, then creates the user and mailbox in one transaction and sets `auth_token`.
4. `JwtCookieFilter` authenticates `/api/v1/**` requests from `auth_token` (principal name = user ID; `Principal.userId()` in controllers). Unauthenticated requests get `401`. `frontend/src/middleware.ts` redirects to `/login` when the cookie is missing (and gates `/signup` on `signup_token`).
5. The browser calls the backend through the rewrites in `frontend/next.config.ts` (`/api/v1/*`, `/api/auth/*` → `BACKEND_URL`, default `http://localhost:8080`; resolved at build time, so the Docker image takes it as a build arg). Queries and mutations alike are functions in `features/*/api/` using `lib/client-fetch.ts`, which sends the user to `/login` on `401`. Login, logout and signup use plain `fetch`, so the backend's `Set-Cookie` reaches the browser. The only server-side call is the mailbox list the `/sp` page loads (`lib/server-fetch.ts`, forwarding the cookie). Don't call the API from Server Actions: while one is pending, Next.js holds client-side navigation, and it runs them one at a time.

### Frontend Code Organization (Bulletproof React)

This project follows [Bulletproof React](https://github.com/alan2207/bulletproof-react) architecture patterns:

```
frontend/src/
├── app/                    # Next.js App Router pages
│   ├── login/              # Google Sign-In page
│   ├── signup/             # Mailbox setup for a new account
│   ├── sp/                 # Mobile-specific pages; /sp redirects to the first mailbox
│   │   └── mailboxes/[mailboxId]/  # folder list, folder/[folderName]/ mail list, .../mail/[emailId]/ detail, search/, settings/
│   └── globals.css         # Global styles
├── components/             # Shared/reusable components
│   ├── ui/                 # UI components (shadcn/ui, header, navigation, icons)
│   └── providers/          # QueryClientProvider
├── features/               # Feature-based modules
│   ├── emails/             # api/ (queries and mutations), components/, hooks/, schemas/, utils/
│   ├── folders/            # api/, components/, hooks/
│   ├── mailboxes/          # Mailbox settings form, signup / update API, presets
│   └── search/             # Mail search: api/, components/, hooks/
├── hooks/                  # Shared custom hooks
├── contexts/               # React contexts (auth)
├── types/                  # TypeScript type definitions
├── utils/                  # Utility functions
├── lib/                    # Preconfigured external libraries (QueryClient, query keys, client/server fetch, cn)
└── middleware.ts           # Auth redirect
```

**Key Rules:**
- **Feature-based architecture**: Group related functionality in `features/` directory
- **Shared resources**: Put reusable components, hooks, types, and utils at root level
- **lib/ directory**: Preconfigured external libraries and thin app-wide wrappers around them (QueryClient, TanStack Query keys, `fetch` wrappers with cookie forwarding and 401 handling, shadcn's `cn`); no feature-specific logic
- **Component co-location**: Keep components, their tests, and styles together
- **Barrel exports**: Use `index.ts` files for clean imports
- **Server state**: Use TanStack Query (`lib/query-keys.ts` for keys, scoped under `mailbox(mailboxId)`); mutations use optimistic updates via `features/emails/utils/cache-helpers.ts`
- **Mail mutations in order**: Mutation hooks that change mails (star, read / unread, trash) set `scope: MAIL_MUTATION_SCOPE` (`features/emails/utils/mail-mutation-scope.ts`), so their requests reach the mail server one at a time (optimistic updates still apply at once). Give new ones the same scope
- **Mailbox scope**: Routes, API paths, query keys and mutation variables all carry `mailboxId`. The UI uses one mailbox per user for now, but don't assume a single mailbox in new code
- **Mutation errors**: Return a result object for failures the UI must show in a form (`updateMailbox`, `signUp`); otherwise throw and let the mutation hook roll back and toast

### Backend Code Organization

Package `com.example.yagimail` (`backend/src/main/kotlin/com/example/yagimail/`) uses a layered / clean-architecture style:

```
config/          # SecurityConfig (stateless, 401 entry point, CORS for CORS_ALLOWED_ORIGINS, default http://localhost:3000; the frontend rewrites forward the browser's Origin, so it must list the origin the frontend is served on)
security/        # JwtTokenService, JwtCookieFilter, AuthCookies, CredentialCipher (AES-GCM for stored passwords)
controller/      # REST controllers + request/response DTOs (auth/ for login/signup/logout), ApiExceptionHandler
usecase/         # One class per use case, with an execute() method; MailboxResolver for ownership checks
domain/
├── model/       # Domain models (User, Mailbox, MailServerSettings, Folder, MailItem, ...) and exceptions
└── gateway/     # Gateway / repository interfaces (MailGateway, MailConnectionVerifier, UserRepository, MailboxRepository, ...)
gateways/        # Implementations: Imap*/Smtp* gateways via MailSessionFactory, Jdbc* repositories
```

- Controllers depend on use cases; use cases depend on `domain/gateway` interfaces; `gateways/` implements them with Jakarta Mail and `JdbcClient`.
- Schema changes are Flyway migrations in `src/main/resources/db/migration/` (`V<n>__description.sql`).
- Mailbox-scoped use cases take `(userId, mailboxId, ...)` and load the mailbox with `MailboxResolver`, which throws `MailboxNotFoundException` (→ 404) for another user's mailbox.
- All mail server connections go through `MailSessionFactory` (TLS verification, timeouts, `MailHostPolicy` rejecting private hosts). Connection failures are `MailConnectionException` (→ 422 with target/reason); other `MessagingException`s → 502 (`ApiExceptionHandler`).
- Mail IDs are IMAP UIDs; folder IDs are IMAP `fullName`s; mailbox and user IDs are UUIDs.
- Each IMAP folder-list fetch is saved per mailbox (`folder_list_snapshots`), and each first page (`offset=0`) of a folder's mail list per mailbox and folder (`mail_list_snapshots`). `GET .../folders?cached=true` and `GET .../mails?cached=true` return them without IMAP (`204` if none yet); the frontend shows them as `placeholderData` until the live list arrives, and the folder page disables mail actions meanwhile. `UpdateMailboxUseCase` deletes both.
- Mail search (`GET .../mails/search`, `SearchMailsUseCase`) never contacts IMAP: it reads `mail_index` (headers, read / star state and an NFKC-normalized lowercase `search_text` per mail; bodies are not indexed) with `LIKE '%term%'` per word. Indexed folders are picked by LIST attributes (`selectIndexFolders`): the `\All` folder plus `\Trash` / `\Junk` when there is one (Gmail), otherwise every folder except `\Flagged` / `\Important`. `MailIndexSyncLauncher` starts `SyncMailIndexUseCase` in the background (per process: one per mailbox, at most once a minute) when a search finds the index stale, and reports the last failure as `syncFailed`; the sync reads IMAP through `MailIndexSource` (read-only), lists every mail's UID and flags, fetches headers only for new UIDs, deletes removed UIDs and updates changed flags (a folder whose UIDVALIDITY changed is rebuilt). `syncedAt` is saved only if every folder that failed had been fully synced before (`mail_index_folders.is_complete`). A sync stops and deletes what it wrote if the mailbox's IMAP settings change while it runs. `MarkReadUseCase`, `ToggleFlagUseCase`, `MoveToTrashUseCase` and `GetMailUseCase` update `mail_index` too, best effort (other changes, e.g. a sent mail or a change on a folder other than the indexed one, show after the next sync); `UpdateMailboxUseCase` deletes it.
- Controller tests use `@WebMvcTest` + `@MockitoBean` and `.asTestUser()` (`TestFixtures.kt`) to set the principal. Integration tests use `@Import(TestcontainersConfiguration::class)`. Test method names are written in Japanese with backticks.

### Frontend Stack
- **Framework**: Next.js 15 with App Router (Turbopack)
- **React**: Version 19
- **Package Manager**: pnpm (version pinned in `package.json`)
- **Styling**: Tailwind CSS v4 with PostCSS, shadcn/ui (Radix UI), lucide-react
- **Data fetching**: TanStack Query
- **Forms**: React Hook Form + Zod
- **TypeScript**: Strict mode enabled
- **Code Quality**: ESLint + Prettier with TypeScript configuration
- **Fonts**: Geist Sans and Geist Mono (Google Fonts)

### Backend Stack
- **Framework**: Spring Boot 4.0.1 (Web MVC, Security, Mail, JDBC, Flyway)
- **Database**: PostgreSQL 18 (Testcontainers in tests)
- **Language**: Kotlin 2.2, JVM toolchain 17
- **Mail**: Jakarta Mail (IMAPS on port 993, SMTP)
- **Auth**: Nimbus JOSE + JWT
- **Build / Lint**: Gradle, ktlint

### Key Configuration
- TypeScript path mapping: `@/*` maps to `./src/*`
- ESLint uses Next.js recommended + core web vitals, React, React Hooks and TypeScript rules
- Prettier: single quotes, trailing commas, 2-space indent
- Backend config lives in `backend/src/main/resources/application.properties` as `${ENV_VAR}` placeholders
- CI (GitHub Actions) runs on pushes to `main` / `feature/*` and PRs to `main`, path-filtered:
  - `.github/workflows/ci.yml`: frontend typecheck, lint, format check
  - `.github/workflows/backend-ci.yml`: backend ktlint, unit tests
- License: MIT (`LICENSE`)
