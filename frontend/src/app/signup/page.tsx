'use client';

import { useMemo, useState } from 'react';
import Link from 'next/link';
import { useMutation } from '@tanstack/react-query';
import { Header } from '@/components';
import { useAuth } from '@/contexts';
import { MailboxForm } from '@/features/mailboxes';
import { signUp, type SignUpError } from '@/features/mailboxes/api/sign-up';
import { emptyMailboxFormValues } from '@/features/mailboxes/schemas/mailbox-form-schema';
import { type MailboxInput, type MailboxSaveError } from '@/types/mailbox';

function isMailboxSaveError(error: SignUpError): error is MailboxSaveError {
  return (
    error.kind === 'connection' ||
    error.kind === 'invalid' ||
    error.kind === 'unknown'
  );
}

function SignInAgain({ children }: { children: string }) {
  return (
    <>
      {children}{' '}
      <Link href="/login" className="font-medium underline">
        Sign in again
      </Link>
    </>
  );
}

export default function SignupPage() {
  // Only known right after login; after a reload the fields start empty
  const { user } = useAuth();
  const defaultValues = useMemo(
    () => emptyMailboxFormValues(user ?? undefined),
    [user],
  );
  const [error, setError] = useState<SignUpError | null>(null);

  const signUpMutation = useMutation({
    mutationFn: (input: MailboxInput) => signUp(input),
    onSuccess: (result) => {
      if (result.ok) {
        // Full reload so the app starts fresh with the new auth_token
        window.location.assign('/sp');
      } else {
        setError(result.error);
      }
    },
    onError: () => setError({ kind: 'unknown', status: 0 }),
  });

  const handleSubmit = (input: MailboxInput) => {
    setError(null);
    signUpMutation.mutate(input);
  };

  let alert = null;
  if (error?.kind === 'session_expired') {
    alert = <SignInAgain>Your sign-in has expired.</SignInAgain>;
  } else if (error?.kind === 'already_registered') {
    alert = (
      <SignInAgain>This Google account is already registered.</SignInAgain>
    );
  } else if (error?.kind === 'not_allowed') {
    alert = 'This Google account is not allowed to use Yagimail.';
  }

  return (
    <div className="min-h-screen bg-background">
      <Header title="Set up your mailbox" />
      <p className="px-4 pt-4 text-sm text-muted-foreground">
        Enter the IMAP / SMTP settings of the mailbox to use with Yagimail. The
        connection is checked before saving, and you can change the settings
        later.
      </p>
      <MailboxForm
        key={user?.email ?? ''}
        mode="signup"
        defaultValues={defaultValues}
        submitLabel="Create account"
        isSubmitting={signUpMutation.isPending}
        error={error && isMailboxSaveError(error) ? error : null}
        alert={alert}
        onSubmit={handleSubmit}
      />
    </div>
  );
}
