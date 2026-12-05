export function folderListPath(mailboxId: string): string {
  return `/api/v1/mailboxes/${encodeURIComponent(mailboxId)}/folders`;
}
