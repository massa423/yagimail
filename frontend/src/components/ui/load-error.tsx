import Link from 'next/link';
import { RotateCw } from 'lucide-react';
import { Button } from '@/components/ui/button';

type LoadErrorProps = {
  message: string;
  onRetry: () => void;
  settingsHref: string;
};

// Shown when data could not be loaded from the mail server. Typically the
// server is down (retrying helps) or the saved password no longer works (the
// mailbox settings need fixing).
export default function LoadError({
  message,
  onRetry,
  settingsHref,
}: LoadErrorProps) {
  return (
    <div
      role="alert"
      className="flex flex-col items-center gap-3 p-6 text-center text-sm text-muted-foreground"
    >
      <p>{message}</p>
      <Button variant="outline" onClick={onRetry}>
        <RotateCw />
        Try again
      </Button>
      <p>
        If this keeps happening,{' '}
        <Link
          href={settingsHref}
          className="font-medium text-foreground underline"
        >
          check the mailbox settings
        </Link>
        .
      </p>
    </div>
  );
}
