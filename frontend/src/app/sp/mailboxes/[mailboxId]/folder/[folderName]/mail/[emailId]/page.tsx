import { MailDetailPageClient } from './mail-detail-page-client';

type MailDetailPageProps = {
  params: Promise<{
    mailboxId: string;
    folderName: string;
    emailId: string;
  }>;
};

export default async function MailDetailPage({ params }: MailDetailPageProps) {
  const { mailboxId, folderName, emailId } = await params;
  const folderId = decodeURIComponent(folderName);

  return (
    <MailDetailPageClient
      mailboxId={mailboxId}
      folderId={folderId}
      emailId={emailId}
    />
  );
}
