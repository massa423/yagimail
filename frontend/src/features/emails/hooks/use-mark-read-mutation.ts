'use client';

import { useMutation, useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import { markRead } from '@/features/emails/api/mark-read';
import { markUnread } from '@/features/emails/api/mark-unread';
import {
  adjustFolder,
  countAffectedRead,
  setReadInPages,
} from '@/features/emails/utils/cache-helpers';
import { MAIL_MUTATION_SCOPE } from '@/features/emails/utils/mail-mutation-scope';
import { queryKeys } from '@/lib/query-keys';
import { type MailDetail, type MailFolder, type MailItem } from '@/types/mail';
import { type InfiniteData } from '@tanstack/react-query';

const INITIAL_LIMIT = 100;

type Vars = {
  mailboxId: string;
  folderId: string;
  mailIds: string[];
  isRead: boolean;
};
type Ctx = {
  prevList: InfiniteData<MailItem[], number> | undefined;
  prevFolders: MailFolder[] | undefined;
  prevDetails: Map<string, MailDetail | null | undefined>;
};

export function useMarkReadMutation() {
  const qc = useQueryClient();

  return useMutation<void, Error, Vars, Ctx>({
    scope: MAIL_MUTATION_SCOPE,
    mutationFn: ({ mailboxId, folderId, mailIds, isRead }) =>
      isRead
        ? markRead(mailboxId, folderId, mailIds)
        : markUnread(mailboxId, folderId, mailIds),
    onMutate: async ({ mailboxId, folderId, mailIds, isRead }) => {
      await qc.cancelQueries({
        queryKey: queryKeys.mailsInFolder(mailboxId, folderId),
      });
      await qc.cancelQueries({ queryKey: queryKeys.folders(mailboxId) });

      const listKey = queryKeys.mailsInFolderInfinite(
        mailboxId,
        folderId,
        INITIAL_LIMIT,
      );
      const foldersKey = queryKeys.folders(mailboxId);
      const idSet = new Set(mailIds);

      const prevList =
        qc.getQueryData<InfiniteData<MailItem[], number>>(listKey);
      const prevFolders = qc.getQueryData<MailFolder[]>(foldersKey);

      const delta = countAffectedRead(prevList, idSet, isRead);
      qc.setQueryData(
        listKey,
        (data: InfiniteData<MailItem[], number> | undefined) =>
          setReadInPages(data, idSet, isRead),
      );
      if (delta !== 0) {
        qc.setQueryData(foldersKey, (folders: MailFolder[] | undefined) =>
          adjustFolder(folders, folderId, (f) => ({
            ...f,
            messagesUnread: Math.max(
              0,
              f.messagesUnread + (isRead ? -delta : +delta),
            ),
          })),
        );
      }

      const prevDetails = new Map<string, MailDetail | null | undefined>();
      for (const id of mailIds) {
        const detailKey = queryKeys.mailDetail(mailboxId, folderId, id);
        prevDetails.set(id, qc.getQueryData<MailDetail | null>(detailKey));
        qc.setQueryData(detailKey, (d: MailDetail | null | undefined) =>
          d ? { ...d, isRead } : d,
        );
      }

      return { prevList, prevFolders, prevDetails };
    },
    onError: (_err, { mailboxId, folderId, isRead }, ctx) => {
      if (!ctx) return;
      qc.setQueryData(
        queryKeys.mailsInFolderInfinite(mailboxId, folderId, INITIAL_LIMIT),
        ctx.prevList,
      );
      qc.setQueryData(queryKeys.folders(mailboxId), ctx.prevFolders);
      for (const [id, prev] of ctx.prevDetails) {
        qc.setQueryData(queryKeys.mailDetail(mailboxId, folderId, id), prev);
      }
      toast.error(
        isRead ? '既読への変更に失敗しました' : '未読への変更に失敗しました',
      );
    },
    onSettled: (_data, _err, { mailboxId }) => {
      qc.invalidateQueries({ queryKey: queryKeys.folders(mailboxId) });
    },
  });
}
