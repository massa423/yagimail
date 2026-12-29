import { clientFetch } from '@/lib/client-fetch';
import { type MailSearchResult } from '@/types/mail';
import { mailSearchPath } from './paths';

// A failed search, with the HTTP status (4xx are not worth retrying)
export class MailSearchError extends Error {
  constructor(readonly status: number) {
    super(`Failed to search mails: ${status}`);
    this.name = 'MailSearchError';
  }
}

// Searches the backend's index of the mailbox, without contacting the mail
// server. An empty query only returns the index state (and starts a sync if
// the index is old)
export async function fetchMailSearch(
  mailboxId: string,
  query: string,
  limit: number,
): Promise<MailSearchResult> {
  const res = await clientFetch(mailSearchPath(mailboxId, query, limit));
  if (!res.ok) {
    throw new MailSearchError(res.status);
  }
  return res.json();
}
