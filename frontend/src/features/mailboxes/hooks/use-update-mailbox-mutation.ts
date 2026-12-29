'use client';

import { useMutation, useQueryClient } from '@tanstack/react-query';
import { updateMailbox } from '@/features/mailboxes/actions/update-mailbox';
import { queryKeys } from '@/lib/query-keys';
import { type MailboxInput, type UpdateMailboxResult } from '@/types/mailbox';

type Vars = { mailboxId: string; input: MailboxInput };

export function useUpdateMailboxMutation() {
  const qc = useQueryClient();

  return useMutation<UpdateMailboxResult, Error, Vars>({
    mutationFn: ({ mailboxId, input }) => updateMailbox(mailboxId, input),
    onSuccess: (result, { mailboxId }) => {
      if (!result.ok) return;
      qc.setQueryData(queryKeys.mailbox(mailboxId), result.mailbox);
      // The trash / sent folders may have changed, which affects the folder list.
      // The backend has dropped its saved folder and mail lists and its search
      // index, which came from the old settings
      qc.invalidateQueries({ queryKey: queryKeys.folders(mailboxId) });
      qc.removeQueries({ queryKey: queryKeys.folderSnapshot(mailboxId) });
      qc.removeQueries({ queryKey: queryKeys.mailListSnapshots(mailboxId) });
      qc.removeQueries({ queryKey: queryKeys.mailSearches(mailboxId) });
      qc.invalidateQueries({ queryKey: queryKeys.mailboxes() });
    },
  });
}
