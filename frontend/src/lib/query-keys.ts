// Everything read from a mailbox lives under mailbox(mailboxId), so invalidating
// that key refreshes the mailbox settings together with its folders and mails.
export const queryKeys = {
  me: () => ['me'] as const,
  mailboxes: () => ['mailboxes'] as const,
  mailbox: (mailboxId: string) => ['mailbox', mailboxId] as const,
  folders: (mailboxId: string) => ['mailbox', mailboxId, 'folders'] as const,
  // Not under folders(mailboxId): mail mutations cancel and refetch that key,
  // and the saved list has nothing new to give them
  folderSnapshot: (mailboxId: string) =>
    ['mailbox', mailboxId, 'folder-snapshot'] as const,
  mailsInFolder: (mailboxId: string, folderId: string) =>
    ['mailbox', mailboxId, 'folders', folderId, 'mails'] as const,
  mailsInFolderInfinite: (mailboxId: string, folderId: string, limit: number) =>
    [
      'mailbox',
      mailboxId,
      'folders',
      folderId,
      'mails',
      'infinite',
      { limit },
    ] as const,
  // Not under folders(mailboxId) either, for the same reason as folderSnapshot
  mailListSnapshots: (mailboxId: string) =>
    ['mailbox', mailboxId, 'mail-list-snapshot'] as const,
  mailListSnapshot: (mailboxId: string, folderId: string, limit: number) =>
    ['mailbox', mailboxId, 'mail-list-snapshot', folderId, { limit }] as const,
  mailDetail: (mailboxId: string, folderId: string, mailId: string) =>
    ['mailbox', mailboxId, 'folders', folderId, 'mails', mailId] as const,
  // Not under folders(mailboxId): mail mutations don't update the search
  // results, which are refetched whenever the search page opens instead
  // (moving to trash also refetches them once it settles)
  mailSearches: (mailboxId: string) =>
    ['mailbox', mailboxId, 'search'] as const,
  mailSearch: (mailboxId: string, query: string, limit: number) =>
    ['mailbox', mailboxId, 'search', { query, limit }] as const,
};
