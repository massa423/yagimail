'use client';

import { useEffect, useState } from 'react';
import { useSearchParams } from 'next/navigation';
import { Loader2, RotateCw, Search, X } from 'lucide-react';
import { Header, BottomNavigation } from '@/components';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { MailListSkeleton } from '@/features/emails';
import { useFolderNames } from '@/features/folders/hooks/use-folder-names';
import { SearchResults } from '@/features/search';
import {
  MAX_QUERY_LENGTH,
  useMailSearchQuery,
} from '@/features/search/hooks/use-mail-search-query';
import { useDebouncedValue } from '@/hooks';
import { mailboxRoute, searchRoute } from '@/utils/navigation';

// Wait for a pause in typing before searching. A search itself takes a few
// ms on the backend (it does not contact the mail server)
const DEBOUNCE_MS = 200;

type SearchPageClientProps = {
  mailboxId: string;
};

export function SearchPageClient({ mailboxId }: SearchPageClientProps) {
  // From the client's URL, not the page's props: coming back to this page
  // with the browser's back button reuses the page as first loaded, whose
  // props have the query from before the user typed
  const searchParams = useSearchParams();
  const [input, setInput] = useState(() => searchParams.get('q') ?? '');
  const query = useDebouncedValue(input.trim(), DEBOUNCE_MS);
  // Opening the page searches with an empty query too: the backend then
  // starts syncing its index if it is old, before the user has typed
  const { data, isPending, isError, isFetching, isPlaceholderData, refetch } =
    useMailSearchQuery(mailboxId, query);
  const folderNames = useFolderNames(mailboxId);

  // Keep the query in the URL, so coming back from a mail shows the results.
  // Not router.replace: that would fetch the page from the server each time
  useEffect(() => {
    window.history.replaceState(null, '', searchRoute(mailboxId, query));
  }, [mailboxId, query]);

  const searchBar = (
    <form
      role="search"
      className="relative px-4 pb-3"
      onSubmit={(e) => e.preventDefault()}
    >
      <Search className="absolute left-6.5 top-2 size-4 text-muted-foreground pointer-events-none" />
      <Input
        type="search"
        value={input}
        onChange={(e) => setInput(e.target.value)}
        placeholder="Search emails"
        aria-label="Search emails"
        enterKeyHint="search"
        maxLength={MAX_QUERY_LENGTH}
        autoFocus
        className="h-8 pl-8 pr-8 [&::-webkit-search-cancel-button]:hidden"
      />
      {isFetching && isPlaceholderData ? (
        <Loader2
          className="absolute right-6.5 top-2 size-4 animate-spin text-muted-foreground"
          aria-label="Searching"
        />
      ) : (
        input && (
          <button
            type="button"
            className="absolute right-6 top-1.5 p-0.5 text-muted-foreground hover:text-foreground"
            onClick={() => setInput('')}
            aria-label="Clear search"
          >
            <X className="size-4" />
          </button>
        )
      )}
    </form>
  );

  return (
    <div className="min-h-screen bg-background">
      <Header
        title="Search"
        showBackButton={true}
        backPath={mailboxRoute(mailboxId)}
        bottomContent={searchBar}
      />

      {isPending ? (
        query === '' ? null : (
          <MailListSkeleton />
        )
      ) : isError && !data ? (
        <div
          role="alert"
          className="flex flex-col items-center gap-3 p-6 text-center text-sm text-muted-foreground"
        >
          <p>Could not search the emails.</p>
          <Button variant="outline" onClick={() => refetch()}>
            <RotateCw />
            Try again
          </Button>
        </div>
      ) : (
        data && (
          <>
            {isError && (
              // A refetch failed: the results are from the last good request
              <div
                role="alert"
                className="flex items-center justify-center gap-2 px-3 pt-3 text-xs text-muted-foreground"
              >
                <span>Could not refresh the results.</span>
                <Button variant="outline" size="sm" onClick={() => refetch()}>
                  <RotateCw />
                  Try again
                </Button>
              </div>
            )}
            <SearchResults
              mailboxId={mailboxId}
              query={data.query}
              // The page stops asking after an error, so don't say that a
              // sync is still running
              result={isError ? { ...data, syncing: false } : data}
              folderNames={folderNames}
            />
          </>
        )
      )}

      <BottomNavigation />

      <div className="h-16"></div>
    </div>
  );
}
