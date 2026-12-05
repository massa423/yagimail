'use client';

import { useMemo, useState } from 'react';
import Link from 'next/link';
import { useMutation } from '@tanstack/react-query';
import { useAuth } from '@/contexts';
import { MailboxForm } from '@/features/mailboxes';
import { signUp, type SignUpError } from '@/features/mailboxes/api/sign-up';
import { emptyMailboxFormValues } from '@/features/mailboxes/schemas/mailbox-form-schema';
import { unbounded } from '@/lib/fonts';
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
  // Only known right after login; after a reload the name starts empty
  const { user } = useAuth();
  const defaultValues = useMemo(
    () => emptyMailboxFormValues(user?.name),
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
    <div className="min-h-dvh bg-background">
      {/* The login screen's envelope flap, folded up to make room for the letter */}
      <div
        aria-hidden
        className="relative h-28 motion-safe:animate-flap-settle"
      >
        <svg
          viewBox="0 0 100 100"
          preserveAspectRatio="none"
          className="h-full w-full"
        >
          <polygon points="0,0 100,0 50,100" fill="#0d1630" />
        </svg>
        <div
          className={`${unbounded.className} absolute bottom-0 left-1/2 flex h-12 w-12 -translate-x-1/2 translate-y-1/2 items-center justify-center rounded-full bg-[#a8c7ff] text-lg text-[#0d1630] ring-4 ring-background`}
        >
          Y
        </div>
      </div>

      <main className="mx-auto flex max-w-md flex-col gap-9 px-5 pt-12 pb-16 motion-safe:animate-sheet-rise">
        <div className="flex flex-col items-center gap-3 text-center">
          <h1
            className={`${unbounded.className} text-2xl font-medium tracking-tight text-[#0d1630]`}
          >
            Connect your mailbox
          </h1>
          <p className="text-sm text-muted-foreground">
            Yagimail reads and sends your mail through your provider’s servers.
            You can change these settings later.
          </p>
          {user && (
            <p className="rounded-full bg-muted px-3 py-1 text-xs text-muted-foreground">
              Signed in with Google as{' '}
              <span className="font-medium text-foreground">{user.email}</span>
            </p>
          )}
        </div>

        <MailboxForm
          key={user?.email ?? ''}
          mode="signup"
          defaultValues={defaultValues}
          submitLabel="Connect mailbox"
          isSubmitting={signUpMutation.isPending}
          error={error && isMailboxSaveError(error) ? error : null}
          alert={alert}
          onSubmit={handleSubmit}
        />
      </main>
    </div>
  );
}
