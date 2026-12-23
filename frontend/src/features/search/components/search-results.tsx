import { Loader2 } from 'lucide-react';
import { Card } from '@/components/ui/card';
import MailItem from '@/features/emails/components/mail-item';
import { type MailSearchResult } from '@/types/mail';
import { mailRoute, searchRoute } from '@/utils/navigation';

type SearchResultsProps = {
  mailboxId: string;
  // The query the result is for (may lag behind the input while typing)
  query: string;
  result: MailSearchResult;
  folderNames: Map<string, string>;
};

export default function SearchResults({
  mailboxId,
  query,
  result,
  folderNames,
}: SearchResultsProps) {
  const { mails, hasMore } = result;

  return (
    <div className="p-3 space-y-3">
      <IndexStatus result={result} />

      {query === '' ? (
        <p className="py-12 text-center text-sm text-muted-foreground">
          Search subjects, senders and recipients in all folders.
        </p>
      ) : mails.length === 0 ? (
        <p className="py-12 text-center text-sm text-muted-foreground">
          No emails match “{query}”.
        </p>
      ) : (
        <>
          <Card className="gap-0 py-0">
            {mails.map((mail, index) => (
              <MailItem
                key={`${mail.folderId}/${mail.id}`}
                mail={mail}
                href={mailRoute(
                  mailboxId,
                  mail.folderId,
                  mail.id,
                  searchRoute(mailboxId, query),
                )}
                isLast={index === mails.length - 1}
                folderName={folderNames.get(mail.folderId) ?? mail.folderId}
                readOnly
              />
            ))}
          </Card>
          {hasMore && (
            <p className="text-center text-xs text-muted-foreground">
              Showing the newest {mails.length} matches. Add words to narrow the
              search.
            </p>
          )}
        </>
      )}
    </div>
  );
}

// Search only sees what the backend has indexed from the mail server. Say so
// while that is incomplete or being brought up to date
function IndexStatus({ result }: { result: MailSearchResult }) {
  const { syncedAt, syncing } = result;
  if (syncedAt === null && syncing) {
    return (
      <StatusLine spinning>
        Indexing your emails. Results fill in as more are indexed.
      </StatusLine>
    );
  }
  if (syncedAt === null) {
    return (
      <StatusLine>
        Your emails are not indexed yet, so some may be missing. Search again in
        a minute to retry.
      </StatusLine>
    );
  }
  if (syncing) {
    return <StatusLine spinning>Checking for new emails…</StatusLine>;
  }
  return null;
}

function StatusLine({
  children,
  spinning = false,
}: {
  children: React.ReactNode;
  spinning?: boolean;
}) {
  return (
    <p
      role="status"
      className="flex items-center justify-center gap-2 text-xs text-muted-foreground"
    >
      {spinning && <Loader2 className="size-3.5 animate-spin" />}
      {children}
    </p>
  );
}
