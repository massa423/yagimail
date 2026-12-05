import { z } from 'zod';
import { type Mailbox, type MailboxInput } from '@/types/mailbox';

// Same rules as the backend (MailboxInput.kt)
const HOST_PATTERN =
  /^[A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?(\.[A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?)*$/;
const MAX_DISPLAY_NAME_LENGTH = 100;

const required = (message: string) =>
  z.string().trim().min(1, { error: message });

const serverSchema = z.object({
  host: required('Enter the server host').regex(HOST_PATTERN, {
    error: 'Enter a host name such as imap.example.com',
  }),
  port: z
    .number({ error: 'Enter a port number' })
    .int({ error: 'Enter a port number' })
    .min(1, { error: 'Enter a port between 1 and 65535' })
    .max(65535, { error: 'Enter a port between 1 and 65535' }),
  security: z.enum(['SSL_TLS', 'STARTTLS']),
  username: z.string().trim(),
  password: z.string(),
});

/**
 * Schema for the mailbox settings form.
 *
 * @param requirePasswords true at signup. When editing, an empty password keeps
 *   the current one.
 */
export function mailboxFormSchema({
  requirePasswords,
}: {
  requirePasswords: boolean;
}) {
  return z
    .object({
      displayName: z
        .string()
        .trim()
        .max(MAX_DISPLAY_NAME_LENGTH, {
          error: `Use ${MAX_DISPLAY_NAME_LENGTH} characters or fewer`,
        }),
      emailAddress: z
        .string()
        .trim()
        .pipe(z.email({ error: 'Enter a valid email address' })),
      imap: serverSchema,
      smtp: serverSchema,
      // When true, the SMTP user name and password are taken from IMAP
      smtpUsesImapCredentials: z.boolean(),
      trashFolder: required('Enter the trash folder name'),
      sentFolder: required('Enter the sent folder name'),
    })
    .superRefine((values, ctx) => {
      const requireField = (
        value: string,
        path: [string, string],
        message: string,
      ) => {
        if (value.length === 0) {
          ctx.addIssue({ code: 'custom', path, message });
        }
      };
      const targets = values.smtpUsesImapCredentials
        ? (['imap'] as const)
        : (['imap', 'smtp'] as const);
      for (const target of targets) {
        requireField(
          values[target].username,
          [target, 'username'],
          'Enter the user name',
        );
        if (requirePasswords) {
          requireField(
            values[target].password,
            [target, 'password'],
            'Enter the password',
          );
        }
      }
    })
    .transform(
      ({ smtpUsesImapCredentials, ...values }): MailboxInput => ({
        ...values,
        smtp: smtpUsesImapCredentials
          ? {
              ...values.smtp,
              username: values.imap.username,
              password: values.imap.password,
            }
          : values.smtp,
      }),
    );
}

export type MailboxFormValues = z.input<ReturnType<typeof mailboxFormSchema>>;

export function emptyMailboxFormValues(account?: {
  name?: string;
  email?: string;
}): MailboxFormValues {
  const email = account?.email ?? '';
  return {
    displayName: account?.name ?? '',
    emailAddress: email,
    imap: {
      host: '',
      port: 993,
      security: 'SSL_TLS',
      username: email,
      password: '',
    },
    smtp: {
      host: '',
      port: 465,
      security: 'SSL_TLS',
      username: email,
      password: '',
    },
    smtpUsesImapCredentials: true,
    trashFolder: '',
    sentFolder: '',
  };
}

/** Form values for editing a saved mailbox. Passwords start empty (= keep). */
export function mailboxToFormValues(mailbox: Mailbox): MailboxFormValues {
  return {
    displayName: mailbox.displayName,
    emailAddress: mailbox.emailAddress,
    imap: { ...mailbox.imap, password: '' },
    smtp: { ...mailbox.smtp, password: '' },
    smtpUsesImapCredentials: mailbox.imap.username === mailbox.smtp.username,
    trashFolder: mailbox.trashFolder,
    sentFolder: mailbox.sentFolder,
  };
}
