import { Header, BottomNavigation } from '@/components';
import { FolderList } from '@/features/folders';

type MailboxPageProps = {
  params: Promise<{ mailboxId: string }>;
};

export default async function MailboxPage({ params }: MailboxPageProps) {
  const { mailboxId } = await params;

  return (
    <div className="min-h-screen bg-background">
      <Header title="Yagimail" />
      <FolderList mailboxId={mailboxId} />
      <BottomNavigation />

      <div className="h-16"></div>
    </div>
  );
}
