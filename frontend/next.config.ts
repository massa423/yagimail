import type { NextConfig } from 'next';

// Rewrites are resolved when the app is built (they are written to
// .next/routes-manifest.json), so for a production build BACKEND_URL must be
// set at build time. The Dockerfile takes it as a build argument.
const backendUrl = process.env.BACKEND_URL ?? 'http://localhost:8080';

const nextConfig: NextConfig = {
  // Self-contained server (.next/standalone) for the Docker image
  output: 'standalone',
  experimental: {
    staleTimes: {
      dynamic: 600,
    },
    // Signup checks the IMAP / SMTP connection before responding, which can take
    // up to the backend's connect + read timeouts for each server. The default
    // rewrite timeout (30s) would cut it off with a generic 500.
    proxyTimeout: 120_000,
  },
  async rewrites() {
    return [
      {
        source: '/api/v1/:path*',
        destination: `${backendUrl}/api/v1/:path*`,
      },
      {
        source: '/api/auth/:path*',
        destination: `${backendUrl}/api/auth/:path*`,
      },
    ];
  },
};

export default nextConfig;
