import type { NextConfig } from 'next';

const nextConfig: NextConfig = {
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
        destination: 'http://localhost:8080/api/v1/:path*',
      },
      {
        source: '/api/auth/:path*',
        destination: 'http://localhost:8080/api/auth/:path*',
      },
    ];
  },
};

export default nextConfig;
