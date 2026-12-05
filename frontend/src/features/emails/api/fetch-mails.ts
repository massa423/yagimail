import { clientFetch } from '@/lib/client-fetch';
import { type MailItem } from '@/types/mail';
import { mailListPath, mailListSnapshotPath } from './paths';

export async function fetchMails(
  mailboxId: string,
  folderId: string,
  params: { limit: number; offset: number },
): Promise<MailItem[]> {
  const res = await clientFetch(mailListPath(mailboxId, folderId, params));
  if (!res.ok) {
    throw new Error(`Failed to fetch mails: ${res.status}`);
  }
  return res.json();
}

// The newest mails as of the last fetch from the mail server (read and star
// state as of then). null when the folder has never been fetched (204, no body)
export async function fetchMailSnapshot(
  mailboxId: string,
  folderId: string,
  limit: number,
): Promise<MailItem[] | null> {
  const res = await clientFetch(
    mailListSnapshotPath(mailboxId, folderId, limit),
  );
  if (res.status === 204) {
    return null;
  }
  if (!res.ok) {
    throw new Error(`Failed to fetch saved mails: ${res.status}`);
  }
  return res.json();
}
