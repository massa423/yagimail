import { clientFetch } from '@/lib/client-fetch';
import { type MailboxInput, type UpdateMailboxResult } from '@/types/mailbox';
import { parseMailboxSaveError } from './parse-mailbox-save-error';
import { mailboxPath } from './paths';

/**
 * Saves the mailbox settings. The backend checks the IMAP / SMTP connection
 * before saving. An empty password keeps the current one.
 *
 * Failures the form shows (connection, invalid settings) are returned instead
 * of thrown, like signUp.
 */
export async function updateMailbox(
  mailboxId: string,
  input: MailboxInput,
): Promise<UpdateMailboxResult> {
  const res = await clientFetch(mailboxPath(mailboxId), {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(input),
  });
  if (res.ok) {
    return { ok: true, mailbox: await res.json() };
  }
  return { ok: false, error: await parseMailboxSaveError(res) };
}
