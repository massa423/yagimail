# Yagimail Frontend

Mobile-first web UI for Yagimail, built with Next.js 15 (App Router) and React 19.
See the [root README](../README.md) for the overall setup, including the backend.

## Requirements

- Node.js 24+
- pnpm 10 (version pinned via `packageManager` in `package.json`)
- The backend running on http://localhost:8080

## Setup

```bash
pnpm install
cp .env.local.example .env.local   # then fill in the values
pnpm dev
```

Open http://localhost:3000. Unauthenticated users are redirected to `/login`.

### Environment Variables

| Name                           | Required | Description                                                                                       |
| ------------------------------ | -------- | ------------------------------------------------------------------------------------------------- |
| `NEXT_PUBLIC_GOOGLE_CLIENT_ID` | Yes      | Google OAuth 2.0 Web client ID. Must match the backend's `GOOGLE_CLIENT_ID`.                      |
| `BACKEND_URL`                  | No       | Backend base URL for Server Actions and server-side fetches. Defaults to `http://localhost:8080`. |

Browser-side requests to `/api/v1/*` and `/api/auth/*` are proxied by the rewrites in
`next.config.ts`, which are hard-coded to `http://localhost:8080`.

## Scripts

| Command             | Description                      |
| ------------------- | -------------------------------- |
| `pnpm dev`          | Start the dev server (Turbopack) |
| `pnpm build`        | Production build (Turbopack)     |
| `pnpm start`        | Start the production server      |
| `pnpm lint`         | Run ESLint                       |
| `pnpm lint:fix`     | Run ESLint with auto-fix         |
| `pnpm format`       | Format with Prettier             |
| `pnpm format:check` | Check formatting with Prettier   |
| `pnpm typecheck`    | Type-check with `tsc --noEmit`   |

CI (`.github/workflows/ci.yml`) runs `typecheck`, `lint`, and `format:check` on changes under `frontend/`.

## Tech Stack

- Next.js 15 (App Router, Turbopack) / React 19 / TypeScript (strict)
- Tailwind CSS v4, shadcn/ui (Radix UI), lucide-react
- TanStack Query for server state (infinite scroll, optimistic updates)
- React Hook Form + Zod for the compose form
- `@react-oauth/google` for Google Sign-In
- Sonner for toasts

## Routes

| Path                                     | Description                 |
| ---------------------------------------- | --------------------------- |
| `/login`                                 | Google Sign-In              |
| `/sp`                                    | Folder list                 |
| `/sp/folder/[folderName]`                | Mail list (infinite scroll) |
| `/sp/folder/[folderName]/mail/[emailId]` | Mail detail                 |

## Directory Structure

The code follows [Bulletproof React](https://github.com/alan2207/bulletproof-react):

```
src/
├── app/            # App Router pages (login, auth/callback, sp/...)
├── components/     # Shared components (ui/, providers/)
├── contexts/       # React contexts (auth)
├── features/
│   ├── emails/     # Mail list/detail, compose, actions (Server Actions), hooks, schemas
│   └── folders/    # Folder list
├── hooks/          # Shared hooks
├── lib/            # Preconfigured libraries (QueryClient, query keys, server fetch, cn)
├── types/          # Shared types
├── utils/          # Utility functions
└── middleware.ts   # Redirects to /login when the auth_token cookie is missing
```

## Data Flow

- **Queries** (folders, mail list, mail detail) are fetched from the browser with TanStack Query
  through the Next.js rewrites.
- **Mutations** (star, read/unread, trash, send) run as Server Actions in `features/emails/actions/`,
  which call the backend at `BACKEND_URL` and forward the `auth_token` cookie via `lib/server-fetch.ts`.
