'use client';

import { Header, BottomNavigation } from '@/components';
import {
  MailDetail as MailDetailComponent,
  MailDetailSkeleton,
} from '@/features/emails';
import { useMailDetailQuery } from '@/features/emails/hooks/use-mail-detail-query';
import { useMarkReadOnOpen } from '@/features/emails/hooks/use-mark-read-on-open';
import { useToggleFlagMutation } from '@/features/emails/hooks/use-toggle-flag-mutation';
import { folderRoute } from '@/utils/navigation';

type MailDetailPageClientProps = {
  mailboxId: string;
  folderId: string;
  emailId: string;
};

export function MailDetailPageClient({
  mailboxId,
  folderId,
  emailId,
}: MailDetailPageClientProps) {
  const { data: email, isPending } = useMailDetailQuery(
    mailboxId,
    folderId,
    emailId,
  );
  const toggleFlagMutation = useToggleFlagMutation();
  useMarkReadOnOpen(mailboxId, folderId, emailId, email);

  if (isPending) {
    return (
      <div className="min-h-screen bg-background">
        <Header
          title=""
          showBackButton={true}
          backPath={folderRoute(mailboxId, folderId)}
        />
        <MailDetailSkeleton />
        <BottomNavigation />
        <div className="h-16"></div>
      </div>
    );
  }

  if (!email) {
    return (
      <div className="min-h-screen bg-background flex items-center justify-center">
        <p className="text-muted-foreground">メールが見つかりません</p>
      </div>
    );
  }

  const handleReplyClick = () => {
    console.log('Reply clicked for email:', emailId);
  };

  const handleForwardClick = () => {
    console.log('Forward clicked for email:', emailId);
  };

  const handleDeleteClick = () => {
    console.log('Delete clicked for email:', emailId);
  };

  const handleStarToggle = () => {
    toggleFlagMutation.mutate({ mailboxId, folderId, mailId: emailId });
  };

  return (
    <div className="min-h-screen bg-background">
      <Header
        title={email.subject}
        showBackButton={true}
        backPath={folderRoute(mailboxId, folderId)}
      />

      <MailDetailComponent
        email={email}
        onReplyClick={handleReplyClick}
        onForwardClick={handleForwardClick}
        onDeleteClick={handleDeleteClick}
        onStarToggle={handleStarToggle}
      />

      <BottomNavigation />

      <div className="h-16"></div>
    </div>
  );
}
