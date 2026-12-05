'use client';

import { useState } from 'react';
import { LogOut } from 'lucide-react';
import { toast } from 'sonner';
import { Header, BottomNavigation } from '@/components';
import { Button } from '@/components/ui/button';
import { Card, CardContent } from '@/components/ui/card';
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
            toast.success('Settings saved');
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

      {mailbox && (
        <MailboxForm
          key={mailbox.id}
          mode="edit"
          defaultValues={mailboxToFormValues(mailbox)}
          submitLabel="Save"
          isSubmitting={updateMailboxMutation.isPending}
          error={error}
          onSubmit={handleSubmit}
        />
      )}

      <div className="p-3">
        <Card>
          <CardContent>
            <Button
              variant="outline"
              className="w-full"
              onClick={handleSignOut}
            >
              <LogOut />
              Sign out
            </Button>
          </CardContent>
        </Card>
      </div>

      <BottomNavigation />

      <div className="h-16"></div>
    </div>
  );
}
