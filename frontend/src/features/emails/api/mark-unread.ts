import { clientFetch } from '@/lib/client-fetch';
import { markReadPath } from './paths';

export async function markUnread(
  mailboxId: string,
  folderId: string,
  mailIds: string[],
): Promise<void> {
  const res = await clientFetch(markReadPath(mailboxId, folderId), {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ mailIds, isRead: false }),
  });
  if (!res.ok) {
    throw new Error(`Failed to mark mails as unread: ${res.status}`);
  }
}
