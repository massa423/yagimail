'use client';

import { useQuery } from '@tanstack/react-query';
import { fetchMailbox } from '@/features/mailboxes/api/fetch-mailbox';
import { queryKeys } from '@/lib/query-keys';

export function useMailboxQuery(mailboxId: string) {
  return useQuery({
    queryKey: queryKeys.mailbox(mailboxId),
    queryFn: () => fetchMailbox(mailboxId),
  });
}
