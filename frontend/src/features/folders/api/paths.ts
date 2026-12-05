export function folderListPath(mailboxId: string): string {
  return `/api/v1/mailboxes/${encodeURIComponent(mailboxId)}/folders`;
}

// The list the backend saved at its last fetch from the mail server, returned
// without contacting the mail server
export function folderListSnapshotPath(mailboxId: string): string {
  return `${folderListPath(mailboxId)}?cached=true`;
}
