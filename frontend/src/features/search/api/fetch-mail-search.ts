import { clientFetch } from '@/lib/client-fetch';
import { type MailSearchResult } from '@/types/mail';
import { mailSearchPath } from './paths';

// Searches the backend's index of all folders, without contacting the mail
// server. An empty query only returns the index state (and starts a sync if
// the index is old)
export async function fetchMailSearch(
  mailboxId: string,
  query: string,
  limit: number,
): Promise<MailSearchResult> {
  const res = await clientFetch(mailSearchPath(mailboxId, query, limit));
  if (!res.ok) {
    throw new Error(`Failed to search mails: ${res.status}`);
  }
  return res.json();
}
