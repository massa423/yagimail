export const mailboxRoute = (mailboxId: string): string =>
  `/sp/mailboxes/${encodeURIComponent(mailboxId)}`;

export const folderRoute = (mailboxId: string, folderId: string): string =>
  `${mailboxRoute(mailboxId)}/folder/${encodeURIComponent(folderId)}`;

export const mailRoute = (
  mailboxId: string,
  folderId: string,
  mailId: string,
): string =>
  `${folderRoute(mailboxId, folderId)}/mail/${encodeURIComponent(mailId)}`;

export const settingsRoute = (mailboxId: string): string =>
  `${mailboxRoute(mailboxId)}/settings`;
