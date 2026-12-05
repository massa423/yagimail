import { clientFetch } from '@/lib/client-fetch';
import { type MailItem } from '@/types/mail';
import { mailListPath } from './paths';

export async function fetchMails(
  mailboxId: string,
  folderId: string,
  params: { limit: number; offset: number },
): Promise<MailItem[]> {
  const res = await clientFetch(mailListPath(mailboxId, folderId, params));
  if (!res.ok) {
    throw new Error(`Failed to fetch mails: ${res.status}`);
  }
  return res.json();
}
