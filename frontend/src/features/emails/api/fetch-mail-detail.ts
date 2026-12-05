import { clientFetch } from '@/lib/client-fetch';
import { type MailDetail } from '@/types/mail';
import { mailDetailPath } from './paths';

export async function fetchMailDetail(
  mailboxId: string,
  folderId: string,
  mailId: string,
): Promise<MailDetail | null> {
  const res = await clientFetch(mailDetailPath(mailboxId, folderId, mailId));
  if (res.status === 404) {
    return null;
  }
  if (!res.ok) {
    throw new Error(`Failed to fetch mail detail: ${res.status}`);
  }
  return res.json();
}
