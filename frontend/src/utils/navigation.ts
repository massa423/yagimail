export const mailboxRoute = (mailboxId: string): string =>
  `/sp/mailboxes/${encodeURIComponent(mailboxId)}`;

export const folderRoute = (mailboxId: string, folderId: string): string =>
  `${mailboxRoute(mailboxId)}/folder/${encodeURIComponent(folderId)}`;

// backPath: where the mail's back button goes instead of its folder (e.g.
// the search results it was opened from)
export const mailRoute = (
  mailboxId: string,
  folderId: string,
  mailId: string,
  backPath?: string,
): string =>
  `${folderRoute(mailboxId, folderId)}/mail/${encodeURIComponent(mailId)}` +
  (backPath ? `?${new URLSearchParams({ back: backPath })}` : '');

// A back path taken from the URL, only if it starts with this mailbox's path
// (so a crafted link cannot send the back button to another site)
export const sameMailboxPath = (
  mailboxId: string,
  path: string | undefined,
): string | undefined =>
  path?.startsWith(`${mailboxRoute(mailboxId)}/`) ? path : undefined;

export const settingsRoute = (mailboxId: string): string =>
  `${mailboxRoute(mailboxId)}/settings`;

export const searchRoute = (mailboxId: string, query = ''): string =>
  `${mailboxRoute(mailboxId)}/search` +
  (query ? `?${new URLSearchParams({ q: query })}` : '');
