'use server';

import { serverFetch } from '@/lib/server-fetch';
import { mailFlagPath } from '@/features/emails/api/paths';

export async function toggleFlag(
  mailboxId: string,
  folderId: string,
  mailId: string,
): Promise<{ isStarred: boolean }> {
  const res = await serverFetch(mailFlagPath(mailboxId, folderId, mailId), {
    method: 'PATCH',
  });

  if (!res.ok) {
    throw new Error(`Failed to toggle flag: ${res.status}`);
  }

  return res.json();
}
