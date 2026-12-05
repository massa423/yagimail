'use server';

import { serverFetch } from '@/lib/server-fetch';
import { parseMailboxSaveError } from '@/features/mailboxes/api/parse-mailbox-save-error';
import { mailboxPath } from '@/features/mailboxes/api/paths';
import { type MailboxInput, type UpdateMailboxResult } from '@/types/mailbox';

/**
 * Saves the mailbox settings. The backend checks the IMAP / SMTP connection
 * before saving. An empty password keeps the current one.
 *
 * Failures are returned instead of thrown: in production builds a thrown
 * Server Action error reaches the client without its message.
 */
export async function updateMailbox(
  mailboxId: string,
  input: MailboxInput,
): Promise<UpdateMailboxResult> {
  const res = await serverFetch(mailboxPath(mailboxId), {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(input),
  });
  if (res.ok) {
    return { ok: true, mailbox: await res.json() };
  }
  return { ok: false, error: await parseMailboxSaveError(res) };
}
