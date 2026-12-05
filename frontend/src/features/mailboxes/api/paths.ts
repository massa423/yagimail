export function mailboxListPath(): string {
  return '/api/v1/mailboxes';
}

export function mailboxPath(mailboxId: string): string {
  return `${mailboxListPath()}/${encodeURIComponent(mailboxId)}`;
}

export function signUpPath(): string {
  return '/api/auth/signup';
}
