import { sameMailboxPath } from '@/utils/navigation';
import { MailDetailPageClient } from './mail-detail-page-client';

type MailDetailPageProps = {
  params: Promise<{
    mailboxId: string;
    folderName: string;
    emailId: string;
  }>;
  searchParams: Promise<{ back?: string | string[] }>;
};

export default async function MailDetailPage({
  params,
  searchParams,
}: MailDetailPageProps) {
  const { mailboxId, folderName, emailId } = await params;
  const { back } = await searchParams;
  const folderId = decodeURIComponent(folderName);

  return (
    <MailDetailPageClient
      mailboxId={mailboxId}
      folderId={folderId}
      emailId={emailId}
      backPath={sameMailboxPath(
        mailboxId,
        typeof back === 'string' ? back : undefined,
      )}
    />
  );
}
