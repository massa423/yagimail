import { Header, BottomNavigation } from '@/components';
import { MailDetailSkeleton } from '@/features/emails';

export default function MailDetailLoading() {
  return (
    <div className="min-h-screen bg-background">
      <Header title="" showBackButton={true} />
      <MailDetailSkeleton />
      <BottomNavigation />
      <div className="h-16"></div>
    </div>
  );
}
