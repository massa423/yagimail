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

Open http://localhost:3000. Unauthenticated users are redirected to `/login`. On the first sign-in with a Google
account, the app asks for the mailbox's IMAP / SMTP settings on `/signup`.

### Environment Variables

| Name                           | Required | Description                                                                                         |
| ------------------------------ | -------- | --------------------------------------------------------------------------------------------------- |
| `NEXT_PUBLIC_GOOGLE_CLIENT_ID` | Yes      | Google OAuth 2.0 Web client ID. Must match the backend's `GOOGLE_CLIENT_ID`. Inlined at build time. |
| `BACKEND_URL`                  | No       | Backend base URL for the rewrites and server-side fetches. Defaults to `http://localhost:8080`.     |

Browser-side requests to `/api/v1/*` and `/api/auth/*` are proxied by the rewrites in `next.config.ts` to
`BACKEND_URL`. The rewrites are resolved when the app is built (`pnpm dev` / `pnpm build`), so a production build
keeps the `BACKEND_URL` it was built with. The rewrite timeout (`proxyTimeout`) is raised to 120 seconds because
signup waits for the backend to check the IMAP / SMTP connection.

### Docker

The `Dockerfile` builds a production image from the standalone output (`output: 'standalone'`, `node server.js`).
Both variables above are build arguments, fixed into the image:

```bash
docker build \
  --build-arg NEXT_PUBLIC_GOOGLE_CLIENT_ID=your-client-id.apps.googleusercontent.com \
  --build-arg BACKEND_URL=http://backend:8080 \
  -t yagimail-frontend .
```

To run the whole app, use `docker compose --profile app up -d --build` from the repository root (see the
[root README](../README.md#quick-start)).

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
- React Hook Form + Zod for the compose and mailbox settings forms
- `@react-oauth/google` for Google Sign-In
- Sonner for toasts

## Routes

| Path                                                           | Description                                            |
| -------------------------------------------------------------- | ------------------------------------------------------ |
| `/login`                                                       | Google Sign-In                                         |
| `/signup`                                                      | Mailbox setup for a new account (needs `signup_token`) |
| `/sp`                                                          | Redirects to the user's first mailbox                  |
| `/sp/mailboxes/[mailboxId]`                                    | Folder list                                            |
| `/sp/mailboxes/[mailboxId]/folder/[folderName]`                | Mail list (infinite scroll)                            |
| `/sp/mailboxes/[mailboxId]/folder/[folderName]/mail/[emailId]` | Mail detail                                            |
| `/sp/mailboxes/[mailboxId]/settings`                           | Mailbox settings and sign-out                          |

## Directory Structure

The code follows [Bulletproof React](https://github.com/alan2207/bulletproof-react):

```
src/
├── app/            # App Router pages (login, signup, sp/...)
├── components/     # Shared components (ui/, providers/)
├── contexts/       # React contexts (auth)
├── features/
│   ├── emails/     # Mail list/detail, compose, API calls (queries and mutations), hooks, schemas
│   ├── folders/    # Folder list
│   └── mailboxes/  # Mailbox settings form (signup / settings), signup API, presets
├── hooks/          # Shared hooks
├── lib/            # Preconfigured libraries (QueryClient, query keys, client / server fetch, cn)
├── types/          # Shared types
├── utils/          # Utility functions
└── middleware.ts   # Redirects to /login without auth_token (or signup_token for /signup)
```

## Data Flow

- **Queries** (folders, mail list, mail detail, mailbox settings) are fetched from the browser with TanStack Query
  through the Next.js rewrites, using `lib/client-fetch.ts`. Query keys are scoped by mailbox (`lib/query-keys.ts`).
- **Mutations** (star, read/unread, trash, send, mailbox settings) are browser calls through the same rewrites
  (`features/*/api/`, `lib/client-fetch.ts`), run by TanStack Query mutations with optimistic updates. Star,
  read/unread and trash share a mutation scope, so they reach the mail server one at a time. Mailbox settings return
  a result object for the errors the form shows instead of throwing. They are not Server Actions: Next.js holds
  client-side navigation while a Server Action is pending, and runs them one at a time.
- **Login and signup** are browser `fetch` calls through the `/api/auth/*` rewrite, because the backend sets the
  `auth_token` / `signup_token` cookies with `Set-Cookie`.
- The `/sp` page loads the mailbox list on the server with `lib/server-fetch.ts`, which forwards the `auth_token`
  cookie to `BACKEND_URL`.
- A `401` from the backend sends the user back to `/login` (`clientFetch` and `serverFetch`).
