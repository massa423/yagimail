export function mailSearchPath(
  mailboxId: string,
  query: string,
  limit: number,
): string {
  const params = new URLSearchParams({ q: query, limit: String(limit) });
  return `/api/v1/mailboxes/${encodeURIComponent(mailboxId)}/mails/search?${params}`;
}
