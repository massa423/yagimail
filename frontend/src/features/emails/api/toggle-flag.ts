import { clientFetch } from '@/lib/client-fetch';
import { mailFlagPath } from './paths';

export async function toggleFlag(
  mailboxId: string,
  folderId: string,
  mailId: string,
): Promise<{ isStarred: boolean }> {
  const res = await clientFetch(mailFlagPath(mailboxId, folderId, mailId), {
    method: 'PATCH',
  });

  if (!res.ok) {
    throw new Error(`Failed to toggle flag: ${res.status}`);
  }

  return res.json();
}
