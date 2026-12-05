export type MailSecurity = 'SSL_TLS' | 'STARTTLS';

export type MailServer = {
  host: string;
  port: number;
  security: MailSecurity;
  username: string;
};

/** A mailbox as returned by the API. Passwords are never returned. */
export type Mailbox = {
  id: string;
  displayName: string;
  emailAddress: string;
  imap: MailServer;
  smtp: MailServer;
  trashFolder: string;
  sentFolder: string;
};

/** Request body for signup and settings updates. */
export type MailboxInput = Omit<Mailbox, 'id' | 'imap' | 'smtp'> & {
  // An empty password keeps the current one when updating.
  imap: MailServer & { password: string };
  smtp: MailServer & { password: string };
};

export type MailServerTarget = 'imap' | 'smtp';

export type MailConnectionFailure =
  | 'auth'
  | 'connect'
  | 'tls'
  | 'host_not_allowed'
  | 'folder_not_found';

/** Why saving mailbox settings failed. */
export type MailboxSaveError =
  | {
      kind: 'connection';
      target: MailServerTarget;
      reason: MailConnectionFailure;
      detail?: string;
    }
  | { kind: 'invalid'; message: string }
  | { kind: 'unknown'; status: number };

export type User = {
  id: string;
  email: string;
  name: string;
};

export type UpdateMailboxResult =
  | { ok: true; mailbox: Mailbox }
  | { ok: false; error: MailboxSaveError };
