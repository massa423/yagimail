# syntax=docker/dockerfile:1

# Production image of the Next.js app (standalone output).
#   docker build \
#     --build-arg NEXT_PUBLIC_GOOGLE_CLIENT_ID=... \
#     --build-arg BACKEND_URL=http://backend:8080 \
#     -t yagimail-frontend .
# Both build arguments are fixed into the image at build time: the client ID is
# inlined into the browser bundle and BACKEND_URL into the rewrites.

FROM node:24-alpine AS base
ENV PNPM_HOME=/pnpm \
    PATH=/pnpm:$PATH \
    COREPACK_ENABLE_DOWNLOAD_PROMPT=0 \
    NEXT_TELEMETRY_DISABLED=1
# Installs the pnpm version pinned by packageManager in package.json
RUN corepack enable
WORKDIR /app

FROM base AS deps
COPY package.json pnpm-lock.yaml ./
RUN --mount=type=cache,id=yagimail-pnpm-store,target=/pnpm/store \
    pnpm install --frozen-lockfile --store-dir /pnpm/store

FROM base AS build
ARG NEXT_PUBLIC_GOOGLE_CLIENT_ID
ARG BACKEND_URL=http://localhost:8080
ENV NEXT_PUBLIC_GOOGLE_CLIENT_ID=$NEXT_PUBLIC_GOOGLE_CLIENT_ID \
    BACKEND_URL=$BACKEND_URL
RUN test -n "$NEXT_PUBLIC_GOOGLE_CLIENT_ID" \
    || { echo 'The NEXT_PUBLIC_GOOGLE_CLIENT_ID build argument is required' >&2; exit 1; }
COPY --from=deps /app/node_modules ./node_modules
COPY . .
# public/ is empty and not tracked by git, so it may not exist in the context
RUN mkdir -p public && pnpm build

FROM node:24-alpine AS runner
ARG BACKEND_URL=http://localhost:8080
ENV NODE_ENV=production \
    NEXT_TELEMETRY_DISABLED=1 \
    HOSTNAME=0.0.0.0 \
    PORT=3000 \
    BACKEND_URL=$BACKEND_URL
WORKDIR /app
COPY --from=build --chown=node:node /app/.next/standalone ./
COPY --from=build --chown=node:node /app/.next/static ./.next/static
COPY --from=build --chown=node:node /app/public ./public
USER node
EXPOSE 3000
CMD ["node", "server.js"]
