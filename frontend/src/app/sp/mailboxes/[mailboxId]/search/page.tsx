import { Suspense } from 'react';
import { SearchPageClient } from './search-page-client';

type SearchPageProps = {
  params: Promise<{ mailboxId: string }>;
};

export default async function SearchPage({ params }: SearchPageProps) {
  const { mailboxId } = await params;

  // The client reads the query from the URL (useSearchParams), which needs a
  // Suspense boundary
  return (
    <Suspense>
      <SearchPageClient mailboxId={mailboxId} />
    </Suspense>
  );
}
