'use client';

import { useQuery } from '@tanstack/react-query';
import { fetchFolders } from '@/features/folders/api/fetch-folders';
import { queryKeys } from '@/lib/query-keys';

export function useFoldersQuery(mailboxId: string) {
  return useQuery({
    queryKey: queryKeys.folders(mailboxId),
    queryFn: () => fetchFolders(mailboxId),
  });
}
