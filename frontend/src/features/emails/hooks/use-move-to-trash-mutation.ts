'use client';

import { useMutation, useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import { moveToTrash } from '@/features/emails/api/move-to-trash';
import {
  adjustFolder,
  countUnreadIn,
  removeFromPages,
} from '@/features/emails/utils/cache-helpers';
import { MAIL_MUTATION_SCOPE } from '@/features/emails/utils/mail-mutation-scope';
import { queryKeys } from '@/lib/query-keys';
import { type MailFolder, type MailItem } from '@/types/mail';
import { type InfiniteData } from '@tanstack/react-query';

const INITIAL_LIMIT = 100;

type Vars = {
  mailboxId: string;
  folderId: string;
  mailIds: string[];
};
type Ctx = {
  prevList: InfiniteData<MailItem[], number> | undefined;
  prevFolders: MailFolder[] | undefined;
};

export function useMoveToTrashMutation() {
  const qc = useQueryClient();

  return useMutation<void, Error, Vars, Ctx>({
    scope: MAIL_MUTATION_SCOPE,
    mutationFn: ({ mailboxId, folderId, mailIds }) =>
      moveToTrash(mailboxId, folderId, mailIds),
    onMutate: async ({ mailboxId, folderId, mailIds }) => {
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

      const unreadDelta = countUnreadIn(prevList, idSet);
      const totalDelta = mailIds.length;

      qc.setQueryData(
        listKey,
        (data: InfiniteData<MailItem[], number> | undefined) =>
          removeFromPages(data, idSet),
      );
      qc.setQueryData(foldersKey, (folders: MailFolder[] | undefined) =>
        adjustFolder(folders, folderId, (f) => ({
          ...f,
          messagesTotal: Math.max(0, f.messagesTotal - totalDelta),
          messagesUnread: Math.max(0, f.messagesUnread - unreadDelta),
        })),
      );

      return { prevList, prevFolders };
    },
    onSuccess: (_data, { mailIds }) => {
      toast.success(
        mailIds.length === 1
          ? '削除しました'
          : `${mailIds.length}件のメールを削除しました`,
      );
    },
    onError: (_err, { mailboxId, folderId }, ctx) => {
      if (!ctx) return;
      qc.setQueryData(
        queryKeys.mailsInFolderInfinite(mailboxId, folderId, INITIAL_LIMIT),
        ctx.prevList,
      );
      qc.setQueryData(queryKeys.folders(mailboxId), ctx.prevFolders);
      toast.error('削除に失敗しました');
    },
    onSettled: (_data, _err, { mailboxId }) => {
      qc.invalidateQueries({ queryKey: queryKeys.folders(mailboxId) });
      // The mail page goes back to the search results without waiting, and
      // their refetch on opening can run before the backend has dropped the
      // mail from its search index
      qc.invalidateQueries({ queryKey: queryKeys.mailSearches(mailboxId) });
    },
  });
}
