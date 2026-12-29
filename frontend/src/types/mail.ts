export type FolderType = 'system' | 'user';

export type MailFolder = {
  id: string;
  name: string;
  type: FolderType;
  messagesTotal: number;
  messagesUnread: number;
};

export type MailItem = {
  id: string;
  displayName: string;
  subject: string;
  receivedDate: string;
  isStarred: boolean;
  isRead: boolean;
  senderIcon: string;
};

export type MailDetail = {
  id: string;
  subject: string;
  from: string;
  to: string[];
  cc: string[];
  receivedDate: string;
  isStarred: boolean;
  isRead: boolean;
  bodyText: string | null;
  bodyHtml: string | null;
};

// A mail found by search, with the folder it is in (needed to open it)
export type MailSearchHit = MailItem & {
  folderId: string;
};

export type MailSearchResult = {
  // Newest first
  mails: MailSearchHit[];
  // More mails matched than the limit
  hasMore: boolean;
  // When the backend last finished syncing its search index with the mail
  // server (folders it could not open count if they were synced before). null
  // until the first sync finishes: until then only some mails can be found
  syncedAt: string | null;
  // The backend is syncing the index now; the results fill in as it goes
  syncing: boolean;
  // The backend's last sync failed (e.g. the mail server rejected the
  // password), so the results are as of syncedAt
  syncFailed: boolean;
};
