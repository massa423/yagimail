'use client';

import { useState } from 'react';
import { LogOut } from 'lucide-react';
import { toast } from 'sonner';
import { Header, BottomNavigation } from '@/components';
import { Button } from '@/components/ui/button';
import { useAuth } from '@/contexts';
import { MailboxForm } from '@/features/mailboxes';
import { useMailboxQuery } from '@/features/mailboxes/hooks/use-mailbox-query';
import { useUpdateMailboxMutation } from '@/features/mailboxes/hooks/use-update-mailbox-mutation';
import { mailboxToFormValues } from '@/features/mailboxes/schemas/mailbox-form-schema';
import { type MailboxInput, type MailboxSaveError } from '@/types/mailbox';
import { mailboxRoute } from '@/utils/navigation';

type SettingsPageClientProps = {
  mailboxId: string;
};

export function SettingsPageClient({ mailboxId }: SettingsPageClientProps) {
  const { data: mailbox, isPending } = useMailboxQuery(mailboxId);
  const updateMailboxMutation = useUpdateMailboxMutation();
  const [error, setError] = useState<MailboxSaveError | null>(null);
  const { signOut } = useAuth();

  const handleSubmit = (input: MailboxInput) => {
    setError(null);
    updateMailboxMutation.mutate(
      { mailboxId, input },
      {
        onSuccess: (result) => {
          if (result.ok) {
            toast.success('Changes saved');
          } else {
            setError(result.error);
          }
        },
        onError: () => setError({ kind: 'unknown', status: 0 }),
      },
    );
  };

  const handleSignOut = async () => {
    await signOut();
    // Full reload so that no cached data of this user survives
    window.location.assign('/login');
  };

  return (
    <div className="min-h-screen bg-background">
      <Header
        title="Settings"
        showBackButton={true}
        backPath={mailboxRoute(mailboxId)}
      />

      {!isPending && !mailbox && (
        <p className="p-6 text-center text-muted-foreground">
          Mailbox not found
        </p>
      )}

      <div className="mx-auto flex max-w-md flex-col px-5 py-7">
        {mailbox && (
          <MailboxForm
            key={mailbox.id}
            mode="edit"
            defaultValues={mailboxToFormValues(mailbox)}
            submitLabel="Save changes"
            isSubmitting={updateMailboxMutation.isPending}
            error={error}
            onSubmit={handleSubmit}
          />
        )}

        <section className="mt-9 flex flex-col gap-3 border-t pt-7">
          <h2 className="text-base font-semibold">Google account</h2>
          <Button
            variant="outline"
            className="h-10 w-full"
            onClick={handleSignOut}
          >
            <LogOut />
            Sign out
          </Button>
        </section>
      </div>

      <BottomNavigation />

      <div className="h-16"></div>
    </div>
  );
}
