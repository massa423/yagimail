import { clientFetch } from '@/lib/client-fetch';
import { type Mailbox } from '@/types/mailbox';
import { mailboxPath } from './paths';

export async function fetchMailbox(mailboxId: string): Promise<Mailbox | null> {
  const res = await clientFetch(mailboxPath(mailboxId));
  if (res.status === 404) {
    return null;
  }
  if (!res.ok) {
    throw new Error(`Failed to fetch mailbox: ${res.status}`);
  }
  return res.json();
}
