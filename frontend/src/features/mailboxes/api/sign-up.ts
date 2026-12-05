import {
  type MailboxInput,
  type MailboxSaveError,
  type User,
} from '@/types/mailbox';
import { parseMailboxSaveError } from './parse-mailbox-save-error';
import { signUpPath } from './paths';

export type SignUpError =
  | MailboxSaveError
  // The signup_token cookie is missing or expired (it lasts 15 minutes)
  | { kind: 'session_expired' }
  | { kind: 'not_allowed' }
  | { kind: 'already_registered' };

export type SignUpResult =
  | { ok: true; user: User }
  | { ok: false; error: SignUpError };

/**
 * Registers the user with their first mailbox.
 *
 * The backend answers with Set-Cookie: auth_token, so this runs in the browser
 * through the /api/auth rewrite (like login). From a Server Action the cookie
 * would stay on the Next.js server.
 */
export async function signUp(mailbox: MailboxInput): Promise<SignUpResult> {
  const res = await fetch(signUpPath(), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    credentials: 'include',
    body: JSON.stringify({ mailbox }),
  });

  if (res.ok) {
    return { ok: true, user: await res.json() };
  }
  switch (res.status) {
    case 401:
      return { ok: false, error: { kind: 'session_expired' } };
    case 403:
      return { ok: false, error: { kind: 'not_allowed' } };
    case 409:
      return { ok: false, error: { kind: 'already_registered' } };
    default:
      return { ok: false, error: await parseMailboxSaveError(res) };
  }
}
