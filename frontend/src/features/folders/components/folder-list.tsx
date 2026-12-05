'use client';

import Link from 'next/link';
import FolderItem from '@/features/folders/components/folder-item';
import FolderListSkeleton from '@/features/folders/components/folder-list-skeleton';
import { Card } from '@/components/ui/card';
import { useFoldersQuery } from '@/features/folders/hooks/use-folders-query';
import { folderRoute, settingsRoute } from '@/utils/navigation';

type FolderListProps = {
  mailboxId: string;
};

export default function FolderList({ mailboxId }: FolderListProps) {
  const { data: folders, isError } = useFoldersQuery(mailboxId);

  // Typically the mail server is down or the saved password no longer works
  if (isError) {
    return (
      <p className="p-6 text-center text-sm text-muted-foreground">
        Could not load the folders from the mail server.{' '}
        <Link
          href={settingsRoute(mailboxId)}
          className="font-medium text-foreground underline"
        >
          Check the mailbox settings
        </Link>
      </p>
    );
  }

  if (!folders) {
    return <FolderListSkeleton />;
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
