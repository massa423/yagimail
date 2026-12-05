import { SettingsPageClient } from './settings-page-client';

type SettingsPageProps = {
  params: Promise<{ mailboxId: string }>;
};

export default async function SettingsPage({ params }: SettingsPageProps) {
  const { mailboxId } = await params;

  return <SettingsPageClient mailboxId={mailboxId} />;
}
