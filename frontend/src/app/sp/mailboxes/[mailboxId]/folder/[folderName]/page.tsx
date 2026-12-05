import { FolderPageClient } from './folder-page-client';

type FolderPageProps = {
  params: Promise<{
    mailboxId: string;
    folderName: string;
  }>;
};

export default async function FolderPage({ params }: FolderPageProps) {
  const { mailboxId, folderName } = await params;
  const folderId = decodeURIComponent(folderName);

  return <FolderPageClient mailboxId={mailboxId} folderId={folderId} />;
}
