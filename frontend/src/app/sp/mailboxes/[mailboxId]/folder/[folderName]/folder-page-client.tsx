'use client';

import { useState } from 'react';
import { CheckSquare, Square, MinusSquare } from 'lucide-react';
import { toast } from 'sonner';
import { Header, BottomNavigation, LoadError } from '@/components';
import { MailList, MailListSkeleton } from '@/features/emails';
import MailActionBar from '@/features/emails/components/mail-action-bar';
import { useMailsQuery } from '@/features/emails/hooks/use-mails-query';
import { useToggleFlagMutation } from '@/features/emails/hooks/use-toggle-flag-mutation';
import { useMarkReadMutation } from '@/features/emails/hooks/use-mark-read-mutation';
import { useMoveToTrashMutation } from '@/features/emails/hooks/use-move-to-trash-mutation';
import { mailboxRoute, settingsRoute } from '@/utils/navigation';

type FolderPageClientProps = {
  mailboxId: string;
  folderId: string;
};

export function FolderPageClient({
  mailboxId,
  folderId,
}: FolderPageClientProps) {
  const [selectedIds, setSelectedIds] = useState<Set<string>>(new Set());
  const {
    data,
    fetchNextPage,
    hasNextPage,
    isFetchingNextPage,
    isFetchNextPageError,
    isPending,
    isPlaceholderData,
    refetch,
  } = useMailsQuery(mailboxId, folderId);
  const emails = data?.pages.flat() ?? [];
  // The list saved at the last visit is shown until the mail server answers.
  // Mail actions wait for the live list: they cancel the request for it, and
  // their optimistic updates have no list to change yet
  const canAct = !isPlaceholderData;

  const toggleFlagMutation = useToggleFlagMutation();
  const markReadMutation = useMarkReadMutation();
  const moveToTrashMutation = useMoveToTrashMutation();

  const loadMore = () => {
    if (hasNextPage && !isFetchingNextPage) {
      fetchNextPage();
    }
  };

  const handleSelect = (emailId: string) => {
    setSelectedIds((prev) => {
      const next = new Set(prev);
      if (next.has(emailId)) {
        next.delete(emailId);
      } else {
        next.add(emailId);
      }
      return next;
    });
  };

  const handleStarClick = (emailId: string) => {
    toggleFlagMutation.mutate({ mailboxId, folderId, mailId: emailId });
  };

  const handleMarkRead = () => {
    const ids = Array.from(selectedIds);
    setSelectedIds(new Set());
    markReadMutation.mutate({
      mailboxId,
      folderId,
      mailIds: ids,
      isRead: true,
    });
  };

  const handleMarkUnread = () => {
    const ids = Array.from(selectedIds);
    setSelectedIds(new Set());
    markReadMutation.mutate({
      mailboxId,
      folderId,
      mailIds: ids,
      isRead: false,
    });
  };

  const handleMoveToTrash = () => {
    const ids = Array.from(selectedIds);
    setSelectedIds(new Set());
    moveToTrashMutation.mutate({ mailboxId, folderId, mailIds: ids });
  };

  const handleSelectAll = () => {
    const allIds = emails.map((e) => e.id);
    const allLoadedSelected =
      allIds.length > 0 && allIds.every((id) => selectedIds.has(id));
    setSelectedIds(allLoadedSelected ? new Set() : new Set(allIds));
  };

  const handleReport = () => {
    setSelectedIds(new Set());
    toast('通報しました');
  };

  const selectedCount = selectedIds.size;
  const allSelected = selectedCount > 0 && selectedCount === emails.length;
  const someSelected = selectedCount > 0 && selectedCount < emails.length;

  const selectAllBar = (
    <div className="border-t">
      <button
        className="flex items-center gap-2 px-4 py-2 w-full text-sm text-muted-foreground hover:text-foreground hover:bg-muted/50 transition-colors disabled:pointer-events-none disabled:opacity-50"
        onClick={handleSelectAll}
        disabled={!data || !canAct}
        aria-label={allSelected ? '全て選択解除' : '全て選択'}
      >
        {allSelected ? (
          <CheckSquare className="w-5 h-5 text-primary" />
        ) : someSelected ? (
          <MinusSquare className="w-5 h-5 text-primary" />
        ) : (
          <Square className="w-5 h-5" />
        )}
        <span>{allSelected ? '全て選択解除' : '全て選択'}</span>
      </button>
    </div>
  );

  return (
    <div className="min-h-screen bg-background">
      <Header
        title={selectedCount > 0 ? `${selectedCount}件選択中` : folderId}
        showBackButton={true}
        backPath={mailboxRoute(mailboxId)}
        bottomContent={selectAllBar}
      />

      {isPending ? (
        <MailListSkeleton />
      ) : !data ? (
        // A failed background refetch keeps the cached mails, so the error
        // replaces the list only when nothing has been loaded
        <LoadError
          message="Could not load the emails from the mail server."
          onRetry={() => refetch()}
          settingsHref={settingsRoute(mailboxId)}
        />
      ) : (
        <MailList
          emails={emails}
          mailboxId={mailboxId}
          folderId={folderId}
          onStarClick={canAct ? handleStarClick : undefined}
          selectedIds={selectedIds}
          onSelect={canAct ? handleSelect : undefined}
          onLoadMore={loadMore}
          // Stop infinite scroll from re-requesting a failed page on its own;
          // the user retries it with the button instead
          hasMore={hasNextPage && !isFetchNextPageError}
          isLoadingMore={isFetchingNextPage}
          loadMoreFailed={isFetchNextPageError && !isFetchingNextPage}
        />
      )}

      {selectedIds.size === 0 && <BottomNavigation />}

      {selectedIds.size > 0 && (
        <MailActionBar
          selectedCount={selectedIds.size}
          onMarkRead={handleMarkRead}
          onMarkUnread={handleMarkUnread}
          onMoveToTrash={handleMoveToTrash}
          onReport={handleReport}
        />
      )}

      <div className="h-16"></div>
    </div>
  );
}
