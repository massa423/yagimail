import { serverFetch } from '@/lib/server-fetch';
import { type Mailbox } from '@/types/mailbox';
import { mailboxListPath } from './paths';

/** Lists the signed-in user's mailboxes. For Server Components. */
export async function getMailboxes(): Promise<Mailbox[]> {
  const res = await serverFetch(mailboxListPath());
  if (!res.ok) {
    throw new Error(`Failed to fetch mailboxes: ${res.status}`);
  }
  const data: { mailboxes: Mailbox[] } = await res.json();
  return data.mailboxes;
}
