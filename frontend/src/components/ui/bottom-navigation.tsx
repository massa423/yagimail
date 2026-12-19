'use client';

import {
  HomeIcon,
  SearchIcon,
  ComposeIcon,
  SettingsIcon,
} from '@/components/ui/icons/navigation-icons';
import { Button } from '@/components/ui/button';
import { ComposeMailModal } from '@/features/emails';
import { useState } from 'react';
import { useParams, usePathname, useRouter } from 'next/navigation';
import { mailboxRoute, searchRoute, settingsRoute } from '@/utils/navigation';

type NavItem = {
  id: string;
  label: string;
  icon: React.ComponentType<{ className?: string }>;
};

export default function BottomNavigation() {
  const navItems: NavItem[] = [
    { id: 'home', label: 'ホーム', icon: HomeIcon },
    { id: 'search', label: '検索', icon: SearchIcon },
    { id: 'compose', label: '作成', icon: ComposeIcon },
    { id: 'settings', label: '設定', icon: SettingsIcon },
  ];
  // Rendered outside a mailbox too (e.g. loading screens), where there is no mailboxId
  const { mailboxId } = useParams<{ mailboxId?: string }>();
  const pathname = usePathname();
  const activeNavItem = pathname.endsWith('/settings')
    ? 'settings'
    : pathname.endsWith('/search')
      ? 'search'
      : 'home';
  const [composeOpen, setComposeOpen] = useState(false);
  const router = useRouter();

  const handleNavClick = (itemId: string) => {
    if (itemId === 'compose') {
      setComposeOpen(true);
      return;
    }
    if (itemId === 'home') {
      router.push(mailboxId ? mailboxRoute(mailboxId) : '/sp');
    }
    if (itemId === 'search' && mailboxId) {
      router.push(searchRoute(mailboxId));
    }
    if (itemId === 'settings' && mailboxId) {
      router.push(settingsRoute(mailboxId));
    }
  };

  return (
    <nav className="fixed bottom-0 left-0 right-0 bg-background border-t">
      <div className="flex justify-around py-1">
        {navItems.map((item) => {
          const IconComponent = item.icon;
          const isActive = activeNavItem === item.id;
          const needsMailbox = item.id !== 'home';
          return (
            <Button
              key={item.id}
              variant="ghost"
              className={`flex flex-col h-auto gap-0.5 py-2 px-4 ${isActive ? 'text-primary' : 'text-muted-foreground'}`}
              disabled={needsMailbox && !mailboxId}
              onClick={() => handleNavClick(item.id)}
            >
              <IconComponent className="w-5 h-5" />
              <span className="text-xs">{item.label}</span>
            </Button>
          );
        })}
      </div>
      {mailboxId && (
        <ComposeMailModal
          mailboxId={mailboxId}
          open={composeOpen}
          onOpenChange={setComposeOpen}
        />
      )}
    </nav>
  );
}
