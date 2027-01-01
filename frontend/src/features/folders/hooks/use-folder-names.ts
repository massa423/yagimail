'use client';

import { useQuery } from '@tanstack/react-query';
import { fetchFolderSnapshot } from '@/features/folders/api/fetch-folders';
import { queryKeys } from '@/lib/query-keys';

// Folder ID -> the name the folder list shows for it, from the folder list
// the backend saved last time (shared with useFoldersQuery, no mail server
// call). Empty until it loads or if the folders were never fetched
export function useFolderNames(mailboxId: string): Map<string, string> {
  const { data: folders } = useQuery({
    queryKey: queryKeys.folderSnapshot(mailboxId),
    queryFn: () => fetchFolderSnapshot(mailboxId),
    staleTime: Infinity,
    retry: false,
  });
  return new Map((folders ?? []).map((f) => [f.id, f.name]));
}
