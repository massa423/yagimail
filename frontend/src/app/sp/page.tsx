import { redirect } from 'next/navigation';
import { getMailboxes } from '@/features/mailboxes/api/get-mailboxes';
import { mailboxRoute } from '@/utils/navigation';

// The UI works with one mailbox per user for now, so /sp opens the first one.
// Signup always creates a mailbox, so the list is never empty.
export default async function SpPage() {
  const mailboxes = await getMailboxes();
  if (mailboxes.length === 0) {
    throw new Error('No mailbox is registered for this user');
  }
  redirect(mailboxRoute(mailboxes[0].id));
}
