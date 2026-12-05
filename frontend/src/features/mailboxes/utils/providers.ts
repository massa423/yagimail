import { type MailboxFormValues } from '@/features/mailboxes/schemas/mailbox-form-schema';
import { type MailSecurity, type MailServerTarget } from '@/types/mailbox';

type ServerPreset = { host: string; port: number; security: MailSecurity };

export type FolderNames = { trashFolder: string; sentFolder: string };

export type MailProvider = {
  id: 'gmail' | 'icloud';
  name: string;
  /** What the user needs from the provider before signing up */
  requirement: string;
  imap: ServerPreset;
  smtp: ServerPreset;
  /** Gmail names its folders in the account's display language */
  folderNames: { id: string; label: string; folders: FolderNames }[];
  password: { hint: string; helpLabel: string; helpUrl: string };
};

export type ProviderId = MailProvider['id'] | 'other';

export const MAIL_PROVIDERS: MailProvider[] = [
  {
    id: 'gmail',
    name: 'Gmail',
    requirement: 'App password',
    imap: { host: 'imap.gmail.com', port: 993, security: 'SSL_TLS' },
    smtp: { host: 'smtp.gmail.com', port: 465, security: 'SSL_TLS' },
    folderNames: [
      {
        id: 'en',
        label: 'English',
        folders: {
          trashFolder: '[Gmail]/Trash',
          sentFolder: '[Gmail]/Sent Mail',
        },
      },
      {
        id: 'ja',
        label: '日本語',
        folders: {
          trashFolder: '[Gmail]/ゴミ箱',
          sentFolder: '[Gmail]/送信済みメール',
        },
      },
    ],
    password: {
      hint: 'Use an app password, not your Google account password.',
      helpLabel: 'Create an app password',
      helpUrl: 'https://myaccount.google.com/apppasswords',
    },
  },
  {
    id: 'icloud',
    name: 'iCloud Mail',
    requirement: 'App-specific password',
    imap: { host: 'imap.mail.me.com', port: 993, security: 'SSL_TLS' },
    smtp: { host: 'smtp.mail.me.com', port: 587, security: 'STARTTLS' },
    folderNames: [
      {
        id: 'default',
        label: 'Default',
        folders: {
          trashFolder: 'Deleted Messages',
          sentFolder: 'Sent Messages',
        },
      },
    ],
    password: {
      hint: 'Use an app-specific password, not your Apple Account password.',
      helpLabel: 'Manage your Apple Account',
      helpUrl: 'https://account.apple.com/',
    },
  },
];

export function findProvider(id: ProviderId | null): MailProvider | undefined {
  return MAIL_PROVIDERS.find((p) => p.id === id);
}

/** The provider whose server settings match the saved ones, or 'other'. */
export function detectProvider(values: MailboxFormValues): ProviderId {
  const match = MAIL_PROVIDERS.find((p) =>
    (['imap', 'smtp'] as const).every(
      (target) =>
        values[target].host === p[target].host &&
        values[target].port === p[target].port &&
        values[target].security === p[target].security,
    ),
  );
  return match?.id ?? 'other';
}

/** Folder names to start with: Japanese ones for a Japanese browser, if the provider has them. */
export function preferredFolderNames(provider: MailProvider): FolderNames {
  const japanese = navigator.language.toLowerCase().startsWith('ja');
  const preferred = provider.folderNames.find(
    (names) => japanese && names.id === 'ja',
  );
  return (preferred ?? provider.folderNames[0]).folders;
}

export const DEFAULT_PORTS: Record<
  MailServerTarget,
  Record<MailSecurity, number>
> = {
  imap: { SSL_TLS: 993, STARTTLS: 143 },
  smtp: { SSL_TLS: 465, STARTTLS: 587 },
};
