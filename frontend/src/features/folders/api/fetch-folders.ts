import { clientFetch } from '@/lib/client-fetch';
import { type MailFolder } from '@/types/mail';
import { folderListPath } from './paths';

export async function fetchFolders(mailboxId: string): Promise<MailFolder[]> {
  const res = await clientFetch(folderListPath(mailboxId));
  if (!res.ok) {
    throw new Error(`Failed to fetch folders: ${res.status}`);
  }
  const data: { folders: MailFolder[] } = await res.json();
  return data.folders;
}
