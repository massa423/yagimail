'use client';

import { useMutation, useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import { toggleFlag } from '@/features/emails/api/toggle-flag';
import {
  flipStarInPages,
  patchDetail,
  setStarInPages,
} from '@/features/emails/utils/cache-helpers';
import { MAIL_MUTATION_SCOPE } from '@/features/emails/utils/mail-mutation-scope';
import { queryKeys } from '@/lib/query-keys';
import { type MailDetail, type MailItem } from '@/types/mail';
import { type InfiniteData } from '@tanstack/react-query';

const INITIAL_LIMIT = 100;

type Vars = {
  mailboxId: string;
  folderId: string;
  mailId: string;
};
type Ctx = {
  prevList: InfiniteData<MailItem[], number> | undefined;
  prevDetail: MailDetail | null | undefined;
};

export function useToggleFlagMutation() {
  const qc = useQueryClient();

  return useMutation<{ isStarred: boolean }, Error, Vars, Ctx>({
    scope: MAIL_MUTATION_SCOPE,
    mutationFn: ({ mailboxId, folderId, mailId }) =>
      toggleFlag(mailboxId, folderId, mailId),
    onMutate: async ({ mailboxId, folderId, mailId }) => {
      await qc.cancelQueries({
        queryKey: queryKeys.mailsInFolder(mailboxId, folderId),
      });

      const listKey = queryKeys.mailsInFolderInfinite(
        mailboxId,
        folderId,
        INITIAL_LIMIT,
      );
      const detailKey = queryKeys.mailDetail(mailboxId, folderId, mailId);

      const prevList =
        qc.getQueryData<InfiniteData<MailItem[], number>>(listKey);
      const prevDetail = qc.getQueryData<MailDetail | null>(detailKey);

      qc.setQueryData(
        listKey,
        (data: InfiniteData<MailItem[], number> | undefined) =>
          flipStarInPages(data, mailId),
      );
      qc.setQueryData(detailKey, (d: MailDetail | null | undefined) =>
        d ? patchDetail(d, { isStarred: !d.isStarred }) : d,
      );

      return { prevList, prevDetail };
    },
    onError: (_err, { mailboxId, folderId, mailId }, ctx) => {
      if (!ctx) return;
      qc.setQueryData(
        queryKeys.mailsInFolderInfinite(mailboxId, folderId, INITIAL_LIMIT),
        ctx.prevList,
      );
      qc.setQueryData(
        queryKeys.mailDetail(mailboxId, folderId, mailId),
        ctx.prevDetail,
      );
      toast.error('★の変更に失敗しました');
    },
    onSuccess: ({ isStarred }, { mailboxId, folderId, mailId }) => {
      qc.setQueryData(
        queryKeys.mailsInFolderInfinite(mailboxId, folderId, INITIAL_LIMIT),
        (data: InfiniteData<MailItem[], number> | undefined) =>
          setStarInPages(data, mailId, isStarred),
      );
      qc.setQueryData(
        queryKeys.mailDetail(mailboxId, folderId, mailId),
        (d: MailDetail | null | undefined) => patchDetail(d, { isStarred }),
      );
    },
  });
}
