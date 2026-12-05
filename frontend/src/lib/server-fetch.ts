import { cookies } from 'next/headers';
import { redirect } from 'next/navigation';

export function backendUrl(): string {
  return process.env.BACKEND_URL ?? 'http://localhost:8080';
}

/**
 * fetch for Server Actions and Server Components. Forwards the auth_token
 * cookie to the backend and redirects to the login page on 401.
 */
export async function serverFetch(
  path: string,
  init?: RequestInit,
): Promise<Response> {
  const cookieStore = await cookies();
  const authToken = cookieStore.get('auth_token');

  const headers: Record<string, string> = {
    ...(init?.headers as Record<string, string>),
  };

  if (authToken) {
    headers['Cookie'] = `auth_token=${authToken.value}`;
  }

  const res = await fetch(`${backendUrl()}${path}`, { ...init, headers });
  if (res.status === 401) {
    redirect('/login');
  }
  return res;
}
