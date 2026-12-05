'use server';

import { serverFetch } from '@/lib/server-fetch';
import { markReadPath } from '@/features/emails/api/paths';

export async function markUnread(
  mailboxId: string,
  folderId: string,
  mailIds: string[],
): Promise<void> {
  const res = await serverFetch(markReadPath(mailboxId, folderId), {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ mailIds, isRead: false }),
  });
  if (!res.ok) {
    throw new Error(`Failed to mark mails as unread: ${res.status}`);
  }
}
