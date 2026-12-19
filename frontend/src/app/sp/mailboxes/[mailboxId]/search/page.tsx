import { SearchPageClient } from './search-page-client';

type SearchPageProps = {
  params: Promise<{ mailboxId: string }>;
  searchParams: Promise<{ q?: string | string[] }>;
};

export default async function SearchPage({
  params,
  searchParams,
}: SearchPageProps) {
  const { mailboxId } = await params;
  const { q } = await searchParams;

  return (
    <SearchPageClient
      mailboxId={mailboxId}
      initialQuery={typeof q === 'string' ? q : ''}
    />
  );
}
