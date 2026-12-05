import { Header, BottomNavigation } from '@/components';
import { MailListSkeleton } from '@/features/emails';

export default function FolderLoading() {
  return (
    <div className="min-h-screen bg-background">
      <Header title="" showBackButton={true} backPath="/sp" />
      <MailListSkeleton />
      <BottomNavigation />
      <div className="h-16"></div>
    </div>
  );
}
