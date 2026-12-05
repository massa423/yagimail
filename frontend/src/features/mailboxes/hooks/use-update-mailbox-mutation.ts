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
      // The trash / sent folders may have changed, which affects the folder list
      qc.invalidateQueries({ queryKey: queryKeys.folders(mailboxId) });
      qc.invalidateQueries({ queryKey: queryKeys.mailboxes() });
    },
  });
}
