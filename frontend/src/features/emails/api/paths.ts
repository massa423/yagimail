const mailboxPath = (mailboxId: string): string =>
  `/api/v1/mailboxes/${encodeURIComponent(mailboxId)}`;

const folderMailsPath = (mailboxId: string, folderId: string): string =>
  `${mailboxPath(mailboxId)}/folders/${encodeURIComponent(folderId)}/mails`;

export function mailListPath(
  mailboxId: string,
  folderId: string,
  params: { limit: number; offset: number },
): string {
  const { limit, offset } = params;
  return `${folderMailsPath(mailboxId, folderId)}?limit=${limit}&offset=${offset}`;
}

// The first page the backend saved at its last fetch from the mail server,
// returned without contacting the mail server
export function mailListSnapshotPath(
  mailboxId: string,
  folderId: string,
  limit: number,
): string {
  return `${folderMailsPath(mailboxId, folderId)}?limit=${limit}&cached=true`;
}

export function mailDetailPath(
  mailboxId: string,
  folderId: string,
  mailId: string,
): string {
  return `${folderMailsPath(mailboxId, folderId)}/${encodeURIComponent(mailId)}`;
}

export function mailFlagPath(
  mailboxId: string,
  folderId: string,
  mailId: string,
): string {
  return `${mailDetailPath(mailboxId, folderId, mailId)}/flag`;
}

export function markReadPath(mailboxId: string, folderId: string): string {
  return `${folderMailsPath(mailboxId, folderId)}/read`;
}

export function moveToTrashPath(mailboxId: string, folderId: string): string {
  return `${folderMailsPath(mailboxId, folderId)}/trash`;
}

export function sendMailPath(mailboxId: string): string {
  return `${mailboxPath(mailboxId)}/mails/send`;
}
