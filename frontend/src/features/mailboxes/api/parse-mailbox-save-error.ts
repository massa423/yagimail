import {
  type MailboxSaveError,
  type MailConnectionFailure,
  type MailServerTarget,
} from '@/types/mailbox';

type ErrorBody = {
  error?: string;
  message?: string;
  target?: string;
  reason?: string;
  detail?: string;
};

const TARGETS: readonly string[] = [
  'imap',
  'smtp',
] satisfies MailServerTarget[];
const REASONS: readonly string[] = [
  'auth',
  'connect',
  'tls',
  'host_not_allowed',
  'folder_not_found',
] satisfies MailConnectionFailure[];

/** Turns a failed signup / mailbox update response into a MailboxSaveError. */
export async function parseMailboxSaveError(
  res: Response,
): Promise<MailboxSaveError> {
  // A 5xx from the proxy or the backend may not be JSON
  const body: ErrorBody | null = await res.json().catch(() => null);

  if (
    res.status === 422 &&
    body?.error === 'mail_connection_failed' &&
    TARGETS.includes(body.target ?? '') &&
    REASONS.includes(body.reason ?? '')
  ) {
    return {
      kind: 'connection',
      target: body.target as MailServerTarget,
      reason: body.reason as MailConnectionFailure,
      detail: body.detail,
    };
  }
  if (res.status === 400) {
    return {
      kind: 'invalid',
      message: body?.message ?? 'Some of the settings are invalid.',
    };
  }
  return { kind: 'unknown', status: res.status };
}
