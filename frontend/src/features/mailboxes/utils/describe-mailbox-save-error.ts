import { type MailboxSaveError, type MailServerTarget } from '@/types/mailbox';

const SERVER_NAMES: Record<MailServerTarget, string> = {
  imap: 'incoming mail (IMAP) server',
  smtp: 'outgoing mail (SMTP) server',
};

export function describeMailboxSaveError(error: MailboxSaveError): string {
  switch (error.kind) {
    case 'invalid':
      return error.message;
    case 'unknown':
      return `Could not save the settings (status ${error.status}). Try again later.`;
    case 'connection': {
      const server = SERVER_NAMES[error.target];
      switch (error.reason) {
        case 'auth':
          return `Could not sign in to the ${server}. Check the user name and password. Gmail and iCloud need an app password.`;
        case 'connect':
          return `Could not connect to the ${server}. Check the host and port.`;
        case 'tls':
          return `Could not open a secure connection to the ${server}. Check the security setting and port.`;
        case 'host_not_allowed':
          return `The ${server} host points to a private or local address, which is not allowed.`;
        case 'folder_not_found':
          return `The folder "${error.detail ?? ''}" was not found on the IMAP server. Check the folder names.`;
      }
    }
  }
}
