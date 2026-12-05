import { Header, BottomNavigation } from '@/components';
import { FolderListSkeleton } from '@/features/folders';

export default function MailboxLoading() {
  return (
    <div className="min-h-screen bg-background">
      <Header title="Yagimail" />
      <FolderListSkeleton />
      <BottomNavigation />
      <div className="h-16"></div>
    </div>
  );
}
