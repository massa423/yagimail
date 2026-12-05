'use client';

import { useInfiniteQuery } from '@tanstack/react-query';
import { fetchMails } from '@/features/emails/api/fetch-mails';
import { queryKeys } from '@/lib/query-keys';

const DEFAULT_LIMIT = 100;

export function useMailsQuery(
  mailboxId: string,
  folderId: string,
  limit: number = DEFAULT_LIMIT,
) {
  return useInfiniteQuery({
    queryKey: queryKeys.mailsInFolderInfinite(mailboxId, folderId, limit),
    queryFn: ({ pageParam }) =>
      fetchMails(mailboxId, folderId, { limit, offset: pageParam }),
    initialPageParam: 0,
    getNextPageParam: (lastPage, allPages) =>
      lastPage.length < limit
        ? undefined
        : allPages.reduce((sum, p) => sum + p.length, 0),
  });
}
