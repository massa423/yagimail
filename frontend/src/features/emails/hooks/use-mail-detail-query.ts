'use client';

import { useQuery } from '@tanstack/react-query';
import { fetchMailDetail } from '@/features/emails/api/fetch-mail-detail';
import { queryKeys } from '@/lib/query-keys';

export function useMailDetailQuery(
  mailboxId: string,
  folderId: string,
  mailId: string,
) {
  return useQuery({
    queryKey: queryKeys.mailDetail(mailboxId, folderId, mailId),
    queryFn: () => fetchMailDetail(mailboxId, folderId, mailId),
  });
}
