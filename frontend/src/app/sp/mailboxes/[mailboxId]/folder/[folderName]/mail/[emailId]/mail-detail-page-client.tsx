'use client';

import { type ReactNode } from 'react';
import { useRouter } from 'next/navigation';
import { Header, BottomNavigation, LoadError } from '@/components';
import {
  MailDetail as MailDetailComponent,
  MailDetailSkeleton,
} from '@/features/emails';
import { useMailDetailQuery } from '@/features/emails/hooks/use-mail-detail-query';
import { useMarkReadOnOpen } from '@/features/emails/hooks/use-mark-read-on-open';
import { useMoveToTrashMutation } from '@/features/emails/hooks/use-move-to-trash-mutation';
import { useToggleFlagMutation } from '@/features/emails/hooks/use-toggle-flag-mutation';
import { folderRoute, settingsRoute } from '@/utils/navigation';

type MailDetailPageClientProps = {
  mailboxId: string;
  folderId: string;
  emailId: string;
  // Where the back button goes; the mail's folder if not given
  backPath?: string;
};

export function MailDetailPageClient({
  mailboxId,
  folderId,
  emailId,
  backPath = folderRoute(mailboxId, folderId),
}: MailDetailPageClientProps) {
  const {
    data: email,
    isPending,
    refetch,
  } = useMailDetailQuery(mailboxId, folderId, emailId);
  const router = useRouter();
  const toggleFlagMutation = useToggleFlagMutation();
  const moveToTrashMutation = useMoveToTrashMutation();
  useMarkReadOnOpen(mailboxId, folderId, emailId, email);

  // Page for when there is no mail to show yet, keeping the way back
  const pageWithoutMail = (content: ReactNode) => (
    <div className="min-h-screen bg-background">
      <Header title="" showBackButton={true} backPath={backPath} />
      {content}
      <BottomNavigation />
      <div className="h-16"></div>
    </div>
  );

  if (isPending) {
    return pageWithoutMail(<MailDetailSkeleton />);
  }

  // undefined: the request failed (a failed background refetch keeps the
  // cached mail instead). null: the server returned 404.
  if (email === undefined) {
    return pageWithoutMail(
      <LoadError
        message="Could not load the email from the mail server."
        onRetry={() => refetch()}
        settingsHref={settingsRoute(mailboxId)}
      />,
    );
  }

  if (email === null) {
    return pageWithoutMail(
      <div className="flex items-center justify-center h-64">
        <p className="text-muted-foreground">メールが見つかりません</p>
      </div>,
    );
  }

  const handleReplyClick = () => {
    console.log('Reply clicked for email:', emailId);
  };

  const handleForwardClick = () => {
    console.log('Forward clicked for email:', emailId);
  };

  // Goes back without waiting for the mail server: the mail leaves the cached
  // list at once, and the page gone back to shows the result as a toast when
  // the server answers (a failure also puts the mail back; the hook's
  // callbacks still run after this page unmounts).
  // replace: Back should not reopen the trashed mail from the cache
  const handleDeleteClick = () => {
    if (moveToTrashMutation.isPending) return;
    moveToTrashMutation.mutate({ mailboxId, folderId, mailIds: [emailId] });
    router.replace(backPath);
  };

  const handleStarToggle = () => {
    toggleFlagMutation.mutate({ mailboxId, folderId, mailId: emailId });
  };

  return (
    <div className="min-h-screen bg-background">
      <Header title={email.subject} showBackButton={true} backPath={backPath} />

      <MailDetailComponent
        email={email}
        onReplyClick={handleReplyClick}
        onForwardClick={handleForwardClick}
        onDeleteClick={handleDeleteClick}
        isDeleting={moveToTrashMutation.isPending}
        onStarToggle={handleStarToggle}
      />

      <BottomNavigation />

      <div className="h-16"></div>
    </div>
  );
}
