import { type MailSecurity, type MailServerTarget } from '@/types/mailbox';

type ServerPreset = { host: string; port: number; security: MailSecurity };

export type MailboxPreset = {
  id: string;
  label: string;
  imap: ServerPreset;
  smtp: ServerPreset;
  trashFolder: string;
  sentFolder: string;
  note: string;
};

const GMAIL_SERVERS = {
  imap: { host: 'imap.gmail.com', port: 993, security: 'SSL_TLS' },
  smtp: { host: 'smtp.gmail.com', port: 465, security: 'SSL_TLS' },
} as const;

const GMAIL_NOTE =
  'Use an app password (Google Account → Security → App passwords). Gmail names its folders in the account’s display language.';

export const MAILBOX_PRESETS: MailboxPreset[] = [
  {
    id: 'gmail',
    label: 'Gmail (English)',
    ...GMAIL_SERVERS,
    trashFolder: '[Gmail]/Trash',
    sentFolder: '[Gmail]/Sent Mail',
    note: GMAIL_NOTE,
  },
  {
    id: 'gmail-ja',
    label: 'Gmail (Japanese)',
    ...GMAIL_SERVERS,
    trashFolder: '[Gmail]/ゴミ箱',
    sentFolder: '[Gmail]/送信済みメール',
    note: GMAIL_NOTE,
  },
  {
    id: 'icloud',
    label: 'iCloud Mail',
    imap: { host: 'imap.mail.me.com', port: 993, security: 'SSL_TLS' },
    smtp: { host: 'smtp.mail.me.com', port: 587, security: 'STARTTLS' },
    trashFolder: 'Deleted Messages',
    sentFolder: 'Sent Messages',
    note: 'Use an app-specific password (Apple Account → Sign-In and Security).',
  },
];

export const DEFAULT_PORTS: Record<
  MailServerTarget,
  Record<MailSecurity, number>
> = {
  imap: { SSL_TLS: 993, STARTTLS: 143 },
  smtp: { SSL_TLS: 465, STARTTLS: 587 },
};
