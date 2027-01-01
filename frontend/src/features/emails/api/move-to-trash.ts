import { clientFetch } from '@/lib/client-fetch';
import { moveToTrashPath } from './paths';

export async function moveToTrash(
  mailboxId: string,
  folderId: string,
  mailIds: string[],
): Promise<void> {
  const res = await clientFetch(moveToTrashPath(mailboxId, folderId), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ mailIds }),
  });
  if (!res.ok) {
    throw new Error(`Failed to move mails to trash: ${res.status}`);
  }
}
