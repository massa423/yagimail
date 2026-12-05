'use client';

import FolderItem from '@/features/folders/components/folder-item';
import FolderListSkeleton from '@/features/folders/components/folder-list-skeleton';
import { LoadError } from '@/components';
import { Card } from '@/components/ui/card';
import { useFoldersQuery } from '@/features/folders/hooks/use-folders-query';
import { folderRoute, settingsRoute } from '@/utils/navigation';

type FolderListProps = {
  mailboxId: string;
};

export default function FolderList({ mailboxId }: FolderListProps) {
  const { data: folders, isPending, refetch } = useFoldersQuery(mailboxId);

  if (isPending) {
    return <FolderListSkeleton />;
  }

  // A failed background refetch keeps the cached folders, so the error
  // replaces the list only when nothing has been loaded
  if (!folders) {
    return (
      <LoadError
        message="Could not load the folders from the mail server."
        onRetry={() => refetch()}
        settingsHref={settingsRoute(mailboxId)}
      />
    );
  }

  return (
    <div className="p-3">
      <Card className="gap-0 py-0">
        {folders.map((folder, index) => (
          <FolderItem
            key={folder.id}
            folder={folder}
            href={folderRoute(mailboxId, folder.id)}
            isLast={index === folders.length - 1}
          />
        ))}
      </Card>
    </div>
  );
}
