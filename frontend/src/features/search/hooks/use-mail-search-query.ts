'use client';

import { keepPreviousData, useQuery } from '@tanstack/react-query';
import {
  fetchMailSearch,
  MailSearchError,
} from '@/features/search/api/fetch-mail-search';
import { queryKeys } from '@/lib/query-keys';

export const SEARCH_LIMIT = 100;
// The backend rejects longer queries
export const MAX_QUERY_LENGTH = 200;
const SYNC_POLL_INTERVAL_MS = 2_000;
const MAX_RETRIES = 3;

export function useMailSearchQuery(mailboxId: string, query: string) {
  return useQuery({
    queryKey: queryKeys.mailSearch(mailboxId, query, SEARCH_LIMIT),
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
    // A 4xx (e.g. a query that is too long) fails the same way every time
    retry: (failureCount, error) =>
      !(
        error instanceof MailSearchError &&
        error.status >= 400 &&
        error.status < 500
      ) && failureCount < MAX_RETRIES,
    // While the backend syncs its index with the mail server, ask again so
    // the results catch up with the mail server. Not after a failed request:
    // the data is then the last good result, which may still say syncing
    refetchInterval: (q) =>
      q.state.status !== 'error' && q.state.data?.syncing
        ? SYNC_POLL_INTERVAL_MS
        : false,
  });
}
