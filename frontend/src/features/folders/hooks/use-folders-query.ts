'use client';

import { useQuery } from '@tanstack/react-query';
import {
  fetchFolderSnapshot,
  fetchFolders,
} from '@/features/folders/api/fetch-folders';
import { queryKeys } from '@/lib/query-keys';

// Fetching the folders from the mail server takes a while, so until it
// answers, show the list the backend saved last time (back in a few ms).
// If the mail server fetch fails, the saved list gives way to the error.
export function useFoldersQuery(mailboxId: string) {
  const { data: snapshot } = useQuery({
    queryKey: queryKeys.folderSnapshot(mailboxId),
    queryFn: () => fetchFolderSnapshot(mailboxId),
    staleTime: Infinity,
    retry: false,
  });

  return useQuery({
    queryKey: queryKeys.folders(mailboxId),
    queryFn: () => fetchFolders(mailboxId),
    placeholderData: snapshot ?? undefined,
  });
}
