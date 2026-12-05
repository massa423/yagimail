'use client';

import FolderItem from '@/features/folders/components/folder-item';
import { Card } from '@/components/ui/card';
import { useFoldersQuery } from '@/features/folders/hooks/use-folders-query';
import { folderRoute } from '@/utils/navigation';

type FolderListProps = {
  mailboxId: string;
};

export default function FolderList({ mailboxId }: FolderListProps) {
  const { data: folders } = useFoldersQuery(mailboxId);

  if (!folders) {
    return null;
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
