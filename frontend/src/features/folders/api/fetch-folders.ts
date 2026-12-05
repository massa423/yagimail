import { clientFetch } from '@/lib/client-fetch';
import { type MailFolder } from '@/types/mail';
import { folderListPath, folderListSnapshotPath } from './paths';

type FolderListResponse = { folders: MailFolder[]; syncedAt: string };

export async function fetchFolders(mailboxId: string): Promise<MailFolder[]> {
  const res = await clientFetch(folderListPath(mailboxId));
  if (!res.ok) {
    throw new Error(`Failed to fetch folders: ${res.status}`);
  }
  const data: FolderListResponse = await res.json();
  return data.folders;
}

// Counts are as of the last fetch from the mail server. null when the folders
// have never been fetched (204, no body)
export async function fetchFolderSnapshot(
  mailboxId: string,
): Promise<MailFolder[] | null> {
  const res = await clientFetch(folderListSnapshotPath(mailboxId));
  if (res.status === 204) {
    return null;
  }
  if (!res.ok) {
    throw new Error(`Failed to fetch saved folders: ${res.status}`);
  }
  const data: FolderListResponse = await res.json();
  return data.folders;
}
