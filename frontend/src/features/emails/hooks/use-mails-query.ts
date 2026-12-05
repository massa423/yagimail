'use client';

import { useInfiniteQuery, useQuery } from '@tanstack/react-query';
import {
  fetchMailSnapshot,
  fetchMails,
} from '@/features/emails/api/fetch-mails';
import { queryKeys } from '@/lib/query-keys';

const DEFAULT_LIMIT = 100;

// Fetching the mails from the mail server takes a while, so until it answers,
// show the first page the backend saved last time (back in a few ms). While
// that placeholder is shown isPlaceholderData is true and there is no next
// page. If the mail server fetch fails, the saved list gives way to the error.
export function useMailsQuery(
  mailboxId: string,
  folderId: string,
  limit: number = DEFAULT_LIMIT,
) {
  const { data: snapshot } = useQuery({
    queryKey: queryKeys.mailListSnapshot(mailboxId, folderId, limit),
    queryFn: () => fetchMailSnapshot(mailboxId, folderId, limit),
    staleTime: Infinity,
    retry: false,
  });

  return useInfiniteQuery({
    queryKey: queryKeys.mailsInFolderInfinite(mailboxId, folderId, limit),
    queryFn: ({ pageParam }) =>
      fetchMails(mailboxId, folderId, { limit, offset: pageParam }),
    initialPageParam: 0,
    getNextPageParam: (lastPage, allPages) =>
      lastPage.length < limit
        ? undefined
        : allPages.reduce((sum, p) => sum + p.length, 0),
    placeholderData: snapshot
      ? { pages: [snapshot], pageParams: [0] }
      : undefined,
  });
}
