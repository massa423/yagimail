'use client';

import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { fetchMailSearch } from '@/features/search/api/fetch-mail-search';
import { queryKeys } from '@/lib/query-keys';

export const SEARCH_LIMIT = 100;
const SYNC_POLL_INTERVAL_MS = 2_000;

export function useMailSearchQuery(mailboxId: string, query: string) {
  return useQuery({
    queryKey: queryKeys.mailSearch(mailboxId, query),
    // With the query, since the previous query's result stays on screen
    // while the next one runs
    queryFn: async () => ({
      query,
      ...(await fetchMailSearch(mailboxId, query, SEARCH_LIMIT)),
    }),
    placeholderData: keepPreviousData,
    // Searching only reads the backend's index (a few ms), so run it again
    // whenever the page opens: reading or starring a mail changes the results
    staleTime: 0,
    // While the backend syncs its index with the mail server, ask again so
    // the results catch up with the mail server
    refetchInterval: (q) =>
      q.state.data?.syncing ? SYNC_POLL_INTERVAL_MS : false,
  });
}
