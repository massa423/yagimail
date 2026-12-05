# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Structure

Yagimail is a mobile-first web email client. It is a monorepo with separate frontend and backend directories:

- **frontend/**: Next.js 15 (App Router) + React 19 + TypeScript + Tailwind CSS v4
- **backend/**: Spring Boot 4 + Kotlin REST API that talks to a single IMAP/SMTP mailbox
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

./gradlew bootRun       # Run the API (http://localhost:8080); needs env vars, see README.md
./gradlew test          # Unit tests (uses src/test/resources/application.properties, no env vars needed)
./gradlew ktlintCheck   # Lint
./gradlew ktlintFormat  # Format
```

### Hooks

`.claude/settings.json` has a PostToolUse hook that runs `pnpm lint && pnpm typecheck && pnpm format:check` after every Edit/Write under `frontend/`. Fix any failure it reports before moving on.

## Architecture

### Request / Auth Flow

1. `/login` uses Google Sign-In (`@react-oauth/google`) and posts the ID token to `POST /api/auth/login`.
2. The backend verifies the token (`VerifyGoogleTokenUseCase`), issues an HS256 JWT (`IssueJwtUseCase`) and sets it in the `auth_token` cookie (HttpOnly, SameSite=Strict).
3. `JwtCookieFilter` authenticates `/api/v1/**` requests from that cookie. `frontend/src/middleware.ts` redirects to `/login` when the cookie is missing.
4. Browser-side queries go through the rewrites in `frontend/next.config.ts` (`/api/v1/*`, `/api/auth/*` → `http://localhost:8080`). Mutations are Server Actions in `features/emails/actions/` that call `BACKEND_URL` via `lib/server-fetch.ts`, forwarding the cookie.

### Frontend Code Organization (Bulletproof React)

This project follows [Bulletproof React](https://github.com/alan2207/bulletproof-react) architecture patterns:

```
frontend/src/
├── app/                    # Next.js App Router pages
│   ├── login/              # Google Sign-In page
│   ├── auth/callback/      # Legacy callback route (redirects to /login)
│   ├── sp/                 # Mobile-specific pages
│   │   └── folder/         # [folderName]/ mail list, [folderName]/mail/[emailId]/ mail detail
│   └── globals.css         # Global styles
├── components/             # Shared/reusable components
│   ├── ui/                 # UI components (shadcn/ui, header, navigation, icons)
│   └── providers/          # QueryClientProvider
├── features/               # Feature-based modules
│   ├── emails/             # actions/ (Server Actions), api/, components/, hooks/, schemas/, utils/
│   └── folders/            # api/, components/, hooks/
├── hooks/                  # Shared custom hooks
├── contexts/               # React contexts (auth)
├── types/                  # TypeScript type definitions
├── utils/                  # Utility functions
├── lib/                    # Preconfigured external libraries (QueryClient, query keys, server fetch, cn)
└── middleware.ts           # Auth redirect
```

**Key Rules:**
- **Feature-based architecture**: Group related functionality in `features/` directory
- **Shared resources**: Put reusable components, hooks, types, and utils at root level
- **lib/ directory**: Preconfigured external libraries and thin app-wide wrappers around them (QueryClient, TanStack Query keys, server-side `fetch` with cookie forwarding, shadcn's `cn`); no feature-specific logic
- **Component co-location**: Keep components, their tests, and styles together
- **Barrel exports**: Use `index.ts` files for clean imports
- **Server state**: Use TanStack Query (`lib/query-keys.ts` for keys); mutations use optimistic updates via `features/emails/utils/cache-helpers.ts`

### Backend Code Organization

Package `com.example.yagimail` (`backend/src/main/kotlin/com/example/yagimail/`) uses a layered / clean-architecture style:

```
config/          # SecurityConfig (stateless, CORS for http://localhost:3000)
security/        # JwtCookieFilter
controller/      # REST controllers + request/response DTOs (auth/ for login/logout)
usecase/         # One class per use case, with an execute() method
domain/
├── model/       # Domain models (Folder, MailItem, MailDetail, OutgoingMail, AuthUser)
└── gateway/     # Gateway interfaces (FolderGateway, MailGateway, MailSenderGateway)
gateways/        # Implementations: ImapFolderGateway, ImapMailGateway, SmtpMailGateway
```

- Controllers depend on use cases; use cases depend on `domain/gateway` interfaces; `gateways/` implements them with Jakarta Mail.
- Mail IDs are IMAP UIDs; folder IDs are IMAP `fullName`s.
- Controller tests use `@WebMvcTest` + `@MockitoBean`. Test method names are written in Japanese with backticks.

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
- **Framework**: Spring Boot 4.0.1 (Web MVC, Security, Mail)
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
